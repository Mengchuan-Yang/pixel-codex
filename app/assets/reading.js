'use strict';
const rich=window.markdownit?.({html:false,breaks:true,linkify:true,highlight:(s,lang)=>{
 if(lang&&s.length<50000&&typeof hljs!=='undefined'&&hljs.getLanguage(lang))return hljs.highlight(s,{language:lang,ignoreIllegals:true}).value;
 return '';
}});
if(rich){
 // Keep math delimiters in prose. Rewriting raw Markdown also changes code and paths.
 rich.inline.ruler.before('escape','mathDelimiter',(state,silent)=>{
  if(state.src[state.pos]!=='\\'||!/[()[\]]/.test(state.src[state.pos+1]||''))return false;
  if(!silent)state.pending+=state.src.slice(state.pos,state.pos+2);
  state.pos+=2;return true;
 });
 function codeBlock(render){
  return (tokens,i,...args)=>{
   const lang=tokens[i].info.trim().split(/\s/)[0];
   return '<section class="snippet"><div><span>'+esc(lang||'代码')+'</span>'+
    (lang==='mermaid'?'<button data-code="graph">查看图表</button>':'')+
    '<button data-code="wrap" aria-pressed="false">自动换行</button>'+
    '<button data-code="copy">复制</button><button data-code="fold" aria-expanded="true">折叠</button></div>'+
    (/^(html?|html5)$/i.test(lang)?htmlTools():'')+render(tokens,i,...args)+'</section>';
  };
 }
 for(const kind of ['fence','code_block'])rich.renderer.rules[kind]=codeBlock(rich.renderer.rules[kind]);
 const open=url=>{
  if(/^https?:\/\//i.test(url))return '<button class="inlineLink" data-url="'+esc(url)+'">';
  if(localRef(fromLink(url)))return '<button class="inlineLink" data-local="'+esc(url)+'">';
  return '';
 };
 const link=(url,label)=>open(url)?open(url)+label+'</button>':label;
 rich.renderer.rules.image=(ts,i)=>link(ts[i].attrGet('src'),esc(ts[i].content||'查看图片'));
 rich.renderer.rules.link_open=(ts,i)=>open(ts[i].attrGet('href'))||'<button>';
 rich.renderer.rules.link_close=()=>'</button>';
 // Disallow HTML, custom protocols, remote image requests and automatic navigation.
 rich.validateLink=s=>/^https?:\/\//i.test(s)||localRef(fromLink(s));
 rich.renderer.rules.table_open=()=>'<div class="tableScroll"><table>';
 rich.renderer.rules.table_close=()=>'</table></div>';
 rich.renderer.rules.code_inline=(ts,i)=>{
  const value=ts[i].content,code='<code>'+esc(value)+'</code>';
  return link(value,code);
 };
}
function typeset(root=flow){
 if(!window.renderMathInElement)return;
 for(const el of root.querySelectorAll('.reply.rich')){
  if(!/[\\$]/.test(el.textContent))continue;
  renderMathInElement(el,{trust:false,throwOnError:false,maxExpand:300,maxSize:12,
   delimiters:[{left:'$$',right:'$$',display:true},{left:'$',right:'$',display:false},
    {left:'\\(',right:'\\)',display:false},{left:'\\[',right:'\\]',display:true}]});
 }
}
function appendText(text){
 focusReading(false);
 input.value+=(input.value?'\n':'')+text;
 input.oninput();closePanel();input.focus();
}
let selectedReply;
function messageMenu(i){
 const c=current(),m=c?.messages[i];if(!m)return;
 selectedReply={c,m,i,p:proj(),snippet:String(window.getSelection()||'')};
 const options=[['copy','复制回复'],['quote','引用选中内容或整条回复'],['star',c.stars?.includes(m.id)?'移除收藏':'收藏回复'],
 ['edit','编辑问题并另开分支'],['fork','从此处创建分支'],['read','朗读'],['silence','停止朗读'],
 ['md','导出 Markdown'],['pdf','导出 PDF'],['png','导出长图']];
 panel('消息操作',options.map(([id,name])=>btn('reply:'+id,'',name)).join(''));
}
async function replyAction(op){
 const {c,m,i,p,snippet}=selectedReply;
 if(c!==current()||!c.messages.includes(m))return closePanel();
 closePanel();
 if(op==='copy'){Messages.copy(m.a||m.q);return}
 if(op==='quote')return appendText((snippet||m.a||m.q).replace(/^/gm,'> ')+'\n');
 if(op==='star'){
  const set=new Set(c.stars||[]);if(!set.delete(m.id))set.add(m.id);
  c.stars=[...set];save();paint(c);return;
 }
 if(op==='read'||op==='silence')return Messages.speak(op==='read'?m.a:'');
 if(['md','pdf','png'].includes(op))return Messages.exportReply(m.a||m.q,op);
 if(!['fork','edit'].includes(op)||m.status==='inProgress')return toast('请等待本轮结束');
 const edit=op==='edit',prev=c.messages[c.messages.indexOf(m)-1];
 if(edit&&!prev&&c.older)return toast('请先加载上一轮消息');
 try{
  const result=edit&&!prev?null:await rpc('fork',{remote:c.remote,cwd:p.cwd,turn:edit?prev.id:m.id});
  if(p!==proj()||c!==current())return;
  const next=result?mergeChat(p,result):create();
  if(edit)next.draft=m.q;
  order(p);go(next.id);
 }catch(e){toast(e.error||'创建分支失败')}
}
function setCodeWrap(pre,wrap){
 pre.classList.toggle('wrapped',wrap);
 pre.closest('.snippet').querySelector('[data-code=wrap]').setAttribute('aria-pressed',String(wrap));
 if(wrap)pre.scrollLeft=0;
}
function setCodeFold(pre,hidden){
 pre.hidden=hidden;
 const button=pre.closest('.snippet').querySelector('[data-code=fold]');
 button.textContent=hidden?'展开':'折叠';
 button.setAttribute('aria-expanded',String(!hidden));
}
document.addEventListener('click',e=>{
 const b=e.target.closest('[data-code]');
 if(b){
  const pre=b.closest('.snippet').querySelector('pre');
  if(b.dataset.code==='wrap')setCodeWrap(pre,!pre.classList.contains('wrapped'));
  if(b.dataset.code==='copy')Messages.copy(pre.textContent);
  if(b.dataset.code==='graph')PixelDevice.diagram(pre.textContent);
  if(b.dataset.code==='fold')setCodeFold(pre,!pre.hidden);
  return;
 }
 const n=e.target.closest('[data-url],[data-local]');
 if(n?.dataset.url)Messages.visit(n.dataset.url);
 if(n?.dataset.local){
  const path=fromLink(n.dataset.local);
  if(n.closest('.turn')&&localRef(path))chatFile(n,path);else openLocal(path);
 }
});
