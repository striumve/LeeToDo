// Convert the Android icon's solid square and polygon to a multi-size Windows icon.
const fs=require('node:fs')
const {deflateSync,crc32}=require('node:zlib')
const xml=fs.readFileSync(__dirname+'/../android/res/drawable/icon.xml','utf8')
const [bg,fg]=[...xml.matchAll(/fillColor="#(\w{6})"/g)].map(m=>Buffer.from(m[1],'hex'))
const points=[...xml.matchAll(/pathData="([^"]+)"/g)][1][1].match(/\d+,\d+/g).map(p=>p.split(',').map(Number))
function inside(x,y){
  let fill=false
  for(let i=0;i<points.length;i++){
    const [a,b]=points[i],[c,d]=points[(i+1)%points.length]
    if((y<b)!==(y<d)&&x<(c-a)*(y-b)/(d-b)+a)fill=!fill
  }
  return fill
}
function int(n){const v=Buffer.alloc(4);v.writeUInt32BE(n);return v}
function chunk(name,bytes){
  const data=Buffer.concat([Buffer.from(name),bytes])
  return Buffer.concat([int(bytes.length),data,int(crc32(data))])
}
function png(size){
  const raw=Buffer.alloc(size*(size*4+1))
  let n=0
  for(let y=0;y<size;y++){
    n++
    for(let x=0;x<size;x++){
      let w=0
      for(let j=0;j<4;j++)for(let i=0;i<4;i++)
        if(inside((x+(i+.5)/4)*96/size,(y+(j+.5)/4)*96/size))w+=1/16
      for(let c=0;c<3;c++)raw[n++]=Math.round(w*fg[c]+(1-w)*bg[c])
      raw[n++]=255
    }
  }
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([int(size),int(size),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))])
}
const sizes=[16,20,24,32,40,48,64,128,256]
const dir=Buffer.alloc(6+16*sizes.length)
dir[2]=1;dir[4]=sizes.length
let offset=dir.length
const icons=sizes.map((size,i)=>{
  const image=png(size),pos=6+i*16
  dir[pos]=dir[pos+1]=size%256
  dir[pos+4]=1;dir[pos+6]=32
  dir.writeUInt32LE(image.length,pos+8);dir.writeUInt32LE(offset,pos+12)
  offset+=image.length
  return image
})
fs.writeFileSync(__dirname+'/LeeToDo.ico',Buffer.concat([dir,...icons]))
