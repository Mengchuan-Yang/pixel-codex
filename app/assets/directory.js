'use strict';
// Search state is per chat and per WebView lifetime. The persistent workspace
// never contains transcripts, the selected snippets or the query.
const directoryState=new WeakMap();
const directoryFilters=[['all','全部'],['stars','收藏'],['code','代码'],['files','文件'],['issues','异常']];
function excerpt(text,q,limit=90){
 const raw=String(text||'').trim(),at=q?raw.toLowerCase().indexOf(q.toLowerCase()):-1;
 const start=at<0?0:Math.max(0,at-20),end=start+Math.max(limit,q.length+35);
 return (start?'…':'')+raw.slice(start,end)+(end<raw.length?'…':'');
}
function filterTurns(messages,stars,kind,needle){
 const q=needle.trim().toLowerCase(),starred=new Set(stars);
 return messages.filter(m=>{
  if(kind==='stars'&&!starred.has(m.id))return false;
  if(kind==='code'&&!/(?:^|\n) {0,3}(?:`{3,}|~{3,})/.test(m.a||''))return false;
  if(kind==='files'&&!messagePaths(m).length)return false;
  if(kind==='issues'&&!m.error&&!['failed','interrupted'].includes(m.status))return false;
  return !q||[m.q,m.a,m.error].some(s=>s?.toLowerCase().includes(q));
 }).reverse();
}
function locateTurn(id,q=''){
 const target=[...flow.querySelectorAll('.turn')].find(e=>e.dataset.turn===id);
 if(!target)return false;
 flow.querySelector('.located')?.classList.remove('located');
 target.classList.add('located');
 const more=target.querySelector('details.long');if(more)more.open=true;
 const css=window.CSS?.highlights;
 css?.delete('found-text');
 let rect=null;
 if(q){
  const pattern=q.toLowerCase();
  for(const root of target.querySelectorAll('.user,.reply,.meta')){
   const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
   let n;
   while((n=walker.nextNode())){
    if(n.parentElement.closest('.katex-mathml,.snippet>div,script'))continue;
    const start=n.data.toLowerCase().indexOf(pattern);
    if(start<0||start+q.length>n.length)continue;
    const folded=n.parentElement.closest('.snippet pre[hidden]');
    if(folded)setCodeFold(folded,false);
    const range=new Range();
    range.setStart(n,start);range.setEnd(n,start+q.length);
    rect=range.getBoundingClientRect();
    const box=n.parentElement.closest('pre,.tableScroll,.katex-display');
    if(box)box.scrollLeft+=rect.left-box.getBoundingClientRect().left-20;
    if(css&&window.Highlight)css.set('found-text',new Highlight(range));
    break;
   }
   if(rect)break;
  }
 }
 const y=(rect||target.getBoundingClientRect()).top;
 const margin=Math.min(sc.clientHeight*.42,parseFloat(getComputedStyle(sc).scrollPaddingTop)||92);
 sc.scrollTop+=y-sc.getBoundingClientRect().top-margin;
 updateJump();
 return true;
}
function turnDirectory(){
 const c=current(),p=proj();if(!c)return;
 const d=directoryState.get(c)||{query:'',kind:'all',top:0,count:50,chosen:new Set(),select:false};
 directoryState.set(c,d);
 panel('对话目录','<section class="directory"><div class="findHead">'+
  '<input id="turnQuery" type="search" maxlength="120" autocomplete="off" placeholder="搜索这段对话" aria-label="搜索问题和回复">'+
  '<div class="filters">'+directoryFilters.map(([key,label])=>'<button data-filter="'+key+'">'+label+'</button>').join('')+'</div>'+
  '<div class="indexActions"><small role="status" id="turnCount"></small><button id="olderScan"></button><button id="selectTurns"></button></div></div>'+
  '<div id="turnList"></div><div class="indexActions selection" hidden><button id="selectFound"></button>'+
  '<button id="exportSelected" class="primary"></button></div></section>',true);
 const holder=$('.directory'),list=$('#turnList'),field=$('#turnQuery'),more=$('#olderScan');
 const version=surfaceVersion;
 const active=()=>version===surfaceVersion&&holder.isConnected&&body.classList.contains('modal')&&current()===c&&p===proj();
 let rows=[],loading=false,stop=false,notice='';
 const present=new Set(c.messages.map(m=>m.id));
 for(const id of d.chosen)if(!present.has(id))d.chosen.delete(id);
 function summary(){
  $('#turnCount').textContent=notice||(d.query||d.kind!=='all'?rows.length+' 条匹配':(c.older?'已读 ':'共 ')+c.messages.length+' 轮');
  more.hidden=!c.older&&!loading;
  more.textContent=loading?'停止读取':'读取更早';
  $('#selectTurns').textContent=d.select?'完成':'选择';
  $('.selection').hidden=!d.select;
  if(d.select){
   $('#selectFound').textContent=rows.length&&rows.every(m=>d.chosen.has(m.id))?'取消全选':'全选结果';
   $('#selectFound').disabled=!rows.length;
   const out=$('#exportSelected');out.disabled=!d.chosen.size;
   out.textContent='导出'+(d.chosen.size?' '+d.chosen.size+' 轮':'');
  }
 }
 function show(reset=false){
  if(!active())return;
  if(reset){d.count=50;d.top=sheet.scrollTop=0}
  rows=filterTurns(c.messages,c.stars,d.kind,d.query);
  for(const b of holder.querySelectorAll('[data-filter]'))b.ariaPressed=String(b.dataset.filter===d.kind);
  const markup=rows.slice(0,d.count).map((m,i)=>{
   const star=c.stars?.includes(m.id),issue=m.error||({failed:'执行失败',interrupted:'已停止',inProgress:'正在处理'})[m.status];
   const text=m.a||m.error||issue||'暂无文字回复';
   return '<button class="indexRow" data-result="'+i+'"'+(d.select?' aria-pressed="'+d.chosen.has(m.id)+'"':'')+'>'+
    (d.select?'<i>'+icon('check')+'</i>':'')+'<span><strong>'+(star?icon('pin'):'')+highlight(excerpt(m.q||'查看回复',d.query,60),d.query)+'</strong>'+
    '<small>'+highlight(excerpt(text,d.query),d.query)+'</small>'+(issue?'<em>'+esc(excerpt(issue,'',52))+'</em>':'')+'</span></button>';
  }).join('')+(rows.length>d.count?'<button id="moreTurns" class="row">继续显示 '+Math.min(rows.length-d.count,50)+' 轮</button>':'')+
   (rows.length?'':'<p class="emptyList">'+(!c.messages.length?'还没有消息':c.older?'已读部分没有匹配，试试读取更早的消息。':'没有匹配的消息')+'</p>');
  // Preserve selection/focus and avoid relayout when an IME repeats input.
  drawControl(list,markup);
  summary();
 }
 field.value=d.query;
 field.oninput=()=>{d.query=field.value.trim();notice='';show(true)};
 field.onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing&&e.keyCode!==229)field.blur()};
 for(const b of holder.querySelectorAll('[data-filter]'))b.onclick=()=>{d.kind=b.dataset.filter;notice='';show(true)};
 $('#selectTurns').onclick=()=>{d.select=!d.select;d.chosen.clear();show()};
 $('#selectFound').onclick=()=>{
  const clear=rows.every(m=>d.chosen.has(m.id));
  for(const m of rows)if(clear)d.chosen.delete(m.id);else d.chosen.add(m.id);
  show();
 };
 $('#exportSelected').onclick=()=>{
  d.top=sheet.scrollTop;
  const batch=c.messages.filter(m=>d.chosen.has(m.id));
  if(batch.length!==d.chosen.size){show();return toast('消息已更新，请重新选择')}
  confirmTranscript(p,c,batch,d);
 };
 list.onclick=e=>{
  if(e.target.closest('#moreTurns')){d.count+=50;show();return}
  const row=e.target.closest('[data-result]');if(!row)return;
  const m=rows[+row.dataset.result];
  if(!m||!c.messages.some(x=>x.id===m.id)){show();return toast('消息已更新')}
  if(d.select){
   if(!d.chosen.delete(m.id))d.chosen.add(m.id);
   row.ariaPressed=String(d.chosen.has(m.id));controlMarkup.delete(list);summary();return;
  }
  d.top=sheet.scrollTop;
  closePanel();
  if(!locateTurn(m.id,d.query))toast('暂时无法定位，请刷新');
 };
 more.onclick=async()=>{
  if(loading){stop=true;more.textContent='正在停止';return}
  if(!service||!c.remote)return toast('请先连接本机服务');
  if(c.loading)return toast('正在同步，请稍后再试');
  const cursor=c.older,first=c.messages[0]?.id,remote=c.remote;
  const seen=new Set(),ids=new Set(c.messages.map(m=>m.id)),pages=[];
  let after=cursor;
  loading=true;stop=false;notice='正在读取…';summary();
  try{
   while(after&&!stop&&active()){
    if(seen.has(after))throw Error('历史分页重复');
    seen.add(after);
    const page=await rpc('read',{cwd:p.cwd,remote,cursor:after});
    if(!active())return;
    if(page.cursor&&seen.has(page.cursor))throw Error('历史分页重复');
    pages.push(page.messages.filter(m=>{
     if(!m.id||ids.has(m.id))return false;
     ids.add(m.id);return true;
    }));
    after=page.cursor;notice='已读 '+ids.size+' 轮';summary();
   }
   if(!active())return;
   if(c.loading||remote!==c.remote||cursor!==c.older||first!==c.messages[0]?.id)throw Error('历史已更新');
   const h=sc.scrollHeight,top=sc.scrollTop;
   c.messages=[...pages.reverse().flat(),...c.messages];c.older=after;
   rememberOutputs(p,c);paint(c);
   sc.scrollTop=top+sc.scrollHeight-h;
   notice=stop?'已暂停 · '+c.messages.length+' 轮':'';
  }catch(e){notice=e.error||e.message||'读取失败，请重试'}
  finally{loading=false;if(active())show()}
 };
 show();sheet.scrollTop=d.top;
}

function* transcriptChunks(title,messages,withQuestion){
 function* blocks(){
  yield '# '+title.replace(/\s+/g,' ').trim()+'\n';
  for(const [i,m] of messages.entries()){
   yield '\n---\n\n## 第 '+(i+1)+' 轮\n\n';
   if(withQuestion&&m.q)yield '### 我\n\n'+m.q+'\n\n';
   yield '### Codex\n\n'+(m.a||'（无文字回复）')+'\n';
   if(m.status==='failed'||m.status==='interrupted')yield '\n> '+(m.status==='failed'?'执行失败':'已停止')+'\n';
  }
 }
 let chunk='';
 for(const block of blocks()){
  let start=0;
  while(start<block.length){
   let end=Math.min(start+49152-chunk.length,block.length);
   if(end<block.length&&/[\uD800-\uDBFF]/.test(block[end-1]))end--;
   chunk+=block.slice(start,end);start=end;
   if(chunk.length>=49151){yield chunk;chunk=''}
  }
 }
 if(chunk)yield chunk;
}
function confirmTranscript(p,c,batch,d){
 if(!batch.length)return;
 if(batch.some(m=>m.status==='inProgress'))return toast('请先取消选择正在生成的回复');
 panel('导出对话','<section id="exportPanel"><p>'+esc(c.title)+' · '+batch.length+' 轮</p>'+
  '<div class="modes"><button class="chosen" aria-pressed="true">问题与回复</button><button aria-pressed="false">只要回复</button></div>'+
  '<p>将按对话顺序保存为 Markdown。正文可能包含个人信息和文件路径，操作记录、草稿和附件原件不会导出。</p>'+
  '<details><summary>核对所选内容</summary><pre class="docPreview"></pre></details>'+
  '<p role="status">保存位置 · 手机下载目录</p>'+
  '<button id="writeTranscript" class="primary">保存到下载目录</button><button id="backToList" class="row">返回选择</button></section>');
 const box=$('#exportPanel'),progress=box.querySelector('[role=status]'),write=$('#writeTranscript');
 const live=()=>box.isConnected&&body.classList.contains('modal')&&current()===c&&proj()===p;
 let both=true;
 const options=[...box.querySelectorAll('.modes button')];
 function preview(){
  const first=transcriptChunks(c.title,batch,both).next().value;
  box.querySelector('pre').textContent=first.slice(0,3500)+(first.length>3500?'\n… 仅预览开头':'');
 }
 options.forEach((b,i)=>b.onclick=()=>{
  both=!i;
  for(const el of options){el.classList.toggle('chosen',el===b);el.ariaPressed=String(el===b)}
  preview();
 });
 preview();
 $('#backToList').onclick=turnDirectory;
 write.onclick=async()=>{
  write.disabled=true;options.forEach(b=>b.disabled=true);
  const id=nonce(),name=Conversation.begin(id);
  try{
   if(!name)throw Error();
   let n=0;
   for(const chunk of transcriptChunks(c.title,batch,both)){
    if(!live())return;
    if(!Conversation.append(id,chunk))throw Error();
    n+=chunk.length;
    progress.textContent='正在保存 · '+n.toLocaleString()+' 字符';
    await new Promise(resolve=>setTimeout(resolve,0));
   }
   if(!live())return;
   if(!Conversation.finish(id))throw Error();
   d.chosen.clear();d.select=false;
   panel('已保存到下载目录','<p>'+batch.length+' 轮 · Markdown</p>'+filePaths(p,'Download/'+name)+
    '<button id="savedTranscript" class="primary">查看导出文件</button>'+btn('directory','back','返回目录'));
   $('#sheet .localPaths').open=true;
   $('#savedTranscript').onclick=()=>openLocal('Download/'+name);
  }catch{
   if(live()){progress.textContent='保存失败，请检查可用空间后重试';write.disabled=false;options.forEach(b=>b.disabled=false)}
  }finally{Conversation.cancel(id)}
 };
}
