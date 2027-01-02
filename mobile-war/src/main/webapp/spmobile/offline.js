// Private reads are cached here, not by the service worker. This also covers the
// very first homepage request, before the worker takes control of the tab.
(() => {
  'use strict';
  const prefix = 'spmobile-data-v1-';
  const key = 'spmobile.offline.cache';
  const routes = [
    /^mobile\/navigation\/(homepage|app|space|spacesAndApps|personalSpace)\//,
    /^mobile\/documents\/[^/]+\/(publication|attachment|topicsAndPublications|publications|topics)\//,
    /^mobile\/news\/[^/]+\/(all|byPubId)(\/|$)/,
    /^mobile\/medialib\/[^/]+\/(media|albumsandpics|photo|sound|video|videostream)\//,
    /^documents\/[^/]+\/resource\/[^/]+\/types\/attachment\//,
    /^comments\/[^/]+\/[^/]+\/[^/]+\/?$/
  ];
  let selected, pending, notice, timer;
  const fr = () => document.querySelector('meta[name="gwt:property"]')?.content !== 'locale=en';
  const text = (f, e) => fr() ? f : e;

  function isRead(url) {
    if (!url) return false;
    const u = new URL(url, location.href);
    const root = '/silverpeas/services/';
    return u.origin === location.origin && u.pathname.startsWith(root) &&
        routes.some(pattern => pattern.test(u.pathname.slice(root.length)));
  }

  function current() {
    try {
      return selected && localStorage.getItem(key) === selected ? selected : null;
    } catch (_) { return null; }
  }

  function cleanup() {
    if (!window.caches) return;
    caches.keys().then(names => Promise.all(names.filter(name =>
      name.startsWith(prefix) && name !== localStorage.getItem(key)
    ).map(name => caches.delete(name)))).catch(() => {});
  }

  function clear() {
    dismiss();
    try {
      if (!selected || current()) localStorage.removeItem(key);
    } catch (_) {}
    selected = null;
    cleanup();
  }

  function select(domain, user) {
    dismiss();
    selected = null;
    if (user == null || domain == null || !window.caches) return;
    try {
      const account = prefix + encodeURIComponent(JSON.stringify([String(domain), String(user)])) + '-';
      let name = localStorage.getItem(key);
      if (!name?.startsWith(account)) {
        // Never reuse a cache handle from an earlier login, even for the same account.
        name = account + crypto.getRandomValues(new Uint32Array(4)).join('-');
        localStorage.setItem(key, name);
      }
      selected = name;
      cleanup();
    } catch (_) { /* Private storage may be unavailable. Online reads still work. */ }
  }

  function dismiss() {
    clearTimeout(timer);
    notice?.remove();
    notice = pending = null;
  }

  function show(message, retry) {
    if (pending && !retry) return;
    dismiss();
    const panel = document.createElement('div');
    panel.setAttribute('role','status');
    panel.id = 'sp-offline-notice';
    panel.style.cssText = 'position:fixed;bottom:calc(58px + env(safe-area-inset-bottom));left:12px;right:12px;max-width:500px;margin:auto;display:flex;align-items:center;gap:8px;padding:10px 12px;border-radius:6px;background:#202529;color:white;font:14px/1.4 Arial,sans-serif;z-index:100000;box-shadow:0 2px 8px #0004';
    const label = document.createElement('span');
    label.textContent = message;
    label.style.flex = '1';
    panel.append(label);
    function button(title, action) {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = title;
      b.style.cssText = 'display:block;width:auto;background:none;border:0;box-shadow:none;padding:6px;min-height:44px;color:#b5ed70;font:bold 14px Arial;cursor:pointer';
      b.onclick = action;
      panel.append(b);
      return b;
    }
    if (retry) {
      const owner = current();
      pending = () => {
        dismiss();
        if (owner === current()) retry();
      };
      button(text('Réessayer','Retry'), pending);
    } else {
      timer = setTimeout(dismiss, 5000);
    }
    button('✕', dismiss).setAttribute('aria-label', text('Fermer','Close'));
    document.body.append(panel);
    notice = panel;
  }

  function offerRetry(url, retry) {
    if (!isRead(url) || !current()) return false;
    show(navigator.onLine
        ? text('Serveur inaccessible. Vérifiez la connexion.', 'Server unreachable. Check your connection.')
        : text('Ce contenu est indisponible hors connexion.', 'This content is unavailable offline.'), retry);
    return true;
  }

  function showDate(response) {
    const date = new Date(response.headers.get('X-SP-Saved'));
    show(text('Hors connexion · Copie du ', 'Offline · Saved on ') +
        date.toLocaleString(fr() ? 'fr-FR' : 'en', {dateStyle:'short',timeStyle:'short'}));
  }

  async function save(name, url, response) {
    // Persist neither session headers nor credentials on the cache key.
    const type = response.headers.get('Content-Type') || '';
    const cache = await caches.open(name);
    if (current() !== name) {
      await caches.delete(name);
      return;
    }
    await cache.put(url, new Response(response.body, {
      headers: {'Content-Type':type, 'X-SP-Saved':new Date().toISOString()}
    }));
    if (current() !== name) await caches.delete(name);
  }

  async function request(url, init) {
    const name = current();
    if (!name || init.method !== 'GET' || !isRead(url)) return fetch(url, init);
    const id = new URL(url, location.href).href;
    let response;
    try {
      response = await fetch(url, init);
    } catch (failure) {
      const local = await caches.match(id,{cacheName:name}).catch(() => null);
      if (!local || current() !== name) throw failure;
      showDate(local);
      return local;
    }
    if (name !== current()) throw new Error('Account changed');
    // HTTP errors, login redirects and partial responses are never offline copies.
    if ([401,403,404,410].includes(response.status) || response.redirected) {
      await caches.open(name).then(c => c.delete(id)).catch(() => {});
    } else if (response.status === 200 && /application\/json/i.test(response.headers.get('Content-Type'))) {
      try { await save(name, id, response.clone()); }
      catch (_) { /* Storage failure must not discard the network response. */ }
    }
    if (name !== current()) throw new Error('Account changed');
    return response;
  }

  async function store(url) {
    const name = current();
    if (!name) return;
    try {
      const u = new URL(url, location.href);
      if (u.origin !== location.origin || !u.pathname.startsWith('/silverpeas/attached_file/')) return;
      const response = await fetch(u.href);
      if (response.status === 200 && !response.redirected && !/text\/html/i.test(response.headers.get('Content-Type'))) {
        await save(name, u.href, response);
      }
    } catch (_) { /* Best effort prefetch. */ }
  }

  async function readFile(account, url) {
    if (!account || account !== current()) return null;
    const response = await caches.match(url,{cacheName:account});
    if (response?.status !== 200 || !response.headers.has('X-SP-Saved')) return null;
    const blob = await response.blob();
    return account === current() ? blob : null;
  }

  async function saveFile(account, url, blob) {
    const target = new URL(url, location.href);
    if (!account || account !== current() || target.origin !== location.origin ||
        !target.pathname.includes('/attached_file/') || /text\/html/i.test(blob.type)) return;
    await save(account, target.href, new Response(blob));
  }

  async function forgetFile(account, url) {
    if (account && account === current()) await (await caches.open(account)).delete(url);
  }

  // Navigating away cancels the last failed read. Never queue a submission.
  document.addEventListener('click', event => {
    if (notice && !notice.contains(event.target)) dismiss();
  }, true);
  window.addEventListener('popstate', dismiss);
  window.addEventListener('online', () => pending?.());
  window.addEventListener('storage', event => {
    if (selected && (event.key === key || event.key === null) && !current()) {
      selected = null;
      dismiss();
      // The other tab may still be signing out. Do not silently log in again.
      document.body.replaceChildren();
      show(text('La session a changé. Rechargez SPMobile.', 'Session changed. Reload SPMobile.'),
          () => location.reload());
    }
  });
  // GWT loads its compiled script inside an about:blank iframe. In some browsers
  // that frame can lose service worker control even when its parent is offline-ready.
  async function recoverModule(module) {
    if (module !== 'spmobile') return;
    const unavailable = () => show(text('Reconnectez-vous pour charger SPMobile.',
        'Reconnect to load SPMobile.'), () => location.reload());
    try {
      const frame = document.getElementById(module).contentDocument;
      const script = frame.querySelector('script[src$=".cache.js"]');
      const url = new URL(script.src);
      if (url.origin !== location.origin ||
          !/^\/silverpeas\/spmobile\/[A-F0-9]{32}\.cache\.js$/.test(url.pathname)) return unavailable();
      const names = await caches.keys();
      const cacheName = names.find(name => name.startsWith('spmobile-shell-v2-') &&
          name.endsWith(url.pathname.split('/').pop()));
      if (!cacheName) return unavailable();
      const copy = await caches.match(url.href, {cacheName});
      if (!copy || !/javascript/i.test(copy.headers.get('Content-Type'))) return unavailable();
      const retry = frame.createElement('script');
      retry.src = URL.createObjectURL(await copy.blob());
      retry.onload = () => URL.revokeObjectURL(retry.src);
      retry.onerror = () => { URL.revokeObjectURL(retry.src); unavailable(); };
      frame.body.append(retry);
    } catch (_) { unavailable(); }
  }

  window.spOffline = {select, clear, request, store, current, saveFile, readFile, forgetFile, offerRetry, recoverModule};
})();
