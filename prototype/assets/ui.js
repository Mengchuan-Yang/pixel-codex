'use strict';
const $=s=>document.querySelector(s), body=document.body, input=$('#input'),
  flow=$('#flow'), sc=$('#scroll'), sheet=$('#sheet'), aside=$('aside'), pull=$('#pull');
const paths={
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
 mic:'M8 6a4 4 0 0 1 8 0v5a4 4 0 1 1-8 0zM4.5 11a7.5 7.5 0 0 0 15 0M12 19v3',
 home:'M2.5 11Q2.5 9 4 7.8L10 3Q12 1.3 14 3L20 7.8Q21.5 9 21.5 11V19Q21.5 21 19 21H15Q14.5 21 14.5 20V17A2.5 2.5 0 0 0 9.5 17V20Q9.5 21 9 21H5Q2.5 21 2.5 19Z',
 projects:'M7 4C9 1 13 1 15 3Q20 2.5 20 8Q24 12 20 15Q20 20 15.5 20Q12 24 8 20Q3 20 3.5 15Q0 11 4 8Q4 4 7 4ZM7 11Q8 9 10 10M13 9Q14.5 7 16 9',
 more:'M4 7a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 4 7M14 7a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 14 7M4 17a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 4 17M14 17a3.25 3.25 0 1 0 6.5 0A3.25 3.25 0 1 0 14 17',
 search:'M18 11a7.5 7.5 0 1 1-15 0A7.5 7.5 0 1 1 18 11M16 16l5 5',
 settings:'M9 4Q9.5 2 11 2H13Q15 2 15 4L17 5.5Q20 5 21 8L20 11V13L21 16Q20 19 17 18.5L15 20Q15 22 13 22H11Q9 22 9 20L7 18.5Q4 19 3 16L4 13V11L3 8Q4 5 7 5.5ZM15.5 12a3.5 3.5 0 1 0-7 0A3.5 3.5 0 1 0 15.5 12',
 edit:'M11 4H7Q4 4 4 7V17Q4 20 7 20H17Q20 20 20 17V13M10 11L17.5 3.5Q19 2 20.5 3.5Q22 5 20.5 6.5L13 14L9 15Z',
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
const key='pixel-preview-01';
const titles=['上拉新建对话','移动端首页与侧栏','设计项目切换动画','整理 Android 端开发计划','优化输入框与键盘交互','深色主题配色与间距','会话草稿自动保存','文件预览与代码高亮','对话历史搜索','调整工具调用展示','测试长对话滚动','应用图标设计','导出界面原型'];
let state;
try{state=JSON.parse(localStorage.getItem(key))}catch{}
if(!state)state={skin:'codex',pid:0,tid:null,projects:[{name:'Pixel Codex',chats:titles.map((title,i)=>({id:i,title,pin:i<2,dot:[5,6,8,9].includes(i),demo:i===0,long:i===10,draft:'',messages:i===0?[]:[{q:title,a:'这是「'+title+'」的示例会话。你可以在这里输入一条消息，或上拉新建对话。'}]}))}],homeDraft:''};
const proj=()=>state.projects[state.pid], current=()=>state.browse||state.hub?undefined:proj().chats.find(t=>t.id===state.tid);
let timer,drag;
state.mode??='system';
proj().homeDraft??=state.homeDraft||'';
delete state.homeDraft;
let night=window.PreviewDevice?.night?.()??window.matchMedia?.('(prefers-color-scheme: dark)').matches??true;
function systemMode(value){night=value;theme()}
function modeLabel(){return (state.mode==='system'?'系统当前为':'已固定为')+(body.dataset.mode==='dark'?'深色':'浅色')}
window.matchMedia?.('(prefers-color-scheme: dark)').addEventListener('change',e=>{if(!window.PreviewDevice)systemMode(e.matches)});
function toast(message){clearTimeout(timer);$('#toast').textContent=message;$('#toast').className='show';timer=setTimeout(()=>$('#toast').className='',2000)}
function save(){try{localStorage.setItem(key,JSON.stringify(state))}catch{toast('本地空间不足，暂时无法保存预览')}}
function insets(t,b,ime){
 let end=atEnd();body.style.setProperty('--top',t+'px');body.style.setProperty('--bot',b+'px');body.classList.toggle('ime',ime);
 if(end)toEnd();fitMenu();
}
function theme(){
 const dark=state.mode==='system'?night:state.mode==='dark';
 body.dataset.skin=state.skin;body.dataset.mode=dark?'dark':'light';
 if($('#modeStatus'))$('#modeStatus').textContent=modeLabel();
 window.PreviewDevice?.dark(dark);
}
function atEnd(){return sc.scrollHeight-sc.scrollTop-sc.clientHeight<3}
function toEnd(){sc.scrollTop=sc.scrollHeight;updateJump()}
function updateJump(){body.classList.toggle("underBar",sc.scrollTop>22);$('#jump').style.display=atEnd()||!current()||deckOpen?'none':'flex'}
sc.onscroll=updateJump;
function sizeInput(){
 input.style.height='24px';input.style.height=Math.min(input.scrollHeight,130)+'px';
 let yes=!!input.value.trim(),send=$('#send'); send.classList.toggle('active',yes);send.dataset.a=yes?'send':'voice';
 send.innerHTML=icon(yes?'up':'mic');send.ariaLabel=yes?'发送预览':'语音';
}
input.oninput=()=>{let end=atEnd();if(current())current().draft=input.value;else proj().homeDraft=input.value;sizeInput();if(end)toEnd();feedback(0);save()};
$('header button').innerHTML=icon('menu');$('#threadMore').innerHTML=icon('dots');
initTools();
$('#composer button').innerHTML=icon('plus');$('#jump').innerHTML=icon('down');$('#pull i').innerHTML=icon('up');
// Chats are prepended at creation. The sidebar builds its own pinned view.
// Reading a thread or updating its draft never reorders the timeline.
function hasContent(c){return !!(c&&(c.demo||c.messages.length||c.draft.trim()||c.plan||c.plugin))}
function previousChat(){
 const list=proj().chats;
 for(let i=list.indexOf(current())+1;i<list.length;i++)if(hasContent(list[i]))return list[i];
 return null;
}
let deckOpen=false,ideas=[];
function suggestForProject(p){
 const past=p.chats.filter(c=>c!==current()&&c.messages.length&&c.id>=titles.length);
 const last=past[0],pinned=past.find(c=>c.pin&&c!==last);
 const list=[];
 if(p.memory)list.push(['🧠','按我的项目偏好开始',p.memory,'来自你保存的项目记忆']);
 if(last)list.push(['💬','接着聊「'+last.title+'」','接着「'+last.title+'」这个话题，梳理上次没解决的问题，给出下一步建议。','最近的项目对话']);
 if(pinned)list.push(['📌','回顾「'+pinned.title+'」','回顾「'+pinned.title+'」，列出已确认的决定、待办事项和需要核对的信息。','来自置顶对话']);
 const base=[
  ['💡','从项目概览开始','帮我整理「'+p.name+'」的项目进度，列出接下来的工作。','项目概览'],
  ['🧭','排一排今天的优先级','结合「'+p.name+'」当前的进展，帮我选出今天最值得做的三件事，说明先后顺序。','工作计划'],
  ['🔍','检查还有哪些遗漏','帮我检查「'+p.name+'」中还没确认的细节，整理成一份验收清单。','项目复盘']
 ];
 const freq=p.usedIdeas||{};
 base.sort((a,b)=>(freq[b[3]]||0)-(freq[a[3]]||0));
 return [...list,...base].slice(0,3);
}
function welcome(home){
 const hour=new Date().getHours(),greeting=hour<12?'Morning! ☕':hour<18?'Good afternoon! ☀️':'Good evening! 🌙';
 const simple=home&&state.pid===0;
 const heading='<div class="welcome">'+(simple?greeting:esc(proj().name))+'<div>'+(simple?'What’s on the agenda today?':'想在这个项目里做什么？')+'</div></div>';
 ideas=suggestForProject(proj());
 if(deckOpen){
  return '<div class="expandedDeck"><div class="deckHead">'+btn('deck','chev','收起推荐','foldDeck')+btn('memory','pin','项目记忆','editMemory')+'</div>'+
   ideas.map(([emoji,title,prompt,reason],i)=>'<button class="idea" data-a="idea:'+i+'" style="--n:'+i+'"><div class="ideaTitle"><span>'+emoji+'</span><strong>'+esc(title)+'</strong>'+icon('up')+'</div><div class="detail">'+esc(prompt)+'</div><div class="reason">'+esc(reason)+' · '+(input.value.trim()?'追加到草稿':'填入输入框')+'</div></button>').join('')+'</div>';
 }
 const [emoji,title,prompt]=ideas[0];
 return heading+'<div class="stack"><button data-a="deck" class="suggest" aria-label="展开三张推荐卡片" aria-expanded="false"><span class="emoji">'+emoji+'</span><div class="cut"><strong>'+esc(title)+'</strong><div class="sub">'+esc(prompt)+'</div></div>'+icon('chev')+'</button></div>';
}
function toggleDeck(){
 input.blur();reset();deckOpen=!deckOpen;
 flow.classList.toggle('spread',deckOpen);flow.innerHTML=welcome(!current());
 sc.scrollTop=0;updateJump();
}
function useIdea(i){
 const item=ideas[i];if(!item)return;
 const freq=proj().usedIdeas??={};freq[item[3]]=(freq[item[3]]||0)+1;
 const draft=input.value;
 if(!draft.endsWith(item[2]))input.value=draft+(draft.trim()?'\n':'')+item[2];
 input.oninput();if(deckOpen)toggleDeck();input.focus();
 input.setSelectionRange?.(input.value.length,input.value.length);
}
function editMemory(){
 panel('项目记忆','<p>'+esc(proj().name)+' · 只保存在当前项目中</p><form><textarea maxlength="240" placeholder="例如：每次先检查手机上的实际效果，再列出需要调整的细节。">'+esc(proj().memory||'')+'</textarea><p>保存后会优先推荐这条偏好。清空并保存即可移除。</p><button class="primary">保存</button></form>');
 $('#sheet form').onsubmit=e=>{
  e.preventDefault();proj().memory=$('#sheet textarea').value.trim();save();closePanel();
  if(!state.browse&&!state.hub&&flow.classList.contains('empty')){flow.innerHTML=welcome(!current());sc.scrollTop=0}
  toast(proj().memory?'已更新本项目的推荐':'已移除这条项目记忆');
 };
}
function sample(){
 return '<div class="user">对话滑到底之后，再往上拉一下，就在当前项目里新建一个对话。</div>'+
 btn('trace','check','已完成 · 2 个步骤 '+icon('chev'),'trace')+
 '<div class="reply">已经加入了<b>上拉新建对话</b>的交互。<br><br>在对话底部继续上拉，看到「松开新建对话」后松手，就会打开一个空白会话。<br><br>如果临时改变主意，手指往回滑一点再松开就行。原来的对话和草稿会留在当前项目里。</div>'+
 '<div class="preview">'+btn('diff','code','<span class="cut">Conversation.kt</span><span class="add">+28</span><span class="del">−4</span>'+icon('chev'),'')+'</div><div class="meta">'+icon('folder')+esc(proj().name)+' · 交互示例</div>';
}
function render(animate=true){
 deckOpen=false;hideMenu();syncSelection();let c=current(),home=!c,empty=home||(!c.messages.length&&!c.demo);
 body.classList.toggle('hub',!!state.hub);navBar();
 if(state.hub)setupHub();else $('#hub').innerHTML='';
 body.classList.toggle('home',home);body.classList.toggle('browse',!!state.browse);
 input.placeholder=state.browse?'Ask Codex · '+proj().name:'Ask Codex';
 if(state.browse&&!state.hub)displayProjects();else $('#catalog').innerHTML='';
 $('#project').innerHTML=home?'':cut(proj().name)+icon('chev');
 let right=$('#right');right.innerHTML=icon('wave');right.dataset.a='voice';right.ariaLabel='语音模式';
 input.value=home?(proj().homeDraft||''):c.draft;sizeInput();
 flow.className=empty?'empty':'';
 flow.innerHTML=empty?welcome(home):(c.demo?sample():'')+(c.long?Array.from({length:9},(_,n)=>'<div class="user">第 '+(n+1)+' 轮 · 滚动测试</div><div class="reply">这里是长对话的第 '+(n+1)+' 段。浏览历史消息时可以随时停下来，只有到达底部后继续上拉才会新建。</div>').join(''):'')+c.messages.map(m=>'<div class="user">'+esc(m.q)+'</div><div class="reply">'+esc(m.a)+'</div><div class="meta">本地预览</div>').join('');
 if(animate){void flow.offsetWidth;flow.classList.add('enter')}
 feedback(0);toEnd();save();
}
function go(id){state.hub=false;closePanel();input.blur();state.browse=false;state.tid=id;if(id!==null)proj().collapsed=false;if(current())current().dot=false;render()}
function create(){
 proj().collapsed=false;let c={id:Math.max(Date.now(),(proj().chats[0]?.id||0)+1),title:'新对话',draft:'',messages:[]};
 proj().chats.unshift(c);state.tid=c.id;return c;
}
function fresh(){
 let c=current();
 // Reuse an untouched draft, including when pulling twice from a prior thread.
 const blank=hasContent(proj().chats[0])?null:proj().chats[0];
 if(blank&&blank!==c){go(blank.id);return}
 if(c&&!hasContent(c)){closePanel();save();toast('当前已是空白对话');return}
 go(create().id);
}
function send(){
 let q=input.value.trim();if(!q)return;
 if(!current()){
  state.browse=false;let c=create();proj().homeDraft='';
  c.plan=proj().plan;c.plugin=proj().plugin;delete proj().plan;delete proj().plugin
 }
 let c=current();if(!c.messages.length&&!c.demo)c.title=Array.from(q).slice(0,26).join('');
 c.messages.push({q,a:'这条消息已保存在「'+proj().name+'」的本地预览中。你可以继续输入，或在底部上拉新建对话。'});c.draft='';render(false);
}
function closePanel(){
 if(slide?.active)finishDrawer(true);
 if(!body.classList.contains('open'))return false;
 if(document.activeElement!==input)document.activeElement?.blur();
 body.classList.remove('open','drawer','modal');return true;
}
function panel(title,html){
 $('#query').blur();input.blur();body.classList.remove('drawer');body.classList.add('open','modal');
 sheet.innerHTML='<h3>'+esc(title)+'</h3>'+html;sheet.scrollTop=0;
}
function chatRows(list,pid=state.pid){
 return list.map(c=>{
  const sel=pid===state.pid&&state.tid===c.id;
  const label=c.draft?'草稿 · '+c.draft:c.title;
  return btn('thread:'+pid+':'+c.id,'',cut(label)+(c.pin?icon('pin'):'')+
    (c.dot?'<span aria-label="未读" class="dot"></span>':''),'row leaf'+(sel?' selected':''));
 }).join('');
}
function tree(){
 return state.projects.map((p,i)=>{
  const ordered=[...p.chats.filter(t=>t.pin),...p.chats.filter(t=>!t.pin)];
  const expanded=!p.collapsed;
  const selected=state.pid===i;
  const limit=7, more=ordered.length>limit;
  let subset=p.showAll?ordered:ordered.slice(0,limit);
  const active=selected&&ordered.find(t=>t.id===state.tid);
  if(active&&!subset.includes(active))subset[limit-1]=active;
  const children=expanded?chatRows(subset,i)+(more?btn('limit:'+i,'',p.showAll?'收起部分对话':'显示其余 '+(ordered.length-limit)+' 条对话','row extra'):''):'';
  return '<section class="branch'+(selected?' here':'')+'">'+
   '<div class="branchHead"><button class="fold" aria-expanded="'+expanded+'" data-a="fold:'+i+'">'+icon('folder')+cut(p.name)+icon('chev')+'</button>'+
   '<button class="compose" data-a="compose:'+i+'" aria-label="在 '+esc(p.name)+' 新建对话">'+icon('edit')+'</button></div>'+
   children+'</section>';
 }).join('');
}
function treeHeading(){
 return '<div class="treeHead"><h4>Projects</h4><button aria-label="新建项目" data-a="make">'+icon('plus')+'</button></div>';
}
function drawer(){
 hideMenu();
 $('#query').blur();input.blur();body.classList.remove('modal');body.classList.add('open','drawer');
 aside.innerHTML='<div id="list">'+btn('home','home','Home','row top'+(!state.hub&&!state.browse&&!current()?' selected':''))+
 btn('projects','projects','Projects','row top'+(state.browse&&!state.hub?' selected':''))+btn('hub','more','More','row top'+(state.hub?' selected':''))+
 '<hr>'+btn('make','plus','新建项目','row make')+'<div id="sideTree">'+tree()+'</div></div>'+
 '<div id="dock"><div class="shortcuts">'+btn('new','edit','新对话','primary')+btn('search','search','搜索','tools')+'</div>'+
 '<div class="identity">'+btn('account','','<span class="avatar">'+icon('user')+'</span><span class="profileText">账户<small class="cut">'+esc(state.nickname||'本地用户')+'</small></span>','profile')+
 btn('preferences','settings','设置','prefs')+'</div></div>';
 revealBranch('#list');
}
function revealBranch(selector){
 const list=$(selector), item=$(selector+' .selected.leaf')||$(selector+' .here');
 if(!item?.getBoundingClientRect)return;
 const delta=item.getBoundingClientRect().top-list.getBoundingClientRect().top;
 if(delta>list.clientHeight-65)list.scrollTop+=delta-list.clientHeight*.44;
}
function refreshTrees(){
 if(state.browse&&!state.hub)$('#fullTree').innerHTML=tree();
 if(body.classList.contains('drawer'))$('#sideTree').innerHTML=tree();
}
function projects(){
 state.hub=false;closePanel();input.blur();state.browse=true;render(false);
}
function displayProjects(){
 $('#catalog').innerHTML='<div class="bar">'+btn('back','back','','circle')+
 '<div class="tools">'+btn('voice','wave','','')+btn('search','search','','')+btn('more','dots','','')+'</div></div>'+
 '<div class="sources">'+btn('scope:all','', 'All',state.scope==='all'?'chosen':'')+
 btn('scope:local','laptop','Pixel 9 Pro XL',state.scope!=='all'?'chosen':'')+'</div>'+
 '<div id="catalogScroll">'+treeHeading()+'<div id="fullTree">'+tree()+'</div></div>';
 revealBranch('#catalogScroll');
}
function navigateBack(){
 if(hideMenu())return true;
 if(closePanel())return true;
 if(deckOpen){toggleDeck();return true}
 if(state.hub){state.hub=false;$('#query').blur();render(false);return true}
 if(state.browse){state.browse=false;render(false);return true}
 return false;
}
function settings(){
 const modes=[['system','跟随系统'],['light','浅色'],['dark','深色']];
 panel('外观','<div class="modes">'+modes.map(([id,name])=>btn('mode:'+id,'',name,state.mode===id?'chosen':'')).join('')+'</div>'+
 '<p id="modeStatus">'+modeLabel()+'</p><hr>'+['Codex · 官方风格','Ink · 极简','Pixel · 原生风格'].map((label,i)=>{
 let id=['codex','ink','pixel'][i];
 return btn('skin:'+id,'','<span class="swatch" style="background:linear-gradient(135deg,'+['#000 55%,#00a6ed','#171921 55%,#a599ff','#e1efe1 55%,#136b50'][i]+')"></span>'+label+(state.skin===id?icon('check'):''));
 }).join('')+'<hr><p>Pixel Codex · 离线交互原型<br>项目、消息和草稿只保存在预览应用内。不会调用模型、访问终端或读取真实项目。</p>');
}
function make(){
 panel('新建项目','<form><input maxlength="52" required placeholder="项目名称" autocomplete="off"><button class="primary">创建并开始对话</button></form>');
 let field=$('#sheet input');field.focus();
 $('#sheet form').onsubmit=e=>{e.preventDefault();let name=field.value.trim();if(!name)return;
 if(state.projects.some(p=>p.name===name)){toast('已有同名项目');return}
 state.pid=state.projects.push({name,chats:[]})-1;go(create().id)};
}
function search(){
 panel('搜索所有项目','<input type="search" placeholder="搜索对话" autocomplete="off"><div id="matches"></div>');
 let field=$('#sheet input');field.oninput=()=>{
 let q=field.value.toLowerCase().trim();$('#matches').innerHTML=state.projects.map((p,i)=>{
 const rows=chatRows(p.chats.filter(c=>[p.name,c.title,c.draft,...c.messages.flatMap(m=>[m.q,m.a])].join(' ').toLowerCase().includes(q)),i);
 return rows?'<h4>'+esc(p.name)+'</h4>'+rows:'';
 }).join('')||'<p>没有匹配的对话</p>'};
 field.oninput();field.focus();
}
const actions={
 deck:toggleDeck,memory:editMemory,
 hub:showHub,preferences,account,rename,focusTools:()=>$('#query').focus(),hubVoice:()=>actions.voice(),
 unpin:()=>{state.pinnedTool=null;save();navBar();if(state.hub)toolGrid();preferences()},
 buzz:()=>{state.haptic=state.haptic===false;save();if(state.haptic)window.PreviewDevice?.tick();preferences()},
 about:()=>panel('关于 Pixel Codex','<p>版本 0.3 · 独立的 Android 离线交互原型。<br>本版本仅模拟对话与工具界面，不会向模型发送数据。</p>'+btn('preferences','settings','返回设置')),
 back:navigateBack,menu:drawer,home:()=>go(null),projects,settings,make,search,send,new:fresh,dismiss:closePanel,end:toEnd,
 example:()=>{state.pid=0;go(0)},
 prompt:()=>{input.value='帮我整理项目进度，列出接下来的工作。';input.oninput();input.focus()},
 more:()=>panel('更多',btn('projects','folder',cut(proj().name))+btn('make','plus','新建项目')+btn('new','edit','新建对话')+btn('search','search','搜索对话')+btn('preferences','settings','设置')+btn('account','user','账户')+btn('example','up','上拉手势示例')+(current()?btn('pin','pin',current().pin?'取消置顶':'置顶当前对话'):'')),
 pins:()=>panel('置顶对话',chatRows(proj().chats.filter(c=>c.pin))),
 pin:()=>{current().pin=!current().pin;save();drawer()},
 plus:attachments,hideMenu,plan:()=>selectTool('plan'),camera:()=>filePreview('camera'),photos:()=>filePreview('photos'),file:()=>filePreview('file'),
 voice:()=>panel('语音模式', '<p>这是离线界面预览，尚未接入语音服务。未启用麦克风。</p>'+btn('dismiss','','知道了','primary')),
 trace:()=>panel('示例步骤',btn('diff','check','识别底部上拉手势')+btn('diff','check','在当前项目中新建会话')),
 diff:()=>panel('Conversation.kt','<p>示例改动 · 仅展示界面</p><pre><span class="del">− onPull { newChat() }</span>\n<span class="add">+ onRelease {\n+   if (atEnd && armed) {\n+     newChat(project.id)\n+   }\n+ }</span></pre>')
};
document.addEventListener('click',e=>{
 let el=e.target.closest('[data-a]');if(!el)return;
 dispatchAction(el.dataset.a);
});
function dispatchAction(action){
 let [key,arg,id]=action.split(':');
 let index=Number(arg);
 if(key==='idea'){useIdea(index);return}
 if(key==='plugin'){selectTool(key,arg);return}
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
 if(key==='mode'){state.mode=arg;theme();save();settings();return}
 if(key==='scope'){state.scope=arg;displayProjects();save();return}
 if(key==='chat')go(Number(arg));
 else if(key==='project'){state.pid=Number(arg);go(proj().chats[0]?.id??null)}
 else if(key==='skin'){state.skin=arg;theme();closePanel();save()}
 else actions[key]?.();
}
document.onkeydown=e=>{if(e.key==='Escape')navigateBack()};
// Count only the distance beyond the boundary reached in this stroke.
const threshold=86,prior=$('#prior');
$('#prior i').innerHTML=icon('down');
function feedback(distance,down=false,target=null){
 const c=current(),ready=distance>=threshold&&(!down||!!target);
 const indicator=down?prior:pull;
 if(state.haptic!==false&&ready&&!indicator.classList.contains('ready'))window.PreviewDevice?.tick();
 pull.classList.toggle('ready',ready&&!down);prior.classList.toggle('ready',ready&&down);
 const label=ready?'松开新建对话':distance?'继续上拉新建对话':'上拉新建对话';
 if($('#pull span').textContent!==label)$('#pull span').textContent=label;
 pull.style.opacity=!down&&hasContent(c)&&atEnd()&&!deckOpen?(distance?1:.78):0;
 prior.style.opacity=down&&distance?1:0;
 if(down){
  const title=target?(target.draft&&!target.messages.length&&!target.demo?'草稿 · '+target.draft:target.title):'';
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
 return !deckOpen&&!state.hub&&!state.browse&&!body.classList.contains('open')&&!body.classList.contains('attaching')&&!window.getSelection()?.toString();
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
 aside.style.transform='translate3d('+(g.offset-g.width)+'px,0,0)';
 aside.style.setProperty('--fade',String(1-.35*(1-p)**2));
 shade.style.opacity=String(p);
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
 if(!open)body.classList.remove('drawer','open');
 aside.style.transform='';aside.style.removeProperty('--fade');shade.style.opacity='';
}
function cancelSlide(){finishDrawer(true)}
document.addEventListener('touchstart',e=>{
 if(slide)cancelSlide();
 if(e.touches.length!==1||body.classList.contains('modal')||body.classList.contains('attaching')||
    e.target.closest('textarea,input,pre,[contenteditable]')||window.getSelection()?.toString())return;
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
  if(!g.wasOpen)drawer();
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
window.addEventListener('resize',fitMenu);
theme();render(false);
