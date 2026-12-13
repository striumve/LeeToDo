const test=require('node:test')
const assert=require('node:assert/strict')
const fs=require('node:fs'), path=require('node:path'),https=require('node:https')
const {spawn}=require('node:child_process')
const {randomUUID}=require('node:crypto')
const {setTimeout:wait}=require('node:timers/promises')
test('isolated TLS server: auth, offline merge, deletion and restart',async()=>{
  fs.mkdirSync('.build',{recursive:true})
  const dir=fs.mkdtempSync('.build/test-')
  for(const file of ['LeeSync.dll','LeeSync.deps.json','LeeSync.runtimeconfig.json'])
    fs.copyFileSync('server/bin/Debug/net10.0/'+file,path.join(dir,file))
  const port=30000+Math.floor(Math.random()*20000)
  let proc
  async function start(){
    proc=spawn('dotnet',['LeeSync.dll'],{cwd:dir,env:{...process.env,LEE_LOCAL:'1',LEE_HOST:'127.0.0.1',LEE_PORT:String(port)},windowsHide:true})
    for(let i=0;i<120;i++){
      if(fs.existsSync(dir+'/data/pair.txt'))return
      await wait(100)
    }
    throw Error('startup failed')
  }
  async function stop(){
    if(proc.exitCode!==null)return
    await new Promise(resolve=>{proc.once('exit',resolve);proc.kill()})
  }
  try{
    await start()
    const [url,pin,token]=fs.readFileSync(dir+'/data/pair.txt','utf8').trim().split('|')
    function send(tasks,key=token){
      return new Promise((resolve,reject)=>{
        const req=https.request(url+'/sync',{method:'POST',agent:false,rejectUnauthorized:false,
          headers:{Authorization:'Bearer '+key,'Content-Type':'application/json'}},res=>{
          assert.equal(res.socket.getPeerCertificate().fingerprint256.replaceAll(':',''),pin)
          let raw=''
          res.on('data',x=>raw+=x)
          res.on('end',()=>resolve(res.statusCode===200?JSON.parse(raw):res.statusCode))
        })
        req.on('error',reject);req.end(JSON.stringify(tasks))
      })
    }
    assert.equal(await send([],'wrong'),401)
    const a={id:randomUUID(),title:'数学',note:'',due:0,done:false,deleted:false,updated:1,device:'a'}
    const b={...a,id:randomUUID(),title:'英语',device:'b',due:require('../web/core').deadline('2026-12-27')}
    assert.deepEqual(await send([a]),[a])
    assert.equal((await send([b])).length,2)
    await send([{...a,updated:2,deleted:true}])
    await stop()
    fs.unlinkSync(dir+'/data/pair.txt')
    await start()
    const restored=await send([a])
    assert.equal(restored.find(t=>t.id===a.id).deleted,true)
    assert.deepEqual(restored.find(t=>t.id===b.id),b)
  }finally{await stop()}
})
