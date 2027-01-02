/* Shared file transfers for SPMobile. The caller owns the business fields and screen refresh. */
(() => {
  'use strict';
  let active, notice;
  const text = (key, value) => (window.labels['transfer.' + key] || '').replace('{0}', () => value);
  const setting = name => Number(window.params['transfer.' + name]);
  const icons = {
    down: 'M9 3h6v8h4l-7 7-7-7h4zM5 19h14v2H5z',
    offline: 'M2 3l19 19 1-1L3 2zM2 9l8 8v-3L5 9zm6-4q7-3 15 3l-2 2q-5-4-10-2zm4 5q4-1 7 2l-2 2zm-4 6 4 4 2-2-4-4z',
    upload: 'M5 18h14v2H5zM10 16h4V9h4l-6-6-6 6h4z',
    wait: 'M6 2h12v6l-4 4 4 4v6H6v-6l4-4-4-4zm2 2v3l4 4 4-4V4zm4 9-4 4v1h8v-1z',
    close: 'M6 4.6 12 10.6 18 4.6 19.4 6 13.4 12 19.4 18 18 19.4 12 13.4 6 19.4 4.6 18 10.6 12 4.6 6Z',
    error: 'M1 21h22L12 2zm12-3h-2v-2h2zm0-4h-2V9h2z',
    done: 'M9 16.2 4.8 12 3 13.8l6 6L21 7.8 19.2 6z'
  };
  function icon(type) {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    const path = document.createElementNS(svg.namespaceURI, 'path');
    path.setAttribute('d', icons[type]);
    svg.append(path);
    return svg;
  }
  function node(parent, tag, name, content) {
    const result = document.createElement(tag);
    result.className = 'ft-' + name;
    if (content) result.textContent = content;
    parent.append(result);
    return result;
  }
  function position(panel) {
    const footer = document.getElementById('navigation-footer');
    const visible = footer && getComputedStyle(footer).visibility !== 'hidden' &&
      !document.querySelector('#document-scan');
    panel.style.bottom = (visible ? footer.offsetHeight : 0) + 'px';
  }
  function success(message, type = 'done') {
    const bar = notice = node(document.body, 'div', 'success', message);
    bar.setAttribute('role', 'status');
    if (type !== 'done') bar.classList.add('ft-neutral');
    bar.prepend(icon(type));
    position(bar);
    setTimeout(() => bar.remove(), setting('successDurationMs'));
  }
  function size(bytes) {
    const i = bytes >= 1048576 ? 2 : bytes >= 1024 ? 1 : 0;
    return (bytes / Math.pow(1024, i)).toLocaleString(document.documentElement.lang || navigator.language,
        {maximumFractionDigits: 1}) + ' ' + text(['bytes','kb','mb'][i]);
  }
  function banner(title, direction) {
    notice?.remove();
    const layer = node(document.body, 'dialog', 'layer');
    const panel = node(layer, 'section', 'panel');
    const heading = node(panel, 'div', 'heading');
    const symbol = node(heading, 'span', 'symbol');
    symbol.append(icon(direction));
    node(heading, 'strong', 'name', title);
    const cancel = node(heading, 'button', 'cancel');
    cancel.setAttribute('aria-label', text(direction === 'down' ? 'stop' : 'cancel'));
    cancel.append(icon('close'));
    const track = node(panel, 'div', 'track');
    const bar = node(track, 'div', 'bar');
    const info = node(panel, 'div', 'info');
    const detail = node(info, 'span', 'detail', text('sending'));
    const percent = node(info, 'strong', 'percent');
    const actions = node(panel, 'div', 'actions');
    layer.setAttribute('aria-label', title);
    detail.setAttribute('role','status');
    const place = () => position(panel);
    function action(label, callback) {
      const button = node(actions, 'button', 'action', text(label));
      button.onclick = callback;
      return button;
    }
    layer.oncancel = e => e.preventDefault();
    window.addEventListener('resize', place);
    place();
    panel.hidden = true;
    layer.showModal();
    const delay = setTimeout(() => { panel.hidden = false; }, setting('progressDelayMs'));
    return {bar, detail, percent, cancel, symbol, action,
      error(type) {
        clearTimeout(delay);
        panel.hidden = false;
        panel.classList.add('ft-error');
        if (type === 'offline') panel.classList.add('ft-unavailable');
        track.hidden = cancel.hidden = true;
        symbol.replaceChildren(icon(type));
        percent.textContent = '';
      },
      remove() {
        clearTimeout(delay);
        window.removeEventListener('resize', place);
        layer.close();
        layer.remove();
      }
    };
  }
  function send(options) {
    if (active) {
      options.done(false);
      return;
    }
    const {url, data, session, bearer, stkn, verify, done} = options;
    const files = Array.from(data.values()).filter(v => typeof v !== 'string');
    const total = files.reduce((sum, file) => sum + file.size, 0);
    const title = files.length > 1 ? text('batch', files.length) : files[0]?.name || text('form');
    const maximum = Number(window.params['upload.maximum']);
    const oversized = files.find(f => f.size > maximum);
    const timeout = Number(window.params['upload.timeout']);
    let xhr, closed = false, processing = false, last = -Infinity;
    const ui = banner(oversized?.name || title, 'upload');
    const {bar, detail, percent, cancel, symbol, action} = ui;
    const warn = event => { if (xhr) { event.preventDefault(); event.returnValue = ''; } };
    function offline() {
      if (!xhr || processing) return;
      xhr.onabort = () => error('interrupted', true);
      xhr.abort();
    }
    function release() {
      closed = true;
      active = null;
      window.removeEventListener('offline', offline);
      window.removeEventListener('beforeunload', warn);
      ui.remove();
    }
    function finish(ok) {
      if (closed) return;
      release();
      done(ok);
      if (ok && options.success) {
        const key = files.length > 1 ? options.success + 'Many' : options.success;
        success(text(key, files.length));
      }
    }
    function error(key, uncertain = false) {
      xhr = null;
      ui.error('error');
      detail.textContent = text(key, size(maximum));
      const close = action('close', () => finish(false));
      if (uncertain && verify) {
        action('verify', () => { finish(false); verify(); });
      } else if (key === 'offline') {
        // No request has been sent. Retrying is safe even for creation and validation.
        action('retry', () => { release(); send(options); });
      }
      close.focus({preventScroll:true});
    }
    function progress(value) {
      bar.style.width = value + '%';
      percent.textContent = value + ' %';
      detail.textContent = size(total * value / 100) + ' ' + text('of') + ' ' + size(total);
    }
    function start() {
      if (oversized) return error('size');
      if (!navigator.onLine) return error('offline');
      const endpoint = new URL(url, location.href);
      if (endpoint.origin !== location.origin) return error('failed');
      const req = xhr = new XMLHttpRequest();
      req.open('POST', endpoint.href, true);
      req.timeout = Number.isSafeInteger(timeout) && timeout > 0 && timeout <= 0xffffffff ?
          timeout : setting('uploadTimeoutMs');
      req.setRequestHeader('X-Silverpeas-Session', session);
      if (bearer) req.setRequestHeader('Authorization', 'Bearer ' + bearer);
      if (stkn) req.setRequestHeader('X-STKN', stkn);
      if (total) progress(0);
      req.upload.onprogress = e => {
        if (processing || !e.lengthComputable || !e.total || !total) return;
        const now = performance.now();
        if (now - last < setting('progressRefreshMs')) return;
        last = now;
        progress(Math.min(99, Math.floor(100 * e.loaded / e.total)));
      };
      req.upload.onload = () => {
        processing = true;
        symbol.replaceChildren(icon('wait'));
        bar.style.width = '100%';
        cancel.hidden = true;
        detail.textContent = text('processing');
        percent.textContent = '';
      };
      req.onload = () => {
        const status = req.status;
        const reason = req.getResponseHeader('X-Upload-Rejection');
        if (reason === 'infected' || reason === 'unverified') return error(reason);
        if (status === 413) return error('rejectedSize');
        if (status === 415) return error('format');
        if (status === 403) return error('forbidden');
        if (status === 401 || (status === 200 && /text\/html/i.test(req.getResponseHeader('Content-Type')))) {
          return error('session');
        }
        if (status !== (options.expected || 200) ||
            (options.expectBoolean && req.responseText.trim() !== 'true')) return error('failed', true);
        finish(true);
      };
      req.onerror = () => error('interrupted', true);
      req.ontimeout = () => error('timeout', true);
      req.onabort = () => finish(false);
      req.send(data);
    }
    active = {abort() {
      if (closed) return;
      if (xhr) xhr.abort();
      finish(false);
    }};
    cancel.onclick = () => {
      if (!processing && xhr) {
        active.abort();
        success(text('cancelled'));
      }
    };
    window.addEventListener('offline', offline);
    window.addEventListener('beforeunload', warn);
    try { start(); } catch (_) { error('failed', true); }
    return active;
  }
  // Preserve the original user gesture for system downloads, especially on iOS.
  const bindings = new WeakMap();
  let lastNative = '', nativeAt = -Infinity;
  function maximum() {
    const configured = Number(window.params['download.managed.maxSize']);
    return Number.isSafeInteger(configured) && configured >= 0 ? configured : setting('managedBytes');
  }
  function bind(link, options) {
    if (bindings.has(link)) link.removeEventListener('click', bindings.get(link));
    if (options.ios) {
      link.target = '_blank';
      link.rel = 'noopener';
    } else link.download = options.name;
    const click = event => {
      if (event.defaultPrevented) return;
      const url = link.href;
      if (active || new URL(url).origin !== location.origin) return event.preventDefault();
      if (navigator.onLine && (!(options.size > 0) || options.size > maximum() ||
          !window.ReadableStream || !window.AbortController || !('download' in HTMLAnchorElement.prototype))) {
        const now = performance.now();
        if (lastNative === url && now - nativeAt < setting('repeatDelayMs')) return event.preventDefault();
        lastNative = url;
        nativeAt = now;
        notice?.remove();
        success(text('native'), 'down');
        return;
      }
      event.preventDefault();
      receive({...options, url});
    };
    bindings.set(link, click);
    link.addEventListener('click', click);
  }

  function deliver(blob, name) {
    const link = document.createElement('a');
    // Keep active document types from executing in the application origin.
    link.href = URL.createObjectURL(blob.slice(0, blob.size, 'application/octet-stream'));
    link.download = name;
    document.body.append(link);
    try { link.click(); }
    finally {
      link.remove();
      setTimeout(() => URL.revokeObjectURL(link.href), setting('objectUrlLifetimeMs'));
    }
  }

  async function receive(options, shared) {
    if (active) { shared?.(null); return; }
    const {url, name, cache} = options;
    const local = !navigator.onLine;
    const offline = window.spOffline?.current ? window.spOffline : null;
    const account = offline?.current();
    const ui = banner(name, 'down');
    const {bar, detail, percent, cancel, action} = ui;
    const controller = new AbortController();
    let closed = false, failure, timer;
    function stop(reason) {
      if (!failure && !closed) {
        failure = reason;
        controller.abort();
      }
    }
    const lost = () => stop('connection');
    function cleanup() {
      clearTimeout(timer);
      window.removeEventListener('offline', lost);
    }
    function close() {
      cleanup();
      closed = true;
      ui.remove();
      active = null;
    }
    function abort() {
      if (closed) return;
      controller.abort();
      close();
      shared?.(null);
    }
    active = {abort};
    cancel.onclick = () => { abort(); success(text('stopped'), 'close'); };
    function report(bytes, total) {
      const known = total > 0 && total >= bytes;
      bar.classList.toggle('ft-moving', !known);
      const value = known ? Math.min(99, Math.floor(100 * bytes / total)) : 0;
      bar.style.width = known ? value + '%' : '';
      percent.textContent = known ? value + ' %' : '';
      detail.textContent = known ? size(bytes) + ' ' + text('of') + ' ' + size(total) :
          bytes ? text('receivedBytes',size(bytes)) : text('receiving');
    }
    report(0, options.size);
    try {
      let blob;
      if (local) {
        if (cache && account) blob = await offline.readFile(account, url);
        if (!blob) throw new Error('unavailable');
      } else {
        window.addEventListener('offline', lost);
        const timeout = Number(window.params['download.timeout']);
        timer = setTimeout(() => stop('readTimeout'),
            Number.isSafeInteger(timeout) && timeout > 0 && timeout <= 0x7fffffff ?
                timeout : setting('downloadTimeoutMs'));
        const response = await fetch(url, {mode:'same-origin', credentials:'same-origin',
            redirect:'manual', cache:'no-store', signal:controller.signal});
        const type = response.headers.get('Content-Type') || '';
        if (response.status === 401 || response.type === 'opaqueredirect' || response.redirected)
          throw new Error('session');
        if (response.status === 403) throw new Error('forbidden');
        if ([404,410].includes(response.status)) throw new Error('missing');
        if (response.status !== 200) throw new Error('readFailed');
        if (!/^attachment\b/i.test(response.headers.get('Content-Disposition') || ''))
          throw new Error(/text\/html/i.test(type) ? 'session' : 'readFailed');
        const total = response.headers.get('Content-Encoding') ? 0 :
            Number(response.headers.get('Content-Length'));
        const limit = maximum();
        // Web Share needs a File. Let the browser back large blobs instead of accumulating chunks.
        if (shared && (options.size > limit || total > limit || !response.body)) {
          report(0,0);
          blob = await response.blob();
        } else {
          if (total > limit) throw new Error('changed');
          const reader = response.body.getReader();
          const chunks = [];
          let bytes = 0, last = -Infinity;
          for (;;) {
            const part = await reader.read();
            if (part.done) break;
            bytes += part.value.byteLength;
            if (bytes > limit) throw new Error('changed');
            chunks.push(part.value);
            const now = performance.now();
            if (now - last >= setting('progressRefreshMs')) {
              report(bytes, total);
              last = now;
            }
          }
          blob = new Blob(chunks, {type});
        }
        if (total && total !== blob.size) throw new Error('connection');
      }
      if (closed) return;
      if (failure) throw new Error(failure);
      if (account !== offline?.current()) throw new Error('session');
      if (shared) {
        const copy = new File([blob], name, {type:options.type || blob.type});
        if (!navigator.canShare({files:[copy]})) throw new Error('cannotShare');
        close();
        shared(copy);
      } else {
        deliver(blob, name);
        if (!local && cache && account) offline.saveFile(account, url, blob).catch(() => {});
        close();
        success(text(local ? 'local' : 'received'));
      }
    } catch (e) {
      if (closed) return;
      cleanup();
      controller.abort();
      const reason = failure || (local ? 'unavailable' :
          ['session','forbidden','missing','readFailed','changed','cannotShare'].includes(e.message) ?
              e.message : 'connection');
      if (account && cache && ['session','forbidden','missing'].includes(reason))
        offline.forgetFile(account, url).catch(() => {});
      ui.error(reason === 'unavailable' ? 'offline' : 'error');
      detail.textContent = text(reason);
      const dismiss = action('close', abort);
      if (['readFailed','readTimeout','connection'].includes(reason)) {
        action('retry', () => { close(); receive(options, shared); });
      }
      dismiss.focus({preventScroll:true});
    }
  }

  window.spTransfer = {send, bind, share:receive, busy: () => !!active};
})();
