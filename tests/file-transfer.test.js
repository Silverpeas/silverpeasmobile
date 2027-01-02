const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync(__dirname + '/../mobile-war/src/main/webapp/spmobile/file-transfer.js','utf8');

function fixture() {
  const ui = {}, handlers = {}, requests = [], results = [];
  function element() {
    return {
      style: {}, classList: {add() {}},
      append(child) { ui[child.className] = child; },
      prepend() {}, remove() {}, replaceChildren() {}, setAttribute() {},
      close() {}, focus() {}, showModal() {}
    };
  }
  const document = {body:element(), documentElement:{}, createElement:element,
    createElementNS:element, getElementById() {}, querySelector() {}};
  class XMLHttpRequest {
    constructor() { this.upload = {}; requests.push(this); }
    open() {}
    send() {}
    setRequestHeader() {}
    abort() { this.onabort(); }
    getResponseHeader(key) { return this.headers[key] || ''; }
    respond(status, responseText = '', headers = {}) {
      Object.assign(this, {status, responseText, headers});
      this.onload();
    }
  }
  const window = {params:{'upload.maximum':100}, labels:new Proxy({}, {get:(_,key)=>key}),
    addEventListener(key,fn) { handlers[key] = fn; },
    removeEventListener(key) { delete handlers[key]; }};
  const navigator = {onLine:true};
  vm.runInNewContext(source, {window, navigator, document, XMLHttpRequest, URL, performance,
    location:new URL('https://example.org/'), setTimeout() {}, clearTimeout() {}});
  const send = (opts={}, files=[{name:'a.pdf',size:100}]) => window.spTransfer.send({
    url:'/upload', data:{values:()=>files}, done:ok=>results.push(ok), ...opts
  });
  return {send, requests, results, handlers, ui, navigator, busy:window.spTransfer.busy};
}

test('upload completion waits for server confirmation and blocks duplicate sends', () => {
  const f = fixture();
  f.send();
  f.send();
  assert.equal(f.requests.length,1);
  const req = f.requests[0];
  req.upload.onprogress({lengthComputable:true,loaded:50,total:100});
  assert.equal(f.ui['ft-percent'].textContent,'50 %');
  req.upload.onload();
  assert.equal(f.ui['ft-cancel'].hidden,true);
  assert.deepEqual(f.results,[false]);
  req.respond(200);
  assert.deepEqual(f.results,[false,true]);
  assert.equal(f.busy(),false);
});

test('one oversized file blocks the entire batch before transmission', () => {
  const f = fixture();
  f.send({},[{size:1},{size:101,name:'large.pdf'}]);
  assert.equal(f.ui['ft-name'].textContent,'large.pdf');
  assert.equal(f.requests.length,0);
});

test('cancellation and connection loss release the transfer exactly once', () => {
  const f = fixture();
  f.send();
  f.ui['ft-cancel'].onclick();
  f.send();
  f.handlers.offline();
  assert.equal(f.ui['ft-detail'].textContent,'transfer.interrupted');
  f.ui['ft-action'].onclick();
  assert.deepEqual(f.results,[false,false]);
  assert.equal(f.busy(),false);
});

test('retry only before transmission, verify after uncertain response', () => {
  const f = fixture();
  let verified = false;
  f.navigator.onLine = false;
  f.send({verify:()=>{ verified = true; }});
  assert.equal(f.requests.length,0);
  f.navigator.onLine = true;
  f.ui['ft-action'].onclick();
  f.requests[0].ontimeout();
  f.ui['ft-action'].onclick();
  assert.equal(verified,true);
  assert.equal(f.requests.length,1);
});

for (const [status,key,headers] of [[401,'session'],[403,'forbidden'],[413,'rejectedSize'],
  [415,'format'],[500,'failed'],[200,'session',{'Content-Type':'text/html'}],
  [403,'infected',{'X-Upload-Rejection':'infected'}],[403,'unverified',{'X-Upload-Rejection':'unverified'}]]) {
  test('rejection ' + key, () => {
    const f = fixture();
    f.send();
    f.requests[0].respond(status,'',headers);
    assert.equal(f.ui['ft-detail'].textContent,'transfer.' + key);
    f.ui['ft-action'].onclick();
    assert.deepEqual(f.results,[false]);
  });
}

test('avatar and forms without attachments respect individual response contracts', () => {
  const f = fixture();
  f.send({expected:204});
  f.requests[0].respond(204);
  for (const value of ['true','false']) {
    f.send({expectBoolean:true},['field']);
    f.requests.at(-1).respond(200,value);
    if (value === 'false') f.ui['ft-action'].onclick();
  }
  assert.deepEqual(f.results,[true,true,false]);
});
