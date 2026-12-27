const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync('mobile-war/src/main/webapp/spmobile/error-report.js', 'utf8');

const labels = Object.fromEntries(require('node:fs').readFileSync(
  'mobile-configuration/src/main/config/properties/org/silverpeas/mobile/multilang/mobileBundle_fr.properties',
  'utf8').split(/\r?\n/).filter(line => line.startsWith('error.report.')).map(line => {
    const idx = line.indexOf('=');
    return [line.slice(0, idx).trim(), line.slice(idx + 1).trim()
      .replace(/\\u([0-9a-f]{4})/gi, (_, code) => String.fromCharCode(parseInt(code, 16)))];
  }));

function page(params = {}, fetch) {
  params = {'error.report.enabled':'true', 'error.report.history.size':'20', ...params};
  const events = {}, elements = [];
  const window = {params, labels, addEventListener(name, fn) { events[name] = fn; }};
  const document = {
    currentScript: {dataset: {version:'test'}},
    querySelector() { return null; },
    addEventListener() {},
    createElement(tag) {
      const el = {tag, append() {}, setAttribute() {}, scrollIntoView() {}};
      elements.push(el);
      return el;
    }
  };
  vm.runInNewContext(source, {
    document, window, navigator: {language:'fr', userAgent:'Chrome/120', onLine:true},
    screen: {}, innerWidth:360, innerHeight:760, devicePixelRatio:1,
    crypto:require('node:crypto').webcrypto, matchMedia:() => ({}), setTimeout, clearTimeout, AbortController, fetch
  });
  return {api:window.spErrors, events, elements, render(message = null, session = 'private-session') {
    window.spErrors.render({replaceChildren() {}}, message,
      'java.lang.RuntimeException\n at run(App.java:20)\njava.lang.IllegalArgumentException\n',
      'ABC', session);
    return JSON.parse(elements.find(e => e.tag === 'pre')?.textContent || 'null');
  }};
}

test('bounded diagnostic history, technical identifiers and no URL parameters or session', async () => {
  const {api, render} = page({'error.report.history.size':'3'});
  api.navigate('app.PublicationPage', 'kmelia12');
  api.location('contributionId', '456', 'kmelia12');
  api.action('OpenAttachmentEvent');
  api.observe('/silverpeas/services/mobile/search/secret?password=secret','GET',Promise.resolve({status:500}));
  await Promise.resolve();
  const data = render();
  assert.equal(data.history.length, 3);
  assert.equal(data.history[2].status, 500);
  assert.equal(data.context.contributionId, '456');
  assert.equal(data.context.action, 'OpenAttachmentEvent');
  assert.match(data.error.javaStackTrace, /App.java:20/);
  assert.deepEqual(data.error.causes, ['java.lang.IllegalArgumentException']);
  assert.doesNotMatch(JSON.stringify(data), /secret|private-session/);
});

test('native stack survives GWT wrapping without free-form error messages', () => {
  const {api, events, render} = page();
  api.listen(() => {});
  events.error({error:{name:'TypeError',stack:'TypeError: private\n at open (https://host/spmobile/app.js?token=private:14:2)'}});
  const data = render();
  assert.equal(data.error.type, 'TypeError');
  assert.match(data.error.javascriptStackTrace, /app.js:14:2/);
  assert.doesNotMatch(JSON.stringify(data), /private|https:/);
});

test('session reset discards late requests and previous location', async () => {
  const {api, render} = page();
  api.navigate('app.PublicationPage', 'kmelia12');
  api.observe('/services/mobile/documents','GET',Promise.resolve({status:200}));
  api.reset();
  await Promise.resolve();
  assert.deepEqual(render().history, []);
});

test('authentication errors and disabled reporting never offer submission', () => {
  for (const auth of [true,false]) {
    const {elements, render} = page({'error.report.enabled':String(auth)});
    render(auth ? 'Login' : null);
    assert.ok(!elements.some(e => e.textContent === 'Envoyer le rapport'));
  }
});

test('reporting is immediately available without expanding details', () => {
  const {render, elements} = page();
  render();
  assert.ok(elements.some(e => e.tag === 'textarea'));
  assert.ok(elements.some(e => e.textContent === 'Envoyer le rapport' && e.onclick));
  assert.ok(!elements.some(e => e.tag === 'img' || e.hidden));
});

test('missing client session header keeps send and copy available for cookie sessions', () => {
  const {render, elements} = page();
  render(null, null);
  assert.ok(elements.some(e => e.textContent === 'Copier le rapport'));
  assert.ok(elements.some(e => e.textContent === 'Envoyer le rapport' && e.onclick));
});

test('GED path survives technical events without recording names or query parameters', async () => {
  const {api, render} = page({'error.report.history.size':'4'});
  api.navigate('app.NavigationPage', null, 'WA12');
  api.navigate('app.GedNavigationPage', 'kmelia12', null, '7');
  api.interaction('selectPublication', '456');
  api.navigate('app.PublicationPage', 'kmelia12', null, null, '456');
  for (let n = 0; n < 20; n++) api.action('DocumentsLoadAttachmentsEvent');
  api.observe('/services/mobile/documents/kmelia12/publication/456?token=private',
    'GET', Promise.resolve({status:200}));
  await Promise.resolve();
  const data = render();
  assert.equal(data.actions.length, 4);
  assert.equal(data.context.spaceId, 'WA12');
  assert.equal(data.context.componentType, 'kmelia');
  assert.equal(data.context.folderId, '7');
  assert.equal(data.context.contributionId, '456');
  assert.equal(data.context.action, 'openPublication');
  assert.equal(data.history.at(-1).operation, 'publication');
  assert.doesNotMatch(JSON.stringify(data), /private/);
});

test('returning to another space drops the old publication and folder', () => {
  const {api, render} = page();
  api.navigate('app.GedNavigationPage', 'kmelia12', null, '123');
  api.navigate('app.PublicationPage', 'kmelia12', null, null, '456');
  api.navigate('app.NavigationPage', null, 'WA2');
  const data = render();
  assert.equal(data.context.spaceId, 'WA2');
  assert.equal(data.context.componentId, undefined);
  assert.equal(data.context.folderId, undefined);
  assert.equal(data.context.contributionId, undefined);
});

test('safe messages are retained, dynamic values and free text are removed', () => {
  for (const [message, expected] of [
    ['Failed to fetch', 'Failed to fetch'],
    ["Cannot read properties of null (reading 'private')", 'Cannot read properties of null'],
    ['HTTP 500', 'HTTP 500'],
    ['password=private', undefined]
  ]) {
    const {api, events, render} = page();
    api.listen(() => {});
    events.error({error:{name:'TypeError', message, stack:' at open (https://host/spmobile/app.js:14:2)'}});
    const data = render();
    assert.equal(data.error.message, expected);
    assert.doesNotMatch(JSON.stringify(data), /private/);
  }
});

test('a queued report displays the localized acknowledgement and its reference', async () => {
  const {render, elements} = page({}, async () => ({status:204}));
  const report = render();
  await elements.find(e => e.textContent === labels['error.report.send']).onclick();
  const status = elements.find(e => e.className === 'success');
  assert.ok(status.textContent.startsWith(labels['error.report.sent']));
  assert.ok(status.textContent.endsWith(report.errorId));
});
