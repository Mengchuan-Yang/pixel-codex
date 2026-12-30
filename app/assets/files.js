'use strict';
function offerShare(){
 if(!window.PixelDevice?.incoming?.())return;
 if(editingDocument()){
  deferredLaunch=true;toast('收到分享，请先结束编辑');return;
 }
 hideMenu();panel('收到分享', '<p>选择接收内容的对话。确认后只加入草稿。</p>'+
  btn('into','plus','加入当前草稿 · '+esc(current()?.title||proj().name))+
  state.projects.map((p,i)=>'<h4>'+esc(p.name)+'</h4>'+btn('into:'+i,'edit','新对话')+
   p.chats.map(c=>btn('into:'+i+':'+c.id,'chat',cut(c.title))).join('')).join('')+btn('declineShare','','取消'));
}
function addFiles(owner,value){
 const list=[...owner.files||[],...value];
 if(list.length>16||list.reduce((n,f)=>n+(f.size||0),0)>9437184){
  value.forEach(f=>{if(f.id)PixelLink.discard(f.id)});
  return toast('最多 16 项，直接发送共 9 MiB。大文件请用本机引用');
 }
 owner.files=list;save();
 if(owner===attachmentOwner()){syncSelection();preview()}
}
function preview(){
 const list=attachmentOwner().files||[];
 if(!list.length)return closePanel();
 panel('待发附件',list.map((f,i)=>'<div class="softCard">'+esc(f.name)+
  '<small>'+esc(f.px||'直接发给模型 · '+Math.ceil(f.size/1024)+' KiB')+'</small><div class="pills">'+
  (!f.px?btn('peek:'+i,'','预览',''):'')+(i?btn('upFile:'+i,'','上移',''):'')+
  btn('dropFile:'+i,'','移除','')+'</div></div>').join('')+
  '<p>本机引用随问题发送编号，后续处理可能会读取原件。移除编号不会删除原件。</p>'+
  btn('dismiss','check','保留并返回')+btn('moreFiles','plus','继续添加'));
}
function fileActions(k,i,id){
 if(k==='declineShare'){PixelDevice.accept(false);closePanel();return true}
 if(k==='into'){
  if(Number.isInteger(i)){state.pid=i;go(id?Number(id):create().id)}
  else {state.browse=state.hub=false;render()}
  closePanel();choice={owner:attachmentOwner()};PixelDevice.accept(true);return true;
 }
 if(k==='moreFiles'){closePanel();attachments();return true}
 if(k==='out'){openLocal(proj().outputs[i].path);return true}
 if(k==='pdfOut'||k==='openOut'||k==='shareOut'||k==='playOut'){
  const f=proj().outputs[i];if(!f)return true;
  PixelDevice.output(proj().cwd,f.path,k);toast('正在准备只读副本');return true;
 }
 if(!['upFile','dropFile','peek'].includes(k))return false;
 if(current()?.pending&&k!=='peek'){toast('提交完成后再编辑附件');return true}
 const owner=attachmentOwner(),list=owner.files,f=list?.[i];
 if(!f)return true;
 if(k==='peek'){
  const data=PixelLink.preview(f.id);
  panel(f.name,(!data?'附件已失效':f.mime==='image/jpeg'?'<img class="thumb" src="data:image/jpeg;base64,'+data+'">':
    '<pre>'+esc(new TextDecoder().decode(Uint8Array.from(atob(data),c=>c.charCodeAt(0))).slice(0,2500))+'</pre>')+btn('preview','back','返回'));return true;
 }
 const before=list.slice();
 if(k==='upFile'&&i>0)[list[i-1],list[i]]=[list[i],list[i-1]];
 if(k==='dropFile')list.splice(i,1);
 if(!save())owner.files=before;
 else if(k==='dropFile'&&f.id)PixelLink.discard(f.id);
 syncSelection();preview();return true;
}
function rememberOutputs(p,c){
 const known=p.outputs??=[];
 let dirty=false;
 for(const m of c.messages){
  if(!m.a||m.status!=='completed')continue;
  const paths=[...m.a.matchAll(/(?:\x60|\]\()((?:\/|~\/|\.\/)[^\n\x60)]{1,500}\.(?:pdf|epub|png|jpe?g|webp|gif|mp4|mov|webm|m4a|mp3|wav|zip|apk|txt|md|docx|xlsx|csv|pptx|html))(?=\x60|\))/gi)];
  for(const [,path] of paths){
   if(!known.some(x=>x.path===path)){
    known.push({path,turn:m.id,remote:c.remote});dirty=true;
   }
  }
 }
 if(dirty)save();
}
function outputRows(turn){
 return (proj().outputs||[]).map((f,i)=>!turn||f.turn===turn?btn('out:'+i,'file',cut(f.path.split('/').pop())):'').join('');
}
function results(){
 panel('成果中心 · '+proj().name,'<p>已读回复中提到的本机文件。点按核对文件状态。</p>'+outputRows()+
  '<input id="outPath" placeholder="添加项目文件或下载目录中的完整路径">'+btn('verifyOut','plus','核对并添加'));
}
async function openLocal(path){
 const p=proj(),request=++surfaceVersion;
 const live=()=>request===surfaceVersion&&p===proj();
 if(editingDocument()){
  toast('请先退出编辑，再打开其他文件');return;
 }
 try{
  try{path=decodeURI(path)}catch{}
  const row=await rpc('output',{cwd:p.cwd,path});
  if(!live())return;
  const list=p.outputs??=[];let i=list.findIndex(f=>f.path===path);
  if(i<0){i=list.push({path})-1;save()}
  const playable=/\.(?:mp4|webm|mov|wav|m4a|mp3)$/i.test(row.name);
  const picture=/\.(?:png|jpe?g|gif|webp)$/i.test(row.name)&&row.size<=6291456;
  panel(row.name,(picture?'<div id="imageResult">读取本机图片…</div>':'')+
    (/\.pdf$/i.test(row.name)?btn('pdfOut:'+i,'file','在应用内阅读 PDF'):'')+
    (/\.(docx|xlsx|pptx)$/i.test(row.name)?'<button id="docText" class="row">预览文档文字</button>':'')+
    (playable?btn('playOut:'+i,'wave','在应用内播放'):'')+'<p style="overflow-wrap:anywhere">'+esc(row.path)+'</p><p>'+Math.ceil(row.size/1024)+' KiB · 通过系统选择应用</p>'+
    btn('openOut:'+i,'file','打开只读副本')+btn('shareOut:'+i,'up','分享副本…')+
    btn('copyOut','folder','复制所在目录')+btn('results','back','成果中心'));
  if($('#docText'))$('#docText').onclick=async e=>{
   const link=e.currentTarget;
   try{const doc=await rpc('document',{cwd:p.cwd,path});
    if(link.isConnected&&body.classList.contains('modal')&&proj()===p)panel(row.name,'<p>文字预览 · 最多 5 万字</p><pre class="docPreview">'+esc(doc)+'</pre>'+btn('dismiss','','关闭'));
   }catch{toast('无法提取文字，请用系统应用打开')}
  };
  if(picture)previewResult(p,row,$('#imageResult'));
  $('#sheet [data-a="copyOut"]').onclick=()=>Messages.copy(row.path.slice(0,row.path.lastIndexOf('/')));
 }catch(e){if(live())toast(e.error||'文件失效或暂不支持')}
}

async function previewResult(p,row,el){
 try{
  let data='';
  for(let i=0;i<row.size;i+=393216){
   if(!body.classList.contains('modal')||el!==$('#imageResult')||p!==proj())return;
   const chunk=await rpc('output',{cwd:p.cwd,path:row.path,offset:i});
   if(row.stamp!==chunk.stamp||chunk.size!==row.size)throw Error();
   data+=chunk.data;
  }
  const image=new Image();image.className='thumb';
  image.onerror=()=>{el.textContent='暂时无法显示，请用系统应用打开'};
  image.src='data:image/'+row.name.split('.').pop().toLowerCase().replace(/^jpg$/,'jpeg')+';base64,'+data;
  image.onclick=()=>zoomImage(image.src,row.path,p);
  el.replaceChildren(image);
 }catch{el.textContent='图片已更改或读取失败'}
}

function zoomImage(url,path,p){
 panel('原图预览','<div id="photoStage"><img alt="图片"></div><p>双指缩放，左右滑动切换项目图片</p>'+btn('dismiss','','完成'));
 const box=$('#photoStage'),img=box.firstChild;
 const photos=p.outputs.filter(f=>/\.(png|jpe?g|gif|webp)$/i.test(f.path));
 let index=photos.findIndex(f=>f.path===path),scale=1,x=0,y=0,start,serial=0;
 const draw=()=>{
  const fit=Math.min(box.clientWidth/(img.naturalWidth||1),box.clientHeight/(img.naturalHeight||1));
  const limit=(v,n,w)=>{const edge=Math.max(0,(n*fit*scale-w)/2);return Math.max(-edge,Math.min(edge,v))};
  x=limit(x,img.naturalWidth,box.clientWidth);y=limit(y,img.naturalHeight,box.clientHeight);
  img.style.transform='translate('+x+'px,'+y+'px) scale('+scale+')';
 };
 img.onload=draw;
 box.ontouchcancel=()=>{start=null};
 const distance=t=>Math.hypot(t[0].clientX-t[1].clientX,t[0].clientY-t[1].clientY);
 img.src=url;img.onerror=()=>toast('图片无法解码');
 box.ontouchstart=e=>{
  const t=e.touches;start={x:t[0].clientX,y:t[0].clientY,scale,x0:x,y0:y,d:t.length>1?distance(t):0};
 };
 box.ontouchmove=e=>{
  e.preventDefault();if(!start)return;
  const t=e.touches;
  if(t.length===2&&start.d)scale=Math.max(1,Math.min(6,start.scale*distance(t)/start.d));
  else if(scale>1){x=start.x0+t[0].clientX-start.x;y=start.y0+t[0].clientY-start.y}
  if(scale===1)x=y=0;
  draw();
 };
 box.ontouchend=async e=>{
  if(!start)return;
  const dx=e.changedTouches[0].clientX-start.x,pinched=start.d,startY=start.y;start=null;
  if(pinched||scale!==1||Math.abs(dx)<Math.max(55,Math.abs(e.changedTouches[0].clientY-startY))||photos.length<2)return;
  index=(index+(dx>0?-1:1)+photos.length)%photos.length;
  const id=++serial,path=photos[index].path;
  try{
   const meta=await rpc('output',{cwd:p.cwd,path});let data='';
   if(meta.size>6291456)throw Error();
   for(let i=0;i<meta.size;i+=393216){
    const v=await rpc('output',{cwd:p.cwd,path,offset:i});
    if(!box.isConnected||!body.classList.contains('modal')||serial!==id)return;
    if(v.stamp!==meta.stamp)throw Error();data+=v.data;
   }
   img.src='data:image/'+meta.name.split('.').pop().toLowerCase().replace('jpg','jpeg')+';base64,'+data;
  }catch{toast('图片已失效或超过 6 MiB')}
 };
}
