// Render the same Canvas commands on a workstation for offline QA and video delivery.
const {createCanvas,Image}=require('@napi-rs/canvas')
const fs=require('fs'),path=require('path'),vm=require('vm')
const dest=process.argv[2], clip=process.argv.includes('--video')
const stage=createCanvas(1008,960)
const button=()=>({setAttribute(){},children:[],append(el){this.children.push(el)}})
const dom={canvas:stage,'#state':button(),nav:button(),'#play':button()}
const document={querySelector:s=>dom[s],createElement:s=>s==='canvas'?createCanvas(1,1):button(),addEventListener(){}}
const env={Image,document,matchMedia:()=>({matches:true,addEventListener(){}}),cancelAnimationFrame(){},requestAnimationFrame(){},console}
const script=fs.readFileSync(path.join(dest,'LivingCherry.html'),'utf8').split('<script>')[1].split('</script>')[0]
vm.createContext(env)
vm.runInContext(script+';this.loaded=ready;',env)
env.loaded.then(()=>{
  const save=name=>fs.writeFileSync(path.join(dest,name+'.png'),stage.toBuffer('image/png'))
  if(clip){
    for(let i=0;i<384;i++){
      env.draw(i/30)
      const pixels=stage.data()
      for(let j=0;j<pixels.length;)j+=fs.writeSync(1,pixels,j,pixels.length-j)
    }
    return
  }
  for(let t of [0,3,5,8,10,11]){env.draw(t);save('t'+t)}
  for(const [i,b] of dom.nav.children.entries()){
    b.onclick()
    if(dom['#state'].textContent!==vm.runInContext('captions['+(i||1)+']',env))throw Error('state '+i)
  }
  dom['#play'].onclick()
  stage.onclick()
  if(dom['#state'].textContent!=='မင်္ဂလာပါ')throw Error('Tap')
  stage.width=stage.height=160
  vm.runInContext('choice=0;changed=-5;tapped=-5',env)
  env.draw(0,true)
  fs.writeFileSync(path.join(dest,'home.webp'),stage.toBuffer('image/webp',93))
})
