// npm install --prefix .build/ui-test --ignore-scripts jsdom@26
const {JSDOM}=require('../.build/ui-test/node_modules/jsdom')
const fs=require('node:fs')
const test=require('node:test')
const assert=require('node:assert/strict')
const {merge}=require('../web/core')
const task=(id,title)=>({id,title,updated:1,device:'test',done:false,deleted:false,due:0,note:''})
function launch(t){
  const read=file=>fs.readFileSync('web/'+file,'utf8')
  const dom=new JSDOM(read('index.html'),{url:'https://app.leetodo.local/',runScripts:'outside-only'})
  const w=dom.window
  w.scrollTo=()=>{}
  t.after(()=>w.close())
  const $=id=>w.document.getElementById(id)
  w.HTMLDialogElement.prototype.showModal=function(){this.open=true}
  w.HTMLDialogElement.prototype.close=function(){this.open=false}
  const phone={
    rows:[task('a','Alpha'),task('b','Beta')],
    snapshot(){return JSON.stringify(this.rows)},
    exchange(json){this.rows=merge(this.rows,JSON.parse(json));return '[]'},
    sortTasks(mode,order){this.mode=mode;this.order=JSON.parse(order)},
    send(json){this.sent=JSON.parse(json)}
  }
  w.Lee=phone
  w.eval(read('core.js')+'\n'+read('app.js'))
  return {w,$,phone,local:()=>JSON.parse(w.localStorage.tasks)}
}
test('widget edits reach a running page without cloud, including on focus and before upload',t=>{
  const {w,$,phone,local}=launch(t)
  assert.equal($('rows').children.length,2)
  phone.rows.push(task('c','From widget'))
  w.refreshNative()
  assert.equal(local().length,3)
  assert.match($('rows').textContent,/From widget/)
  phone.rows[0]={...phone.rows[0],updated:3,done:true}
  w.dispatchEvent(new w.Event('focus'))
  assert.match($('done').textContent,/Alpha/)
  phone.rows.push(task('d','Offline'))
  w.localStorage.pair='test'
  w.sync()
  assert.equal(phone.sent.tasks.length,4)
  w.reply([task('a','Alpha')])
  assert.equal(local().find(x=>x.id==='a').done,true)
})
test('manual order, selection, delete cancellation, completed tasks and search scope',t=>{
  const {w,$,phone,local}=launch(t)
  $('manage').click()
  $('rows').querySelector('.grip').dispatchEvent(new w.KeyboardEvent('keydown',{key:'ArrowDown'}))
  assert.equal(phone.mode,'manual')
  assert.deepEqual(phone.order,['b','a'])
  $('search').value='Alpha'
  $('search').dispatchEvent(new w.Event('input'))
  $('selectAll').click()
  w.confirm=()=>false
  $('deleteMany').click()
  assert.ok(local().every(x=>!x.deleted))
  w.confirm=()=>true
  $('deleteMany').click()
  assert.equal(phone.rows.find(x=>x.id==='a').deleted,true)
  assert.equal(phone.rows.find(x=>x.id==='b').deleted,false)
  $('search').value=''
  $('manage').click()
  $('selectAll').click()
  $('completeMany').click()
  assert.equal(phone.rows.find(x=>x.id==='b').done,true)
})
test('cloud settings are outside the three main tabs',t=>{
  const {w,$}=launch(t)
  assert.equal(w.document.querySelectorAll('nav button').length,3)
  $('more').click()
  assert.equal($('options').open,true)
  $('cloud').click()
  assert.equal($('settings').open,true)
})
test('widget opens the requested column and search/selection stay scoped',t=>{
  const {w,$,phone}=launch(t)
  phone.rows.push({...task('c','Deadline'),due:Date.now()})
  w.refreshNative()
  assert.equal($('rows').children.length,2)
  phone.takePage=()=>1
  w.refreshNative()
  assert.equal($('rows').children.length,1)
  assert.match($('rows').textContent,/Deadline/)
  $('manage').click();$('selectAll').click();$('completeMany').click()
  assert.deepEqual(phone.rows.map(t=>t.done),[false,false,true])
  phone.takePage=()=>0;w.refreshNative()
  assert.equal($('done').children.length,0)
})
