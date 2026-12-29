// Static field of lights behind the transport.
function paint(){
 const c=document.querySelector('canvas'),x=c.getContext('2d'),w=innerWidth,h=c.clientHeight,d=Math.min(devicePixelRatio,3)
 c.width=w*d;c.height=h*d;x.scale(d,d)
 let s=111,r=()=>((s=Math.imul(s,1664525)+1013904223>>>0)/4294967296)
 const horizon=h*.31
 let g=x.createLinearGradient(0,0,0,h)
 const fade={dark:['#041636','#020916','#03060c'],gray:['#244575','#434d5e','#464d59'],light:['#2661aa','#e1efff','#ffffff']}
 ;['#041331','#09398a','#168aff','#063584',...fade[theme]].forEach((col,i)=>g.addColorStop([0,.2,.31,.4,.57,.79,1][i],col))
 x.fillStyle=g;x.fillRect(0,0,w,h)
 function glow(a,b,size,color,alpha,sy=1,edge=.04){
  x.save();x.translate(a,b);x.scale(1,sy)
  const l=x.createRadialGradient(0,0,0,0,0,size)
  l.addColorStop(0,color);l.addColorStop(edge,color);l.addColorStop(1,color+'00')
  x.globalAlpha=alpha;x.fillStyle=l;x.fillRect(-size,-size,2*size,2*size);x.restore()
 }
 x.globalCompositeOperation='lighter'
 for(let i=0;i<64;i++)glow(r()*w,r()*h*.52,6+r()*52,'#398bff',r()*.19,1,r()*.8)
 for(let i=0;i<w*3;i++){
  const a=r()*w,b=horizon+(r()-.47)*Math.pow(r(),1.7)*h*.69,size=.5+r()**4*5
  glow(a,b,size,'#80cfff',r()*.67,1,.28)
 }
 glow(w/2,horizon,w*.75,'#68deff',.6,.09)
 glow(w/2,horizon,w*.74,'#b3ffff',.8,.008)
 for(let i=0;i<24;i++)glow(r()*w,horizon+r()*h*.23,r()*15+2,'#357fff',.25,1,.5)
 x.globalCompositeOperation='source-over'
 for(let y=0;y<h;y+=3){x.fillStyle='#00194210';x.fillRect(0,y,w,1)}
}
paint();window.addEventListener('resize',paint)
