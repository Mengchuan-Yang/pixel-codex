// The tool grid is local. No external services are contacted by opening a tile.
const toolsList=[
 ['Space','工作空间','<rect x="9" y="2" width="13" height="17" rx="3" transform="rotate(14 15 11)" fill="#ffac39"/><path fill="#ffda52" d="M3 6l7-1 8 6v8q0 3-3 3l-9 1q-3 0-3-3L2 9q0-2 1-3"/><path fill="#fff3bf" d="M10 5l8 6h-5q-3 0-3-3Z"/>'],
 ['Projects','项目','<path fill="#00acf4" d="M2 7q0-4 4-4h3l4 2h5q4 0 4 4v8H2Z"/><rect fill="#5ecdfd" x="2" y="9" width="20" height="12" rx="3"/>'],
 ['Images','图片 图像','<rect x="8" y="2" width="14" height="16" rx="3" fill="#169cde" transform="rotate(6 15 10)"/><g transform="rotate(-8 10 15)"><rect x="2" y="7" width="15" height="15" rx="3" fill="#59cbfd"/><circle cx="12" cy="12" r="2.5" fill="#fff"/><path d="M2 17l3-3q1-1 3 1l7 7H5q-3 0-3-5" fill="#ffe392"/></g>'],
 ['Activity','任务 执行 审批','<circle cx="12" cy="12" r="10" fill="#8b53e5"/><path d="M12 6.5v6l-3 3" stroke="white" stroke-width="1.8" stroke-linecap="round" fill="none"/>'],
 ['Codex','代码 编程','<path fill="#6992ff" d="M5 5Q7 0 13 3Q20 2 20 9Q24 14 19 18Q17 24 11 21Q4 23 4 16Q0 11 5 5Z"/><path d="M8 9l2 3-2 3m5 0h3" fill="none" stroke="white" stroke-width="1.9" stroke-linecap="round"/>'],
 ['Skills','技能 插件','<path d="M18 19A9 9 0 1 1 21 10q1 7-5 5" fill="none" stroke="#59d4c0" stroke-width="2.5" stroke-linecap="round"/><path d="M6 11l5 6q1 1 3-1l3-3q1-1 0-3l-4-4-2 2-2-2-1 1 2 2-1 1-2-2-1 1 2 2Z" fill="#18baa0"/>'],
 ['Customize','个性化 外观 设置','<path d="M4 7h16M4 17h16" stroke="#a265fc" stroke-width="2" stroke-linecap="round"/><g fill="#cc9aff" stroke="#9755fd" stroke-width="2"><circle cx="15" cy="7" r="3"/><circle cx="9" cy="17" r="3"/></g>'],
 ['Memory','记忆 推荐','<path d="M6 5Q7 0 13 3Q20 2 20 9Q24 14 19 18Q17 24 11 21Q4 23 4 16Q0 11 6 5Z" fill="#bddd00"/><path d="M12 17V8m0 6q-6 0-6-6 6 0 6 6m0-2q6 0 6-6-6 0-6 6" stroke="#8aa400" stroke-width="2" stroke-linecap="round" fill="none"/>'],
 ['Models','模型 推理','<rect x="3" y="3" width="9" height="9" rx="2" fill="#149ee3"/><rect x="15" y="3" width="6" height="6" rx="2" fill="#00b0f6"/><rect x="3" y="15" width="6" height="6" rx="2" fill="#00b0f6"/><rect x="12" y="12" width="9" height="9" rx="2" fill="#5bcdfb"/>']
];
function tileIcon(i){return '<svg class="tileIcon" viewBox="0 0 24 24" aria-hidden="true">'+toolsList[i][2]+'</svg>'}
let hold,cancelHold,blockTapUntil=0;
function navBar(){
 const pinned=toolsList[state.pinnedTool];
 const items=[['home','首页',icon('home')],pinned?['tool:'+state.pinnedTool,pinned[0],tileIcon(state.pinnedTool)]:['projects','项目',icon('projects')],['hub','更多',icon('more')]];
 const selected=state.hub?2:state.browse?1:0;
 $('nav').innerHTML=items.map(([a,label,glyph],i)=>'<button data-a="'+a+'" aria-label="'+label+'" aria-current="'+(selected===i?'page':'false')+'">'+glyph+'</button>').join('');
}
function toolGrid(){
 const q=$('#query').value.trim().toLowerCase();
 $('#tiles').innerHTML=toolsList.map(([name,keywords],i)=>
  (name+' '+keywords).toLowerCase().includes(q)?
   '<button class="tile" data-a="tool:'+i+'" data-index="'+i+'"><span>'+name+'</span>'+tileIcon(i)+(state.pinnedTool===i?icon('pin'):'')+'</button>':''
 ).join('')||'<p class="noTools">没有匹配的功能</p>';
 $('#tiles').scrollTop=0;
}
function showHub(){
 closePanel();input.blur();state.hub=true;render(false);
}
function setupHub(){
 $('#hub').innerHTML='<div class="bar"><button class="circle" data-a="menu" aria-label="侧栏">'+icon('menu')+'</button><span>长按固定到底栏</span><button class="circle" data-a="preferences" aria-label="设置">'+icon('settings')+'</button></div><div id="tiles"></div>';
 $('#query').value='';toolGrid();
}
function pinTool(i){
 const remove=state.pinnedTool===i;
 state.pinnedTool=remove?null:i;navBar();toolGrid();save();
 if(state.haptic!==false)window.PixelDevice?.tick();
 toast(remove?'已恢复底栏的项目入口':'已固定 '+toolsList[i][0]+' 到底栏');
}
function openTool(i){
 [manage,projects,()=>{go(null);choose('photos')},activity,fresh,
  ()=>{go(null);attachments()},settings,()=>contextDesk(proj()),models][i]?.();
}
function preferences(){
 panel('设置',btn('account','user','账户')+btn('settings','palette','外观 · '+({system:'跟随系统',dark:'深色',light:'浅色'}[state.mode]))+
 btn('connection','laptop','本机服务')+btn('manage','folder','项目与权限')+btn('models','code','模型与推理强度')+
 btn('maintenance','down','更新与备份')+btn('rootInfo','shield','Root 权限')+
 btn('notifications','wave','任务通知 · '+(window.PixelDevice?.permission()?'已授权':'未授权'))+
 btn("recall" ,"pin","记忆库")+btn("nativeMemory" ,"pin","Codex 记忆设置")+
 btn('buzz','wave','触觉反馈 <span class="prefValue">'+(state.haptic===false?'关闭':'开启')+'</span>')+
 (toolsList[state.pinnedTool]?btn('unpin','pin','恢复默认底栏'):'')+
 btn('about','code','关于 Pixel Codex')+'<p>Pixel Codex 2.7.7</p>');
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
 $('#context').innerHTML=(owner.running||owner.queue?.length?btn('taskOptions','wave',owner.running?'追加 / 排队':'队列 '+owner.queue.length,'chip'):'')+(owner.plan?btn('plan','','Plan mode ×','chip'):'')+
  (owner.plugin?btn('clearSkill','',cut(owner.plugin)+' ×','chip'):'')+
  (owner.files?.length?btn('preview','file',cut(owner.files.length+' 个附件 · '+owner.files[0].name),'chip'):'');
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
