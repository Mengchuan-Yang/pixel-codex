'use strict';
// CSS handles animation and shared surfaces. Translate tap locations into
// local highlights without an animation loop or a duplicate transcript.
(()=>{
 const tray=document.querySelector('footer');
 let height=-1,light;
 const sync=()=>{
  const next=tray.offsetHeight;
  if(next===height)return;
  const end=atEnd();
  height=next;
  body.style.setProperty('--tray',height+'px');
  if(end&&!drag)toEnd();
 };
 // Match the refractive plane to the actual sheet, including IME insets.
 new ResizeObserver(()=>{
  body.style.setProperty('--sheetSpan',sheet.offsetHeight+'px');
 }).observe(sheet);
 new ResizeObserver(sync).observe(tray);
 sync();
 function clear(){light?.classList.remove('catchLight');light=null}
 function shine(e){
  if(!light)return;
  const rect=light.getBoundingClientRect();
  light.style.setProperty('--glowX',(e.clientX-rect.left)+'px');
  light.style.setProperty('--glowY',(e.clientY-rect.top)+'px');
 }
 document.addEventListener('pointerdown',e=>{
  clear();
  if(!e.isPrimary||state.skin!=='glass'||state.reduceGlass||state.reduceMotion)return;
  light=e.target.closest('#composer,nav,header .tools,header .circle,.tile,.suggest,#toolSearch');
  if(!light)return;
  shine(e);light.classList.add('catchLight');
 },true);
 document.addEventListener('pointermove',shine,{passive:true});
 for(const k of ['pointerup','pointercancel','blur'])window.addEventListener(k,clear,true);
})();
