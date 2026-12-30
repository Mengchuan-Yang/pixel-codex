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
 const original=input.value,start=input.selectionStart,end=input.selectionEnd,direction=input.selectionDirection;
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
  $('#draftInfo').textContent=textLength(field.value)+' 字 · '+(written?'已保存':'未保存');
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
  else if(mirrored())input.setSelectionRange(field.selectionStart,field.selectionEnd,field.selectionDirection);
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
 $('#finishDraft').onclick=()=>closePanel();
 addEditingKeys(field,box.querySelector('.indexActions'));
 info();field.focus({preventScroll:true});field.setSelectionRange(start,end,direction);
}

// Count code points without allocating a character array on every keystroke.
function textLength(text){
 let n=text.length;
 for(let i=0;i<text.length;i++){
  const high=text.charCodeAt(i);
  if(high<0xd800||high>0xdbff)continue;
  const low=text.charCodeAt(i+1);
  if(low>=0xdc00&&low<=0xdfff){i++;n--}
 }
 return n;
}

// Keep the original field, form, input listeners, maxlength and native undo
// stack in place. Returning from full screen never invokes a form action.
let editingField=null;
function attachEditors(title){
 for(const field of sheet.querySelectorAll?.('textarea:not(#largeDraft)')||[]){
  const label=field.getAttribute('aria-label')||({commitMessage:'提交说明',correction:'记忆修订',jobText:'计划内容'})[field.id]||title;
  field.setAttribute('aria-label',label);
  const launch=document.createElement('button');
  launch.type='button';launch.className='fieldLaunch';
  launch.innerHTML=icon('expand')+'全屏编辑';
  launch.onclick=()=>expandField(field,launch,label);
  field.before(launch);
 }
}
function expandField(field,launch,label){
 if(editingField||!field.isConnected||field.disabled||field.readOnly||!body.classList.contains('modal'))return;
 const toolbar=document.createElement('div');
 toolbar.className='fieldTools';
 toolbar.innerHTML='<strong class="cut"></strong><span></span>'+
  '<button type="button" aria-label="复制全文">复制</button>'+
  '<button type="button" class="fieldDone">完成</button>';
 toolbar.firstChild.textContent=label;
 const count=toolbar.querySelector('span');
 const update=()=>{count.textContent=field.maxLength>=0?field.value.length+' / '+field.maxLength:textLength(field.value)+' 字'};
 const [copy,done]=toolbar.querySelectorAll('button');
 copy.onclick=()=>{if(copyLocalText(field.value))toast('已复制')};
 done.onclick=collapseField;
 const parents=[];
 for(let node=field.parentElement;node!==sheet;node=node.parentElement)parents.push(node);
 editingField={field,launch,toolbar,parents,top:sheet.scrollTop,update};
 releaseSheet(true);
 sheet.prepend(toolbar);
 const keys=addEditingKeys(field,toolbar);editingField.keys=keys;
 for(const node of parents)node.classList.add('fieldParent');
 field.classList.add('fieldText');sheet.classList.add('fieldFull');
 field.addEventListener('input',update);update();
 field.focus({preventScroll:true});
}
function collapseField(){
 if(!editingField)return;
 const {field,launch,toolbar,parents,top,update,keys}=editingField;
 editingField=null;
 field.removeEventListener('input',update);
 field.blur();keys.remove();toolbar.remove();sheet.classList.remove('fieldFull');field.classList.remove('fieldText');
 for(const node of parents)node.classList.remove('fieldParent');
 sheet.scrollTop=top;
 if(launch.isConnected)launch.focus({preventScroll:true});
}

function addEditingKeys(field,bar){
 const toggle=document.createElement('button'),keys=document.createElement('div');
 toggle.type='button';toggle.className='showKeys';
 toggle.setAttribute('aria-label','编辑快捷键');toggle.setAttribute('aria-expanded','false');
 toggle.innerHTML='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true"><rect x="1.5" y="5" width="21" height="14" rx="3"/><path d="M5 9h2m2 0h2m2 0h2m2 0h2M5 12h2m2 0h2m2 0h2m2 0h2M7 15h10"/></svg>';
 keys.className='editKeys';keys.hidden=true;keys.setAttribute('role','group');keys.setAttribute('aria-label','编辑快捷键');
 const buttons=[['shift','Shift','扩展选区'],['left','←','向左'],['right','→','向右'],['up','↑','向上'],['down','↓','向下'],['tab','Tab','插入制表符'],['home','Home','行首'],['end','End','行尾']];
 keys.innerHTML=buttons.map(([key,text,label])=>'<button type="button" data-key="'+key+'" aria-label="'+label+'">'+text+'</button>').join('');
 const shift=keys.firstElementChild;
 const select=on=>shift.setAttribute('aria-pressed',String(on));
 select(false);
 bar.insertBefore(toggle,bar.lastElementChild);
 if(bar.classList.contains('fieldTools'))bar.after(keys);
 else bar.before(keys);
 for(const node of [toggle,keys])node.onmousedown=e=>e.preventDefault();
 toggle.onclick=()=>{
  keys.hidden=!keys.hidden;select(false);toggle.setAttribute('aria-expanded',String(!keys.hidden));
  field.focus({preventScroll:true});
 };
 keys.onclick=e=>{
  const key=e.target.closest('button')?.dataset.key;
  if(!key||field.disabled||field.readOnly)return;
  field.focus({preventScroll:true});
  const selecting=shift.getAttribute('aria-pressed')==='true';
  if(key==='shift'){select(!selecting);return}
  if(key==='tab'){
   if(field.maxLength>=0&&field.value.length>=field.maxLength&&field.selectionStart===field.selectionEnd)return;
   // Use the browser editing command to preserve composition, input and undo.
   if(!document.execCommand('insertText',false,'\t')){
    field.setRangeText('\t',field.selectionStart,field.selectionEnd,'end');
    field.dispatchEvent(new Event('input',{bubbles:true}));
   }
  }else window.PixelDevice?.moveCaret(key,selecting);
 };
 return keys;
}

// At most one undo of a bulk deletion, held only in the live composer.
// Clearing a field after send, enqueue or a programmatic edit never arms it.
let erasedDraft=null,eraseTimer=0;
function forgetErasure(){
 if(!erasedDraft)return;
 clearTimeout(eraseTimer);eraseTimer=0;erasedDraft=null;
 $('#undoClear').hidden=true;
}
function recordErasure(e,owner,previous){
 forgetErasure();
 if(input.value||!previous||previous.length<2||!previous.trim()||
    !e?.inputType?.startsWith('delete')||e.isComposing||owner.pending||owner.sending)return;
 erasedDraft={owner,text:previous,until:performance.now()+15000};
 $('#undoClear').hidden=false;
 eraseTimer=setTimeout(forgetErasure,15000);
}
function undoErasure(){
 const saved=erasedDraft;
 forgetErasure();
 const c=current();
 if(!saved||saved.owner!==(c||proj())||performance.now()>=saved.until||
    input.value||(c?c.draft:proj().homeDraft)||c?.sending||c?.pending||document.hidden)return;
 input.value=saved.text;
 input.oninput();
 input.focus({preventScroll:true});
 input.setSelectionRange(input.value.length,input.value.length);
}
document.addEventListener('visibilitychange',()=>{if(document.hidden)forgetErasure()});
