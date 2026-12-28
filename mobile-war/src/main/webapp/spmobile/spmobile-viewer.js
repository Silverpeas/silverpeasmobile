/* Adapt only the embedded GED viewer. PDF.js keeps ownership of its controls and document. */
(() => {
  const stylesheet = new URL('spmobile-viewer.css', document.currentScript.src).href;

  window.spMobileViewer = (frame, downloadable, enter, exit) => {
    const doc = frame.contentDocument;
    const host = frame.closest('.ged-file-page');
    if (!doc || !host || doc.getElementById('spFullscreen')) return;
    const byId = id => doc.getElementById(id);
    const bar = byId('toolbarViewer');
    const required = ['previous', 'next', 'pageNumber', 'numPages', 'viewFindButton', 'findbar'];
    if (!bar || !byId('viewerContainer') || !required.every(id => bar.contains(byId(id)))) return;

    // Leave the standard viewer intact if the stylesheet or the expected controls are missing.
    const style = doc.createElement('link');
    style.rel = 'stylesheet';
    style.href = stylesheet;
    style.onload = () => {
      if (!frame.isConnected || frame.contentDocument !== doc || byId('spFullscreen')) return;
      const find = byId('viewFindButton').parentElement;
      const pages = byId('numPages').parentElement;
      if (find === bar || pages === bar || !find.contains(byId('findbar')) || !pages.contains(byId('pageNumber'))) return;
      const button = doc.createElement('button');
      button.type = 'button';
      button.id = 'spFullscreen';
      const immersive = active => {
        host.classList.toggle('viewer-immersive', active);
        button.title = active ? exit : enter;
        button.setAttribute('aria-label', button.title);
        button.setAttribute('aria-pressed', String(active));
      };
      immersive(false);
      button.addEventListener('click', () => {
        if (host.classList.contains('viewer-immersive')) {
          immersive(false);
          if (document.fullscreenElement === host) document.exitFullscreen().catch(() => {});
        } else {
          // The CSS mode also works when the platform does not allow element fullscreen.
          immersive(true);
          if (document.fullscreenEnabled && host.requestFullscreen) {
            host.requestFullscreen().catch(() => {});
          }
        }
      });
      const changed = () => {
        if (document.fullscreenElement !== host) immersive(false);
      };
      document.addEventListener('fullscreenchange', changed);
      doc.defaultView.addEventListener('pagehide', () => {
        document.removeEventListener('fullscreenchange', changed);
        immersive(false);
      }, {once: true});
      doc.addEventListener('keydown', event => {
        if (event.key === 'Escape' && host.classList.contains('viewer-immersive') &&
            !document.fullscreenElement) immersive(false);
      });

      // Keep native handlers, state, localized labels and Silverpeas print restrictions.
      const print = byId('printButton');
      const controls = [find, byId('previous'), pages, byId('next')];
      if (downloadable && print && !print.hidden) controls.push(print);
      controls.push(button);
      controls.forEach(control => bar.appendChild(control));
      pages.classList.add('sp-page-count');
      byId('pageNumber').setAttribute('inputmode', 'numeric');
      doc.documentElement.classList.add('sp-mobile-viewer');
    };
    doc.head.appendChild(style);
  };
})();
