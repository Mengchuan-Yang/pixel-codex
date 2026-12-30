'use strict';
let revision=0;
async function draw(source,dark,colors){
 const id=++revision;
 const [paper,soft,ink,muted,accent]=colors;
 document.body.style.color=ink;
 document.documentElement.style.colorScheme=dark?'dark':'light';
 const slot=document.getElementById('chart');
 try{
  if(/%%\{|^\s*---|\bclick\s/i.test(source))throw Error();
  mermaid.initialize({theme:'base',themeVariables:{darkMode:dark,background:paper,
   fontFamily:'system-ui, sans-serif',primaryColor:soft,primaryTextColor:ink,primaryBorderColor:accent,
   lineColor:muted,textColor:ink,edgeLabelBackground:paper,secondaryColor:soft,tertiaryColor:paper},
   startOnLoad:false,securityLevel:'strict',maxTextSize:16000,maxEdges:300,htmlLabels:false});
  const result=await mermaid.render('preview'+id,source);
  if(id!==revision)return;
  slot.innerHTML=result.svg;
  for(const rect of slot.querySelectorAll('.node rect:not([rx]),.node rect[rx="0"]')){
   rect.setAttribute('rx','10');rect.setAttribute('ry','10');
  }
 }catch{if(id===revision)slot.textContent='无法绘制，请检查图表语法。配置指令和交互链接已禁用。'}
}
