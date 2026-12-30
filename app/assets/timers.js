'use strict';
async function timedDesk(p){
 const call=(action,args={})=>rpc('schedule',{cwd:p.cwd,action,...args});
 const wait=desk('定时任务','<p>读取计划…</p>');
 let rows;
 try{rows=await call('list')}catch{if(wait.live())wait.querySelector('p').textContent='本机服务暂不可用';return}
 if(!wait.live())return;
 function form(initial=''){
  const date=new Date(Date.now()+600000);
  const local=new Date(date.getTime()-date.getTimezoneOffset()*60000).toISOString().slice(0,16);
  desk('新建只读计划 · '+p.name,'<textarea id="jobText" maxlength="6000" placeholder="例如，检查近期项目改动，列出待验证项">'+esc(initial)+'</textarea>'+
   '<input id="runAt" type="datetime-local" value="'+local+'">'+
   '<select id="interval"><option value="0">仅一次</option><option value="3600">每小时</option><option value="86400">每 24 小时</option><option value="604800">每 7 天</option></select>'+
   '<p>到时在新会话执行，只读且不申请提权。使用模型额度，依赖 Termux 服务在线。延迟超过 15 分钟会跳过，失败需手动核对。</p>'+
   toolButton('create','保存计划','','primary')+toolButton('back','取消'),{
    create:async b=>{
     await call('create',{text:$('#jobText').value,period:+$('#interval').value,due:Math.floor(new Date($('#runAt').value).getTime()/1000)});
     PixelDevice.timedNotifications();if(b.live())timedDesk(p);
    },back:()=>timedDesk(p)
   });
 }
 const actions={create:()=>form(),back:activity,refresh:()=>timedDesk(p)};
 const list=rows.map((r,i)=>{
  const buttons=[];
  const add=(id,label,fn)=>{actions[id+i]=fn;buttons.push([id+i,label])};
  const update=action=>async b=>{await call(action,{id:r.id});if(b.live())timedDesk(p)};
  if(r.enabled)add('pause','暂停',update('pause'));
  else if(r.due>Date.now()/1000)add('resume','继续',update('resume'));
  if(r.last?.remote)add('result','查看结果',async b=>{
   await syncProject(p);const c=linked(p,r.last.remote);
   if(c&&b.live())jumpToTurn(p,c,r.last.turn);else toast('请在历史中查看')
  });
  add('copy','重新安排',()=>form(r.text));
  add('remove','移除计划',()=>desk('移除计划','<p>已执行的会话与进行中的任务会保留。</p>'+
   toolButton('confirm','确认移除')+toolButton('cancel','取消'),{confirm:update('remove'),cancel:()=>timedDesk(p)}));
  return '<div class="softCard"><small>'+esc(r.enabled?'已安排':r.period?'暂停':'未启用')+' · '+
   new Date(1000*r.due).toLocaleString()+(r.period?' · 每 '+r.period/3600+' 小时':'')+'</small><p>'+esc(r.text.slice(0,200))+
   '</p><small>'+esc(r.issue||phases[r.last?.status]||'')+'</small>'+toolsBar(buttons)+'</div>';
 }).join('');
 desk('定时任务 · '+p.name,toolsBar([['create','新建计划'],['refresh','刷新']])+
  (list||'<p>暂无定时任务</p>')+toolButton('back','所有任务','back'),actions);
}
