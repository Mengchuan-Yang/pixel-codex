'use strict';
const $=s=>document.querySelector(s), body=document.body, input=$('#input'),
  sc=$('#scroll'), sheet=$('#sheet'), aside=$('aside'), pull=$('#pull');
let flow=$('#flow');
const paths={
 recent:'M3 10a9 9 0 1 1 1.7 7.3M3 4v6h6M12 7v5l3 2',
 terminal:'M5 4H19Q22 4 22 7V17Q22 20 19 20H5Q2 20 2 17V7Q2 4 5 4ZM6.5 9l3 3-3 3M12 15h5',
 info:'M12 3a9 9 0 1 0 .01 0M12 16v-4M12 8h.01',
 notice:'M5 10a7 7 0 0 1 14 0c0 5 1 5 2 7H3c1-2 2-2 2-7ZM10 20a3 3 0 0 0 4 0',
 collapse:'M4 9h5V4M9 9 3 3M20 15h-5v5M15 15l6 6',
 expand:'M14 4h6v6M20 4l-7 7M10 20H4v-6M4 20l7-7',
 star:'M12 3l2.8 5.7 6.3.9-4.5 4.5 1 6.3-5.6-3-5.6 3 1-6.3-4.5-4.5 6.3-.9Z',
 outline:'M9 5.5h12M9 12h12M9 18.5h8M3 5.5h.5M3 12h.5M3 18.5h.5',
 close:'M6 6l12 12M6 18 18 6',
 spark:'M10 3c0 6 3 9 8 9-5 0-8 3-8 9 0-6-3-9-8-9 5 0 8-3 8-9ZM19 2v6m-3-3h6M19 16v4m-2-2h4',
 hand:'M5 13V6a1.5 1.5 0 0 1 3 0v5-7a1.5 1.5 0 0 1 3 0v6-7a1.5 1.5 0 0 1 3 0v7-5a1.5 1.5 0 0 1 3 0v8-2a1.5 1.5 0 0 1 3 0v4a7 7 0 0 1-7 7h-1a7 7 0 0 1-7-7ZM17 12c-3 0-5 2-5 5',
 autoCheck:'M12 2 4 6v6a10 10 0 0 0 8 10 10 10 0 0 0 8-10V6ZM8.7 12.2l2.3 2.3 4.6-5.4',
 readLock:'M12 2 4 6v6a10 10 0 0 0 8 10 10 10 0 0 0 8-10V6ZM9 11h6v5H9ZM10.5 11V9a1.5 1.5 0 0 1 3 0v2',
 warning:'M10.55 3.9a1.7 1.7 0 0 1 2.9 0l8.4 14.5a1.7 1.7 0 0 1-1.46 2.55H3.6a1.7 1.7 0 0 1-1.46-2.55ZM12 9v4m0 4v.1',
 lock:'M5 10H19V21H5ZM8 10V7a4 4 0 0 1 8 0v3M12 14v3',
 shield:'M12 2L3.5 5.5V11Q4 18 12 22Q20 18 20.5 11V5.5ZM8 12l3 3 5-6',
 camera:'M3 8Q3 6 5 6H7L9 3H15L17 6H19Q21 6 21 8V18Q21 20 19 20H5Q3 20 3 18ZM16 13a4 4 0 1 1-8 0 4 4 0 1 1 8 0',
 photos:'M8 7l4-1 3 1 2 12-12 2L3 9Z M9 6l1-4 12 2-2 12-3-1M5 17l4-5 7 5M12 10l.2 0',
 file:'M6 3H14L20 9V19Q20 21 18 21H6Q4 21 4 19V5Q4 3 6 3ZM14 3V8Q14 9 16 9H20',
 plan:'M3 6l2 2 4-5M13 6h8M9 16a3 3 0 1 1-6 0 3 3 0 1 1 6 0M13 16h8',
 plug:'M18 19A9 9 0 1 1 21 10Q22 17 16 15M7 12l5 5 5-5-5-5zM8 8L6 6M11 6L9 4',
 user:'M16 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21v-1q0-5 8-5t8 5v1',
 back:'M20 12H4M11 5l-7 7 7 7',
 dots:'M12 5h.01M12 12h.01M12 19h.01',
 laptop:'M4 16V6Q4 5 5 5H19Q20 5 20 6V16M2 16H22V18Q22 19 21 19H3Q2 19 2 18Z',
 menu:'M4 8.5h16M4 16.5h10',plus:'M4 12h16M12 4v16',
 wave:'M5 10v4M10 4v16M15 7v10M20 10v4',
 home:'M2.5 11Q2.5 9 4 7.8L10 3Q12 1.3 14 3L20 7.8Q21.5 9 21.5 11V19Q21.5 21 19 21H15Q14.5 21 14.5 20V17A2.5 2.5 0 0 0 9.5 17V20Q9.5 21 9 21H5Q2.5 21 2.5 19Z',
 projects:'M7 4C9 1 13 1 15 3Q20 2.5 20 8Q24 12 20 15Q20 20 15.5 20Q12 24 8 20Q3 20 3.5 15Q0 11 4 8Q4 4 7 4ZM7 11Q8 9 10 10M13 9Q14.5 7 16 9',
 more:'M4 7a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 4 7M14 7a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 14 7M4 17a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 4 17M14 17a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 14 17',
 search:'M18 11a7.5 7.5 0 1 1-15 0A7.5 7.5 0 1 1 18 11M16 16l5 5',
 settings:'M9 4Q9.5 2 11 2H13Q15 2 15 4L17 5.5Q20 5 21 8L20 11V13L21 16Q20 19 17 18.5L15 20Q15 22 13 22H11Q9 22 9 20L7 18.5Q4 19 3 16L4 13V11L3 8Q4 5 7 5.5ZM15.5 12a3.5 3.5 0 1 0-7 0A3.5 3.5 0 1 0 15.5 12',
 edit:'M11 4H7Q4 4 4 7V17Q4 20 7 20H17Q20 20 20 17V13M10 11L17.5 3.5Q19 2 20.5 3.5Q22 5 20.5 6.5L13 14L9 15Z',
 newFolder:'M3 6a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2ZM9 13.5h6m-3-3v6',
 folder:'M3 7Q3 5 5 5H9L11 7H19Q21 7 21 9V18Q21 20 19 20H5Q3 20 3 18Z',
 up:'M12 20V4M5 11L12 4L19 11',down:'M12 4V20M5 13L12 20L19 13',chev:'M6 9L12 15L18 9',
 check:'M4 13l5 5L20 6',code:'M7 8l-4 4 4 4M17 8l4 4-4 4M14 4l-4 16',
 chat:'M6 19l-3 2 .8-6Q0 3 12 3Q21 3 21 11Q21 21 6 19Z',
 pin:'M15 3l6 6-4 1-3 4v4L6 10h4l4-3ZM10 14l-7 7',
 palette:'M12 2A10 10 0 1 0 12 22Q15 22 14 19Q12 15 17 15Q22 15 22 11Q22 3 12 2M7 11h.1M10 7h.1M15 7h.1M18 10h.1',
};
const icon=k=>k?'<svg viewBox="0 0 24 24" fill="'+(k==='home'?'currentColor':'none')+'" stroke="currentColor" stroke-width="'+(k==='home'?0:1.95)+'" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="'+paths[k]+'"/></svg>':'';
const esc=s=>String(s).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const btn=(a,k,t='',cl='row')=>'<button class="'+cl+'" data-a="'+a+'">'+icon(k)+t+'</button>';
const cut=t=>'<span class="cut">'+esc(t)+'</span>';
const key='pixel-codex-1';
let state;
function readState(){
 const android=window.PixelDevice?.readState?.();
 return android??localStorage.getItem(key);
}
try{state=JSON.parse(readState())}catch{}
if(!state)state={skin:'codex',pid:0,tid:null,projects:[
 {name:'Pixel Codex',cwd:'~/pixel-codex',chats:[]},
 {name:'Pixel Agent',cwd:'~/pixel-agent',chats:[],collapsed:true}
]};
// The new appearance is the default on first launch of v3. Preserve
// deliberately selected Pixel/Ink styles and all subsequent choices.
if(!state.appearanceV3){
 if(!state.skin||state.skin==='codex')state.skin='glass';
 state.appearanceV3=true;
}
for(const p of state.projects)for(const c of p.chats)c.messages=[];
const proj=()=>state.projects[state.pid], current=()=>state.browse||state.hub?undefined:proj().chats.find(t=>t.id===state.tid);
let timer,drag;
state.mode??='system';
proj().homeDraft??=state.homeDraft||'';
delete state.homeDraft;
let night=window.PixelDevice?.night?.()??window.matchMedia?.('(prefers-color-scheme: dark)').matches??true;
function systemMode(value){night=value;theme()}
function modeLabel(){return (state.mode==='system'?'系统当前为':'已固定为')+(body.dataset.mode==='dark'?'深色':'浅色')}
window.matchMedia?.('(prefers-color-scheme: dark)').addEventListener('change',e=>{if(!window.PixelDevice)systemMode(e.matches)});
function toast(message){clearTimeout(timer);$('#toast').textContent=message;$('#toast').className='show';timer=setTimeout(()=>$('#toast').className='',2000)}
// A text delta cannot represent a changed attachment set or tool selection.
const draftOptions=owner=>JSON.stringify([owner.files,owner.plan,owner.plugin]);
let savedOwner=null,savedPath='',savedProject=-1,savedOptions='',pendingEdit=false;
function save(){
 savedOwner=null;
 try{
  const snapshot=JSON.stringify(state,(k,v)=>volatileKeys.has(k)?undefined:v);
  if(window.PixelDevice?.saveState){
   if(!window.PixelDevice.saveState(snapshot))throw Error('write failed');
   savedOwner=attachmentOwner();savedOptions=draftOptions(savedOwner);savedPath=proj().cwd;savedProject=state.pid;pendingEdit=false;
   if(localStorage.getItem(key)!==null)localStorage.removeItem(key);
  }else localStorage.setItem(key,snapshot);
  return true;
 }catch{toast('本地空间不足，请备份草稿');return false}
}
function persistEdit(owner){
 if(owner===savedOwner&&proj().cwd===savedPath&&state.pid===savedProject&&savedOptions===draftOptions(owner)&&window.PixelDevice?.saveDraft){
  try{
   const patch=JSON.stringify({project:state.pid,cwd:proj().cwd,chat:String(current()?.id??''),text:input.value,time:owner.draftTouched});
   if(window.PixelDevice.saveDraft(patch)){pendingEdit=true;return true}
  }catch{}
 }
 return save();
}
function flushEdit(){if(pendingEdit)save()}
input.addEventListener('blur',flushEdit);
document.addEventListener('visibilitychange',()=>{if(document.hidden)flushEdit()});
function insets(t,b,ime,tl=0,tr=0,br=0,bl=0,mask=0){
 let end=atEnd();body.style.setProperty('--top',t+'px');body.style.setProperty('--bot',b+'px');body.classList.toggle('ime',ime);
 fitScreenCorners(tl,tr,br,bl,mask);
 updateWindowSpace();
 if(end)toEnd();fitMenu();
}
function updateWindowSpace(){
 const css=getComputedStyle(body);
 const height=innerHeight-parseFloat(css.getPropertyValue('--top'))-parseFloat(css.getPropertyValue('--bot'));
 body.classList.toggle('compactHeight',height<340);
 body.classList.toggle('tinyHeight',height<210);
}
function theme(){
 const dark=state.mode==='system'?night:state.mode==='dark';
 updateAppearance();
 body.dataset.skin=state.skin;body.dataset.mode=dark?'dark':'light';
 if($('#modeStatus'))$('#modeStatus').textContent=modeLabel();
 window.PixelDevice?.dark(dark);
 if(window.PixelDevice?.palette){
  const css=getComputedStyle(body),swatch=document.createElement('canvas').getContext('2d');
  const color=key=>{
   swatch.fillStyle=css.getPropertyValue('--'+key).trim();
   return parseInt(swatch.fillStyle.slice(1),16)|0xff000000;
  };
  PixelDevice.palette(dark,...['paper','soft','ink','muted','blue','on'].map(color),parseInt(css.getPropertyValue('--pill')),state.skin==='glass'&&!state.reduceGlass);
 }
}
function atEnd(){return sc.scrollHeight-sc.scrollTop-sc.clientHeight<3}
function toEnd(){sc.scrollTop=sc.scrollHeight;updateJump()}
let hasNewAnswer=false;
function markNewAnswer(on){
 if(hasNewAnswer===on)return;
 hasNewAnswer=on;
 for(const id of ['#jump','#readerEnd']){
  const button=$(id);
  button.classList.toggle('newAnswer',on);
  button.ariaLabel=on?'有新回复，回到底部':id==='#jump'?'回到底部':'阅读到底部';
 }
}
function updateJump(){
 const end=atEnd(),under=sc.scrollTop>22,reader=$('#readerEnd'),jump=$('#jump');
 if(end)markNewAnswer(false);
 const display=end||!current()||deckOpen?'none':'flex';
 if(reader.hidden!==end)reader.hidden=end;
 if(body.classList.contains("underBar")!==under)body.classList.toggle("underBar",under);
 if(jump.style.display!==display)jump.style.display=display;
}
const readingPositions=new WeakMap();
let mountedChat=null;
sc.onscroll=updateJump;
// A streaming update replaces the last turn, a thread switch replaces the whole flow.
function blockTurns(root){
 if(root.matches('.turn'))return [root];
 const blocks=root.querySelectorAll('.snippet pre,.tableScroll,.katex-display');
 return new Set(Array.from(blocks,node=>node.closest('.turn')));
}
function captureReading(root){
 const blocks=new Map(),opened=new Set();
 // Don't collapse a reply under the reader when it finishes streaming.
 const live=root.matches('.turn[data-live]')?[root]:root.querySelectorAll(':scope>.turn[data-live]');
 for(const turn of live)opened.add(turn.dataset.turn+'-long');
 for(const el of root.querySelectorAll('details[open]')){
  opened.add(el.closest('.turn').dataset.turn+'-'+el.className);
 }
 for(const turn of blockTurns(root)){
  const nodes=turn.querySelectorAll('.snippet pre,.tableScroll,.katex-display');
  nodes.forEach((node,i)=>{
   const wrapped=node.classList.contains('wrapped');
   if(node.hidden||node.scrollLeft||wrapped)blocks.set(turn.dataset.turn+':'+i,{hidden:node.hidden,left:node.scrollLeft,wrapped});
  });
 }
 return {opened,blocks};
}
function restoreReading(root,reading,resetLeft=false){
 if(!reading)return;
 for(const el of root.querySelectorAll('details')){
  const open=reading.opened.has(el.closest('.turn').dataset.turn+'-'+el.className);
  if(el.open!==open)el.open=open;
 }
 if(!reading.blocks.size&&!resetLeft)return;
 for(const turn of blockTurns(root)){
  turn.querySelectorAll('.snippet pre,.tableScroll,.katex-display').forEach((node,i)=>{
   const saved=reading.blocks.get(turn.dataset.turn+':'+i);
   if(!saved){if(resetLeft&&node.scrollLeft)node.scrollLeft=0;return}
   if(node.closest('.snippet')){
    if(saved.wrapped)setCodeWrap(node,true);
    if(saved.hidden)setCodeFold(node,true);
   }
   node.scrollLeft=saved.left;
  });
 }
}
function rememberReading(){
 if(!mountedChat?.messages?.length||!flow.querySelectorAll)return;
 readingPositions.set(mountedChat,{...readPosition(),...captureReading(flow)});
}
const autoGrow=!!window.CSS?.supports('field-sizing','content');
const controlMarkup=new WeakMap();
function drawControl(node,markup){
 if(controlMarkup.get(node)===markup)return;
 node.innerHTML=markup;controlMarkup.set(node,markup);
}
function sizeInput(){
 if(!autoGrow){
  input.style.height='24px';input.style.height=Math.min(input.scrollHeight,130)+'px';
 }
 const long=input.value?.length>65||input.value?.includes('\n');
 const expand=!state.hub&&!state.browse&&!!input.value&&(long||input.scrollHeight>input.clientHeight+1);
 const expandButton=$('#expandDraft');
 if(expandButton.hidden===expand)expandButton.hidden=!expand;
 $('#composer').classList.toggle('longDraft',expand);
 const busy=current()?.running,yes=!!input.value.trim(),send=$('#send');
 const action=busy?'stop':'send';
 if(send.classList.contains('active')!==(yes||!!busy))send.classList.toggle('active',yes||!!busy);
 if(send.dataset.a!==action||!send.firstElementChild){
  send.dataset.a=action;
  send.innerHTML=busy?'<i class="stopGlyph"></i>':icon('up');
  send.ariaLabel=busy?'停止任务':'发送';
 }
 const disabled=!!current()?.sending||(!busy&&!yes);
 if(send.disabled!==disabled)send.disabled=disabled;
}
input.oninput=e=>{
 const c=current(),end=c&&atEnd();
 recordErasure(e,c||proj(),c?c.draft:proj().homeDraft);
 if(c)c.draft=input.value;else proj().homeDraft=input.value;
 (c||proj()).draftTouched=Date.now();
 sizeInput();
 if(end)toEnd();
 feedback(0);return persistEdit(c||proj());
};
$('#expandDraft').innerHTML=icon('expand');
$('#undoClear').onpointerdown=e=>e.preventDefault();
$('#undoClear').onclick=undoErasure;
$('#leaveReading').innerHTML=icon('collapse');$('#readerEnd').innerHTML=icon('down');
$('header button').innerHTML=icon('menu');$('#threadMore').innerHTML=icon('dots');$('#threadDirectory').innerHTML=icon('outline');$('#threadCLI').innerHTML=icon('terminal');
initTools();
$('#composer button').innerHTML=icon('plus');$('#jump').innerHTML=icon('down');$('#pull i').innerHTML=icon('up');
// Chats are prepended at creation. The sidebar builds its own pinned view.
// Reading a thread or updating its draft never reorders the timeline.
function hasContent(c){return !!(c&&(c.remote||c.pendingName||c.messages.length||c.files?.length||c.draft.trim()||c.plan||c.plugin))}
function previousChat(){
 const list=proj().chats;
 for(let i=list.indexOf(current())+1;i<list.length;i++)if(!list[i].archived&&hasContent(list[i]))return list[i];
 return null;
}
function welcome(home){
 const hour=new Date().getHours(),greeting=hour<6?'夜深了':hour<12?'早上好':hour<18?'下午好':'晚上好';
 const simple=home&&state.pid===0;
 const heading='<div class="welcome">'+(simple?greeting:esc(proj().name))+'<div>'+(simple?'今天想做点什么？':'想在这个项目里做什么？')+'</div></div>';
 if(!ideas.length)return '<div class="meta" role="status">正在整理本地建议…</div>';
 if(deckOpen){
  return '<div class="expandedDeck"><div class="deckHead">'+btn('deck','chev','收起推荐','foldDeck')+btn('moreIdeas','', '换一批','moreIdeas')+btn('memory','pin','推荐设置','editMemory')+'</div>'+
   ideas.map(([emoji,title,prompt,reason],i)=>'<button class="idea" data-a="idea:'+i+'" style="--n:'+i+'"><div class="ideaTitle"><span>'+emoji+'</span><strong>'+esc(title)+'</strong>'+icon('up')+'</div><div class="detail">'+esc(prompt)+'</div><div class="reason">'+esc(reason)+' · '+(input.value.trim()?'追加到草稿':'填入输入框')+'</div></button>').join('')+'</div>';
 }
 const [emoji,title,prompt]=ideas[0];
 return heading+'<div class="stack"><button data-a="deck" class="suggest" aria-label="展开三张推荐卡片" aria-expanded="false"><span class="emoji">'+emoji+'</span><div class="cut"><strong>'+esc(title)+'</strong><div class="sub">'+esc(prompt)+'</div></div>'+icon('chev')+'</button></div>';
}
function toggleDeck(){
 input.blur();reset();deckOpen=!deckOpen;
 flow.classList.toggle('spread',deckOpen);
 if(deckOpen&&refreshOnExpand){newIdeas();return}
 if(!deckOpen)refreshOnExpand=true;
 redrawIdeas();
}
function useIdea(i){
 const item=ideas[i];if(!item)return;
 const draft=input.value;
 if(!draft.endsWith(item[2]))input.value=draft+(draft.trim()?'\n':'')+item[2];
 input.oninput();if(deckOpen)toggleDeck();input.focus();
 input.setSelectionRange?.(input.value.length,input.value.length);
}
function editMemory(){
 panel('推荐设置','<p>'+esc(proj().name)+' · 本机处理，点击卡片只会填写草稿。</p><form><textarea maxlength="240" placeholder="例如：每次先检查手机上的实际效果，再列出需要调整的细节。">'+esc(proj().memory||'')+'</textarea><label class="localTopics"><input type="checkbox" id="localTopics" '+(proj().hideLocalTopics?'':'checked')+'>将 Codex 本地记忆主题用于首页推荐</label><p>只提取当前项目的主题和分类。记忆不足时参考本项目对话标题，也可在上方填写关注事项。</p><button class="primary">保存</button></form>');
 $('#sheet form').onsubmit=e=>{
  e.preventDefault();proj().memory=$('#sheet textarea').value.trim();proj().hideLocalTopics=!$('#localTopics').checked;save();closePanel();
  newIdeas();
  toast('已更新本项目的推荐设置');
 };
}
function render(animate=true){
 ++surfaceVersion;
 pendingPaint=null;forgetErasure();
 if(mountedChat!==current())markNewAnswer(false);
 endFinding();clearFound();
 rememberReading();
 if(mountedChat!==current())body.classList.remove('focusRead');
 deckOpen=false;hideMenu();syncSelection();let c=current(),home=!c,empty=home||(!c.messages.length&&!c.remote&&!c.sending);
 const parked=(state.hub||state.browse)&&parkForTabs();
 body.classList.toggle('hub',!!state.hub);
 body.classList.toggle('home',home);body.classList.toggle('browse',!!state.browse);
 navBar();
 if(state.hub)setupHub();else $('#hub').innerHTML='';
 $('#threadCLI').hidden=!c?.remote||!service?.termux;
 $('#threadDirectory').hidden=!c?.messages.length;
 input.placeholder='询问 Codex';
 $('#catalogScroll')?.releaseTitles?.();
 if(state.browse&&!state.hub)displayProjects();else $('#catalog').innerHTML='';
 drawControl($('#project'),home&&state.pid===0?'':cut(proj().name)+icon('chev'));
 input.value=home?(proj().homeDraft||''):c.draft;sizeInput();
 if(parked){
  ++ideaRequest;mountedChat=null;
  $('#jump').style.display='none';
  save();connectionLabel();return;
 }
 const reused=exchangeTimeline(empty?null:c);
 flow.className=empty?'empty':'';
 ++ideaRequest;
 if(empty&&!state.browse&&!state.hub)newIdeas();
 else if(!reused)flow.innerHTML=empty?'':transcript(c);
 if(c&&mountedChat!==c)lastVisit.set(c,++visitOrder);
 mountedChat=c;if(!reused)indexTranscript(empty?null:c);
 const reading=c&&readingPositions.get(c);
 if(!empty){
  if(!reused)typeset();
  reconnectWeb();restoreReading(flow,reading);
 }
 if(animate&&!reused){void flow.offsetWidth;flow.classList.add('enter')}
 feedback(0);
 restorePosition(c?.sending?null:reading);
 save();connectionLabel();
}
function go(id){state.hub=false;closePanel();input.blur();state.browse=false;state.tid=id;if(id!==null)proj().collapsed=false;if(current())current().dot=false;render();loadCurrent()}
function create(){
 proj().collapsed=false;let c={id:nextId(),created:Date.now()/1000,title:'新对话',draft:'',messages:[]};
 proj().chats.unshift(c);state.tid=c.id;return c;
}
function fresh(){
 let c=current();
 // Reuse an untouched draft, including when pulling twice from a prior thread.
 const blank=(proj().chats[0]?.archived||hasContent(proj().chats[0]))?null:proj().chats[0];
 if(blank&&blank!==c){go(blank.id);return}
 if(c&&!hasContent(c)){closePanel();newIdeas();return}
 go(create().id);
}
let surfaceVersion=0,deferredLaunch=false;
function editingDocument(){
 return body.classList.contains('modal')&&(sheet.classList.contains('fieldFull')||!!sheet.querySelector?.('.desk')?.guard);
}
function closePanel(){
 if(sheet.classList.contains('fieldFull')){collapseField();return true}
 releaseSheet(true);
 if(livePreview?.sheet)stopWeb();
 ++surfaceVersion;
 if(slide?.active)finishDrawer(true);
 if(!body.classList.contains('open'))return false;
 if(body.classList.contains('modal')&&sheet.querySelector?.('.desk')?.guard?.())return true;
 if(document.activeElement!==input)document.activeElement?.blur();
 endNativePanel();
 body.classList.remove('open','drawer','modal');
 if(deferredLaunch)setTimeout(()=>{
  if(!deferredLaunch||body.classList.contains('open'))return;
  deferredLaunch=false;offerShare();
  if(!body.classList.contains('open'))openDispatch();
 },300);
 return true;
}
function panel(title,html,reuseDirectory=false){
 if(body.classList.contains('open')||title!=='更多')endNativePanel();
 if(sheet.classList.contains('fieldFull'))collapseField();
 releaseSheet(true);
 if(livePreview?.sheet)stopWeb();
 ++surfaceVersion;
 hideMenu();
 $('#query').blur();input.blur();body.classList.remove('drawer');body.classList.add('open','modal');
 delete sheet.dataset.outputPath;delete sheet.dataset.fromResults;
 // The directory owns a fixed shell and rebinds its handlers on each visit.
 if(reuseDirectory&&sheet.querySelector('.directory'))return;
 sheet.innerHTML='<div class="sheetHead"><h3 id="sheetTitle">'+esc(title)+'</h3>'+
  '<button class="sheetClose" data-a="dismiss" aria-label="关闭面板">'+icon('close')+'</button></div>'+html;
 if(html.includes('<textarea'))attachEditors(title);
 if(!reuseDirectory)sheet.scrollTop=0;
 if(title==='更多')mountNativePanel();
}
// Resolve a long press against the pressed row even when another chat is open.
let chatHold,swallowChatClick=false;
function cancelChatHold(){
 if(chatHold)clearTimeout(chatHold.timer);
 chatHold=null;
}
document.addEventListener('pointerdown',e=>{
 cancelChatHold();swallowChatClick=false;
 const row=e.target.closest('.chatLine .leaf,nav [data-a=home]');
 if(!row||!e.isPrimary||e.button!==0)return;
 const home=row.dataset.a==='home',version=surfaceVersion;
 const [,pid,id]=row.dataset.a.split(':'),p=state.projects[+pid],c=p?.chats.find(v=>v.id===+id);
 if(!home&&!c)return;
 chatHold={x:e.clientX,y:e.clientY,timer:setTimeout(()=>{
  chatHold=null;
  if(!row.isConnected||slide?.active||surfaceVersion!==version||document.hidden)return;
  swallowChatClick=true;cancelSlide();
  if(state.haptic!==false)window.PixelDevice?.tick?.();
  if(home)recentChats();else titleOptions(p,c);
 },500)};
},true);
document.addEventListener('pointermove',e=>{
 if(chatHold&&Math.hypot(chatHold.x-e.clientX,chatHold.y-e.clientY)>8)cancelChatHold();
},true);
for(const type of ['pointerup','pointercancel','scroll'])document.addEventListener(type,cancelChatHold,true);
window.addEventListener('blur',cancelChatHold);
document.addEventListener('contextmenu',e=>{if(e.target.closest('.chatLine .leaf,nav [data-a=home]'))e.preventDefault()});
document.addEventListener('click',e=>{
 if(swallowChatClick&&e.detail){e.preventDefault();e.stopImmediatePropagation();swallowChatClick=false}
},true);
// Re-measure only visible rows. The label moves inside a fixed viewport,
// leaving the pin, unread dot and menu at their normal hit targets.
function observeTitles(root){
 if(!root||!window.IntersectionObserver||!window.ResizeObserver)return;
 root.releaseTitles?.();
 const size=new ResizeObserver(entries=>{
  // Measure together so an overflowing title cannot force a layout
  // for every subsequent title in the same observer delivery.
  const measured=entries.map(({target:box,contentRect})=>({
   box,width:contentRect.width,overflow:Math.ceil(box.firstElementChild.getBoundingClientRect().width-contentRect.width)
  }));
  for(const {box,width,overflow} of measured){
   if(overflow<=0||!width){box.classList.remove('rolling');continue}
   const seconds=2.4+Math.max(1.1,overflow/38);
   box.style.setProperty('--travel',-overflow+'px');
   box.style.setProperty('--duration',seconds+'s');
   box.style.setProperty('--hold',(120/seconds)+'%');
   box.classList.add('rolling');
  }
 });
 const visible=new IntersectionObserver(entries=>{
  for(const {target:box,isIntersecting} of entries){
   if(isIntersecting)size.observe(box);
   else{size.unobserve(box);box.classList.remove('rolling')}
  }
 },{root,threshold:0.01});
 root.querySelectorAll('.titleWindow').forEach(box=>visible.observe(box));
 root.releaseTitles=()=>{visible.disconnect();size.disconnect()};
}
function chatRows(list,pid=state.pid){
 return list.map(c=>{
  const sel=pid===state.pid&&state.tid===c.id;
  const title=c.renaming?'AI 总结中…':c.titlePending?'AI 命名中…':c.title;
  const label=c.running?'执行中 · '+title:c.draft?'草稿 · '+(c.remote||c.pendingName?title:c.draft):title;
  return '<div class="chatLine">'+btn('thread:'+pid+':'+c.id,'','<span class="cut titleWindow"><span>'+esc(label)+'</span></span>'+(c.pin?icon('pin'):'')+
    (c.dot?'<span aria-label="未读" class="dot"></span>':''),'row leaf'+(sel?' selected':''))+
    '<button class="nameEdit" aria-label="重命名对话" data-a="editChat:'+pid+':'+c.id+'">'+icon('dots')+'</button></div>';
 }).join('');
}
function tree(){
 return state.projects.map((p,i)=>{
  const ordered=[...p.chats.filter(t=>t.pin),...p.chats.filter(t=>!t.pin)].filter(t=>!t.archived);
  const expanded=!p.collapsed;
  const selected=state.pid===i;
  const limit=7, more=ordered.length>limit;
  let subset=p.showAll?ordered:ordered.slice(0,limit);
  const active=selected&&ordered.find(t=>t.id===state.tid);
  if(active&&!subset.includes(active))subset[limit-1]=active;
  const children=expanded?chatRows(subset,i)+(more?btn('limit:'+i,'',p.showAll?'收起部分对话':'显示其余 '+(ordered.length-limit)+' 条对话','row extra'):'')+(p.cursor?btn('older:'+i,'','加载更早的对话','row extra'):'')+(p.failure?btn('retry:'+i,'',cut(p.failure+' · 重试'),'row extra'):''):'';
  return '<section class="branch'+(selected?' here':'')+'">'+
   '<div class="branchHead"><button class="fold" aria-expanded="'+expanded+'" data-a="fold:'+i+'">'+icon('folder')+cut(p.name)+icon('chev')+'</button>'+
   '<button class="nameEdit'+(queueFor(p).report?.running?' batchActive':'')+'" data-a="projectMenu:'+i+'" aria-label="项目选项">'+(queueFor(p).report?.running?icon('spark'):icon('dots'))+'</button>'+
   '<button class="compose" data-a="compose:'+i+'" aria-label="在 '+esc(p.name)+' 新建对话">'+icon('edit')+'</button></div>'+
   children+'</section>';
 }).join('');
}
function treeHeading(){
 return '<div class="treeHead"><h4>项目</h4><button aria-label="新建项目" data-a="make">'+icon('plus')+'</button></div>';
}
function drawer(){
 if(nativePanel&&!nativePanel.side)endNativePanel();
 ++surfaceVersion;
 hideMenu();
 $('#query').blur();input.blur();body.classList.remove('modal');body.classList.add('open','drawer');
 $('#list')?.releaseTitles?.();
 aside.innerHTML='<div id="list">'+btn('home','home','首页','row top'+(!state.hub&&!state.browse&&!current()?' selected':''))+
 btn('projects','projects','项目','row top'+(state.browse&&!state.hub?' selected':''))+btn('hub','more','更多','row top'+(state.hub?' selected':''))+
 btn('draftDesk','edit','草稿箱'+'<span class="prefValue">'+(draftRows(state.projects,proj()).length||'')+'</span>','row top')+
 '<hr>'+btn('make','plus','新建项目','row make')+'<div id="sideTree">'+tree()+'</div></div>'+
 '<div id="dock"><div class="shortcuts">'+btn('new','edit','新对话','primary')+btn('search','search','搜索','tools')+'</div>'+
 '<div class="identity">'+btn('account','',profileSide(),'profile')+
 btn('preferences','settings','设置','prefs')+'</div></div>';
 const list=$('#list');
 if(slide?.active)requestAnimationFrame(()=>{
  if(list.isConnected&&body.classList.contains('drawer'))revealBranch('#list');
 });
 else revealBranch('#list');
 mountNativePanel();
}
function revealBranch(selector){
 const list=$(selector), item=$(selector+' .selected.leaf')||$(selector+' .here');
 observeTitles(list);
 if(!item?.getBoundingClientRect)return;
 const delta=item.getBoundingClientRect().top-list.getBoundingClientRect().top;
 if(delta>list.clientHeight-65)list.scrollTop+=delta-list.clientHeight*.44;
}
function refreshTrees(){
 if(state.browse&&!state.hub){$('#fullTree').innerHTML=tree();observeTitles($('#catalogScroll'))}
 if(body.classList.contains('drawer')){$('#sideTree').innerHTML=tree();observeTitles($('#list'))}
}
function projects(){
 state.hub=false;closePanel();input.blur();state.browse=true;render(false);
}
function displayProjects(){
 $('#catalog').innerHTML='<div class="bar"><button class="circle" data-a="back" aria-label="返回">'+icon('back')+'</button>'+
 '<div class="tools"><button data-a="recentChats" aria-label="最近对话">'+icon('recent')+'</button><button data-a="search" aria-label="搜索">'+icon('search')+'</button><button data-a="more" aria-label="更多">'+icon('dots')+'</button></div></div>'+
 '<div class="sources">'+btn('scope:all','', '全部',state.scope==='all'?'chosen':'')+
 btn('scope:local','laptop','Pixel 9 Pro XL',state.scope!=='all'?'chosen':'')+'</div>'+
 '<div id="catalogScroll">'+treeHeading()+'<div id="fullTree">'+tree()+'</div></div>';
 revealBranch('#catalogScroll');
}
function navigateBack(){
 if(sheet.classList.contains('fieldFull')){collapseField();return true}
 if(webBack())return true;
 if(body.classList.contains('modal')){
  if($('#savedTranscript')){turnDirectory();return true}
  if($('#backToList')){$('#backToList').click();return true}
  if($('#outputExtras')&&sheet.dataset.fromResults==='yes'){results();return true}
 }
 if(body.classList.contains('modal')&&$('#folders:not([hidden]) #folderBack')){
  $('#folderBack').click();return true;
 }
 if(hideMenu())return true;
 if(nativePanel?.active){settleNativePanel(true);return true}
 if(closePanel())return true;
 if(finding){endFinding(true);return true}
 if(body.classList.contains('focusRead')){focusReading(false);return true}
 if(returnResults?.chat&&returnResults.chat===current()){search(true);return true}
 if(deckOpen){toggleDeck();return true}
 if(state.hub){state.hub=false;$('#query').blur();render(false);loadCurrent();return true}
 if(state.browse){state.browse=false;render(false);loadCurrent();return true}
 return false;
}
const actions={
 recentChats,draftDesk,draftEditor,directory:turnDirectory,deck:toggleDeck,moreIdeas:newIdeas,memory:editMemory,maintenance,recall:()=>memories(proj()),nativeMemory:()=>contextDesk(proj()),
 hub:showHub,preferences,account,rename,syncInfo,readProfile,rootInfo:()=>window.PixelDevice?.rootInfo(),focusTools:()=>$('#query').focus(),
 unpin:()=>{pinTool(state.pinnedTool);preferences()},
 buzz:()=>{state.haptic=state.haptic===false;save();if(state.haptic)window.PixelDevice?.tick();preferences()},
 about:()=>panel('关于 Pixel Codex','<p>Pixel Codex 3.3.0 · 独立 Android 客户端</p><p>本机使用 Termux 中的 Codex。发送的消息和附件会交给所选模型处理。请勿同时在两个客户端编辑同一会话。</p>'+btn('connection','laptop','本机服务')+btn('preferences','settings','返回设置')),
 cli:openTerminal,back:navigateBack,menu:drawer,home:()=>go(null),projects,settings,make,search,send,new:fresh,dismiss:()=>nativePanel?.active?settleNativePanel(true):closePanel(),end:()=>{endFinding();toEnd()},
 more:morePanel,focusRead:()=>focusReading(true),leaveReading:()=>focusReading(false),
 pins:()=>panel('置顶对话',chatRows(proj().chats.filter(c=>c.pin))),
 pin:()=>{current().pin=!current().pin;save();drawer()},
 permissions:permissionMenu,plus:attachments,hideMenu,plan:()=>selectTool('plan'),camera:()=>filePreview('camera'),photos:()=>filePreview('photos'),file:()=>filePreview('file'),
 ...clientActions
};
document.addEventListener('mousedown',e=>{
 if(e.target.closest('#permission,#permissions,.choosing #attachShade,.fieldLaunch,#expandDraft'))e.preventDefault();
});
document.addEventListener('click',e=>{
 let el=e.target.closest('[data-a]');if(!el)return;
 const action=el.dataset.a;
 if(['copyReply','quoteReply','message','retryText'].includes(action)){
  // Prepending history only renumbers rows. Resolve buttons against the
  // active row at click time and reject stale or background controls.
  const row=el.closest('.turn');
  if(!row||row.parentNode!==flow)return;
  const i=Number(row.dataset.index);
  if(String(current()?.messages[i]?.id)!==row.dataset.turn)return;
  dispatchAction(action+':'+i);
 }else dispatchAction(action);
});
function dispatchAction(action){
 let [key,arg,id]=action.split(':');
 let index=Number(arg);
 if(key==='message')return messageMenu(index);
 if(key==='reply')return replyAction(arg);
 if(key==='copyReply')return Messages.copy(current().messages[index].a);
 if(key==='quoteReply')return appendText((String(window.getSelection()||'')||current().messages[index].a).replace(/^/gm,'> ')+'\n');
 if(key==='idea'){useIdea(index);return}
 if(clientAction(key,index,id))return;
 if(key==='quick'){quickLink(arg)?.[4]();return}
 if(key==='pinQuick'){if(quickLink(arg))pinTool(arg);return}
 if(key==='tool'){openTool(index);return}
 if(key==='thread'){state.pid=index;go(Number(id));return}
 if(key==='compose'){
  if(index!==state.pid){state.tid=null;state.pid=index}
  proj().collapsed=false;fresh();return;
 }
 if(key==='fold'||key==='limit'){
  let p=state.projects[index],flag=key==='fold'?'collapsed':'showAll';
  p[flag]=!p[flag];refreshTrees();save();return
 }
 if(key==='mode'){applyAppearance('mode',arg);return}
 if(key==='scope'){state.scope=arg;displayProjects();save();return}
 if(key==='chat')go(Number(arg));
 else if(key==='project'){state.pid=Number(arg);go(proj().chats[0]?.id??null)}
 else if(key==='skin')applyAppearance('skin',arg)
 else actions[key]?.();
}
document.onkeydown=e=>{if(e.key==='Escape')navigateBack()};
// Count only the distance beyond the boundary reached in this stroke.
const threshold=86,prior=$('#prior');
$('#prior i').innerHTML=icon('down');
let stretching;
function feedback(distance,down=false,target=null){
 const c=current();
 // During ordinary scrolling only the bottom hint can change.
 if(!distance&&stretching===false){
  const opacity=hasContent(c)&&atEnd()&&!deckOpen?'0.78':'0';
  if(pull.style.opacity!==opacity)pull.style.opacity=opacity;
  if(prior.style.opacity!=='0')prior.style.opacity='0';
  return;
 }
 stretching=!!distance;
 const ready=distance>=threshold&&(!down||!!target);
 const indicator=down?prior:pull;
 if(state.haptic!==false&&ready&&!indicator.classList.contains('ready'))window.PixelDevice?.tick();
 pull.classList.toggle('ready',ready&&!down);prior.classList.toggle('ready',ready&&down);
 const label=ready?'松开新建对话':distance?'继续上拉新建对话':'上拉新建对话';
 if($('#pull span').textContent!==label)$('#pull span').textContent=label;
 pull.style.opacity=!down&&hasContent(c)&&atEnd()&&!deckOpen?(distance?1:.78):0;
 prior.style.opacity=down&&distance?1:0;
 if(down){
  const title=target?(target.draft&&!target.messages.length&&!target.remote?'草稿 · '+target.draft:target.title):'';
  const text=target?(ready?'松开切换 · ':'继续下拉 · ')+title:'已是本项目最早的对话';
  if($('#prior span').textContent!==text)$('#prior span').textContent=text;
 }
 const stretch=Math.min(100,distance*(down ? .78 : .55));
 indicator.style.setProperty('--amount',Math.min(distance/threshold,1)*360+'deg');
 pull.style.bottom=(6+stretch*.52)+'px';
 flow.style.transition=distance?'none':'';
 flow.style.transform=distance?'translateY('+(down?stretch:-stretch)+'px)':'';
}
function reset(){drag=null;feedback(0)}
function canNavigate(){
 return !body.classList.contains('focusRead')&&!deckOpen&&!state.hub&&!state.browse&&!body.classList.contains('open')&&!body.classList.contains('attaching')&&!window.getSelection()?.toString();
}
sc.addEventListener('touchstart',e=>{
 if(e.touches.length!==1||!canNavigate()){reset();return}
 const t=e.touches[0];
 drag={x:t.clientX,y:t.clientY,top:sc.scrollTop<=1?t.clientY:null,bottom:atEnd()?t.clientY:null,
       pid:state.pid,id:state.tid,armed:false,previous:previousChat()};
},{passive:true});
sc.addEventListener('touchmove',e=>{
 if(!drag)return;
 const t=e.touches[0];
 if(e.touches.length!==1||!canNavigate()||Math.abs(t.clientX-drag.x)>Math.max(26,Math.abs(t.clientY-drag.y)*.8)){reset();return}
 if(sc.scrollTop>1)drag.top=null;else drag.top??=t.clientY;
 if(!atEnd())drag.bottom=null;else drag.bottom??=t.clientY;
 const down=drag.top!==null&&t.clientY>drag.top;
 const up=drag.bottom!==null&&t.clientY<drag.bottom&&hasContent(current());
 const distance=down?t.clientY-drag.top:up?drag.bottom-t.clientY:0;
 if(distance&&e.cancelable)e.preventDefault();
 drag.down=down;drag.armed=distance>=threshold&&(!down||!!drag.previous);
 feedback(distance,down,drag.previous);
},{passive:false});
sc.addEventListener('touchend',e=>{
 if(!drag)return;
 const g=drag,y=e.changedTouches[0].clientY;
 const valid=g.armed&&state.pid===g.pid&&state.tid===g.id&&!e.touches.length&&canNavigate()&&
  (g.down?sc.scrollTop<=1&&y-g.top>=threshold:atEnd()&&g.bottom-y>=threshold);
 reset();
 if(valid){
  if(e.cancelable)e.preventDefault();
  if(g.down){go(g.previous.id);toast('上一条 · '+g.previous.title)}
  else fresh();
 }
},{passive:false});
sc.addEventListener('touchcancel',reset);
sc.addEventListener('scroll',()=>{if(!drag)feedback(0)},{passive:true});
window.addEventListener('blur',reset);
// Track a single finger. Share a progress value between the moving panel
// and both fades, leaving the transcript and its scroll position stationary.
let slide=null;
const shade=$('#shade');
const clamp=(value,min,max)=>Math.min(max,Math.max(min,value));
function trackDrawer(x,time){
 const g=slide;
 const dx=x-g.previous;
 g.previous=x;
 g.offset=clamp(g.offset+dx,0,g.width);
 const p=g.offset/g.width;
 if(!nativePanel?.active){
  aside.style.setProperty('--drawer-progress',String(p));
  shade.style.setProperty('--drawer-progress',String(p));
 }
 g.samples.push([time,g.offset]);
 while(g.samples.length>1&&time-g.samples[0][0]>95)g.samples.shift();
}
function finishDrawer(cancelled){
 const g=slide;slide=null;
 if(!g?.active)return;
 const start=g.samples[0],last=g.samples[g.samples.length-1];
 const speed=(last[1]-start[1])/Math.max(16,last[0]-start[0]);
 const projected=g.offset+clamp(speed*140,-g.width*.55,g.width*.55);
 const open=cancelled?g.wasOpen:projected>=g.width/2;
 body.classList.remove('sliding');
 if(nativePanel?.active&&nativePanel.side)settleNativePanel(!open);
 else if(!open){endNativePanel();body.classList.remove('drawer','open')}
 aside.style.removeProperty('--drawer-progress');shade.style.removeProperty('--drawer-progress');
}
function cancelSlide(){finishDrawer(true)}
document.addEventListener('touchstart',e=>{
 if(slide)cancelSlide();
 if(nativePanel?.closing||e.touches.length!==1||body.classList.contains('modal')||body.classList.contains('attaching')||
    e.target.closest('textarea,input,pre,.tableScroll,.katex-display,#context,[contenteditable]')||window.getSelection()?.toString())return;
 const t=e.touches[0];
 slide={x:t.clientX,y:t.clientY,previous:t.clientX,wasOpen:body.classList.contains('drawer'),start:e.timeStamp};
},{capture:true,passive:true});
document.addEventListener('touchmove',e=>{
 const g=slide;
 if(!g)return;
 if(e.touches.length!==1){cancelSlide();return}
 const t=e.touches[0],dx=t.clientX-g.x,dy=t.clientY-g.y;
 if(!g.active){
  if(Math.max(Math.abs(dx),Math.abs(dy))<8)return;
  if(Math.abs(dx)<1.25*Math.abs(dy)){slide=null;return}
  const bounds=aside.getBoundingClientRect();
  const width=bounds.width,offset=clamp(bounds.right,0,width);
  if(!width||(offset<=1&&dx<0)||(offset>=width-1&&dx>0)){slide=null;return}
  reset();cancelHold?.();
  Object.assign(g,{width,offset,active:true,samples:[[g.start,offset]]});
  body.classList.add('sliding');
  if(!g.wasOpen){prepareNativePanel(true);drawer()}
  else if(nativePanel?.active&&nativePanel.side){
   g.offset=g.width-PixelDevice.panelShift()/devicePixelRatio;
   PixelDevice.movePanel(nativePanel.id,'hold');
  }
 }
 if(e.cancelable)e.preventDefault();
 e.stopPropagation();trackDrawer(t.clientX,e.timeStamp);
},{capture:true,passive:false});
document.addEventListener('touchend',e=>{
 if(!slide?.active){slide=null;return}
 if(e.cancelable)e.preventDefault();
 e.stopPropagation();
 trackDrawer(e.changedTouches[0].clientX,e.timeStamp);
 finishDrawer(false);
},{capture:true,passive:false});
document.addEventListener('touchcancel',cancelSlide,true);
window.addEventListener('blur',cancelSlide);
window.addEventListener('orientationchange',cancelSlide);
// Viewport changes can move the bottom out from under the persistent pull hint.
if(window.ResizeObserver){
 let pendingResize=0;
 new ResizeObserver(()=>{
  if(!pendingResize)pendingResize=requestAnimationFrame(()=>{
   pendingResize=0;
   if(!drag){sizeInput();updateJump();feedback(0)}
  });
 }).observe(sc);
}
window.addEventListener('resize',()=>{updateWindowSpace();if(slide?.active&&Math.abs(aside.getBoundingClientRect().width-slide.width)>1)cancelSlide();fitMenu()});
document.addEventListener('visibilitychange',()=>{
 if(!document.hidden&&!body.classList.contains('open')&&!body.classList.contains('attaching'))newIdeas();
});
theme();render(false);reconnect();
