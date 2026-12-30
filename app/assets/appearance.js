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
 if(dismiss)closePanel(); // always respect the editor's unsaved-work guard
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
 }
 const offset=g.start+delta;
 const y=offset<0?Math.max(-12,offset*.1):Math.min(offset,g.height);
 if(e.timeStamp>g.time){
  if(y!==g.y||e.timeStamp-g.time>70)g.speed=(y-g.y)/Math.max(8,e.timeStamp-g.time);
  g.time=e.timeStamp;
 }
 g.y=y;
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
function applyAppearance(key,value){
 const end=atEnd(),top=sheet.scrollTop;
 const anchor=end?null:[...flow.querySelectorAll('.turn')].find(t=>t.getBoundingClientRect().bottom>sc.getBoundingClientRect().top+100);
 const before=anchor?.getBoundingClientRect().top;
 state[key]=value;theme();
 if(end)toEnd();
 else if(anchor)sc.scrollTop+=anchor.getBoundingClientRect().top-before;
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
