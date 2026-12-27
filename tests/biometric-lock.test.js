const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync(
  'mobile-war/src/main/webapp/spmobile/biometric-lock.js', 'utf8');

function page(timeout, enrolled = true, values = "0,60,120,300,600,900", preferred = "300") {
  const events = {};
  const button = {
    addEventListener(name, fn) { this[name] = fn; },
    remove() { this.isConnected = false; },
    focus() {}
  };
  const ctx = {
    params: {'authentification.biometrics.timeout': timeout,
      'authentification.biometrics.timeout.values': values,
      'authentification.biometrics.timeout.default': preferred},
    now: 0, requests: 0, enrolled, button,
    Date: {now: () => ctx.now},
    localStorage: {getItem: () => ctx.enrolled ? 'credential' : null},
    addEventListener(name, fn) { events[name] = fn; },
    document: {
      addEventListener(name, fn) { events[name] = fn; },
      createElement: () => button,
      documentElement: {
        toggleAttribute(name, on) { ctx.blur = on; },
        appendChild(el) { el.isConnected = true; }
      },
      body: {toggleAttribute(name, on) { ctx.inert = on; }}
    },
    hide() {
      ctx.document.hidden = true;
      events.visibilitychange();
      events.pagehide();
    },
    resume(ms) {
      ctx.now += ms;
      ctx.document.hidden = false;
      events.pageshow();
      events.visibilitychange();
    }
  };
  ctx.window = ctx;
  vm.runInNewContext(source,ctx);
  ctx.spBiometricLock('Unlock', () => ctx.requests++);
  return ctx;
}

test('first enrollment is recognized without reloading', () => {
  const p = page(15, false);
  p.hide();
  p.resume(16000);
  assert.equal(p.requests, 0);
  p.enrolled = true;
  p.hide();
  assert.ok(p.inert && p.blur);
  p.resume(15000);
  assert.equal(p.requests, 1);
});

test('short absence preserves context, timeout requests only once', () => {
  const p = page(15);
  p.spUnlockResult(true);
  p.hide();
  p.resume(14999);
  assert.equal(p.requests, 1);
  assert.ok(!p.inert && !p.blur);
  p.hide();
  p.resume(15000);
  assert.equal(p.requests, 2);
  assert.ok(p.inert && p.blur);
});

test('startup only and every return', () => {
  for (const timeout of [-1, undefined, 0]) {
    const p = page(timeout);
    p.spUnlockResult(true);
    p.hide();
    p.resume(0);
    assert.equal(p.requests, timeout === 0 ? 2 : 1);
  }
});

test('cancel keeps the page locked, retry restores access', () => {
  const p = page(0);
  p.spUnlockResult(false);
  p.hide();
  p.resume(50);
  assert.ok(p.button.isConnected && p.inert && p.blur);
  assert.equal(p.requests, 1);
  p.button.click();
  p.spUnlockResult(true);
  assert.ok(!p.button.isConnected && !p.inert && !p.blur);
});

test('a late result cannot unlock a hidden page', () => {
  const p = page(15);
  p.hide();
  p.spUnlockResult(true);
  p.resume(16000);
  assert.ok(p.button.isConnected && p.inert && p.blur);
});

test('device delay applies on the next absence and invalid settings use the server value', () => {
  const p = page(15);
  p.spUnlockResult(true);
  let delay = '60';
  p.localStorage.getItem = key => key === 'spmobile.lockDelay' ? delay : 'credential';
  p.hide();
  p.resume(16000);
  assert.equal(p.requests, 1);
  delay = '-1';
  p.hide();
  p.resume(65000);
  assert.equal(p.requests, 1);
  delay = 'invalid';
  p.hide();
  p.resume(15000);
  assert.equal(p.requests, 2);
});

test('custom delays are validated and keep the configured initial timeout', () => {
  const p = page(15, true, ' 90, 30,30, -5, bad, ,0', '45');
  assert.deepEqual(Array.from(p.spLockOptions.choices), [0,15,30,45,90]);
  assert.equal(p.spLockOptions.defaultDelay,45);
  p.localStorage.getItem = () => '90';
  assert.equal(p.spLockDelay(),90);
  p.localStorage.getItem = () => '300';
  assert.equal(p.spLockDelay(),15);
  assert.equal(page(15, true, '', 'bad').spLockOptions.defaultDelay,15);
});
