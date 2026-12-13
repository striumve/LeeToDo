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
function ordered(items) {
  return items.filter(t=>!t.deleted).sort((a,b)=>
    (a.due || Infinity)-(b.due || Infinity) || b.updated-a.updated)
}
// Minute deadlines always have zero seconds. The final millisecond marks a whole day
// while keeping the existing server's numeric due field and chronological order.
function dateOnly(due) { return due % 60000 === 59999 }
function deadline(date,time='') {
  if(!date)return 0
  return new Date(date+'T'+(time||'23:59:59.999')).getTime()
}
if(typeof module!=='undefined') module.exports={merge,elapsed,ordered,dateOnly,deadline}
