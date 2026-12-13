const test=require('node:test')
const assert=require('node:assert/strict')
const {merge,elapsed,ordered,dateOnly,deadline}=require('../web/core')
test('drag inserts across multiple rows without shifting hidden tasks',()=>{
  const {moveInOrder}=require('../web/core')
  const items=['a','hidden','b','c'].map(id=>({id}))
  const group=items.filter(x=>x.id!=='hidden')
  assert.deepEqual(moveInOrder(items,'a','c',group),['b','hidden','c','a'])
  assert.deepEqual(moveInOrder(items,'c','a',group),['c','hidden','a','b'])
  assert.deepEqual(ordered(items,'manual',['b','c','a']).map(t=>t.id),['hidden','b','c','a'])
})
test('date-only deadlines stay valid through the final minute, including leap days',()=>{
  for(const [date,next] of [['2026-12-31','2027-01-01'],['2028-02-29','2028-03-01']]){
    const end=deadline(date)
    assert.equal(dateOnly(end),true)
    assert.equal(end+1,deadline(next,'00:00'))
    assert.equal(end-deadline(date,'23:59'),59999)
    assert.equal(dateOnly(deadline(date,'00:00')),false)
    assert.equal(dateOnly(deadline(date,'23:59')),false)
  }
  assert.equal(deadline(''),0)
  assert.equal(dateOnly(0),false)
})
test('widget completion survives an offline sync and keeps the deadline',()=>{
  const task={id:1,title:'报告',due:deadline('2026-12-27'),updated:1,device:'a',done:false}
  const done={...task,device:'widget',updated:2,done:true}
  const added={...task,id:2,due:0}
  assert.deepEqual(merge([done,added],[task]),[done,added])
  assert.deepEqual(merge([task],[done,added]),[done,added])
})
test('deletions win over old offline updates and ties converge',()=>{
  const a={id:1,device:'a',updated:1}
  const b={...a,device:'b',deleted:true}
  assert.deepEqual(merge([a],[b]),merge([b],[a]))
  assert.deepEqual(ordered(merge([a],[b])),[])
  assert.deepEqual(merge([b],[{...a,updated:2}]),[{...a,updated:2}])
})
test('deadlines come first',()=>{
  assert.deepEqual(ordered([{due:0},{due:3},{due:1}]).map(t=>t.due),[1,3,0])
})
test('running, paused, resumed',()=>{
  assert.equal(elapsed({spent:0,start:1},2001),2000)
  assert.equal(elapsed({spent:2000,start:0},5000),2000)
  assert.equal(elapsed({spent:2000,start:5000},6000),3000)
})
