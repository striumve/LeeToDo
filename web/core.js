function merge(left,right) {
  const map = new Map(left.map(t=>[t.id,t]))
  for (const item of right) {
    const old=map.get(item.id)
    if (!old || item.updated>old.updated || (item.updated===old.updated && item.device>old.device))
      map.set(item.id,item)
  }
  return [...map.values()]
}
function elapsed(timer,now) {
  return timer.spent+(timer.start ? Math.max(0,now-timer.start) : 0)
}
function ordered(items,mode='due',order=[]) {
  const ranks=new Map(order.map((id,i)=>[id,i]))
  return items.filter(t=>!t.deleted).sort((a,b)=>{
    let diff=0
    if(mode==='manual')diff=(ranks.get(a.id)??-1)-(ranks.get(b.id)??-1)
    if(mode==='title')diff=a.title.localeCompare(b.title,'zh-CN')
    if(mode==='due')diff=(a.due || Infinity)-(b.due || Infinity)
    return diff||b.updated-a.updated
  })
}
function moveInOrder(items,id,other,group=items){
  const ids=items.map(t=>t.id)
  const moving=group.map(t=>t.id)
  const slots=new Set(moving)
  const a=moving.indexOf(id),b=moving.indexOf(other)
  if(a<0||b<0)return ids
  moving.splice(b,0,moving.splice(a,1)[0])
  let i=0
  return ids.map(key=>slots.has(key)?moving[i++]:key)
}
function batchUpdate(tasks,selected,remove,device,now){
  return tasks.map(t=>{
    if(t.deleted||!selected.has(t.id)||(!remove&&t.done))return t
    const patch=remove?{deleted:true,title:'',note:'',due:0}:{done:true}
    return {...t,...patch,updated:Math.max(now,t.updated+1),device}
  })
}
// Minute deadlines always have zero seconds. The final millisecond marks a whole day
// while keeping the existing server's numeric due field and chronological order.
function dateOnly(due) { return due % 60000 === 59999 }
function deadline(date,time='') {
  if(!date)return 0
  return new Date(date+'T'+(time||'23:59:59.999')).getTime()
}
if(typeof module!=='undefined') module.exports={merge,elapsed,ordered,dateOnly,deadline,moveInOrder,batchUpdate}
