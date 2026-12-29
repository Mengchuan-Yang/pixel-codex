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
  setTimeout(){},clearTimeout(){}});
vm.runInContext(fs.readFileSync(__dirname+'/assets/hub.js','utf8'),context);
vm.runInContext(fs.readFileSync(__dirname+'/assets/ui.js','utf8'),context);
const run=s=>vm.runInContext(s,context);
const touch=(k,y,x=20)=>events['touch'+k]({cancelable:true,preventDefault(){},touches:k==='end'?[]:[{clientX:x,clientY:y}],changedTouches:[{clientY:y}]});
function stroke(...ys){touch('start',500);ys.forEach(y=>touch('move',y));touch('end',ys.at(-1))}
const count=()=>run('proj().chats.length');
run("actions.example();input.value='草稿';input.oninput()");
let n=count();
stroke(465);assert.equal(count(),n);
stroke(345,482);assert.equal(count(),n);
touch('start',500);touch('move',300);touch('cancel',300);assert.equal(count(),n);
touch('start',500);touch('move',300,300);touch('end',300);assert.equal(count(),n);
run('sc.scrollTop=0');stroke(260);assert.equal(count(),n);
touch('start',500);touch('move',400);run('sc.scrollTop=300');touch('move',320);touch('move',290);touch('end',290);assert.equal(count(),n);
stroke(470,390);assert.equal(count(),n+1);
assert.equal(run('current().title'),'新对话');
assert.equal(run('proj().chats.find(t=>t.id===0).draft'),'草稿');
stroke(360);assert.equal(count(),n+1);
run("make();$('#sheet input').value='第二个项目';$('#sheet form').onsubmit({preventDefault(){}});input.value='第一条';send()");
assert.equal(count(),1);
stroke(390);assert.equal(count(),2);assert.equal(run('proj().name'),'第二个项目');
assert.equal(run('state.projects[0].chats.length'),n+1);
assert.equal(JSON.parse(saved['pixel-preview-01']).projects[1].chats[1].messages[0].q,'第一条');
console.log('PASS: pull threshold, reversal, cancellation, horizontal swipe, scroll boundary, blank deduplication, project isolation, draft and message persistence');
run("go(proj().chats[1].id);sc.scrollTop=300");
const original=run("state.tid");
touch('start',500);touch('move',350);events.touchmove({touches:[{clientY:250,clientX:30},{clientY:300,clientX:90}]});touch('end',250);
assert.equal(run('state.tid'),original);
stroke(415);assert.equal(run('state.tid'),original);
stroke(414);assert.notEqual(run('state.tid'),original);
assert.equal(count(),2);
run("go("+original+");sc.scrollTop=0");
touch('start',500);touch('move',420);run('sc.scrollTop=300');touch('move',360);touch('move',250);touch('end',250);
assert.notEqual(run("state.tid"),original);
run('projects();sc.scrollTop=300');stroke(300);assert.equal(run('state.browse'),true);
run("dispatchAction('fold:0');drawer()");
assert.equal(run("state.projects[0].collapsed"),true);
run("dispatchAction('thread:0:0');input.value='<img src=x> &';input.oninput();send()");
assert.match(run("flow.innerHTML"),/&lt;img src=x&gt; &amp;/);
assert.equal(run('state.projects[0].collapsed'),false);
run("projects();input.value='新消息';input.oninput();send()");
assert.equal(run('current().messages[0].q'),'新消息');
assert.equal(run('state.pid'),0);
console.log('PASS: multitouch, exact threshold, continuous swipe, project list, escaped messages, project composer');
// Downward travel before reaching the top must never count.
run("state.pid=1;go(proj().chats[0].id);sc.scrollTop=0");
const blankID=run('current().id');
stroke(585);assert.equal(run('state.tid'),blankID);
stroke(650,525);assert.equal(run('state.tid'),blankID);
touch('start',500);touch('move',640);touch('cancel',640);assert.equal(run('state.tid'),blankID);
run("sc.scrollTop=90");touch('start',250);touch('move',460);run('sc.scrollTop=0');touch('move',500);touch('end',510);
assert.equal(run('state.tid'),blankID);
touch('start',300);touch('move',386);touch('end',386);
assert.equal(run('state.tid'),original);
run('sc.scrollTop=0');stroke(700);
assert.equal(run('state.tid'),original);assert.equal(run('state.pid'),1);
run("state.pid=0;go(2);sc.scrollTop=0;proj().chats.find(t=>t.id===4).pin=true");
stroke(650);assert.equal(run('state.tid'),3);
run("sc.scrollTop=0");stroke(650);assert.equal(run('state.tid'),4);
run("go(12);sc.scrollTop=0");stroke(650);assert.equal(run('state.tid'),12);
run("go(10);sc.scrollTop=155");touch('start',250);touch('move',370);run('sc.scrollTop=0');touch('move',430);touch('move',540);touch('end',540);
assert.equal(run('state.tid'),11);
console.log('PASS: top pull, blank, cancel, short pull, continuous pull, pinned order, earliest thread and project boundaries');
