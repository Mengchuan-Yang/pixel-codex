'use strict';
// The TUI has its own input buffer. Never paste or submit the chat draft.
let terminalView=null,terminalModules;
const cliTextRefresh=new WeakMap();
function refreshCliChat(c){
 if(c!==current()||c.running||document.hidden||terminalView?.visible)return;
 loadCurrent(true);
}
function trackCliChat(c,active){
 clearTimeout(cliTextRefresh.get(c));
 if(active&&!c.running&&current()===c&&!terminalView?.visible&&!document.hidden)
  cliTextRefresh.set(c,setTimeout(()=>refreshCliChat(c),1300));
}
function cliLibraries(){
 if(!terminalModules){
  const script=src=>new Promise((resolve,reject)=>{
   const tag=document.createElement('script');
   tag.src=src;tag.onload=resolve;tag.onerror=reject;document.head.append(tag);
  });
  terminalModules=script('vendor/xterm.js').then(()=>script('vendor/addon-fit.js')).catch(e=>{
   terminalModules=null;throw e;
  });
 }
 return terminalModules;
}
function disposeTerminal(v){
 if(!v||v!==terminalView)return;
 terminalView=null;
 clearTimeout(v.expire);cancelAnimationFrame(v.frame);
 v.observer?.disconnect();v.term?.dispose();
 v.box.remove();body.classList.remove('inCLI');$('#app').inert=false;
}
function backToChat(){
 const v=terminalView;
 if(!v?.visible)return false;
 v.term?.blur();v.box.hidden=true;v.visible=false;
 body.classList.remove('inCLI');$('#app').inert=false;
 if(v.failed||!v.key)disposeTerminal(v);
 else v.expire=setTimeout(()=>disposeTerminal(v),115000);
 if(current()===v.c){
  v.c.loaded=false;
  refreshCliChat(v.c);
  // The PTY may accept Enter before the server reports the new turn.
  if(v.submitted){
   v.submitted=false;
   v.sending.then(()=>setTimeout(()=>refreshCliChat(v.c),850));
  }
 }
 return true;
}
function cliFailure(v,e){
 if(v!==terminalView)return;
 v.failed=true;
 v.status.textContent=e?.error||'终端连接中断';
 v.status.title=v.status.textContent;
 v.retry.hidden=false;
 if(v.term)v.term.options.disableStdin=true;
 if(!v.visible)disposeTerminal(v);
}
function resizeTerminal(v){
 if(v.frame||!v.visible||!v.fit)return;
 v.frame=requestAnimationFrame(()=>{
  v.frame=0;
  if(terminalView!==v||!v.visible||!v.screen.clientHeight)return;
  // Ignore transient keyboard insets that leave no usable PTY viewport.
  const dims=v.fit.proposeDimensions();
  if(dims&&dims.cols>=12&&dims.rows>=3)v.fit.fit();
 });
}
function cliSend(v,text){
 if(!v.key||v.failed||!v.visible||v!==terminalView||!text)return;
 if(/[\r\n]/.test(text))v.submitted=true;
 // Serialize IME commits, cursor reports and shortcut keys in arrival order.
 v.sending=v.sending.then(async()=>{
  if(v.failed||terminalView!==v)return;
  await v.call('cliInput',{text,sequence:v.sequence++});
 }).catch(e=>cliFailure(v,e));
}
async function readTerminal(v){
 if(v.reading||v.failed||!v.key)return;
 v.reading=true;
 try{
  while(v===terminalView&&v.visible&&!document.hidden){
   const out=await v.call('cliRead',{offset:v.offset});
   if(v!==terminalView)return;
   v.offset=out.offset;
   if(out.data){
    const data=Uint8Array.from(atob(out.data),c=>c.charCodeAt(0));
    await new Promise(done=>v.term.write(data,done));
   }
   if(out.exited){cliFailure(v,{error:'CLI 已退出'});return}
  }
 }catch(e){cliFailure(v,e)}
 finally{v.reading=false}
}
function cliTheme(){
 const dark=body.dataset.mode==='dark';
 return {background:dark?'#101218':'#f7f8fc',foreground:dark?'#eff3fb':'#151820',
  cursor:dark?'#97d3ff':'#005db6',selectionBackground:dark?'#345b82':'#b3d8ff',
  ...(dark?{}:{white:'#474a54',brightWhite:'#323540',cyan:'#007583',green:'#137139',yellow:'#856000',brightBlack:'#65707d'})};
}
async function openTerminal(){
 const c=current(),p=proj();
 if(!c?.remote||!service?.cli)return toast('请先打开已保存的 Codex 会话并连接本机服务');
 if(c.pending||c.sending)return toast('正在确认发送状态，请稍后再试');
 if(body.classList.contains('open'))closePanel();
 if(body.classList.contains('open'))return;
 input.blur();flushEdit();
 const prior=terminalView;
 if(prior?.c===c&&!prior.failed&&prior.key&&prior.mode===permissionMode(p,c)&&prior.turn===c.turn){
  clearTimeout(prior.expire);prior.visible=true;prior.box.hidden=false;
  $('#app').inert=true;body.classList.add('inCLI');
  prior.term.options.theme=cliTheme();resizeTerminal(prior);readTerminal(prior);return;
 }
 disposeTerminal(prior);
 const box=document.createElement('section');
 box.id='cliView';box.setAttribute('aria-label','Codex CLI');
 box.innerHTML='<div class="cliTop"><button id="cliBack">'+icon('back')+'对话</button><strong>Codex CLI</strong>'+
  '<span class="cut"></span><button id="cliRetry" hidden>重连</button></div><div id="cliScreen"></div>'+
  '<div class="cliKeys" role="group" aria-label="终端快捷键"></div>';
 const v=terminalView={c,p,box,visible:true,mode:permissionMode(p,c),turn:c.turn,
  status:box.querySelector('span'),retry:box.querySelector('#cliRetry'),screen:box.querySelector('#cliScreen'),
  sequence:0,sending:Promise.resolve(),offset:0};
 const remote=c.remote,cwd=p.cwd;
 v.call=(op,options)=>rpc(op,{cwd,remote,key:v.key,...options});
 v.status.textContent='连接中…';v.retry.onclick=()=>{disposeTerminal(v);openTerminal()};
 box.querySelector('#cliBack').onclick=backToChat;
 const keys=box.querySelector('.cliKeys');
 for(const [label,value] of [['键盘',''],['Esc','\x1b'],['Tab','\t'],['⇧ Tab','\x1b[Z'],['↑','\x1b[A'],['↓','\x1b[B'],['←','\x1b[D'],['→','\x1b[C'],['Enter','\r'],['Ctrl+C','\x03'],['Ctrl+D','\x04'],['Ctrl+L','\x0c']]){
  const b=document.createElement('button');b.type='button';b.textContent=label;
  b.onmousedown=e=>e.preventDefault();
  b.onclick=()=>value?cliSend(v,value):v.term?.focus();
  keys.append(b);
 }
 document.body.append(box);$('#app').inert=true;body.classList.add('inCLI');
 try{
  await cliLibraries();await document.fonts.ready;
  if(v!==terminalView)return;
  const term=v.term=new Terminal({fontFamily:'monospace',fontSize:13,lineHeight:1.15,
   cursorBlink:false,scrollback:1600,theme:cliTheme(),allowProposedApi:false});
  const fit=v.fit=new FitAddon.FitAddon();
  term.loadAddon(fit);term.open(v.screen);
  const first=fit.proposeDimensions();
  if(first)term.resize(Math.max(12,first.cols),Math.max(3,first.rows));
  const size=()=>({cols:term.cols,rows:term.rows});
  const info=await v.call('cliOpen',{...size(),permissionMode:v.mode,full:v.mode==='full',
   readonly:p.readonly===true,plan:!!c.plan});
  if(v!==terminalView)return;
  if(!info.key||info.thread!==remote)throw {error:'会话核对失败'};
  v.key=info.key;v.status.textContent=c.title||p.name;
  term.onData(s=>cliSend(v,s));
  term.onResize(()=>{
   const next=size();
   v.sending=v.sending.then(()=>{
    if(terminalView===v&&!v.failed)return v.call('cliResize',next);
   }).catch(e=>cliFailure(v,e));
  });
  v.observer=new ResizeObserver(()=>resizeTerminal(v));v.observer.observe(v.screen);
  readTerminal(v);
 }catch(e){cliFailure(v,e)}
}
document.addEventListener('visibilitychange',()=>{
 if(document.hidden)return;
 const v=terminalView;
 if(v?.visible){resizeTerminal(v);readTerminal(v)}
 else if(v&&v.c===current())refreshCliChat(v.c);
});
