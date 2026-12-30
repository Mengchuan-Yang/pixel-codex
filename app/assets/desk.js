'use strict';
// A sheet owns its actions. Late reads must never replace a newly opened panel.
function desk(title,html,actions={}){
 panel(title,'<section class="desk">'+html+'<p role="status"></p></section>');
 const box=sheet.querySelector('.desk');
 box.onclick=async e=>{
  const button=e.target.closest('[data-do]');
  if(!button||box.busy)return;
  const action=actions[button.dataset.do];
  if(typeof action!=='function')return;
  box.busy=true;button.disabled=true;
  const status=box.querySelector('[role=status]');
  status.textContent='处理中…';
  try{await action(box);status.textContent=''}
  catch(err){status.textContent=err.error||err.message||'操作未完成';toast(status.textContent)}
  finally{box.busy=false;button.disabled=false}
 };
 box.live=()=>box.isConnected&&body.classList.contains('modal');
 return box;
}
const toolButton=(id,label,symbol='',cl='row')=>'<button class="'+cl+'" data-do="'+id+'">'+icon(symbol)+esc(label)+'</button>';
const toolsBar=buttons=>'<div class="deskBar">'+buttons.map(([id,label])=>toolButton(id,label,'','')).join('')+'</div>';
const readTool=(p,action,path,args={})=>rpc('explorer',{cwd:p.cwd,action,path,...args});
const parentDir=path=>path.split('/').slice(0,-1).join('/');
function addReference(p,text){
 if(p!==proj()||state.browse||state.hub){
  state.pid=state.projects.indexOf(p);go(create().id);
 }
 appendText(text);
}
async function browseFiles(p,path='',recent=false,offset=0){
 const back=()=>path?browseFiles(p,parentDir(path)):projectOptions(p);
 const wait=desk('项目文件','<p>正在读取目录…</p>'+toolButton('back','返回','back'),{back});
 try{
  const result=await readTool(p,recent?'recent':'list',path,{offset});
  if(!wait.live())return;
  const actions={back,patches:()=>patchHistory(p),recent:()=>browseFiles(p,path,!recent),
   prev:()=>browseFiles(p,path,recent,Math.max(0,offset-100)),next:()=>browseFiles(p,path,recent,offset+100),
   create:()=>fileForm(p,'create',path),mkdir:()=>fileForm(p,'mkdir',path),
   external:()=>readTool(p,'manager',path),
   copy:()=>Messages.copy(p.cwd+(path?'/'+path:''))};
  const rows=result.rows.map((r,i)=>{
   actions[i]=()=>r.folder?browseFiles(p,r.path):fileMenu(p,r);
   return '<button class="row" data-do="'+i+'">'+icon(r.folder?'folder':'file')+'<span>'+esc(recent?r.path:r.name)+
    '<small>'+(r.folder?'目录':Math.ceil(r.size/1024)+' KiB')+' · '+new Date(r.changed*1000).toLocaleString()+'</small></span></button>';
  }).join('');
  desk(p.name,toolButton('back',path?'上级目录':'项目选项','back')+'<p>'+esc(path||p.cwd)+'</p>'+
   toolsBar([['create','新文件'],['mkdir','新目录'],['recent',recent?'全部文件':'最近修改'],['patches','AI 改动'],['external','MT 管理器'],['copy','复制路径']])+
   (recent?'<p>按文件修改时间排序，包含人工与 AI 的改动。跳过隐藏目录、依赖与构建缓存。</p>':'')+
   (result.limited?'<p>仅扫描前 12000 项</p>':'')+(rows||'<p>此目录暂无文件</p>')+
   (offset?toolButton('prev','上一页'):'')+(result.more?toolButton('next','下一页'):''),
   actions);
 }catch(e){if(wait.live())wait.querySelector('p').textContent=e.error||'目录不可用'}
}
function fileMenu(p,r){
 const path=r.path;
 desk(r.name,'<p>'+esc(path)+'</p>'+toolButton('edit','查看或编辑文本','edit')+
  toolButton('preview','预览或用其他应用打开','file')+toolButton('attach',p===proj()&&!state.browse?'引用到当前草稿':'引用到项目新草稿','plus')+
  toolsBar([['move','重命名或移动'],['copy','复制文件'],['path','复制路径']])+toolButton('back','返回目录','back'),{
  edit:async box=>{const v=await readTool(p,'read',path,{stamp:r.stamp});if(box.live())editDocument(p,path,v)},
  preview:()=>{if(p!==proj()){state.pid=state.projects.indexOf(p);go(null)}return openLocal(p.cwd+'/'+path)},
  attach:()=>addReference(p,'项目文件 '+JSON.stringify(p.cwd+'/'+path)),
  path:()=>Messages.copy(p.cwd+'/'+path),move:()=>fileForm(p,'move',path,r),copy:()=>fileForm(p,'copy',path,r),back:()=>browseFiles(p,parentDir(path))});
}
function fileForm(p,action,path,row,preset){
 const label={mkdir:'新建目录',create:'新建文件',copy:'复制文件',move:'重命名或移动'}[action];
 const field=preset||(row?path:path?path+'/':'');
 desk(label,'<p>目标路径相对于项目根目录，已有文件不会被覆盖。</p><input id="targetPath" value="'+esc(field)+'">'+
  toolButton('save',label,'','primary')+toolButton('back','取消','back'),{
  back:()=>row?fileMenu(p,row):browseFiles(p,path),
  save:async box=>{
   const target=$('#targetPath').value;
   const info=await readTool(p,action,row?path:target,{target,stamp:row?.stamp});
   if(box.live())return action==='create'?editDocument(p,target,{...info,text:''}):browseFiles(p,parentDir(target));
  }});
}
function editDocument(p,path,v,initial=v.text){
 const box=desk(path,'<textarea class="sourceEditor" spellcheck="false" autocapitalize="off"></textarea>'+
  toolsBar([['diff','检查改动'],['preview','Markdown 预览'],['save','保存'],['back','返回']])+'<div id="review"></div>',{
  back:()=>{if(value()===v.text)return browseFiles(p,parentDir(path));else leave()},
  preview:()=>{$('#review').innerHTML='<div class="reply rich">'+markdown(field.value)+'</div>';typeset(box)},
  diff:async()=>{const result=await readTool(p,'diff',path,{stamp:v.stamp,text:value()});
    if(box.live())$('#review').innerHTML=diffView(result.diff||'无文本差异')},
  save:async()=>{
   const text=value();
   field.readOnly=true;
   try{
    const saved=await readTool(p,'save',path,{stamp:v.stamp,text});
    if(box.live()){toast('已保存');fileMenu(p,{...saved,path})}
   }finally{field.readOnly=false}
  }});
 const field=box.querySelector('textarea');field.value=initial;
 const value=()=>v.text.includes('\r\n')?field.value.replaceAll('\n','\r\n'):field.value;
 function leave(){
  const unsaved=field.value;
  const confirm=desk('有未保存的修改','<p>'+esc(path)+'</p>'+toolButton('stay','继续编辑','edit')+toolButton('exit','放弃本次编辑','back'),{
   stay:()=>editDocument(p,path,v,unsaved),exit:()=>browseFiles(p,parentDir(path))});
  // Back on the confirmation must not implicitly discard the document.
  confirm.guard=()=>{editDocument(p,path,v,unsaved);return true};
 }
 box.guard=()=>{if(value()===v.text)return false;leave();return true};
 field.oninput=()=>{$('#review').innerHTML=''};
}
function diffView(s){
 return '<pre class="docPreview">'+s.split('\n').map(line=>'<span class="'+(line.startsWith('+')?'ins':line.startsWith('-')?'del':'')+'">'+esc(line)+'</span>').join('\n')+'</pre>';
}

async function patchHistory(p){
 const waiting=desk('AI 文件改动','<p>正在核对…</p>');
 try{
  const rows=await rpc('patches',{cwd:p.cwd});
  if(!waiting.live())return;
  const actions={back:()=>browseFiles(p),git:()=>gitDesk(p)};
  const list=rows.map((r,i)=>{
   actions[i]=async box=>{
    const info=await readTool(p,'stat',r.path);
    if(box.live())fileMenu(p,{...info,path:r.path});
   };
   const c=linked(p,r.remote);
   actions['source'+i]=()=>jumpToTurn(p,c,r.turn);
   return '<div class="softCard"><small>'+new Date(1000*r.stamp).toLocaleString()+'</small>'+
    toolButton(i,({add:'新增',update:'修改',delete:'删除'}[r.kind]||'修改')+' · '+r.path,'file')+
    (c?toolButton('source'+i,'定位原始会话','chat'):'')+'</div>';
  }).join('');
  desk('AI 文件改动','<p>最近 100 条已完成的 Codex 补丁操作。命令行直接写入的文件请看「最近修改」。</p>'+
   toolsBar([['back','文件列表'],['git','Git 差异']])+(list||'<p>暂无记录</p>'),actions);
 }catch(e){if(waiting.live())waiting.textContent=e.error||'无法读取记录'}
}
