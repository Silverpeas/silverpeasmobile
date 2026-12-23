const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync('mobile-war/src/main/webapp/spmobile/refresh-guard.js', 'utf8');

function setup(enabled, userAgent = 'iPhone') {
  const handlers = {};
  const classes = new Set();
  const events = {
    addEventListener(type, fn) { handlers[type] = fn; },
    removeEventListener(type) { delete handlers[type]; }
  };
  const window = {...events, params: {'pull.to.refresh.enabled':enabled}, scrollY:0, innerWidth:360};
  const field = {type:'textarea', value:'', matches:() => true, nodeType:1};
  const document = {...events, documentElement:{classList:classes}, querySelectorAll:() => [field]};
  class MutationObserver {
    constructor(fn) { handlers.mutation = fn; }
  }
  vm.runInNewContext(source, {window, document, navigator:{userAgent}, MutationObserver, getComputedStyle:n=>n});
  function gesture(x, y, target = {}, count = 1, startX = 120) {
    let blocked = false;
    handlers.touchstart?.({target,touches:[{clientX:startX,clientY:100}]});
    handlers.touchmove?.({cancelable:true,preventDefault(){blocked=true;},
      touches:Array(count).fill({clientX:startX+x,clientY:100+y})});
    handlers.touchend?.();
    return blocked;
  }
  return {classes,handlers,gesture,window,field,document};
}

test('disabled by default, opt-in restores browser behavior', () => {
  assert.ok(setup(undefined, 'Android').classes.has('prevent-pull-refresh'));
  assert.equal(setup(false,'Android').handlers.touchstart, undefined);
  const on = setup('true');
  assert.equal(on.classes.size, 0);
  assert.equal(on.gesture(0,40), false);
});

test('iOS only cancels downward pull at top, preserving other gestures', () => {
  const {gesture,window} = setup('false');
  assert.equal(gesture(1,40), true);
  assert.equal(gesture(0,-40), false);
  assert.equal(gesture(40,2), false);
  assert.equal(gesture(0,40,{},2), false);
  assert.equal(gesture(0,40,{},1,12), false);
  assert.equal(gesture(0,40,{scrollTop:10,scrollHeight:300,clientHeight:100,overflowY:'auto'}),false);
  window.scrollY=25;
  assert.equal(gesture(0,40),false);
});

test('only changed form fields warn, including after returning to a detached page', () => {
  const {handlers,field,document} = setup(true);
  const event = {target:field};
  handlers.focusin(event);
  assert.equal(handlers.beforeunload, undefined);
  field.value='test';
  handlers.input(event);
  let warned=false;
  handlers.beforeunload({preventDefault(){warned=true;}});
  assert.ok(warned);
  document.querySelectorAll=()=>[];
  handlers.mutation([{addedNodes:[],removedNodes:[field]}]);
  assert.equal(handlers.beforeunload, undefined);
  document.querySelectorAll=()=>[field];
  handlers.mutation([{addedNodes:[field],removedNodes:[]}]);
  assert.ok(handlers.beforeunload);
  field.value='';
  handlers.input(event);
  assert.equal(handlers.beforeunload, undefined);
  field.matches=()=>false;
  field.value='search';
  handlers.input(event);
  assert.equal(handlers.beforeunload, undefined);
});
