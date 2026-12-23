(function () {
  'use strict';

  window.showTicketLink = function (container, url, labels, onCopied) {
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

    add('div', labels.title).className = 'field-label';
    const link = add('a', url);
    link.href = url;
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    const status = add('span', '');
    status.setAttribute('role', 'status');
    button(labels.copy, async function () {
      try {
        await navigator.clipboard.writeText(url);
      } catch (error) {
        status.textContent = labels.manual;
        const selection = window.getSelection();
        if (selection) selection.selectAllChildren(link);
        return;
      }
      status.textContent = '';
      onCopied();
    });

    const data = {url};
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
