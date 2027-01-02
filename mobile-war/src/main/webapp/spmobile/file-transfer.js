/* Shared multipart transport for SPMobile. The caller owns the business fields and screen refresh. */
(() => {
  'use strict';
  let active, notice;
  const text = (key, value) => (window.labels['transfer.' + key] || '').replace('{0}', () => value);
  const setting = name => Number(window.params['transfer.' + name]);
  const icons = {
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
  function success(message) {
    const bar = notice = node(document.body, 'div', 'success', message);
    bar.setAttribute('role', 'status');
    bar.prepend(icon('done'));
    position(bar);
    setTimeout(() => bar.remove(), setting('successDurationMs'));
  }
  function size(bytes) {
    const i = bytes >= 1048576 ? 2 : bytes >= 1024 ? 1 : 0;
    return (bytes / Math.pow(1024, i)).toLocaleString(document.documentElement.lang || navigator.language,
        {maximumFractionDigits: 1}) + ' ' + text(['bytes','kb','mb'][i]);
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
    let xhr, delay, closed = false, processing = false, last = -Infinity;
    notice?.remove();
    const layer = node(document.body, 'dialog', 'layer');
    const panel = node(layer, 'section', 'panel');
    const heading = node(panel, 'div', 'heading');
    const symbol = node(heading, 'span', 'symbol');
    symbol.append(icon('upload'));
    node(heading, 'strong', 'name', oversized?.name || title);
    const cancel = node(heading, 'button', 'cancel');
    cancel.setAttribute('aria-label', text('cancel'));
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
    const warn = event => { if (xhr) { event.preventDefault(); event.returnValue = ''; } };
    function offline() {
      if (!xhr || processing) return;
      xhr.onabort = () => error('interrupted', true);
      xhr.abort();
    }
    function release() {
      closed = true;
      active = null;
      clearTimeout(delay);
      window.removeEventListener('offline', offline);
      window.removeEventListener('resize', place);
      window.removeEventListener('beforeunload', warn);
      layer.close();
      layer.remove();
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
    function action(label, callback) {
      const button = node(actions, 'button', 'action', text(label));
      button.onclick = callback;
      return button;
    }
    function error(key, uncertain = false) {
      clearTimeout(delay);
      xhr = null;
      panel.hidden = false;
      panel.classList.add('ft-error');
      track.hidden = cancel.hidden = true;
      symbol.replaceChildren(icon('error'));
      percent.textContent = '';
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
    layer.oncancel = e => e.preventDefault();
    window.addEventListener('offline', offline);
    window.addEventListener('resize', place);
    window.addEventListener('beforeunload', warn);
    place();
    panel.hidden = true;
    layer.showModal();
    delay = setTimeout(() => { panel.hidden = false; }, setting('progressDelayMs'));
    try { start(); } catch (_) { error('failed', true); }
    return active;
  }
  window.spTransfer = {send, busy: () => !!active};
})();
