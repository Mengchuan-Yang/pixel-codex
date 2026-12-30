'use strict';
async function draw(source){
 const slot=document.getElementById('chart');
 try{
  if(/%%\{|^\s*---|\bclick\s/i.test(source))throw Error();
  mermaid.initialize({startOnLoad:false,securityLevel:'strict',maxTextSize:16000,maxEdges:300,htmlLabels:false});
  const result=await mermaid.render('preview',source);
  slot.innerHTML=result.svg;
 }catch{slot.textContent='无法绘制，请检查图表语法。配置指令和交互链接已禁用。'}
}
