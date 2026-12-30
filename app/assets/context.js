'use strict';
function contextDesk(p){
 const chat=p===proj()?current():null;
 const box=desk('Codex 记忆','<p>'+esc(p.name)+'</p><p id="memoryStatus">正在读取本机 Codex…</p>'+
  toolButton('browse','浏览全部记忆','folder')+
  (chat?.remote?'<h4>当前会话 · '+esc(chat.title)+'</h4>'+
   toolButton('summary','查看 Codex 返回的记忆摘要','file')+
   toolsBar([['enabled','启用会话记忆'],['disabled','停用会话记忆']])+
   '<div id="nativeMemory"></div>':'<p>进入已发送的会话后，可以查看摘要和更改该会话的记忆模式。</p>')+
  '<hr>'+toolButton('agents','项目指令 · AGENTS.md','file')+
  (chat?toolButton('meter','上下文与额度','chat'):'')+
  toolButton('back','返回项目选项','back'),{
  back:()=>projectOptions(p),meter:usagePanel,browse:()=>memories(p),
  agents:async()=>{
   const path='AGENTS.md';
   const info=await rpc('instructions',{cwd:p.cwd});
   if(box.live()){
    if(info.exists)editDocument(p,path,info);
    else fileForm(p,'create','',null,path);
   }
  },
  summary:()=>native('summary'),enabled:()=>native('enabled'),disabled:()=>native('disabled')
 });
 async function native(action){
  if(!chat?.remote||chat!==current())return;
  const result=await rpc('codexMemory',{action,cwd:p.cwd,remote:chat.remote});
  if(!box.live())return;
  const host=box.querySelector('#nativeMemory');
  if(action==='summary')host.innerHTML=result.summary?'<pre class="docPreview">'+esc(result.summary)+'</pre>':'<p>当前会话未返回可用摘要。</p>';
  else host.textContent=action==='enabled'?'Codex 已接受启用请求':'Codex 已接受停用请求';
 }
 rpc('codexMemory',{action:'status',cwd:p.cwd}).then(info=>{
  if(box.live())box.querySelector('#memoryStatus').textContent='本机 Codex · 已整合 '+info.v2ConsolidatedThreads+' 条会话。记忆由 Codex 管理。';
 }).catch(()=>{if(box.live())box.querySelector('#memoryStatus').textContent='当前服务未提供记忆状态，可在 Termux 中使用 /memories。'});
}
