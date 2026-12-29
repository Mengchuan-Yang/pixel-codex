// Local state and gesture regression checks. No device or WebView needed.
const assert=require('node:assert/strict');
const fs=require('node:fs'),vm=require('node:vm');
const elements={},saved={},events={};
function querySelector(id){
 if(!elements[id]){
   let classes=new Set();
   elements[id]={style:{setProperty(){}},dataset:{},classList:{add(...a){a.forEach(x=>classes.add(x))},remove(...a){a.forEach(x=>classes.delete(x))},contains:x=>classes.has(x),toggle(x,on){on?classes.add(x):classes.delete(x)}},
     scrollHeight:1000,clientHeight:700,scrollTop:300,blur(){},focus(){},addEventListener:(k,fn)=>events[k]=fn};
 }
 return elements[id];
}
const context=vm.createContext({document:{querySelector,body:querySelector('body'),addEventListener(){}},
  window:{getSelection:()=>'',addEventListener(){}},localStorage:{getItem:k=>saved[k],setItem:(k,v)=>saved[k]=v},
  setTimeout(){},clearTimeout(){},setInterval(){},crypto:require("node:crypto").webcrypto});
for(const file of ['hub','client','ui']){
 vm.runInContext(fs.readFileSync(__dirname+'/../app/assets/'+file+'.js','utf8'),context);
}
const run=s=>vm.runInContext(s,context);
function stroke(delta){
 events.touchstart({touches:[{clientX:50,clientY:430}]});
 events.touchmove({touches:[{clientX:50,clientY:430+delta}]});
 events.touchend({touches:[],changedTouches:[{clientY:430+delta}]});
}
run("go(create().id);input.value='first draft';input.oninput();sc.scrollTop=300");
const id=run('state.tid');
stroke(-85);assert.equal(run('state.tid'),id);
stroke(-100);assert.notEqual(run('state.tid'),id);
stroke(-140);assert.equal(run('proj().chats.length'),2);
run('sc.scrollTop=0');stroke(100);
assert.equal(run('state.tid'),id);
assert.equal(run('input.value'),'first draft');
run("dispatchAction('compose:1');sc.scrollTop=0");
stroke(148);assert.equal(run('state.pid'),1);
assert.equal(run('proj().chats.length'),1);
run("go(null);toggleDeck()");
assert.match(run('flow.innerHTML'),/收起推荐/);
run("toggleDeck();proj().memory='<script>bad</script>';toggleDeck()");
assert.doesNotMatch(run('flow.innerHTML'),/<script>/);
assert.match(run("markdown('**ok** <img src=x>')"),/<b>ok<\/b> &lt;img/);
run("toggleDeck();go(proj().chats[0].id);current().attachment={data:'blob'};current().messages=[{q:'hi',a:'secret reply'}];save()");
assert.doesNotMatch(saved['pixel-codex-1'],/blob|secret reply/);
assert.match(saved['pixel-codex-1'],/first draft/);
run("mergeChat(proj(),{remote:'r',created:4,title:'version 1'});mergeChat(proj(),{remote:'r',created:4,title:'version 2'});order(proj())");
assert.equal(run("proj().chats.filter(c=>c.remote==='r').length"),1);
assert.equal(run("linked(proj(),'r').title"),'version 2');
run("current().running=true;sizeInput()");
assert.equal(run("$('#send').dataset.a"),'stop');
console.log('PASS Android UI state: timeline, boundaries, isolation, recommendations, escaping, storage, dedup, stop');

context.localStorage.removeItem=k=>{delete saved[k]};
let durable=null;
context.window.PixelDevice={readState:()=>durable,saveState:value=>{durable=value;return true}};
assert.equal(run("JSON.parse(readState()).projects[0].chats.some(c=>c.draft==='first draft')"),true);
run("save()");
assert.equal(saved['pixel-codex-1'],undefined);
assert.ok(durable.includes('first draft'));
run("input.value='after restart';input.oninput()");
assert.match(durable,/after restart/);
assert.doesNotMatch(durable,/secret reply|blob/);
run("mergeChat(proj(),{remote:'s',created:4,title:'newer'});order(proj())");
assert.equal(run("proj().chats.filter(c=>c.created===4)[0].remote"),"s");
run("calls.set(pageId+'-40',{resolve:()=>{throw Error('stale page')}});receive('old-40','{}')");
assert.equal(run("calls.has(pageId+'-40')"),true);
console.log('PASS durable drafts: migration, synchronous storage, ordering ties, stale response isolation');
