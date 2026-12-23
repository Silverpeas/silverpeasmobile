(function () {
  'use strict';

  // Native refresh and the warning about losing edits are independent.
  if (String(window.params['pull.to.refresh.enabled']).trim().toLowerCase() !== 'true') {
    document.documentElement.classList.add('prevent-pull-refresh');
    // WebKit can still pull to refresh despite overscroll-behavior on the root.
    if (/iPad|iPhone|iPod/.test(navigator.userAgent) ||
        (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)) {
      guardPull();
    }
  }

  function guardPull() {
    let start;
    const capture = {capture: true, passive: true};
    function reset() {
      start = null;
      document.removeEventListener('touchmove', move, true);
    }
    function move(event) {
      if (!start || event.touches.length !== 1 || window.scrollY > 0) return reset();
      const finger = event.touches[0];
      const dx = Math.abs(finger.clientX - start.x);
      const dy = finger.clientY - start.y;
      if (dy < 0 || dx > dy) return reset();
      if (dy > 0 && event.cancelable) event.preventDefault();
    }
    document.addEventListener('touchstart', event => {
      reset();
      if (event.touches.length !== 1 || window.scrollY > 0) return;
      const finger = event.touches[0];
      // Leave system back/forward swipes and zoomed pages alone.
      if (finger.clientX < 24 || finger.clientX > window.innerWidth - 24 ||
          (window.visualViewport && window.visualViewport.scale > 1)) return;
      for (let node = event.target; node && node !== document.documentElement; node = node.parentElement) {
        if (node.scrollTop > 0 && node.scrollHeight > node.clientHeight &&
            /^(auto|scroll)$/.test(getComputedStyle(node).overflowY)) return;
      }
      start = {x: finger.clientX, y: finger.clientY};
      document.addEventListener('touchmove', move, {capture: true, passive: false});
    }, capture);
    document.addEventListener('touchend', reset, capture);
    document.addEventListener('touchcancel', reset, capture);
  }

  // GWT detaches the current page on navigation. Keep initial values only in
  // memory, so a dirty page can be recognized again after an internal back.
  const initial = new WeakMap();
  const changed = new WeakSet();
  const selector = '.guard-unsaved :is(input,textarea,select):not([type=hidden],[type=password],[type=search])';

  function value(field) {
    if (field.type === 'checkbox' || field.type === 'radio') return field.checked;
    if (field.multiple && field.options) return JSON.stringify(Array.from(field.selectedOptions, o => o.value));
    return field.value;
  }

  function remember(event) {
    const field = event.target;
    if (field.matches(selector) && !initial.has(field)) initial.set(field, value(field));
  }

  function dirty() {
    for (const field of document.querySelectorAll(selector)) {
      if (changed.has(field) && initial.get(field) !== value(field)) return true;
    }
    return false;
  }

  window.spHasUnsavedChanges = dirty;

  function warn(event) {
    if (!dirty()) return;
    event.preventDefault();
    event.returnValue = true;
  }

  function update() {
    if (dirty()) window.addEventListener('beforeunload', warn);
    else window.removeEventListener('beforeunload', warn);
  }

  function edit(event) {
    const field = event.target;
    if (!field.matches(selector)) return;
    if (!initial.has(field)) initial.set(field, field.defaultValue);
    if (initial.get(field) === value(field)) changed.delete(field);
    else changed.add(field);
    update();
  }

  for (const type of ['focusin', 'pointerdown', 'beforeinput']) document.addEventListener(type, remember, true);
  for (const type of ['input', 'change']) document.addEventListener(type, edit, true);

  // Re-evaluate only when a form or its fields are attached or detached.
  const observer = new MutationObserver(records => {
    const controls = '.guard-unsaved,input,textarea,select';
    for (const record of records) {
      for (const node of [...record.addedNodes, ...record.removedNodes]) {
        if (node.nodeType === 1 && (node.matches(controls) || node.querySelector(controls))) {
          update();
          return;
        }
      }
    }
  });
  document.addEventListener('DOMContentLoaded', () => {
    observer.observe(document.body, {childList: true, subtree: true});
  });
})();
