const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const root = path.join(__dirname, '../src/main/resources/web');
const storage = new Map();
const ctx = vm.createContext({window:{}, navigator:{language:'fr-FR'},
  document:{documentElement:{}, querySelectorAll:()=>[]},
  localStorage:{getItem:k=>storage.get(k), setItem:(k,v)=>storage.set(k,v)}});
vm.runInContext(fs.readFileSync(path.join(root,'i18n.js'),'utf8'),ctx);
const i = ctx.window.PccI18n;
assert.equal(i.language,'fr');
for (const [key, row] of Object.entries(i.catalog)) {
  const placeholders = s => [...s.matchAll(/\{(\w+)\}/g)].map(m=>m[1]).sort();
  for (const lang of i.languages) {
    assert(row[lang]?.length, `${key}: missing ${lang}`);
    assert.deepEqual(placeholders(row[lang]),placeholders(row.en),`${key}: ${lang} placeholders`);
  }
}
const app = ['app.js','operating-map.js','competition.js','intention.js'].map(file=>fs.readFileSync(path.join(root,file),'utf8')).join('\n');
const html = fs.readFileSync(path.join(root,'index.html'),'utf8');
for (const m of app.matchAll(/\bt\('([^']+)'/g)) if(!['Competition ','Competition action '].includes(m[1])) assert(i.catalog[m[1]],`Missing dynamic key ${m[1]}`);
for(const key of ["Confirming batch standstill","Withdrawing old permissions","Sequential admission","Held for inspection","Batch resolved","Confirming stop","Waiting for MA withdrawal","Waiting in this batch","Admitted; MA still required","Batch restriction lifted","Stop and await verification"])assert(i.catalog[key]);

for (const m of html.matchAll(/data-i18n(?:-title|-aria)?="([^"]+)"/g)) assert(i.catalog[m[1]],`Missing HTML key ${m[1]}`);
for (const lang of i.languages) {
  i.set(lang);
  assert.equal(i.language,lang);
  assert.equal(storage.get('skypcc.language'),lang);
  assert.equal(i.code('FUTURE_UNKNOWN_CODE'),'FUTURE_UNKNOWN_CODE');
  assert.equal(i.t('Train {name}',{name:'$& <A>'}),'Train $& <A>');
  assert(!i.t('{n} active',{n:3}).includes('{n}'));
  assert.notEqual(i.code('NO_EXIT_CAPACITY'),'NO_EXIT_CAPACITY');
  for (const result of ['ROUTE_UNAVAILABLE','NO_PENDING_SR','SR_TARGET_TOO_FAR','ROUTE_MISMATCH'])
    assert.notEqual(i.code(result),result,`${lang}: untranslated SR result ${result}`);
}
i.set('de'); assert.equal(i.language,'en');
ctx.localStorage.getItem=()=>{throw new Error('denied');};
ctx.localStorage.setItem=()=>{throw new Error('denied');};
vm.runInContext(fs.readFileSync(path.join(root,'i18n.js'),'utf8'),ctx);
ctx.window.PccI18n.set('ja');
assert.equal(ctx.window.PccI18n.language,'ja');
console.log(`PASS ${Object.keys(i.catalog).length} four-language keys, placeholders, code fallback and storage failure`);
