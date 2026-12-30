'use strict';
// Keep drafts and thread references. Rehydrate transcripts from Codex on demand.
const volatileKeys=new Set(['messages','loading','failure','cursor','older','attachment','running','sending',
 'loaded','watch','readError','skillNames','refreshing','approval','ticket','steering','usage','titlePending','titleWatch','renaming','refreshAfter']);
let service=null,connecting=false,offline='',sequence=0,choice=null;
const calls=new Map();
const nextId=()=>state.serial=Math.max(Date.now(),(state.serial||0)+1);
const nonce=()=>Array.from(crypto.getRandomValues(new Uint8Array(16)),b=>b.toString(16).padStart(2,'0')).join('');
// Native callbacks can arrive after a WebView navigation. Never reuse IDs across pages.
const pageId=nonce();
// Do not parse replies as JavaScript source. Native code waits for the
// per-page ID before switching away from the compatibility callback.
let replyPort=null;
window.addEventListener('message',event=>{
 if(replyPort||event.data!=='workspace-replies'||event.ports?.length!==1)return;
 replyPort=event.ports[0];
 replyPort.onmessage=({data})=>{
  if(typeof data!=='string'||!data.startsWith(pageId+'-'))return;
  const end=data.indexOf('\n');
  if(end>0)receive(data.slice(0,end),data.slice(end+1));
 };
 replyPort.postMessage(pageId);
});
function rpc(op,args={}){
 return new Promise((resolve,reject)=>{
  if(!window.PixelLink){reject({offline:true,error:'本机服务不可用'});return}
  const id=pageId+'-'+(++sequence);
  calls.set(id,{resolve,reject});
  PixelLink.call(id,JSON.stringify({op,...args}));
 });
}
function receive(id,line){
 const entry=calls.get(id);calls.delete(id);if(!entry)return;
 let reply;
 try{reply=JSON.parse(line)}catch{reply={error:'响应不完整',uncertain:true}}
 if(reply.offline){service=null;offline=reply.error;connectionLabel();planReconnect()}
 if(reply.ok)entry.resolve(reply.data);else entry.reject(reply);
}
function accountName(){
 if(!service)return '尚未连接';
 return service.account?([service.account,service.plan].filter(Boolean).join(' · ')):'请在 Termux 登录 Codex';
}
function connectionLabel(){
 $('#threadCLI').hidden=!current()?.remote||!service?.termux;
 if(body.classList.contains('drawer')&&$('.identity .profile'))$('.identity .profile').innerHTML=profileSide();
 if(body.classList.contains('modal')&&$('#profileView'))account();
 syncComposer();
 const b=$('#connection');
 b.hidden=!!service;
 b.textContent=connecting?'正在连接本机 Codex…':'本机服务离线 · 点按重连';
}
function order(p){
 p.chats.sort((a,b)=>b.created-a.created||
  (a.remote&&b.remote?b.remote.localeCompare(a.remote):b.id-a.id));
}
function linked(p,remote){return p.chats.find(c=>c.remote===remote)}
function mergeChat(p,info){
 let c=linked(p,info.remote);
 if(!c){
  c={id:nextId(),draft:'',messages:[],...info};p.chats.push(c);
 }else{
  if(!c.running&&info.updated>c.updated)c.loaded=false;
  Object.assign(c,info);
  if(c.pendingName)c.title=c.pendingName;
 }
 if(info.titlePending&&!c.pendingName)watchTitle(p,c);
 return c;
}
async function syncProject(p,older=false){
 if(p.refreshing)return;
 p.refreshing=true;
 try{
  const {cwd}=await rpc('project',{cwd:p.cwd});
  p.cwd=cwd;
  const page=await rpc('list',{cwd,cursor:older?p.cursor:null});
  for(const row of page.chats)mergeChat(p,row);
  if(page.titleBatch)restoreBatch(p,page.titleBatch);
  p.cursor=page.cursor;order(p);p.failure='';
  for(const a of service?.active||[]){
   if(a.cwd!==cwd)continue;
   const c=linked(p,a.remote);
   if(c&&!c.running&&!c.pending){c.running=true;c.turn=a.turn;if(a.nonce)window.PixelDevice?.watch?.(a.nonce);watch(p,c)}
  }
  save();
 }catch(e){p.failure=e.error||'无法读取项目'}
 finally{p.refreshing=false;refreshTrees()}
}
async function openDispatch(){
 if(editingDocument()){deferredLaunch=true;return}
 const id=window.PixelDevice?.dispatch?.();
 if(!id)return;
 if(id!=='all')try{
  const row=await rpc('monitor',{nonce:id});
  const i=state.projects.findIndex(p=>p.cwd===row.cwd);
  const c=i>=0&&linked(state.projects[i],row.remote);
  if(c){jumpToTurn(state.projects[i],c,row.turn);return}
 }catch{}
 activity();
}
let retryConnection=0;
function planReconnect(){
 if(service||connecting||document.hidden||retryConnection)return;
 retryConnection=setTimeout(()=>{
  retryConnection=0;
  if(!service&&!document.hidden)reconnect();
 },6000);
}
async function reconnect(){
 if(connecting)return;
 clearTimeout(retryConnection);retryConnection=0;
 connecting=true;connectionLabel();
 try{
  service=await rpc('hello');offline='';connectionLabel();
  for(const p of state.projects){
   for(const c of [...p.chats])if(c.pending&&!c.sending)await recover(p,c);
  }
  await Promise.all(state.projects.map(p=>syncProject(p)));
  if(current()?.remote)await loadCurrent(true);
  await openDispatch();
  if(service?.resumePoints?.length){
   if(state.hub)toolGrid(true);
   else if(!window.resumeHint){window.resumeHint=true;toast('已保存任务断点，可在底栏「更多」继续')}
  }

 }catch(e){service=null;offline=e.error||'连接失败'}
 finally{connecting=false;connectionLabel();planReconnect()}
}
let backgroundSince=0;
document.addEventListener('visibilitychange',()=>{
 if(document.hidden){clearTimeout(retryConnection);retryConnection=0;backgroundSince=Date.now();return}
 if(!service||Date.now()-backgroundSince>30000)reconnect();
});
// Avoid detaching a selected answer while the reader is copying text.
// Updates to other rows can be displayed immediately. The next selection
// change flushes the latest state even if the server sends no more packets.
let pendingPaint=null;
function selectedIn(node){
 const selection=window.getSelection();
 return !!selection?.rangeCount&&!selection.isCollapsed&&selection.getRangeAt(0).intersectsNode(node);
}
document.addEventListener('selectionchange',()=>{
 if(!pendingPaint)return;
 if(pendingPaint!==current())pendingPaint=null;
 else if(!selectedIn(flow))paint(pendingPaint);
});
function paint(c,follow=false,latest=null){
 if(current()!==c)return;
 $('#threadCLI').hidden=!c.remote||!service?.termux;
 $('#threadDirectory').hidden=!c.messages.length;
 const row=streamingRow(c,latest);
 if(!follow&&!c.approval&&!c.readError&&(latest||pendingPaint===c)&&selectedIn(row||flow)){
  pendingPaint=c;sizeInput();return;
 }
 pendingPaint=null;
 if(row&&!follow&&$('#send').dataset.a==='stop'){
  const end=atEnd();
  if(patchAnswer(c,latest,row)){
   // Everything above the tail is unchanged. A reader away from the
   // bottom needs no layout readback or adjustment.
   if(end)toEnd();
   return;
  }
 }
 if(follow)endFinding();
 const position=follow?null:readPosition();
 flow.className='';
 if(!patchTranscript(c,latest)){
  const reading=captureReading(flow);
  flow.innerHTML=transcript(c);
  indexTranscript(c);typeset();restoreReading(flow,reading);
 }
 reconnectWeb();sizeInput();
 restorePosition(position);
 refreshFound();
 if(!drag)feedback(0);
}
async function loadCurrent(force=false,older=false){
 const p=proj(),c=current();
 if(!c?.remote||(c.loaded&&!force)||!service)return;
 if(c.loading){if(force&&!older)c.refreshAfter=true;return}
 c.loading=true;
 try{
  const result=await rpc('read',{cwd:p.cwd,remote:c.remote,cursor:older?c.older:null});
  const live=c.running&&c.messages.find(m=>m.id===c.turn&&m.status==='inProgress');
  const ids=new Set(c.messages.map(m=>m.id));
  const overlap=!older&&result.cursor&&result.messages.length?c.messages.findIndex(m=>m.id===result.messages[0].id):-1;
  if(older&&result.cursor&&result.cursor===c.older)throw {error:'历史分页重复，请刷新'};
  const merged=older?[...result.messages.filter(m=>!ids.has(m.id)),...c.messages]:
   [...c.messages.slice(0,Math.max(0,overlap)),...result.messages];
  c.messages=merged;
  if(live&&!older)updateMessage(c,live);
  if(!older){c.usage=result.usage;meter();trackCliChat(c,result.active)}
  rememberOutputs(p,c);
  if(overlap<=0)c.older=result.cursor;c.loaded=true;c.readError='';
  paint(c,!older&&!force);
 }catch(e){c.readError=e.error||'历史暂时不可用';paint(c)}
 finally{
  c.loading=false;
  if(c.refreshAfter){delete c.refreshAfter;c.loaded=false;if(current()===c)loadCurrent(true)}
 }
}
function updateMessage(c,item){
 const i=c.messages.at(-1)?.id===item.id?c.messages.length-1:c.messages.findIndex(m=>m.id===item.id);
 if(i<0)c.messages.push(item);else c.messages[i]=item;
}
function bind(p,c,ack){
 const dup=linked(p,ack.remote);
 if(dup&&dup!==c){
  p.chats.splice(p.chats.indexOf(dup),1);
  if(proj()===p&&state.tid===dup.id)state.tid=c.id;
 }
 if(service?.resumePoints)service.resumePoints=service.resumePoints.filter(r=>r.remote!==ack.remote);
 c.remote=ack.remote;c.turn=ack.turn;delete c.model;
 c.created=ack.created||c.created;c.running=true;c.sending=false;
 const pending=c.pending;
 c.dispatchId=pending.nonce;
 c.submitted={turn:ack.turn,mode:ack.mode,approval:ack.approval,reviewer:ack.reviewer,model:pending.model,effort:pending.effort};
 if(pending.queued){
  c.queue=c.queue.filter(x=>x.nonce!==pending.nonce);
  for(const q of c.queue)if(q.after===pending.after)q.after=ack.turn;
 }else if(c.draft===pending.text)c.draft='';
 delete c.pending;delete c.attachment;
 let sent=[];
 if(!pending.queued){
  sent=(c.files||[]).splice(0,pending.fileCount||0);
  if(!c.files?.length)delete c.files;
 }
 updateMessage(c,{id:c.turn,q:pending.text,a:'',status:'inProgress',steps:[]});
 order(p);
 if(save())for(const f of sent)if(f.id)window.PixelLink?.discard?.(f.id);
 if(current()===c){input.value=c.draft;syncSelection();paint(c,true)}
 refreshTrees();watch(p,c);
 if(ack.titlePending&&!c.pendingName)watchTitle(p,c);
 if(c.pendingName)writeTitle(p,c,c.pendingName).catch(()=>toast('对话名称暂未同步，请重新保存名称'));
}
async function recover(p,c){
 const pending=c.pending;if(!pending)return;
 const ack=await rpc('recover',{nonce:pending.nonce});
 if(c.pending!==pending)return;
 if(ack.starting){setTimeout(()=>{if(c.pending===pending)recover(p,c).catch(()=>{})},1300);return}
 if(ack.turn&&ack.remote){bind(p,c,ack);return}
 if(ack.remote&&!linked(p,ack.remote))c.remote=ack.remote;
 delete c.pending;c.sending=false;c.loaded=false;
 c.readError='请核对历史记录后再发送，草稿已保留';
 save();if(current()===c){render(false);toast(c.readError)}
}

async function send(confirmed=false){
 if(openingTerminal||window.powerBusy)return;
 const text=input.value.trim();if(!text)return;
 if(text==='/model'&&!attachmentOwner().files?.length){
  input.value='';input.oninput();models();return;
 }
 if(!service){connection();return}
 if(!service.permissionModes&&['auto','custom'].includes(permissionMode(proj(),current()))){toast('请先更新本机服务');return}
 if(current()?.pending){toast('请先核对上次发送');return}
 const {model,effort,invalid}=selection();
 if(invalid){models();return}
 const p=proj();
 if(fullAccess(p,attachmentOwner())&&p.chats.some(x=>x!==current()&&(x.running||x.sending)))toast('同项目正在并行执行，请留意文件冲突');
 if(!confirmed&&!fullAccess(p,attachmentOwner())&&!p.readonly&&!attachmentOwner().plan&&p.chats.some(x=>x!==current()&&(x.running||x.sending))){
  panel('同一项目仍有任务执行中','<p>两个任务可能同时修改文件。</p>'+btn('confirmSend','up','确认并行执行')+btn('dismiss','','取消'));return;
 }
 if(!current()){
  state.browse=state.hub=false;
  const c=create();
  for(const key of ['plan','plugin','files']){c[key]=p[key];delete p[key]}
  p.homeDraft='';
 }
 const c=current();
 if(c.running||c.sending||c.pending){toast('正在确认上一次发送的状态');return}
 if(c.remote&&(!c.loaded||c.loading)){toast('请先加载并核对历史会话');loadCurrent(true);return}
 c.draft=text;c.pending={nonce:nonce(),text,fileCount:c.files?.length||0,model:model?.name,effort};c.sending=true;
 if(!c.remote&&!c.pendingName)c.title=Array.from(text).slice(0,36).join('');
 if(!save()){delete c.pending;c.sending=false;return}
 render(false);
 try{
  window.PixelDevice?.watch?.(c.pending.nonce);
  const ack=await rpc('send',{cwd:p.cwd,remote:c.remote,text,autoTitle:!c.remote&&!c.pendingName,nonce:c.pending.nonce,model:c.pending.model,
    effort:c.pending.effort,following:!state.model,permissionMode:permissionMode(p,c),readonly:p.readonly===true,full:fullAccess(p,c),plan:c.plan,skill:c.plugin,attachments:c.files});
  c.loaded=true;c.readError='';bind(p,c,ack);
 }catch(e){
  c.sending=false;
  if(!e.uncertain)delete c.pending;
  c.readError=e.error||'发送失败';
  if(current()===c){render(false);toast(c.readError)}
  save();if(e.uncertain||e.error?.includes('重新选择'))reconnect();
 }
}
function statusChanged(previous,item){
 const before=previous?.steps||[],after=item.steps||[];
 return !previous||previous.id!==item.id||previous.q!==item.q||previous.a!==item.a||
  previous.error!==item.error||previous.status!==item.status||
  before.length!==after.length||before.some((step,i)=>step!==after[i])||
  JSON.stringify(previous.runtime)!==JSON.stringify(item.runtime);
}
function receiveStatus(c,item){
 const previous=c.messages.at(-1),active=item.status==='inProgress';
 const changed=c.running!==active||statusChanged(previous,item)||
  JSON.stringify(c.approval)!==JSON.stringify(item.approval);
 if(item.usage)c.usage={...c.usage,...item.usage};
 if(!changed){if(item.usage&&c===current())meter();return}
 const runningChanged=c.running!==active;
 c.approval=item.approval;
 updateMessage(c,item);
 c.running=active;
 if(c!==current())return;
 if(runningChanged)syncSelection();else if(item.usage)meter();
 if(item.a&&item.a!==previous?.a&&!atEnd())markNewAnswer(true);
 paint(c,false,item);
}
async function watch(p,c){
 const turn=c.turn;
 if(c.watch!==undefined&&c.watch===turn)return;
 c.watch=turn;
 try{
  while(c.running&&c.turn===turn){
   const item=await rpc('status',{cwd:p.cwd,remote:c.remote,turn:c.turn});
   if(c.turn!==turn)return;
   if(!turn&&item.id){c.turn=item.id;watch(p,c);return}
   if(item.id!==turn)throw {error:'轮次发生变化，请刷新会话'};
   if(item.approval&&item.approval.token!==c.approval?.token&&current()!==c)toast(p.name+' · 有操作等待审批');
   receiveStatus(c,item);
   if(!c.running){
    rememberOutputs(p,c);
    c.dot=current()!==c;c.loaded=false;save();refreshTrees();

    if(current()===c)await loadCurrent(true);
    if(c.queue?.length)setTimeout(()=>drain(p,c,item),0);
    break;
   }
   await new Promise(r=>setTimeout(r,document.hidden?6500:420));
  }
 }catch(e){
  if(c.turn!==turn)return;
  c.running=false;c.loaded=false;c.approval=null;c.readError=e.error;
  paint(c);if(service&&current()===c)await loadCurrent(true);
 }finally{if(c.watch===turn)delete c.watch}
}
async function control(op,allow,token){
 const c=current();if(!c?.running)return;
 if(op==='approve'&&(!token||c.approval?.token!==token)){toast('审批状态已变化');return}
 try{
  const ack=await rpc(op,{cwd:proj().cwd,remote:c.remote,turn:c.turn,token,allow});
  toast(op==='stop'?'已请求停止':ack.allowed?'已允许本次操作':'已拒绝');
  if(op==='approve'){c.approval=null;paint(c)}
 }catch(e){toast(e.error)}
}
const rendered=new WeakMap();
function markdown(text,owner){
 const old=owner&&rendered.get(owner);
 if(old?.text===text&&old)return old.html;
 let html=esc(text||'');
 try{if(rich)html=rich.render(String(text||''))}catch{}
 if(owner)rendered.set(owner,{text,html});
 return html;
}
function historyButton(){return btn('history','up','查看更早消息','trace')}
function turnMarkup(c,m,i){
  const steps=m.steps||[];
  const status=m.status==='inProgress'?(c.running?'正在处理…':'状态待核对'):
   m.status==='interrupted'?'已停止':m.status==='failed'?'执行失败':'';
  const long=m.a?.length>4000&&m.status!=='inProgress';
  const live=m.status==='inProgress'?' data-live':'';
  return '<div class="turn"'+live+' data-index="'+i+'" data-turn="'+esc(m.id)+'">'+(m.q?'<div class="user">'+esc(m.q)+'</div>':'')+
   (steps.length?'<details><summary>'+steps.length+' 个操作</summary>'+steps.map(x=>'<pre>'+esc(x)+'</pre>').join('')+'</details>':'')+
   (long?'<details class="long"><summary>展开长回复 · '+m.a.length+' 字</summary>':'')+
   '<div class="reply rich">'+markdown(m.a,m)+'</div>'+(long?'</details>':'')+
   (m.a&&m.status!=='inProgress'?'<div class="replyTools">'+btn('copyReply','','复制','')+btn('quoteReply','','引用','')+btn('message','dots',c.stars?.includes(m.id)?'已收藏':'更多','')+'</div>':'')+
   outputRows(m)+runtimeTag(c,m)+
   (m.q&&['failed','interrupted'].includes(m.status)?btn('retryText','edit','取回问题，核对后重试'):'')+
   (status||m.error?'<div class="meta">'+esc(status)+' '+esc(m.error||'')+'</div>':'')+'</div>';
}
function transcript(c){
 const prompt=c.approval;
 return (c.older?historyButton():'')+c.messages.map((m,i)=>turnMarkup(c,m,i)).join('')+(c.sending?'<div class="meta">正在提交…</div>':'')+
 (c.readError?btn('refresh','down',esc(c.readError)+' · 刷新','trace'):!c.messages.length&&!c.sending?'<div class="meta">正在读取会话…</div>':'')+
 (prompt?'<div class="approval"><strong>等待确认 · '+esc(proj().name)+'</strong><p>'+esc(prompt.cwd)+'</p><pre>'+esc(prompt.command)+'</pre>'+esc(prompt.reason)+
 '<p>两分钟内未确认将拒绝此操作</p>'+btn('decision:0:'+prompt.token,'','拒绝','chip')+btn('decision:1:'+prompt.token,'check','仅允许本次','chip')+'</div>':'');
}
function connection(){
 panel('本机服务','<p>'+esc(service?service.version+' · '+accountName():offline||'尚未连接')+'</p>'+
 '<p>打开 Termux 后回到这里重连。若服务没有启动，在 Termux 执行</p><pre>~/.local/lib/pixel-codex/control start</pre>'+
 btn('refresh','down','重新连接')+btn('termux','laptop','打开 Termux'));
 reconnect();
}

function make(){
 panel('新建项目','<form id="newProject">'+
  '<input id="projectName" aria-label="项目名称" maxlength="52" required placeholder="项目名称" autocomplete="off">'+
  '<button id="chooseFolder" type="button">'+icon('folder')+'<span></span>'+icon('chev')+'</button>'+
  '<button type="button" id="autoFolder">改为自动新建文件夹</button>'+
  '<p id="locationHint"></p><button class="primary">创建并开始对话</button></form>'+
  '<div id="folders" hidden></div>');
 const form=$('#newProject'),name=$('#projectName'),choose=$('#chooseFolder'),auto=$('#autoFolder');
 const browser=$('#folders'),heading=$('#sheet h3');
 let selected=null,autoName='',generation=0;
 function showForm(){
  generation++;
  heading.textContent='新建项目';
  browser.hidden=true;browser.replaceChildren();form.hidden=false;
  choose.querySelector('span').innerHTML=selected?'更换文件夹<small>'+esc('~/'+selected.parts.join('/'))+'</small>':'选择文件夹';
  auto.hidden=!selected;
  $('#locationHint').textContent=selected?'直接使用所选文件夹，项目名称可单独修改。':'不选文件夹时，将在「Projects」下新建同名文件夹。';
  sheet.scrollTop=0;
 }
 function selectFolder(cwd,parts){
  if(!name.value.trim()||name.value===autoName){
   autoName=parts.at(-1).slice(0,52).replace(/[\uD800-\uDBFF]$/,'');
   name.value=autoName;
  }
  selected={cwd,parts};showForm();
 }
 function newFolder(parts){
  const request=++generation;
  heading.textContent='新建文件夹';
  browser.innerHTML='<form id="folderForm">'+
   '<div class="folderNav"><button type="button" id="folderBack" aria-label="返回文件夹列表">'+icon('back')+'</button>'+
   '<span>创建位置</span></div><small id="folderTrail">'+esc('~/'+parts.join('/'))+'</small>'+
   '<input id="folderName" aria-label="文件夹名称" placeholder="文件夹名称" autocomplete="off" enterkeyhint="done">'+
   '<div id="folderError" role="alert"></div><button class="primary">创建并使用</button>'+
   '<button type="button" id="folderCancel">取消</button></form>';
  sheet.scrollTop=0;
  const editor=$('#folderForm'),field=$('#folderName'),error=$('#folderError');
  const submit=editor.querySelector('.primary'),back=$('#folderBack'),cancel=$('#folderCancel');
  back.onclick=cancel.onclick=()=>{field.blur();browse(parts)};
  field.value=name.value.trim();
  field.oninput=()=>{error.textContent='';submit.disabled=!field.value.trim()};
  field.oninput();field.focus();field.select();
  editor.onsubmit=async e=>{
   e.preventDefault();
   if(submit.disabled||request!==generation)return;
   const folder=field.value.trim();
   if(folder.startsWith('.')||/[/\\\x00-\x1f\x7f]/.test(folder)){
    error.textContent='名称不能以点开头，也不能包含 / 或反斜杠';return;
   }
   submit.disabled=field.disabled=back.disabled=cancel.disabled=true;
   submit.textContent='正在创建…';
   try{
    const {cwd}=await rpc('createFolder',{parts,name:folder});
    if(request!==generation||!editor.isConnected||!body.classList.contains('modal'))return;
    selectFolder(cwd,[...parts,folder]);
   }catch(err){
    if(request!==generation||!editor.isConnected)return;
    error.textContent=err.uncertain?'创建状态未确认，请返回文件夹列表核对':err.error||'创建失败，请重试';
    submit.disabled=field.disabled=back.disabled=cancel.disabled=false;
    submit.textContent='创建并使用';field.focus();
   }
  };
 }
 async function browse(parts){
  const request=++generation;
  name.blur();form.hidden=true;browser.hidden=false;heading.textContent='选择文件夹';
  browser.innerHTML='<div class="folderNav"><button id="folderBack" aria-label="返回上一级">'+icon('back')+'</button>'+
   '<span>'+esc(parts.at(-1)||'Termux 主目录')+'</span><button id="folderCancel">取消</button></div>'+
   '<small id="folderTrail">'+esc('~/'+parts.join('/'))+'</small>'+
   '<button id="newFolder" class="row" disabled>'+icon('newFolder')+'新建文件夹</button>'+
   '<div id="folderList"><p>正在读取文件夹…</p></div><button id="useFolder" class="primary" disabled>使用此文件夹</button>';
  sheet.scrollTop=0;
  $('#folderBack').onclick=()=>parts.length?browse(parts.slice(0,-1)):showForm();
  $('#folderCancel').onclick=showForm;
  const list=$('#folderList'),use=$('#useFolder');
  try{
   const {cwd,names}=await rpc('folders',{parts});
   if(request!==generation||!browser.isConnected||!body.classList.contains('modal'))return;
   $('#newFolder').disabled=false;
   $('#newFolder').onclick=()=>newFolder(parts);
   list.innerHTML=names.map((v,i)=>'<button class="row folderItem" data-dir="'+i+'">'+icon('folder')+'<span>'+esc(v)+'</span>'+icon('chev')+'</button>').join('')||'<p>没有可见的子文件夹</p>';
   list.onclick=e=>{
    const button=e.target.closest('[data-dir]');
    if(button)browse([...parts,names[Number(button.dataset.dir)]]);
   };
   const linked=state.projects.some(p=>p.cwd===cwd||p.cwd==='~/'+parts.join('/'));
   use.disabled=!parts.length||linked;
   use.textContent=!parts.length?'请先进入一个文件夹':linked?'该文件夹已关联项目':'使用此文件夹';
   use.onclick=()=>selectFolder(cwd,parts);
  }catch(e){
   if(request!==generation||!list.isConnected)return;
   list.innerHTML='<p>'+esc(e.error||'读取失败')+'</p><button class="row">重新加载</button>';
   list.querySelector('button').onclick=()=>browse(parts);
  }
 }
 choose.onclick=()=>browse(selected?.parts||[]);
 auto.onclick=()=>{selected=null;showForm()};
 showForm();
 form.onsubmit=async e=>{
  e.preventDefault();
  const title=name.value.trim(),button=form.querySelector('.primary');
  if(button.disabled||form.hidden)return;
  if(!validProjectName(title)){toast('请填写有效的项目名称');return}
  if(state.projects.some(p=>p.name===title)){toast('已有同名项目');return}
  button.disabled=choose.disabled=auto.disabled=name.disabled=true;
  try{
   const {cwd}=await rpc('project',{cwd:selected?.cwd||'~/Projects/'+title,create:!selected});
   if(!form.isConnected||!body.classList.contains('modal'))return;
   if(selected&&cwd!==selected.cwd){toast('文件夹已变化，请重新选择');return}
   if(state.projects.some(p=>p.cwd===cwd)){toast('项目目录已经关联');return}
   const p={name:title,cwd,chats:[]};
   state.pid=state.projects.push(p)-1;go(create().id);await syncProject(p);
  }catch(e){toast(e.error)}
  finally{button.disabled=choose.disabled=auto.disabled=name.disabled=false}
 };
}
function validProjectName(s){
 return s&&s.length<=52&&!/[/\\\x00-\x1f]/.test(s)&&s!=='.'&&s!=='..';
}
async function watchTitle(p,c){
 if(c.titleWatch||c.renaming)return;
 const token=c.titleWatch=nonce(),remote=c.remote;
 c.titlePending=true;refreshTrees();
 try{
  for(let round=0;round<35&&c.titleWatch===token;round++){
   await new Promise(resolve=>setTimeout(resolve,round<6?850:1600));
   if(c.titleWatch!==token||!service||!p.chats.includes(c)||!state.projects.includes(p))return;
   const info=await rpc('titleStatus',{cwd:p.cwd,remote});
   if(c.titleWatch!==token||c.remote!==remote)return;
   if(info.pending)continue;
   if(info.remote===remote&&info.named){c.title=info.title;c.named=true;save()}
   else if(!c.named)toast('未生成标题，可长按对话重试');
   return;
  }
 }catch{}finally{
  if(c.titleWatch===token){delete c.titleWatch;delete c.titlePending;refreshTrees()}
 }
}
function titleOptions(p,c){
 const i=state.projects.indexOf(p);
 if(i<0||!p.chats.includes(c))return;
 const key=':'+i+':'+c.id;
 panel('对话名称','<p class="titlePreview">'+esc(c.title)+'</p>'+
  (c.remote?btn('aiTitle'+key,'spark','AI 总结并重命名','row aiTitle')+
    '<p>根据已发送的对话内容生成摘要和短标题，不改变聊天记录。</p>':'<p>发送第一条消息后，AI 会自动起名。手动设置的名称会保留。</p>')+
  btn('editChat'+key,'edit','手动重命名')+btn('dismiss','','取消'));
}
async function summarizeTitle(p,c){
 if(!c.remote||c.running||c.sending||c.pending){toast('请先等当前消息处理完成');return}
 if(c.titlePending||c.renaming){toast('AI 正在为这条对话命名');return}
 const remote=c.remote,key=':'+state.projects.indexOf(p)+':'+c.id;
 c.renaming=true;
 panel('AI 总结并重命名','<p id="titleProgress" role="status">正在阅读对话并提炼主题…</p><p>可以先返回，完成后会自动更新对话名称。</p>'+btn('dismiss','back','返回'));
 const marker=$('#titleProgress'),visible=()=>body.classList.contains('modal')&&marker===$('#titleProgress');
 try{
  const result=await rpc('aiTitle',{cwd:p.cwd,remote});
  if(!c.renaming||c.remote!==remote||result.remote!==remote||!p.chats.includes(c))return;
  c.title=result.title;c.named=true;delete c.pendingName;save();refreshTrees();
  if(!visible()){toast('已重命名为「'+c.title+'」');return}
  panel('已重命名','<div id="titleResult"><strong>'+esc(c.title)+'</strong><p>'+esc(result.recap)+'</p></div>'+
   btn('editChat'+key,'edit','编辑名称')+btn('dismiss','check','完成','primary'));
 }catch(e){
  if(!c.renaming)return;
  if(visible())panel('未能完成命名','<p>'+esc(e.error||'请刷新后再试')+'</p>'+btn('aiTitle'+key,'spark','重试')+btn('dismiss','','返回'));
  else toast(e.error||'未能完成命名，请刷新后再试');
 }finally{delete c.renaming;refreshTrees()}
}
async function writeTitle(p,c,name){
 const result=await rpc('renameThread',{cwd:p.cwd,remote:c.remote,name});
 if(result.remote!==c.remote||result.title!==name)throw {error:'请刷新后核对对话名称'};
 delete c.titleWatch;delete c.titlePending;delete c.renaming;
 c.title=name;c.named=true;delete c.pendingName;
 save();refreshTrees();
}
function editName(p,c){
 const project=!c;
 const title=project?p.name:c.title;
 panel(project?'重命名项目':'重命名对话','<form id="editName">'+
  '<input aria-label="新名称" required autocomplete="off" maxlength="'+(project?52:120)+'">'+
  '<p>'+(project?'只修改显示名称，原文件夹和对话保持不变。':c.remote?'名称会同步到本机 Codex 会话。':'首次发送后将同步到本机 Codex。')+'</p>'+
  '<button class="primary">保存名称</button></form>'+
  (c?.remote?btn('aiTitle:'+state.projects.indexOf(p)+':'+c.id,'spark','AI 总结并重命名','row aiTitle'):''));
 const form=$('#editName'),field=form.querySelector('input'),button=form.querySelector('button');
 field.value=title;field.focus();field.select();
 form.onsubmit=async e=>{
  e.preventDefault();
  if(button.disabled)return;
  const value=field.value.trim();
  if(!value||(project&&!validProjectName(value))){toast('请输入有效名称');return}
  if(project&&state.projects.some(other=>other!==p&&other.name===value)){toast('已有同名项目');return}
  button.disabled=field.disabled=true;
  try{
   if(project){
    const before=p.name;p.name=value;
    if(!save()){p.name=before;return}
   }else if(c.remote)await writeTitle(p,c,value);
   else{
    const before={title:c.title,pendingName:c.pendingName};
    c.title=value;c.pendingName=value;
    if(!save()){Object.assign(c,before);return}
   }
   refreshTrees();
   if(!form.isConnected||!body.classList.contains('modal'))return;
   closePanel();
   if(project&&p===proj()){
    syncComposer();
    drawControl($('#project'),!current()&&state.pid===0?'':cut(p.name)+icon('chev'));
   }
   if(project&&p===proj())newIdeas();
   toast(project?'已修改项目名称':'已修改对话名称');
  }catch(e){toast(e.error||'修改失败，请刷新后核对')}
  finally{button.disabled=field.disabled=false}
 };
}
const permissionModes=[
 ['default','hand','Default permissions','默认权限，在沙箱内运行命令'],
 ['auto','autoCheck','Auto-review','自动审核需要提升权限的请求'],
 ['read','readLock','Read only','只读，修改文件或执行受限命令前需批准'],
 ['full','warning','Full access','完全访问设备，风险较高'],
 ['custom','settings','Custom (config.toml)','使用 config.toml 中的权限设置']
];
function permissionMode(p,c){
 if(c?.plan||p.readonly)return 'read';
 if(p.restricted)return 'default';
 if(p.permissionMode==='auto'||p.permissionMode==='custom')return p.permissionMode;
 return service?.fullAccess===true?'full':'default';
}
function fullAccess(p,c){return permissionMode(p,c)==='full'}
function permissionMenu(){
 ++surfaceVersion;
 if(hideMenu())return;
 if(!service){connection();return}
 if(!service.permissionModes){toast('请先更新本机服务');return}
 const mode=permissionMode(proj(),null);
 const menu=$('#attach');
 menu.innerHTML='<div id="permissions" role="menu" aria-label="项目权限">'+permissionModes.map(([id,k,label,description],i)=>{
  const unavailable=id==='full'&&!service.fullAccess;
  return '<button role="menuitemradio" data-a="permit:'+i+'" aria-checked="'+(id===mode)+'" class="perm-'+id+'"'+(unavailable?' disabled':'')+'>'+
    icon(k)+'<span>'+label+'<small>'+(unavailable?'本机服务未启用完整访问':description)+'</small></span>'+(id===mode?icon('check'):'')+'</button>';
 }).join('')+'</div>';
 body.classList.add('attaching','choosing');$('#permission').ariaExpanded='true';
 fitMenu();
 menu.querySelector('[aria-checked=true]')?.scrollIntoView({block:'nearest'});
}
function setPermission(mode){
 if(!mode||!service||(mode==='full'&&!service.fullAccess))return;
 const p=proj(),before={readonly:p.readonly,restricted:p.restricted,permissionMode:p.permissionMode};
 p.readonly=mode==='read';p.restricted=mode==='default';p.permissionMode=mode;
 if(!save()){Object.assign(p,before);return}
 hideMenu();syncComposer();
 if(attachmentOwner().plan)toast('已保存项目权限，Plan 模式下本轮仍只读');
 else if(current()?.running)toast('新权限从下一轮生效');
}
function manage(){
 const p=proj();
 panel(p.name,'<p>当前工作目录</p><pre>'+esc(p.cwd)+'</pre>'+
 btn('renameProject','edit','重命名项目')+btn('projectMenu:'+state.pid,'spark','批量命名对话')+
 btn('openPermissions',permissionModes.find(m=>m[0]===permissionMode(p,null))[1],'项目权限 · '+permissionModes.find(m=>m[0]===permissionMode(p,null))[2])+
 '<p>从下一轮开始生效。完全访问允许跨目录读写、联网和使用 Termux 已获授权的 Root。Plan 模式保持只读。</p>'+
 btn('models','code','模型与推理强度')+btn('refresh','down','刷新项目')+
 btn('make','plus','新建或关联项目')+(state.pid>1?btn('remove','folder','移除项目关联'):''));
}
function removeProject(){
 const p=proj();
 if(state.pid<2)return;
 if(queueFor(p).report?.running){toast('请先等待批量命名完成或停止处理');return}
 if(p.chats.some(c=>c.running||c.pending)){toast('请先等待项目任务结束');return}
 panel('移除「'+p.name+'」？','<p>会清除此项目在客户端的草稿、置顶和推荐偏好。目录和 Codex 历史仍保留在 Termux。</p>'+btn('dismiss','','取消')+btn('unlink','','移除关联'));
}
// The composer always describes the next send. Keep any in-flight request separate.
function selection(){
 const name=state.model||service?.followModel;
 const model=service?.models.find(m=>m.name===name);
 const effort=state.model?(state.effort||model?.defaultEffort):service?.followEffort;
 const invalid=!!service&&(!model||(effort?!model.efforts.includes(effort):model.efforts.length>0));
 return {model,effort,invalid};
}
function runtimeLabel(item){
 const r=item.runtime||{}, used=r.used||[];
 const name=used.length?used.join(' / '):r.rerouted||r.contextModel;
 const running=item.status==='inProgress';
 if(!name)return running?'正在核对本轮配置…':'本轮配置未核实';
 const label=used.length?'用量记录':r.rerouted?'已改用':'本轮配置';
 const matched=!r.rerouted&&(!used.length||used.every(v=>v===r.contextModel));
 return label+' · '+name+' · '+(matched&&r.effort?strengthName(r.effort):'强度未核实');
}
function runtimeTag(c,m){
 const req=c.submitted?.turn===m.id?c.submitted:null;
 const r=m.runtime||{},names=r.used?.length?r.used:[r.rerouted||r.contextModel];
 const changed=req&&(names.some(n=>n&&n!==req.model)||(r.effort&&r.effort!==req.effort));
 const detail=changed?'（请求 '+req.model+' '+strengthName(req.effort)+'）':'';
 return '<div class="runtime'+(changed?' changed':'')+'">'+esc(runtimeLabel(m)+detail)+'</div>';
}
function compactModel(label){
 return label.replace(/^gpt-(?=\d)/i,'').replaceAll('-',' ');
}
function strengthName(value){
 return value?value[0].toUpperCase()+value.slice(1):'默认';
}
function syncComposer(){
 meter();
 const p=proj(),a=$('#workdir'),b=$('#pickModel'),e=$('#pickEffort'),permission=$('#permission');
 drawControl(a,icon('laptop')+cut(p.name)+icon('chev'));
 a.ariaLabel='切换项目，当前为 '+p.name;
 const owner=attachmentOwner(),mode=permissionMode(p,owner);
 const [,glyph,modeLabelText,description]=permissionModes.find(m=>m[0]===mode);
 drawControl(permission,icon(glyph));
 permission.classList.toggle('fullAccess',mode==='full');
 permission.ariaLabel='项目与权限，'+(owner.plan?'Plan 模式，本轮只读':modeLabelText+'，'+description);
 const {model,effort,invalid}=selection();
 const label=!service?'未连接':invalid?'重新选择模型':model.label;
 drawControl(b,cut(compactModel(label)));
 b.classList.toggle('invalid',invalid);
 b.ariaLabel='下次发送的模型，'+label;
 e.hidden=!model||invalid||!effort;
 const strength=strengthName(effort);
 if(e.textContent!==strength)e.textContent=strength;
 e.ariaLabel='下次发送的推理强度，'+e.textContent;
}
function workspaces(){
 panel('切换项目','<p>切换后打开目标项目首页，原对话和草稿保留在原项目。</p>'+
  state.projects.map((p,i)=>btn('workspace:'+i,'','<span>'+esc(p.name)+'<small>'+esc(p.cwd)+'</small></span>'+
   (state.pid===i?icon('check'):''),'row choice')).join('')+'<hr>'+btn('make','plus','新建项目'));
}
let pickerVersion=0,pickerList=[],pickerModel;
async function models(onlyEffort=false){
 if(!service){connection();return}
 const version=++pickerVersion;
 panel('模型与推理强度','<p id="checkingModels">正在核对可用模型…</p>');
 const marker=$('#checkingModels');
 try{
  const data=await rpc('catalog');
  if(version!==pickerVersion||$('#checkingModels')!==marker||!body.classList.contains('modal'))return;
  Object.assign(service,data);syncComposer();showModels(onlyEffort);
 }catch(e){
  if($('#checkingModels')===marker)marker.textContent=e.error||'模型列表不可用，请重新连接';
 }
}
function showModels(onlyEffort=false){
 if(!service){connection();return}
 const {model,effort,invalid}=selection();
 pickerList=service.models;pickerModel=model;
 const options=model?'<div class="chosenModel">'+esc(model.label)+'</div><div class="strengths">'+
  model.efforts.map((v,i)=>'<button data-a="effort:'+i+'" aria-pressed="'+(effort===v)+'">'+esc(strengthName(v))+'</button>').join('')+'</div>':'';
 const row=(i,label,chosen)=>btn('model:'+i,'',esc(label)+(chosen?icon('check'):''),'row choice');
 const currentTurn=current()?.pending||current()?.submitted;
 const latest=current()?.messages.at(-1);
 const receipt=currentTurn&&currentTurn.model?'<p>'+(current()?.pending?'正在提交':'本对话上次提交')+' · '+
   esc(currentTurn.model)+' · '+esc(strengthName(currentTurn.effort))+'</p>':'';
 panel(onlyEffort&&model?'推理强度':'模型与推理强度',
  '<p>所有项目共用，从下一条消息生效。</p>'+receipt+(latest?'<p>'+esc(runtimeLabel(latest))+'</p>':'')+
  (invalid?'<p>当前选择已不可用，请重新选择。</p>':'')+options+
  (onlyEffort&&model?btn('models','code','切换模型'):
   '<hr>'+row(-1,'跟随 Codex',!state.model)+service.models.map((m,i)=>row(i,m.label,m.name===state.model)).join('')));
}
function changeSelection(key,i){
 if(!service){connection();return}
 const prev={model:state.model,effort:state.effort};
 if(key==='model'){
  const m=service.models.find(v=>v.name===pickerList[i]?.name);
  if(i!==-1&&!m){models();return}
  state.model=m?.name;
  const last=prev.model?prev.effort:service.followEffort;
  state.effort=m?.efforts.includes(last)?last:m?.defaultEffort;
 }else{
  const model=service.models.find(m=>m.name===pickerModel?.name);
  const value=pickerModel?.efforts[i];
  if(!model||!value||!model.efforts.includes(value)){models();return}
  state.model=model.name;
  state.effort=value;
 }
 if(!save()){Object.assign(state,prev);return}
 syncComposer();
 if(key==='model'&&state.model)showModels(true);
 else closePanel();
}
async function fillSkills(p,owner){
 const el=$('#skills');
 try{
  const {names}=await rpc('skills',{cwd:p.cwd});
  if($('#skills')!==el)return;
  p.skillNames=names;
  el.innerHTML=names.map((name,i)=>btn('skill:'+i,'plug','<span>'+esc(name)+'</span>'+(owner.plugin===name?icon('check'):''),'option plugin')).join('')||'当前项目暂无技能';
 }catch(e){el.textContent=e.error}
 fitMenu();
}
function choose(kind){
 choice={owner:attachmentOwner()};
 PixelDevice.pick(kind);
}
function picked(value,error){
 const target=choice;choice=null;
 if(error)toast(error);
 if(!target||!value)return;
 const owner=target.owner;
 if(typeof value.sharedText==="string"){
  const field=owner.chats?'homeDraft':'draft';
  owner[field]=(owner[field]||'')+value.sharedText;
  if(owner===attachmentOwner()){input.value=owner[field];input.oninput()}
  save();
 }else{
  addFiles(owner,value);
 }
}
function clientAction(key,i,id){
 if(key==='retryText'){appendText(current().messages[i].q);return true}
 if(key==='openPermissions'){closePanel();permissionMenu();return true}
 if(key==='permit'){setPermission(permissionModes[i]?.[0]);return true}
 if(usageActions(key)||historyAction(key,i)||taskAction(key,i)||fileActions(key,i,id))return true;
 if(key==='decision'){control('approve',i===1,id);return true}
 if(key==='skill'){selectTool('skill',proj().skillNames[i]);return true}
 if(key==='older'||key==='retry'){syncProject(state.projects[i],key==='older');return true}
 if(key==='aiTitle'){
  const p=state.projects[i],c=p?.chats.find(t=>t.id===Number(id));
  if(c)summarizeTitle(p,c);
  return true;
 }
 if(key==='projectMenu'){if(state.projects[i])projectOptions(state.projects[i]);return true}
 if(key==='editProject'||key==='editChat'){
  const p=state.projects[i],c=p?.chats.find(t=>t.id===Number(id));
  if(p&&(key==='editProject'||c))editName(p,key==='editChat'?c:null);
  return true;
 }
 if(key==='workspace'){
  if(i===state.pid)closePanel();
  else if(state.projects[i]){state.pid=i;go(null)}
  return true;
 }
 if(key==='model'||key==='effort'){changeSelection(key,i);return true}
 return false;
}
const clientActions={
 renameProject:()=>editName(proj()),renameChat:()=>{if(current())editName(proj(),current())},
 taskOptions,confirmSend:()=>{closePanel();send(true)},results,verifyOut:()=>openLocal($('#outPath').value.trim()),group:()=>filePreview('group'),
 connection,manage,models,activity,preview,workspaces,strength:()=>models(true),
 history:()=>loadCurrent(true,true),
 notifications:()=>window.PixelDevice.permission()?toast('已允许后台任务通知'):PixelDevice.requestNotifications(),
 liveStatus:()=>PixelDevice.promotionSettings(),
 resident:()=>residentPanel(),residentOn:()=>PixelDevice.setResident(true),residentOff:()=>PixelDevice.setResident(false),
 termux:()=>PixelDevice.termux(),stop:()=>control('stop'),
 refresh:async()=>{closePanel();await reconnect();toast(service?'已刷新本机项目':offline||'无法连接')},
 clearSkill:()=>selectTool('skill',null),removeFile:()=>{delete attachmentOwner().attachment;syncSelection();closePanel()},
 remove:removeProject,unlink:()=>{if(state.pid>1){state.projects.splice(state.pid,1);state.pid=0;go(null)}}
};
