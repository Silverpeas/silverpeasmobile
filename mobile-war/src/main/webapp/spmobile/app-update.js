(() => {
  'use strict';
  const current = document.currentScript.dataset.version;
  if (String(window.params['update.notification.enabled']).trim().toLowerCase() === 'false' ||
      !current || !window.fetch) return;

  const seconds = Number(window.params['update.check.interval']);
  const interval = Number.isFinite(seconds) && seconds > 0 ? seconds * 1000 : 1800000;
  let offer, timer, request, pending, shown = false, next = 0;

  function blocked() {
    return document.hidden || !navigator.onLine ||
      document.querySelector('html[data-biometric-locked],body.csspinner,progress,.guard-unsaved .cke') ||
      window.spHasUnsavedChanges?.() ||
      Object.values(window.CKEDITOR?.instances || {}).some(editor =>
        editor.status === 'ready' && editor.checkDirty());
  }

  async function fetchVersion(controller) {
    const response = await fetch('/silverpeas/spmobile/spmobil.jsp?appVersion=true', {
      cache: 'no-store', redirect: 'error', signal: controller.signal
    });
    const version = response.ok && (await response.text()).trim();
    if (!version || !/^[a-f0-9]{64}$/.test(version)) throw Error('Invalid application version');
    return version;
  }

  async function check(reload = false) {
    clearTimeout(timer);
    if (!offer || request || shown || document.hidden || !navigator.onLine) return;
    if (reload || Date.now() >= next) {
      const controller = new AbortController();
      request = controller;
      const timeout = setTimeout(() => controller.abort(), 10000);
      pending = null;
      try {
        const version = await fetchVersion(controller);
        if (request !== controller) return;
        if (version !== current) pending = version;
      } catch (_) {
        // A temporary outage or a login redirect must never cause a reload.
      } finally {
        clearTimeout(timeout);
        if (request === controller) request = null;
      }
      if (!offer || controller.signal.aborted && request) return;
      next = Date.now() + interval;
    }
    if (!offer) return;
    if (pending && !blocked() && !document.querySelector('#snackbar.show, #snackbar.show-static')) {
      if (reload) {
        location.reload();
        return;
      }
      // Keep worker activation independent of the user's decision to reload the page.
      navigator.serviceWorker?.getRegistration().then(reg => reg?.update()).catch(() => {});
      shown = true;
      offer();
      return;
    }
    timer = setTimeout(() => check(), pending ? 3000 : Math.max(0, next - Date.now()));
  }

  function resume() { check(); }
  window.spUpdate = {
    async manual() {
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), 10000);
      try {
        const version = await fetchVersion(controller);
        if (version === current) return false;
        if (offer && !shown) {
          pending = version;
          next = Date.now() + interval;
          check();
        }
        return true;
      } finally {
        clearTimeout(timeout);
      }
    },
    start(callback) {
      if (offer) return;
      offer = callback;
      document.addEventListener('visibilitychange', resume);
      window.addEventListener('online', resume);
      window.addEventListener('pageshow', resume);
      check();
    },
    stop() {
      document.removeEventListener('visibilitychange', resume);
      window.removeEventListener('online', resume);
      window.removeEventListener('pageshow', resume);
      clearTimeout(timer);
      request?.abort();
      request = offer = pending = null;
      shown = false;
      next = 0;
    },
    answer(accept) {
      if (!shown) return;
      shown = false;
      pending = null;
      next = Date.now() + interval;
      // Let the confirmation close before checking the network and form state again.
      timer = setTimeout(() => check(accept), 0);
    }
  };
})();
