'use strict';
// Termux owns the views, terminal buffer, keyboard and resize handling.
// Only the verified thread reference and permission choice leave this page.
let openingTerminal=false,returningChat=null;
const cliTextRefresh=new WeakMap();
function trackCliChat(c,active){
 clearTimeout(cliTextRefresh.get(c));
 if(active&&!c.running&&current()===c&&!document.hidden)
  cliTextRefresh.set(c,setTimeout(()=>{
   if(c===current()&&!c.running&&!document.hidden)loadCurrent(true);
  },1300));
}
async function openTerminal(){
 if(openingTerminal)return;
 const c=current(),p=proj();
 if(!c?.remote||!service?.termux)return toast('请先打开已保存的 Codex 会话并连接本机服务');
 if(c.pending||c.sending)return toast('正在确认发送状态，请稍后再试');
 if(body.classList.contains('open'))closePanel();
 if(body.classList.contains('open'))return;
 input.blur();flushEdit();
 const remote=c.remote,cwd=p.cwd,mode=permissionMode(p,c);
 openingTerminal=true;
 const control=$('#threadCLI');
 control.setAttribute('aria-busy','true');
 try{
  const info=await rpc('termuxOpen',{cwd,remote,permissionMode:mode,full:mode==='full',
   readonly:p.readonly===true,plan:!!c.plan});
  if(c!==current()||p!==proj()||c.remote!==remote||p.cwd!==cwd||document.hidden)return;
  if(info.thread!==remote)throw {error:'会话核对失败'};
  // Refresh once more when returning just after a TUI submit. The first
  // onResume read can precede the app-server's turn/started notification.
  returningChat=c;
  c.loaded=false;
  PixelDevice.termux();
 }catch(e){toast(e?.error||'无法打开 Termux')}
 finally{openingTerminal=false;control.removeAttribute('aria-busy')}
}

document.addEventListener('visibilitychange',()=>{
 if(document.hidden||!returningChat)return;
 const c=returningChat;
 returningChat=null;
 trackCliChat(c,true);
});
