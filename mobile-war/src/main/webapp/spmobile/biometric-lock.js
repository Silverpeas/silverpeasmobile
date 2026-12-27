(() => {
  'use strict';
  const key = 'authentification.biometrics.timeout';
  function parseDelay(value) {
    const seconds = Number(value);
    return /^\d+$/.test(String(value).trim()) && seconds <= 2147483647 ? seconds : -1;
  }
  const initial = parseDelay(window.params[key]);
  const values = String(window.params[key + '.values'] || '').split(',').map(parseDelay);
  const preferred = parseDelay(window.params[key + '.default']);
  const choices = [...new Set([...values, initial, preferred].filter(n => n >= 0))].sort((a,b) => a-b);
  window.spLockOptions = {
    choices,
    defaultDelay: preferred >= 0 ? preferred : (initial >= 0 ? initial : choices[0])
  };
  window.spLockDelay = () => {
    try {
      const value = localStorage.getItem('spmobile.lockDelay');
      if (value === '-1') return -1;
      const seconds = parseDelay(value);
      if (choices.includes(seconds)) return seconds;
    } catch (_) { /* Use the configured delay if storage is unavailable. */ }
    return initial;
  };

  window.spBiometricLock = (label, authenticate) => {
    let seconds;
    let hiddenAt = null;
    let pending = false;
    const root = document.documentElement;
    let required = registered();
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
      if (hiddenAt !== null) return;
      seconds = window.spLockDelay();
      if (!required && (seconds < 0 || !registered())) return;
      hiddenAt = Date.now();
      mask(true);
    }

    function resume() {
      if (document.hidden || hiddenAt === null) return;
      const elapsed = Date.now() - hiddenAt;
      hiddenAt = null;
      if (seconds >= 0 && (elapsed < 0 || elapsed >= seconds * 1000)) required = true;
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
