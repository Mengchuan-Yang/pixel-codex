'use strict';
// Only animate live glass while interacting or returning to rest.
(()=>{
 const tray=document.querySelector('footer');
 let height=-1,light,rect;
 const sync=()=>{
  const next=tray.offsetHeight;
  if(next===height)return;
  const active=!state.browse&&!state.hub;
  const end=active&&atEnd();
  height=next;
  for(const id of ['#stage','#hub','#catalog']){
   $(id).style.setProperty('--tray',height+'px');
  }
  if(end&&!drag)toEnd();
 };
 // Match the refractive plane to the actual sheet, including IME insets.
 new ResizeObserver(([entry])=>{
  const overlay=$('#sheetLens'),next=(entry.borderBoxSize?.[0]?.blockSize??sheet.offsetHeight)+'px';
  if(overlay.style.height!==next)overlay.style.height=next;
 }).observe(sheet,{box:'border-box'});
 new ResizeObserver(sync).observe(tray);
 sync();
 // Keep the original filter untouched. The active pointer has its own lens.
 const lens=$('#liquid-lens').cloneNode(true);
 lens.id='liquid-lens-motion';
 $('#liquid-lens').after(lens);
 // During scrolling many controls share the same vertical motion. Reuse
 // nearby displacement fields instead of invalidating the
 // SVG graph on each scroll event. The touch lens remains continuous.
 const fieldCount=12,fields=new Map([[0,'url("#liquid-lens")']]);
 function reshape(filter,x,y,pressure){
  const map=filter.querySelector('feImage'),warp=filter.querySelector('feDisplacementMap');
  // Overscan keeps the map opaque over the lens at both extremes.
  const w=pressure*8+Math.abs(x)*26,h=pressure*8+Math.abs(y)*26;
  const percent=v=>v.toFixed(2)+'%';
  map.setAttribute('x',percent(-w/2+x*15));
  map.setAttribute('y',percent(-h/2+y*15));
  map.setAttribute('width',percent(100+w));
  map.setAttribute('height',percent(100+h));
  warp.setAttribute('scale',(12+pressure*10).toFixed(2));
 }
 function scrollLens(step){
  if(!fields.has(step)){
   const filter=$('#liquid-lens').cloneNode(true);
   filter.id='liquid-lens-scroll-'+step;
   reshape(filter,0,step/fieldCount,Math.abs(step)/fieldCount);
   lens.after(filter);
   fields.set(step,'url("#'+filter.id+'")');
  }
  return fields.get(step);
 }
 const reduced=matchMedia('(prefers-reduced-motion: reduce), (prefers-reduced-transparency: reduce)');
 const enabled=()=>!document.hidden&&state.skin==='glass'&&!state.reduceMotion&&!state.reduceGlass&&!reduced.matches;
 const clampUnit=x=>Math.max(-1,Math.min(1,x));
 let previousStep=null,scrolling=false,group=[],frame=0,last=0,release=0,pointer=null;
 let x=0,y=0,pressure=0,tx=0,ty=0,goal=0;
 function detach(){
  for(const node of group){
   node.classList.remove('liquidMotion');
   node.style.removeProperty('--scrollLens');
  }
  if(scrolling)for(const node of smallLenses)node.classList.remove('glideLens');
  scrolling=false;previousStep=null;
  group=[];
  if(frame)cancelAnimationFrame(frame);
  frame=last=release=0;
  x=y=pressure=tx=ty=goal=0;
 }
 function schedule(){if(!frame)frame=requestAnimationFrame(draw)}
 function draw(now){
  frame=0;
  if(!enabled()||!group[0]?.isConnected){reset();return}
  const dt=last?Math.min(48,Math.max(1,now-last)):16;
  last=now;
  if(now>=release)tx=ty=goal=0;
  const k=1-Math.exp(-dt/(goal?32:62));
  x+=(tx-x)*k;y+=(ty-y)*k;pressure+=(goal-pressure)*k;
  if(!goal&&pressure<.01){detach();return}
  if(scrolling){
   const step=Math.round(y*fieldCount);
   // The base and zero-displacement fields are identical. Stop the
   // animation as soon as the decaying impulse rounds back to zero.
   if(!goal&&!step){detach();return}
   if(step!==previousStep){
    const value=scrollLens(step);
    for(const node of group){
     node.style.setProperty('--scrollLens',value);
     node.classList.add('liquidMotion');
    }
    previousStep=step;
   }
  }else{
   reshape(lens,x,y,pressure);
   group[0].classList.add('liquidMotion');
  }
  if(release!==Infinity||Math.abs(x-tx)+Math.abs(y-ty)+Math.abs(pressure-goal)>.005)schedule();
 }
 function shine(e){
  if(!light||e.pointerId!==pointer)return;
  if(!light.isConnected||!enabled()){reset();return}
  const px=e.clientX-rect.left,py=e.clientY-rect.top;
  light.style.setProperty('--glowX',px+'px');
  light.style.setProperty('--glowY',py+'px');
  if(!group.length)return;
  tx=clampUnit(px/Math.max(1,rect.width)*2-1);
  ty=clampUnit(py/Math.max(1,rect.height)*2-1);
  goal=1;release=Infinity;schedule();
 }
 function clear(){
  light?.classList.remove('catchLight');light=null;pointer=null;
  if(group.length){release=0;schedule()}
 }
 function reset(){clear();detach()}
 document.addEventListener('pointerdown',e=>{
  if(!e.isPrimary||!enabled()){reset();return}
  const hit=e.target.closest('#composer,nav,header .tools,header .circle,.bar .tools,.bar .circle,.tile,.suggest,#toolSearch,#meter');
  if(!hit||e.target.closest('#attach,#attachShade'))return;
  reset();
  light=hit;pointer=e.pointerId;rect=hit.getBoundingClientRect();
  if(!hit.matches('.tile'))group=[hit];
  shine(e);hit.classList.add('catchLight');
 },true);
 document.addEventListener('pointermove',shine,{passive:true});
 for(const event of ['pointerup','pointercancel'])window.addEventListener(event,e=>{
  if(e.pointerId===pointer)clear();
 },true);
 // A scroll impulse bends the floating chrome towards the travel direction.
 // Ignore jumps to a new transcript, and sleep once the spring has settled.
 const trayLenses=[$('#composer'),$('nav')];
 // Each SVG backdrop needs a separate render pass, regardless of the
 // area. Keep the two large moving lenses, and let small controls use
 // their live blur during a fling. Touch and rest use the full lens.
 const smallLenses=[$('header .circle'),$('header .tools'),$('#meter')];
 const surfaces={
  scroll:trayLenses,
  catalogScroll:trayLenses,tiles:[$('#toolSearch'),$('nav')]
 };
 let sourceId,top=0,stamp=0;
 document.addEventListener('scroll',e=>{
  const node=e.target;
  if(!Object.hasOwn(surfaces,node.id)||light||!enabled()||body.classList.contains('open'))return;
  if(node===sc&&(state.hub||state.browse||!current()))return;
  const now=performance.now(),delta=node.scrollTop-top,elapsed=now-stamp;
  const same=node.id===sourceId;
  if(group.length&&(!same||!scrolling))detach();
  sourceId=node.id;top=node.scrollTop;stamp=now;
  if(!same||elapsed>90||!delta||Math.abs(delta)>innerHeight/2)return;
  if(!scrolling){
   scrolling=true;group=surfaces[node.id];
   if(node===sc)for(const item of smallLenses)item.classList.add('glideLens');
  }
  tx=0;ty=clampUnit(delta/Math.max(8,elapsed)*.48);goal=Math.abs(ty);
  release=now+46;schedule();
 },{capture:true,passive:true});
 for(const event of ['blur','resize','pagehide'])window.addEventListener(event,reset);
 document.addEventListener('visibilitychange',reset);
 reduced.addEventListener('change',reset);
})();
