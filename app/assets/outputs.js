'use strict';
// Keep the original index for native file actions. Filtering, pinning and sorting
// never reorder the backing array or reinterpret an in-flight file selection.
const outputViews=new WeakMap(),checkedFiles=new WeakMap();
const outputTypes=[['all','全部'],['star','收藏'],['here','本对话'],['image','图片'],['doc','文档'],['code','代码'],['other','其他']];
function outputType(path){
 if(pictureType.test(path))return 'image';
 if(/\.(?:pdf|md|txt|docx|xlsx|pptx|csv|epub|tex)$/i.test(path))return 'doc';
 if(textFile(path))return 'code';
 return 'other';
}
function absoluteOutput(p,value){
 const home=service?.home||'/data/data/com.termux/files/home';
 let full=value.replace(/^\/?Downloads?\//,'/storage/emulated/0/Download/');
 if(!/^(\/|~\/)/.test(full))full=p.cwd.replace(/\/+$/,'')+'/'+full.replace(/^\.\//,'');
 full=full.replace(/^~\//,home+'/');
 for(const [prefix,target] of [[home+'/storage/downloads/','Download/'],[home+'/storage/shared/',''],['/sdcard/',''],['/mnt/sdcard/',''],['/storage/self/primary/','']]){
  if(full.startsWith(prefix))return '/storage/emulated/0/'+target+full.slice(prefix.length);
 }
 return full;
}
function outputEntries(p){
 const records=new Map();
 (p.outputs||[]).forEach((file,index)=>{
  const meta=checkedFiles.get(file);
  const full=meta?.path||absoluteOutput(p,file.path);
  // "Download/name" can be a project file. Keep its identity distinct until verified.
  const key=!meta&&/^Downloads?\//.test(file.path)?'relative:'+file.path:full;
  let row=records.get(key);
  if(!row){
   const end=full.lastIndexOf('/');
   row={index,file,records:[],key,full,name:full.slice(end+1),folder:full.slice(0,end)||'/',type:outputType(full),last:0};
   records.set(key,row);
  }
  row.records.push(file);
  row.pinned||=!!file.favourite;
  row.last=Math.max(row.last,file.openedAt||0);
 });
 return [...records.values()];
}
function outputSource(p,row,chat){
 return row.records.flatMap(f=>[f,...(f.sources||[])]).find(f=>f.turn&&f.remote&&(!chat||chat.remote===f.remote)&&linked(p,f.remote));
}
function sortOutputs(rows,kind,q,sort,p,chat){
 const query=q.trim().toLowerCase();
 const view=rows.filter(row=>{
  if(kind==='star'&&!row.pinned)return false;
  if(kind==='here'&&(!chat||!outputSource(p,row,chat)))return false;
  if(!['all','star','here'].includes(kind)&&row.type!==kind)return false;
  return !query||row.full.toLowerCase().includes(query)||row.records.some(f=>f.path.toLowerCase().includes(query)||[f,...(f.sources||[])].some(s=>s.remote&&linked(p,s.remote)?.title?.toLowerCase().includes(query)));
 });
 const byName=(a,b)=>a.name.localeCompare(b.name,'zh-CN',{numeric:true});
 return view.sort(sort==='name'?byName:sort==='dir'?(a,b)=>a.folder.localeCompare(b.folder,'zh-CN')||byName(a,b):
  (a,b)=>b.last-a.last||b.index-a.index);
}
function markOutput(row,want){
 const before=row.records.map(f=>f.favourite);
 for(const f of row.records)f.favourite=want;
 if(!save()){row.records.forEach((f,i)=>f.favourite=before[i]);return false}
 row.pinned=want;return true;
}
function projectFolder(p,path){
 const root=p.cwd.replace(/\/+$/,'')+'/';
 if(!path.startsWith(root))return null;
 const parts=path.slice(root.length).split('/');parts.pop();
 return parts.some(s=>!s||s.startsWith('.'))?null:parts.join('/');
}
function outputShortFolder(p,row){
 const dir=projectFolder(p,row.full);
 if(dir!==null)return dir||'项目根目录';
 return row.folder.replace(/^\/storage\/emulated\/0\//,'');
}
function results(){
 const p=proj(),chat=current();
 const d=outputViews.get(p)||{kind:'all',query:'',sort:'recent',limit:50,top:0};
 outputViews.set(p,d);
 if(d.kind==='here'&&!chat)d.kind='all';
 panel('成果中心','<section class="resultsView"><div class="findHead">'+
  '<input type="search" id="findOutput" placeholder="搜索文件名、路径或来源对话" aria-label="搜索成果" autocomplete="off" maxlength="180">'+
  '<div class="filters">'+outputTypes.filter(([id])=>id!=='here'||chat).map(([id,s])=>'<button data-type="'+id+'">'+s+'</button>').join('')+'</div>'+
  '<div class="indexActions"><small role="status" id="fileCount"></small><select id="resultOrder" aria-label="排序">'+
  '<option value="recent">最近查看</option><option value="name">按名称</option><option value="dir">按文件夹</option></select>'+
  '<button id="chooseFiles">选择</button><button id="newResult" aria-label="手动添加文件">'+icon('plus')+'</button></div>'+
  '<form id="addResult" hidden><input id="outPath" placeholder="输入项目或共享存储中的文件路径" aria-label="文件路径" required autocomplete="off">'+
  '<button class="primary" type="submit">核对并添加</button></form></div>'+
  '<div id="outputList"></div><div class="selection indexActions" hidden><button id="chooseAll"></button><button id="copyFiles">复制路径</button><button id="citeFiles">加入草稿</button></div></section>');
 const box=$('.resultsView'),list=$('#outputList'),find=$('#findOutput'),order=$('#resultOrder'),selection=box.querySelector('.selection');
 const source=outputEntries(p),chosen=new Set();
 let rows=[],select=false;
 const active=()=>box.isConnected&&proj()===p&&body.classList.contains('modal');
 function status(){
  $('#fileCount').textContent=select?'已选 '+chosen.size+' 项':rows.length+' 个文件';
  $('#chooseFiles').textContent=select?'完成':'选择';
  selection.hidden=!select;
  if(select){
   $('#chooseAll').textContent=rows.length&&rows.every(row=>chosen.has(row))?'取消全选':'全选结果';
   $('#chooseAll').disabled=!rows.length;
   $('#copyFiles').disabled=$('#citeFiles').disabled=!chosen.size;
  }
 }
 function renderList(reset=false){
  if(!active())return;
  if(reset){d.top=sheet.scrollTop=0;d.limit=50}
  rows=sortOutputs(source,d.kind,d.query,d.sort,p,chat);
  for(const b of box.querySelectorAll('[data-type]'))b.ariaPressed=String(b.dataset.type===d.kind);
  list.innerHTML=rows.slice(0,d.limit).map((row,i)=>{
   const path=outputShortFolder(p,row);
   const group=d.sort==='dir'&&(!i||row.folder!==rows[i-1].folder)?'<h4>'+icon('folder')+esc(path)+'</h4>':'';
   const kind=localKind(row.name),glyph=row.type==='image'?'photos':row.type==='code'?'code':'file';
   return group+'<div class="outputLine"><button class="indexRow" '+(select?'data-pick="'+i+'" aria-pressed="'+chosen.has(row)+'"':'data-a="out:'+row.index+'"')+'>'+
    (select?'<i>'+icon('check')+'</i>':'<span class="typeIcon">'+icon(glyph)+'</span>')+
    '<span><strong>'+highlight(row.name,d.query)+'</strong><small>'+esc(kind)+' · '+highlight(path,d.query)+'</small></span></button>'+
    (select?'':'<button class="favourite" data-fav="'+i+'" aria-label="'+(row.pinned?'取消收藏':'收藏')+' '+esc(row.name)+'" aria-pressed="'+!!row.pinned+'">'+icon('star')+'</button>')+'</div>';
  }).join('')+(rows.length>d.limit?'<button class="row" id="moreResults">显示更多文件</button>':'')+
   (rows.length?'':'<p class="emptyList">'+(source.length?'没有匹配的文件':'已读回复中的本机文件会出现在这里。也可以点右上方的加号输入路径。')+'</p>');
  status();
 }
 find.value=d.query;order.value=d.sort;
 find.oninput=()=>{d.query=find.value.trim();renderList(true)};
 order.onchange=()=>{d.sort=order.value;renderList(true)};
 for(const b of box.querySelectorAll('[data-type]'))b.onclick=()=>{d.kind=b.dataset.type;renderList(true)};
 $('#newResult').onclick=()=>{
  const form=$('#addResult');form.hidden=!form.hidden;
  if(!form.hidden){sheet.scrollTop=0;$('#outPath').focus()}
 };
 $('#addResult').onsubmit=e=>{e.preventDefault();const path=$('#outPath').value.trim();if(path)openLocal(path)};
 $('#chooseFiles').onclick=()=>{select=!select;chosen.clear();renderList()};
 $('#chooseAll').onclick=()=>{
  const clear=rows.every(row=>chosen.has(row));
  for(const row of rows)if(clear)chosen.delete(row);else chosen.add(row);
  renderList();
 };
 list.onclick=e=>{
  const b=e.target.closest('button');if(!b)return;
  if(b.dataset.a){d.top=sheet.scrollTop;return}
  if(b.id==='moreResults'){d.limit+=50;renderList();return}
  if(b.dataset.fav!=null){
   const row=rows[+b.dataset.fav];
   if(markOutput(row,!row.pinned))renderList();
  }else if(b.dataset.pick!=null){
   const row=rows[+b.dataset.pick];
   if(!chosen.delete(row))chosen.add(row);
   b.ariaPressed=String(chosen.has(row));status();
  }
 };
 async function paths(){
  const selected=[...chosen],all=new Set();
  for(const r of selected){
   if(!active()||!select||!chosen.has(r))return;
   if(r.key.startsWith('relative:')){
    try{
     const meta=await rpc('output',{cwd:p.cwd,path:r.file.path});
     if(!meta.path)throw Error();
     all.add(meta.path);
    }catch{if(active())toast('无法核对 '+r.name+' 的位置，请单独查看路径');return}
   }else all.add(r.full);
  }
  if(active()&&select&&selected.length===chosen.size&&selected.every(r=>chosen.has(r)))return [...all].join('\n');
 }
 $('#copyFiles').onclick=async()=>{const text=await paths();if(text&&copyLocalText(text))toast('路径已复制')};
 $('#citeFiles').onclick=async()=>{
  const button=$('#citeFiles');button.disabled=true;
  const text=await paths();button.disabled=false;if(!text)return;
  if(!active()||chat!==current()||chat?.pending||state.hub||state.browse)return toast('请先打开目标对话');
  appendText(text);
 };
 renderList();sheet.scrollTop=d.top;
 box.querySelector('[aria-pressed=true][data-type]')?.scrollIntoView({block:'nearest',inline:'nearest'});
}
function copyLocalText(value){
 if(value.length>160000){toast('文字较多，请分批复制');return false}
 Messages.copy(value);return true;
}
function outputExtras(p,file){
 const row=outputEntries(p).find(r=>r.records.includes(file));
 const root=$('#outputExtras');if(!root||!row)return;
 const source=outputSource(p,row,current())||outputSource(p,row);
 const folder=projectFolder(p,row.full);
 const paint=()=>{
  root.innerHTML='<button class="favourite" aria-pressed="'+!!row.pinned+'">'+icon('star')+(row.pinned?'已收藏':'收藏')+'</button>'+
   (source?'<button data-origin>'+icon('chat')+'来源对话</button>':'')+
   (folder!=null?'<button data-folder>'+icon('folder')+'所在目录</button>':'');
  root.querySelector('.favourite').onclick=()=>{if(markOutput(row,!row.pinned))paint()};
  if(source)root.querySelector('[data-origin]').onclick=()=>{
   const c=linked(p,source.remote);if(proj()===p&&c)jumpToTurn(p,c,source.turn);
  };
  if(folder!=null)root.querySelector('[data-folder]').onclick=()=>browseFiles(p,folder);
 };
 paint();
}
