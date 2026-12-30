'use strict';
const phases={starting:'正在提交',inProgress:'执行中',failed:'失败',interrupted:'已停止',completed:'已完成',unknown:'状态待核对'};
function duration(row){
 const seconds=Math.max(0,(row.ended||Math.floor(Date.now()/1000))-row.started);
 return row.status==='unknown'?'时长未知':Math.floor(seconds/60)+' 分 '+seconds%60+' 秒';
}
async function activity(existing=null){
 if(!existing?.nodeType)existing=null;
 if(!existing)panel('任务中心',toolButton('timers','定时与周期任务 · '+proj().name,'wave')+(window.PixelDevice?.permission?.()?'':btn('notifications','wave','开启系统通知，接收完成与审批提醒'))+btn('activity','down','刷新进度')+'<div id="tasksList">正在读取…</div>');
 sheet.querySelector('[data-do=timers]').onclick=()=>timedDesk(proj());
 const el=$('#tasksList');
 const sections=await Promise.all(state.projects.map(async(p,i)=>{
  const active=p.chats.filter(c=>c.running||c.sending||c.pending||c.queue?.length);
  let html=active.map(c=>btn('thread:'+i+':'+c.id,'chat',cut((c.approval?'待确认 · ':c.running?'执行中 · ':c.queue?.length?'队列暂停 · ':'待核对 · ')+c.title+
    (c.queue?.length?' · 排队 '+c.queue.length:'')))).join('');
  try{
   const rows=await rpc('tasks',{cwd:p.cwd});
   html+=rows.map(row=>{
    const c=linked(p,row.remote);
    if(c?.running&&c.turn===row.turn)return '<small data-started="'+row.started+'">'+duration(row)+'</small>';
    const label=esc(phases[row.status]||row.status)+' · '+(row.status==='inProgress'?'<span data-started="'+row.started+'">'+duration(row)+'</span>':duration(row))+' · '+new Date(row.started*1000).toLocaleString();
    return '<div class="softCard"><small>'+label+'</small>'+
      (c?btn('thread:'+i+':'+c.id,'chat',cut(c.title)):esc(row.remote||'未关联对话'))+'</div>';
   }).join('');
  }catch{html+='<p>离线，暂时无法核对记录</p>'}
  return html?'<h4>'+esc(p.name)+'</h4>'+html:'';
 }));
 if(el&&el===$('#tasksList')&&(!existing||el===existing)){
  const top=sheet.scrollTop;
  el.innerHTML=sections.join('')||'<p>暂无任务记录</p>';
  if(existing)sheet.scrollTop=top;
  if(body.classList.contains('modal')&&!document.hidden&&(el.querySelector('[data-started]')||state.projects.some(p=>p.chats.some(c=>c.running||c.pending||c.sending)))){
   setTimeout(()=>{if(el.isConnected&&body.classList.contains('modal')&&!document.hidden)activity(el)},3500);
  }
 }
}
function taskOptions(){
 const c=current();if(!c)return;
 panel('任务操作',(c.running?
  '<p>排队的纯文本会在本轮成功后按原设置提交，应用关闭或任务中断后请手动核对。</p>'+
  btn('steer','up','立即追加当前输入')+btn('enqueue','plus','将输入排到下一轮')+btn('halt','','停止当前轮'):'')+
  (c.queue||[]).map((item,i)=>'<div class="softCard">'+esc(item.text.slice(0,160))+
   '<div class="pills">'+btn('dequeue:'+i,'','取回草稿','')+btn('cancelQueue:'+i,'','取消排队','')+'</div></div>').join('')+
  btn('checkpoint','pin','将当前输入保存为本机进度备注')+
  (c.checkpoint?'<p>'+esc(c.checkpoint)+'</p>'+btn('restorePoint','edit','将备注追加到草稿'):'')+
  btn('activity','chat','所有任务'));
}
function taskAction(key,i){
 if(key==='dequeue'||key==='cancelQueue'){
  const c=current();
  if(c.pending?.queued||!c.queue?.[i]){toast('提交中，请稍后核对');return true}
  const item=c.queue.splice(i,1)[0];save();
  if(key==='dequeue')appendText(item.text);else taskOptions();return true;
 }
 if(key==='restorePoint'){appendText(current().checkpoint);return true}
 if(key==='checkpoint'){current().checkpoint=input.value.trim();save();taskOptions();return true}
 if(key==='halt'){closePanel();control('stop');return true}
 if(key==='steer'||key==='enqueue'){submitExtra(key);return true}
 return false;
}
async function submitExtra(key){
 const p=proj(),c=current(),text=input.value.trim(),turn=c?.turn;
 if(!c?.running||!turn||c.steering||!text||c.files?.length)return toast('本轮执行中可追加纯文本');
 const id=nonce();closePanel();
 if(key==='steer'){
  c.steering=true;
  try{
   await rpc('steer',{cwd:p.cwd,remote:c.remote,turn,nonce:id,text});
   toast('本轮已收到补充');
  }catch(e){return toast(e.error||'请核对历史，避免重复追加')}
  finally{delete c.steering}
 }else{
  const {model,effort,invalid}=selection();
  if(invalid)return toast('请重新选择模型');
  (c.queue??=[]).push({text,nonce:id,after:turn,model:model?.name,effort,permissionMode:permissionMode(p,c),readonly:!!p.readonly||!!c.plan,full:fullAccess(p,c),plan:c.plan,skill:c.plugin,session:pageId});
  toast('已排队');
 }
 if(c.draft.trim()===text)c.draft='';
 save();if(current()===c){input.value=c.draft;syncSelection();sizeInput()}
}
async function drain(p,c,item){
 if(window.powerBusy)return;
 const next=c.queue?.[0];
 if(!state.projects.includes(p)||!p.chats.includes(c))return;
 if(!next||next.permissionMode!==permissionMode(p,c)||!!next.plan!==!!c.plan||next.session!==pageId||next.after!==item.id||item.status!=='completed'||c.pending||c.running||
    (!next.readonly&&(p.readonly||p.chats.some(x=>x!==c&&x.running))))return;
 c.pending={...next,queued:true};c.sending=true;
 if(!save()){delete c.pending;c.sending=false;return}
 try{
  window.PixelDevice?.watch?.(next.nonce);
  const ack=await rpc('send',{...next,cwd:p.cwd,remote:c.remote});
  bind(p,c,ack);
 }catch(e){
  c.sending=false;if(!e.uncertain)delete c.pending;
  c.readError=e.error||'队列已暂停';save();paint(c);
 }
}
