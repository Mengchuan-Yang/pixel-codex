'use strict';
// Project identity stays fixed even when the user switches to another chat.
const titleQueues=new WeakMap();
function queueFor(p){
 if(!titleQueues.has(p))titleQueues.set(p,{revision:0});
 return titleQueues.get(p);
}
function projectOptions(p){
 const q=queueFor(p),b=q.report;
 panel(p.name,
  toolButton('files','项目文件','folder')+toolButton('git','Git 与改动审查','code')+toolButton('timed','定时与周期任务','wave')+toolButton('context','Codex 记忆与项目指令','pin')+
  btn('editProject:'+state.projects.indexOf(p),'edit','重命名项目')+'<hr>'+
  (b?.running?btn('','spark','查看批量命名进度','row aiTitle openBatch'):
   btn('','spark','AI 总结并重命名全部对话','row aiTitle startBatch'))+
  '<p>仅处理这个项目中已发送的对话，包含手动命名和本机归档的对话。逐条使用模型额度，跳过正在运行的对话。仅保留最近一批的原标题。</p>'+
  (b&&!b.running?btn('','back','上次结果与恢复','row openBatch'):'')+
  btn('dismiss','','取消'));
 sheet.querySelector('[data-do=timed]').onclick=()=>timedDesk(p);
 sheet.querySelector('[data-do=git]').onclick=()=>gitDesk(p);
 sheet.querySelector('[data-do=files]').onclick=()=>browseFiles(p);
 sheet.querySelector('[data-do=context]').onclick=()=>contextDesk(p);
 const start=sheet.querySelector('.startBatch'),open=sheet.querySelector('.openBatch');
 if(start)start.onclick=()=>batchView(p,'start');
 if(open)open.onclick=()=>batchView(p,'status');
}
function batchView(p,action){
 if(!state.projects.includes(p))return;
 panel('批量命名','<div id="batchPanel"><p>正在读取项目…</p></div>');
 queueFor(p).panel=$('#batchPanel');
 batchRequest(p,action);
}
function batchScreen(p,report){
 const box=queueFor(p).panel;
 if(!box?.isConnected||!body.classList.contains('modal'))return;
 if(!report){box.innerHTML='<p>暂无批量命名记录</p>'+btn('dismiss','','返回');return}
 const b=report,done=b.total-b.remaining;
 const phase=b.scanning?'正在查找全部会话':b.running?(b.stopped?'处理完当前对话后停止':b.undo?'正在恢复标题':'正在总结并命名'):
  b.stopped?'已停止':b.error?'未完成':!b.total?'暂无已发送的会话':b.undo?'标题恢复结束':'批量命名结束';
 const heading=sheet.querySelector('h3');
 if(heading)heading.textContent=b.undo?'恢复原标题':'批量命名';
 const actions=b.running?
  '<button class="primary" id="hideBatch">在后台继续</button>'+
  (b.stopped?'':'<button class="row batchStop" id="stopBatch">停止后续处理</button>'):
  (b.retryable?'<button class="row aiTitle" id="retryBatch">'+icon('back')+'继续未完成的 '+b.retryable+' 条</button>':'')+
  (!b.undo&&b.changed?'<button class="row" id="undoBatch">'+icon('back')+'恢复这批的原标题</button>':'')+
  btn('dismiss','check','完成','primary');
 const list=(b.recent||[]).map(r=>'<div class="batchEntry"><small>'+esc(r.before)+'</small>'+
   (r.state==='changed'?'<strong>'+esc(r.after)+'</strong>':'<span>'+esc(r.reason)+'</span>')+'</div>').join('');
 box.innerHTML='<p class="batchProject">'+esc(p.name)+'</p><div class="batchLine"><strong>'+phase+'</strong><span>'+done+' / '+b.total+'</span></div>'+
  '<progress max="'+Math.max(1,b.total)+'" '+(b.scanning?'':'value="'+done+'"')+'></progress>'+
  '<div class="batchLine"><span>'+(b.undo?'已恢复':'已更新')+' '+b.changed+'</span><span>跳过 '+b.skipped+'</span><span>失败 '+b.failed+'</span></div>'+
  (b.error?'<p>'+esc(b.error)+'</p>':'')+
  (b.current?'<p class="cut">'+esc(b.current)+'</p>':'')+actions+
  (list?'<div class="batchList"><small>最近处理</small>'+list+'</div>':'');
 const bind=(sel,fn)=>{const button=box.querySelector(sel);if(button)button.onclick=fn};
 bind('#hideBatch',closePanel);
 bind('#stopBatch',()=>batchRequest(p,'stop'));
 bind('#retryBatch',()=>batchRequest(p,'retry'));
 bind('#undoBatch',()=>batchRequest(p,'undo'));
}
function receiveBatch(p,b){
 const q=queueFor(p),last=q.report;
 clearTimeout(q.timer);
 q.report=b;
 let dirty=false;
 for(const item of b?.updates||[]){
  const c=linked(p,item.remote);
  if(!c||c.pendingName||c.renaming||c.title!==item.before)continue;
  c.title=item.title;c.named=true;dirty=true;
 }
 if(dirty)save();
 if(dirty||!!last?.running!==!!b?.running)refreshTrees();
 batchScreen(p,b);
 if(b?.running){
  q.timer=setTimeout(()=>batchRequest(p,'status'),document.hidden?4000:1200);
 }else if(last?.running&&b&&(!q.panel?.isConnected||!body.classList.contains('modal'))){
  toast(p.name+' · '+(b.error?'请查看批量处理记录':b.stopped?'已停止':'批量处理完成')+'，更新 '+b.changed+' 条');
 }
}
async function batchRequest(p,action){
 if(!state.projects.includes(p))return;
 const q=queueFor(p);
 if(q.submitting)return;
 const revision=++q.revision,b=q.report;
 clearTimeout(q.timer);q.timer=null;
 q.submitting=action!=='status';
 if(q.submitting&&q.panel?.isConnected)q.panel.querySelectorAll('button').forEach(el=>el.disabled=true);
 try{
  const report=await rpc('projectTitles',{cwd:p.cwd,action,batch:b?.id,since:b?.seq||0,
    token:action==='status'?undefined:nonce()});
  if(q.revision===revision)receiveBatch(p,report);
 }catch(e){
  if(q.revision!==revision)return;
  if(q.panel?.isConnected){
   q.panel.innerHTML='<p>'+esc(e.error||'进度暂时不可用')+'</p><button class="row">重新核对进度</button>'+btn('dismiss','','返回');
   q.panel.querySelector('button').onclick=()=>batchRequest(p,'status');
  }
  if(b?.running&&service)q.timer=setTimeout(()=>batchRequest(p,'status'),4500);
 }finally{if(q.revision===revision)q.submitting=false}
}
function restoreBatch(p,b){
 const q=queueFor(p);
 if(q.submitting||q.timer&&q.report?.running)return;
 if(b&&(b.running||q.report?.running||q.report?.id!==b.id||q.report.seq<b.seq))batchRequest(p,'status');
 else if(b&&q.report.seq===b.seq)q.report=b;
}
