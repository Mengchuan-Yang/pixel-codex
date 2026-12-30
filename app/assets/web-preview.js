'use strict';
// One user-activated, bridge-free native WebView. The trusted transcript only
// supplies its slot and fixed controls, never an executable HTML fragment.
let livePreview=null,previewSequence=0;
const maxHTML=2*1024*1024;
const htmlTools=()=>'<div class="webTools"><button data-web="run">交互预览</button>'+
 '<button data-web="chrome">在 Chrome 中打开</button></div>';
function previewStatus(id,state){
 const w=livePreview;if(!w||w.id!==id)return;
 if(state==='ready'&&w.state!=='loading')return;
 w.state=state;
 clearTimeout(w.timer);
 const message={loading:'正在加载…',ready:'离线预览',blocked:'外部操作已拦截',error:'部分代码或资源未加载',failed:'加载失败，请重试'}[state];
 w.status.textContent=message;
 if(state==='failed'){stopWeb();toast('预览中断，已返回代码')}
}
function stopWeb(){
 const w=livePreview;if(!w)return false;
 livePreview=null;clearTimeout(w.timer);
 w.resize.disconnect();w.mutations.disconnect();
 cancelAnimationFrame(w.frame);
 PixelHTML.stop(w.id);
 w.card.classList.remove('webRunning');
 w.controls.remove();w.spacer.remove();
 body.classList.remove('webLarge','webInline');
 return true;
}
function webBack(){
 const w=livePreview;
 if(!w)return false;
 if(w.full){expandWeb(false);return true}
 if(!w.sheet&&body.classList.contains('open'))return false;
 return stopWeb();
}
function expandWeb(full){
 const w=livePreview;if(!w)return;
 w.full=full;
 w.expand.textContent=full?'收起':'放大';
 w.spacer.hidden=!full;
 body.classList.toggle('webLarge',full);
 if(full)body.append(w.controls);else w.spacer.after(w.controls);
 scheduleWeb();
}
function scheduleWeb(){
 const w=livePreview;
 if(w&&!w.frame)w.frame=requestAnimationFrame(()=>{w.frame=0;positionWeb(w)});
}
function reconnectWeb(){
 const w=livePreview;
 if(!w||w.card.isConnected)return;
 if(!w.sheet&&w.chat===current()&&!state.browse&&!state.hub){
  const turn=[...flow.querySelectorAll('.turn')].find(t=>t.dataset.turn===w.turn);
  const next=turn?.querySelectorAll('.snippet')[w.index];
  if(next?.querySelector('[data-web=run]')&&next.querySelector('pre').textContent===w.text){
   w.card=next;next.classList.add('webRunning');next.append(w.spacer);
   if(!w.full)next.append(w.controls);
   scheduleWeb();return;
  }
 }
 stopWeb();
}
function positionWeb(w){
 if(w!==livePreview)return;
 reconnectWeb();if(w!==livePreview)return;
 const modal=body.classList.contains('modal');
 if(w.sheet&&!modal){stopWeb();return}
 const hide=document.hidden||!w.slot.offsetHeight||(!w.full&&(
  (!w.sheet&&body.classList.contains('open'))||body.classList.contains('attaching')||body.classList.contains('sliding')));
 const r=w.slot.getBoundingClientRect();
 const rect=(w.sheet?sheet:sc).getBoundingClientRect(),css=getComputedStyle(body);
 const top=parseFloat(css.getPropertyValue('--top'))||0,bot=parseFloat(css.getPropertyValue('--bot'))||0;
 const start=w.full?top:w.sheet?rect.top:Math.max(rect.top,top+62);
 const end=w.full?innerHeight-bot:Math.min(innerHeight-bot,rect.bottom);
 const args=hide||r.bottom<=start||r.top>=end?[0,0,0,0,0,0]:
  [r.x,r.y,r.width,r.height,start,end].map(v=>Math.round(v*devicePixelRatio));
 body.classList.toggle('webInline',!!args[2]);
 const key=args.join(',');
 if(key!==w.key){PixelHTML.position(w.id,...args);w.key=key}
}
function runWeb(w){
 if(w.id)PixelHTML.stop(w.id);
 w.id=++previewSequence;w.key=null;
 previewStatus(w.id,'loading');
 w.timer=setTimeout(()=>{if(w===livePreview&&w.state==='loading'){stopWeb();toast('加载超时，已关闭预览')}},12000);
 PixelHTML.start(w.id,w.text);scheduleWeb();
}
function startWeb(card,text){
 if(!window.PixelHTML)return toast('请更新 Android 客户端');
 if(!text?.trim())return toast('没有可预览的 HTML');
 if(text.length>maxHTML)return toast('预览上限为 2 MiB，请用浏览器打开文件');
 const turn=card.closest('.turn');
 if(turn&&current()?.messages[+turn.dataset.index]?.status==='inProgress')return toast('请等待本轮输出完成');
 stopWeb();document.activeElement?.blur();
 const controls=document.createElement('section'),spacer=document.createElement('div');
 controls.className='webPanel';spacer.hidden=true;spacer.className='webSpacer';
 controls.innerHTML='<div class="webBar"><small role="status"></small><button data-web="reload">重载</button>'+
  '<button data-web="expand">放大</button><button data-web="stop">返回代码</button></div>'+
  '<div class="webSlot"></div><div class="webNote">仅运行本页内容 · 外部资源受限 · 请勿输入敏感信息</div>';
 const w=livePreview={card,controls,spacer,text,slot:controls.querySelector('.webSlot'),status:controls.querySelector('small'),
  expand:controls.querySelector('[data-web=expand]'),sheet:!!card.closest('#sheet'),chat:current(),turn:turn?.dataset.turn,
  index:turn?[...turn.querySelectorAll('.snippet')].indexOf(card):-1};
 card.classList.add('webRunning');card.append(spacer,controls);
 body.classList.add('webInline');
 w.resize=new ResizeObserver(scheduleWeb);
 for(const el of [w.slot,flow,sc,sheet,body])w.resize.observe(el);
 w.mutations=new MutationObserver(scheduleWeb);
 w.mutations.observe(body,{attributes:true,attributeFilter:['class','style']});
 for(const el of [flow,sheet])w.mutations.observe(el,{childList:true,subtree:true,attributes:true,attributeFilter:['open','hidden']});
 runWeb(w);
 controls.scrollIntoView({block:'center',behavior:'instant'});
 scheduleWeb();
}
document.addEventListener('scroll',scheduleWeb,true);
window.addEventListener('resize',scheduleWeb);
document.addEventListener('visibilitychange',scheduleWeb);
document.addEventListener('click',e=>{
 const b=e.target.closest('[data-web]');if(!b)return;
 const action=b.dataset.web;
 if(action==='stop'){stopWeb();return}
 if(action==='expand'){if(livePreview)expandWeb(!livePreview.full);return}
 if(action==='reload'){if(livePreview)runWeb(livePreview);return}
 const card=b.closest('.snippet');if(!card)return;
 const text=card.querySelector('pre').textContent;
 if(action==='run')startWeb(card,text);
 if(action==='chrome'){
  if(!window.PixelHTML||!text.trim()||text.length>maxHTML)return toast('无法打开空白或超出范围的网页');
  PixelHTML.chrome(text);
 }
});
