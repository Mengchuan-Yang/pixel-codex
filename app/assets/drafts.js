'use strict';
function draftRows(projects,project,filter='all',query=''){
 const q=query.trim().toLowerCase(),rows=[];
 for(const p of projects){
  if(filter==='project'&&p!==project)continue;
  for(const c of [null,...p.chats]){
   if(c&&filter==='home')continue;
   const owner=c||p,text=(c?c.draft:p.homeDraft)||'',files=owner.files||[];
   if((!text.trim()&&!files.length)||(filter==='files'&&!files.length))continue;
   const name=c?.title||'项目首页';
   if(q&&![name,p.name,text,...files.map(f=>f.name)].some(t=>t?.toLowerCase().includes(q)))continue;
   rows.push({p,c,name,text,files,updated:owner.draftTouched||0});
  }
 }
 return rows.sort((a,b)=>b.updated-a.updated);
}
function openDraft(p,c){
 if(!state.projects.includes(p)||c&&!p.chats.includes(c))return toast('对话已更新，请重新打开草稿箱');
 state.pid=state.projects.indexOf(p);
 go(c?.id??null);
}
function draftDesk(){
 const p=proj();
 panel('草稿箱','<section class="draftView"><div class="findHead">'+
  '<input id="draftSearch" type="search" placeholder="搜索草稿、附件或对话名" aria-label="搜索草稿" autocomplete="off" maxlength="120">'+
  '<div class="filters">'+[['all','全部'],['project','本项目'],['files','含附件'],['home','项目首页']].map(([id,label])=>
   '<button data-drafts="'+id+'">'+label+'</button>').join('')+'</div></div>'+
  '<p id="draftCount" role="status"></p><div id="draftList"></div></section>');
 const box=$('.draftView'),list=$('#draftList'),field=$('#draftSearch');
 let filter='all',rows=[],limit=45;
 function show(reset=true){
  if(reset){limit=45;sheet.scrollTop=0}
  const q=field.value.trim();
  rows=draftRows(state.projects,p,filter,q);
  for(const b of box.querySelectorAll('[data-drafts]'))b.ariaPressed=String(b.dataset.drafts===filter);
  $('#draftCount').textContent=rows.length?rows.length+' 份 · 点按回到原处继续编辑':'';
  list.innerHTML=rows.slice(0,limit).map((row,i)=>{
   const {p,c,text,files,name,updated}=row;
   const at=updated?new Date(updated).toLocaleString('zh-CN',{month:'numeric',day:'numeric',hour:'2-digit',minute:'2-digit'}):'';
   const matched=files.find(f=>f.name?.toLowerCase().includes(q.toLowerCase()));
   return '<button class="indexRow" data-draft="'+i+'"><span><span class="draftLabel">'+
    '<span class="cut">'+esc(p.name)+(c?.archived?' · 已归档':'')+(c?.pending?' · 正在确认':'')+'</span><time>'+esc(at)+'</time></span>'+
    '<strong>'+highlight(name,q)+'</strong><small>'+highlight(excerpt(text,q),q)+'</small>'+
    (files.length?'<span class="draftAttachment">'+icon('file')+'<span class="cut">'+files.length+' 个附件 · '+highlight((matched||files[0]).name||'未命名文件',q)+'</span></span>':'')+
    '</span>'+icon('chev')+'</button>';
  }).join('')+(rows.length>limit?'<button id="moreDrafts" class="row">显示更多草稿</button>':'')+
   (rows.length?'':'<p class="emptyList">'+(q||filter!=='all'?'没有匹配的草稿':'暂时没有草稿。输入未发送的文字或添加附件后，可以在这里找回。')+'</p>');
 }
 for(const b of box.querySelectorAll('[data-drafts]'))b.onclick=()=>{filter=b.dataset.drafts;show()};
 field.oninput=()=>show();
 list.onclick=e=>{
  if(e.target.closest('#moreDrafts')){limit+=45;show(false);return}
  const b=e.target.closest('[data-draft]');if(!b)return;
  const row=rows[+b.dataset.draft];openDraft(row.p,row.c);
 };
 show();
}
function draftEditor(){
 const c=current(),p=proj(),owner=c||p;
 if(state.browse||state.hub)return;
 if(c?.pending)return toast('发送状态确认后再编辑');
 const original=input.value,start=input.selectionStart,end=input.selectionEnd;
 panel('编辑草稿','<section class="desk draftEditor">'+
  '<div class="draftLabel"><span class="cut"></span><span id="draftInfo" role="status"></span></div>'+
  '<div id="draftWarning" hidden><span role="status"></span><button id="leaveUnsaved"></button></div>'+
  '<textarea id="largeDraft" autocomplete="off" aria-label="编辑草稿" placeholder="输入内容，完成后回到对话"></textarea>'+
  '<div class="indexActions"><button id="restoreDraft">还原</button><button id="copyDraft">复制</button>'+
  '<button id="finishDraft" class="primary">完成</button></div></section>');
 const box=$('.draftEditor'),field=$('#largeDraft'),undo=$('#restoreDraft');
 $('.draftEditor .cut').textContent=c?.title||p.name;
 const warning=$('#draftWarning'),leave=$('#leaveUnsaved');
 const mirrored=()=>p===proj()&&c===current()&&owner===attachmentOwner()&&field.value===input.value;
 let last=original,alternative=original,reverted=false,written=true,confirmed=false;
 const info=()=>{
  confirmed=false;warning.hidden=written;
  if(!written){
   warning.querySelector('span').textContent=mirrored()?'暂时无法保存。退出应用可能丢失文字，建议先复制。':'原草稿已变化。请先复制要保留的文字。';
   leave.textContent=mirrored()?'仅留在输入框':'放弃这次修改';
  }
  undo.textContent=reverted?'重做':'还原';
  undo.disabled=field.value===alternative;
  $('#copyDraft').disabled=!field.value;
  $('#draftInfo').textContent=Array.from(field.value).length+' 字 · '+(written?'已保存':'未保存');
 };
 const update=()=>{
  if(c!==current()||p!==proj()||owner!==attachmentOwner()||input.value!==last){
   written=false;info();toast('原草稿已变化，请复制保留当前文字');return;
  }
  last=input.value=field.value;
  written=!!input.oninput();info();
 };
 field.addEventListener("blur",flushEdit);
 field.value=original;
 field.oninput=()=>{
  if(reverted){alternative=original;reverted=false}
  update();
 };
 box.guard=()=>{
  if(!written&&mirrored()){written=save();info()}
  if(!written)toast('草稿尚未保存，请先复制文字');
  return !written;
 };
 leave.onclick=()=>{
  if(written)return;
  if(!mirrored()&&!confirmed){
   confirmed=true;leave.textContent='确认放弃';return;
  }
  const retained=mirrored();
  box.guard=null;
  closePanel();
  toast(retained?'文字留在输入框中，尚未保存':'已保留原草稿');
 };
 undo.onclick=()=>{
  const before=field.value;field.value=alternative;alternative=before;
  reverted=!reverted;update();
 };
 $('#copyDraft').onclick=()=>{if(copyLocalText(field.value))toast('草稿已复制')};
 $('#finishDraft').onclick=()=>{
  const a=field.selectionStart,b=field.selectionEnd;
  if(!closePanel()||body.classList.contains('modal'))return;
  input.setSelectionRange(a,b);
 };
 info();field.focus({preventScroll:true});field.setSelectionRange(start,end);
}
