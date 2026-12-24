const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = fs.readFileSync('mobile-war/src/main/webapp/spmobile/app-qr.js', 'utf8');

function draw(url) {
  const modules = [];
  const ctx = {
    fillRect(x, y, w, h) {
      if (this.fillStyle === '#000') modules.push({x, y, w, h});
    }
  };
  const canvas = {
    setAttribute(k,v) { this[k] = v; },
    getContext() { return ctx; }
  };
  const env = {window:{}, document:{createElement:()=>canvas}};
  vm.runInNewContext(source, env);
  let result;
  env.window.drawAppQR({appendChild(node){ result = node; }},url,'Scan');
  assert.equal(result, canvas);
  assert.equal(result.role, 'img');
  assert.equal(result.width,result.height);
  assert.ok(modules.length > 100);
  for (const {x,y,w,h} of modules) {
    assert.equal(w,h);
    assert.ok(x >= 4*w && y >= 4*h && x+w <= result.width-4*w && y+h <= result.height-4*h);
  }
  return modules;
}

test('QR generation works offline, preserves a quiet zone and distinguishes ports',()=>{
  const entry = '/silverpeas/spmobile/spmobil.jsp';
  const base = 'https://mobile.example.org';
  assert.notDeepEqual(draw(base+entry),draw(base+':18445'+entry));
  draw('https://'+'a'.repeat(60)+'.example.org:8443'+entry);
});
