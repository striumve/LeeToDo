'use strict'
const $=id=>document.getElementById(id)
const pad=n=>String(n).padStart(2,'0')
const timeText=d=>pad(d.getHours())+':'+pad(d.getMinutes())
const day=d=>d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate())
function uuid(){
  if(crypto.randomUUID)return crypto.randomUUID()
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g,c=>{
    const n=crypto.getRandomValues(new Uint8Array(1))[0]&15
    return (c==='x'?n:(n&3)|8).toString(16)
  })
}
const device=localStorage.device ||= uuid()
let tasks=JSON.parse(localStorage.tasks||'[]'),page=0,editing=null,busy=false
let managing=false,order=JSON.parse(localStorage.order||'[]'),shown=[]
const selected=new Set()
$('sort').value=localStorage.sort||'due'
function pullNative(){
  if(!window.Lee)return false
  const next=merge(tasks,JSON.parse(Lee.snapshot()))
  if(next.length===tasks.length&&next.every((t,i)=>t===tasks[i]))return false
  tasks=next
  localStorage.tasks=JSON.stringify(tasks)
  return true
}
function consumePage(){
  const target=window.Lee?.takePage?.()
  if(target!==0&&target!==1)return false
  page=target;managing=false;selected.clear();$('search').value=''
  window.scrollTo(0,0)
  return true
}
window.refreshNative=()=>{
  const changed=pullNative()
  if(consumePage()||changed)render()
  if(changed)schedule()
}
function saveOrder(){
  localStorage.sort=$('sort').value
  localStorage.order=JSON.stringify(order)
  window.Lee?.sortTasks(localStorage.sort,localStorage.order)
}
function native(msg){
  const data=JSON.stringify(msg)
  if(window.Lee) Lee.send(data)
  else if(window.chrome?.webview) chrome.webview.postMessage(data)
  else if(msg.action==='sync') reply(null)
}
function widget(){
  if(!window.Lee)return
  const extra=JSON.parse(Lee.exchange(JSON.stringify(tasks),localStorage.pair||''))
  if(extra.length){
    tasks=merge(tasks,extra)
    localStorage.tasks=JSON.stringify(tasks)
    render()
  }
}
function save(sync=true){
  localStorage.tasks=JSON.stringify(tasks)
  render();widget()
  if(sync) schedule()
}
function change(item,patch){
  if(pullNative()&&item.updated&&!tasks.includes(item)){
    render();schedule()
    alert('任务已更新，请重试')
    return
  }
  const next={...item,...patch,device,updated:Math.max(Date.now(),item.updated+1)}
  tasks=merge(tasks,[next]);save()
}
function precision(){
  $('timed').disabled=!$('due').value
  if($('timed').disabled)$('timed').checked=false
  $('clockField').hidden=!$('timed').checked
  $('clock').required=$('timed').checked
}
$('timed').onchange=$('due').onchange=precision
function openEditor(item){
  editing=item
  $('editTitle').textContent=item?'编辑任务':'添加任务'
  $('title').value=item?.title || $('draft').value
  $('note').value=item?.note||''
  const d=new Date(item?.due||Date.now())
  $('due').value=(!item||item.due)?day(d):''
  $('timed').checked=!!item?.due&&!dateOnly(item.due)
  $('clock').value=$('timed').checked?timeText(d):'18:00'
  precision()
  $('del').hidden=!item
  $('editor').showModal()
}
$('detail').onclick=()=>openEditor()
$('quick').onsubmit=e=>{
  e.preventDefault()
  const title=$('draft').value.trim()
  if(!title)return $('draft').focus()
  if(page===1)return openEditor()
  add(title,'',0)
}
function add(title,note,due){
  change({id:uuid(),updated:0,done:false,deleted:false},{title,note,due})
  $('draft').value='';$('search').value='';render()
}
$('editForm').onsubmit=e=>{
  e.preventDefault()
  const title=$('title').value.trim(), note=$('note').value.trim()
  const due=deadline($('due').value,$('timed').checked?$('clock').value:'')
  if(!title)return $('title').focus()
  if(!Number.isFinite(due)||(page===1&&!editing&&!due)||due<0||due>253402300799999)return alert('请设置有效的截止时间')
  const target=due?1:0
  if(editing){
    if(!tasks.includes(editing))return alert('此任务已在其他设备上修改，请关闭后重新打开')
    change(editing,{title,note,due})
  } else add(title,note,due)
  $('editor').close()
  if(page!==target){page=target;$('search').value='';render()}
}
$('del').onclick=()=>{
  if(!tasks.includes(editing))return alert('任务已变更，请重新打开')
  if(confirm('确定删除这条任务？')){
    change(editing,{deleted:true,title:'',note:'',due:0});$('editor').close()
  }
}
document.querySelectorAll('[data-close]').forEach(b=>b.onclick=()=>b.closest('dialog').close())
const pages=[...document.querySelectorAll('[data-page]')]
pages.forEach((b,i)=>b.onclick=()=>{
  page=i;managing=false;selected.clear();$('search').value=''
  window.scrollTo(0,0);render()
  animateIn($(page===2?'focus':'list'))
})
$('search').oninput=()=>{selected.clear();render()}
$('sort').onchange=()=>{
  if($('sort').value==='manual'){
    if(!order.length)order=ordered(tasks,localStorage.sort||'due').map(t=>t.id)
    managing=true
  }
  saveOrder();render()
}
$('manage').onclick=()=>{managing=!managing;selected.clear();render()}
$('selectAll').onclick=()=>{
  if(selected.size===shown.length)selected.clear()
  else shown.forEach(t=>selected.add(t.id))
  render()
}
function applyBatch(remove){
  if(!selected.size)return
  if(pullNative()){
    selected.clear();render();schedule()
    return alert('清单已更新，请重新选择')
  }
  if(remove&&!confirm('确定删除选中的 '+selected.size+' 项任务？同步后其他设备也会删除。'))return
  tasks=batchUpdate(tasks,selected,remove,device,Date.now())
  selected.clear();managing=false;save()
}
$('deleteMany').onclick=()=>applyBatch(true)
$('completeMany').onclick=()=>applyBatch(false)
function animateIn(el){
  if(!window.matchMedia?.('(prefers-reduced-motion: reduce)').matches)
    el.animate?.([{opacity:.4,transform:'translateY(6px)'},{opacity:1,transform:'none'}],{duration:180,easing:'ease-out'})
}
function moveTask(t,other,group){
  order=moveInOrder(ordered(tasks,$('sort').value,order),t.id,other.id,group)
  $('sort').value='manual';saveOrder();render()
}
let dragging=false
function dragHandle(row,group,i){
  const grip=document.createElement('button')
  grip.className='grip';grip.title='拖动排序'
  grip.setAttribute('aria-label','拖动排序 '+group[i].title)
  grip.onkeydown=e=>{
    const step=e.key==='ArrowUp'?-1:e.key==='ArrowDown'?1:0
    if(!step||!group[i+step])return
    e.preventDefault()
    const parent=row.parentElement
    moveTask(group[i],group[i+step],group)
    parent.children[i+step].querySelector('.grip').focus()
  }
  grip.onpointerdown=e=>{
    if(dragging||e.button!==0||!e.isPrimary)return
    e.preventDefault()
    grip.setPointerCapture(e.pointerId)
    dragging=true
    const rows=[...row.parentElement.children]
    const rects=rows.map(r=>r.getBoundingClientRect())
    const startY=e.clientY,scroll=window.scrollY
    const gap=rects[1].top-rects[0].bottom
    let target=i,y=startY,frame
    row.classList.add('dragging')
    function draw(){
      const edge=window.innerWidth<=740?134:55
      const speed=y<85?-Math.min(15,(85-y)/3):y>innerHeight-edge?Math.min(15,(y-innerHeight+edge)/3):0
      if(speed)window.scrollBy(0,speed)
      const dy=y-startY+window.scrollY-scroll
      row.style.transform='translateY('+dy+'px)'
      const center=rects[i].top+rects[i].height/2+dy
      target=i
      rects.forEach((r,j)=>{
        if(j<i&&center<r.top+r.height/2)target=Math.min(target,j)
        if(j>i&&center>r.top+r.height/2)target=j
      })
      rows.forEach((r,j)=>{
        if(j===i)return
        const shift=j>=target&&j<i?1:j<=target&&j>i?-1:0
        r.style.transform='translateY('+shift*(rects[i].height+gap)+'px)'
      })
      frame=requestAnimationFrame(draw)
    }
    function finish(ev){
      if(!dragging||ev.pointerId!==e.pointerId)return
      cancelAnimationFrame(frame)
      dragging=false
      grip.onpointermove=grip.onpointerup=grip.onpointercancel=grip.onlostpointercapture=null
      if(ev.type==='pointerup'&&i!==target)moveTask(group[i],group[target],group)
      else render()
    }
    grip.onpointermove=ev=>{if(ev.pointerId===e.pointerId)y=ev.clientY}
    grip.onpointerup=grip.onpointercancel=grip.onlostpointercapture=finish
    draw()
  }
  row.append(grip)
}
function render(){
  if(dragging)return
  const now=new Date()
  $('date').textContent=now.toLocaleDateString('zh-CN',{month:'long',day:'numeric',weekday:'long'})
  pages.forEach((b,i)=>b.classList.toggle('active',i===page))
  $('heading').textContent=['我的清单','截止日期','专注时光'][page]
  $('list').hidden=page===2;$('focus').hidden=page!==2;$('progress').hidden=page===2
  if(page===2){$('summary').textContent='一次只做一件事';return}
  const all=ordered(tasks,$('sort').value,order).filter(t=>Boolean(t.due)===(page===1))
  const pending=all.filter(t=>!t.done),late=pending.filter(t=>t.due&&t.due<now)
  $('summary').textContent=pending.length+' 项待完成　'+(late.length?late.length+' 项逾期':'已完成 '+(all.length-pending.length)+' 项')
  $('progress').value=all.length?1-pending.length/all.length:0
  $('draft').placeholder=page?'添加有截止日期的任务':'添加待办，按回车保存'
  const q=$('search').value.trim().toLowerCase()
  const visible=all.filter(t=>(t.title+' '+t.note).toLowerCase().includes(q))
  const n=visible.filter(t=>!t.done).length
  $('label').textContent='待完成 · '+n
  $('manage').textContent=managing?'退出':'管理'
  $('batch').hidden=!managing
  $('quick').hidden=managing
  shown=visible
  const ids=new Set(visible.map(t=>t.id))
  for(const id of selected)if(!ids.has(id))selected.delete(id)
  $('selected').textContent='已选 '+selected.size
  $('selectAll').textContent=selected.size&&selected.size===visible.length?'取消全选':'全选'
  $('selectAll').disabled=!visible.length
  $('deleteMany').disabled=!selected.size
  $('completeMany').disabled=!visible.some(t=>selected.has(t.id)&&!t.done)
  if(managing)$('finished').open=true
  const existing=new Set([...document.querySelectorAll('.row')].map(r=>r.dataset.id))
  $('rows').replaceChildren();$('done').replaceChildren()
  $('finished').hidden=n===visible.length
  $('count').textContent='已完成 · '+(visible.length-n)
  if(!n){
    const empty=document.createElement('div');empty.className='empty'
    empty.textContent=q?'没有匹配的待办':page?'暂无待处理的截止日期':all.length?'全部完成了！':'在上方添加第一条待办'
    $('rows').append(empty)
  }
  const groups=[visible.filter(t=>!t.done),visible.filter(t=>t.done)]
  for(const group of groups)for(const [i,t] of group.entries()){
    const row=document.createElement('div');row.className='row'
    const check=document.createElement('input');check.type='checkbox';check.checked=t.done
    check.setAttribute('aria-label','完成 '+t.title)
    check.onchange=()=>change(t,{done:check.checked})
    const btn=document.createElement('button');btn.textContent=t.title;btn.onclick=()=>openEditor(t)
    if(t.note){const note=document.createElement('small');note.textContent=t.note;btn.append(note)}
    row.append(check,btn)
    if(managing){
      row.classList.toggle('picked',selected.has(t.id))
      check.checked=selected.has(t.id)
      check.setAttribute('aria-label','选择 '+t.title)
      check.onchange=btn.onclick=()=>{
        if(selected.has(t.id))selected.delete(t.id)
        else selected.add(t.id)
        render()
      }
    }
    if(t.due){
      const tag=document.createElement('time'),d=new Date(t.due)
      const late=!t.done&&d<now
      tag.textContent=(late?'逾期 · ':'')+(day(d)===day(now)?'今天':day(d).slice(d.getFullYear()===now.getFullYear()?5:0))+(dateOnly(t.due)?'':' '+timeText(d))
      if(late)tag.className='late'
      tag.onclick=btn.onclick;row.append(tag)
    }
    if(managing&&group.length>1)dragHandle(row,group,i)
    row.dataset.id=t.id
    $(t.done?'done':'rows').append(row)
    if(existing.size&&!existing.has(t.id)&&!managing)animateIn(row)
  }
}

let timeout,queued=false
function schedule(){clearTimeout(timeout);timeout=setTimeout(sync,600)}
function sync(){
  if(pullNative())render()
  if(!localStorage.pair)return
  if(busy){queued=true;return}
  busy=true;$('status').textContent='同步中';$('message').textContent='正在连接…'
  native({action:'sync',pair:localStorage.pair,tasks})
}
function reply(remote){
  if(!busy)return
  busy=false
  if(Array.isArray(remote)){
    const merged=merge(tasks,remote)
    if(JSON.stringify(tasks)!==JSON.stringify(merged)){tasks=merged;save(false)}
    $('status').textContent='已同步';$('message').textContent='上次同步 '+timeText(new Date())
  }else{
    $('status').textContent='同步失败';$('message').textContent='请检查网络、端口、配对信息和系统时间。任务已保存在本机。'
  }
  if(queued){queued=false;schedule()}
}
window.chrome?.webview?.addEventListener('message',e=>reply(e.data))
$('more').onclick=()=>$('options').showModal()
$('cloud').onclick=()=>{$('options').close();$('pair').value=localStorage.pair||'';$('settings').showModal()}
$('pairForm').onsubmit=e=>{
  e.preventDefault()
  if(busy)return
  const value=$('pair').value.trim()
  if(!/^https:\/\/[\w.-]+:\d{1,5}\|[a-f\d]{64}\|[a-f\d]{48}$/i.test(value)){
    $('message').textContent='请粘贴完整配对信息';return
  }
  localStorage.pair=value;widget();sync()
}
$('unlink').onclick=()=>{
  if(busy)return
  delete localStorage.pair;widget();$('pair').value='';$('status').textContent='未连接';$('message').textContent='已断开，保留本机清单'
}

let timer=JSON.parse(localStorage.timer||'null')||{mode:0,start:0,spent:0,rest:false,minutes:30}
const tabs=[...$('tabs').children]
$('minutes').value=timer.minutes
function saveTimer(){localStorage.timer=JSON.stringify(timer);tick()}
function reset(mode,rest=false){
  Object.assign(timer,{mode,rest,spent:0,start:0});saveTimer()
}
tabs.forEach((b,i)=>b.onclick=()=>{
  if(timer.mode!==i&&(!timer.start||confirm('结束当前计时并切换模式？'))) reset(i)
})
$('minutes').onchange=()=>{
  timer.minutes=Math.max(1,Math.min(720,Math.round(+$('minutes').value)||30))
  $('minutes').value=timer.minutes;saveTimer()
}
$('reset').onclick=()=>reset(timer.mode)
$('go').onclick=()=>{
  if(timer.start){timer.spent=elapsed(timer,Date.now());timer.start=0}
  else timer.start=Date.now()
  saveTimer()
}
function tick(){
  const {mode,start,spent,rest,minutes}=timer
  const total=(mode===2?minutes:rest?5:25)*60000
  const used=elapsed(timer,Date.now())
  if(mode!==1&&used>=total){
    reset(mode,mode===0&&!rest)
    native({action:'bell'})
    $('hint').textContent=mode===2?'倒计时结束':rest?'休息结束，开始下一轮吧':'专注完成，可以开始休息了'
    return
  }
  const s=mode===1?Math.floor(used/1000):Math.ceil((total-used)/1000)
  $('digits').textContent=(s>=3600?pad(Math.floor(s/3600))+':':'')+pad(Math.floor(s/60)%60)+':'+pad(s%60)
  $('ring').style.setProperty('--angle',100*(mode===1?used%60000/60000:1-used/total)+'%')
  $('phase').textContent=mode===1?'正计时':mode===2?'倒计时':rest?'短休息':'专注'
  $('go').textContent=start?'暂停':spent?'继续':'开始'
  $('custom').hidden=mode!==2;$('minutes').disabled=!!(spent||start)
  tabs.forEach((b,i)=>b.classList.toggle('active',mode===i))
  if(start||!$('hint').textContent)$('hint').textContent=mode?'保持应用在前台以接收结束提示':'专注 25 分钟 · 休息 5 分钟'
}
$('focus').addEventListener('click',()=>{$('hint').textContent='';tick()})
pullNative();consumePage();render();widget();saveOrder();tick();sync()
window.addEventListener('focus',window.refreshNative)
setInterval(tick,300)
setInterval(()=>{render();sync()},30000)
document.addEventListener('visibilitychange',()=>{if(!document.hidden){tick();sync();render()}})
