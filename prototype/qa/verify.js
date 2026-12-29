(()=>{
 let tests=0;
 const check=(ok,name)=>{if(!ok)throw Error(name);tests++};
 const click=a=>{const el=document.querySelector('[data-a="'+a+'"]');check(!!el,'missing '+a);el.click()};
 try{
  go(null);input.value='keep draft';input.oninput();$('nav button:last-child').click();
  check(state.hub&&document.querySelectorAll('#tiles .tile').length===9,'nine tools');
  check($('nav button:last-child').ariaCurrent==='page','active hub');
  const filter=q=>{$('#query').value=q;$('#query').oninput()};
  filter('项目');check($('#tiles').innerText==='Projects','Chinese search');
  filter('cOdEX');check($('#tiles').innerText==='Codex','case');
  filter('nomatch');check(!!$('.noTools'),'empty search');filter('');
  for(const i of [2,3,5,7,8]){click('tool:'+i);check(sheet.textContent.includes('离线预览'),'tool preview');closePanel()}
  $('#hub [data-a="preferences"]').click();check(sheet.textContent.includes('触觉反馈'),'preferences');
  click('buzz');check(!state.haptic,'mute');click('buzz');check(state.haptic,'haptic');
  $('#sheet [data-a="account"]').click();click('rename');$('#sheet input').value='<b>昵称</b>';$('#sheet form').requestSubmit();
  check(!$('#sheet b')&&state.nickname==='<b>昵称</b>','local name');drawer();
  check($('#dock').textContent.includes('账户')&&$('#dock').textContent.includes('设置'),'footer');
  const bounds=$('#dock .identity').getBoundingClientRect();
  check(bounds.bottom<=innerHeight-24&&bounds.top>0,'dock '+bounds.bottom+'/'+innerHeight);
  closePanel();navigateBack();check(input.value==='keep draft','home preserved');input.value='';input.oninput();
  showHub();click('tool:1');check(state.browse&&!state.hub,'projects from tools');
  go(0);projects();
  check($('#catalog .branch')&&$('#fullTree .leaf').textContent.includes('上拉'),'tree');
  click('fold:0');check(!$('#fullTree .branch:first-child .leaf'),'fold');
  click('fold:0');click('limit:0');check($('#fullTree').querySelectorAll('.leaf').length===proj().chats.length,'limit');
  click('limit:0');click('make');
  const submit=name=>{$('#sheet input').value=name;$('#sheet form').requestSubmit()};
  submit('   ');submit(' Pixel Codex ');check(state.projects.length===1,'blank/duplicate');
  submit('旅拍工作');check(state.pid===1&&current().title==='新对话','create');
  const write=q=>{input.value=q;input.oninput()};
  write('测试同名');click('send');write('草稿 @one');
  const old=current().id;
  drawer();click('compose:0');check(state.pid===0&&!current().messages.length,'new in other');
  write('测试同名');click('send');check(current().title==='测试同名','same title');
  projects();click('thread:1:'+old);check(input.value==='草稿 @one','restore');
  projects();click('fold:0');drawer();check($('#sideTree .fold').getAttribute('aria-expanded')==='false','share collapse');
  click('search');$('#sheet input').value='测试同名';$('#sheet input').oninput();
  check($('#matches').querySelectorAll('.leaf').length===2,'search');
  $('#sheet input').value='no-match';$('#sheet input').oninput();check(!$('#matches .leaf'),'no match');
  navigateBack();navigateBack();check(current().id===old,'back');
  go(null);write('草稿');click('deck');click('memory');$('#sheet textarea').value='先查手机 <b>实测</b>';$('#sheet form').requestSubmit();
  check(ideas[0][2].includes('先查手机')&&!$('.idea b'),'memory project html');
  check(JSON.parse(localStorage.getItem(key)).projects[1].memory==='先查手机 <b>实测</b>','memory persistence');
  check(ideas[1][2].includes('测试同名'),'project history');
  click('idea:0');check(!deckOpen&&input.value.startsWith('草稿')&&input.value.includes('先查手机'),'append to draft');
  check(proj().chats.length===1,'no auto send');input.blur();drawer();dispatchAction('thread:0:0');go(null);
  check(!ideas.some(i=>i[2].includes('先查手机')),'no cross memory');
  state.pid=1;go(null);check(ideas[0][2].includes('先查手机'),'saved memory');editMemory();$('#sheet textarea').value='';$('#sheet form').requestSubmit();
  check(!proj().memory&&!ideas.some(i=>i[2].includes('先查手机')),'clear memory');
  go(null);write('only in 1');projects();if(state.projects[0].collapsed)click('fold:0');click('thread:0:0');go(null);check(input.value==='','home isolation');
  state.pid=1;go(null);check(input.value==='only in 1','home restore');
  go(old);write('');['整理沿途照片','查看交付进度','修订预览尺寸'].forEach(t=>{fresh();write(t);send()});
  go( old );actions.pin();check($('#sideTree .here .leaf').textContent.includes('同名'),'pin');
  closePanel();go( null );projects();
  state.pid=0;go(10);sc.scrollTop=158;write('draft');
  for(let skin of ['pixel','ink','codex']){
   for(let m of ['dark','light','system']){
    settings();click('skin:'+skin);settings();click('mode:'+m);closePanel();
    for(let night of [false,true]){
     systemMode(night);
     let d=m==='system'?night:m==='dark';
     check(body.dataset.mode===(d?'dark':'light'),'mode');
     check(getComputedStyle(body).colorScheme===(d?'dark':'light'),'scheme');
     check(input.value==='draft'&&Math.abs(sc.scrollTop-158)<2,'position');
    }
   }
  }
  write('');go(null);click('voice');check(sheet.textContent.includes('麦克风'),'mic');navigateBack();
  click('plus');check($('#attachList .option').textContent==='Camera','attachment options');
  check($('#attachList').scrollHeight>$('#attachList').clientHeight,'scrollable plugins');
  $('#attach').getAnimations().forEach(animation=>animation.finish());
  check(Math.abs($('#attach').getBoundingClientRect().bottom-$('#composer').getBoundingClientRect().top+8)<2,'anchor');
  navigateBack();check(!body.classList.contains('attaching'),'back closes popup');
  for(let kind of ['camera','photos','file']){attachments();click(kind);check(sheet.textContent.includes('附件入口'),'file preview');navigateBack()}
  go(0);attachments();click('plan');check(current().plan,'plan on');
  attachments();click('plugin:pdf');check(current().plugin==='pdf','select PDF');
  go(1);check(!current().plugin&&!current().plan,'tool isolation');go(0);check($('#context').textContent.includes('pdf'),'restore PDF');
  selectTool('plugin','pdf');selectTool('plan');check(!$('#context').textContent,'remove');
  attachments();click('hideMenu');check(!body.classList.contains('attaching'),'outside closes popup');
  go(0);click('trace');check(sheet.textContent.includes('步骤'),'steps');navigateBack();
  click('diff');check(sheet.textContent.includes('Conversation.kt'),'code');navigateBack();
  projects();click('scope:all');check(state.scope==='all','all');click('scope:local');check(state.scope==='local','device');
  state.tid=null;state.projects.forEach(p=>p.collapsed=false);projects();
  const snapshot=JSON.stringify(state);
  try{
   click('make');submit('A'.repeat(44)+'⭐<b>');write('  ');send();check(!current().messages.length,'spaces');
   write('文字☕'.repeat(500)+'<button>hello</button>');check(input.clientHeight<=130,'composer height');send();
   check(!flow.querySelector('.user button')&&flow.textContent.includes('<button>'),'escaped input');
   check(sc.scrollWidth<=sc.clientWidth,'long text fits');
   projects();check($('#catalogScroll').scrollWidth<=$('#catalogScroll').clientWidth,'long tree name');
   dispatchAction('compose:2');check(state.pid===2,'new project scope');
   for(let n=0;n<38;n++){write('messages '+n);send();fresh()}
   projects();dispatchAction('limit:2');check($('#fullTree .here').querySelectorAll('.leaf').length===proj().chats.length,'large tree');
   drawer();check($('#sideTree .here').querySelectorAll('.leaf').length===proj().chats.length,'large drawer');
   closePanel();dispatchAction('limit:2');dispatchAction('fold:2');check(!$('#fullTree .here .leaf'),'collapse long');
   dispatchAction('compose:2');check(!state.browse&&!proj().collapsed,'new from collapsed');
   actions.prompt();check(!!input.value,'suggestion');
   input.blur();projects();navigateBack();check(input.value.includes('项目进度'),'suggestion draft');
  } finally {state=JSON.parse(snapshot);theme();closePanel();render(false)}
  return 'PASS '+tests;
 }catch(e){return 'FAIL '+tests+' '+e.message+' '+e.stack}
})()
