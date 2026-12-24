/* SPMobile - AGPL-3.0-or-later */
(() => {
  'use strict';
  const base = document.currentScript.src;
  const fr = {
    title: 'Numériser un document', photo: 'Prendre une photo', gallery: 'Galerie',
    name: 'Nom du document', page: 'Page', edit: 'Recadrer', rotate: 'Tourner',
    create: 'Créer la publication', save: 'Enregistrer le PDF', ok: 'Valider', cancel: 'Annuler', back: 'Retour',
    remove: 'Supprimer', up: 'Remonter', down: 'Descendre', busy: 'Traitement…',
    discard: 'Abandonner la numérisation ?', max: 'Nombre maximal de pages atteint',
    read: 'Image illisible. Essayez une autre photo.', hint: 'Ajustez les quatre coins.',
    error: 'Échec de l’enregistrement. Vérifiez la connexion et réessayez.',
    size: 'Le PDF dépasse la taille maximale autorisée.', refused: 'Fichier refusé par Silverpeas.',
    auto: 'Auto', reset: 'Photo entière', preview: 'Aperçu', result: 'Aperçu du document',
    manual: 'Contours incertains. Ajustez les coins.', color: 'Couleur', gray: 'Gris',
    bw: 'Noir et blanc', contrast: 'Contraste +', filter: 'Rendu',
    unit: 'Mo', empty: 'Photographiez une page ou importez des images de votre galerie.'
  };
  const en = {
    title: 'Scan a document', photo: 'Take a photo', gallery: 'Gallery',
    name: 'Document name', page: 'Page', edit: 'Crop', rotate: 'Rotate',
    create: 'Create publication', save: 'Save PDF', ok: 'Apply', cancel: 'Cancel', back: 'Back',
    remove: 'Delete', up: 'Move up', down: 'Move down', busy: 'Processing…',
    discard: 'Discard this scan?', max: 'Page limit reached',
    read: 'Cannot read this image. Try another photo.', hint: 'Adjust the four corners.',
    error: 'Save failed. Check your connection and try again.',
    size: 'The PDF is too large.', refused: 'File rejected by Silverpeas.',
    auto: 'Auto', reset: 'Full photo', preview: 'Preview', result: 'Document preview',
    manual: 'No clear outline. Adjust the corners.', color: 'Color', gray: 'Grayscale',
    bw: 'Black and white', contrast: 'Contrast +', filter: 'Filter',
    unit: 'MB', empty: 'Take a photo or import images from your gallery.'
  };

  const cross = (a,b,c) => (b.x-a.x)*(c.y-a.y) - (b.y-a.y)*(c.x-a.x);
  const length = (a,b) => Math.hypot(a.x-b.x, a.y-b.y);
  const gray = (pixels,i) => (77*pixels[i] + 150*pixels[i+1] + 29*pixels[i+2]) >> 8;
  const clamp = (n,max) => Math.max(0, Math.min(n,max));

  function valid(points, area) {
    return points.every((p,i) => cross(p, points[(i+1)%4], points[(i+2)%4]) > area * .005);
  }

  // Convex hull of the foreground, simplified to its four most prominent vertices.
  function corners(points) {
    function half(sequence) {
      const out = [];
      for (const p of sequence) {
        while (out.length > 1 && cross(out[out.length-2],out[out.length-1],p) <= 0) out.pop();
        out.push(p);
      }
      out.pop();
      return out;
    }
    points.sort((a,b) => a.x-b.x || a.y-b.y);
    const hull = half(points).concat(half(points.reverse()));
    while (hull.length > 4) {
      const areas = hull.map((p,i) => cross(hull[(i+hull.length-1)%hull.length],p,hull[(i+1)%hull.length]));
      hull.splice(areas.indexOf(Math.min(...areas)),1);
    }
    if (hull.length !== 4) return null;
    const scores = hull.map(p => p.x+p.y);
    const start = scores.indexOf(Math.min(...scores));
    return hull.slice(start).concat(hull.slice(0,start));
  }

  // Fit each edge to nearby boundary samples so pixel stair-steps don't move corners inward.
  function refine(points, outline, w, h) {
    const lines = points.map((a,i) => {
      const b = points[(i+1)%4], len = length(a,b);
      const ux = (b.x-a.x)/len, uy = (b.y-a.y)/len;
      let n=0, sx=0, sy=0, xx=0, xy=0;
      for (const p of outline) {
        const x = (p.x-a.x)*ux+(p.y-a.y)*uy;
        const y = cross(a,b,p)/len;
        if (x<0 || x>len || Math.abs(y)>Math.max(4,len*.05)) continue;
        n++; sx+=x; sy+=y; xx+=x*x; xy+=x*y;
      }
      if (n < len*.45 || n*xx <= sx*sx) return [a,b];
      const slope = (n*xy-sx*sy)/(n*xx-sx*sx);
      const shift = (sy-slope*sx)/n;
      return [0,len].map(x => ({x:a.x+x*ux-(shift+slope*x)*uy,
        y:a.y+x*uy+(shift+slope*x)*ux}));
    });
    const result = lines.map(([a,b],i) => {
      const [c,d] = lines[(i+3)%4];
      const t = cross(c,d,a)/(cross(c,d,a)-cross(c,d,b));
      const p = {x:clamp(a.x+t*(b.x-a.x),w-1),y:clamp(a.y+t*(b.y-a.y),h-1)};
      return length(p,points[i]) < Math.min(w,h)*.08 ? p : points[i];
    });
    return valid(result,w*h) ? result : points;
  }

  function detect(source) {
    // Limit detection cost independently of camera resolution.
    const scale = Math.min(1, 360 / Math.max(source.width,source.height));
    const small = document.createElement('canvas');
    const w = small.width = Math.max(1, Math.round(source.width*scale));
    const h = small.height = Math.max(1, Math.round(source.height*scale));
    const ctx = small.getContext('2d');
    ctx.drawImage(source,0,0,w,h);
    const pixels = ctx.getImageData(0,0,w,h).data;
    const n = w*h, light = new Uint8Array(n), hist = new Uint32Array(256);
    let sum = 0;
    for (let i=0; i<n; i++) {
      light[i] = gray(pixels,i*4);
      sum += light[i];
      hist[light[i]]++;
    }
    // Otsu threshold. Ignore low contrast scenes and uniform backgrounds.
    let count = 0, total = 0, best = 0, threshold = 0;
    for (let i=0; i<256; i++) {
      count += hist[i];
      total += i*hist[i];
      if (!count || count === n) continue;
      const delta = (sum-total)/(n-count) - total/count;
      const score = count*(n-count)*delta*delta;
      if (delta > 25 && score > best) { best = score; threshold = i; }
    }
    if (!best) return null;
    const mask = light.map(v => v > threshold ? 1 : 0);
    const queue = new Int32Array(n);
    let largest = n*.12, outline;
    for (let i=0; i<n; i++) {
      if (mask[i] !== 1) continue;
      let end = 0;
      const boundary = [];
      function visit(k) {
        if (mask[k] === 1) { mask[k] = 2; queue[end++] = k; }
      }
      visit(i);
      for (let j=0; j<end; j++) {
        const k = queue[j], x = k%w, y = Math.floor(k/w);
        if (!x || !y || x===w-1 || y===h-1 || !mask[k-1] || !mask[k+1] || !mask[k-w] || !mask[k+w])
          boundary.push({x,y});
        if (x) visit(k-1);
        if (x<w-1) visit(k+1);
        if (y) visit(k-w);
        if (y<h-1) visit(k+w);
      }
      if (end > largest) { largest = end; outline = boundary; }
    }
    if (!outline) return null;
    const p = corners(outline);
    if (!p || !valid(p,n)) return null;
    const area = (cross(p[0],p[1],p[2])+cross(p[0],p[2],p[3]))/2;
    if (area > n*.94 || largest < area*.62 || largest > area*1.12) return null;
    return refine(p,outline,w,h).map(({x,y}) => ({x: (x+.5)*source.width/w, y: (y+.5)*source.height/h}));
  }

  function filter(data, mode, contrast) {
    if (!contrast && mode === 'color') return;
    const hist = new Uint32Array(256);
    for (let i=0; i<data.length; i+=4) hist[gray(data,i)]++;
    let low = 0, high = 255, dark = 0, bright = 0;
    const tail = data.length/400;
    while (dark + hist[low] < tail) dark += hist[low++];
    while (bright + hist[high] < tail) bright += hist[high--];
    contrast = contrast && high-low > 12;
    const gain = contrast ? Math.min(2.5, 255/Math.max(1,high-low)) : 1;
    const offset = contrast ? 255-high*gain : 0;
    for (let i=0; i<data.length; i+=4) {
      const l = gray(data,i);
      if (mode === 'color') {
        for (let k=i; k<i+3; k++) data[k] = data[k]*gain+offset;
      } else {
        const value = mode === 'bw' ? (l < high - Math.max(18,(high-low)*.38) ? 0 : 255) : l*gain+offset;
        data[i] = data[i+1] = data[i+2] = value;
      }
    }
  }

  // Inverse projective mapping from the unit square to the four source corners.
  function rectify(source, points, max, mode, contrast) {
    const [a,b,c,d] = points;
    const width = Math.max(length(a,b),length(c,d)), height = Math.max(length(a,d),length(b,c));
    const scale = Math.min(1,max/Math.max(width,height));
    const canvas = document.createElement('canvas');
    const w = canvas.width = Math.max(1,Math.round(width*scale));
    const h = canvas.height = Math.max(1,Math.round(height*scale));
    const ctx = canvas.getContext('2d');
    const out = ctx.createImageData(w,h);
    const image = source.getContext('2d').getImageData(0,0,source.width,source.height).data;
    const dx = a.x-b.x+c.x-d.x, dy = a.y-b.y+c.y-d.y;
    const det = cross(c,b,d);
    const g = (dx*(d.y-c.y)-dy*(d.x-c.x))/det;
    const k = ((b.x-c.x)*dy-(b.y-c.y)*dx)/det;
    const stride = source.width*4;
    for (let y=0, i=0; y<h; y++) {
      const v = (y+.5)/h;
      for (let x=0; x<w; x++, i+=4) {
        const u = (x+.5)/w, z = 1+g*u+k*v;
        const s = (1+g)*u/z, t = (1+k)*v/z;
        const sx = clamp(a.x+(b.x-a.x)*s+(d.x-a.x)*t-.5,source.width-1);
        const sy = clamp(a.y+(b.y-a.y)*s+(d.y-a.y)*t-.5,source.height-1);
        const x0 = Math.floor(sx), y0 = Math.floor(sy);
        const fx = sx-x0, fy = sy-y0;
        const p = y0*stride+x0*4, q = x0+1<source.width ? p+4 : p;
        const step = y0+1<source.height ? stride : 0;
        for (let j=0; j<3; j++) {
          out.data[i+j] = (1-fy)*((1-fx)*image[p+j]+fx*image[q+j]) +
            fy*((1-fx)*image[p+step+j]+fx*image[q+step+j]);
        }
        out.data[i+3] = 255;
      }
    }
    filter(out.data,mode,contrast);
    ctx.putImageData(out,0,0);
    return canvas;
  }

  function options(settings) {
    function number(key, fallback, max) {
      const n = Number(settings['document.scan.' + key]);
      return n > 0 && n <= max && (max === 1 || Number.isInteger(n)) ? n : fallback;
    }
    return {limit: number('maxPages', 20, 200), edge: number('maxImageSize', 2000, 4096),
      quality: number('quality', 0.8, 1)};
  }

  function defaultName(date) {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
    return 'Scan_' + local.toISOString().slice(0, 19).replace(/[-:]/g, '').replace('T', '_');
  }

  async function pdf(pages) {
    if (!window.PDFLib) {
      await new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.onload = resolve;
        script.onerror = reject;
        script.src = new URL('pdf-lib/pdf-lib.min.js', base);
        document.head.append(script);
      });
    }
    const doc = await window.PDFLib.PDFDocument.create();
    for (const {blob} of pages) {
      const image = await doc.embedJpg(await blob.arrayBuffer());
      const a4 = window.PDFLib.PageSizes.A4;
      const [w, h] = image.width > image.height ? [...a4].reverse() : a4;
      const {width, height} = image.scaleToFit(w, h);
      doc.addPage([w, h]).drawImage(image, {width, height, x: (w-width)/2, y: (h-height)/2});
    }
    return new Blob([await doc.save()], {type: 'application/pdf'});
  }

  async function jpeg(canvas, quality) {
    try {
      return await new Promise((resolve, reject) => canvas.toBlob(
        blob => blob ? resolve(blob) : reject(new Error('JPEG')), 'image/jpeg', quality));
    } finally {
      canvas.width = canvas.height = 0;
    }
  }

  async function read(file, edge, quality) {
    const img = new Image();
    img.src = URL.createObjectURL(file);
    try {
      await img.decode();
      const scale = Math.min(1, edge / Math.max(img.naturalWidth, img.naturalHeight));
      const canvas = document.createElement('canvas');
      canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
      canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
      const ctx = canvas.getContext('2d');
      ctx.fillStyle = 'white';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
      return await jpeg(canvas, quality);
    } finally {
      URL.revokeObjectURL(img.src);
    }
  }

  window.openDocumentScanner = (settings, language, componentId, locationId, url, token, saved, createPublication = false) => {
    if (document.getElementById('document-scan')) return;
    const t = language === 'fr' ? fr : en;
    const {limit, edge, quality} = options(settings);
    const pages = [];
    let busy = false, editing, dragged;
    const screen = document.createElement('section');
    screen.id = 'document-scan';
    screen.innerHTML = `
      <header><button data-act="back" aria-label="${t.back}"><span class="ui-btn-right back" aria-hidden="true"></span></button><h1>${t.title}</h1></header>
      <div role="alert"></div>
      <main>
        <label>${t.name}<input type="text" maxlength="120" autocomplete="off"></label>
        <div class="sources">
          <button data-act="photo">${t.photo}</button><button data-act="gallery">${t.gallery}</button>
          <input hidden type="file" accept="image/*" capture="environment">
          <input hidden type="file" accept="image/*" multiple>
        </div>
        <div class="summary" aria-live="polite"></div><ol></ol>
      </main>
      <div class="editor" hidden><p>${t.hint}</p><div class="picture"><canvas></canvas></div>
        <div class="tools"><button data-act="auto">${t.auto}</button><button data-act="reset">${t.reset}</button>
          <button data-act="preview">${t.preview}</button></div>
        <div class="tools"><select aria-label="${t.filter}"><option value="color">${t.color}</option>
          <option value="gray">${t.gray}</option><option value="bw">${t.bw}</option></select>
          <label><input type="checkbox"> ${t.contrast}</label></div></div>
      <footer><button data-act="save">${createPublication ? t.create : t.save}</button>
        <button data-act="cancel">${t.cancel}</button><button data-act="rotate">↻ ${t.rotate}</button>
        <button data-act="ok">${t.ok}</button></footer>`;
    document.body.append(screen);
    const find = selector => screen.querySelector(selector);
    const action = key => find('[data-act="' + key + '"]');
    const name = find('input');
    name.value = defaultName(new Date());
    const list = find('ol'), message = find('[role=alert]');
    const filename = () => name.value.replace(/[\\/:*?"<>|\x00-\x1f]/g, '_').trim()
      .replace(/(\.pdf)+$/i, '').replace(/^[. ]+|[. ]+$/g, '');

    function update() {
      find('main').hidden = !!editing;
      find('.editor').hidden = !editing;
      screen.querySelectorAll('button').forEach(button => button.disabled = busy);
      for (const key of ['cancel', 'rotate', 'ok']) action(key).hidden = !editing;
      action('save').hidden = !!editing;
      action('save').disabled = busy || !pages.length || !filename();
      action('ok').disabled = action('rotate').disabled = busy || !source;
      action('photo').disabled = action('gallery').disabled = busy || pages.length >= limit;
      name.disabled = busy;
      list.querySelectorAll('li').forEach((li, i) => {
        li.querySelector('[data-act=up]').disabled = busy || i === 0;
        li.querySelector('[data-act=down]').disabled = busy || i === pages.length - 1;
      });
    }

    function render() {
      const size = pages.reduce((sum, p) => sum + p.blob.size, 0);
      find('.summary').textContent = pages.length ?
        pages.length + ' / ' + limit + ' · ≈ ' + (size / 1e6).toLocaleString(language,
          {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' ' + t.unit : t.empty;
      list.replaceChildren();
      pages.forEach(({src}, i) => {
        const row = document.createElement('li');
        row.draggable = true;
        row.innerHTML = `<button data-act="edit"><img draggable="false" alt="">
          <span>${t.page} ${i+1}<small>${t.edit}</small></span></button>
          <button data-act="up" aria-label="${t.up} – ${t.page} ${i+1}"></button>
          <button data-act="down" aria-label="${t.down} – ${t.page} ${i+1}"></button>
          <button data-act="remove" aria-label="${t.remove} – ${t.page} ${i+1}"></button>`;
        row.querySelector('img').src = src;
        list.append(row);
      });
      update();
    }

    function move(from, to) {
      if (!busy && Number.isInteger(from) && from >= 0 && to >= 0 && to < pages.length && from !== to) {
        pages.splice(to, 0, pages.splice(from, 1)[0]);
        render();
      }
    }
    const index = el => [...list.children].indexOf(el?.closest('li'));
    list.ondragstart = e => {
      dragged = index(e.target);
      e.dataTransfer.setData('text/plain', String(dragged));
    };
    list.ondragover = e => e.preventDefault();
    list.ondrop = e => { e.preventDefault(); move(dragged, index(e.target)); };
    list.ondragend = () => { dragged = null; };

    // Touch drag from the thumbnail. Keep the rest of the list scrollable.
    let touch;
    list.onpointerdown = e => {
      if (e.pointerType === 'mouse' || !e.target.matches('img') || busy) return;
      touch = {from: index(e.target), y: e.clientY};
      e.target.setPointerCapture(e.pointerId);
    };
    list.onpointermove = e => {
      if (!touch) return;
      const row = list.children[touch.from];
      row.style.transform = 'translateY(' + (e.clientY - touch.y) + 'px)';
      row.style.pointerEvents = 'none';
    };
    list.onpointercancel = () => { if (touch) render(); touch = null; };
    list.onpointerup = e => {
      if (!touch) return;
      const {from, y} = touch;
      touch = null;
      const row = list.children[from];
      row.style.transform = row.style.pointerEvents = '';
      if (Math.abs(e.clientY - y) > 10) {
        move(from, index(document.elementFromPoint(e.clientX, e.clientY)));
        if (row.isConnected) render();
      }
    };

    const picture = find('.picture'), mode = find('select'), contrast = find('[type=checkbox]');
    let source, points, preview, turns, drag;
    const full = () => [{x:0,y:0},{x:source.width,y:0},
      {x:source.width,y:source.height},{x:0,y:source.height}];

    function draw() {
      if (!source) return;
      const canvas = find('.picture canvas');
      const w = canvas.width = Math.max(1,picture.clientWidth*2);
      const h = canvas.height = Math.max(1,picture.clientHeight*2);
      const ctx = canvas.getContext('2d');
      const image = preview ? rectify(source,points,800,mode.value,contrast.checked) : source;
      const scale = Math.min((w-48)/image.width,(h-48)/image.height);
      const x = (w-image.width*scale)/2, y = (h-image.height*scale)/2;
      ctx.drawImage(image,x,y,image.width*scale,image.height*scale);
      find('.editor p').textContent = preview ? t.result : t.hint;
      action('preview').textContent = preview ? t.edit : t.preview;
      for (const key of ['auto','reset']) action(key).hidden = preview;
      if (preview) { image.width = image.height = 0; return; }
      canvas.mapping = {x,y,scale};
      ctx.beginPath();
      ctx.rect(0,0,w,h);
      points.forEach((p,i) => ctx[i ? 'lineTo' : 'moveTo'](x+p.x*scale,y+p.y*scale));
      ctx.closePath();
      ctx.fillStyle = 'rgba(0,0,0,.52)';
      ctx.fill('evenodd');
      ctx.strokeStyle = '#7eb73b';
      ctx.lineWidth = 5;
      ctx.stroke();
      for (const p of points) {
        ctx.beginPath();
        ctx.arc(x+p.x*scale,y+p.y*scale,17,0,2*Math.PI);
        ctx.fillStyle = '#7eb73b';
        ctx.fill();
        ctx.strokeStyle = 'white';
        ctx.lineWidth = 3;
        ctx.stroke();
      }
    }

    const canvas = find('.picture canvas');
    const observer = new ResizeObserver(draw);
    canvas.onpointerdown = e => {
      if (preview || busy || drag) return;
      const {x,y,scale} = canvas.mapping;
      const distances = points.map(p => Math.hypot(x+p.x*scale-e.offsetX*2,y+p.y*scale-e.offsetY*2));
      const min = Math.min(...distances);
      if (min > 60) return;
      const i = distances.indexOf(min);
      drag = {i, id:e.pointerId, x:e.clientX, y:e.clientY, start:points[i]};
      canvas.setPointerCapture(e.pointerId);
    };
    canvas.onpointermove = e => {
      if (drag?.id !== e.pointerId || busy) return;
      const factor = 2/canvas.mapping.scale;
      const next = points.slice();
      next[drag.i] = {x:clamp(drag.start.x+(e.clientX-drag.x)*factor,source.width),
        y:clamp(drag.start.y+(e.clientY-drag.y)*factor,source.height)};
      if (valid(next,source.width*source.height)) { points = next; draw(); }
    };
    canvas.onlostpointercapture = () => { drag = null; };
    mode.onchange = contrast.onchange = () => {
      contrast.disabled = mode.value === 'bw';
      preview = true;
      draw();
    };

    function rotate() {
      const next = document.createElement('canvas');
      next.width = source.height;
      next.height = source.width;
      const ctx = next.getContext('2d');
      ctx.translate(next.width,0);
      ctx.rotate(Math.PI/2);
      ctx.drawImage(source,0,0);
      source.width = source.height = 0;
      source = next;
      points = points.map(p => ({x:next.width-p.y,y:p.x}));
      points.unshift(points.pop());
      turns = (turns+1)%4;
    }

    function auto() {
      const found = detect(source);
      points = found || full();
      message.textContent = found ? '' : t.manual;
    }

    function finishEdit() {
      observer.disconnect();
      if (source) source.width = source.height = 0;
      canvas.width = canvas.height = 0;
      source = editing = drag = null;
      render();
    }

    async function edit(page) {
      const img = new Image();
      img.src = URL.createObjectURL(page.original);
      try {
        await img.decode();
        source = document.createElement('canvas');
        source.width = img.naturalWidth;
        source.height = img.naturalHeight;
        source.getContext('2d', {willReadFrequently:true}).drawImage(img,0,0);
        editing = page;
        preview = false;
        turns = 0;
        points = full();
        mode.value = page.mode || 'color';
        contrast.checked = !!page.contrast;
        contrast.disabled = mode.value === 'bw';
        if (page.points) {
          for (let i=0; i<page.turns; i++) rotate();
          points = page.points;
        } else auto();
        update();
        observer.observe(picture);
        draw();
        return message.textContent === t.manual ? t.manual : '';
      } finally {
        URL.revokeObjectURL(img.src);
      }
    }

    async function run(work, error) {
      busy = true;
      message.textContent = t.busy;
      update();
      try {
        message.textContent = await work() || '';
      } catch {
        message.textContent = error;
      } finally {
        busy = false;
        update();
      }
    }

    screen.querySelectorAll('input[type=file]').forEach(input => {
      input.onchange = () => {
        const files = Array.from(input.files);
        input.value = '';
        run(async () => {
          let warning = '';
          for (const file of files) {
            if (pages.length >= limit) { warning = t.max; break; }
            try {
              const blob = await read(file, edge, quality);
              pages.push({original: blob, blob, src: URL.createObjectURL(blob)});
            } catch { warning = t.read; }
          }
          render();
          if (!warning && files.length === 1) return edit(pages[pages.length-1]);
          return warning;
        }, t.read);
      };
    });

    function close() {
      pages.forEach(p => URL.revokeObjectURL(p.src));
      screen.remove();
      window.removeEventListener('beforeunload', warn);
    }
    function warn(e) {
      if (pages.length) { e.preventDefault(); e.returnValue = ''; }
    }
    window.addEventListener('beforeunload', warn);

    async function upload() {
      const data = new FormData();
      data.append('componentId', componentId);
      data.append(createPublication ? 'folderId' : 'publicationId', locationId);
      data.append('upload_file0', await pdf(pages), filename() + '.pdf');
      const response = await fetch(url, {method: 'POST', body: data, redirect: 'error',
        headers: {'X-Silverpeas-Session': token}});
      if (response.status === 413) return t.size;
      if ([400, 403, 415].includes(response.status)) return t.refused;
      if (response.status !== 200 || /text\/html/i.test(response.headers.get('Content-Type'))) return t.error;
      close();
      saved();
    }

    name.oninput = update;
    screen.onclick = e => {
      const button = e.target.closest('button');
      if (!button || busy || button.disabled) return;
      const i = index(button);
      message.textContent = '';
      switch (button.dataset.act) {
        case 'photo': find('[capture]').click(); break;
        case 'gallery': find('[multiple]').click(); break;
        case 'edit': run(() => edit(pages[i]), t.read); break;
        case 'rotate': rotate(); draw(); break;
        case 'reset': points = full(); draw(); break;
        case 'auto': auto(); draw(); break;
        case 'preview': preview = !preview; draw(); break;
        case 'ok': run(async () => {
          const canvas = rectify(source,points,edge,mode.value,contrast.checked);
          const blob = await jpeg(canvas,quality);
          Object.assign(editing, {points, turns, mode:mode.value, contrast:contrast.checked});
          URL.revokeObjectURL(editing.src);
          editing.blob = blob;
          editing.src = URL.createObjectURL(blob);
          finishEdit();
        }, t.read); break;
        case 'back':
          if (editing) finishEdit();
          else if (!pages.length || confirm(t.discard)) close();
          break;
        case 'cancel': finishEdit(); break;
        case 'remove': URL.revokeObjectURL(pages.splice(i, 1)[0].src); render(); break;
        case 'up': move(i, i-1); break;
        case 'down': move(i, i+1); break;
        case 'save': run(upload, t.error); break;
      }
    };
    render();
  };
})();
