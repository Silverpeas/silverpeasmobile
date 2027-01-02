const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = path => fs.readFileSync(__dirname+'/../mobile-war/src/main/webapp/'+path,'utf8');
const home = '/silverpeas/services/mobile/navigation/homepage/null/1.2/';
const entry = 'https://example.org/silverpeas/spmobile/spmobil.jsp';
const get = {method:'GET'};
const outage = async () => { throw new TypeError('offline'); };
const json = () => Response.json({title:'Document'});
const flush = () => new Promise(resolve => setImmediate(resolve));

function setup() {
  const stores = new Map(), values = new Map(), events = {};
  const caches = {
    keys:async()=>[...stores.keys()],
    async open(name) {
      if (!stores.has(name)) stores.set(name,new Map());
      const files = stores.get(name);
      return {
        put:async(k,v)=>files.set(k,v),
        match:async k=>files.get(k)?.clone(),
        delete:async k=>files.delete(k)
      };
    },
    delete:async name=>stores.delete(name),
    match:async(k,options)=>stores.get(options.cacheName)?.get(k)?.clone()
  };
  const page = {
    URL,Response,caches,crypto:require('node:crypto').webcrypto,location:new URL(entry),
    localStorage:{getItem:k=>values.get(k),setItem:(k,v)=>values.set(k,v),removeItem:k=>values.delete(k)},
    fetch:async()=>json(),navigator:{onLine:false},setTimeout(){},clearTimeout(){},
    document:{addEventListener(){},querySelector(){},body:{append(){}},
      createElement:()=>({style:{},remove(){},append(){},setAttribute(){}})},
    addEventListener:(key,handler)=>events[key]=handler
  };
  page.window=page;
  vm.runInNewContext(source('spmobile/offline.js'),page);
  page.spOffline.select('0','1');
  return {page,api:page.spOffline,stores,events};
}

test('first homepage is reusable offline and URL parameters stay distinct',async()=>{
  const {api,page}=setup();
  await api.request(home,get);
  page.fetch=outage;
  const response=await api.request(home,get);
  assert.ok(response.headers.has('X-SP-Saved'));
  assert.equal((await response.json()).title,'Document');
  await assert.rejects(api.request(home+'?other',get));
});

test('isolation applies to both user and domain and logout clears private data',async()=>{
  const {api,page,stores}=setup();
  for (const owner of [['0','2'],['1','2']]) {
    page.fetch=async()=>json();
    await api.request(home,get);
    api.select(...owner);
    page.fetch=outage;
    await assert.rejects(api.request(home,get));
  }
  page.fetch=async()=>json();
  await api.request(home,get);
  api.clear();
  await flush();
  assert.equal(stores.size,0);
});

test('a late response cannot repopulate a closed session',async()=>{
  const {api,page,stores}=setup();
  let resolve;
  page.fetch=()=>new Promise(done=>resolve=done);
  const request=api.request(home,get);
  api.clear();
  resolve(json());
  await assert.rejects(request);
  assert.equal(stores.size,0);
});

test('HTTP errors never serve a stale copy, access denial invalidates it',async()=>{
  const {api,page}=setup();
  for (const status of [401,403,404,410]) {
    page.fetch=async()=>json();
    await api.request(home,get);
    page.fetch=async()=>new Response(null,{status});
    assert.equal((await api.request(home,get)).status,status);
    page.fetch=outage;
    await assert.rejects(api.request(home,get));
  }
});

test('no caching of writes, authentication, cross-origin or session headers',async()=>{
  const {api,page,stores}=setup();
  await api.request(home,{method:'POST'});
  await api.request('https://other.example.org'+home,get);
  await api.request('/silverpeas/services/mobile/connection',get);
  assert.equal(stores.size,0);
  page.fetch=async()=>Response.json({}, {headers:{'X-STKN':'example'}});
  await api.request(home,get);
  page.fetch=outage;
  assert.equal((await api.request(home,get)).headers.has('X-STKN'),false);
});

test('only an outstanding approved read can resume, once',()=>{
  const {api,events}=setup();
  let count=0;
  assert.equal(api.offerRetry('/silverpeas/Logout',()=>count++),false);
  assert.ok(api.offerRetry(home,()=>count++));
  events.online();
  events.online();
  assert.equal(count,1);
  api.offerRetry(home,()=>count++);
  api.clear();
  events.online();
  assert.equal(count,1);
});

test('worker uses sanitized shell for entry variants and leaves business requests alone',async()=>{
  const {page,events}=setup();
  page.self=page;
  page.OFFLINE_URLS=['spmobil.jsp','app-init.js'];
  page.OFFLINE_VERSION='test';
  page.fetch=async url=>new Response(url,{headers:{'Content-Type':url.includes('.jsp')?'text/html':'text/javascript'}});
  page.skipWaiting=async()=>{};
  vm.runInNewContext(source('WEB-INF/app-sw.template'),page);
  let work,answer;
  events.install({waitUntil:p=>work=p});
  await work;
  page.fetch=outage;
  const request={url:entry+'?locale=fr&shortcutContentId=1',mode:'navigate',method:'GET'};
  events.fetch({request,respondWith:p=>answer=p});
  assert.equal(await (await answer).text(),entry+'?offlineShell=true');
  for(const url of [new URL(home,entry).href,entry+'/other','https://other.example.org/script.js']) {
    events.fetch({request:{...request,url},respondWith:()=>assert.fail('unexpected interception')});
  }
});

test('a storage quota failure does not hide a successful read',async()=>{
  const {api,page}=setup();
  page.caches.open=async()=>{throw new Error('QuotaExceededError')};
  assert.deepEqual(await (await api.request(home,get)).json(),{title:'Document'});
});

test('retry is discarded when navigating elsewhere or changing account',()=>{
  const {api,events}=setup();
  let count=0;
  api.offerRetry(home,()=>count++);
  events.popstate();
  events.online();
  api.offerRetry(home,()=>count++);
  api.select('1','1');
  events.online();
  assert.equal(count,0);
});

test('reject partial responses and HTML login pages for the private cache',async()=>{
  const {api,page}=setup();
  for (const response of [new Response('partial',{status:206}),
      new Response('<html>',{headers:{'Content-Type':'text/html'}})]) {
    page.fetch=async()=>response;
    await api.request(home,get);
    page.fetch=outage;
    await assert.rejects(api.request(home,get));
  }
});

test('GWT iframe recovery uses only the requested same-origin compiled module',async()=>{
  const {api,page}=setup();
  const file='A'.repeat(32)+'.cache.js';
  const src=new URL(file,entry).href;
  const cache=await page.caches.open('spmobile-shell-v2-test-'+file);
  await cache.put(src,new Response('/* GWT */',{headers:{'Content-Type':'text/javascript'}}));
  let script;
  const target={src};
  const frame={querySelector:()=>target,createElement:()=>({}),body:{append:s=>script=s}};
  page.document.getElementById=()=>({contentDocument:frame});
  await api.recoverModule('spmobile');
  assert.match(script.src,/^blob:/);
  script.onload();
  script=null;
  target.src='https://other.example.org/silverpeas/spmobile/'+file;
  await api.recoverModule('spmobile');
  assert.equal(script,null);
});

test('attachment prefetch keeps only complete files for the active account',async()=>{
  const {api,page,stores}=setup();
  const file='https://example.org/silverpeas/attached_file/componentId/kmelia1/attachmentId/1/lang/fr/name/test.pdf';
  page.fetch=async()=>new Response('partial',{status:206});
  await api.store(file);
  assert.equal(stores.size,0);
  page.fetch=async()=>new Response('complete',{headers:{'Content-Type':'application/pdf'}});
  await api.store(file);
  assert.ok([...stores.values()][0].has(file));
  api.select('0','2');
  await flush();
  assert.equal(stores.size,0);
});

test('reuse the received blob, isolate accounts and evict a refused download',async()=>{
  const {api,page}=setup();
  const url='https://example.org/custom/attached_file/componentId/kmelia1/attachmentId/1/lang/fr/name/test.pdf';
  const account=api.current();
  page.fetch=()=>assert.fail('download must not be fetched twice');
  const file=new Blob(['complete'],{type:'application/pdf'});
  await api.saveFile(account,url,file);
  assert.equal(await (await api.readFile(account,url)).text(),'complete');
  await api.forgetFile(account,url);
  assert.equal(await api.readFile(account,url),null);
  await api.saveFile(account,url,file);
  api.select('0','2');
  await api.saveFile(account,url,file);
  assert.equal(await api.readFile(account,url),null);
  assert.equal(await api.readFile(api.current(),url),null);
});
