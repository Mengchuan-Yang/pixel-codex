'use strict';
let hits=[],queryId=0;
function search(){
 ++queryId;
 panel('搜索与收藏','<input id="needle" type="search" placeholder="关键词或文件名" maxlength="120">'+
  '<div class="pills"><select id="searchScope"><option value="-1">全部项目</option>'+
  state.projects.map((p,i)=>'<option value="'+i+'">'+esc(p.name)+'</option>').join('')+'</select>'+
  '<select id="searchKind"><option value="">所有消息</option><option value="image">图片</option><option value="video">视频</option><option value="doc">文档</option><option value="file">附件 / 成果</option></select></div>'+
  '<label>消息日期（可选）<input type="date" id="day"></label>'+
  '<div class="pills">'+btn('runSearch','search','全文搜索','')+btn('stars','pin','收藏','')+btn('archives','folder','本机归档','')+'</div>'+
  '<p id="progress">输入时筛选已读内容，点全文搜索查询全部历史。</p><div id="matches"></div>');
 const field=$('#needle');
 field.oninput=()=>{
  ++queryId;hits=[];
  if($('#day').value||$('#searchKind').value){
   $('#matches').innerHTML='';
   $('#progress').textContent='点全文搜索，按当前条件查询历史。';return;
  }
  const q=field.value.trim().toLowerCase();
  $('#progress').textContent='本机草稿与已读内容';
  $('#matches').innerHTML=state.projects.map((p,i)=>{
   if(+$('#searchScope').value>=0&&+$('#searchScope').value!==i)return '';
   const rows=chatRows(p.chats.filter(c=>[p.name,c.title,c.draft,...c.messages.flatMap(m=>[m.q,m.a])].join(' ').toLowerCase().includes(q)),i);
   return rows?'<h4>'+esc(p.name)+'</h4>'+rows:'';
  }).join('');
 };
 field.onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing&&e.keyCode!==229)fullSearch()};
 for(const sel of ['#searchScope','#searchKind','#day'])$(sel).onchange=field.oninput;
 field.focus();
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
 list.innerHTML='';hits=[];let errors=0,num=0;
 function add(p,c,turn,s){
  const pos=hits.push({p,c,turn})-1;
  list.insertAdjacentHTML('beforeend','<button class="hit" data-a="hit:'+pos+'"><small>'+esc(p.name)+' · '+highlight(c.title,q)+'</small>'+highlight(s||'进入会话',q)+'</button>');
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
  if(!from&&!kind)for(const c of p.chats)if(c.draft?.toLowerCase().includes(q.toLowerCase()))add(p,c,null,'草稿 · '+c.draft.slice(0,110));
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
     }catch{errors++}
    }
    order(p);
   }while(cursor);
  }catch{errors++}
 }
 if(alive())progress.textContent=hits.length+' 个结果'+(errors?' · '+errors+' 处未能读取':'');
}
async function jumpToTurn(p,c,turn){
 state.pid=state.projects.indexOf(p);go(c.id);
 if(!turn)return;
 const seen=new Set();
 const locate=()=>c.messages.some(m=>m.id===turn);
 while(current()===c){
  if(c.loading){await new Promise(r=>setTimeout(r,80));continue}
  if(locate()){
   const el=[...flow.querySelectorAll('.turn')].find(e=>e.dataset.turn===turn);
   if(!el)break;
   const more=el.querySelector('.long');if(more)more.open=true;
   el.scrollIntoView({block:'start'});el.classList.add('located');return;
  }
  if(!service||!c.older||seen.has(c.older))break;
  seen.add(c.older);await loadCurrent(true,true);
 }
 if(current()===c)toast('无法定位该轮，请刷新后再试');
}
function historyAction(key,i){
 if(key==='hit'){if(!hits[i])return true;const {p,c,turn}=hits[i];if(state.projects.includes(p))jumpToTurn(p,c,turn);return true}
 if(key==='runSearch'||key==='stars'||key==='archives'){fullSearch(key==='runSearch'?'all':key);return true}
 if(key==='archive'){
  const c=current();if(c.running||c.pending)return toast('请先等待任务结束'),true;
  c.archived=!c.archived;save();if(c.archived)go(null);else closePanel();return true;
 }
 return false;
}
