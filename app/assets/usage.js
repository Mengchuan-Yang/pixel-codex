'use strict';
function numberText(n){return Number.isFinite(n)?n.toLocaleString():'未提供'}
function percent(u){
 return u?.window>0&&Number.isFinite(u.context)?Math.round(u.context*1000/u.window)/10:null;
}
function meter(){
 const n=percent(current()?.usage);
 const node=$('#meter'),label=n===null?'用量':'约 '+n+'%';
 if(node.textContent!==label)node.textContent=label;
}
function showQuota(data){
 const bars=data.limits.map(b=>'<div class="softCard"><b>'+esc(b.name)+'</b> · '+esc(b.plan||service?.plan||'套餐未知')+
  (b.windows.map(w=>{
   const min=w.windowDurationMins;
   const label=!min?'周期未知':min%1440===0?min/1440+' 天':min%60===0?min/60+' 小时':min+' 分钟';
   return '<p>'+label+' · 已用 '+numberText(w.usedPercent)+'%</p>'+
     (Number.isFinite(w.usedPercent)?'<progress max="100" value="'+w.usedPercent+'"></progress>':'')+
     '<small>'+ (w.resetsAt?new Date(w.resetsAt*1000).toLocaleString()+' 重置':'重置时间未知')+'</small>';
  }).join('')||'<p>暂无窗口数据</p>')+'</div>').join('');
 return (bars||'<p>未取得账户额度</p>')+'<p>累计 Token · '+numberText(data.lifetime)+'<br>单日峰值 · '+numberText(data.peak)+'</p>'+
  (data.daily.length?'<details><summary>按日查看</summary>'+data.daily.slice().sort((a,b)=>String(b.day).localeCompare(String(a.day))).map(x=>'<p>'+esc(x.day)+' · '+numberText(x.tokens)+'</p>').join('')+'</details>':'');
}
function usagePanel(){
 const c=current(),u=c?.usage||{},n=percent(u);
 const html=!c?.remote?'':'<div class="softCard"><b>上下文 · '+(n===null?'暂无记录':'约 '+n+'%')+'</b>'+
  '<p>'+numberText(u.context)+' / '+numberText(u.window)+' Token</p>'+
  '<small>按最近一次模型用量估算。'+(n===null?'':'约剩 '+numberText(Math.max(0,u.window-u.context))+' Token。')+'已记录压缩 '+numberText(u.compactions)+' 次。</small>'+
  '<p>会话累计 · '+numberText(u.total)+'</p><b>最近有用量记录的一轮</b><p>'+esc(u.model||'模型未提供')+
  '<br>输入 '+numberText(u.input)+' · 其中缓存 '+numberText(u.cached)+'<br>输出 '+numberText(u.output)+' · '+(u.ms==null?'时长未知':Math.round(u.ms/1000)+' 秒')+'</p></div>'+
  (!c.running?btn('compact','down','压缩当前上下文…')+btn('branch','plus','新建关联分支（继承历史）'):'');
 panel('上下文与额度',html+'<h4>账户 · '+esc(service?.plan||'套餐未知')+'</h4><div id="quota">正在读取…</div>'+btn('usage','down','刷新额度'));
 const el=$('#quota');
 rpc('quota').then(data=>{if(el===$('#quota'))el.innerHTML=showQuota(data)}).catch(()=>{el.textContent='无法获取账户数据'});
}
let compactTarget;
function usageActions(key){
 if(key==='usage'){usagePanel();return true}
 if(key==='compact'){
  compactTarget=current();
  panel('压缩当前上下文','<p>将请求 Codex 用摘要替换部分上下文，细节可能丢失并消耗额度。原历史仍可查阅。</p>'+
    btn('doCompact','check','确认压缩')+btn('dismiss','','取消'));return true;
 }
 if(key==='doCompact'||key==='branch'){
  closePanel();
  const p=proj(),c=current();
  if(!c?.remote||c.running||(key==='doCompact'&&compactTarget!==c))return true;
  compactTarget=null;
  rpc(key==='branch'?'fork':'compact',{cwd:p.cwd,remote:c.remote}).then(r=>{
   if(key==='branch'){const next=mergeChat(p,r);order(p);if(c===current())go(next.id)}
   else toast('压缩已提交，稍后刷新会话核对');
  }).catch(e=>toast(e.error||'请求未确认，请先核对历史'));
  return true;
 }
 return false;
}
