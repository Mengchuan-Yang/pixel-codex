'use strict';
// Keep the drag on the sheet title. The rest of the sheet stays a native
// scroll surface (editors, selectors, pinch zoom and text selection included).
let grip=null;
function releaseSheet(cancel=false){
 const g=grip;
 if(!g)return;
 grip=null;
 const dismiss=!cancel&&g.head.isConnected&&g.version===surfaceVersion&&
   (g.y>=g.distance||(g.y>32&&g.speed>.65));
 body.classList.remove('dragSheet');
 if(g.native&&nativePanel?.active)settleNativePanel(dismiss);
 else if(dismiss)closePanel(); // always respect the editor's unsaved-work guard
 for(const layer of g.layers)layer.style.removeProperty('--sheet-progress');
}
document.addEventListener('pointerdown',e=>{
 if(grip)releaseSheet(true);
 const head=e.target.closest('.sheetHead');
 if(!head||!body.classList.contains('modal')||!e.isPrimary||e.button!==0||e.target.closest('button'))return;
 head.setPointerCapture(e.pointerId);
 const height=Math.max(1,sheet.getBoundingClientRect().height);
 grip={height,id:e.pointerId,head,version:surfaceVersion,top:e.clientY,y:0,speed:0,time:e.timeStamp,
  start:null,layers:[sheet,$('#sheetLens'),shade],
  distance:Math.min(126,Math.max(58,height*.23))};
});
function trackSheet(e){
 const g=grip;
 if(!g||g.id!==e.pointerId)return;
 if(surfaceVersion!==g.version||!g.head.isConnected)return releaseSheet(true);
 const delta=e.clientY-g.top;
 if(g.start===null){
  if(Math.abs(delta)<4)return;
  // A drag can take over while the sheet is still arriving.
  g.start=new DOMMatrixReadOnly(getComputedStyle(sheet).transform).m42;
  g.y=g.start;
  body.classList.add('dragSheet');
  if(nativePanel?.active){
   g.native=true;
   g.start=g.y=PixelDevice.panelShift()/devicePixelRatio;
   PixelDevice.movePanel(nativePanel.id,'hold');
  }
 }
 const offset=g.start+delta;
 const y=offset<0?Math.max(-12,offset*.1):Math.min(offset,g.height);
 if(e.timeStamp>g.time){
  if(y!==g.y||e.timeStamp-g.time>70)g.speed=(y-g.y)/Math.max(8,e.timeStamp-g.time);
  g.time=e.timeStamp;
 }
 g.y=y;
 if(g.native&&nativePanel?.active)return;
 const progress=String(1-y/g.height);
 for(const layer of g.layers)layer.style.setProperty('--sheet-progress',progress);
}
document.addEventListener('pointermove',trackSheet);
document.addEventListener('pointerup',e=>{
 if(grip?.id===e.pointerId){trackSheet(e);releaseSheet()}
});
for(const event of ['pointercancel','lostpointercapture'])document.addEventListener(event,e=>{
 if(e.pointerId===grip?.id)releaseSheet(true);
});
for(const event of ['blur','resize','orientationchange'])window.addEventListener(event,()=>releaseSheet(true));

const readingSizes=[15,16,18,20];
function updateAppearance(){
 body.classList.toggle('reduceMotion',!!state.reduceMotion);
 body.classList.toggle("reduceGlass",!!state.reduceGlass);
 body.dataset.readSize=String(readingSizes.includes(state.readSize)?state.readSize:16);
}
// A long paragraph may reflow by hundreds of lines after a font change.
// The settings sheet covers the page, so hit-testing the screen here would
// find a control in the sheet. Instead anchor the first readable glyph.
function readingGlyph(position){
 const first=position.marks?.[0];
 if(!first||!current())return null;
 const row=visibleTurns()[first.index],viewport=sc.getBoundingClientRect();
 const line=viewport.top+Math.min(sc.clientHeight*.42,parseFloat(getComputedStyle(sc).scrollPaddingTop)||92);
 const range=new Range();
 for(const run of textRuns(row))for(const {node} of run.leaves){
  range.selectNodeContents(node);
  const rect=range.getBoundingClientRect();
  if(!rect.height||rect.bottom<=line||rect.top>=viewport.bottom)continue;
  let lo=0,hi=node.length-1;
  while(lo<hi){
   const mid=(lo+hi)>>1;
   range.setStart(node,mid);range.setEnd(node,mid+1);
   if(range.getBoundingClientRect().bottom<=line)lo=mid+1;else hi=mid;
  }
  if(lo&&node.data.charCodeAt(lo)>=0xdc00&&node.data.charCodeAt(lo)<=0xdfff)lo--;
  range.setStart(node,lo);range.setEnd(node,lo+(node.data.codePointAt(lo)>0xffff?2:1));
  return {range,y:range.getBoundingClientRect().top};
 }
 return null;
}
function applyAppearance(key,value){
 const position=readPosition(),top=sheet.scrollTop;
 const glyph=key==='readSize'&&readingGlyph(position);
 state[key]=value;theme();
 if(glyph){
  sc.scrollTop+=glyph.range.getBoundingClientRect().top-glyph.y;
  updateJump();
 }else restorePosition(position);
 save();settings();sheet.scrollTop=top;
}
function settings(){
 const choices=[['system','跟随系统'],['light','浅色'],['dark','深色']];
 const styles=[['codex','Codex','经典黑白'],['glass','通透','液态玻璃'],['ink','Ink','简约紫调'],['pixel','Pixel','自然绿调']];
 const pressed=(on)=>' aria-pressed="'+on+'"';
 panel('外观','<section class="appearance"><div class="modes">'+choices.map(([id,name])=>
  '<button data-a="mode:'+id+'" class="'+(state.mode===id?'chosen':'')+'"'+pressed(state.mode===id)+'>'+name+'</button>').join('')+
  '</div><p id="modeStatus">'+modeLabel()+'</p><div class="skins">'+styles.map(([id,name,sub])=>{
   const active=(state.skin||'codex')===id;
   return '<button class="skin" data-style="'+id+'" data-a="skin:'+id+'"'+pressed(active)+'>'+
    '<span aria-hidden="true"><i></i><i></i><i></i><i></i></span>'+
    '<b>'+name+'</b><small>'+sub+'</small>'+(active?icon('check'):'')+'</button>';
  }).join('')+'</div><div class="previewText"><strong>对话字号</strong><div id="readSample">沿着水渠走，看看树影和倒影。</div>'+
  '<div class="modes" aria-label="对话字号">'+readingSizes.map((size,i)=>'<button data-size="'+size+'" class="'+(size===+body.dataset.readSize?'chosen':'')+'"'+
  pressed(size===+body.dataset.readSize)+'>'+['小','标准','大','特大'][i]+'</button>').join('')+'</div>'+
  (state.skin==='glass'?'<button class="row" id="reduceGlass" role="switch" aria-checked="'+!!state.reduceGlass+'">'+icon('palette')+'降低透明度<span class="switchTrack"></span></button>':'')+
  '<button class="row" id="reduceMotion" role="switch" aria-checked="'+!!state.reduceMotion+'">'+icon('wave')+'减少动态效果<span class="switchTrack"></span></button>'+
  btn('dismiss','','完成','primary')+'</section>');
 for(const b of sheet.querySelectorAll('[data-size]'))b.onclick=()=>applyAppearance('readSize',+b.dataset.size);
 if($('#reduceGlass'))$('#reduceGlass').onclick=()=>applyAppearance('reduceGlass',!state.reduceGlass);
 $('#reduceMotion').onclick=()=>applyAppearance('reduceMotion',!state.reduceMotion);
}

// Android reports window pixels. Keep the bottom edge flush even at a
// fractional WebView scale or when only one corner belongs to our window.
let smoothScreen=0;
function fitScreenCorners(tl,tr,br,bl,mask){
 const shape='superellipse(1.208)';
 smoothScreen=mask&&CSS.supports('corner-top-left-shape',shape)?mask:0;
 // Bits run clockwise from the top left. A split divider stays circular.
 Object.entries({tl,tr,br,bl}).forEach(([key,r],i)=>{
  const bit=1<<i,scale=(mask&bit)&&!smoothScreen?131/146:1;
  body.style.setProperty('--shape-'+key,smoothScreen&bit?shape:'round');
  body.style.setProperty('--screen-'+key,r*scale/devicePixelRatio+'px');
 });
}
// Preserve the DOM for hit testing and accessibility. The native compositor
// takes over just the moving layer when the page beneath it is stationary.
let nativePanel=null,panelSerial=0;
function endNativePanel(){
 const n=nativePanel;
 if(!n)return;
 nativePanel=null;
 clearTimeout(n.timer);
 n.watch?.disconnect();
 document.documentElement.classList.remove('preparePanel','nativePanel','settlePanel');
 if(n.side&&slide?.active){
  const progress=String(slide.offset/slide.width);
  for(const layer of [aside,shade])layer.style.setProperty('--drawer-progress',progress);
 }
 if(grip?.native){
  grip.native=false;
  for(const layer of grip.layers)layer.style.setProperty('--sheet-progress',String(1-grip.y/grip.height));
 }
 PixelDevice.finishPanel(n.id);
}
function canComposePanel(){
 return state.skin==='glass'&&!state.reduceMotion&&!state.reduceGlass&&!document.hidden&&
  !current()?.running&&!current()?.sending&&!body.classList.contains('ime')&&
  !matchMedia('(prefers-reduced-motion: reduce), (prefers-reduced-transparency: reduce)').matches;
}
function prepareNativePanel(side){
 if(!window.PixelDevice?.preparePanel||!canComposePanel()||body.classList.contains('open')||
    $('#app video,#app canvas,#app .livePreview'))return;
 endNativePanel();
 const n=nativePanel={id:++panelSerial,side};
 n.watch=new MutationObserver(invalidatePanel);
 n.watch.observe($('#app'),{childList:true,subtree:true,characterData:true});
 n.watch.observe(body,{attributes:true,attributeFilter:['data-mode','data-skin']});
 n.timer=setTimeout(endNativePanel,1400);
 PixelDevice.preparePanel(n.id);
}
document.addEventListener('pointerdown',e=>{
 if(!e.isPrimary||nativePanel?.closing)return;
 if(e.target.closest('[data-a=more]'))prepareNativePanel(false);
 else if(e.target.closest('[data-a=menu]'))prepareNativePanel(true);
},true);
function panelPrepared(id){
 if(nativePanel?.id!==id)return;
 nativePanel.ready=true;
 armNativePanel();
}
function mountNativePanel(){
 const n=nativePanel;
 if(!n||n.mounted)return;
 if(n.side!==body.classList.contains('drawer'))return endNativePanel();
 n.mounted=true;
 clearTimeout(n.timer);
 document.documentElement.classList.add('preparePanel');
 n.timer=setTimeout(endNativePanel,225);
 armNativePanel();
}
function armNativePanel(){
 const n=nativePanel;
 if(!n?.mounted||!n.ready)return;
 if(!canComposePanel()||grip||!body.classList.contains('open'))return endNativePanel();
 const node=n.side?aside:sheet,box=node.getBoundingClientRect(),style=getComputedStyle(node);
 // offsetHeight rounds away part of the last physical row on the 1008 px mode.
 const px=value=>Math.round(value*devicePixelRatio);
 const radii=['TopLeft','TopRight','BottomRight','BottomLeft'].map(c=>
  parseFloat(style['border'+c+'Radius'])*devicePixelRatio);
 PixelDevice.armPanel(n.id,px(box.width),px(box.height),n.side,...radii,smoothScreen);
}
function panelArmed(id){
 const n=nativePanel;
 if(n?.id!==id||grip||!canComposePanel()){
  PixelDevice.finishPanel(id);return;
 }
 clearTimeout(n.timer);
 n.active=true;
 document.documentElement.classList.replace('preparePanel','nativePanel');
 PixelDevice.movePanel(id,n.side&&slide?.active?'hold':'enter');
}
function settleNativePanel(close){
 const n=nativePanel;
 if(close){
  if(n.closing)return;
  n.closing=true;
  document.documentElement.classList.add('settlePanel');
  n.timer=setTimeout(()=>panelClosed(n.id),450);
 }
 PixelDevice.movePanel(n.id,close?'close':'restore');
}
function panelClosed(id){
 if(nativePanel?.id!==id)return;
 const root=document.documentElement;
 root.classList.add('endPanel');
 closePanel();
 void sheet.offsetHeight;
 root.classList.remove('endPanel');
}
function invalidatePanel(){
 if(nativePanel?.closing)panelClosed(nativePanel.id);
 else endNativePanel();
}
window.addEventListener('resize',invalidatePanel);
document.addEventListener('visibilitychange',invalidatePanel);
document.addEventListener('load',e=>{
 if(nativePanel&&e.target instanceof HTMLImageElement&&$('#app').contains(e.target))invalidatePanel();
},true);
