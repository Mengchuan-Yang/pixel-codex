// Only packaged in the instrumented app. Never persist fixtures or forward RPCs.
(()=>{
 const errors=window.errors271=[],suite=window.suite271=[];
 window.addEventListener('error',e=>errors.push(e.message));
 window.addEventListener('unhandledrejection',e=>errors.push(String(e.reason)));
 const long='PixelCodex_ABCDEFGHIJKLMNOPQRSTUVWXYZ_0123456789';
 const c={id:42,remote:'demo',loaded:true,title:'移动端界面和长标题 '+long,draft:'',pin:true,stars:['t'],
  messages:[{id:'t',q:'检查排版',steps:['读取文件','完成'],status:'completed',
    a:'## 预览\n\n|项目|结果|\n|---|---|\n|界面|通过|\n\n~~~js\nconst name="'+long+'";\n~~~\n\n公式 $x^2+y^2$'}]};
 const p={cwd:'/projects/'+long,name:long,chats:[c,{...c,id:43,title:'归档',remote:'arch',archived:true,pin:false}],outputs:
  ['图表.png','总结.docx','报告.pdf','示例.mp4','日志.txt'].map(name=>({path:'/out/'+name}))};
 save=()=>true;reconnect=()=>{};
 state={projects:[{name:'首页',cwd:'/main',chats:[]},{name:'测试',cwd:'/test',chats:[]},p],
  mode:'dark',skin:'codex',pid:2,tid:null,haptic:false};
 service={...service,account:'qa@example.invalid',profile:{key:'test',name:'测试账户',username:'pixel_demo'}};
 const file={path:long+'.md',name:long+'.md',size:63,stamp:1,changed:1700000000};
 const row={title:'项目环境 '+long,group:'开发偏好',date:'2026-12-30',body:'偏好在手机上完成界面测试',id:'demo'};
 const diff='- old\n+ new',report={total:3,changed:1,failed:1,skipped:1,remaining:0,retryable:1,recent:[{before:long,after:'新标题',state:'changed'}]};
 let late,fail=false;
 rpc=async(op,d={})=>{
  if(op==='output'){
   if(d.path==='/slow')await new Promise(r=>late=r);
   return {path:d.path,name:d.path.split('/').pop(),size:34,stamp:1,data:'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lUkAAAAASUVORK5CYII='};
  }
  if(op==='aiTitle'){
   await new Promise(r=>setTimeout(r,610));if(fail)throw Error();
   return {remote:c.remote,title:'界面排版检查',recap:'已检查表格与代码。'};
  }
  if(op==='memories')return d.action==='list'?[row,{...row,group:'其他分类',pending:'edit'}]:row;
  if(op==='git')return {head:'abcdef012345',branch:'main',branches:['main',long],saved:['aa1 保存'],history:['aa2 测试'],rows:[{...file,code:'M'}],diff};
  if(op==='explorer')return {rows:[file,{folder:true,path:'dir',name:'目录',changed:1700000000}],text:'# 预览\n'+long,diff};
  if(op==='list')return {chats:d.cwd===p.cwd?[{remote:'demo',title:c.title}]:[]};
  const fixtures={folders:{cwd:"/qa",names:["资料",long]},catalog:{},skills:{names:['文档','qa-'+long]},memoryTopics:{topics:[]},
    versions:{version:'QA',items:['upgrade','rollback','repair'].map((action,i)=>({action,version:'2.'+i,notes:long}))},
    health:{active:false},codexMemory:{summary:'本机排版测试',v2ConsolidatedThreads:6},instructions:{exists:true,text:'使用中文'},
    schedule:[{text:'核对项目',due:1900000000,enabled:true,period:3600,last:{status:'completed',remote:c.remote}}],
    tasks:[{remote:c.remote,status:'completed',started:1700000000,ended:1700000060}],
    quota:{limits:[{name:'测试',windows:[{windowDurationMins:300,usedPercent:33}]}],daily:[{day:'今天',tokens:3000}]},
    patches:[{...file,kind:'update',remote:c.remote,turn:'t'}],document:'文档文字',find:{hits:[{turn:'t',snippet:'排版'}]}};
  if(Object.hasOwn(fixtures,op))return fixtures[op];
  throw Error('unexpected '+op);
 };
 window.constGIF271=()=>{
  const bytes='47494638396101000100800000ff000000ff0021ff0b4e45545343415045322e30030100000021f90400140000002c000000000100010000020244010021f90400140000002c00000000010001000002024c01003b';
  const data=btoa(String.fromCharCode(...bytes.match(/../g).map(x=>parseInt(x,16))));
  rpc=async()=>({path:'/test.gif',name:'test.gif',size:bytes.length/2,stamp:1,data});
  openLocal('/test.gif');
 };
 const a=k=>'[data-a="'+k+'"]',b=k=>'#sheet [data-do="'+k+'"]',s=k=>'#sheet '+a(k);
 const page=(name,run,expect,shot,wait,hold)=>{
  let el;
  const tap=typeof run==='string'?run:undefined;
  suite.push({name,tap,shot,wait,hold,run(){
   try{
    if(tap){
     el=$(tap);if(!el)return 'missing '+tap;
     el.scrollIntoView({block:'center',inline:'nearest',behavior:'instant'});
    }else run();
    return true;
   }catch(e){return String(e)}
  },point(){
   const r=el.getBoundingClientRect(),x=r.x+r.width/2,y=r.y+r.height/2;
   if(!el.contains(document.elementFromPoint(x,y)))return 'blocked '+tap+' '+[x,y].map(Math.round);
   return [x,y].map(n=>Math.round(n*devicePixelRatio));
  },verify(){
   try{
    const target=typeof expect==='function'?expect():$(expect);
    if(!target)return 'expected '+String(expect);
    if(target.nodeType&&(!target.offsetHeight||getComputedStyle(target).visibility==='hidden'))return 'hidden '+expect;
    const root=body.classList.contains('modal')?sheet:body.classList.contains('drawer')?aside:null;
    for(const box of root?[root]:[$('header'),$('#composerBar')]){
     if(box.clientWidth&&box.scrollWidth>box.clientWidth+2)return 'overflow '+box.tagName+' '+(box.scrollWidth-box.clientWidth);
    }
    return true;
   }catch(e){return String(e)}
  }});
 };
 const home=()=>{hideMenu();go(null)},chat=()=>{hideMenu();go(c.id)},project=()=>projectOptions(p);
 const set=(sel,v)=>{const t=$(sel);t.value=v;t.dispatchEvent(new Event('input',{bubbles:true}))};
 const title=t=>()=>body.classList.contains('modal')&&$('#sheet h3').textContent.includes(t);
 page('项目首页',()=>{theme();home()},'.suggest',271);
 page('展开推荐','.suggest','.expandedDeck');
 page('推荐设置','.editMemory','#localTopics');
 page('主页更多',()=>{home();actions.more()},s('account'));
 page('侧栏',()=>{home();drawer()},'#sideTree',272);
 page('长按会话','#sideTree '+a('thread:2:42'),'.titlePreview',undefined,360,true);
 page('手动命名',s('editChat:2:42'),'#editName');
 page('会话命名菜单',()=>titleOptions(p,c),'.aiTitle');
 page('AI 命名中','.aiTitle','#titleProgress',undefined,160);
 page('AI 名称与摘要',()=>{},'#titleResult',undefined,620);
 page('命名失败',()=>{fail=true;summarizeTitle(p,c)},title('未能'),undefined,790);
 page('项目列表',()=>{home();projects()},'#fullTree');
 page('项目菜单','#fullTree '+a('projectMenu:2'),'.startBatch');
 page('修改项目名',s('editProject:2'),'#editName');
 page('项目路径',manage,s('remove'));
 page('移除关联确认',s('remove'),s('unlink'));
 page('切换项目',()=>{home();workspaces()},title('切换项目'));
 page('创建项目',s('make'),'#newProject');
 page('选择目录','#chooseFolder','.folderItem',undefined,640);
 page('新建文件夹','#newFolder','#folderForm',undefined,620);
 page('返回上级','#folderBack','#folderList',undefined,600);
 page('功能网格',()=>{home();showHub()},'.tile',273);
 page('长按固定功能','.tile',()=>state.pinnedTool===0,undefined,350,true);
 page('功能搜索空结果',()=>set('#query','---'),'.noTools');
 page('功能搜索匹配',()=>set('#query','记忆'),'.tile');
 page('设置','#hub '+a('preferences'),s('account'));
 page('账户',s('account'),'#profileView');
 page('刷新资料确认',s('syncInfo'),s('readProfile'));
 page('昵称',rename,'#sheet input');
 page('外观',settings,'.modes');
 for(const mode of ['light','dark','system'])page('外观 '+mode,s('mode:'+mode),()=>state.mode===mode);
 for(const skin of ['glass','ink','pixel','codex']){page('选择皮肤 '+skin,settings,'.modes');page('皮肤 '+skin,s('skin:'+skin),()=>state.skin===skin)}
 page('关于',actions.about,s('connection'));
 page('本机服务',s('connection'),s('refresh'));
 page('模型',()=>{chat();models()},'.choice');
 page('推理强度',()=>models(true),'.strengths');
 page('项目权限',()=>{chat();permissionMenu()},'#permissions',274);
 page('附件菜单',()=>{chat();attachments()},'#skills .plugin',275);
 page('Plan 模式','#attach '+a('plan'),'#context .chip');
 page('多项上下文',()=>{c.plugin=long;c.files=[{name:long,id:'missing',size:23},{name:'引用',px:'PX-0000000000000000'}];syncSelection()},'#context '+a('preview'),276);
 page('待发附件','#context '+a('preview'),s('peek:0'));
 page('附件失效',s('peek:0'),s('preview'));
 page('会话正文',()=>{c.files=[];c.plugin=null;c.plan=false;chat()},'.snippet',277);
 page('代码折叠','.snippet [data-code=fold]',()=>$('.snippet pre').hidden);
 page('刷新保留折叠',()=>paint(c),()=>$('.snippet pre').hidden);
 page('消息操作',a('message:0'),title('消息操作'));
 page('更多操作',()=>{chat();actions.more()},s('taskOptions'));
 page('任务操作',s('taskOptions'),s('checkpoint'));
 page('排队与备注',()=>{c.running=true;c.queue=[{text:'稍后处理'}];c.checkpoint='检查';taskOptions()},s('restorePoint'));
 page('任务中心',s('activity'),'#tasksList .softCard');
 page('定时任务',b('timers'),'#sheet .softCard');
 page('新建计划',b('create'),'#interval',278);
 page('已有计划',()=>timedDesk(p),b('remove0'));
 page('移除计划确认',b('remove0'),b('confirm'));
 page('等待审批',()=>{c.approval={reason:'模拟确认',command:long,cwd:p.cwd,token:'test'};chat()},'.approval');
 page('失败重试',()=>{c.running=false;c.queue=[];c.approval=null;c.messages[0].status='failed';paint(c)},a('retryText:0'));
 page('用量与额度',()=>{c.messages[0].status='completed';usagePanel()},'#quota progress');
 page('压缩确认',s('compact'),title('压缩'));
 page('置顶列表',actions.pins,'#sheet .chatLine');
 page('搜索',search,'#needle',279,600);
 page('本地搜索',()=>set('#needle','排版'),'#matches .chatLine');
 page('全文查找',s('runSearch'),'.hit');
 page('筛选失效检查',()=>{const k=$('#searchKind');k.value='video';k.dispatchEvent(new Event('change'))},()=>!$('.hit'));
 page('收藏',s('stars'),'.hit');
 page('归档',s('archives'),'.hit');

 page('记忆设置',()=>{chat();contextDesk(p)},'#memoryStatus');
 page('摘要',b('summary'),'#nativeMemory pre');
 page('项目指令',b('agents'),'.sourceEditor');
 page('记忆列表',()=>memories(p),'.recallItem',280);
 page('记忆条目布局',()=>{},()=>getComputedStyle($('.recallItem')).flexDirection==='column');
 page('记忆详情','.recallItem',b('edit'));
 page('编辑记忆',b('edit'),'#correction');
 page('取消编辑',b('cancel'),b('forget'));
 page('删除记忆确认',b('forget'),b('confirm'));
 page('待生效条目',()=>memoryEntry({...row,pending:'edit'},row,()=>{}),'.docPreview');
 page('文件列表',()=>browseFiles(p),b('recent'),281);
 page('最近修改',b('recent'),b('patches'));
 page('AI 改动',b('patches'),b('source0'));
 page('文件根目录',b('back'),b('mkdir'));
 page('新目录',b('mkdir'),'#targetPath');
 page('取消目录',b('back'),b('create'));
 page('新文件',b('create'),'#targetPath');
 page('取消新文件',b('back'),b(0));
 page('文件菜单',b(0),b('copy'));
 page('复制文件',b('copy'),'#targetPath');
 page('返回文件',b('back'),b('move'));
 page('移动文件',b('move'),'#targetPath');
 page('取消移动',b('back'),b('edit'));
 page('文本编辑',b('edit'),'.sourceEditor');
 page('输入正文',()=>set('.sourceEditor','# 修改后\n'+long),'.sourceEditor');
 page('差异',b('diff'),'#review .ins');
 page('预览',b('preview'),'#review .rich',282);
 page('未保存提示',b('back'),b('stay'));
 page('确认页按返回保留编辑',()=>navigateBack(),()=>$('.sourceEditor')?.value.includes('修改后'));
 page('再次返回',b('back'),b('stay'));
 page('继续编辑',b('stay'),()=>$('.sourceEditor').value.includes('修改后'));
 page('放弃提示',b('back'),b('exit'));
 page('放弃草稿',b('exit'),b('recent'));
 page('Git',()=>gitDesk(p),'.gitRow',283);
 page('改动展开',b(0),'#delta0 .ins');
 page('新分支',b('branch'),'#branchName');
 page('版本库',b('back'),b('pull'));
 page('拉取确认',b('pull'),title('拉取'));
 page('取消拉取',b('back'),b('push'));
 page('推送确认',b('push'),title('推送'));
 page('取消推送',b('back'),b('aa2'));
 page('提交内容',b('aa2'),'#commitDetails pre');
 page('恢复预览',b('preview'),b('restore'));
 page('恢复点详情',()=>gitDesk(p),b('aa1'));
 page('查看恢复点',b('aa1'),'#restorePath');
 page('项目批量命名',project,'.startBatch');
 page('批量扫描',()=>{panel('任务','<div id="batchPanel"></div>');queueFor(p).panel=$('#batchPanel');batchScreen(p,{...report,running:true,scanning:true})},'#stopBatch');
 for(const [key,props] of Object.entries({处理中:{running:true},已停止:{stopped:true},结果:{},还原:{undo:true},异常:{error:'读取失败'}}))
  page('批量'+key,()=>batchScreen(p,{...report,...props}),'#batchPanel progress');
 page('成果列表',results,s('out:0'));
 for(const [i,sel] of ['#imageResult img','#docText',s('pdfOut:2'),s('playOut:3'),s('openOut:4')].entries()){
  page('成果 '+i,()=>openLocal(p.outputs[i].path),sel);
  if(!i)page('图片全屏',sel,'#photoStage');
  if(i===1)page('Office 预览',sel,'.docPreview');
 }
 page('延迟文件不能覆盖编辑器',()=>{openLocal('/slow');editDocument(p,'草稿',{text:'初稿'});set('.sourceEditor','正文');late()},()=>$('.sourceEditor')?.value==='正文');
 page('更新与备份',maintenance,'#releaseState button');
 for(const [i,label] of ['更新','回退','修复'].entries()){
  page(label+'确认','#releaseState button:nth-of-type('+(i+1)+')',b('apply'));
  page('取消'+label,b('cancel'),'#releaseState button');
 }
 page('健康检查',b('health'),()=>$('#releaseState').textContent.includes('空闲'));
 page('加密备份',b('backups'),'#backupList');
 page('菜单关闭',home,'.suggest');
 page('手点侧栏','header [data-a=menu]','#sideTree');
 page('项目树入口','aside [data-a=projects]','#fullTree');
 page('项目来源切换',a('scope:all'),'.sources .chosen');
 page('打开会话','#fullTree '+a('thread:2:42'),'.snippet');
 page('手点更多','#threadMore',s('manage'));
 page('项目与权限',s('manage'),s('openPermissions'));
 page('打开权限菜单',s('openPermissions'),'#permissions');
 page('关闭权限',()=>hideMenu(),'#input');
 page('手点模型','#pickModel','.choice');
 page('返回聊天',()=>navigateBack(),'#pickEffort');
 page('手点强度','#pickEffort','.strengths');
 page('返回输入栏',()=>navigateBack(),'#meter');
 page('手点用量','#meter','#quota progress');
 page('返回用量',()=>navigateBack(),'#workdir');
 page('手点工作区','#workdir',s('workspace:2'));
 page('继续原会话',s('workspace:2'),'.snippet');
 page('手点加号','#composer '+a('plus'),'#skills .plugin');
 page('选择技能','#skills .plugin','#context '+a('clearSkill'));
 page('移除技能','#context '+a('clearSkill'),()=>!c.plugin);
 page('准备并行任务',()=>{p.restricted=true;p.chats[1].running=true;set('#input','测试并行冲突')},'#send');
 page('并行任务确认','#send',s('confirmSend'));
 page('取消并行任务',s('dismiss'),()=>!body.classList.contains('open'));
 page('消息渲染',()=>{
  p.chats[1].running=false;p.restricted=false;set('#input','');
  c.messages[0].a='## 标题\n\n**重点**\n\n> 引用\n\n- 无序列表\n\n1. 有序列表\n\n|项目|结果|\n|---|---|\n|界面|通过|\n\n~~~js\nconst name="ok";\n~~~\n\n公式 $x^2+y^2$ 与 \\(x_1\\)\n\n~~~mermaid\nflowchart LR\nA-->B\n~~~\n\n![图片](/demo.png) ![动画](/demo.gif)\n\n<iframe src="about:blank"></iframe>';
  chat();sc.scrollTop=0;
 },()=>['h2','strong','blockquote','ul','ol','table','.hljs-keyword','.katex','[data-code=graph]'].every(sel=>flow.querySelector(sel)),284);
 page('图片链接及网页隔离',()=>toEnd(),()=>flow.querySelectorAll('[data-local]').length===2&&!flow.querySelector('iframe,img')&&flow.querySelectorAll('.katex').length===2,285);
 page('图文链接打开',".rich [data-local='/demo.png']",()=>$('.filePeek img')?.naturalWidth>0);
 page('主界面恢复',home,'.suggest');
 page('消息工具入口','nav '+a('hub'),'.tile');
 for(const [i,expect] of [[0,s('openPermissions')],[1,'#fullTree'],[3,'#tasksList'],[4,'.suggest'],[5,'#skills'],[6,'.modes'],[7,'#memoryStatus'],[8,'.choice']]){
  page('功能卡片 '+toolsList[i][0],'#tiles '+a('tool:'+i),expect);
  page('返回功能列表 '+i,()=>{hideMenu();showHub()},'.tile');
 }
 page('返回首页','nav '+a('home'),'.suggest');
})();