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
if(typeof module!=='undefined') module.exports={merge,elapsed,ordered}
