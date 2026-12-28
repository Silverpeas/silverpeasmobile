const assert = require('node:assert/strict');
const test = require('node:test');
const fs = require('node:fs');
const vm = require('node:vm');
const source = name => fs.readFileSync(__dirname + '/../mobile-war/src/main/webapp/WEB-INF/app-' + name + '.template','utf8');
const bundle = fs.readFileSync(__dirname +
  '/../mobile-configuration/src/main/config/properties/org/silverpeas/mobile/multilang/mobileBundle_fr.properties', 'utf8');
const pushLabels = Object.fromEntries([...bundle.matchAll(/^(push\.\w+) = (.*)$/gm)]
  .map(([, key, value]) => [key, JSON.parse('"' + value + '"')]));
const flush = () => new Promise(resolve => setImmediate(resolve));

async function open({ios=false, enabled=true, permission='granted', messageUrl, previews=true}={}) {
  const calls = [], controls = {}, values = new Map();
  const handlers = {};
  const sub = {endpoint:'old',options:{applicationServerKey:[1,2,3]},unsubscribe:async()=>calls.push('detach')};
  const reg = {
    getNotifications: async()=>[],
    pushManager:{getSubscription:async()=>null,subscribe:async()=>sub}
  };
  const radios = ['private','sender','detailed'].map(value=>({value}));
  controls['.push-choices']={style:{},querySelectorAll:()=>radios};
  const page = {
    spPushUser:'42',labels:pushLabels,isSecureContext:true,PushManager:{},
    Notification:{permission:'default',requestPermission:async()=>{
      calls.push('permission');
      return page.Notification.permission=permission;
    }},
    params:{locale:'fr','push.notification.enabled':String(enabled)},
    spPushPanel:{querySelector:name=>controls[name]??={style:{}}},
    location:{origin:'https://example.org',
      href:'https://example.org/silverpeas/spmobile/spmobil.jsp'+(messageUrl?'?pushId=35':''),
      replace:url=>calls.push(url),assign:url=>calls.push(url)},
    history:{replaceState(){}},spPushInbox:()=>calls.push('inbox'),
    localStorage:{getItem:k=>values.get(k),setItem:(k,v)=>values.set(k,v),removeItem:k=>values.delete(k)},
    navigator:{userAgent:ios?'iPhone':'Chrome',
      serviceWorker:{register:async()=>calls.push('worker'),ready:Promise.resolve(reg)},
      setAppBadge:async n=>calls.push('badge'+n),clearAppBadge:async()=>calls.push('clear')},
    matchMedia:()=>({matches:false}),document:{addEventListener:(name,fn)=>handlers[name]=fn},
    fetch:async(url,request)=>{
      if (!request.body) {
        calls.push(url);
        return {ok:true,json:async()=>({id:'kmelia12'})};
      }
      const {action,preview='private'}=JSON.parse(request.body);
      calls.push(action);
      return {ok:true,json:async()=>({user:'42',key:'AQID',status:201,count:3,url:messageUrl,previews,preview})};
    },URL,AbortController,setTimeout,clearTimeout,atob,btoa
  };
  page.window=page;
  vm.runInNewContext(source('init'),page);
  await flush();
  return {page,calls,controls,values,handlers,reg,sub};
}

test('permission after click only, targeted test and logout',async()=>{
  const {page,calls,controls,values}=await open();
  assert.deepEqual(calls,['worker','status']);
  await controls['.push-toggle'].onclick();
  assert.deepEqual(calls.slice(2),['permission','subscribe','status','badge3']);
  assert.equal(values.get('spmobile.push.owner'),'42');
  await controls['.push-test'].onclick();
  assert.equal(calls.at(-1),'test');
  await page.spPush.logout();
  assert.deepEqual(calls.slice(-3),['clear','unsubscribe','detach']);
  assert.equal(values.size,0);
});
test('iOS browser explains installation without prompting', async()=>{
  const {calls,controls}=await open({ios:true});
  assert.deepEqual(calls,['worker']);
  assert.match(controls['.push-status'].textContent,/écran d’accueil/);
});
test('worker stays registered when push is disabled',async()=>{
  const {calls}=await open({enabled:false});
  assert.deepEqual(calls,['worker']);
});
test('device preview selection and administrator restriction',async()=>{
  for (const previews of [true,false]) {
    const {controls,calls}=await open({previews});
    await controls['.push-toggle'].onclick();
    const choices=controls['.push-choices'];
    const [confidential,sender,detailed]=choices.querySelectorAll('input');
    assert.equal(confidential.checked,true);
    assert.equal(choices.style.display,previews?'':'none');
    assert.equal(sender.disabled,!previews);
    if (!previews) continue;
    for (const radio of [sender,detailed,confidential]) {
      radio.checked=true;
      await radio.onchange();
      assert.equal(calls.at(-1),'preview');
      assert.equal(radio.checked,true);
      assert.equal(choices.querySelectorAll('input').filter(r=>r.checked).length,1);
    }
  }
});

test('no subscription after a refusal',async()=>{
  const {calls,controls}=await open({permission:'denied'});
  await controls['.push-toggle'].onclick();
  assert.deepEqual(calls,['worker','status','permission']);
});
test('push displays generic text and badge, click stays in the app',async()=>{
  const handlers={},scope='https://example.org/silverpeas/spmobile/';
  let badge,notification,destination,work;
  const self={addEventListener:(name,fn)=>handlers[name]=fn,
    navigator:{language:'fr',setAppBadge:n=>badge=n},
    registration:{scope,showNotification:(title,options)=>notification=options},
    clients:{matchAll:async()=>[],openWindow:url=>destination=url}};
  vm.runInNewContext(source('sw'),{self,URL,PUSH_BADGE:'client.png',PUSH_LABELS:{
    test:pushLabels['push.workerTest'],message:pushLabels['push.workerMessage']
  }});
  handlers.push({data:{json:()=>({notificationId:'35',count:4,body:'private'})},waitUntil:p=>work=p});
  await work;
  assert.equal(badge,4);
  assert.equal(notification.badge,'client.png');
  assert.equal(notification.icon,'iconh.png');
  assert.equal(notification.body, 'Vous avez une nouvelle notification.');
  assert.doesNotMatch(notification.body,/private/);
  handlers.notificationclick({notification:{...notification,close(){}},waitUntil:p=>work=p});
  await work;
  assert.equal(destination,scope+'spmobil.jsp?pushId=35');
});

test('worker renders sender, detailed, automated and test previews',async()=>{
  const handlers={}, shown=[];
  const self={addEventListener:(name,fn)=>handlers[name]=fn,
    registration:{showNotification:(title,options)=>shown.push([title,options.body])}};
  vm.runInNewContext(source('sw'),{self,URL,PUSH_BADGE:'badge.png',
    PUSH_LABELS:{message:'generic',test:'test',example:'example'}});
  for (const data of [{sender:'Alice'}, {sender:'Alice',subject:'Meeting',excerpt:'Soon'},
      {subject:'Reminder',excerpt:'Meeting'}, {test:true,sender:'Alice',detailed:true}]) {
    let ready;
    handlers.push({data:{json:()=>data},waitUntil:p=>ready=p});
    await ready;
  }
  assert.deepEqual(shown,[['Alice','generic'],['Alice','Meeting — Soon'],
    ['Reminder','Meeting'],['Alice','test — example']]);
});

test('foreground synchronizes a renewed endpoint without another prompt',async()=>{
  const {calls,controls,handlers,reg,sub}=await open();
  await controls['.push-toggle'].onclick();
  reg.pushManager.getSubscription=async()=>({...sub,endpoint:'new'});
  await handlers.visibilitychange();
  assert.deepEqual(calls.slice(-4),['status','subscribe','unsubscribe','badge3']);
  await handlers.visibilitychange();
  assert.deepEqual(calls.slice(-2),['status','badge3']);
  assert.equal(calls.filter(action=>action==='permission').length,1);
});

test('account switch clears the previous badge and detaches without transferring ownership',async()=>{
  const {calls,controls,page,reg,sub,values}=await open();
  await controls['.push-toggle'].onclick();
  reg.pushManager.getSubscription=async()=>sub;
  page.fetch=async()=>({ok:true,json:async()=>({user:'43',key:'AQID',count:7})});
  await page.spPush.start('43');
  assert.deepEqual(calls.slice(-2),['clear','detach']);
  assert.equal(values.size,0);
  assert.equal(controls['.push-test'].style.display,'none');
});

test('revoked permission removes the server registration even if browser lost the endpoint',async()=>{
  const {calls,controls,page,handlers,values}=await open();
  await controls['.push-toggle'].onclick();
  page.Notification.permission='denied';
  await handlers.visibilitychange();
  assert.deepEqual(calls.slice(-3),['status','clear','unsubscribe']);
  assert.equal(values.size,0);
});

test('expired subscription can be reactivated after a test',async()=>{
  const {calls,controls,page,values}=await open();
  await controls['.push-toggle'].onclick();
  page.fetch=async()=>({ok:true,json:async()=>({status:410})});
  await controls['.push-test'].onclick();
  assert.match(controls['.push-status'].textContent,/expiré/);
  assert.equal(calls.at(-1),'detach');
  assert.equal(values.size,0);
});

test('notification history failure does not interrupt logout',async()=>{
  const {page,reg,controls,calls}=await open();
  await controls['.push-toggle'].onclick();
  reg.getNotifications=async()=>{throw Error('unavailable')};
  await page.spPush.logout();
  assert.deepEqual(calls.slice(-2),['unsubscribe','detach']);
});

test('publication click resolves the application and opens the mobile shortcut',async()=>{
  const {calls}=await open({messageUrl:'https://localhost/silverpeas/Publication/81'});
  assert.ok(calls.includes('/silverpeas/services/mobile/navigation/app/null/81/Publication/'));
  const target=new URL(calls.at(-1));
  assert.equal(target.origin,'https://example.org');
  assert.equal(target.searchParams.get('shortcutContentId'),'81');
  assert.equal(target.searchParams.get('shortcutAppId'),'kmelia12');
  assert.equal(target.searchParams.has('pushId'),false);
});

test('external notification links fall back to the inbox',async()=>{
  const {calls}=await open({messageUrl:'https://other.example.org/silverpeas/Publication/81'});
  assert.deepEqual(calls,['worker','status','open','inbox']);
});

test('settings switch reflects the actual subscription on this device', async () => {
  const {page, controls} = await open();
  const button = controls['.push-toggle'];
  button.getAttribute = () => 'switch';
  button.setAttribute = (name, value) => button[name] = value;
  let visible;
  page.spPushPanel.classList = {toggle: (_, active) => visible = active};
  page.spPush.render();
  assert.equal(button['aria-checked'], 'false');
  await button.onclick();
  assert.equal(button['aria-checked'], 'true');
  assert.ok(page.spPush.isActive() && visible);
  await button.onclick();
  assert.equal(button['aria-checked'], 'false');
  assert.ok(!page.spPush.isActive() && !visible);
});
