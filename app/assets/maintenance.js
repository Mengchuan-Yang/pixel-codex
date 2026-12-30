'use strict';
function quietWorkspace(){
 return !state.projects.some(p=>queueFor(p).report?.running||p.chats.some(c=>c.running||c.pending||c.sending));
}
async function maintenance(){
 const box=desk('更新与备份','<h4>Pixel Codex · 3.3.0</h4><p>在目录中逐处查找，长按首页切换最近对话。清空草稿后可在 15 秒内撤销。</p>'+
  toolsBar([['health','服务检查'],['updates','检查本机版本'],['backups','备份与恢复']])+
  '<div id="releaseState"><p>正在核对本机服务…</p></div>'+toolButton('back','返回设置','back'),{
   health:async()=>{
    try{
     const result=await rpc('health');
     if(box.live())$('#releaseState').textContent=result.active?'服务已连接 · 任务执行中':'服务已连接 · 空闲';
    }catch{if(box.live())offline()}
   },
   updates:versions,backups:backupList,back:preferences
  });
 function offline(){
  const host=$('#releaseState');
  host.innerHTML='<p>服务未连接。打开 Termux 新会话可触发本机服务启动。</p><button class="row">打开 Termux</button>';
  host.querySelector('button').onclick=()=>PixelDevice.termux();
 }
 async function versions(){
  try{
   const data=await rpc('versions');
   if(!box.live())return;
   const host=$('#releaseState');
   host.innerHTML='<p>配套服务 '+esc(data.version)+' · 本机发布目录</p><p>'+esc(data.result||'')+'</p>';
   if(!data.items.some(v=>v.action==='upgrade'))host.innerHTML+='<p>未发现更高的本机版本</p>';
   for(const item of data.items){
    const label={upgrade:'更新至',rollback:'回退至',repair:'重新安装并修复'}[item.action]+' '+item.version;
    const button=document.createElement('button');button.className='row';button.textContent=label;
    button.onclick=()=>desk(label,'<p>'+esc(item.notes)+'</p><p>将先保存配置与草稿，然后更新应用及配套服务。应用会重新打开。旧版本可能无法显示新功能，定时任务也可能暂停。</p>'+
     toolButton('apply','备份并安装','','primary')+toolButton('cancel','取消'),{
     cancel:maintenance,apply:async b=>{
      if(!quietWorkspace()||!save()||(await rpc('health')).active)throw Error('请先等待本机任务结束');
      if(!b.live())return;
      pendingUpdate={version:item.version,box:b};PixelBackups.save();
     }});
    host.append(button);
   }
  }catch{if(box.live())offline()}
 }
 await versions();
}
let pendingUpdate=null;
async function backupFinished(ok){
 const update=pendingUpdate;pendingUpdate=null;
 if(!ok)return toast('备份失败，检查空间或失效附件');
 if(update){
  if(!update.box.live()||!quietWorkspace())return toast('备份已保存，安装已取消');
  try{await rpc('installVersion',{version:update.version});toast('已备份，准备安装')}
  catch(e){toast(e.error||'安装未完成')}
 }else{toast('已保存加密备份');if($('#backupList')&&body.classList.contains('modal'))backupList()}
}
function backupList(){
 const files=JSON.parse(PixelBackups.list());
 const actions={back:maintenance,save:()=>{if(save())PixelBackups.save()},load:()=>open('','import')};
 function open(name,action){
  if(action!=='export'&&(!quietWorkspace()||!save()))throw Error('先等待本机任务完成');
  PixelBackups.open(name,action);
 }
 const list=files.map((name,i)=>{
  actions['restore'+i]=()=>open(name,'restore');actions['export'+i]=()=>open(name,'export');
  return '<div class="softCard"><b>'+new Date(Number(name.slice(0,13))).toLocaleString()+'</b>'+
   toolsBar([['restore'+i,'恢复'],['export'+i,'导出文件']])+'</div>';
 }).join('')||'<p class="softCard">还没有本机备份，可点「立即备份」保存当前设置和草稿。</p>';
 desk('备份与恢复','<p>保存项目关联、偏好、草稿及直接附件，合计上限 48 MiB。本机引用只保存编号。项目文件、历史和定时计划由 Termux 单独保管。</p>'+
  '<p>备份由当前安装的 Android 密钥加密。可导出再导入，卸载或清除应用数据后无法解密。</p>'+
  toolsBar([['save','立即备份'],['load','导入备份']])+'<div id="backupList">'+list+'</div>'+toolButton('back','返回','back'),actions);
}
