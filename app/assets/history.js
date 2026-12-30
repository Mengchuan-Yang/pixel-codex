'use strict';
let hits=[],queryId=0,returnResults=null,searchLimit=60;
function searchShortcut(){
 if(!returnResults)return '';
 if(returnResults.chat!==current()){returnResults=null;hits=[];return ''}
 return btn('returnSearch','search','返回搜索 · '+hits.length,'chip')+
  '<button class="chip" id="leaveSearch" data-a="leaveSearch" aria-label="结束搜索">×</button>';
}
function hitRow(hit,pos){
 const {p,c,q,s}=hit;
 return '<button class="hit" data-a="hit:'+pos+'"><small>'+esc(p.name)+' · '+highlight(c.title,q)+'</small>'+highlight(s||'进入会话',q)+'</button>';
}
function showMatches(){
 const list=$('#matches');
 list.innerHTML=hits.slice(0,searchLimit).map(hitRow).join('');
 $('#showMoreResults').hidden=hits.length<=searchLimit;
}
function stopSearching(){
 ++queryId;
 const button=$('#stopSearch');
 if(button&&!button.hidden){
  button.hidden=true;
  $('#progress').textContent='已停止 · 保留 '+hits.length+' 个结果';
 }
}
function search(restore=false){
 const last=restore===true?returnResults:null;
 ++queryId;
 if(!last){hits=[];searchLimit=60}
 if(returnResults){returnResults=null;syncSelection()}
 panel('搜索与收藏','<input id="needle" type="search" placeholder="关键词或文件名" maxlength="120">'+
  '<div class="pills"><select id="searchScope"><option value="-1">全部项目</option>'+
  state.projects.map((p,i)=>'<option value="'+i+'">'+esc(p.name)+'</option>').join('')+'</select>'+
  '<select id="searchKind"><option value="">所有消息</option><option value="image">图片</option><option value="video">视频</option><option value="doc">文档</option><option value="file">附件 / 成果</option></select></div>'+
  '<label>消息日期（可选）<input type="date" id="day"></label>'+
  '<div class="pills">'+btn('runSearch','search','全文搜索','')+btn('stars','pin','收藏','')+btn('archives','folder','本机归档','')+'</div>'+
  '<div class="searchProgress"><p id="progress" role="status">输入时筛选已读内容，点全文搜索查询全部历史。</p>'+
  '<button id="stopSearch" hidden>停止</button></div><div id="matches"></div>'+
  '<button class="row" id="showMoreResults" hidden>显示更多结果</button>');
 const field=$('#needle');
 $('#stopSearch').onclick=stopSearching;
 $('#showMoreResults').onclick=()=>{searchLimit+=60;showMatches()};
 field.oninput=()=>{
  stopSearching();hits=[];searchLimit=60;$('#showMoreResults').hidden=true;
  if($('#day').value||$('#searchKind').value){
   $('#matches').innerHTML='';
   $('#progress').textContent='点全文搜索，按当前条件查询历史。';return;
  }
  const q=field.value.trim().toLowerCase();
  $('#progress').textContent='本机草稿与已读内容';
  $('#matches').innerHTML=state.projects.map((p,i)=>{
   if(+$('#searchScope').value>=0&&+$('#searchScope').value!==i)return '';
   const match=text=>text?.toLowerCase().includes(q);
   const rows=chatRows(p.chats.filter(c=>match(p.name)||match(c.title)||match(c.draft)||c.messages.some(m=>match(m.q)||match(m.a))),i);
   return rows?'<h4>'+esc(p.name)+'</h4>'+rows:'';
  }).join('');
 };
 field.onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing&&e.keyCode!==229)fullSearch()};
 for(const sel of ['#searchScope','#searchKind','#day'])$(sel).onchange=field.oninput;
 if(last){
  field.value=last.query;$('#searchScope').value=String(state.projects.indexOf(last.scope));
  $('#searchKind').value=last.kind;$('#day').value=last.date;
  $('#progress').textContent=last.progress;showMatches();sheet.scrollTop=last.top;
 }else field.focus();
}
function highlight(s,q){
 const i=q?s.toLowerCase().indexOf(q.toLowerCase()):-1;
 return i<0?esc(s):esc(s.slice(0,i))+'<mark>'+esc(s.slice(i,i+q.length))+'</mark>'+esc(s.slice(i+q.length));
}
async function fullSearch(mode='all'){
 const id=++queryId,scope=+$('#searchScope').value,q=$('#needle').value.trim(),kind=$('#searchKind').value;
 const date=$('#day').value,from=date?new Date(date+'T00:00:00').getTime()/1000:null;
 const progress=$('#progress'),list=$('#matches');
 const alive=()=>id===queryId&&progress===$('#progress')&&body.classList.contains('modal');
 list.innerHTML='';hits=[];searchLimit=60;let errors=0,num=0;
 const stop=$('#stopSearch'),next=$('#showMoreResults');
 stop.hidden=mode!=='all'||(!q&&!kind&&!from);next.hidden=true;
 $('#needle').blur();
 const seenHits=new Set();
 function add(p,c,turn,s){
  const key=JSON.stringify([p.cwd,c.id,turn,turn?null:s]);
  if(seenHits.has(key))return;
  seenHits.add(key);
  const hit={p,c,turn,q,s};
  const pos=hits.push(hit)-1;
  if(pos<searchLimit)list.insertAdjacentHTML('beforeend',hitRow(hit,pos));
  next.hidden=hits.length<=searchLimit;
 }
 for(const [i,p] of state.projects.entries()){
  if(scope>=0&&i!==scope)continue;
  if(mode!=='all'){
   for(const c of p.chats){
    if(mode==='stars')for(const tid of c.stars||[])add(p,c,tid,c.messages.find(m=>m.id===tid)?.a?.slice(0,90)||'查看收藏消息');
    if(mode==='archives'&&c.archived)add(p,c,null,'已归档 · 打开后可恢复');
   }
   continue;
  }
  if(!q&&!kind&&!from){progress.textContent='请填关键词或选择日期、类型';return}
  if(!from&&!kind)for(const c of p.chats)if(c.draft?.toLowerCase().includes(q.toLowerCase()))add(p,c,null,'草稿 · '+excerpt(c.draft,q,110));
  const pages=new Set();let cursor=null;
  try{
   do{
    if(pages.has(cursor))throw Error('项目分页重复');
    pages.add(cursor);
    const page=await rpc('list',{cwd:p.cwd,cursor});
    if(!alive())return;
    cursor=page.cursor;
    for(const row of page.chats){
     const c=mergeChat(p,row),seen=new Set();let after=null;
     progress.textContent='正在搜索 '+p.name+' · '+(++num)+' 条会话 · '+hits.length+' 个结果';
     if(!from&&!kind&&row.title.toLowerCase().includes(q.toLowerCase()))add(p,c,null,'标题匹配');
     try{
      do{
       if(seen.has(after))throw Error('会话分页重复');
       seen.add(after);
       const res=await rpc('find',{cwd:p.cwd,remote:c.remote,q,kind,from,cursor:after});
       if(!alive())return;
       for(const hit of res.hits)add(p,c,hit.turn,hit.snippet);
       after=res.cursor;
      }while(after);
     }catch{if(!alive())return;errors++}
    }
    order(p);
   }while(cursor);
  }catch{if(!alive())return;errors++}
 }
 if(alive()){stop.hidden=true;progress.textContent=hits.length+' 个结果'+(errors?' · '+errors+' 处未能读取':'')}
}
async function jumpToTurn(p,c,turn,q=""){
 state.pid=state.projects.indexOf(p);go(c.id);
 if(!turn)return;
 const version=surfaceVersion;
 const seen=new Set();
 const locate=()=>c.messages.some(m=>m.id===turn);
 while(current()===c&&version===surfaceVersion){
  if(c.loading){await new Promise(r=>setTimeout(r,80));continue}
  if(locate()){
   if(locateTurn(turn,q))return;
   break;
  }
  if(!service||!c.older||seen.has(c.older))break;
  seen.add(c.older);await loadCurrent(true,true);
 }
 if(current()===c&&version===surfaceVersion)toast('无法定位该轮，请刷新后再试');
}
function historyAction(key,i){
 if(key==='returnSearch'){search(true);return true}
 if(key==='leaveSearch'){returnResults=null;hits=[];syncSelection();return true}
 if(key==='hit'){
  const hit=hits[i];if(!hit||!$('#needle')||!body.classList.contains('modal'))return true;
  const {p,c,turn,q}=hit;
  if(state.projects.includes(p)&&p.chats.includes(c)){
   stopSearching();
   returnResults={chat:c,query:$('#needle').value,kind:$('#searchKind').value,scope:state.projects[+$('#searchScope').value],
    date:$('#day').value,progress:$('#progress').textContent,top:sheet.scrollTop};
   jumpToTurn(p,c,turn,q);
  }
  return true;
 }
 if(key==='runSearch'||key==='stars'||key==='archives'){fullSearch(key==='runSearch'?'all':key);return true}
 if(key==='archive'){
  const c=current();if(c.running||c.pending)return toast('请先等待任务结束'),true;
  c.archived=!c.archived;save();if(c.archived)go(null);else closePanel();return true;
 }
 return false;
}

// Keep visit order separate from the project tree and from saved state.
// A removed chat cannot be retained by this index.
const lastVisit=new WeakMap();
let visitOrder=0;
function recentRows(projects,active){
 const seen=[],others=[];
 for(const p of projects)for(const c of p.chats){
  if(c===active||c.archived||(!c.remote&&!c.messages?.length&&!c.draft?.trim()&&!c.files?.length&&!c.pending))continue;
  const order=lastVisit.get(c)||0;
  (order?seen:others).push({p,c,order});
 }
 seen.sort((a,b)=>b.order-a.order);
 others.sort((a,b)=>(b.c.updated||b.c.created||0)-(a.c.updated||a.c.created||0));
 return seen.concat(others).slice(0,8);
}
function recentChats(){
 const rows=recentRows(state.projects,current());
 let section='';
 const buttons=rows.map(({p,c,order},i)=>{
  const group=order?'本次打开过':'最近更新';
  const head=section===group?'':'<h4>'+group+'</h4>';section=group;
  const status=c.running?'执行中':c.pending?'待确认':c.dot?'有新回复':c.draft?.trim()||c.files?.length?'有草稿':'';
  return head+'<button data-visit="'+i+'" class="indexRow">'+icon(c.running?'wave':c.pin?'pin':'chat')+
   '<span><strong>'+esc(c.title||'新对话')+'</strong><small>'+esc(p.name)+'</small></span>'+
   (status?'<em>'+status+'</em>':'')+'</button>';
 }).join('');
 panel('最近对话','<section id="recentList">'+(buttons||'<p class="emptyList">还没有其他对话</p>')+
  '<p>长按底栏「首页」也可以切换对话。</p></section>'+btn('search','search','搜索全部对话'));
 $('#recentList').onclick=e=>{
  const b=e.target.closest('[data-visit]');if(!b)return;
  const row=rows[+b.dataset.visit];
  if(!row||!state.projects.includes(row.p)||!row.p.chats.includes(row.c)||row.c.archived){
   recentChats();toast('这段对话已变动，请重新选择');return;
  }
  state.pid=state.projects.indexOf(row.p);go(row.c.id);
 };
}
