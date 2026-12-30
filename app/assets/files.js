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
 const before=owner.files,when=owner.draftTouched;
 owner.files=list;owner.draftTouched=Date.now();
 if(!save()){
  owner.files=before;owner.draftTouched=when;
  for(const f of value)if(f.id)PixelLink.discard(f.id);
  return;
 }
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
 if(k==='imageOut'||k==='chromeOut'||k==='pdfOut'||k==='openOut'||k==='shareOut'||k==='playOut'){
  const f=proj().outputs[i];if(!f)return true;
  PixelDevice.output(proj().cwd,sheet.dataset.outputPath||f.path,k);
  if(k!=='playOut')toast('正在准备只读副本');
  return true;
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
const EXT_LOCAL=/\.(?:pdf|epub|png|jpe?g|webp|gif|avif|bmp|heic|heif|svg|mp4|mov|m4v|webm|m4a|mp3|wav|flac|ogg|opus|aac|zip|apk|txt|md|docx|xlsx|csv|pptx|html?|jsonl?|py|java|js|css|xml|tsx?|jsx|kts?|sh|log|sql|ya?ml|rs|go|cpp|c|h|rb|ini|toml|tex)$/i;
const pictureType=/\.(?:png|jpe?g|gif|webp|avif|bmp|heic|heif|svg)$/i;
const inlineImage=row=>row.size<=6291456&&!/\.hei[cf]$/i.test(row.name);
const playerType=/\.(?:mp4|webm|mov|m4v|wav|m4a|mp3|flac|ogg|opus|aac)$/i;
function fromLink(value){
 try{value=decodeURIComponent(value)}catch{}
 return value.replace(/^sandbox:(?=\/)/,'').replace(/^file:\/\/(?=\/)/i,'');
}
function localRef(path){
 return !!path&&(EXT_LOCAL.test(path)||(/^(?:~?\/|\.\/|[^\s\/:]+\/)[^\n]*\.[a-z0-9]{1,12}$/i.test(path)))&&!/^([a-z][a-z0-9+.-]*:|\/\/)/i.test(path)&&
   !/[\n\r\x00]/.test(path)&&!path.split('/').includes('..');
}
const detected=new WeakMap();
function messagePaths(m){
 const old=detected.get(m);if(old&&old.text===m.a)return old.paths;
 const paths=new Set();
 const add=value=>{
  if(value.length>1800)return;
  const path=fromLink(value.trim());
  if(localRef(path))paths.add(path);
 };
 const plain=value=>{
  for(const hit of value.matchAll(/(?:^|[\s，,、；;：:（(“"'【])((?:file:\/\/|sandbox:)?(?:\/(?!\/)|~\/|\.\/|Downloads?\/)[^<>\n\x60"'，。；：！？、”】]*?\.[a-zA-Z0-9]{1,12})(?=[\s,;)\]，。；！？”】、）"']|\.(?=\s|$)|$)/gm))
   add(hit[1]);
 };
 // Walk Markdown in reading order. Fenced examples, link labels and remote URLs
 // must not create duplicate or unrelated output rows.
 let blocks;
 try{blocks=rich?.parse(m.a||'',{})||[]}catch{blocks=[]}
 for(const block of blocks){
  if(block.type!=='inline')continue;
  let inLink=false;
  for(const token of block.children){
   if(token.type==='link_open'){inLink=true;add(token.attrGet('href'))}
   else if(token.type==='link_close')inLink=false;
   else if(!inLink){
    if(token.type==='code_inline')add(token.content);
    else if(token.type==='image')add(token.attrGet('src'));
    else if(token.type==='text')plain(token.content);
   }
  }
 }
 const list=[...paths];detected.set(m,{text:m.a,paths:list});return list;
}
function rememberOutputs(p,c){
 const known=p.outputs??=[],seen=new Map(known.map(f=>[f.path,f]));
 let dirty=false;
 for(const m of c.messages){
  if(!m.a||m.status!=='completed')continue;
  for(const path of messagePaths(m)){
   let file=seen.get(path);
   if(!file){file={path};known.push(file);seen.set(path,file);dirty=true}
   if(!m.id||!c.remote)continue;
   if(!file.remote){file.turn=m.id;file.remote=c.remote;dirty=true}
   else if(file.remote!==c.remote&&!file.sources?.some(s=>s.remote===c.remote)){
    (file.sources??=[]).push({remote:c.remote,turn:m.id});dirty=true;
   }
  }
 }
 if(dirty)save();
}
function filePaths(p,path){
 const full=absoluteOutput(p,path);
 const folder=full.slice(0,full.lastIndexOf('/'))||'/';
 const line=(label,value)=>'<div><button data-path="'+esc(value)+'">复制'+label+'</button><span>'+esc(value)+'</span></div>';
 return '<details class="localPaths"><summary>查看文件与文件夹路径</summary>'+line('文件路径',full)+line('文件夹路径',folder)+'</details>';
}
function localKind(path){
 if(pictureType.test(path))return '图片';
 if(/\.(mp4|mov|webm|m4v)$/i.test(path))return '视频';
 if(playerType.test(path))return '音频';
 return path.split('.').pop().toUpperCase().slice(0,10);
}
function outputRows(m){
 if(!m)return '';
 if(m.status!=='completed')return '';
 const paths=messagePaths(m);
 if(!paths.length)return '';
 const photos=paths.filter(path=>pictureType.test(path));
 const heading='<div class="filesHeading"><strong>'+paths.length+' 个文件</strong>'+
   (photos.length>1?'<button data-album>预览 '+photos.length+' 张图片</button>':'')+'</div>';
 return '<section class="fileGroup">'+heading+paths.map(path=>{
   const parts=path.split('/'),name=parts.pop(),folder=parts.pop()||'当前项目';
   return '<div class="fileItem"><button class="chatFile" data-preview="'+esc(path)+'" aria-label="预览 '+esc(path)+'">'+
    icon('file')+'<span>'+esc(name)+'<small>'+esc(localKind(path))+' · '+esc(folder)+'</small></span>'+
    '<small>'+(playerType.test(path)?'播放':EXT_LOCAL.test(path)?'预览':'路径')+'</small></button>'+
    '<button class="fileOptions" aria-label="文件选项" data-location="'+esc(path)+'">'+icon('dots')+'</button></div>';
 }).join('')+'</section>';
}
function gallery(button){
 const group=button.closest('.fileGroup'),shown=group.querySelector('.album');
 if(shown){shown.remove();button.textContent=button.dataset.label;return}
 button.dataset.label=button.textContent;button.textContent='收起图片';
 const p=proj(),box=document.createElement('section');
 box.className='album';group.firstElementChild.after(box);
 const images=[...group.querySelectorAll('.chatFile')].map(x=>x.dataset.preview).filter(path=>pictureType.test(path));
 let next=0;
 async function page(){
  const stop=Math.min(next+6,images.length);
  for(;next<stop;next++){
   if(!box.isConnected||p!==proj())return;
   const path=images[next],cell=document.createElement('button');
   cell.innerHTML='<span>读取中…</span><small class="cut">'+esc(path.split('/').pop())+'</small>';
   cell.dataset.preview=path;box.append(cell);
   const holder=cell.firstElementChild;
   try{
    const meta=await rpc('output',{cwd:p.cwd,path});
    if(!box.isConnected)return;
    if(!inlineImage(meta)){holder.textContent='查看大图';continue}
    await previewResult(p,meta,holder,images,path);
   }catch{holder.textContent='不可用 · 查看路径'}
  }
  if(next<images.length){
   const more=document.createElement('button');more.textContent='继续加载';more.className='morePics';
   more.onclick=()=>{more.remove();page()};box.append(more);
  }
 }
 page();
}
function textFile(name){
 return /\.(?:txt|md|csv|html?|jsonl?|py|java|js|css|xml|tsx?|jsx|kts?|sh|log|sql|ya?ml|rs|go|cpp|c|h|rb|ini|toml|tex)$/i.test(name);
}
async function readTextOutput(p,row,alive){
 const html=/\.html?$/i.test(row.name),limit=html?maxHTML:384*1024;
 if(html&&row.size>limit)throw Error('网页超过 2 MiB，点更多选项可用 Chrome 打开');
 const bytes=new Uint8Array(Math.min(row.size,limit));
 let offset=0;
 while(offset<bytes.length){
  const part=await rpc('output',{cwd:p.cwd,path:row.path,offset});
  if(!alive())return null;
  if(row.stamp!==part.stamp||row.size!==part.size||!part.data)throw Error('文件已更改，请重新打开');
  const raw=atob(part.data);
  for(let i=0;i<raw.length&&offset<bytes.length;i++)bytes[offset++]=raw.charCodeAt(i);
 }
 const bom=bytes[0]===255&&bytes[1]===254?'utf-16le':bytes[0]===254&&bytes[1]===255?'utf-16be':'utf-8';
 let text;
 try{text=new TextDecoder(bom,{fatal:true}).decode(bytes,{stream:row.size>limit})}
 catch{text=new TextDecoder('gb18030').decode(bytes)}
 if(!text.trim())throw Error('文件没有文字内容');
 return {text,partial:row.size>limit};
}
async function showText(p,row,host,alive){
 host.textContent='正在读取文件…';
 try{
  const data=await readTextOutput(p,row,alive);
  if(!alive()||!data)return;
  const {text,partial}=data;
  host.classList.add('rich','fileText');
  if(/\.md$/i.test(row.name)&&text.length<=100000){
   host.innerHTML='<div class="reply rich">'+markdown(text)+'</div>';typeset(host);
  }else if(!/\.(?:txt|log|csv|md)$/i.test(row.name)){
   const html=/\.html?$/i.test(row.name);
   host.innerHTML='<section class="snippet"><div><span>'+esc(row.name.split('.').pop().toUpperCase())+'</span>'+
    '<button data-code="wrap" aria-pressed="false">自动换行</button>'+
    '<button data-code="copy">复制</button></div>'+(html?htmlTools():'')+'<pre><code></code></pre></section>';
   host.querySelector('code').textContent=text;
  }else{
   const pre=document.createElement('pre');pre.className='docPreview';pre.textContent=text;host.replaceChildren(pre);
  }
  if(partial)host.insertAdjacentHTML('afterbegin','<small>大文件，仅预览前 384 KiB</small>');
 }catch(e){if(alive()){host.textContent=e.error||e.message||'文字预览不可用';const paths=host.parentElement.querySelector('.localPaths');if(paths)paths.open=true}}
}
async function chatFile(button,path){
 const turn=button.closest('.turn'),p=proj();
 if(!turn||button.closest('.filePeek'))return openLocal(path);
 const before=turn.querySelector('.filePeek');
 if(before){
  const same=before.dataset.sourcePath===path;
  before.remove();if(same&&!playerType.test(path))return;
 }
 const box=document.createElement('section');
 box.className='filePeek';box.dataset.sourcePath=path;
 box.innerHTML='<div class="fileBar"><strong class="cut">'+esc(path.split('/').pop())+'</strong>'+
  '<button>更多选项</button><button>收起</button></div>'+filePaths(p,path)+'<div class="fileBody" role="status">正在读取…</div>';
 const anchor=[...turn.querySelectorAll('.chatFile')].find(el=>el.dataset.preview===path);
 (anchor?.parentElement||turn.querySelector('.replyTools')||turn.querySelector('.reply')).after(box);
 const host=box.lastElementChild;
 const alive=()=>box.isConnected&&p===proj();
 box.querySelector('button').onclick=()=>openLocal(path);
 box.querySelector('.fileBar button:last-child').onclick=()=>box.remove();
 box.scrollIntoView({block:'center'});
 try{
  if(!EXT_LOCAL.test(path)){
   host.textContent='此格式暂不支持预览';box.querySelector('details').open=true;box.scrollIntoView({block:'center'});return;
  }
  const row=await rpc('output',{cwd:p.cwd,path});
  if(!alive())return;
  const paths=box.querySelector('.localPaths'),expanded=paths.open;
  paths.outerHTML=filePaths(p,row.path);
  box.querySelector('.localPaths').open=expanded;
  if(playerType.test(path)||/\.pdf$/i.test(path)){
   if(!row.size)throw {error:'文件为空'};
   host.textContent=playerType.test(path)?'点「播放」可再次打开，其他播放器请选「更多选项」':'已请求只读预览';
   PixelDevice.output(p.cwd,row.path,playerType.test(path)?'playOut':'pdfOut');
   return;
  }
  if(pictureType.test(row.name)&&!inlineImage(row)&&!/\.svg$/i.test(row.name)){
   PixelDevice.output(p.cwd,row.path,'imageOut');
   host.textContent='已请求查看图片 · 无法解码时可查看路径或更多选项';
  }else if(pictureType.test(row.name)&&inlineImage(row))await previewResult(p,row,host,[...turn.querySelectorAll('.chatFile')].map(b=>b.dataset.preview).filter(path=>pictureType.test(path)),path);
  else if(textFile(row.name))await showText(p,row,host,alive);
  else if(/\.(docx|xlsx|pptx)$/i.test(row.name)){
   const data=await rpc('document',{cwd:p.cwd,path});
   if(alive())host.innerHTML='<small>文字预览</small><pre class="docPreview">'+esc(data)+'</pre>';
  }else{
   box.remove();openLocal(path);return;
  }
  if(alive()&&box.getBoundingClientRect().bottom>sc.getBoundingClientRect().bottom)
   box.scrollIntoView({block:'start'});
  }catch(e){if(alive()){box.querySelector('details').open=true;host.textContent=e.error||'无法读取该文件，请核对路径';box.scrollIntoView({block:'center'})}}
}
document.addEventListener('click',e=>{
 if(e.target.closest('[data-album]'))return gallery(e.target.closest('[data-album]'));
 const copy=e.target.closest('button[data-path]');
 if(copy){Messages.copy(copy.dataset.path);toast('路径已复制');return}
 const loc=e.target.closest('[data-location]');
 if(loc)return openLocal(loc.dataset.location);
 const b=e.target.closest('[data-preview]');if(b)chatFile(b,b.dataset.preview);
});
async function openLocal(path){
 const p=proj(),request=++surfaceVersion;
 const inList=body.classList.contains('modal')&&!!$('.resultsView');
 const live=()=>request===surfaceVersion&&p===proj();
 if(editingDocument()){
  toast('请先退出编辑，再打开其他文件');return;
 }
 try{
  const row=await rpc('output',{cwd:p.cwd,path});
  if(!live())return;
  const list=p.outputs??=[];let i=list.findIndex(f=>f.path===path);
  if(i<0)i=list.push({path})-1;
  const file=list[i];
  checkedFiles.set(file,{path:row.path});
  file.openedAt=Date.now();save();
  const playable=playerType.test(row.name),html=/\.html?$/i.test(row.name);
  const picture=pictureType.test(row.name)&&inlineImage(row);
  const nativeImage=pictureType.test(row.name)&&!picture&&!/\.svg$/i.test(row.name);
  panel(row.name,'<div id="outputExtras" class="pills"></div>'+filePaths(p,row.path)+(picture?'<div id="imageResult">读取本机图片…</div>':'')+
    (nativeImage?btn('imageOut:'+i,'photos','查看图片 · 适配屏幕'):'')+
    (html&&row.size>maxHTML?btn('chromeOut:'+i,'up','在 Chrome 中打开'):'')+
    (textFile(row.name)?'<div id="textResult"></div>':'')+
    (/\.pdf$/i.test(row.name)?btn('pdfOut:'+i,'file','在应用内阅读 PDF'):'')+
    (/\.(docx|xlsx|pptx)$/i.test(row.name)?'<button id="docText" class="row">预览文档文字</button>':'')+
    (playable?btn('playOut:'+i,'wave','在应用内播放'):'')+'<p>'+Math.ceil(row.size/1024)+' KiB · 通过系统选择应用</p>'+
    btn('openOut:'+i,'file','打开只读副本')+btn('shareOut:'+i,'up','分享副本…')+
    btn('results','back','成果中心'));
  sheet.dataset.outputPath=row.path;
  if(inList)sheet.dataset.fromResults='yes';
  outputExtras(p,file);
  if($('#docText'))$('#docText').onclick=async e=>{
   const link=e.currentTarget;
   try{const doc=await rpc('document',{cwd:p.cwd,path});
    if(link.isConnected&&body.classList.contains('modal')&&proj()===p)panel(row.name,'<p>文字预览 · 最多 5 万字</p><pre class="docPreview">'+esc(doc)+'</pre>'+btn('dismiss','','关闭'));
   }catch{toast('无法提取文字，请用系统应用打开')}
  };
  if(picture)previewResult(p,row,$('#imageResult'));
  const target=$('#textResult');
  if(target)showText(p,row,target,()=>target.isConnected&&body.classList.contains('modal'));
  if(!picture&&!playable&&!textFile(row.name)&&!/\.(?:pdf|docx|xlsx|pptx)$/i.test(row.name))$('#sheet .localPaths').open=true;
 }catch(e){
  if(live()){
   panel('文件位置','<div id="outputExtras" class="pills"></div>'+filePaths(p,path)+'<p>'+esc(e.error||'文件无法读取或暂不支持此格式')+'</p>'+btn('dismiss','','关闭'));
   $('#sheet .localPaths').open=true;
   if(inList)sheet.dataset.fromResults='yes';
   const file=p.outputs?.find(f=>f.path===path);if(file)outputExtras(p,file);
  }
 }
}

async function previewResult(p,row,el,paths=null,selected=row.path){
 const alive=()=>el.isConnected&&p===proj()&&(!el.closest('#sheet')||body.classList.contains('modal'));
 try{
  let data='';
  for(let i=0;i<row.size;i+=393216){
   if(!alive())return;
   const chunk=await rpc('output',{cwd:p.cwd,path:row.path,offset:i});
   if(row.stamp!==chunk.stamp||chunk.size!==row.size)throw Error();
   data+=chunk.data;
  }
  if(!alive())return;
  const image=new Image();image.className='thumb';image.alt=row.name;
  image.onerror=()=>{
   el.textContent='图片解码失败 · 查看路径';
   const paths=el.parentElement?.querySelector('.localPaths');if(paths)paths.open=true;
  };
  image.src='data:image/'+row.name.split('.').pop().toLowerCase().replace(/^jpg$/,'jpeg').replace(/^svg$/,'svg+xml')+';base64,'+data;
  image.onclick=e=>{e.stopPropagation();zoomImage(image.src,selected,p,paths)};
  el.replaceChildren(image);
 }catch{el.textContent='图片已更改或读取失败'}
}

function zoomImage(url,path,p,paths=null){
 panel('原图预览','<div id="photoStage"><img alt="图片"></div><p>双指缩放，左右滑动切换图片</p>'+btn('dismiss','','完成'));
 const box=$('#photoStage'),img=box.firstChild;
 const photos=paths?.length?paths.map(path=>({path})):(p.outputs||[]).filter(f=>pictureType.test(f.path));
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
   if(!inlineImage(meta)){
    if(box.isConnected&&body.classList.contains('modal')&&id===serial)openLocal(path);
    return;
   }
   for(let i=0;i<meta.size;i+=393216){
    const v=await rpc('output',{cwd:p.cwd,path,offset:i});
    if(!box.isConnected||!body.classList.contains('modal')||serial!==id)return;
    if(v.stamp!==meta.stamp)throw Error();data+=v.data;
   }
   img.src='data:image/'+meta.name.split('.').pop().toLowerCase().replace('jpg','jpeg').replace(/^svg$/,'svg+xml')+';base64,'+data;
  }catch{toast('图片已失效或超过 6 MiB')}
 };
}
