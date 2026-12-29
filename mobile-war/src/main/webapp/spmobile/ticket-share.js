(function () {
  'use strict';

  // Same character groups as Silverpeas' sharing form.
  window.generateTicketCode = function (length) {
    const groups = ['abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ',
      '0123456789', Array.from({length: 94}, (_, i) => String.fromCharCode(i + 33))
        .filter(c => !/[a-z0-9]/i.test(c)).join('')];
    if (!Number.isSafeInteger(length) || length < groups.length) return "";
    const alphabet = groups.join('');
    const byte = new Uint8Array(1);
    function pick(size) {
      do {
        window.crypto.getRandomValues(byte);
      } while (byte[0] >= 256 - (256 % size));
      return byte[0] % size;
    }
    const result = groups.map(group => group[pick(group.length)]);
    while (result.length < length) result.push(alphabet[pick(alphabet.length)]);
    for (let i = result.length - 1; i > 0; i--) {
      const index = pick(i + 1);
      [result[i], result[index]] = [result[index], result[i]];
    }
    return result.join('');
  };

  window.copyTicketCode = async function (input, error, manual, onCopied) {
    try {
      await navigator.clipboard.writeText(input.value);
    } catch (e) {
      input.focus();
      input.select();
      error.textContent = manual;
      return;
    }
    error.textContent = '';
    onCopied();
  };

  window.showTicketLink = function (container, value, labels, onCopied, isCode = false) {
    const panel = document.createElement('section');
    panel.className = 'field-link-share ticket-link';
    panel.setAttribute('aria-label', labels.title);
    function add(tag, text) {
      const element = document.createElement(tag);
      element.textContent = text;
      panel.appendChild(element);
      return element;
    }
    function button(label, action) {
      const control = add('button', label);
      control.type = 'button';
      control.className = 'btn-validate ui-link';
      control.onclick = action;
    }

    let link;
    if (!labels.actionsOnly) {
      add('div', labels.title).className = 'field-label';
      link = add(isCode ? 'code' : 'a', value);
      if (isCode) {
        add('p', labels.hint);
      } else {
        link.href = value;
        link.target = '_blank';
        link.rel = 'noopener noreferrer';
      }
    }
    const status = add('span', '');
    status.setAttribute('role', 'status');
    button(labels.copy, async function () {
      try {
        await navigator.clipboard.writeText(value);
      } catch (error) {
        status.textContent = labels.manual;
        if (!link) return;
        const selection = window.getSelection();
        if (selection) selection.selectAllChildren(link);
        return;
      }
      status.textContent = '';
      onCopied();
    });

    const data = isCode ? {text: value} : {url: value};
    let supported = typeof navigator.share === 'function';
    if (supported && navigator.canShare) {
      try {
        supported = navigator.canShare(data);
      } catch (error) {
        supported = false;
      }
    }
    if (supported) {
      button(labels.share, async function () {
        status.textContent = '';
        try {
          await navigator.share(data);
        } catch (error) {
          if (error.name !== 'AbortError') status.textContent = labels.failed;
        }
      });
    }
    container.appendChild(panel);
  };
})();
