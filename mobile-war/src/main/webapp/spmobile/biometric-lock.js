(() => {
  'use strict';
  window.spBiometricLock = (label, authenticate) => {
    const seconds = Number(window.params['authentification.biometrics.timeout']);
    const watch = Number.isFinite(seconds) && seconds >= 0;
    let hiddenAt = null;
    let pending = false;
    let required = registered();
    const root = document.documentElement;
    const retry = document.createElement('button');
    retry.id = 'sp-biometric-retry';
    retry.type = 'button';
    retry.textContent = label;
    retry.addEventListener('click', request);

    function registered() {
      try {
        return localStorage.getItem('localCredential') !== null;
      } catch (_) {
        return root.hasAttribute('data-biometric-locked');
      }
    }

    function mask(locked) {
      root.toggleAttribute('data-biometric-locked', locked);
      document.body.toggleAttribute('inert', locked);
      if (!locked) retry.remove();
    }

    function request() {
      if (pending || document.hidden || !required) return;
      pending = true;
      retry.remove();
      try {
        authenticate();
      } catch (_) {
        window.spUnlockResult(false);
      }
    }

    window.spUnlockResult = success => {
      if (!pending) return;
      pending = false;
      if (success && !document.hidden && hiddenAt === null) {
        required = false;
        mask(false);
      } else {
        // Keep the action outside the blurred, inert application.
        root.appendChild(retry);
        retry.focus();
      }
    };

    function hide() {
      if (hiddenAt !== null || (!required && (!watch || !registered()))) return;
      hiddenAt = Date.now();
      mask(true);
    }

    function resume() {
      if (document.hidden || hiddenAt === null) return;
      const elapsed = Date.now() - hiddenAt;
      hiddenAt = null;
      if (watch && (elapsed < 0 || elapsed >= seconds * 1000)) required = true;
      mask(required);
      if (required && !retry.isConnected) request();
    }

    document.addEventListener('visibilitychange', () => document.hidden ? hide() : resume());
    window.addEventListener('pagehide', hide);
    window.addEventListener('pageshow', resume);
    if (required) {
      mask(true);
      if (document.hidden) hide();
      else request();
    }
  };
})();
