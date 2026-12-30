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
const context=vm.createContext({hljs:require('../app/assets/vendor/highlight.min.js'),document:{querySelector,body:querySelector('body'),addEventListener(){}},
  window:{markdownit:require('../app/assets/vendor/markdown-it.min.js'),getSelection:()=>'',addEventListener(){}},localStorage:{getItem:k=>saved[k],setItem:(k,v)=>saved[k]=v},
  setTimeout(){},clearTimeout(){},setInterval(){},crypto:require("node:crypto").webcrypto});
for(const file of ['usage','history','tasks','files','web-preview','reading','hub','timers','git','recall','maintenance','context','desk','batches','client','suggestions','ui']){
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
assert.match(run("markdown('**ok** <img src=x>')"),/<strong>ok<\/strong> &lt;img/);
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

run(`current().running=false;
 service={followModel:'gpt-6.3-astra',followEffort:'high',models:[{name:'gpt-6.3-astra',label:'GPT-6.3-Astra',efforts:['high','max']},
 {name:'other',label:'Other',efforts:['high'],defaultEffort:'high'}]};showModels();
 dispatchAction('model:0');dispatchAction('effort:1')`);
assert.match(run("$('#pickModel').innerHTML"),/6.3 Astra/);
assert.equal(run("$('#pickEffort').textContent"),'Max');
assert.equal(JSON.parse(durable).effort,'max');
run("dispatchAction('model:0')");
assert.equal(run('state.effort'),'max');
run("dispatchAction('model:1')");
assert.equal(run('state.effort'),'high');
run("dispatchAction('effort:0');dispatchAction('model:0');closePanel()");
assert.equal(run('state.effort'),'high');
run("window.orig=state.pid;window.draftId=current().id;dispatchAction('workspace:0')");
assert.match(run("$('#workdir').innerHTML"),/Pixel Codex/);
assert.equal(run('current()'),undefined);
assert.equal(run('state.projects[window.orig].chats.find(c=>c.id===window.draftId)?.draft'),'after restart');
run("window.sent=[];rpc=(op,data)=>{if(op!=='catalog')window.sent.push({op,data});return new Promise(()=>{})};input.value='/model';send()");
assert.equal(run("window.sent.length"),0);
assert.match(run("sheet.innerHTML"),/推理强度/);
run("closePanel();input.value='check';state.effort='wrong';send()");
assert.equal(run('window.sent.length'),0);
run("dispatchAction('effort:1');send();dispatchAction('effort:0')");
assert.deepEqual(JSON.parse(run('JSON.stringify(window.sent.map(x=>[x.op,x.data.cwd,x.data.model,x.data.effort]))')),[['send','~/pixel-codex','gpt-6.3-astra','max']]);
assert.equal(run("current().pending.effort"),'max');
run("dispatchAction('model:-1')");
assert.equal(run("$('#pickEffort').textContent"),'High');
assert.match(run("runtimeTag({submitted:{turn:'t',model:'a',effort:'high'}},{id:'t',runtime:{contextModel:'a',used:['b'],effort:'high'}})"),/changed.*强度未核实.*请求 a High/);
assert.match(run("runtimeLabel({runtime:{contextModel:'a',used:['a'],effort:'max'}})"),/用量记录 · a · Max/);
assert.match(run("runtimeLabel({})"),/未核实/);
assert.equal(run("state.model"),undefined);
console.log('PASS project, model, effort, local /model, request snapshot, incompatible selection');
let rootDialogs=0;
context.window.PixelDevice.permission=()=>false;
context.window.PixelDevice.rootInfo=()=>{rootDialogs++};
run("preferences()");
assert.match(run("sheet.innerHTML"),/Root 权限/);
assert.equal(rootDialogs,0);
run("dispatchAction('rootInfo')");
assert.equal(rootDialogs,1);
console.log('PASS settings only open the native Root information dialog on demand');

// Cards change by entry, stay stable during rendering, and never execute a task.
run("closePanel();state.pid=0;go(null);window.testProject={name:'My project',chats:[]};window.testTopics=[{title:'Camera setup',cues:['verify','app','recovery']}]");
const batch=()=>JSON.parse(run("JSON.stringify(suggestForProject(window.testProject,window.testTopics))"));
let previous=batch();
for(let n=0;n<14;n++){
 const next=batch();
 assert.equal(new Set(next.map(x=>x[2])).size,3);
 assert.ok(next.every(x=>x[2].includes('Camera setup')&&x[3]==='Codex 本地记忆'));
 assert.ok(!next.some(x=>previous.some(y=>x[2]===y[2])));
 previous=next;
 run("window.testProject=JSON.parse(JSON.stringify(window.testProject))");
}
assert.doesNotMatch(run("JSON.stringify(window.testProject)"),/Camera setup/);
run("window.testTopics=[];window.testProject.memory='偏好一';");
assert.ok(batch().every(x=>x[3]==='项目记忆'));
run("window.testProject.memory='';window.testProject.chats=[{remote:'a',title:'secret: abc123'},{remote:'b',title:'你好，请检查一下'}]");
assert.ok(batch().every(x=>x[3]==='项目起步'));
run("window.testProject.chats=[{remote:'a',title:'设计方案',pin:true}]");
assert.ok(batch().every(x=>x[3]==='置顶对话'));
run("window.originalIdea=JSON.stringify(ideas);toggleDeck()");
assert.equal(run("JSON.stringify(ideas)===window.originalIdea"),true);
run("toggleDeck();toggleDeck()");
assert.equal(run("JSON.stringify(ideas)===window.originalIdea"),false);
run("input.value='draft';input.oninput();window.beforeCount=window.sent.length;dispatchAction('moreIdeas')");
assert.equal(run("input.value"),'draft');
run("useIdea(0)");
assert.match(run("input.value"),/^draft\n/);
assert.equal(run("window.beforeCount===window.sent.length"),true);
console.log('PASS local memory, new batches, stability, privacy, draft only');

assert.match(run("markdown('|a|b|\\n|---|---|\\n|1|2|')"),/<table>/);
assert.match(run("markdown('[example](https://example.org)')"),/data-url="https:\/\/example.org"/);
assert.doesNotMatch(run("markdown('![img](https://example.org/x.png) <script>alert(1)</script> [bad](javascript:alert)')"),/<img|<script|data-url="javascript:/);
assert.equal(run("percent({window:200,context:50})"),25);
assert.equal(run("percent({})"),null);
assert.match(run("highlight('中文测试<>','测试')"),/<mark>测试<\/mark>&lt;&gt;/);
for(const code of ['~~~js\nlet n=1\n~~~','    const x = 1;']){
 const html=run('markdown('+JSON.stringify(code)+')');
 assert.match(html,/data-code="wrap" aria-pressed="false"/);
 assert.match(html,/<pre><code/);
 assert.doesNotMatch(html,/unwrapped/);
}
assert.doesNotMatch(run("markdown('单行 `code`')"),/data-code=/);
const extracted=text=>Array.from(run('messagePaths({a:'+JSON.stringify(text)+'})'));
assert.deepEqual(extracted('/sdcard/Download/第一 张.png， [视频](movie.mp4) 和 `/sdcard/Download/第二张.png`，![重复](/sdcard/Download/第二张.png)\n`result/data.xyz`'),['/sdcard/Download/第一 张.png','movie.mp4','/sdcard/Download/第二张.png','result/data.xyz']);
assert.deepEqual(extracted('https://host.com/file.png [a](https://host.com/file.png)\n~~~sh\ncat /sdcard/abc.txt\n~~~\n\n    /mock/test.jpg\n\n`../secret.txt`'),[]);
assert.deepEqual(extracted('[A](file:///sdcard/Download/hello%20world.jpg)\n[B](sandbox:/sdcard/Download/B.gif)'),['/sdcard/Download/hello world.jpg','/sdcard/Download/B.gif']);
assert.doesNotMatch(run('outputRows({a:'+JSON.stringify('`/sdcard/<img src=x>.png`')+',status:"completed"})'),/<img /);
assert.match(run('filePaths({cwd:"/test/project"},"foo/note.txt")'),/data-path="\/test\/project\/foo"/);
assert.match(run('markdown("~~~html\\n<button>A</button>\\n~~~")'),/data-web="chrome"/);
console.log('PASS ordered local outputs, path aliases, escaped names, code and remote URL exclusion');
for(const path of ['/sdcard/Download/Pixel-Codex-2.7.1-UI.html','/sdcard/Download/trial.v3.tar.gz','/sdcard/文件.夹/音乐.2026.12.mp4']){
 for(const tail of ['。','.',', next',''])assert.deepEqual(extracted('已保存至 '+path+tail),[path]);
}
assert.deepEqual(extracted('下载完成：Download/clip.1080p.mp4，Download/第二 部.mp4'),['Download/clip.1080p.mp4','Download/第二 部.mp4']);
assert.match(run("filePaths({cwd:'/project'},'Download/test.mp4')"),/data-path="\/storage\/emulated\/0\/Download\/test.mp4"/);
assert.match(run("filePaths({cwd:'/project'},'./Download/test.mp4')"),/data-path="\/project\/Download\/test.mp4"/);
const sourceCode='pattern = /\\(test\\)/';
assert.ok(run('markdown('+JSON.stringify('~~~text\n'+sourceCode+'\n~~~')+')').includes(sourceCode));
assert.ok(run('markdown('+JSON.stringify('公式 \\(a+b\\)')+')').includes('\\(a+b\\)'));
console.log("PASS Markdown, tables, link protocol, HTML isolation, meter and highlighting");

run("service={account:'chatgpt',plan:'prolite',profile:{key:'a',name:'Test <Name>',username:'sample',avatar:'YQ=='}};drawer();account()");
for(const html of [run('aside.innerHTML'),run('sheet.innerHTML')]){
 assert.match(html,/Test &lt;Name&gt;/);
 assert.match(html,/@sample/);
 assert.match(html,/data:image\/jpeg;base64,YQ==/);
}
run("state.aliases={a:'private'};service.profile={key:'b',mail:'x•••@example.com'};drawer();account()");
assert.doesNotMatch(run('sheet.innerHTML+aside.innerHTML'),/private|@sample|YQ==/);
console.log('PASS account rendering and switch isolation');

assert.equal(run("fullAccess({},null)"),false);
run("service.fullAccess=true");
assert.equal(run("fullAccess({},{})"),true);
for(const expr of ['{readonly:true},{}','{restricted:true},{}','{},{plan:true}'])
 assert.equal(run('fullAccess('+expr+')'),false);
console.log('PASS full access requires paired service opt-in and honors project and Plan settings');
(async()=>{
 run("body.classList.add('open');$('#needle').value='example';$('#searchScope').value=0;$('#searchKind').value='';$('#day').value='';window.count=0;rpc=async()=>{if(++window.count>4)throw Error('runaway');return {chats:[],cursor:window.count%2?'a':'b'}}");
 await run('fullSearch()');
 assert.equal(run('window.count'),3);
 assert.match(run("$('#progress').textContent"),/1 处未能读取/);
 run("window.pendingChat={pending:{nonce:'previous'}};rpc=async()=>({remote:'stale',turn:'stale'});window.restore=recover(proj(),window.pendingChat);window.pendingChat.pending={nonce:'next'}");
 await run('window.restore');
 assert.equal(run('window.pendingChat.pending.nonce'),'next');
 assert.equal(run('window.pendingChat.remote'),undefined);
 console.log('PASS cyclic history pagination and delayed recovery responses');
})().catch(error=>{console.error(error);process.exitCode=1});
