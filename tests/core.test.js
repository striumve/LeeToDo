const test=require('node:test')
const assert=require('node:assert/strict')
const {merge,elapsed,ordered}=require('../web/core')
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
