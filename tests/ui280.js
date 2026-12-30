(()=>{
 const p=proj(),c=current();
 p.name='拾光手记';p.cwd='/projects/journal';
 p.chats=[c,...['周末散步路线','窗边的光 · 相册','春季读书笔记','三月的城市风景','旅行记录模板','修复相册导出排版'].map((title,i)=>({id:i+201,remote:'fixture'+i,title,messages:[],loaded:true,draft:''}))];
 Object.assign(c,{title:'京都春日漫步计划',draft:'',messages:[
  {id:'a',status:'completed',q:'京都只有半天，想慢慢走，尽量避开人多的地方。',a:'可以从哲学之道南端出发，沿着水渠向北走。'},
  {id:'b',status:'completed',q:'沿途有适合拍照的地方吗？',a:'有。建议把清晨留给水边，树影和倒影都很清楚。\n\n### 两个值得停留的地方\n\n- **南禅寺水路阁**　从拱门侧边取景，能把几层砖拱拍进同一张照片。\n- **哲学之道**　走到小桥上，逆着光看水里的花瓣。\n\n路线和地点已经整理好了。\n\n`行程/京都漫步.md`'}
 ]});
 window.qa280={c,p};
 go(42);

 qa280.history=(count=365)=>{
  c.stars=['r3','r364'];
  c.draft='散步清单 · 不应被覆盖';
  c.messages=Array.from({length:count},(_,i)=>({
   id:'r'+i,q:i===3?'把页面标题改成 <img onerror=alert(1)>':i===1?'帮我整理路线':'第 '+(i+1)+' 个问题 · 记录街角的树影',
   a:i===3?'这段文字需要原样保留。':i===9?'~~~js\nconst marker = "MAPLE_09";\n~~~':
    i===13?'见 '+String.fromCharCode(96)+'行程/京都笔记.md'+String.fromCharCode(96):
    i===55?'小路和水渠。'.repeat(720)+'暮色长桥 · 只出现一次。':
    i%8===0?'水边有一座小桥，可以在这里等到清晨的第一缕阳光。':'沿着水渠慢慢走，走到银阁寺前。',
   steps:['不可导出的操作 '+i],status:i===7?'interrupted':'completed'
  }));
  c.older='page1';c.loaded=true;go(42);
 };
 qa280.pages=(mode='ok')=>{

  rpc=async(op,{cursor})=>{
   if(op!=='read')throw Error('unexpected request');
   await new Promise(resolve=>setTimeout(resolve,mode==='delay'?650:75));
   if(mode==='fail')throw {error:'模拟读取失败'};
   if(mode==='cycle')return {cursor:cursor==='page1'?'page2':'page1',messages:[]};
   const k=cursor==='page1'?1:2;
   return {cursor:k===1?'page2':null,messages:[
    {id:'older'+k,q:'更早的问题 '+k,a:'比夏天更早 '+k,status:'completed'},
    {id:k===1?'r0':'older1',q:'重复数据',a:'必须去重',status:'completed'}]};
  };
 };
 qa280.filter=value=>{
  const q=$('#turnQuery');q.value=value;q.dispatchEvent(new Event('input'));
 };
 qa280.largeExport=()=>{
  c.messages=[{id:'part1',q:'私有问题 甲',a:'导出开头甲\\n'+'桦树🌲'.repeat(157000),steps:['不可导出的操作'],status:'completed'},
              {id:'part2',q:'私有问题 乙',a:'导出结尾乙🌱',status:'completed'}];
  delete c.older;
  const d={query:'',kind:'all',top:0,count:50,select:false,chosen:new Set()};
  directoryState.set(c,d);
  confirmTranscript(p,c,c.messages,d);
 };

 qa280.outputs=cwd=>{
  p.cwd=cwd;
  p.outputs=['preview272/sample.md','preview272/图 1.png','手记/同名.md','收件箱/同名.md','手记/季度报告.xlsx','项目/选择页面的呈现与交互逻辑.ts','项目/样式表.css','测试/不可读.md'].map((path,i)=>
    i<2?{path,remote:c.remote,turn:'b'}:{path});
  c.draft='原来的草稿';
  state.skin='glass';theme();go(42);rpc=real280;
 };
 qa280.fileQuery=value=>{
  const field=$('#findOutput');field.value=value;field.dispatchEvent(new Event('input'));
 };

 qa280.drafts=()=>{
  state.projects[0].homeDraft='清晨的第一班车';
  p.homeDraft='不要覆盖行程';
  c.draft='周末想去郊外散步，帮我挑一条路线。\n\n沿途能看到水，还想找一家可以坐下来看书的咖啡店。最好离地铁不远。';
  p.chats[1].files=[{name:'参考手稿.md',px:'PX-0000000000000000'}];
  p.chats[2].archived=true;p.chats[2].draft='沿水路走，拍一些倒影。';
  state.skin='glass';theme();go(42);
 };
 qa280.edit=text=>{
  const field=$('#largeDraft');field.value=text;field.dispatchEvent(new Event('input',{bubbles:true}));
 };
 qa280.newState=cwd=>{
  save=qa280Save;
  state={projects:[{name:'QA',cwd,chats:[],hideLocalTopics:true},{name:'QA B',cwd,chats:[]}],pid:0,skin:'glass',mode:'dark',tid:null,haptic:false};
  theme();go(create().id);input.value='出发前\\n核对清单🍁';input.oninput();
 };

 qa280.search=mode=>{
  qa280.findCount=0;
  rpc=async(op,d)=>{
   if(op==='list')return {chats:[{remote:c.remote,title:c.title}]};
   if(op==='find'){
    qa280.findCount++;
    const results=Array.from({length:120},(_,i)=>({turn:'r'+i,snippet:'旅行清单 '+i+' · 记录街角的树影'}));
    if(!mode)return {hits:[...results,results[0]]};
    if(!d.cursor)return {cursor:'rest',hits:results.slice(0,3)};
    await new Promise(r=>setTimeout(r,mode==='slow'?1800:900));
    if(mode==='lateError')throw Error('测试已失效的查询');
    return {hits:results.slice(3)};
   }
   throw Error('unexpected');
  };
 };
})();
qa280.findFixture=()=>{
 qa280.history();state.mode='dark';state.skin='glass';state.reduceMotion=true;theme();
 const c=qa280.c;
 c.messages[7].q='桥边有青苔🌱吗？';
 c.messages[7].a='**青苔**🌱藏在桥下。';
 c.messages[9].a='~~~js\nconst places = ["'+'街角'.repeat(50)+'青苔🌱", "MAPLE_09"];\n~~~';
 c.messages[22].a='小路上的青[苔🌱](https://example.invalid)和石阶上的**青苔**🌱在雨后更亮。';
 c.messages[30].a='青\n\n苔🌱';
 c.messages[55].a='小路和水渠。'.repeat(720)+'青苔🌱';
 c.messages[65].steps=['青苔🌱'];
 c.messages[100].a='|地点|标记|\n|---|---|\n|'+'A'.repeat(80)+'|标记[7].*|';
 c.messages[120].a='[链接](https://example.invalid/hiddentarget)';
 c.stars=['r7','r55'];
 go(42);setCodeFold($('[data-turn=r9] .snippet pre'),true);
 sc.scrollTop=20960;
 window.atFind=id=>$('.located')?.dataset.turn===id;
 window.selectedFind=()=>CSS.highlights.get('found-text')?.values().next().value;
 window.exposedFind=()=>{
  const rect=selectedFind()?.getClientRects()[0],bar=$('#findBar').getBoundingClientRect();
  const bottom=$('footer').offsetHeight?$('footer').getBoundingClientRect().top:sc.getBoundingClientRect().bottom;
  return rect&&rect.left>=0&&rect.right<=innerWidth&&rect.top>=bar.bottom-1&&rect.bottom<=bottom+1;
 };
 window.openFind=(q,n=0)=>{
  turnDirectory();qa280.filter(q);$('#turnList [data-result="'+n+'"]')?.click();
 };
};

qa280.streamFixture=()=>{
 qa280.history();state.skin='glass';state.mode='dark';state.reduceMotion=true;theme();
 const c=qa280.c;
 c.older=null;c.running=true;c.turn='r364';
 c.messages[364]={q:'和之前一样，慢慢走。',a:'清晨的水边',status:'inProgress',steps:['正在准备'],id:c.turn};
 go(42);sc.scrollTop=4500;
 const row=()=>flow.lastElementChild;
 window.stream330={
  row,c,send:patch=>receiveStatus(c,{...c.messages.at(-1),...patch}),
  select:node=>{
   const range=new Range();
   range.selectNodeContents(node);
   getSelection().removeAllRanges();getSelection().addRange(range);
  },
  left:()=>$('#jump').getBoundingClientRect().left,
  time:(fast,i)=>{
   const update={...c.messages.at(-1),a:'水渠边的脚印 '+i};
   const t=performance.now();
   updateMessage(c,update);paint(c,false,fast?update:null);void sc.scrollHeight;
   return performance.now()-t;
  }
 };
};
