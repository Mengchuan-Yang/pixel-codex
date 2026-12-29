'use strict';
// Keep drafts and thread references. Rehydrate transcripts from Codex on demand.
const volatileKeys=new Set(['messages','loading','failure','cursor','older','attachment','running','sending',
 'loaded','watch','readError','skillNames','refreshing','approval','ticket']);
let service=null,connecting=false,offline='',sequence=0,choice=null;
const calls=new Map();
const nextId=()=>state.serial=Math.max(Date.now(),(state.serial||0)+1);
const nonce=()=>Array.from(crypto.getRandomValues(new Uint8Array(16)),b=>b.toString(16).padStart(2,'0')).join('');
// Native callbacks can arrive after a WebView navigation. Never reuse IDs across pages.
const pageId=nonce();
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
 if(reply.offline){service=null;offline=reply.error;connectionLabel()}
 if(reply.ok)entry.resolve(reply.data);else entry.reject(reply);
}
function accountName(){
 if(!service)return '尚未连接';
 return service.account?([service.account,service.plan].filter(Boolean).join(' · ')):'请在 Termux 登录 Codex';
}
function connectionLabel(){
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
 }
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
  p.cursor=page.cursor;order(p);p.failure='';
  for(const a of service?.active||[]){
   if(a.cwd!==cwd)continue;
   const c=linked(p,a.remote);
   if(c&&!c.running&&!c.pending){c.running=true;watch(p,c)}
  }
  save();
 }catch(e){p.failure=e.error||'无法读取项目'}
 finally{p.refreshing=false;refreshTrees()}
}
async function reconnect(){
 if(connecting)return;
 connecting=true;connectionLabel();
 try{
  service=await rpc('hello');offline='';connectionLabel();
  for(const p of state.projects){
   for(const c of [...p.chats])if(c.pending&&!c.sending)await recover(p,c);
  }
  await Promise.all(state.projects.map(p=>syncProject(p)));
  if(current()?.remote)await loadCurrent(true);
  if(!current()&&!state.browse&&!state.hub&&!deckOpen)flow.innerHTML=welcome(true);
 }catch(e){service=null;offline=e.error||'连接失败'}
 finally{connecting=false;connectionLabel()}
}
setInterval(()=>{if(!service&&!document.hidden)reconnect()},6000);
function paint(c,follow=false){
 if(current()!==c)return;
 const end=atEnd(),top=sc.scrollTop;
 const opened=Array.from(flow.querySelectorAll('details'),el=>el.open);
 flow.className='';flow.innerHTML=transcript(c);sizeInput();
 flow.querySelectorAll('details').forEach((el,i)=>{el.open=!!opened[i]});
 if(end||follow)toEnd();else sc.scrollTop=top;
 if(!drag)feedback(0);
}
async function loadCurrent(force=false,older=false){
 const p=proj(),c=current();
 if(!c?.remote||c.loading||(c.loaded&&!force)||!service)return;
 c.loading=true;
 try{
  const result=await rpc('read',{cwd:p.cwd,remote:c.remote,cursor:older?c.older:null});
  const height=sc.scrollHeight,top=sc.scrollTop;
  const live=c.running&&c.messages.find(m=>m.id===c.turn&&m.status==='inProgress');
  c.messages=older?[...result.messages,...c.messages]:result.messages;
  if(live&&!older)updateMessage(c,live);
  c.older=result.cursor;c.loaded=true;c.readError='';
  paint(c,!older&&!force);
  if(older&&current()===c)sc.scrollTop=top+sc.scrollHeight-height;
 }catch(e){c.readError=e.error||'历史暂时不可用';paint(c)}
 finally{c.loading=false}
}
function updateMessage(c,item){
 const i=c.messages.findIndex(m=>m.id===item.id);
 if(i<0)c.messages.push(item);else c.messages[i]=item;
}
function bind(p,c,ack){
 const dup=linked(p,ack.remote);
 if(dup&&dup!==c){
  p.chats.splice(p.chats.indexOf(dup),1);
  if(proj()===p&&state.tid===dup.id)state.tid=c.id;
 }
 c.remote=ack.remote;c.turn=ack.turn;delete c.model;
 c.created=ack.created||c.created;c.running=true;c.sending=false;
 const pending=c.pending;
 c.submitted={turn:ack.turn,model:pending.model,effort:pending.effort};
 if(c.draft===pending.text)c.draft='';
 delete c.pending;delete c.attachment;
 updateMessage(c,{id:c.turn,q:pending.text,a:'',status:'inProgress',steps:[]});
 order(p);save();
 if(current()===c){input.value=c.draft;syncSelection();paint(c,true)}
 refreshTrees();watch(p,c);
}
async function recover(p,c){
 const ack=await rpc('recover',{nonce:c.pending.nonce});
 if(ack.starting){setTimeout(()=>{if(c.pending)recover(p,c).catch(()=>{})},1300);return}
 if(ack.turn&&ack.remote){bind(p,c,ack);return}
 if(ack.remote&&!linked(p,ack.remote))c.remote=ack.remote;
 delete c.pending;c.sending=false;c.loaded=false;
 c.readError='请核对历史记录后再发送，草稿已保留';
 save();if(current()===c){render(false);toast(c.readError)}
}

async function send(){
 const text=input.value.trim();if(!text)return;
 if(text==='/model'&&!attachmentOwner().attachment){
  input.value='';input.oninput();models();return;
 }
 if(!service){connection();return}
 const {model,effort,invalid}=selection();
 if(invalid){models();return}
 const p=proj();
 if(!current()){
  state.browse=state.hub=false;
  const c=create();
  for(const key of ['plan','plugin','attachment']){c[key]=p[key];delete p[key]}
  p.homeDraft='';
 }
 const c=current();
 if(c.running||c.sending||c.pending){toast('正在确认上一次发送的状态');return}
 if(c.remote&&(!c.loaded||c.loading)){toast('请先加载并核对历史会话');loadCurrent(true);return}
 c.draft=text;c.pending={nonce:nonce(),text,model:model?.name,effort};c.sending=true;
 if(!c.remote)c.title=Array.from(text).slice(0,36).join('');
 if(!save()){delete c.pending;c.sending=false;return}
 render(false);
 try{
  const ack=await rpc('send',{cwd:p.cwd,remote:c.remote,text,nonce:c.pending.nonce,model:c.pending.model,
    effort:c.pending.effort,following:!state.model,readonly:p.readonly===true,plan:c.plan,skill:c.plugin,attachment:c.attachment});
  c.loaded=true;c.readError='';bind(p,c,ack);
 }catch(e){
  c.sending=false;
  if(!e.uncertain)delete c.pending;
  c.readError=e.error||'发送失败';
  if(current()===c){render(false);toast(c.readError)}
  save();if(e.uncertain||e.error?.includes('重新选择'))reconnect();
 }
}
async function watch(p,c){
 if(c.watch)return;
 c.watch=true;
 try{
  while(c.running){
   const item=await rpc('status',{cwd:p.cwd,remote:c.remote});
   c.turn=item.id;
   if(item.approval&&item.approval.token!==c.approval?.token){
    PixelDevice.notifyTask(true);
    if(current()!==c)toast(p.name+' · 有操作等待审批');
   }
   const previous=c.messages.at(-1);
   const changed=!previous||previous.id!==item.id||previous.a!==item.a||previous.status!==item.status||
    JSON.stringify(previous.runtime)!==JSON.stringify(item.runtime)||previous.steps?.length!==item.steps.length||c.approval?.token!==item.approval?.token;
   c.approval=item.approval;
   updateMessage(c,item);
   c.running=item.status==='inProgress';
   if(changed&&!window.getSelection()?.toString())paint(c);
   if(!c.running){
    c.dot=current()!==c;c.loaded=false;save();refreshTrees();
    PixelDevice.notifyTask(false);
    if(current()===c)await loadCurrent(true);
    break;
   }
   await new Promise(r=>setTimeout(r,document.hidden?1800:420));
  }
 }catch(e){
  c.running=false;c.loaded=false;c.approval=null;c.readError=e.error;
  paint(c);if(service&&current()===c)await loadCurrent(true);
 }finally{c.watch=false}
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
function markdown(text){
 // No HTML or link targets from conversation content enter the document.
 return String(text||'').split(/^\x60\x60\x60[^\n]*$/gm).map((chunk,i)=>{
  if(i%2)return '<pre>'+esc(chunk.trimEnd())+'</pre>';
  return esc(chunk).replace(/^\x23{1,4} (.+)$/gm,'<strong>$1</strong>')
    .replace(/\*\*([^*\n]+)\*\*/g,'<b>$1</b>').replace(/\x60([^\x60\n]+)\x60/g,'<code>$1</code>');
 }).join('');
}
function transcript(c){
 const prompt=c.approval;
 return (c.older?btn('history','up','查看更早消息','trace'):'')+c.messages.map(m=>{
  const steps=m.steps||[];
  const status=m.status==='inProgress'?(c.running?'正在处理…':'状态待核对'):
   m.status==='interrupted'?'已停止':m.status==='failed'?'执行失败':'';
  return '<div class="turn">'+(m.q?'<div class="user">'+esc(m.q)+'</div>':'')+
   (steps.length?'<details><summary>'+steps.length+' 个操作</summary>'+steps.map(x=>'<pre>'+esc(x)+'</pre>').join('')+'</details>':'')+
   '<div class="reply">'+markdown(m.a)+'</div>'+
   runtimeTag(c,m)+
   (status||m.error?'<div class="meta">'+esc(status)+' '+esc(m.error||'')+'</div>':'')+'</div>';
 }).join('')+(c.sending?'<div class="meta">正在提交…</div>':'')+
 (c.readError?btn('refresh','down',esc(c.readError)+' · 刷新','trace'):!c.messages.length&&!c.sending?'<div class="meta">正在读取会话…</div>':'')+
 (prompt?'<div class="approval"><strong>等待确认 · '+esc(proj().name)+'</strong><p>'+esc(prompt.cwd)+'</p><pre>'+esc(prompt.command)+'</pre>'+esc(prompt.reason)+
 '<p>两分钟内未确认将拒绝此操作</p>'+btn('decision:0:'+prompt.token,'','拒绝','chip')+btn('decision:1:'+prompt.token,'check','仅允许本次','chip')+'</div>':'');
}
function activity(){
 panel('任务',state.projects.map((p,i)=>{
  let active=p.chats.filter(c=>c.running||c.sending||c.pending);
  return active.length?'<h4>'+esc(p.name)+'</h4>'+chatRows(active,i):'';
 }).join('')||'<p>当前没有执行中的任务。</p>');
}
function connection(){
 panel('本机服务','<p>'+esc(service?service.version+' · '+accountName():offline||'尚未连接')+'</p>'+
 '<p>打开 Termux 后回到这里重连。若服务没有启动，在 Termux 执行</p><pre>~/pixel-codex/bridge/control start</pre>'+
 btn('refresh','down','重新连接')+btn('termux','laptop','打开 Termux'));
 reconnect();
}

function make(){
 panel('新建项目','<form><input id="projectName" maxlength="52" required placeholder="项目名称" autocomplete="off">'+
  '<input id="projectPath" placeholder="已有目录，如 ~/my-app" autocomplete="off"><p>路径留空时，在 ~/Projects 下创建同名文件夹。填写路径将关联现有目录。</p>'+
  '<button class="primary">创建并开始对话</button></form>');
 const form=$('#sheet form'),name=$('#projectName'),path=$('#projectPath');
 name.focus();
 form.onsubmit=async e=>{
  e.preventDefault();
  const title=name.value.trim(),value=path.value.trim();
  if(!title||/[\/\\\x00-\x1f]/.test(title)||title==='..'||title==='.'){toast('请填写有效的项目名称');return}
  if(state.projects.some(p=>p.name===title)){toast('已有同名项目');return}
  const button=form.querySelector('button');button.disabled=true;
  try{
   const {cwd}=await rpc('project',{cwd:value||'~/Projects/'+title,create:!value});
   if(state.projects.some(p=>p.cwd===cwd)){toast('项目目录已经关联');return}
   if(!form.isConnected||!body.classList.contains('modal'))return;
   const p={name:title,cwd,chats:[]};
   state.pid=state.projects.push(p)-1;go(create().id);await syncProject(p);
  }catch(e){toast(e.error)}
  finally{button.disabled=false}
 };
}
function manage(){
 const p=proj();
 panel(p.name,'<p>当前工作目录</p><pre>'+esc(p.cwd)+'</pre>'+
 btn('access','laptop',p.readonly?'只读 · 点击切换':'允许写入项目 · 点击切换')+
 '<p>设置在下一轮发送时生效。超出权限的操作由 Codex 请求确认。请勿在其他客户端同时写入同一会话。</p>'+
 btn('models','code','模型与推理强度')+btn('refresh','down','刷新项目')+
 btn('make','plus','新建或关联项目')+(state.pid>1?btn('remove','folder','移除项目关联'):''));
}
function removeProject(){
 const p=proj();
 if(state.pid<2)return;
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
 const p=proj(),a=$('#workdir'),b=$('#pickModel'),e=$('#pickEffort'),permission=$('#permission');
 a.innerHTML=icon('laptop')+cut(p.name)+icon('chev');
 a.ariaLabel='切换项目，当前为 '+p.name;
 const locked=p.readonly||attachmentOwner().plan;
 permission.innerHTML=icon(locked?'lock':'shield');
 permission.ariaLabel='项目与权限，'+(locked?'本轮只读':'允许写入项目');
 const {model,effort,invalid}=selection();
 const label=!service?'未连接':invalid?'重新选择模型':model.label;
 b.innerHTML=cut(compactModel(label));
 b.classList.toggle('invalid',invalid);
 b.ariaLabel='下次发送的模型，'+label;
 e.hidden=!model||invalid||!effort;
 e.textContent=strengthName(effort);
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
function choose(kind,search=false){
 choice={owner:attachmentOwner(),search};
 PixelDevice.pick(kind);
}
function picked(value,error){
 const target=choice;choice=null;
 if(error)toast(error);
 if(!target||!value)return;
 if(target.search){$('#query').value=value.voice||'';toolGrid();return}
 const owner=target.owner;
 if(value.voice){
  const field=owner.chats?'homeDraft':'draft';
  owner[field]=(owner[field]||'')+value.voice;
  if(owner===attachmentOwner()){input.value=owner[field];input.oninput()}
  save();
 }else{
  owner.attachment=value;
  if(owner===attachmentOwner()){syncSelection();preview()}
 }
}
function preview(){
 const f=attachmentOwner().attachment;if(!f)return;
 const content=f.mime==='image/jpeg'?'<img class="thumb" src="data:image/jpeg;base64,'+f.data+'">':
  '<pre>'+esc(new TextDecoder().decode(Uint8Array.from(atob(f.data),c=>c.charCodeAt(0))).slice(0,2000))+'</pre>';
 panel(f.name,content+'<p>点发送时将附上图片或文本。退出应用后需要重新选择附件。</p>'+btn('dismiss','check','保留')+btn('removeFile','','移除附件'));
}
function clientAction(key,i,id){
 if(key==='decision'){control('approve',i===1,id);return true}
 if(key==='skill'){selectTool('skill',proj().skillNames[i]);return true}
 if(key==='older'||key==='retry'){syncProject(state.projects[i],key==='older');return true}
 if(key==='workspace'){
  if(i===state.pid)closePanel();
  else if(state.projects[i]){state.pid=i;go(null)}
  return true;
 }
 if(key==='model'||key==='effort'){changeSelection(key,i);return true}
 return false;
}
const clientActions={
 connection,manage,models,activity,preview,workspaces,strength:()=>models(true),
 history:()=>loadCurrent(true,true),
 notifications:()=>window.PixelDevice.permission()?toast('已允许后台任务通知'):PixelDevice.requestNotifications(),
 termux:()=>PixelDevice.termux(),stop:()=>control('stop'),
 refresh:async()=>{closePanel();await reconnect();toast(service?'已刷新本机项目':offline||'无法连接')},
 clearSkill:()=>selectTool('skill',null),removeFile:()=>{delete attachmentOwner().attachment;syncSelection();closePanel()},
 access:()=>{proj().readonly=!proj().readonly;save();syncComposer();manage()},
 remove:removeProject,unlink:()=>{if(state.pid>1){state.projects.splice(state.pid,1);state.pid=0;go(null)}}
};
