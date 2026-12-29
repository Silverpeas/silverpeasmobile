const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('mobile-war/src/main/webapp/spmobile/ticket-share.js', 'utf8');
const url = 'https://example.org:8443/silverpeas/Ticket?Key=test';
const labels = {title:'Link', copy:'Copy', share:'Share',
  manual:'Manual', failed:'Failed'};

function render(navigator, options = {}) {
  const elements = {};
  const createElement = tag => ({
    tag, setAttribute() {}, appendChild(child) { elements[child.textContent || child.tag] = child; },
  });
  const document = {createElement};
  const window = {getSelection: () => ({selectAllChildren(link) { elements.selected = link; }})};
  vm.runInNewContext(source, {navigator, document, window});
  window.showTicketLink(createElement('main'), url, {...labels, ...options}, () => { elements.notified = true; });
  return elements;
}

test('creation shares only the ticket URL, on request, preserving the port', async () => {
  let payload;
  const ui = render({share: data => { payload = data; }});
  assert.equal(payload, undefined);
  assert.equal(ui.dialog, undefined);
  assert.equal(ui.section.className, 'field-link-share ticket-link');
  assert.match(ui.Share.className, /btn-validate/);
  assert.equal(ui[url].href, url);
  await ui.Share.onclick();
  assert.deepEqual({...payload}, {url});
});

test('inline copy works without native sharing', async () => {
  let copied;
  const ui = render({clipboard:{writeText: text => { copied = text; }}});
  assert.equal(ui.Share, undefined);
  assert.equal(ui.Close, undefined);
  await ui.Copy.onclick();
  assert.equal(copied, url);
  assert.equal(ui.notified, true);
  assert.equal(ui.span.textContent, '');
});

test('unsupported link and unavailable clipboard allow manual copying', async () => {
  const ui = render({share() {}, canShare: () => false});
  assert.equal(ui.Share, undefined);
  await ui.Copy.onclick();
  assert.equal(ui.notified, undefined);
  assert.equal(ui.selected.href, url);
  assert.equal(ui.span.textContent, labels.manual);
});

test('cancellation is silent and other errors leave copy available', async () => {
  for (const name of ['AbortError', 'NotAllowedError']) {
    const ui = render({share: async () => { throw {name}; }});
    await ui.Share.onclick();
    assert.equal(ui.span.textContent, name === 'AbortError' ? '' : labels.failed);
    assert.ok(ui.Copy);
  }
});

test('security codes use the configured length and include each Silverpeas character group', () => {
  const window = {crypto: require('node:crypto').webcrypto};
  vm.runInNewContext(source, {window});
  for (let i = 0; i < 50; i++) {
    const length = [4, 24, 32, 50][i % 4];
    const code = window.generateTicketCode(length);
    assert.equal(code.length, length);
    assert.match(code, /^[!-~]+$/);
    for (const group of [/[a-z]/, /[A-Z]/, /[0-9]/, /[^a-zA-Z0-9]/]) assert.match(code, group);
  }
});

test('the code is rendered as text and shared separately from the link', async () => {
  const code = 'Test<code>123!';
  let payload, copied;
  const elements = {};
  const createElement = tag => ({
    tag, setAttribute() {}, appendChild(child) { elements[child.textContent || child.tag] = child; }
  });
  const window = {};
  const navigator = {share: data => { payload = data; }, clipboard:{writeText: value => { copied = value; }}};
  vm.runInNewContext(source, {window, navigator, document:{createElement}});
  window.showTicketLink(createElement('main'), code, labels, () => {}, true);
  assert.equal(elements[code].tag, 'code');
  assert.equal(elements[code].href, undefined);
  await elements.Share.onclick();
  assert.deepEqual({...payload}, {text:code});
  await elements.Copy.onclick();
  assert.equal(copied, code);
});

test('actions-only sharing never displays the URL, even on clipboard failure', async () => {
  let payload, copied;
  const ui = render({share: data => { payload = data; },
    clipboard: {writeText: value => { copied = value; }}}, {actionsOnly:true});
  assert.equal(ui[url], undefined);
  await ui.Copy.onclick();
  await ui.Share.onclick();
  assert.equal(copied, url);
  assert.deepEqual({...payload}, {url});
  assert.ok(ui.notified);
  const unsupported = render({}, {actionsOnly:true});
  await unsupported.Copy.onclick();
  assert.equal(unsupported.span.textContent, labels.manual);
  assert.equal(unsupported[url], undefined);
  assert.equal(unsupported.selected, undefined);
});
