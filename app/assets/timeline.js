'use strict';
// Keep only the mounted conversation. A refresh can change older rows, so
// compare their presentation even if the currently streaming ID is unchanged.
let mountedTurns=null;
// Use layout coordinates within #flow. A tab transition may still be
// translating it, so viewport rectangles would bake in the animation.
function visibleTurns(){
 return mountedTurns?.nodes||flow.querySelectorAll?.(':scope > .turn');
}
function readPosition(){
 if(atEnd())return {top:null};
 const top=sc.scrollTop,nodes=visibleTurns();
 if(!nodes?.length)return {top};
 const line=top+Math.min(sc.clientHeight*.42,parseFloat(getComputedStyle(sc).scrollPaddingTop)||92);
 let lo=0,hi=nodes.length-1;
 while(lo<hi){
  const mid=(lo+hi)>>1,row=nodes[mid];
  if(row.offsetTop+row.offsetHeight<=line)lo=mid+1;else hi=mid;
 }
 // The stored state may outlive the cached DOM. Keep just the identifiers
 // and screen offsets, including neighbours in case a turn disappears.
 const marks=[];
 for(const index of [lo,lo+1,lo-1]){
  const row=nodes[index];
  if(!row)continue;
  const mark={index,id:row.dataset.turn,y:row.offsetTop-top};
  if(index===lo&&row.hasAttribute('data-live')){
   const offset=replyOffset(row);
   if(line>=row.offsetTop+offset)mark.reply=offset;
  }
  marks.push(mark);
 }
 return {top,marks};
}
function replyOffset(row){
 const reply=row.querySelector('.reply');
 return reply?.offsetHeight?reply.getBoundingClientRect().top-row.getBoundingClientRect().top:0;
}
function restorePosition(position){
 if(position?.top==null){toEnd();return}
 let top=position.top;
 if(position.marks){
  const nodes=visibleTurns();
  for(const {index,id,y,reply} of position.marks){
   let row=nodes[index];
   if(row?.dataset.turn!==id)row=Array.prototype.find.call(nodes,n=>n.dataset.turn===id);
   if(row){
    top=row.offsetTop-y;
    if(reply!=null)top+=replyOffset(row)-reply;
    break;
   }
  }
 }
 sc.scrollTop=top;
 updateJump();
}
function turnSnapshot(c,m){
 return {id:m.id,q:m.q,a:m.a,meta:JSON.stringify([
  m.status,m.error,m.steps,m.runtime,!!c.stars?.includes(m.id),
  m.status==='inProgress'&&!!c.running,c.submitted?.turn===m.id?c.submitted:null
 ])};
}
function reusablePage(c){
 return c?.messages.length&&!c.approval&&!c.sending&&!c.readError;
}
function indexTranscript(c){
 mountedTurns=null;
 if(!reusablePage(c)||!flow.querySelectorAll)return;
 const nodes=[...flow.querySelectorAll(':scope > .turn')];
 if(nodes.length!==c.messages.length||flow.childElementCount!==nodes.length+(c.older?1:0))return;
 mountedTurns={chat:c,list:c.messages,nodes,rows:c.messages.map(m=>turnSnapshot(c,m)),older:!!c.older};
}
function replaceTurn(c,nodes,i){
 const reading=captureReading(nodes[i]);
 const replacement=turnElement(c,i);
 nodes[i].replaceWith(replacement);nodes[i]=replacement;
 restoreReading(replacement,reading);
}
// Only a status packet can opt in. A history read, prepend, star, change of
// chat or approval must always take the general reconciliation path.
function streamingRow(c,item){
 const old=mountedTurns;
 if(!item||!old||old.chat!==c||!reusablePage(c)||old.list!==c.messages||
    old.older!==!!c.older||old.rows.length!==c.messages.length||
    old.rows.at(-1).id!==item.id||c.messages.at(-1)!==item||
    old.nodes.at(-1)!==flow.lastElementChild)return null;
 return old.nodes.at(-1);
}
// While a task runs, answer-only changes cannot add an output gallery
// or reply actions. Leave the question, operation log and status mounted.
function patchAnswer(c,item,row){
 if(!row||item.status!=='inProgress'||finding||row.classList.contains('located')||
    row.querySelector('.webRunning'))return false;
 const i=c.messages.length-1,prev=mountedTurns.rows[i],next=turnSnapshot(c,item);
 if(prev.q!==next.q||prev.meta!==next.meta||prev.a===next.a)return false;
 const reply=row.querySelector(':scope>.reply.rich');
 if(!reply)return false;
 const html=markdown(item.a,item),p=reply.firstElementChild;
 // Update a plain paragraph in place only when the renderer returned
 // exactly the literal answer. A markdown or math transition reparses it.
 if(p?.tagName==='P'&&reply.childElementCount===1&&p.childNodes.length===1&&
    p.firstChild.nodeType===3&&html==='<p>'+item.a+'</p>\n'&&!/[<$\\&]/.test(item.a)){
  p.firstChild.data=item.a;
 }else{
  const reading=captureReading(row);
  reply.innerHTML=html;
  typeset(row);restoreReading(row,reading);
 }
 indexedText.delete(row);
 mountedTurns.rows[i]=next;
 return true;
}
function patchTranscript(c,latest=null){
 if(streamingRow(c,latest)){
  const i=c.messages.length-1;
  replaceTurn(c,mountedTurns.nodes,i);
  mountedTurns.rows[i]=turnSnapshot(c,latest);
  return true;
 }
 const old=mountedTurns;
 if(!old||old.chat!==c||!reusablePage(c)||old.nodes[0].parentNode!==flow)return false;
 const start=c.messages.findIndex(m=>m.id===old.rows[0].id),end=start+old.rows.length;
 if(start<0||end>c.messages.length)return false;
 const changed=[],rows=[],nodes=[];
 for(let i=0;i<c.messages.length;i++){
  const m=c.messages[i],next=turnSnapshot(c,m);
  rows.push(next);
  if(i<start||i>=end)continue;
  const prev=old.rows[i-start],node=old.nodes[i-start];
  if(m.id!==prev.id||node.parentNode!==flow)return false;
  if(next.q!==prev.q||next.a!==prev.a||next.meta!==prev.meta)changed.push(i);
  nodes[i]=node;
 }
 // For wholesale replacements fall back to the single-pass renderer.
 if(changed.length>15&&changed.length>old.nodes.length/2)return false;
 if(start){
  for(let i=start;i<end;i++)nodes[i].dataset.index=i;
 }
 function insert(from,to,before){
  if(from===to)return;
  const fragment=document.createDocumentFragment();
  for(let i=from;i<to;i++){
   const node=turnElement(c,i);
   nodes[i]=node;fragment.append(node);
  }
  flow.insertBefore(fragment,before);
 }
 insert(0,start,old.nodes[0]);insert(end,c.messages.length,null);
 if(old.older&&!c.older)flow.firstElementChild.remove();
 if(!old.older&&c.older)flow.insertAdjacentHTML('afterbegin',historyButton());
 for(const i of changed)replaceTurn(c,nodes,i);
 mountedTurns={chat:c,list:c.messages,rows,nodes,older:!!c.older};
 return true;
}
function turnElement(c,index){
 const template=document.createElement('template');
 template.innerHTML=turnMarkup(c,c.messages[index],index);
 const node=template.content.firstElementChild;
 typeset(node);
 return node;
}

// Keep at most one recently visited text timeline for a quick round trip.
// Active tasks, preview surfaces, very large pages and hidden apps opt out.
let recentTimeline=null,expireTimeline=0;
function cacheableTimeline(previous){
 return previous&&!previous.chat.running&&reusablePage(previous.chat)&&
  previous.nodes.length>=25&&previous.nodes.length<=600&&
  !flow.querySelector('.filePeek,.album,.webRunning,img,iframe')&&
  flow.textContent.length<=350000&&flow.querySelectorAll('*').length<=12000;
}
// Hub and Projects are siblings of the transcript. Keep its layout behind
// an inert display lock until the same 45 s expiry as the previous chat.
function parkForTabs(){
 const stage=$('#stage');
 if(stage.inert)return true;
 if(document.hidden||!('inert' in stage)||!window.CSS?.supports('content-visibility','hidden')||
    !cacheableTimeline(mountedTurns))return false;
 forgetTimeline();
 stage.inert=true;
 recentTimeline={index:mountedTurns,root:flow,stage};
 mountedTurns=null;
 expireTimeline=setTimeout(forgetTimeline,45000);
 return true;
}
function forgetTimeline(){
 if(recentTimeline?.locked)recentTimeline.root.remove();
 if(recentTimeline?.stage){
  recentTimeline.stage.inert=false;
  recentTimeline.root.replaceChildren();
 }
 clearTimeout(expireTimeline);recentTimeline=null;
}
document.addEventListener('visibilitychange',()=>{if(document.hidden)forgetTimeline()});
function exchangeTimeline(c){
 if(recentTimeline?.stage){
  const cached=recentTimeline;
  clearTimeout(expireTimeline);recentTimeline=null;
  cached.stage.inert=false;
  if(cached.index.chat!==c)return false;
  mountedTurns=cached.index;
  flow.querySelector('.located')?.classList.remove('located');
  return patchTranscript(c);
 }
 const previous=mountedTurns;
 const hit=c&&recentTimeline?.index.chat===c?recentTimeline:null;
 if(document.hidden||!flow.replaceWith){forgetTimeline();return false}
 if(hit){clearTimeout(expireTimeline);recentTimeline=null}
 const park=previous?.chat!==c&&cacheableTimeline(previous);
 if(!hit&&!park)return false;
 const next=hit?.root||document.createElement('div');
 // A disconnected document must recreate all layout objects on return.
 // Prefer a display lock over detaching a large text transcript. Never
 // retain active media or make a parked page focusable or searchable.
 if(park){
  forgetTimeline();
  const locked=!!window.CSS?.supports('content-visibility','hidden');
  recentTimeline={index:previous,root:flow,locked};
  expireTimeline=setTimeout(forgetTimeline,45000);
  if(locked){
   flow.setAttribute('aria-hidden','true');
   flow.id='parkedFlow';
   if(!next.isConnected)flow.after(next);
  }else flow.replaceWith(next);
 }else if(next.isConnected)flow.remove();
 else flow.replaceWith(next);
 flow=next;flow.id='flow';
 if(hit?.locked)flow.removeAttribute('aria-hidden');
 mountedTurns=hit?.index||null;
 if(!hit)return false;
 flow.querySelector('.located')?.classList.remove('located');
 return patchTranscript(c);
}
