'use strict';
async function memories(p,filter='',group=''){
 const box=desk('记忆库','<input id="memorySearch" type="search" placeholder="搜索主题和记忆">'+
  '<div class="deskBar" id="groups"></div><small id="matchCount">正在读取本机 Codex…</small><div id="records"></div>'+
  toolButton('back','记忆设置','back'),{back:()=>contextDesk(p)});
 const field=$('#memorySearch'),groups=$('#groups'),count=$('#matchCount'),records=$('#records');
 field.value=filter;
 let rows;
 try{rows=await rpc('memories',{action:'list'})}
 catch(e){count.textContent=e.error||'本机记忆暂不可用';return}
 if(!box.live())return;
 const categories=[...new Set(rows.map(r=>r.group))];
 if(!categories.includes(group))group='';
 function update(){
  const q=field.value.trim().toLocaleLowerCase();
  const left=groups.scrollLeft;
  groups.replaceChildren();records.replaceChildren();
  for(const name of ['',...categories]){
   const choice=document.createElement('button');choice.textContent=name||'全部';
   choice.setAttribute('aria-pressed',String(name===group));
   choice.onclick=()=>{group=name;update()};groups.append(choice);
  }
  groups.scrollLeft=left;
  const active=groups.querySelector('[aria-pressed=true]');
  if(active.offsetLeft<groups.scrollLeft)groups.scrollLeft=active.offsetLeft;
  else if(active.offsetLeft+active.offsetWidth>groups.scrollLeft+groups.clientWidth)
   groups.scrollLeft=active.offsetLeft+active.offsetWidth-groups.clientWidth;
  const result=rows.filter(r=>(!group||group===r.group)&&(r.group+' '+r.title+' '+r.date).toLocaleLowerCase().includes(q));
  count.textContent=result.length+' 条 · 本机 Codex 记忆摘要';
  function page(start){
   for(const r of result.slice(start,start+40)){
    const row=document.createElement('button');row.className='row recallItem';
    row.innerHTML='<small>'+esc(r.group)+' · '+esc(r.date)+(r.pending?' · '+(r.pending==='edit'?'已提交更正':'已提交遗忘'):'')+'</small><strong>'+esc(r.title)+'</strong>';
    row.onclick=async()=>{
     row.disabled=true;
     try{
      const detail=await rpc('memories',{action:'read',id:r.id});
      if(box.live())memoryEntry(r,detail,()=>memories(p,field.value,group));
     }catch(e){toast(e.error||'读取失败')}finally{row.disabled=false}
    };
    records.append(row);
   }
   if(start+40<result.length){
    const more=document.createElement('button');more.className='row';more.textContent='加载更多';
    more.onclick=()=>{more.remove();page(start+40)};records.append(more);
   }
  }
  page(0);
 }
 field.oninput=update;update();
}
function memoryEntry(row,detail,back){
 const original=detail.body;
 function show(){
  desk(row.group,'<p>'+esc(row.date)+'</p><pre class="docPreview">'+esc(original)+'</pre>'+
   (row.pending?'<p>已提交给 Codex，等待记忆整理。当前显示的是原摘要。</p>':
    toolsBar([['edit','编辑'],['forget','删除记忆']]))+toolButton('back','返回列表','back'),{
   back,edit:()=>confirmEntry('edit'),forget:()=>confirmEntry('forget')
  });
 }
 function confirmEntry(action){
  const edit=action==='edit';
  desk(edit?'编辑记忆':'删除这条记忆？',
   (edit?'<textarea class="sourceEditor" id="correction" maxlength="8000">'+esc(original)+'</textarea>':'<p>'+esc(row.title)+'</p>')+
   '<p>将通过 Codex 本机记忆扩展提交'+(edit?'更正':'遗忘请求')+'，后台整理后生效。原始会话和请求记录会保留。</p>'+
   toolButton('confirm',edit?'提交更正':'确认提交遗忘','','primary')+toolButton('cancel','取消'),{
   cancel:show,confirm:async box=>{
    await rpc('memories',{action,id:row.id,text:edit?$('#correction').value:'',confirmed:true});
    if(box.live()){toast('已提交，等待 Codex 整理');back()}
   }});
 }
 show();
}
