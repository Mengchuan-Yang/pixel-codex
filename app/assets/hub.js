// The tool grid is local. No external services are contacted by opening a tile.
const toolsList=[
 ['Space','工作空间','<rect x="9" y="2" width="13" height="17" rx="3" transform="rotate(14 15 11)" fill="#ffac39"/><path fill="#ffda52" d="M3 6l7-1 8 6v8q0 3-3 3l-9 1q-3 0-3-3L2 9q0-2 1-3"/><path fill="#fff3bf" d="M10 5l8 6h-5q-3 0-3-3Z"/>'],
 ['Projects','项目','<path fill="#00acf4" d="M2 7q0-4 4-4h3l4 2h5q4 0 4 4v8H2Z"/><rect fill="#5ecdfd" x="2" y="9" width="20" height="12" rx="3"/>'],
 ['Images','图片 图像','<rect x="8" y="2" width="14" height="16" rx="3" fill="#169cde" transform="rotate(6 15 10)"/><g transform="rotate(-8 10 15)"><rect x="2" y="7" width="15" height="15" rx="3" fill="#59cbfd"/><circle cx="12" cy="12" r="2.5" fill="#fff"/><path d="M2 17l3-3q1-1 3 1l7 7H5q-3 0-3-5" fill="#ffe392"/></g>'],
 ['Activity','任务 执行 审批','<circle cx="12" cy="12" r="10" fill="#8b53e5"/><path d="M12 6.5v6l-3 3" stroke="white" stroke-width="1.8" stroke-linecap="round" fill="none"/>'],
 ['Codex','代码 编程','<path fill="#6992ff" d="M5 5Q7 0 13 3Q20 2 20 9Q24 14 19 18Q17 24 11 21Q4 23 4 16Q0 11 5 5Z"/><path d="M8 9l2 3-2 3m5 0h3" fill="none" stroke="white" stroke-width="1.9" stroke-linecap="round"/>'],
 ['Skills','技能 插件','<path d="M18 19A9 9 0 1 1 21 10q1 7-5 5" fill="none" stroke="#59d4c0" stroke-width="2.5" stroke-linecap="round"/><path d="M6 11l5 6q1 1 3-1l3-3q1-1 0-3l-4-4-2 2-2-2-1 1 2 2-1 1-2-2-1 1 2 2Z" fill="#18baa0"/>'],
 ['Customize','个性化 外观 设置 字号 字体 主题 深色 浅色 动效 通透','<path d="M4 7h16M4 17h16" stroke="#a265fc" stroke-width="2" stroke-linecap="round"/><g fill="#cc9aff" stroke="#9755fd" stroke-width="2"><circle cx="15" cy="7" r="3"/><circle cx="9" cy="17" r="3"/></g>'],
 ['Memory','记忆 推荐','<path d="M6 5Q7 0 13 3Q20 2 20 9Q24 14 19 18Q17 24 11 21Q4 23 4 16Q0 11 6 5Z" fill="#bddd00"/><path d="M12 17V8m0 6q-6 0-6-6 6 0 6 6m0-2q6 0 6-6-6 0-6 6" stroke="#8aa400" stroke-width="2" stroke-linecap="round" fill="none"/>'],
 ['Models','模型 推理','<rect x="3" y="3" width="9" height="9" rx="2" fill="#149ee3"/><rect x="15" y="3" width="6" height="6" rx="2" fill="#00b0f6"/><rect x="3" y="15" width="6" height="6" rx="2" fill="#00b0f6"/><rect x="12" y="12" width="9" height="9" rx="2" fill="#5bcdfb"/>']
];
function tileIcon(i){return '<svg class="tileIcon" viewBox="0 0 24 24" aria-hidden="true">'+toolsList[i][2]+'</svg>'}
let hold,cancelHold,blockTapUntil=0;
// Keep existing numeric tool IDs stable for saved workspaces. New destinations
// have permanent names so the user's pinned button survives a list reorder.
const tileNames=['项目权限','项目','添加图片','任务中心','新对话','技能与附件','外观','记忆设置','模型'];
const quickLinks=[
 ['drafts','草稿箱','edit','未发送 文本 drafts',()=>draftDesk()],
 ['outputs','成果','file','下载 收藏 文件 图片 outputs',()=>results()],
 ['find','搜索对话','search','全文 历史 归档 收藏 search',()=>search()],
 ['files','项目文件','folder','浏览 目录 文件夹 管理器 files',()=>browseFiles(proj())],
 ['create','新建项目','newFolder','文件夹 目录 create',()=>make()],
 ['schedule','定时任务','notice','自动 计划 提醒 schedule',()=>timedDesk(proj())],
 ['git','Git 版本管理','code','分支 提交 恢复点 git',()=>gitDesk(proj())],
 ['memory','记忆库','pin','浏览 编辑 memory',()=>memories(proj())],
 ['updates','更新与备份','down','导入 恢复 回退 backup updates',()=>maintenance()],
 ['connection','本机服务','laptop','连接 Termux 离线 connection',()=>connection()],
 ['account','账户','user','昵称 头像 账号 account',()=>account()],
 ['prefs','设置','settings','触觉 震动 通知 偏好 settings',()=>preferences()]
];
const quickLink=id=>quickLinks.find(row=>row[0]===id);
function pinnedItem(id=state.pinnedTool){
 if(Number.isInteger(id)&&toolsList[id])return ['tool:'+id,tileNames[id],tileIcon(id)];
 const row=quickLink(id);
 return row?['quick:'+id,row[1],icon(row[2])]:null;
}
function navBar(){
 const items=[['home','首页',icon('home')],pinnedItem()||['projects','项目',icon('projects')],['hub','更多',icon('more')]];
 const selected=state.hub?2:state.browse?1:0;
 const nav=$('nav');
 // A tab switch should not detach the focused button or rebuild its SVG.
 const buttons=nav.querySelectorAll?.('button');
 if(buttons?.length===items.length&&buttons[1].dataset.a===items[1][0]){
  for(const [i,button] of buttons.entries()){
   const value=selected===i?'page':'false';
   if(button.getAttribute('aria-current')!==value)button.setAttribute('aria-current',value);
  }
 }else nav.innerHTML=items.map(([a,label,glyph],i)=>'<button data-a="'+a+'" aria-label="'+label+'" aria-current="'+(selected===i?'page':'false')+'">'+glyph+'<span class="navTitle">'+esc(label)+'</span></button>').join('')+'<i class="navIndicator" aria-hidden="true"></i>';
 if(nav.firstElementChild&&!nav.firstElementChild.hasAttribute('aria-description'))
  nav.firstElementChild.setAttribute('aria-description','长按打开最近对话');
 nav.style.setProperty('--tab',String(selected));
}
function toolGrid(keepPosition=false){
 const tiles=$('#tiles');
 if(!tiles)return;
 const top=keepPosition===true?tiles.scrollTop:0;
 const query=$('#query').value.trim().toLowerCase().split(/\s+/);
 const matches=text=>query.every(word=>text.toLowerCase().includes(word));
 const cards=toolsList.map(([name,keywords],i)=>
  matches(tileNames[i]+' '+name+' '+keywords)?
   '<button class="tile" data-a="tool:'+i+'" data-index="'+i+'"><span>'+tileNames[i]+'</span>'+tileIcon(i)+(state.pinnedTool===i?icon('pin'):'')+'</button>':''
 ).join('');
 const links=quickLinks.map(([id,label,glyph,aliases])=>{
  if(!matches(label+' '+aliases))return '';
  const pinned=state.pinnedTool===id;
  return '<div class="toolLink">'+btn('quick:'+id,glyph,esc(label),'quickOpen')+
   '<button data-a="pinQuick:'+id+'" aria-pressed="'+pinned+'" aria-label="'+(pinned?'取消固定':'固定到底栏')+' · '+esc(label)+'">'+icon('pin')+'</button></div>';
 }).join('');
 const points=service?.resumePoints||[];
 const resume=points.length&&!$('#query').value.trim()?'<div class="toolLinks resumePoints"><h4>继续上次任务</h4>'+
  points.map((r,i)=>{
   const p=state.projects.find(p=>p.cwd===r.cwd),c=p&&linked(p,r.remote);
   return '<button class="row" data-resume="'+i+'">'+icon('pin')+'<span>'+esc(c?.title||p?.name||'已保存的断点')+'<small>'+esc(r.note.slice(0,80))+'</small></span>'+icon('chev')+'</button>';
  }).join('')+'</div>':'';
 tiles.innerHTML=(resume+cards+(links?'<div class="toolLinks"><h4>快捷入口</h4>'+links+'</div>':''))||
  '<p class="noTools" role="status">没有匹配的功能</p>';
 if(resume)for(const button of tiles.querySelectorAll('[data-resume]'))button.onclick=()=>{
  const r=points[+button.dataset.resume],p=state.projects.find(p=>p.cwd===r.cwd);
  if(!p){toast('请先重新添加原项目');return}
  const c=linked(p,r.remote)||mergeChat(p,{remote:r.remote,title:'已保存的断点',updated:r.saved});
  if(!c.running&&!c.pending&&!c.draft&&!c.files?.length)c.draft='请从上次保存的断点继续，先核对现场和已完成的操作。';
  c.loaded=false;jumpToTurn(p,c,r.turn);
 };
 tiles.scrollTop=top;
}
function showHub(){
 closePanel();input.blur();state.hub=true;render(false);
}
function setupHub(){
 const paired=window.PixelDevice?.linkedPower?.();
 const center=paired?'<button id="powerExit" aria-label="关机退出 Pixel Codex 和 Termux"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 2v10M7 5a9 9 0 1 0 10 0"/></svg>关机退出</button>':'<span>长按卡片固定到底栏</span>';
 $('#hub').innerHTML='<div class="bar"><button class="circle" data-a="menu" aria-label="侧栏">'+icon('menu')+'</button>'+center+'<button class="circle" data-a="preferences" aria-label="设置">'+icon('settings')+'</button></div><div id="tiles"></div>';
 if(paired)$('#powerExit').onclick=e=>{
  if(!e.isTrusted||window.powerBusy||!state.hub||document.hidden||body.classList.contains('open')||!save())return;
  window.powerBusy=true;
  PixelDevice.requestExit();
 };
 $('#query').value='';toolGrid();
}
function pinTool(i){
 const target=pinnedItem(i);if(!target)return;
 const before=state.pinnedTool,remove=before===i;
 state.pinnedTool=remove?null:i;
 if(!save()){state.pinnedTool=before;return}
 navBar();toolGrid(true);
 if(state.haptic!==false)window.PixelDevice?.tick();
 toast(remove?'已恢复底栏的项目入口':'已固定“'+target[1]+'”到底栏');
}
function openTool(i){
 [manage,projects,()=>{go(null);choose('photos')},activity,fresh,
  ()=>{go(null);attachments()},settings,()=>contextDesk(proj()),models][i]?.();
}

function menuGroup(title,items){
 return (title?'<h4>'+esc(title)+'</h4>':'')+'<div class="groupRows">'+items.filter(Boolean).map(([key,glyph,label,value])=>
  btn(key,glyph,'<span>'+esc(label)+'</span>'+(value?'<small>'+esc(value)+'</small>':'')+icon('chev'))).join('')+'</div>';
}
function morePanel(){
 const c=current(),p=proj(),has=!!c?.messages.length;
 const shortcuts=has?[['directory','outline','目录'],['focusRead','expand','专注阅读'],['results','file','成果'],['draftDesk','edit','草稿箱']]:
  [['new','edit','新对话'],['search','search','搜索'],['results','file','成果'],['draftDesk','outline','草稿箱']];
 panel('更多','<section class="grouped"><p class="cut">'+esc(c?.title||p.name)+'</p>'+
  '<div class="shortcutGrid">'+shortcuts.map(([a,k,t])=>btn(a,k,'<span>'+t+'</span>','')).join('')+'</div>'+
  menuGroup('',[['activity','wave','任务中心'],c&&['taskOptions','pin','任务操作与进度备注'],['projects','folder',p.name]])+
  (c?menuGroup('当前对话',[
   c.remote&&service?.termux&&['cli','terminal','在 Termux 中继续'],['renameChat','edit','重命名对话'],['pin','pin',c.pin?'取消置顶':'置顶当前对话'],
   ['archive','folder',c.archived?'从本机归档恢复':'在本机归档对话'],['refresh','down','刷新会话']
  ]):'')+
  menuGroup('工作台',[has&&['search','search','搜索对话'],has&&['new','edit','新建对话'],
   ['make','plus','新建项目'],['renameProject','edit','重命名项目'],['manage','laptop','项目路径与权限'],
   ['models','code','模型与推理强度'],!c&&['refresh','down','刷新会话']])+
  menuGroup('',[['preferences','settings','设置'],['account','user','账户']])+'</section>');
}
function preferences(){
 const value={system:'跟随系统',dark:'深色',light:'浅色'}[state.mode];
 const skin={codex:'Codex',glass:'通透',ink:'Ink',pixel:'Pixel'}[state.skin]||'Codex';
 panel('设置','<section class="grouped prefsView">'+
  menuGroup('',[['account','user','账户'],['settings','palette','外观',skin+' · '+value],
   ['buzz','wave','触觉反馈',state.haptic===false?'关闭':'开启'],
   pinnedItem()&&['unpin','pin','恢复默认底栏']])+
  menuGroup('工作台',[['manage','folder','项目与权限'],['models','code','模型与推理强度'],
   ['recall','pin','记忆库'],['nativeMemory','pin','Codex 记忆设置'],
   ['notifications','notice','任务通知',window.PixelDevice?.permission()?'已授权':'未授权'],
   window.PixelDevice?.liveStatus&&['liveStatus','wave','实时活动',PixelDevice.liveStatus()]])+
  menuGroup('本机',[['connection','laptop','本机服务',service?'已连接':'离线'],
   window.PixelDevice?.resident&&['resident','pin','后台常驻',PixelDevice.resident()?'已开启':'已关闭'],
   ['maintenance','down','更新与备份'],
   ['rootInfo','shield','Root 权限'],['about','info','关于 Pixel Codex','3.3.0']])+'</section>');
}
function residentPanel(){
 const on=PixelDevice.resident();
 const paired=window.PixelDevice?.linkedPower?.();
 panel('后台常驻','<section id="residentPanel"><p>从最近任务划掉应用，工作台仍会在后台运行。系统强行停止、重启或资源不足仍可能中断任务。</p>'+
  (paired?'<p>打开应用会通过 Root 在后台唤起 Termux 并保持 CPU 唤醒，锁屏也能执行任务，会增加耗电。关闭常驻会释放 Termux 的唤醒锁。</p><p>请从底栏「更多」选择「关机退出」关闭两个应用和全部终端。独立终端里的其他工作请提前保存。</p>':'')+
  (PixelDevice.permission()?'<p>点按常驻通知可返回工作台。</p>':'<p>允许任务通知后，可以从通知栏快速返回。</p>')+
  btn(on?'residentOff':'residentOn','pin',on?'关闭常驻':'开启常驻','primary')+
  btn('preferences','back','返回设置')+'</section>');
}
function refreshResident(){
 if(!body.classList.contains('modal')||!window.PixelDevice?.resident)return;
 const live=$('[data-a=liveStatus] small');
 if(live&&window.PixelDevice?.liveStatus)live.textContent=PixelDevice.liveStatus();
 const on=PixelDevice.resident(),label=$('[data-a=resident] small');
 if(label)label.textContent=on?'已开启':'已关闭';
 if($('#residentPanel')&&!!$('[data-a=residentOff]')!==on)residentPanel();
}
window.addEventListener('focus',refreshResident);
function focusReading(on){
 if(on&&(!current()?.messages.length||editingDocument()))return;
 if(body.classList.contains('focusRead')===on)return;
 if(on){input.blur();closePanel();hideMenu()}
 const end=atEnd(),top=sc.scrollTop;
 body.classList.toggle('focusRead',on);
 if(end)toEnd();else sc.scrollTop=top;
 updateJump();feedback(0);

}
function profilePhoto(){
 const data=service?.profile?.avatar;
 return '<span class="avatar">'+(data&&/^[A-Za-z0-9+/]+=*$/.test(data)?'<img alt="ChatGPT 头像" src="data:image/jpeg;base64,'+data+'">':icon('user'))+'</span>';
}
function profileTitle(){
 const p=service?.profile;
 return (p?state.aliases?.[p.key]||p.name||p.mail:state.nickname)||'账户';
}
function profileLine(){
 const p=service?.profile;
 return p?.username?'@'+p.username:accountName();
}
function profileSide(){
 return profilePhoto()+'<span class="profileText"><span class="cut">'+esc(profileTitle())+'</span><small class="cut">'+esc(profileLine())+'</small></span>';
}
let syncingProfile=false;
function account(){
 const p=service?.profile;
 panel('账户','<div id="profileView" class="notice">'+profilePhoto()+'<strong>'+esc(profileTitle())+'</strong>'+
  (p?.username?'<small>@'+esc(p.username)+'</small>':'')+
  '<p>'+esc(accountName())+'</p>'+(p?.updated?'<small>资料更新于 '+new Date(p.updated*1000).toLocaleString()+'</small>':'')+'</div>'+
  (p?btn('syncInfo','down',syncingProfile?'正在同步…':'从 ChatGPT 刷新资料'):'')+
  btn('usage','wave','上下文与额度')+btn('rename','edit','修改本地昵称')+btn('termux','laptop','打开 Termux')+btn('preferences','settings','设置'));
}
function syncInfo(){
 if(syncingProfile||!service?.profile)return;
 panel('从 ChatGPT 刷新资料','<p>将通过已授权的 Termux 打开 ChatGPT 设置，核对邮箱后读取显示名、用户名和头像区域。仅保存在本机。请保持解锁，等待自动返回。</p>'+btn('readProfile','check','开始同步')+btn('account','back','返回'));
}
async function readProfile(){
 if(syncingProfile||!service?.profile)return;
 syncingProfile=true;account();
 try{
  await rpc('syncProfile',{key:service.profile.key});
  await reconnect();toast('资料已更新');
 }catch(e){toast(e.error||'同步未完成')}
 finally{syncingProfile=false;if($('#profileView')&&body.classList.contains('modal'))account()}
}
function rename(){
 const p=service?.profile;
 panel('修改本地昵称','<form><input placeholder="留空恢复默认显示" maxlength="24"><button class="primary">保存</button></form>');
 const name=$('#sheet input');name.value=(p?state.aliases?.[p.key]:state.nickname)||'';name.focus();
 $('#sheet form').onsubmit=e=>{e.preventDefault();if(p)(state.aliases??={})[p.key]=name.value.trim();else state.nickname=name.value.trim();save();name.blur();account()};
}
function initTools(){
 $('#toolSearch button').innerHTML=icon('search');
 $('#query').oninput=toolGrid;
 $('#query').onkeydown=e=>{
  if(e.key!=='Enter'||e.isComposing||e.keyCode===229)return;
  const choices=$('#tiles')?.querySelectorAll('.tile,.quickOpen');
  if(choices?.length===1){e.preventDefault();$('#query').blur();choices[0].click()}
 };
 const hub=$('#hub');
 function cancel(){if(hold)clearTimeout(hold.timer);hold=null}
 cancelHold=cancel;
 hub.addEventListener('pointerdown',e=>{
  cancel();const b=e.target.closest('.tile');if(!b||!e.isPrimary||e.button!==0)return;
  hold={x:e.clientX,y:e.clientY,timer:setTimeout(()=>{
   blockTapUntil=Date.now()+650;pinTool(Number(b.dataset.index));hold=null;
  },520)};
 });
 hub.addEventListener('pointermove',e=>{if(hold&&Math.hypot(e.clientX-hold.x,e.clientY-hold.y)>10)cancel()});
 ['pointerup','pointercancel','pointerleave'].forEach(k=>hub.addEventListener(k,cancel));
 hub.oncontextmenu=e=>e.preventDefault();
 hub.addEventListener('click',e=>{if(Date.now()<blockTapUntil&&e.target.closest('.tile'))e.stopPropagation()},true);
 window.addEventListener('blur',cancel);
}

const attachmentOwner=()=>current()||proj();
function syncSelection(){
 syncComposer();
 const owner=attachmentOwner();
 drawControl($('#context'),searchShortcut()+(owner.running||owner.queue?.length?btn('taskOptions','wave',owner.running?'追加 / 排队':'队列 '+owner.queue.length,'chip'):'')+(owner.plan?btn('plan','','Plan mode ×','chip'):'')+
  (owner.plugin?btn('clearSkill','',cut(owner.plugin)+' ×','chip'):'')+
  (owner.files?.length?btn('preview','file',cut(owner.files.length+' 个附件 · '+owner.files[0].name),'chip'):''));
}
function fitMenu(){
 if(!body.classList.contains('attaching'))return;
 const choosing=body.classList.contains('choosing');
 const space=$(choosing?'#composerBar':'#composer').getBoundingClientRect().top-parseFloat(getComputedStyle(body).getPropertyValue('--top')||0)-20;
 $('#attach').style.maxHeight=Math.max(80,Math.min(420,space))+'px';
 if(choosing)return;
 const list=$('#attachList');
 $('#rail').style.display=list.scrollHeight>list.clientHeight?'block':'none';
 const fraction=list.clientHeight/list.scrollHeight;
 $('#rail b').style.height=100*fraction+'%';
 $('#rail b').style.top=100*list.scrollTop/list.scrollHeight+'%';
}
function hideMenu(){
 if(!body.classList.contains('attaching'))return false;
 body.classList.remove('attaching','choosing');$('#attach').innerHTML='';$('#permission').ariaExpanded='false';$('#composer button').ariaExpanded='false';return true;
}
function attachments(){
 ++surfaceVersion;
 if(hideMenu())return;
 input.blur();const owner=attachmentOwner();
 const items=[['camera','拍照'],['photos','图片 · 直接发送'],['file','图片或文本 · 直接发送'],['group','本机引用 · 视频、云相册、文件夹'],['plan','Plan mode']];
 $('#attach').innerHTML='<div id="attachList" role="group" aria-label="附件与工具">'+
  items.map(([a,label])=>btn(a,a==='group'?'folder':a,label+(a==='plan'&&owner.plan?icon('check'):''),'option')).join('')+
  btn('draftEditor','expand','展开编辑草稿','option')+
  '<hr><div class="pluginTitle">Skills</div><div id="skills">正在读取…</div></div><div id="rail"><b></b></div>';
 fillSkills(proj(),owner);
 body.classList.add('attaching');$('#composer button').ariaExpanded='true';
 $('#attachList').onscroll=fitMenu;fitMenu();
}
function selectTool(kind,value){
 const end=atEnd(),owner=attachmentOwner();
 if(kind==='plan')owner.plan=!owner.plan;else owner.plugin=owner.plugin===value?null:value;
 hideMenu();syncSelection();save();if(end)toEnd();
}
function filePreview(kind){hideMenu();choose(kind)}
