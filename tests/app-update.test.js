const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync('mobile-war/src/main/webapp/spmobile/app-update.js','utf8');

function page(enabled = true) {
  const events = {}, timers = new Map();
  const hooks = {
    addEventListener(name, fn) { events[name] = fn; },
    removeEventListener(name) { delete events[name]; }
  };
  const state = {
    ...hooks, params: {'update.notification.enabled':enabled, 'update.check.interval':30},
    document: {...hooks, currentScript:{dataset:{version:'a'.repeat(64)}}, querySelector:()=>false},
    navigator:{onLine:true}, location:{reload(){state.reloads++;}},
    reloads:0, offers:0, calls:0, now:0, server:'b'.repeat(64),
    Date:{now:()=>state.now}, AbortController,
    setTimeout(fn,delay){ timers.set(fn,delay); return fn; },
    clearTimeout(fn){ timers.delete(fn); },
    async fetch(){state.calls++; return {ok:true,text:()=>state.server};},
    async tick(){
      const [fn,delay] = timers.entries().next().value;
      timers.delete(fn);
      state.now += delay;
      await fn();
    },
    events
  };
  state.window=state;
  vm.runInNewContext(source,state);
  state.spUpdate?.start(()=>state.offers++);
  return state;
}
const flush = () => new Promise(resolve=>setImmediate(resolve));

test('disabled and unchanged versions are silent', async()=>{
  assert.equal(page(false).calls,0);
  const p=page();
  p.server='a'.repeat(64);
  await flush();
  assert.equal(p.offers,0);
  p.server='<html>login</html>';
  await p.tick();
  assert.equal(p.offers,0);
});

test('later delays the next offer, acceptance verifies the server before reload', async()=>{
  const p=page();
  await flush();
  assert.equal(p.offers,1);
  p.spUpdate.answer(false);
  await p.tick();
  p.events.visibilitychange();
  assert.equal(p.calls,1);
  await p.tick();
  assert.equal(p.now,30000);
  assert.equal(p.offers,2);
  p.spUpdate.answer(true);
  await p.tick();
  assert.equal(p.calls,3);
  assert.equal(p.reloads,1);
});

test('dirty forms defer the offer and can also veto a reload', async()=>{
  const p=page();
  p.spHasUnsavedChanges=()=>true;
  await flush();
  assert.equal(p.offers,0);
  p.spHasUnsavedChanges=()=>false;
  await p.tick();
  assert.equal(p.offers,1);
  p.spUpdate.answer(true);
  p.spHasUnsavedChanges=()=>true;
  await p.tick();
  assert.equal(p.reloads,0);
});

test('hidden and offline tabs wait for resume, logout stops watching', async()=>{
  const p=page();
  p.server='a'.repeat(64);
  await flush();
  p.document.hidden=true;
  await p.tick();
  p.navigator.onLine=false;
  p.document.hidden=false;
  p.events.visibilitychange();
  assert.equal(p.calls,1);
  p.navigator.onLine=true;
  p.events.online();
  await flush();
  assert.equal(p.calls,2);
  p.spUpdate.stop();
  assert.deepEqual(p.events,{});
});

test('server rollback or failure after acceptance never reloads', async()=>{
  for (const server of ['a'.repeat(64),'unavailable']) {
    const p=page();
    await flush();
    p.server=server;
    p.spUpdate.answer(true);
    await p.tick();
    assert.equal(p.reloads,0);
  }
});

test('manual check distinguishes current, invalid and newer versions without a reload', async () => {
  const p = page();
  p.server = 'a'.repeat(64);
  await flush();
  assert.equal(await p.spUpdate.manual(), false);
  p.server = '<html>';
  await assert.rejects(p.spUpdate.manual());
  p.server = 'b'.repeat(64);
  assert.equal(await p.spUpdate.manual(), true);
  assert.equal(p.offers, 1);
  assert.equal(p.reloads, 0);
});
