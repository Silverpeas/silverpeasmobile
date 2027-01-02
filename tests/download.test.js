const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync(__dirname + '/../mobile-war/src/main/webapp/spmobile/file-transfer.js','utf8');
const flush = () => new Promise(resolve => setImmediate(resolve));
const url = 'https://example.org/custom/attached_file/name/a%23b.pdf';
const file = {name:'a#b.pdf', size:3, cache:true};
const attachment = (body='abc',headers={}) => new Response(body,{headers:{
  'Content-Disposition':'attachment; filename="a#b.pdf"', ...headers
}});

function browser() {
  const ui = {}, events = {}, requests = [], files = [], cached = [], timers = {};
  function element() {
    return {
      style:{}, classList:{add(){}, toggle(){}},
      append(child){ui[child.className]=child;}, prepend(){}, remove(){}, replaceChildren(){},
      setAttribute(){}, focus(){}, close(){}, showModal(){},
      addEventListener(key,fn){this[key]=fn;}, removeEventListener(key){delete this[key];},
      click(){files.push(this.download);}
    };
  }
  const link=element();
  link.href=url;
  const page={
    params:{'download.managed.maxSize':10,'transfer.progressRefreshMs':200,'transfer.repeatDelayMs':400,'transfer.downloadTimeoutMs':5000},
    labels:new Proxy({}, {get:(_,key)=>key}),
    document:{body:element(),documentElement:{},createElement:element,createElementNS:element,
      getElementById(){},querySelector(){}},
    navigator:{onLine:true,canShare:()=>true}, location:new URL(url),
    URL:class extends URL {static createObjectURL(){return 'blob:test';}},
    Blob, File:require('node:buffer').File, AbortController, ReadableStream,
    HTMLAnchorElement:{prototype:{download:''}}, performance,
    addEventListener(key,fn){events[key]=fn;},removeEventListener(key){delete events[key];},
    setTimeout(fn,ms){timers[ms]=fn;return ms;},clearTimeout(ms){delete timers[ms];},
    spOffline:{current:()=> 'account',saveFile:async(...args)=>cached.push(args),
      readFile:async()=>cached[0]?.[2],forgetFile:async()=>cached.splice(0)},
    fetch:async (href,options)=>{requests.push({href,options});return page.respond();},
    respond:()=>attachment()
  };
  page.window=page;
  vm.runInNewContext(source,page);
  page.spTransfer.bind(link,file);
  function click(){
    let prevented=false;
    link.click({preventDefault(){prevented=true;}});
    return prevented;
  }
  return {page,link,click,requests,files,cached,events,ui,timers};
}

test('double tap, cache and offline reuse require only one GET',async()=>{
  const f=browser();
  assert.ok(f.click() && f.click());
  await flush();
  assert.equal(f.cached[0][0],'account');
  assert.equal(await f.cached[0][2].text(),'abc');
  f.page.navigator.onLine=false;
  f.click();
  await flush();
  assert.equal(f.requests.length,1);
  assert.deepEqual(f.files,[file.name,file.name]);
  assert.equal(f.ui['ft-success'].textContent,'transfer.local');
});

for (const size of [0,79*1024**2,200*1024**2]) {
  test('unknown or large size uses only the native link '+size,()=>{
    const f=browser();
    f.page.spTransfer.bind(f.link,{...file,size,ios:true});
    assert.equal(f.link.target,'_blank');
    assert.equal(f.click(),false);
    assert.equal(f.click(),true);
    assert.equal(f.requests.length,0);
    assert.equal(f.cached.length,0);
  });
}

for (const [reason,reply] of [
  ['session',()=>new Response('<html>',{headers:{'Content-Type':'text/html'}})],
  ['forbidden',()=>new Response('',{status:403})],
  ['missing',()=>new Response('',{status:404})],
  ['readFailed',()=>new Response('',{status:206})],
  ['connection',()=>attachment('a',{'Content-Length':'3'})],
  ['changed',()=>attachment('more than ten bytes')]
]){
  test('reject '+reason+' without saving',async()=>{
    const f=browser();
    f.page.respond=reply;
    f.click();
    await flush();
    assert.equal(f.ui['ft-detail'].textContent,'transfer.'+reason);
    assert.equal(f.files.length+f.cached.length,0);
  });
}

test('abort pending request and discard a late response',async()=>{
  const f=browser();
  f.click();
  f.ui['ft-cancel'].onclick();
  await flush();
  assert.ok(f.requests[0].options.signal.aborted);
  assert.equal(f.page.spTransfer.busy(),false);
  assert.equal(f.files.length+f.cached.length,0);
});

test('retry a timeout explicitly and reject a changed account',async()=>{
  const f=browser();
  f.click();
  f.timers[5000]();
  await flush();
  assert.equal(f.ui['ft-detail'].textContent,'transfer.readTimeout');
  f.ui['ft-action'].onclick();
  f.page.spOffline.current=()=> 'other';
  await flush();
  assert.equal(f.requests.length,2);
  assert.equal(f.files.length+f.cached.length,0);
  assert.equal(f.ui['ft-detail'].textContent,'transfer.session');
});

test('sharing requests a File without saving to disk or cache',async()=>{
  const f=browser();
  let copy;
  await f.page.spTransfer.share({...file,url},value=>{copy=value;});
  assert.equal(copy.name,file.name);
  assert.equal(await copy.text(),'abc');
  assert.equal(f.files.length+f.cached.length,0);
});

test('a stream without a declared length reports bytes and can be cancelled',async()=>{
  const f=browser();
  let producer;
  f.page.respond=()=>attachment(new ReadableStream({start(stream){producer=stream;}}));
  f.click();
  producer.enqueue(new Uint8Array([1,2]));
  await flush();
  assert.equal(f.ui['ft-percent'].textContent,'');
  assert.equal(f.ui['ft-detail'].textContent,'transfer.receivedBytes');
  f.ui['ft-cancel'].onclick();
  producer.close();
  await flush();
  assert.equal(f.files.length,0);
});

test('missing offline copy never sends a request',async()=>{
  const f=browser();
  f.page.navigator.onLine=false;
  f.click();
  await flush();
  assert.equal(f.ui['ft-detail'].textContent,'transfer.unavailable');
  assert.equal(f.requests.length,0);
});

test('a simulated network interruption only retries on explicit request',async()=>{
  const f=browser();
  f.click();
  f.events.offline();
  await flush();
  assert.equal(f.requests.length,1);
  assert.equal(f.ui['ft-detail'].textContent,'transfer.connection');
  f.ui['ft-action'].onclick();
  await flush();
  assert.equal(f.requests.length,2);
  assert.deepEqual(f.files,[file.name]);
});
