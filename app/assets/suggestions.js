'use strict';
// Recommendations stay local. Only an explicit card tap puts text into the editor.
const prompts={
 preference:[
  ['🧠','把偏好变成检查项','按这条项目偏好「$」，整理一份下次交付前可以核对的清单。'],
  ['🎯','结合偏好安排下一步','请参考我的项目记忆「$」，推荐一个现在能完成的小任务，给出预期结果。'],
  ['🗒️','调整工作方式','我的项目记忆是「$」。看看现有工作方式哪些地方还可以更贴合这条要求。'],
  ['💬','起草一条任务说明','根据项目偏好「$」，帮我写一个可以反复使用的任务描述，留出需要补充的部分。'],
  ['⚖️','比较两种方案','参考项目偏好「$」，比较两种可选的推进方式，指出它们的取舍。'],
  ['📌','核对偏好是否适用','结合最近的项目进展，判断「$」在哪些情形下适用。只给建议，不修改记忆。']
 ],
 verify:[
  ['🔍','核对进展','对照「$」的本地记录，找出还缺证据的结论。怎样用最少的步骤确认？'],
  ['🧪','设计一次验证','为「$」设计一次小范围验证，写出操作步骤、预期结果和失败时该查什么。先不要执行。'],
  ['📝','补一份验收清单','把「$」里已经确认的结果和仍需核对的事项分开，整理成一份可勾选的清单。']
 ],
 recovery:[
  ['🛟','检查恢复方法','根据「$」的历史记录，列出中断后如何确认进度、避免重复操作。只给方案。'],
  ['↩️','梳理回退步骤','回顾「$」涉及的改动，哪些可以还原？哪些还缺备份？先不修改任何内容。']
 ],
 files:[
  ['🗂️','整理文件索引','根据「$」已有记录做一份文件索引，列出用途和查找方式，标出不确定的位置。不要移动文件。'],
  ['📑','核对交付物','梳理「$」涉及的文件，按原件、工作副本和最终成果分类。先列清单，不修改文件。']
 ],
 media:[
  ['🎞️','规划素材整理','为「$」拟一套素材分类和命名规则，给两个示例。只用已有记录，不打开媒体。'],
  ['🖼️','检查素材质量','针对「$」列出核对画质、格式和原件保留情况的方法，不读取媒体内容。']
 ],
 app:[
  ['📱','模拟一次实机使用','结合「$」的使用场景，写一条从打开到完成操作的实机测试路线，标出容易卡住的地方。'],
  ['🛠️','排查使用问题','围绕「$」，把可能遇到的问题按现象、原因和检查方法列成一张排查表。'],
  ['🧭','精简操作步骤','回顾「$」的操作流程，找出可以减少点击或重复输入的步骤，先给修改建议。']
 ],
 report:[
  ['📊','核对分析依据','回顾「$」，把有记录支持的事实、推测和缺失的信息分开，先不访问其他数据。'],
  ['🗒️','做一页简报','只根据已有的「$」记录，写一页简报，列出关键发现、限制和需要补充的信息。']
 ],
 general:[
  ['🧩','梳理决定','回顾「$」，列出已做的决定、当时的理由和现在值得重新确认的条件。'],
  ['🎯','选一个小目标','结合「$」最近的进度，推荐一个今天可以完成的小目标，并说明怎样算完成。'],
  ['📋','准备交接说明','根据「$」的当前记录，写一份简短的交接说明，让下次可以从上次停下的地方开始。'],
  ['🕰️','回看变化','把「$」相关记录按时间整理，标出最近一次变化及其影响。'],
  ['🧰','提炼可复用步骤','从「$」中找出可能重复的工作，整理成一个下次能直接用的步骤清单。'],
  ['💡','比较两种做法','围绕「$」给出两种下一步思路，比较耗时、风险和适用条件。'],
  ['🗺️','理清依赖','针对「$」，哪些事情可以独立推进，哪些需要先确认条件？给出建议顺序。'],
  ['🔎','找出关键问题','关于「$」，目前最值得先问清楚的三个问题是什么？为什么？'],
  ['📌','保留关键细节','把「$」整理成五条下次需要记住的要点，先给我看，不修改记忆。']
 ]
};
function cleanTopic(raw){
 const text=String(raw||'').replace(/\s+/g,' ').trim();
 if(!text||/https?:|@|\d{6}|[A-Za-z0-9_-]{28,}|PX-[a-f\d]{16}|密码|验证码|密钥|令牌|口令|支付|token|secret|api.?key|^\/|^新对话$|^你好[，,]/i.test(text))return '';
 return Array.from(text).slice(0,54).join('');
}
// Keep short opaque repeat markers in project state instead of copies of memory text.
function ideaKey(text){
 let n=0;
 for(let i=0;i<text.length;i++)n=(Math.imul(n,31)+text.charCodeAt(i))>>>0;
 return n;
}
function suggestForProject(p,topics=[]){
 const sources=new Map();
 function add(raw,reason,cues=[],priority=0){
  const title=cleanTopic(raw);
  if(!title||sources.has(title))return;
  sources.set(title,{title,reason,cues,priority});
 }
 if(p.memory)for(const part of p.memory.split(/[。；;\n]/))add(part,'项目记忆',['preference'],5);
 for(const t of topics)add(t.title,'Codex 本地记忆',t.cues,2);
 for(const c of p.chats.filter(c=>c.remote&&c!==current()&&c.pin).slice(0,6))add(c.title,'置顶对话',[],1);
 if(sources.size<3)for(const c of p.chats.filter(c=>c.remote&&c!==current()).slice(0,12))add(c.title,'最近对话');
 // With no history, keep the origin explicit and rotate possible starting points.
 if(!sources.size)add(cleanTopic(p.name)||'当前项目','项目起步');
 const history=p.ideaHistory||[],pool=[];
 for(const {title,reason,cues,priority} of sources.values()){
  const topic=ideaKey(title);
  for(const kind of (reason==='项目记忆'?cues:[...cues,'general'])){
   for(const [emoji,action,template] of prompts[kind]||[]){
    const id=ideaKey(title+'|'+action),intent=ideaKey(action);
    const last=history.findIndex(x=>x.id===id);
    const score=priority*2+(kind==='general'?0:3)+Math.random()*2
      -(last<0?0:100-last)-(history.slice(0,3).some(x=>x.topic===topic)?15:0)
      -(history.slice(0,3).some(x=>x.intent===intent)?9:0);
    pool.push({id,topic,intent,score,card:[emoji,action+' · '+title,template.replace('$',()=>title),reason]});
   }
  }
 }
 const picked=[];
 while(picked.length<3){
  pool.sort((a,b)=>b.score-a.score);
  const preferred=['Codex 本地记忆','项目记忆'][picked.length];
  const index=preferred?pool.findIndex(x=>x.card[3]===preferred):-1;
  const next=pool.splice(Math.max(index,0),1)[0];picked.push(next);
  for(const other of pool){
   if(other.topic===next.topic)other.score-=30;
   if(other.intent===next.intent)other.score-=20;
  }
 }
 p.ideaHistory=[...picked.map(({id,topic,intent})=>({id,topic,intent})),...history].slice(0,27);
 return picked.map(x=>x.card);
}
let deckOpen=false,ideas=[],ideaRequest=0,refreshOnExpand=false;
function redrawIdeas(){
 flow.innerHTML=welcome(!current());sc.scrollTop=0;updateJump();
}
function showingStart(){
 const c=current();
 return !state.browse&&!state.hub&&(!c||(!c.remote&&!c.messages.length&&!c.sending));
}
function newIdeas(){
 if(!showingStart())return;
 const p=proj(),c=current(),ticket=++ideaRequest;
 refreshOnExpand=false;
 function apply(topics){
  if(ticket!==ideaRequest||proj()!==p||current()!==c||!showingStart())return;
  ideas=suggestForProject(p,topics);
  redrawIdeas();save();
 }
 if(!window.PixelLink||p.hideLocalTopics){apply([]);return}
 ideas=[];
 flow.innerHTML='<div class="meta" role="status">正在整理本地建议…</div>';
 let finished=false;
 const settle=topics=>{
  if(finished)return;
  finished=true;clearTimeout(timeout);apply(topics);
 };
 const timeout=setTimeout(()=>settle([]),2000);
 rpc('memoryTopics',{cwd:p.cwd}).then(data=>settle(data.topics),()=>settle([]));
}
