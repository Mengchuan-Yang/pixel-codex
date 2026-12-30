'use strict';
async function gitDesk(p){
 const wait=desk('Git · '+p.name,'<p>正在读取版本库…</p>'+toolButton('back','项目选项','back'),{back:()=>projectOptions(p)});
 let data;
 try{data=await rpc('git',{cwd:p.cwd,action:'status'})}
 catch{if(wait.live())wait.querySelector('p').textContent='未能读取仓库。请选择 Git 根目录并检查 Termux 中的 Git。';return}
 if(!wait.live())return;
 const {head,branch,rows}=data;
 const git=(action,args={})=>rpc('git',{cwd:p.cwd,head,branch,action,...args});
 const reload=()=>gitDesk(p),chosen=new Set();
 const done=async(box,action,args)=>{
  await git(action,args);toast('Git 操作完成');if(box.live())reload();
 };
 function review(oid){
  const box=desk('查看提交 · '+oid.slice(0,8),toolButton('back','返回版本库','back')+
   '<p>从该版本恢复单个已跟踪文本文件。恢复前先检查差异，并自动保存当前已跟踪文件的恢复点。</p>'+
   '<input id="restorePath" placeholder="项目内相对路径">'+toolButton('preview','预览恢复差异','file')+'<div id="commitDetails">正在加载…</div>',{
   back:reload,preview:async()=>{
    const path=$('#restorePath').value;
    const snapshot=await git('preview',{path,oid});
    if(!box.live())return;
    desk('恢复 · '+path,diffView(snapshot.diff||'内容一致')+
     (snapshot.diff?toolButton('restore','创建恢复点并还原文件','','primary'):'')+toolButton('back','取消'),{
     restore:b=>done(b,'restore',{path,oid,stamp:snapshot.stamp}),back:reload});
   }});
  git('details',{oid}).then(v=>{if(box.live())$('#commitDetails').innerHTML=diffView(v.diff)})
    .catch(()=>{if(box.live())$('#commitDetails').textContent='无法显示本次提交'});
 }
 function remote(action){
  const push=action==='push',label=push?'推送到 origin':'仅快进拉取';
  desk(label,'<p>'+esc(branch)+' · '+esc(head.slice(0,10))+'</p><p>'+
   (push?'将这个分支的本地提交发送到项目配置的 origin。请确认远程仓库和提交内容。':'将从 origin 拉取同名分支。只允许工作区干净时快进，并先保留恢复点。')+'</p>'+
   toolButton('ok',label,'','primary')+toolButton('back','取消'),{ok:b=>done(b,action),back:reload});
 }
 const actions={back:()=>projectOptions(p),reload,
  checkpoint:b=>done(b,'checkpoint'),
  branch:()=>desk('创建并切换分支','<input id="branchName" placeholder="feature/next">'+
    toolButton('ok','从当前提交创建','','primary')+toolButton('back','取消'),{ok:b=>done(b,'branch',{name:$('#branchName').value}),back:reload}),
  pull:()=>remote('pull'),push:()=>remote('push'),
  commit:b=>done(b,'commit',{rows:[...chosen],message:$('#commitMessage').value})};
 function log(lines){
  return lines.map(line=>{
   const oid=line.split(' ')[0];actions[oid]=()=>review(oid);
   return toolButton(oid,oid.slice(0,8)+' · '+line.slice(oid.length+1),'back');
  }).join('')||'<p>暂无记录</p>';
 }
 const list=rows.map((row,i)=>{
  actions[i]=async b=>{
   const area=b.querySelector('#delta'+i);
   if(area.hasChildNodes()){area.replaceChildren();return}
   const result=await git('diff',{row});area.innerHTML=diffView(result.diff||'无文本差异');
  };
  return '<div class="gitRow"><input type="checkbox" aria-label="选择文件" value="'+i+'">'+
   toolButton(i,row.code+' · '+row.path)+'</div><div id="delta'+i+'"></div>';
 }).join('');
 const box=desk('Git · '+(branch||'分离状态'),'<p>'+esc(data.branches.join(' · ')||'尚无提交')+'</p>'+
  toolsBar([['branch','新分支'],['checkpoint','创建恢复点'],['pull','拉取'],['push','推送'],['reload','刷新']])+
  '<h4>改动 · '+rows.length+'</h4><p>点文件看差异，勾选后提交。隐藏文件及链接不在列表内。恢复点仅包含已跟踪的内容。</p>'+
  (list?list+'<textarea id="commitMessage" maxlength="500" placeholder="本次修改说明"></textarea>'+toolButton('commit','提交所选文件','','primary'):'<p>没有可选改动</p>')+
  '<h4>恢复点</h4>'+log(data.saved)+'<h4>最近提交</h4>'+log(data.history)+toolButton('back','项目选项','back'),actions);
 box.onchange=e=>{
  if(e.target.type==='checkbox')chosen[e.target.checked?'add':'delete'](rows[+e.target.value]);
 };
}
