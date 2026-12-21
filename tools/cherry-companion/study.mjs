// Design proof only. Regenerate with node study.mjs in this directory, then render the SVG with Inkscape.
import {execFileSync} from 'node:child_process'
import {writeFileSync} from 'node:fs'
const parts=[['small',52,32,47,48],['main',2,28,70,69],['stem',31,3,51,44],['leaf',12,1,48,23],['bloom',48,2,29,25]]
const layers=parts.map(([name,x,y,w,h])=>'<image x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" xlink:href="data:image/png;base64,'+execFileSync("convert",["../../app/src/main/res/drawable-nodpi/living_cherry_"+name+".webp","png:-"]).toString("base64")+'"/>').join('')
const stop=(o,c,a=1)=>'<stop offset="'+o+'" stop-color="'+c+'" stop-opacity="'+a+'"/>'
const radial=(id,c,a)=>'<radialGradient id="'+id+'">'+stop('0%',c,a)+stop('100%',c,0)+'</radialGradient>'
const circle=(x,y,r,c)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+c+'"/>'
const line=(p,c,w,o=1)=>'<path d="'+p+'" fill="none" stroke="'+c+'" stroke-opacity="'+o+'" stroke-linecap="round" stroke-width="'+w+'"/>'
function face(m){
let result=''
const gaze=m==='typing'?2:m==='wait'?-1.5:0
for(const [x,d] of [[24.5,-1],[48,1]]){
const y=61.3+gaze
result+=circle(x,y,10,'url(#shine)')
if(m==='done')result+=line('M'+(x-4)+' 62 q4 -6 8 0','#9cffdd',2.6)
else if(m==='sleep') result+=line('M'+(x-4)+' 62 q4 3 8 0','#ffcbda',2)
else {
const p='M'+x+' '+(y-2.75)+' v5.5'
result+=line(p,'#37c4ff',8.4,.24)+line(p,'url(#lit)',5.9)+line(p,'white',3.4,.55)+circle(x-.9,y-3.25,1.22,'white')
}
result+='<ellipse cx="'+(x+d*3.3)+'" cy="68.4" rx="6" ry="2.8" fill="url(#cheek)"/>'
}
const path=m==='wait'?'M34 68.4 q2.25 .2 4.5 0':m==='sleep'?'M33 68.4 q3.25 -2 6.5 0':'M31.5 67.2 q4.75 6.3 9.5 0'
result+=line(path,'#ff5eaa',4,.17)+line(path,'#ffd7ed',2.2)
return result
}
const pose=(x,y,w,m)=>'<g transform="translate('+x+' '+y+') scale('+w/100+')"><use xlink:href="#model"/>'+face(m)+'</g>'
const styles=radial("shine","#55baff",.35)+radial('cheek','#ff477e',.55)+radial('halo','#ff3a78',.19)+radial('shadow','#5b0e37',.25)+'<linearGradient id="lit" x1="0%" y1="0%" x2="0%" y2="100%" gradientUnits="userSpaceOnUse" gradientTransform="scale(1 .075) translate(0 756)">'+stop(0,'#faffff')+stop(1,'#70e1ff')+'</linearGradient>'
const sheet='<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="960" height="520" viewBox="0 0 960 520"><defs>'+styles+'<g id="model">'+circle(49,56,47,'url(#halo)')+'<ellipse cx="41" cy="95.8" rx="30" ry="3.4" fill="url(#shadow)"/>'+layers+'</g></defs><rect width="480" height="520" fill="#fff7fa"/><rect x="480" width="480" height="520" fill="#160e1d"/>'+pose(52,24,380,'idle')+pose(530,24,380,'done')+pose(42,412,85,'typing')+pose(160,412,85,'wait')+pose(282,412,85,'sleep')+pose(400,432,44,'idle')+pose(512,410,85,'idle')+pose(630,410,85,'typing')+pose(752,410,85,'done')+pose(880,432,44,'idle')+'</svg>'
writeFileSync('/tmp/living-cherry-study.svg',sheet)
