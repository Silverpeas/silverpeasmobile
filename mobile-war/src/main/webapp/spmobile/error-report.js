(() => {
  'use strict';
  const config = window.params || {};
  const build = { name: 'SPMobile', assets: document.currentScript.dataset.version };
  for (const key of ['version', 'core', 'gwt', 'commit', 'dirty', 'timestamp']) {
    build[key] = config['build.' + key];
  }
  const enabled = String(config['error.report.enabled']).toLowerCase() !== 'false';
  const size = Number(config['error.report.history.size'] ?? 20);
  const limit = Number.isInteger(size) ? Math.max(0, Math.min(50, size)) : 20;
  const locale = document.querySelector('meta[content^="locale="]')?.content.slice(7) || navigator.language;
  const t = (fr, en) => locale.startsWith('fr') ? fr : en;
  let context = {}, history = [], scriptError, generation = 0;
  const now = () => new Date().toISOString();
  function record(data) {
    if (!enabled || !limit) return;
    history.push({time: now(), ...data});
    if (history.length > limit) history.shift();
  }

  function reset() {
    generation++;
    context = {};
    history = [];
    actions = [];
    scriptError = null;
  }

  // Keep the functional path even when a page emits many asynchronous events.
  let actions = [];
  function remember(kind, extra = {}) {
    if (!enabled || !limit) return;
    const entry = {time: now(), kind, ...context, ...extra};
    actions.push(entry);
    if (actions.length > limit) actions.shift();
    record(entry);
  }

  function identifier(id) {
    return /^(WA)?\d{1,12}$/.test(id) ? String(id) : undefined;
  }

  function componentId(id) {
    if (!/^[a-zA-Z]{2,40}\d{1,12}$/.test(id)) return;
    if (context.componentId !== id) {
      delete context.folderId;
      delete context.contributionId;
      delete context.attachmentId;
    }
    context.componentId = id;
    context.componentType = id.replace(/\d+$/, '');
  }

  function navigate(page, component, space, folder, publication) {
    const screen = page.split('.').pop();
    const viewer = screen === 'IframePage' && context.action === 'openAttachment';
    if (!viewer) {
      const previous = context;
      context = {page, action: 'openPage'};
      if (screen === 'NavigationPage') {
        context.spaceId = identifier(space ?? previous.spaceId);
        context.action = 'openSpace';
      } else if (screen === 'HomePage') {
        context.action = 'openHome';
      } else if (component || screen === 'GedNavigationPage' || screen === 'PublicationPage') {
        context.spaceId = previous.spaceId;
        componentId(component || previous.componentId);
        if (screen === 'GedNavigationPage') {
          context.folderId = identifier(folder ?? '0');
          context.action = context.folderId === '0' ? 'openApplication' : 'openFolder';
        } else if (screen === 'PublicationPage') {
          if (previous.componentId === context.componentId) context.folderId = previous.folderId;
          context.contributionId = identifier(publication);
          context.action = 'openPublication';
        }
      }
    }
    context.page = page;
    remember('page');
  }

  function location(kind, id, component) {
    if (kind === 'spaceId') context = {page: context.page, action: 'openSpace'};
    if (component) componentId(component);
    const value = identifier(id);
    if (value && context[kind] === value) return;
    context[kind] = value;
    if (kind === 'contributionId') {
      context.action = 'openPublication';
      remember('location');
    } else {
      record({kind: 'location', field: kind, id: value});
    }
  }

  function interaction(action, id) {
    context.action = action;
    if (action === 'openAttachment' || action === 'downloadAttachment') {
      context.attachmentId = /^(?:simpledoc_)?\d{1,12}$/.test(id) ? String(id) : undefined;
    }
    remember('interaction', {targetId: identifier(id)});
  }

  function action(name) {
    if (/ErrorEvent|ExceptionEvent|StopLoadingDataEvent/.test(name)) return;
    if (/^(Open|Click|Select|Save|Delete|Create|Publish|Download|Upload)/.test(name)) {
      interaction(name);
    } else {
      record({kind: 'event', name});
    }
  }

  // Match known technical routes only. Search terms and dynamic path segments stay local.
  function operation(url) {
    const path = String(url).split(/[?#]/, 1)[0];
    const ged = path.match(/\/services\/mobile\/documents\/[a-zA-Z]+\d+\/(topicsAndPublications|topics|publications|publication|attachment|tickets|nextpublication|publish)(?:\/|$)/);
    if (ged) return ged[1];
    if (/\/services\/documents\/[a-zA-Z]+\d+\/resource\//.test(path)) return 'listAttachments';
    return path.match(/\/services\/mobile\/navigation\/(space|spacesAndApps|app|homepage)\//)?.[1];
  }

  // Exception messages can contain request bodies and document contents.
  // Retain known diagnostics, normalize dynamic values, omit unknown free text.
  function diagnostic(message) {
    if (typeof message !== 'string' || !message) return {};
    if (/^(?:HTTP [1-5]\d\d|Failed to fetch|Load failed|Network request failed|Maximum call stack size exceeded|Invalid array length|Invalid time value|Division by zero|source can not be null|\/ by zero)$/.test(message)) {
      return {message};
    }
    const property = message.match(/^Cannot (read|set) properties of (null|undefined)(?: \((reading|setting) '[^']*'\))?$/);
    if (property) return {message: 'Cannot ' + property[1] + ' properties of ' + property[2]};
    const index = message.match(/^Index (-?\d{1,9}) out of bounds for length (\d{1,9})$/);
    if (index) return {message: index[0]};
    if (/^(?:Unexpected token|JSON\.parse:|Unexpected end of JSON input)/.test(message)) {
      return {message: 'Invalid JSON'};
    }
    if (/ is not a function$/.test(message)) return {message: 'Value is not a function'};
    return {messageRedacted: true};
  }


  // Never record arbitrary path parameters, queries, HTTP bodies or headers.
  function observe(url, method, request) {
    if (!enabled) return;
    const service = String(url).match(/\/services\/(mobile\/)?([a-zA-Z]+)(?:[/?#]|$)/);
    if (!service) return;
    const endpoint = '/services/' + (service[1] || '') + service[2];
    const start = Date.now(), owner = generation, route = operation(url);
    const finish = status => {
      if (generation === owner) record({kind: 'http', method, endpoint, operation: route, status, durationMs: Date.now() - start});
    };
    request.then(response => finish(response.status), () => finish(0));
  }

  // Only keep stack frames, never exception messages (which can include user data).
  function frames(stack) {
    return String(stack || '').slice(0, 32000).split('\n')
      .filter(line => /^\s*at\s+/.test(line) || /^[\w.$]*@https?:/.test(line))
      .map(line => line.replace(/https?:\/\/[^\s)]+/g, url => {
        const file = url.match(/\/([\w.-]+\.js)(?:[?#][^:\s]*)?(:\d+(?::\d+)?)?$/);
        return file ? file[1] + (file[2] || '') : '[url]';
      }).replace(/[?#][^)\s]+/g, '').slice(0, 800))
      .join('\n').slice(0, 12000);
  }

  // Register before GWT installs window.onerror, which wraps native errors as JsException.
  let onScriptError;
  function capture(error) {
    if (!onScriptError || document.querySelector('.sp-error') || typeof error?.stack !== 'string' ||
        !error.stack.includes('/spmobile/') || error.name === 'AbortError') return;
    scriptError = {type: /^[a-zA-Z]+Error$/.test(error.name) ? error.name : 'Error',
      ...diagnostic(error.message), javascriptStackTrace: frames(error.stack)};
    // Let GWT render first. Promise rejections may have no GWT handler.
    setTimeout(() => {
      if (scriptError && !document.querySelector('.sp-error')) onScriptError();
    }, 0);
  }
  window.addEventListener('error', event => capture(event.error), true);
  window.addEventListener('unhandledrejection', event => capture(event.reason));

  function listen(show) {
    onScriptError = show;
    for (const kind of ['online','offline']) window.addEventListener(kind, () => record({kind}));
    document.addEventListener('visibilitychange', () => record({kind: document.visibilityState}));
  }

  function report(trace, permutation, exceptionMessage) {
    const userAgent = navigator.userAgent;
    const javascript = scriptError;
    scriptError = null;
    return {
      schemaVersion: '1.0',
      errorId: Array.from(crypto.getRandomValues(new Uint8Array(8)), n => n.toString(16).padStart(2, '0')).join(''),
      timestamp: now(),
      application: {...build, permutation},
      context: {...context},
      actions: actions.slice(),
      history: history.slice(),
      error: javascript || {
        type: trace.split('\n')[0].replace(/[^\w.$]/g, '').slice(0, 160),
        ...diagnostic(exceptionMessage),
        javaStackTrace: frames(trace),
        causes: trace.split('\n').filter(line => /^[\w.$]+$/.test(line)).slice(1)
      },
      environment: {
        locale, online: navigator.onLine, viewport: [innerWidth, innerHeight],
        screen: [screen.width, screen.height], pixelRatio: devicePixelRatio,
        platform: navigator.userAgentData?.platform || userAgent.match(/Android [\d.]+|(?:iPhone )?OS [\d_]+|Windows NT [\d.]+|Linux|Macintosh/)?.[0],
        browser: userAgent.match(/(?:Chrome|CriOS|Firefox|FxiOS|Edg)\/[\d.]+|Version\/[\d.]+.*Safari\/[\d.]+/)?.[0],
        standalone: matchMedia('(display-mode: standalone)').matches || !!navigator.standalone,
        serviceWorkerActive: !!navigator.serviceWorker?.controller
      },
      userComment: ''
    };
  }

  function render(root, authentication, trace, permutation, session, exceptionMessage) {
    const page = document.createElement('main');
    function add(tag, text, parent = page) {
      const el = document.createElement(tag);
      if (text) el.textContent = text;
      parent.append(el);
      return el;
    }
    const header = document.createElement('header');
    header.textContent = t('Erreur', 'Error');
    const warning = add('div');
    warning.className = 'warning-icon';
    warning.setAttribute('aria-hidden', 'true');
    add('h1', authentication || t('Une erreur est survenue', 'Something went wrong'));
    if (!authentication) add('p', t('L’application n’a pas pu terminer cette opération.',
      'The application could not complete this operation.'));
    const reload = add('button', t('Relancer l’application', 'Restart the application'));
    reload.className = 'primary';
    reload.onclick = () => window.location.reload();
    root.replaceChildren(header, page);
    if (authentication) return;

    const data = report(trace, permutation, exceptionMessage);
    const json = () => JSON.stringify(data, null, 2);
    const form = add('section');
    // The server also checks the same-origin session cookie.
    let comment;
    if (enabled) {
      add('h2', t('Signaler cette erreur', 'Report this error'), form);
      add('p', t('Le support recevra le rapport technique et votre commentaire. Évitez les informations confidentielles.',
        'Support will receive the technical report and your comment. Avoid confidential information.'), form);
      const label = add('label', t('Que faisiez-vous ? (facultatif)', 'What were you doing? (optional)'), form);
      comment = add('textarea', '', label);
      comment.maxLength = 1000;
      comment.rows = 2;
    }
    const send = enabled && add('button', t('Envoyer le rapport', 'Send report'), form);
    const details = add('details');
    add('summary', t('Détails techniques', 'Technical details'), details);
    const pre = add('pre', json(), details);
    pre.tabIndex = 0;
    const copy = add('button', t('Copier le rapport', 'Copy report'), details);
    const status = add('p');
    page.append(details);
    status.setAttribute('role', 'status');
    copy.onclick = async () => {
      try {
        await navigator.clipboard.writeText(json());
        status.textContent = t('Rapport copié', 'Report copied');
      } catch (_) {
        const selection = window.getSelection();
        selection.selectAllChildren(pre);
        status.textContent = t('Copiez le texte sélectionné.', 'Copy the selected text.');
      }
    };
    if (!enabled) return;
    comment.oninput = () => {
      data.userComment = comment.value;
      pre.textContent = json();
    };
    send.className = 'primary';
    send.onclick = async () => {
      if (send.disabled) return;
      send.disabled = comment.disabled = true;
      status.textContent = t('Envoi en cours…', 'Sending…');
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 30000);
      try {
        const headers = {'Content-Type': 'application/json'};
        if (session) {
          headers['X-Silverpeas-Session'] = session;
          try {
            if (localStorage.getItem('X-Silverpeas-Session') === session) {
              const token = localStorage.getItem('X-STKN');
              if (token) headers['X-STKN'] = token;
            }
          } catch (_) {
            // Storage can be unavailable in private browsing.
          }
        }
        const response = await fetch('../services/mobile/error-report', {
          method: 'POST', credentials: 'same-origin', redirect: 'error', signal: controller.signal,
          headers,
          body: json()
        });
        if (response.status === 204) {
          form.hidden = true;
          status.className = 'success';
          status.textContent = t('✓ Rapport envoyé. Merci pour votre contribution !', '✓ Report sent. Thank you!') +
            '\n' + t('Référence : ', 'Reference: ') + data.errorId;
          return;
        }
        if (response.status === 401 || response.status === 403) {
          status.textContent = response.status === 401
            ? t('Connexion requise (401). Copiez le rapport puis reconnectez-vous.',
              'Sign in required (401). Copy the report and sign in again.')
            : t('Signalement non autorisé (403). Vous pouvez copier le rapport.',
              'Reporting not permitted (403). You can copy the report.');
          send.disabled = comment.disabled = false;
          return;
        }
        throw new Error(String(response.status));
      } catch (e) {
        send.disabled = comment.disabled = false;
        status.textContent = e.message === '429' ? t('Réessayez dans 30 secondes.', 'Retry in 30 seconds.') :
          t('Envoi impossible. Vous pouvez copier le rapport.', 'Unable to send. You can copy the report.');
      } finally {
        clearTimeout(timer);
        status.scrollIntoView({block: 'nearest'});
      }
    };
  }
  window.spErrors = {reset, navigate, location, action, interaction, observe, listen, render};
})();
