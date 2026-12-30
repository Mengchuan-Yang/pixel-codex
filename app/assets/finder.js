'use strict';
// The transcript owns its index. Replacing a rendered row also invalidates
// the indexed text. No query, range or reading position enters saved state.
const indexedText=new WeakMap();
let finding=null;
function textRuns(turn){
 if(indexedText.has(turn))return indexedText.get(turn);
 const runs=[];
 let run;
 function walk(node){
  if(node.nodeType===3){
   if(!node.length)return;
   if(!run){run={text:'',leaves:[]};runs.push(run)}
   run.leaves.push({start:run.text.length,node});
   run.text+=node.data;return;
  }
  if(node.nodeType!==1)return;
  if(node.matches('.katex-mathml,.snippet>div,button:not(.inlineLink),script,style')){run=null;return}
  // Inline emphasis, links and syntax colouring don't break a phrase.
  // Separate paragraphs, table cells and code blocks do.
  const block=/^(?:BR|HR|P|DIV|H[1-6]|PRE|LI|TD|TH|TR|BLOCKQUOTE|SECTION)$/.test(node.tagName);
  if(block)run=null;
  for(let child=node.firstChild;child;child=child.nextSibling)walk(child);
  if(block)run=null;
 }
 for(const root of turn.querySelectorAll(':scope>.user,:scope>.reply,:scope>details.long>.reply,:scope>.meta'))walk(root);
 indexedText.set(turn,runs);
 return runs;
}
function renderedExcerpt(turn,lower){
 if(turn)for(const run of textRuns(turn)){
  if(run.text.toLowerCase().includes(lower))return run.text;
 }
}
function literalQuery(q){
 return new RegExp(q.replace(/[.*+?^$()|[\]{}\\]/g,'\\$&'),'giu');
}
// Retain integer offsets even for a very frequent character. Only construct
// DOM Ranges for the current occurrence and a small number of its neighbours.
function turnMatches(row,pattern){
 const blocks=[];
 let count=0;
 for(const run of textRuns(row)){
  pattern.lastIndex=0;
  let match;
  const offsets=[];
  while((match=pattern.exec(run.text))&&match[0].length)offsets.push(match.index);
  if(!offsets.length)continue;
  blocks.push({run,offsets,start:count});count+=offsets.length;
 }
 return {row,blocks,count};
}
function leafAt(leaves,n){
 let lo=0,hi=leaves.length;
 while(lo+1<hi){
  const mid=(lo+hi)>>1;
  if(leaves[mid].start<=n)lo=mid;else hi=mid;
 }
 return leaves[lo];
}
function foundRange(entry,i,length){
 const block=entry.blocks.findLast(b=>b.start<=i);
 if(!block)return null;
 const offset=block.offsets[i-block.start],end=offset+length,leaves=block.run.leaves;
 const a=leafAt(leaves,offset),b=leafAt(leaves,end-1);
 const range=new Range();
 range.setStart(a.node,offset-a.start);range.setEnd(b.node,end-b.start);
 return range;
}
function clearFound(){
 const css=window.CSS?.highlights;
 css?.delete('found-text');css?.delete('found-near');
 flow.querySelector?.('.located')?.classList.remove('located');
}
function markFound(entry,i,length,move){
 clearFound();
 const target=entry.row;
 target.classList.add('located');
 const range=length?foundRange(entry,i,length):null;
 const css=window.CSS?.highlights;
 if(range&&css&&window.Highlight){
  const nearby=new Highlight();
  for(let j=Math.max(0,i-12);j<Math.min(entry.count,i+13);j++){
   if(j!==i)nearby.add(foundRange(entry,j,length));
  }
  if(nearby.size)css.set('found-near',nearby);
  css.set('found-text',new Highlight(range));
 }
 if(!move)return;
 const start=range?.startContainer.parentElement;
 const more=(start||target.querySelector('.reply'))?.closest('details.long');
 if(more)more.open=true;
 const folded=start?.closest('.snippet pre[hidden]');
 if(folded)setCodeFold(folded,false);
 const box=start?.closest('pre,.tableScroll,.katex-display');
 if(box){
  const r=range.getClientRects()[0],b=box.getBoundingClientRect();
  if(r&&(r.left<b.left||r.right>b.right))box.scrollLeft+=r.left-b.left-18;
 }
 const rect=range?.getClientRects()[0]||target.getBoundingClientRect();
 const inset=parseFloat(getComputedStyle(sc).scrollPaddingTop)||92;
 sc.scrollTop+=rect.top-sc.getBoundingClientRect().top-Math.min(sc.clientHeight*.55,inset);
 updateJump();
}
// Global history and links to an output keep their own back navigation.
function locateTurn(id,q=''){
 const row=Array.prototype.find.call(visibleTurns(),n=>n.dataset.turn===id);
 if(!row)return false;
 const entry=q?turnMatches(row,literalQuery(q)):{row};
 markFound(entry,0,q.length,true);
 return true;
}
function collectFound(f){
 const allowed=new Set(filterTurns(f.chat.messages,f.chat.stars,f.kind,'').map(m=>m.id));
 const old=f.byRow;
 const entries=[],byRow=new Map();
 let total=0;
 for(const row of visibleTurns()){
  if(!allowed.has(row.dataset.turn))continue;
  const entry=old?.get(row)||turnMatches(row,f.pattern);
  byRow.set(row,entry);
  if(!entry.count)continue;
  entry.base=total;total+=entry.count;entries.push(entry);
 }
 Object.assign(f,{entries,byRow,total});
}
function showFound(index,move=true){
 const f=finding;
 index=(index+f.total)%f.total;
 const entry=f.entries.findLast(t=>t.base<=index),i=index-entry.base;
 if(move||entry!==f.entry||i!==f.within)markFound(entry,i,f.query.length,move);
 f.entry=entry;f.within=i;f.index=index;
 const text=(index+1)+' / '+f.total;
 const count=$('#findCount');
 if(count.textContent!==text)count.textContent=text;
 $('#findPrev').disabled=$('#findNext').disabled=f.total===1;
}
function refreshFound(){
 if(!finding)return;
 const f=finding;
 if(f.chat!==current()){endFinding();return}
 collectFound(f);
 if(!f.total){endFinding();toast('对话已更新，没有匹配的正文');return}
 const next=f.entries.find(t=>t.row.dataset.turn===f.entry.row.dataset.turn);
 showFound(next?next.base+Math.min(next.count-1,f.within):Math.min(f.index,f.total-1),false);
}
function endFinding(returnToOrigin=false){
 if(!finding)return;
 const position=returnToOrigin?finding.origin:readPosition();
 finding=null;
 $('#findBar').hidden=true;
 $('#findQuery').textContent='';
 body.classList.remove('finding');
 clearFound();
 if(returnToOrigin)restoreReading(flow,position,true);
 restorePosition(position);
}
function startFinding(id,d){
 const q=d.query;
 if(!q){endFinding();return locateTurn(id)}
 const chat=current();
 const f={chat,query:q,kind:d.kind,pattern:literalQuery(q)};
 collectFound(f);
 const entry=f.entries.find(t=>t.row.dataset.turn===id);
 if(!entry){
  endFinding();
  if(!locateTurn(id))return false;
  toast('仅在原文中匹配，已定位到这一轮');return true;
 }
 f.origin=finding?.origin||{...readPosition(),...captureReading(flow)};
 finding=f;
 const bar=$('#findBar');
 if(!bar.firstElementChild){
  bar.innerHTML='<button id="findOrigin" aria-label="返回查找前的阅读位置">'+icon('back')+'<span>回原处</span></button>'+
   '<button id="findList" aria-label="返回对话目录"><span id="findQuery" dir="auto"></span><span id="findCount" role="status"></span></button>'+
   '<button id="findPrev" aria-label="上一处">'+icon('up')+'</button><button id="findNext" aria-label="下一处">'+icon('down')+'</button>'+
   '<button id="findClose" aria-label="结束查找，留在这里">'+icon('close')+'</button>';
  $('#findOrigin').onclick=()=>endFinding(true);
  $('#findList').onclick=turnDirectory;
  $('#findPrev').onclick=()=>showFound(finding.index-1);
  $('#findNext').onclick=()=>showFound(finding.index+1);
  $('#findClose').onclick=()=>endFinding();
 }
 $('#findQuery').textContent=q;
 bar.hidden=false;
 body.classList.add('finding');
 showFound(entry.base);
 return true;
}
