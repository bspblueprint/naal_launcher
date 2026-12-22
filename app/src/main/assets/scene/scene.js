/* Naal: the street picture, drawn in code.
   This is the art from the approved Naal design page. The app opens it for a moment in a hidden
   web view, keeps the finished picture as an image, and closes it again. Nothing here uses the internet.
   Which month, festival or muhurtham day it is comes from the app (TamilCalendar.kt), through SPEC. */
(()=>{
const DAY=864e5;
let SPEC={m:0,d:1,fest:'',muh:false};
const tam=()=>SPEC,fest=()=>SPEC.fest,muh=()=>SPEC.muh;
/* ---- what makes each day different ---- */
const rng=s=>()=>{s=s+0x6D2B79F5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
/* one unbroken line around every dot, a new pattern for each date */
function kolam(seed){const n=8,C=5,Q=n,r=rng(seed*7919),X=2*7,Y=2*8;const trace=m=>{const p=[];let x=1,y=0,a=1,b=1;do{p.push([x,y]);x+=a;y+=b;if(x===0||x===X)a=-a;else if(y===0||y===Y)b=-b;else{const t=m[x+','+y];if(t==='v')a=-a;if(t==='h')b=-b}}while(!(x===1&&y===0)&&p.length<=X*Y);return p};
 let p;for(let k=0;k<3000;k++){const m={},den=.14+.2*r();for(let y=1;y<Y;y++)for(let x=1;x<=X/2;x++)if((x+y)%2&&r()<den){const t=(x%2===0)===(r()<.65)?'v':'h';m[x+','+y]=t;m[X-x+','+y]=t}p=trace(m);if(p.length===X*Y)break;p=null}
 p=p||trace({});const s=160/Y,o=(160-X*s)/2,q=i=>{const a=p[i%p.length],b=p[(i+1)%p.length];return`${((a[0]+b[0])/2*s+o).toFixed(1)} ${((a[1]+b[1])/2*s).toFixed(1)}`};let d='M'+q(p.length-1);p.forEach((a,i)=>d+=`Q${(a[0]*s+o).toFixed(1)} ${(a[1]*s).toFixed(1)} ${q(i)}`);let c='';for(let y=0;y<8;y++)for(let x=0;x<7;x++)c+=`<circle cx="${(2*x+1)*s+o}" cy="${(2*y+1)*s}" r="1.900"/>`;return`<path d="${d}"/>${c}`}
const phase=t=>(((t+18*36e5-Date.UTC(2000,0,6,18,14))/864e5/29.530588)%1+1)%1; /* 0 new, .5 full */
const wet=t=>{const m=tam(t).m,v=rng(Math.round(t/DAY)*31)();return fest(t)?false:m===6?v<.75:m===5?v<.3:m===7?v<.2:false};
const HX=c=>[1,3,5].map(i=>parseInt(c.slice(i,i+2),16));
/* how the light falls at each time: what it does to every colour (multiply), the haze it adds, how much */
const GRADE=[[[.56,.55,.88],'#5a4f96',.16],[[1.02,.97,.9],'#ffe3b8',.07],[[1.05,1.03,.98],'#ffffff',.02],[[1.06,.9,.72],'#ff9a48',.08],[[.82,.6,.63],'#4a1f58',.14],[[.3,.38,.66],'#12205a',.2]];
let gz=0,GM=GRADE[0],DEF={},LR=1; /* the hour, its light, the gradients in use, which way a figure faces */
const hx=v=>'#'+v.map(n=>Math.max(0,Math.min(255,Math.round(n))).toString(16).padStart(2,'0')).join('');
const mix=(a,b,k)=>{const p=HX(a),q=HX(b);return hx(p.map((v,i)=>v+(q[i]-v)*k))};
const dk=(c,k=.3)=>mix(c,'#2a1030',k),lt=(c,k=.25)=>mix(c,'#fff1c9',k);
const T=c=>{const h=HX(GM[1]);return hx(HX(c).map((v,i)=>v*GM[0][i]*(1-GM[2])+h[i]*GM[2]))};
/* colours: '#..' is lit by the hour, '!#..' shines by itself */
const col=c=>c[0]==='#'?T(c):c[0]==='!'?c.slice(1):c;
const n1=v=>+v.toFixed(1);
const Pa=(d,c,x='')=>`<path d="${d}" fill="${col(c)}"${x}/>`;
const Ln=(d,c,w,x='')=>`<path d="${d}" fill="none" stroke="${col(c)}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"${x}/>`;
const Ci=(x,y,r,c,e='')=>`<circle cx="${n1(x)}" cy="${n1(y)}" r="${n1(r)}" fill="${col(c)}"${e}/>`;
const El=(x,y,a,b,c,e='')=>`<ellipse cx="${n1(x)}" cy="${n1(y)}" rx="${n1(a)}" ry="${n1(b)}" fill="${col(c)}"${e}/>`;
const Re=(x,y,w,h,c,e='')=>`<rect x="${n1(x)}" y="${n1(y)}" width="${n1(w)}" height="${n1(h)}" fill="${col(c)}"${e}/>`;
const op=v=>` opacity="${v}"`;
const At=(x,y,s,f,b,rot=0)=>`<g transform="translate(${n1(x)} ${n1(y)})${rot?` rotate(${n1(rot)})`:''} scale(${(s*f).toFixed(3)} ${s.toFixed(3)})">${b}</g>`;
/* two- or three-colour gradient: v down, h across, r from the middle */
function G(dir,...cs){const k=dir+cs.map(col).join('');if(!DEF[k]){const id='g'+Object.keys(DEF).length,st=cs.map((c,i)=>`<stop offset="${n1(i/(cs.length-1)*100)}%" stop-color="${col(c)}"/>`).join('');DEF[k]=[id,dir==='r'?`<radialGradient id="${id}">${st}</radialGradient>`:`<linearGradient id="${id}" x1="0" y1="0" x2="${dir==='v'?0:1}" y2="${dir==='h'?0:1}">${st}</linearGradient>`]}return`url(#${DEF[k][0]})`}
/* a soft light or shadow that fades to nothing */
function Fade(c,a=1,mid=.35){const k='f'+c+a+mid;if(!DEF[k]){const id='g'+Object.keys(DEF).length;DEF[k]=[id,`<radialGradient id="${id}"><stop offset="0" stop-color="${c}" stop-opacity="${a}"/><stop offset=".4" stop-color="${c}" stop-opacity="${n1(a*mid*10)/10}"/><stop offset="1" stop-color="${c}" stop-opacity="0"/></radialGradient>`]}return`url(#${DEF[k][0]})`}
function Down(c,a,b){const k='d'+c+a+'_'+b;if(!DEF[k]){const id='g'+Object.keys(DEF).length;DEF[k]=[id,`<linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${c}" stop-opacity="${a}"/><stop offset="1" stop-color="${c}" stop-opacity="${b}"/></linearGradient>`]}return`url(#${DEF[k][0]})`}
/* cloth or a body lit from the right of the picture (from above at noon) */
const Sh=(c,k=.3)=>gz===2?G('v',lt(c,.16),dk(c,k*.7)):LR>0?G('h',dk(c,k),c,lt(c,.18)):G('h',lt(c,.18),c,dk(c,k));
/* draw something in lamp light */
const warm=(k,fn)=>{const o=GM;GM=[GM[0].map((v,i)=>v+([1.08,.86,.6][i]-v)*k),GM[1],GM[2]*(1-k)];const s=fn();GM=o;return s};
const glow=(x,y,r,a=.9,c='#ffb347')=>`<circle cx="${n1(x)}" cy="${n1(y)}" r="${r}" fill="${Fade(c,a,.38)}" style="mix-blend-mode:screen"/>`;
const reps=(n,f)=>Array.from({length:n},(_,i)=>f(i)).join('');

/* ---- clay lamp, garlands, leaves ---- */
function agal(x,y,on,s=1){let o=Pa('M-12 -5Q-10 5 0 6Q10 5 13 -6Q6 -3 0 -3Q-6 -3 -12 -5Z',on?'!#b5562c':'#a4532e')+El(0,-5,12,3,on?'!#7a3216':'#6e3018')+(on?El(0,-5,9,2,'!#f0a63a'):'');
 if(on)o+=Pa('M9 -7Q3 -14 10 -27Q17 -14 9 -7Z','!#ff9d1f')+Pa('M9.5 -8Q6.5 -13 10 -21Q13.5 -13 9.5 -8Z','!#fff0b0');
 return(on?glow(x+8*s,y-15*s,48*s,.95)+El(x,y+7*s,34*s,7*s,Fade('#ffb347',.7),''):'')+At(x,y,s,1,o)}
/* a string of marigolds hanging between two points */
function garland(x0,y0,x1,y1,sag,n,c=['#f28c13','#ffd23f'],r=5){return reps(n+1,i=>{const u=i/n,x=x0+(x1-x0)*u,y=y0+(y1-y0)*u+Math.sin(u*Math.PI)*sag;return Ci(x,y,r,dk(c[i%c.length],.2))+Ci(x+.8,y-.8,r*.72,c[i%c.length])})}
/* mango leaves over a doorway */
const thoranam=(x0,x1,y,s=1)=>Ln(`M${x0} ${y}H${x1}`,'#6b4a22',2)+reps(Math.floor((x1-x0)/(9*s)),i=>{const x=x0+(5+i*9)*s,l=(i%2?22:17)*s;return Pa(`M${n1(x)} ${y}q${n1(-6*s)} ${n1(l*.45)} 0 ${n1(l)}q${n1(6*s)} ${n1(-l*.55)} 0 ${n1(-l)}Z`,i%2?'#3c8a2e':'#63ad3f')});
const jasmine=(x,y,rx,ry,a0,a1,n,r=2.1)=>reps(n,i=>{const a=a0+(a1-a0)*i/(n-1);return Ci(x+Math.cos(a)*rx,y+Math.sin(a)*ry,r,i%4===3?'#f08a3c':'#fffdf2')});

/* ---- trees ---- */
/* a clump of leaves with a scalloped edge */
function clump(cx,cy,rx,ry,r){const n=11;let d='';for(let i=0;i<=n;i++){const a=i/n*6.283,k=.86+.2*r(),x=cx+Math.cos(a)*rx*k,y=cy+Math.sin(a)*ry*k;d+=i?`A${n1(rx*.36)} ${n1(ry*.4)} 0 0 1 ${n1(x)} ${n1(y)}`:`M${n1(x)} ${n1(y)}`}return d+'Z'}
const leafs=(cx,cy,rx,ry,n,l,r)=>{let d='';for(let i=0;i<n;i++){const a=r()*6.283,q=Math.sqrt(r()),x=cx+Math.cos(a)*rx*q,y=cy+Math.sin(a)*ry*q,b=.4+r()*2.2,u=Math.cos(b)*l,v=Math.sin(b)*l;d+=`M${n1(x)} ${n1(y)}q${n1(u*.5-v*.3)} ${n1(v*.5+u*.3)} ${n1(u)} ${n1(v)}q${n1(-u*.5+v*.3)} ${n1(-v*.5-u*.3)} ${n1(-u)} ${n1(-v)}Z`}return d};
/* a spreading tree at the right of the street; its branches frame the picture */
function bigTree(kind,r){const g={neem:['#2f5a2c','#4b8038','#7fae4a'],mango:['#1f4a2a','#316b34','#5c9440'],other:['#264f2c','#3c7434','#6fa045']}[kind];
 let s=Pa('M880 446C892 420 896 360 890 300C888 262 872 232 846 204L858 198C880 216 894 232 902 252C906 226 920 200 946 182L956 192C934 212 924 238 924 280C922 350 930 412 950 446Q916 456 880 446Z',G('h','#4a3020','#8a6240'))+Ln('M900 430C908 380 906 330 904 290M916 436C914 390 914 350 914 310M892 436C898 410 900 390 900 370','#3b2418',2,op(.6));
 const c=[[966,150,76,50],[868,152,62,38],[916,104,82,52],[990,70,66,58],[846,104,50,32],[892,52,74,44],[950,18,86,50],[866,6,52,32]];
 c.forEach(([x,y,a,b])=>s+=Pa(clump(x,y+10,a,b,r),g[0]));
 c.forEach(([x,y,a,b])=>s+=Pa(clump(x-3,y-2,a*.84,b*.78,r),g[1]));
 c.forEach(([x,y,a,b])=>s+=Pa(clump(x+(gz===3||gz===1?-14:4),y-12,a*.52,b*.42,r),g[2],op(.75))+Pa(leafs(x,y+4,a*1.05,b*1.1,26,11,r),g[2],op(.9))+Pa(leafs(x,y+12,a,b,18,11,r),g[0],op(.8)));
 if(kind==='neem')s+=c.map(([x,y,a,b])=>reps(16,()=>{const q=r()*6.28,u=Math.sqrt(r());return Ci(x+Math.cos(q)*a*u,y+Math.sin(q)*b*u,1.9,'#fffbe8')})).join('');
 if(kind==='mango')s+=[[822,150],[836,182],[866,192],[884,164],[908,146],[934,188],[966,196],[848,126],[958,120],[900,100]].map(([x,y],i)=>Ln(`M${x} ${y-14}V${y}`,'#5a7a30',1.5)+Pa(`M${x} ${y-3}C${x+11} ${y-4} ${x+11} ${y+16} ${x+1} ${y+19}C${x-9} ${y+16} ${x-9} ${y-2} ${x} ${y-3}Z`,G('d',i%3?'#ffc93a':'#a9c94a',i%3?'#ef7f1c':'#6f9a30'))).join('');
 return s}
/* a coconut palm with feathered leaves */
function coco(x,y,h,lean,s,r,c=['#2c5f33','#5c9440']){const tx=x+lean,ty=y-h;let o=Pa(`M${x-7*s} ${y}Q${n1(x+lean*.1-4*s)} ${n1(y-h*.5)} ${n1(tx-3*s)} ${ty}L${n1(tx+3*s)} ${ty}Q${n1(x+lean*.1+5*s)} ${n1(y-h*.5)} ${x+7*s} ${y}Z`,G('h','#54402f','#a88a66'))+Ln(reps(Math.floor(h/(13*s)),i=>{const u=(i+1)/(h/(13*s)),w=(6-3*u)*s,q=x+lean*u*u*.9+lean*.1*u;return`M${n1(q-w)} ${n1(y-h*u)}q${n1(w)} ${n1(3*s)} ${n1(2*w)} 0`}),'#4a3626',1.2*s,op(.7));
 const fr=[-2.95,-2.55,-2.15,-1.75,-1.3,-.9,-.5,-.15,.2,2.95,3.3];
 fr.forEach((a,i)=>{const L=(64+r()*16)*s,ex=tx+Math.cos(a)*L*1.05,ey=ty+Math.sin(a)*L*.55+L*.38,mx=tx+Math.cos(a)*L*.55,my=ty+Math.sin(a)*L*.75-L*.12;let d='';for(let k=1;k<=15;k++){const u=k/15,v=1-u,px=v*v*tx+2*u*v*mx+u*u*ex,py=v*v*ty+2*u*v*my+u*u*ey,w=Math.sin(Math.PI*Math.min(1,u*.86+.12))*23*s,sg=Math.cos(a)>=0?1:-1;d+=`M${n1(px)} ${n1(py)}l${n1(sg*w*.35-w*.18)} ${n1(w)}M${n1(px)} ${n1(py)}l${n1(sg*w*.7)} ${n1(-w*.12+w*.5*u)}`}
  o+=Ln(d,c[i%3===0?1:0],2.3*s)+Ln(`M${tx} ${ty}Q${n1(mx)} ${n1(my)} ${n1(ex)} ${n1(ey)}`,i%3===0?'#8db35a':'#4a7c3c',1.8*s)});
 return o+[[-6,7],[4,9],[-1,12],[9,5]].map(([a,b])=>Ci(tx+a*s,ty+b*s,5.5*s,G('r','#b0a23c','#6b6a20'))).join('')}
/* a palmyra: straight black trunk, round head of stiff fans */
function palmyra(x,y,h,s,r,fruit){const ty=y-h;let o=Pa(`M${x-7*s} ${y}L${n1(x-4*s)} ${ty}H${n1(x+4*s)}L${x+7*s} ${y}Z`,G('h','#2f2622','#7a6656'));
 for(let i=0;i<15;i++){const a=-Math.PI*1.12+i/14*Math.PI*1.24*1.0,R=(30+r()*8)*s,fx=x+Math.cos(a)*R*.7,fy=ty+Math.sin(a)*R*.7;let d='';for(let k=-4;k<=4;k++){const b=a+k*.2;d+=`M${n1(fx)} ${n1(fy)}L${n1(fx+Math.cos(b)*R*.72)} ${n1(fy+Math.sin(b)*R*.72)}`}o+=Ln(`M${x} ${ty}L${n1(fx)} ${n1(fy)}`,'#5a6a34',2*s)+Ln(d,i%2?'#3a6a38':'#5f8f45',3.2*s)}
 if(fruit)o+=[[-9,6],[0,10],[9,6],[-4,14],[6,14]].map(([a,b])=>Ci(x+a*s,ty+b*s,6*s,G('r','#7a4a5c','#2e1a2a'))).join('');return o}
/* a banana plant tied up for a wedding or a festival */
function banana(x,y,h,f=1){let s=Pa(`M${x-7} ${y}L${x-4} ${y-h}H${x+4}L${x+7} ${y}Z`,G('h','#6f8f3c','#c3d67c'));
 [[-1,.98,66],[1,.95,70],[-1,.8,54],[1,.78,58],[.3,1.02,34]].forEach(([d,k,L],i)=>{const y0=y-h*k+6,ex=x+d*L,ey=y0+L*.32-(i===4?70:0),mx=x+d*L*.55,my=y0-L*.62-(i===4?20:0);s+=Pa(`M${x} ${n1(y0)}Q${n1(mx-9)} ${n1(my-8)} ${n1(ex)} ${n1(ey)}Q${n1(mx+4)} ${n1(my+26)} ${x} ${n1(y0)}Z`,G(d<0?'h':'d',i%2?'#4c9a3c':'#7dbb4c','#2f7434'))+Ln(`M${x} ${n1(y0)}Q${n1(mx)} ${n1(my+8)} ${n1(ex)} ${n1(ey)}`,'#d4e89a',1.5)});
 return s+Ln(`M${x+3*f} ${y-h*.84}q${16*f} 4 ${15*f} 20`,'#7a9a40',3)+reps(3,i=>El(x+17*f,y-h*.84+16+i*7,8-i,4,'#a9c94a'))+Pa(`M${x+13*f} ${y-h*.84+36}q${5*f} 16 ${5*f} 18q${5*f} -6 ${3*f} -18Z`,'#8a2347')}
/* sugarcane */
function cane(x,y,l,h=190){const X=u=>x+l*u*u;return Ln(`M${x} ${y}Q${x} ${y-h*.5} ${x+l} ${y-h}`,'#4a1a3c',8)+Ln(`M${x+1.5} ${y}Q${x+1.5} ${y-h*.5} ${x+l+1.5} ${y-h}`,'#a04a78',3)+Ln(reps(8,i=>{const u=(i+.6)/8.5;return`M${n1(X(u)-4)} ${n1(y-h*u)}h8`}),'#e8cfa0',1.7)+[[-46,-6],[-30,-44],[4,-60],[34,-42],[50,-2]].map(([a,b],i)=>Pa(`M${x+l} ${y-h+4}Q${x+l+a*.5-3} ${y-h+b-10} ${x+l+a} ${y-h+b+18}Q${x+l+a*.5+4} ${y-h+b+2} ${x+l} ${y-h+4}Z`,i%2?'#5a9a3a':'#86bf4e')).join('')}
/* ---- the land behind the street ---- */
function land(m,z,fx,r,rain){let s='';
 s+=Pa('M520 296Q580 262 640 274T760 252Q820 236 880 262T1010 254V300H520Z',mix('#8fa3c4','#c8b8c8',.3),op(.55))+Pa('M520 298Q600 276 690 284T830 270T1010 280V302H520Z',mix('#6f8f8a','#a8b0b0',.25),op(.8));
 const sea=fx==='magam'||fx==='kaanum',river=fx==='perukku'||fx==='amavasai';
 if(sea){s+=Re(520,290,490,48,G('v',z===3?'#6aa6a8':'#3f9fc0','#1f7f9c'))+Ln(reps(16,i=>`M${n1(540+r()*440)} ${n1(296+i*2.5)}h${n1(14+r()*40)}`),'#e8fbff',1.4,op(.7))+Pa('M520 336Q600 328 700 336T1010 332V348H520Z','#f3fbf6',op(.85))+Pa('M520 341Q620 333 720 341T1010 337V380H520Z','#e2c18c');
  s+=Pa('M720 312l44 0q-6 9 -14 9h-22q-6 -2 -8 -9Z','#7a3b2a')+Pa('M740 310V278Q762 292 764 309Z','#f6ead0')}
 else{const f={0:['#c2b25c','#8f8f3c'],1:['#c9b465','#9a8f42'],2:['#8fb04a','#5f8a34'],3:['#7cb342','#4c8a34'],4:['#6fb03c','#3f8432'],5:['#5da63c','#37803a'],6:['#5aa84a','#2f7a3a'],7:['#7fb544','#4c8f36'],8:['#a9bd48','#7a9a38'],9:['#e6c04a','#c29432'],10:['#d9bd78','#b08f4c'],11:['#cdb26a','#9f8646']}[m];
  s+=Re(520,292,490,72,G('v',f[0],f[1]));
  s+=Ln(reps(9,i=>`M560 ${n1(296+i*i*.85)}H1010`),dk(f[1],.2),1.3,op(.5))+Ln('M700 291L560 356M700 291L640 364M700 291L880 364M700 291L1010 338',lt(f[0],.35),2.5,op(.6));
  if(m===9||m===8)s+=Ln(reps(90,()=>{const y=300+r()*56,x=560+r()*440;return`M${n1(x)} ${n1(y)}q2 ${n1(-6-(y-300)*.12)} 5 ${n1(-7-(y-300)*.12)}`}),m===9?'#ffe08a':'#d6dc7a',1.7,op(.9));
  if(m>=3&&m<=7)s+=Ln(reps(110,()=>{const y=298+r()*58,x=560+r()*440;return`M${n1(x)} ${n1(y)}l${n1(m===3?4:1.5)} ${n1(-5-(y-300)*.12)}`}),'#b9dc6a',1.5,op(.75));
  if(river)s+=Pa('M520 312Q640 304 760 312T1010 306V346Q880 356 760 350T520 356Z',G('v','#9fd0dc','#4f93a8'))+Ln(reps(14,i=>`M${n1(540+r()*440)} ${n1(316+i*2.5)}h${n1(16+r()*34)}`),'#f2ffff',1.6,op(.7))}
 /* far palms and rooftops on the skyline */
 const far=mix('#3f6a4a','#a0a8b0',.25);
 [[612,44],[640,30],[770,40],[792,54],[826,34]].forEach(([x,h],i)=>{const y=296;s+=Ln(`M${x} ${y}q${i%2?3:-3} ${-h*.5} ${i%2?1:-1} ${-h}`,far,2.2)+(m===1?Ci(x,y-h,8,far):Ln([-2.9,-2.4,-1.9,-1.250,-.7,-.2].map(a=>`M${x} ${y-h}q${n1(Math.cos(a)*8)} ${n1(Math.sin(a)*10-2)} ${n1(Math.cos(a)*15)} ${n1(Math.sin(a)*4+5)}`).join(''),far,2.6))});
 if(!sea&&!river)s+=Pa('M742 298V284L752 274H776L786 284V298Z',mix('#a5583c','#b0a0a0',.25))+Re(748,284,32,14,mix('#ecdcc0','#b0b0b8',.2));
 return s}
/* the ground, with the lane running away to the horizon */
function ground(rain,sea,r){const a=rain?'#8d6c50':sea?'#dcb985':'#cfa06a',b=rain?'#6f523e':sea?'#c49a62':'#a8713f';
 let s=Pa('M-10 360H560Q640 352 690 338H1010V560H-10Z',G('v',a,b));
 s+=Pa('M640 338Q690 330 728 338Q860 400 1010 520V560H420Q560 430 640 338Z',lt(a,.22),op(.55));
 s+=Ln('M690 338Q640 420 560 556M716 338Q800 420 930 556',dk(b,.25),3,op(.28));
 s+=reps(60,()=>{const y=392+r()*156,k=(y-330)/220;return El(r()*1000,y,(2+r()*3)*k,(1+r())*k,r()<.5?dk(b,.3):lt(a,.45),op(.6))});
 s+=Ln(reps(16,i=>{const x=i%2?610+r()*60:760+r()*230,y=i%2?376+r()*12:372+r()*16;return`M${n1(x)} ${n1(y)}q-1 -7 -5 -10M${n1(x)} ${n1(y)}q1 -9 2 -13M${n1(x)} ${n1(y)}q3 -6 8 -9`}),'#6f9a3e',2);
 return s}
/* rows of round clay tiles */
function tiles(x0,x1,y0,y1,l0,l1,c,r,rows=8){let s=Pa(`M${x0+l0} ${y0}H${x1-l1}L${x1} ${y1}H${x0}Z`,G('v',lt(c,.1),dk(c,.22)));
 for(let i=0;i<rows;i++){const u=(i+1)/rows,v=u*u*.35+u*.65,y=y0+(y1-y0)*v,a=x0+l0*(1-v),b=x1-l1*(1-v),w=9+6*v,n=Math.round((b-a)/w),q=(b-a)/n;let d=`M${n1(a)} ${n1(y)}`,e='';for(let k=0;k<n;k++){d+=`q${n1(q/2)} ${n1(5+3*v)} ${n1(q)} 0`;if(r()<.14)e+=`M${n1(a+k*q)} ${n1(y)}q${n1(q/2)} ${n1(5+3*v)} ${n1(q)} 0v${n1(-(y1-y0)/rows*.8)}h${n1(-q)}Z`}
  s+=Pa(e,r()<.5?lt(c,.28):dk(c,.24),op(.55))+Ln(d,dk(c,.55),2.2,op(.75))+Ln(d,lt(c,.4),1,` opacity=".45" transform="translate(0 -2)"`)}
 return s+Pa(`M${x0+l0-6} ${y0-7}H${x1-l1+6}V${y0+4}H${x0+l0-6}Z`,G('v',lt(c,.25),dk(c,.35)))+Ln(reps(Math.floor((x1-x0-l0-l1)/22),i=>`M${x0+l0+10+i*22} ${y0-6}v9`),dk(c,.5),1.5,op(.6))}
/* a turned wooden pillar on a stone foot */
const pillar=(x,y0,y1)=>Re(x-8,y0+14,16,y1-y0-26,G('h','#4a2514','#8f5226','#c98a4a'))+Pa(`M${x-19} ${y0}H${x+19}L${x+10} ${y0+15}H${x-10}Z`,G('h','#4a2514','#a5662f'))+El(x,y0+20,11,4,'#a5662f')+El(x,y0+27,10,3.5,'#5e3018')+El(x,y1-22,11,4,'#a5662f')+Pa(`M${x-13} ${y1-14}H${x+13}L${x+16} ${y1}H${x-16}Z`,G('h','#7d7468','#d0c6b4'));
/* window: painted shutters, wooden bars, light inside after dusk */
function win(x,y,w,h,lit,c,z){let s=Re(x-7,y-7,w+14,h+14,G('v','#8a5630','#5e3519'))+Re(x,y,w,h,lit?G('v','!#ffe39a','!#ffab3d'):z===5||z===0?'!#141226':G('v','#1f1820','#4a3428'));
 s+=Ln(reps(Math.floor(w/11),i=>`M${x+8+i*11} ${y}V${y+h}`)+`M${x} ${y+h/2}H${x+w}`,lit?'!#7a3d17':'#6b3f22',2.8);
 s+=[[x-30,1],[x+w+7,-1]].map(([a])=>Re(a,y-5,23,h+10,G('h',dk(c,.25),c))+Ln(reps(6,i=>`M${a+4} ${n1(y+4+i*(h/6))}h15`),dk(c,.45),1.5,op(.7))).join('');
 return s+Re(x-12,y+h+6,w+24,6,'#c9b898')}
/* stepped shelf of dolls for Navaratri */
function golu(x,y,w,h,lit){const n=5,k=lit?'!':'',A=['#ffd23f','#3fa7e0','#ef5a8a','#6cc06a','#f28c28','#b06ad6'];let s='';for(let i=n-1;i>=0;i--){const sh=h/(n+1.4),yy=y+h-(i+1)*sh,ww=w*(1-i*.13),xx=x+(w-ww)/2;s+=Re(xx,yy,ww,sh+1,k+(i%2?'#d42a3a':'#a51c30'))+Re(xx,yy,ww,2.5,k+'#ffd23f');const q=Math.max(3,Math.floor(ww/(11+i)));s+=reps(q,j=>{const X=xx+ww*(j+.5)/q,c=A[(j+i*2)%6];return Pa(`M${n1(X-4)} ${n1(yy)}q0 -9 4 -10q4 1 4 10Z`,k+c)+Ci(X,yy-11.5,2.7,k+'#8a5230')+Pa(`M${n1(X-2.5)} ${n1(yy-13)}l2.5 -5l2.5 5Z`,k+'#ffd23f')})}return s}
/* the family house: tiled roof, thinnai on both sides of the door */
function house(D,z,r,o){const wall=['#f2dba8','#f0cdb4','#cfe3d8','#f6e8c8','#dcd2ec','#efd58e'][D%6],band=['#a8452a','#2f7f8f','#8a3558'][D%3],shut=['#2f8f86','#3f74a8','#5a8a3a','#b0672a'][D%4];
 let s=Re(-20,170,610,206,G('h',dk(wall,.18),wall,lt(wall,.2)));
 s+=Pa('M40 250q30 -12 60 4t70 -6v60q-40 14 -80 2t-50 6Z',dk(wall,.2),op(.18))+Re(-20,336,610,40,G('v',band,dk(band,.3)))+Re(-20,332,610,4,lt(band,.5));
 s+=win(92,232,76,82,o.lit,shut,z)+win(430,232,76,82,o.lit,shut,z);
 if(o.golu&&z!==5)s+=golu(93,236,74,78,o.lit)+golu(431,236,74,78,o.lit);
 /* the carved door */
 s+=Re(240,196,120,180,G('h','#5e3218','#a8683a','#6e3c1e'))+Re(247,203,106,173,'#3a1c0e')+Re(240,190,120,13,G('v','#c98a4a','#7a4522'))+reps(7,i=>Ci(252+i*16,197,3.2,'#e8b84a'))+Pa('M284 190q16 -18 32 0Z','#8a5228')+Ci(300,184,3,'#e8b84a');
 if(o.open){s+=Re(256,210,88,166,o.lit?G('v','!#ffe9ae','!#ffb24a'):z===0?'!#2b2238':G('v','#2b1c1c','#5a3d2c'));
  if(!o.lit&&z>0&&!o.golu)s+=Re(280,240,40,96,G('v','#fff6d6','#e6cc92'))+Re(292,306,16,30,'#c8623c')+Ci(300,292,15,'#4f8f42')+Ci(296,287,9,'#7dbb4c')+Pa('M280 336H320L332 376H268Z','#e9cf98',op(.7));
  if(o.lit&&!o.golu)s+=Re(284,250,32,86,'!#fff4cf')+Ln('M300 210v26','!#8a5a22',2)+Ci(300,240,5,'!#fffbe4');
  if(o.golu)s+=golu(258,232,84,142,o.lit);
  s+=Pa('M256 210L272 216V376H256Z',G('h','#8a5230','#55290f'))+Pa('M344 210L328 216V376H344Z',G('h','#55290f','#9a6038'))+Ln('M260 230l8 3v44l-8 1ZM260 296l8 -1v56l-8 3ZM340 230l-8 3v44l8 1ZM340 296l-8 -1v56l8 3Z','#d9a25a',1.3,op(.8))}
 else s+=Re(256,210,88,166,G('h','#6a3a1c','#8f5a30'))+Ln('M300 210V376M262 220H294V282H262ZM306 220H338V282H306ZM262 294H294V366H262ZM306 294H338V366H306Z','#3c1c0c',2.5)+reps(8,i=>Ci(i%2?309:291,226+Math.floor(i/2)*42,2.6,'#d9a94a'))+Ln('M291 288a5 6 0 1 0 6 0M303 288a5 6 0 1 0 6 0','#e8b84a',2.2);
 /* shade under the roof */
 s+=Re(-20,168,610,60,Down('#1a0a22',z===2?.62:.45,0));
 /* thinnai */
 s+=[[-20,250],[350,240]].map(([x,w])=>Re(x,372,w,11,G('v','#e0785a','#b84a34'))+Re(x,383,w,33,G('v','#a63a28','#7d2620'))+Ln(`M${x+8} 375H${x+w-8}`,'#ffd9b8',2,op(.65))+Ln(`M${x} 399H${x+w}`,'#5e1a18',1.5,op(.5))).join('');
 [[242,358,372],[232,368,387],[222,378,402]].forEach(([a,b,y])=>s+=Re(a,y,b-a,7,G('h','#cbbda4','#efe4cc'))+Re(a,y+6,b-a,10,G('v','#a08f76','#8a7a64')));
 s+=[14,214,386,566].map(x=>pillar(x,176,374)).join('');
 s+=Re(-20,168,616,10,G('v','#7a4524','#4a2412'))+reps(26,i=>Re(-14+i*24,176,8,7,'#5e3018'));
 return s+tiles(-60,622,56,172,0,86,'#c0573a',r,8)}
/* the neighbour across the lane */
function neighbour(D,z,lit,wed,r){const wall=['#dfe6cc','#f0d9b8','#e4d4ea','#f3e3b0'][D%4];let s=Re(812,214,200,130,G('h',dk(wall,.1),lt(wall,.1)))+Re(812,326,200,20,'#94503a');
 s+=Re(858,248,46,98,'#7a4a26')+Re(863,253,36,93,z===5||!lit?G('h','#5a3018','#7a4a28'):G('v','!#ffdc8c','!#ff9f38'))+win(944,252,38,42,lit,'#4a86a0',z)+Re(812,214,200,34,Down('#1a0a22',.42,0));
 s+=Re(804,342,210,6,'#cc6a4e')+Re(804,348,210,20,G('v','#9a3a2a','#742420'));
 if(wed)s+=banana(850,366,112)+banana(912,366,112,-1)+garland(856,250,906,250,12,10,['#f28c13','#ffd23f','#fff6dd'],3.6)+thoranam(858,906,246,.7);
 return s+tiles(790,1030,148,218,40,0,'#b3502f',r,6)}
/* the kolam: this date's own single line, laid on the ground */
function kolamArt(D,big,colour,part,fade){const cx=308,cy=big?462:458,W=big?330:262,H=big?74:60,pt=(u,v)=>{const p=.78+.44*v;return`${n1(cx+(u-.5)*W*p-(v-.5)*26)} ${n1(cy+(v*(.72+.28*v)-.5)*H)}`};
 const[line,dots]=[kolam(D).match(/ d="([^"]+)"/)[1],[...kolam(D).matchAll(/cx="([\d.]+)" cy="([\d.]+)"/g)]];
 const d=line.replace(/([\d.]+) ([\d.]+)/g,(_,a,b)=>pt(a/160,b/160));let s=El(cx,cy+2,W*.86,H*1.050,Fade(T('#6e4528'),.6,.95));
 if(colour)s+=reps(22,i=>{const a=i/22*6.283,c=['#e0246a','#ff8f1f','#39a845','#ffd42a','#8e35c4','#1f9fe0'][i%6];return El(cx+Math.cos(a)*W*.6,cy+Math.sin(a)*H*.68,W*.075,H*.12,c)+El(cx+Math.cos(a)*W*.6,cy+Math.sin(a)*H*.68,W*.035,H*.05,lt(c,.6))});
 s+=`<g${op(fade)}>`+Ln(d,'!'+(gz===0?'#dcd8f4':gz===5?'#8a96c4':gz===4?'#e6c4c0':'#fffaf0'),big?3:2.6,part?` pathLength="1" stroke-dasharray="${part} 1"`:'')+dots.map(m=>{const[x,y]=pt(m[1]/160,m[2]/160).split(' ');return El(+x,+y,2.4,1.5,'#fffaf0')}).join('')+'</g>';
 if(big)s+=pumpkinFlower(cx,cy-2);return s}
const pumpkinFlower=(x,y)=>El(x,y+5,17,6.5,'#6a4a30')+Pa(`M${x-15} ${y+5}Q${x} ${y-11} ${x+15} ${y+5}Z`,'#7a5636')+reps(5,i=>{const a=i*1.2566-1.57,u=Math.cos(a),v=Math.sin(a)*.52,p=(l,w)=>`${n1(x+u*l-v*w)} ${n1(y-6+v*l+u*w*.52)}`;return Pa(`M${p(2,0)}Q${p(9,-10)} ${p(20,0)}Q${p(9,10)} ${p(2,0)}Z`,G('v','#ffe04a','#f7b500'))+Ln(`M${p(3,0)}L${p(15,0)}`,'#d98a00',1.2)})+El(x,y-6,4,2.8,'#c97a10');
function streetLamp(on){let s=Pa('M766 402L769 184H775L778 402Z',G('h','#3a3e48','#8a90a0'))+Ln('M772 188Q770 158 740 160','#5a606c',5)+Pa('M716 164Q728 148 746 156L744 168Z','#4a505c');
 if(on)s+=El(728,168,12,4,'!#fff6d0')+`<path d="M718 168L640 432Q740 450 830 426L742 168Z" fill="${Down('#ffe9a8',.42,0)}" style="mix-blend-mode:screen"/>`+glow(729,168,58,.95,'#ffe2a0')+El(735,430,120,24,Fade('#ffe2a0',.6,.45),' style="mix-blend-mode:screen"');return s}
/* ---- people and animals. Everyone is drawn 200 units tall, feet at 0,0, facing right ---- */
let FI=0; /* figures drawn so far in this picture */
const SKIN=['#8f5c3a','#a56d45','#7b4a2d','#b57e52'],SAREE=['#d0245e','#2f8a3e','#e8641b','#7a2ea0','#008a94','#d79a12','#c4262e','#1f63b8','#b0246e','#5c8f2a'],SHIRT=['#f6f1e4','#86aedb','#f0c26a','#94cf98','#e58a72','#f3efe2'];
const GOLD='#e8b84a',HAIR='#1c1216';
/* stand a figure in the picture: its long or short shadow first, then the figure with light on its edge */
function fig(x,y,s,f,body,sh=1,wide=26){const id='f'+FI++,k=[0,[.62,.24],0,[1.05,.17],0,0][gz];let o='';
 if(sh){o+=El(x,y,wide*s*1.25,wide*s*.26,Fade('#1a0a22',gz===2?.75:.5,.7));if(k)o+=`<use href="#${id}" transform="translate(${n1(x)} ${n1(y)}) matrix(1 0 ${k[0]} ${-k[1]} 0 0) translate(${n1(-x)} ${n1(-y)})" filter="url(#sil)"/>`}
 return o+`<g filter="url(#rim)"><g id="${id}">${At(x,y,s,f,body)}</g></g>`}
/* part of an arm or a leg, wide at one end and narrow at the other */
const seg=(a,b,r,q,c)=>{const t=Math.atan2(b[1]-a[1],b[0]-a[0])+Math.PI/2,u=Math.cos(t),v=Math.sin(t);return`<path d="M${n1(a[0]+u*r)} ${n1(a[1]+v*r)}A${r} ${r} 0 0 1 ${n1(a[0]-u*r)} ${n1(a[1]-v*r)}L${n1(b[0]-u*q)} ${n1(b[1]-v*q)}A${q} ${q} 0 0 1 ${n1(b[0]+u*q)} ${n1(b[1]+v*q)}Z" fill="${col(c)}"/>`};
const limb=(a,b,c,w,k)=>seg(a,b,w[0],w[1],k)+seg(b,c,w[1],w[2],k);
/* moods for the water-reminder person: glad, sad, blink, sip */
const face=(o,hr)=>{const m=o.mood,lip=o.woman||o.braid?'#a32638':'#6b2a22';return(m==='glad'?Ln('M3.5 1.500q3.5 -4.5 7 0',HAIR,1.7)+Pa('M3 7.500Q8 9 12 6Q11.5 13 7 13.200Q3.5 12.5 3 7.500Z','#7a1624')+Pa('M4 8Q8 9.3 11.5 7L11.2 8.600Q8 10.5 4.5 9.600Z','#ffffff')+Ci(1,6,3,'#e8786a',op(.45)):m==='sad'?El(7,1.2,1.5,1.7,'#1a0f12')+Ln('M3.6 .2q3 -1.4 6.5 .8',HAIR,1.3)+Ln('M5 12q3 -3 6 -.8',lip,1.6):m==='sip'||m==='blink'?Ln('M4 1q3 2 6 0',HAIR,1.5)+Ln('M7 9.500h4',lip,1.7):El(7,.3,1.5,2,'#1a0f12')+Ln('M3.6 -1q3.5 -2.4 6.5 .2',HAIR,1.3)+Ln('M4.5 8.500q3.5 3 7 -.5',lip,1.7))+Ln(m==='sad'?'M3 -3.500q3.5 -3 7 -3.2':m==='glad'?'M3 -6.500q3.5 -2.6 7 -.8':'M3 -5q3.5 -2.4 7 -.6',hr,1.5)};
/* a head in three-quarter view, centred on 0,0; about 30 tall */
function head(sk,o={}){const hr=o.old?'#b9b4b8':HAIR,h2=o.old?'#e2dfe0':'#4a3440';let s='';
 if(o.woman){s+=Ci(-15,4,o.old?7:9,hr)+Ln('M-19 0q4 -5 9 -2',h2,1.3);if(!o.old)s+=jasmine(-15,4,9.5,9.5,1.6,5.4,9,2.3)}
 if(o.braid)s+=Pa('M-11 2C-20 10 -20 30 -15 46L-9 44C-12 30 -9 16 -5 8Z',hr)+Ln('M-17 16l8 2M-17 25l7 2M-16 34l6 2',h2,1.2)+Pa('M-19 44l7 3l7 -3l-3 8l-4 -4l-5 4Z',o.ribbon||'#e0246a')+jasmine(-11,2,6,8,1.8,4.6,5,2.2);
 s+=Pa('M-10 -7C-11 -17 9 -19 11 -7C11.5 -3 13.5 0 14.3 3C13.6 4.8 12 4.6 11.8 6C12 8.5 11 13 6 15.500C1 17 -6 12 -9 5Z',Sh(sk,.22));
 s+=Pa(o.woman||o.braid?'M12.5 -8C10 -21 -11 -23 -15 -7C-17 1 -13 9 -8 7C-8 0 -4 -4 1 -8C5 -10.5 9 -10 12.5 -8Z':o.bald?'M-9 -8C-14 -4 -13 5 -9 8C-8 4 -7 0 -7 -4Z':'M13 -9C10 -21 -10 -21 -13 -8C-15 0 -12 8 -8 7C-8 2 -7 -2 -5 -5C0 -6 8 -6 13 -9Z',hr);
 if(!o.bald)s+=Ln('M-10 -11q7 -8 16 -5',h2,1.4,op(.8));
 s+=El(-6,3,2.6,3.8,dk(sk,.12));
 if(o.mood)s+=face(o,hr);else s+=(o.awake===0?Ln('M4 1q3 2 6 0',HAIR,1.5):El(7,.3,1.5,2,'#1a0f12')+Ln('M3.6 -1q3.5 -2.4 6.5 .2',HAIR,1.3))+Ln('M3 -5q3.5 -2.4 7 -.6',hr,1.5)+Ln('M5 9.300q3 1.9 5.6 -.5',o.woman||o.braid?'#a32638':'#6b2a22',1.6);
 if(o.woman||o.braid)s+=Ci(9.3,-6,1.7,'#d8142c')+Ci(-6,9,2.3,GOLD)+Ci(13.3,4,.9,'#fff0b0');else if(o.tilak!==0&&o.elder)s+=Ln('M7 -9h5M7 -11h5',  '#f2eee0',1.2);
 if(o.moust)s+=Pa('M5 7.200q4 -2.6 7.5 .2q-3 1.6 -7.5 -.2Z',hr);
 if(o.turban)s+=Pa('M-14 -5C-17 -22 10 -26 14 -9C6 -13 -6 -11 -14 -5Z',Sh(o.turban,.25))+Ln('M-13 -8Q0 -19 13 -11M-12 -13Q0 -22 11 -16',dk(o.turban,.3),1.3)+Pa('M-14 -8q-9 4 -8 14q6 -3 11 -9Z',o.turban);
 return s}
/* chest, neck and head, with the waist at 0,0 */
const bust=(o,sk)=>o.woman?
 (o.pose==='sit'?Pa('M-12 -42C-22 -28 -26 -8 -28 12L-12 14C-14 0 -10 -20 -4 -44Z',dk(o.c,.24)):o.pose==='bend'?'':Pa('M-12 -42C-24 -26 -28 8 -25 42L-13 44C-14 14 -10 -16 -4 -44Z',dk(o.c,.24))+Pa('M-25 36L-13 38L-13 45L-25 43Z',GOLD))
 +Pa('M-4.5 -56H4.500V-40H-4.500Z',dk(sk,.16))+Pa('M-11 -14H11L12 3H-13Z',Sh(sk,.2))+Pa('M-15 -40C-9 -46 9 -46 15 -40L13 -10H-13Z',Sh(o.b,.28))
 +Pa('M14 4C13 -14 6 -30 -2 -45L-15 -41C-16 -24 -15 -10 -14 5Z',Sh(o.c,.26))+Ln('M14 1C12 -16 5 -31 -2 -44',GOLD,3)+Ln('M7 2C4 -14 -2 -28 -8 -41M-1 3C-5 -10 -8 -22 -12 -34',dk(o.c,.35),1.3,op(.65))
 +Ln('M-5 -43q6 9 12 0',GOLD,1.9)+Ci(1.5,-38,2,GOLD)
 +`<g transform="translate(2 -66) rotate(${o.tilt||0})">${head(sk,o)}</g>`
 :Pa('M-5 -56H5V-40H-5Z',dk(sk,.16))+(o.bare?Pa('M-18 -40C-10 -47 10 -47 18 -40C18 -22 14 -10 13 3H-13C-14 -10 -18 -22 -18 -40Z',Sh(sk,.26))+Ln('M-2 -24q6 3 11 0M2 -20v14',dk(sk,.35),1.3,op(.6))+Pa('M8 -45L16 -42C18 -22 17 -8 15 14L7 13C9 -10 10 -26 8 -45Z','#fbf6ea')+Ln('M8 9l7 1',o.trim||'#c4262e',2.5)
 :Pa('M-18 -40C-10 -47 10 -47 18 -40C18 -20 15 -6 15 6H-15C-15 -6 -18 -20 -18 -40Z',Sh(o.c,.26))+Ln('M4 -43C6 -28 6 -10 6 6',dk(o.c,.3),1.4)+Pa('M-6 -46L2 -38L8 -46L3 -43Z',lt(o.c,.4))+Ln('M-12 -30q-2 16 0 34',dk(o.c,.3),1.2,op(.6)))
 +`<g transform="translate(2 -66) rotate(${o.tilt||0})">${head(sk,o)}</g>`;
const hand=(p,sk)=>Ci(p[0],p[1],4.6,sk);
function arm(sh,a,sk,o,back){const e=[a[0],a[1]],h=[a[2],a[3]],c=back?dk(sk,.18):sk,sl=o.bare?0:o.woman?.62:.7,m=[sh[0]+(e[0]-sh[0])*sl,sh[1]+(e[1]-sh[1])*sl],cl=o.woman?o.b:o.c;
 return limb(sh,e,h,[6.5,5.2,3.7],c)+(sl?seg(sh,m,8,7,back?dk(cl,.28):cl)+(o.woman?'':'') :'')+hand(h,c)+(o.woman?Ln(`M${n1(h[0]+(e[0]-h[0])*.2-3)} ${n1(h[1]+(e[1]-h[1])*.2-2)}l6 4`,GOLD,3):'')}
/* the long part of a saree, from waist to floor */
const skirt=(c,w)=>Pa(w?'M-14 -120C-24 -98 -26 -50 -36 -3Q-10 6 6 -1Q20 5 31 -3C24 -50 19 -96 14 -120Z':'M-14 -120C-23 -98 -24 -55 -27 -2Q0 6 27 -2C22 -52 21 -96 14 -120Z',Sh(c,.34))
 +Ln(w?'M4 -112C4 -80 -6 -40 -14 -4M8 -112C12 -80 12 -40 10 -4M10 -112C18 -80 22 -44 24 -6M-8 -108C-14 -76 -20 -40 -28 -6':'M4 -112C2 -80 -2 -40 -4 -2M7 -112C8 -80 7 -40 6 -2M10 -112C13 -80 15 -44 16 -4M-8 -108C-13 -76 -15 -40 -17 -4',dk(c,.42),1.5,op(.65))
 +Ln(w?'M-34 -7Q-10 2 6 -5Q20 1 30 -7':'M-26 -6Q0 2 26 -6',GOLD,5.5)+Ln(w?'M-33 -14Q-10 -5 6 -12Q19 -6 28 -14':'M-25 -13Q0 -5 25 -13',GOLD,1.5)
 +reps(11,i=>Ci([-12,-4,13,-16,2,18,-18,-6,10,19,-20][i],[-96,-78,-88,-62,-52,-60,-36,-28,-34,-30,-80][i],1.5,lt(c,.6)));
const toes=(a,b,sk)=>El(a,0,8,3.2,dk(sk,.1))+El(b,1,8,3.2,sk)+Ln(`M${a-4} -3q4 2 8 0M${b-4} -2q4 2 8 0`,'#d8dce2',1.6);
const ARMS={down:[-19,-134,-17,-108],front:[21,-136,33,-122],hip:[-28,-134,-13,-116],up:[24,-170,14,-196],swing:[24,-134,32,-112],wave:[28,-168,38,-196]};
/* o: c saree or shirt, b blouse, pose, la/ra arms, hold (in the front hand), behind, old ... */
function woman(x,y,s,f,o){LR=f;const sk=o.sk||SKIN[1];o={...o,woman:1,b:o.b||'#c4262e'};const p=o.pose||'stand',la=o.la||ARMS.down,ra=o.ra||ARMS.front;let b='';
 if(p==='bend'){b=arm([26,-128],[14,-96,6,-70],sk,o,1)+toes(-18,14,sk)+Pa('M-32 -118C-40 -88 -34 -44 -34 -2Q-6 6 24 -2C20 -44 18 -80 6 -112Q-16 -134 -32 -118Z',Sh(o.c,.34))+Ln('M-6 -110C-4 -76 -2 -40 -4 -2M-20 -112C-22 -76 -20 -40 -20 -3M4 -104C10 -72 12 -40 12 -3',dk(o.c,.42),1.5,op(.65))+Ln('M-33 -6Q-6 2 23 -6',GOLD,5.5)
  +`<g transform="translate(-8 -114) rotate(74)">${bust({...o,tilt:-26},sk)}</g>`+limb([32,-130],[44,-84],[60,-26],[6.5,5.2,3.7],sk)+seg([32,-130],[40,-102],8,7,o.b)+hand([60,-26],sk)+Ln('M53 -44l8 3',GOLD,3)+Ln('M60 -22L64 -4','!#fffaf0',1.6,op(.8))}
 else if(p==='sit'){b=`<g transform="translate(0 -20)">${arm([-12,-38],[-24,-16,-14,2],sk,o,1)}${bust(o,sk)}</g>`+Pa('M-42 -6C-44 -20 -20 -32 0 -30C20 -32 44 -20 42 -6C30 4 -30 4 -42 -6Z',Sh(o.c,.32))+Ln('M-38 -8Q0 8 38 -8',GOLD,4.5)+Ln('M-26 -20Q-6 -8 14 -10M26 -20Q10 -14 0 -8',dk(o.c,.4),1.5,op(.6))+`<g transform="translate(0 -20)">${arm([12,-38],(o.ra||[24,-14,14,-2]),sk,o)}</g>`+`<g transform="translate(0 -20)">${o.hold||''}</g>`}
 else b=(o.behind||'')+arm([-13,-157],la,sk,o,1)+toes(p==='walk'?-22:-9,p==='walk'?22:11,sk)+skirt(o.c,p==='walk')+`<g transform="translate(0 -118)">${bust(o,sk)}</g>`+(o.mid||'')+arm([12,-157],ra,sk,o)+(o.hold||'');
 LR=1;return p==='sit'?At(x,y,s,f,b):fig(x,y,s,f,b)}
/* a veshti: long, or folded up to the knee for work */
const veshti=(c,w,short)=>short?Pa(w?'M-15 -120C-22 -100 -26 -80 -26 -62L2 -58L26 -62C24 -86 20 -104 15 -120Z':'M-15 -120C-20 -100 -22 -80 -21 -60L21 -60C22 -84 20 -104 15 -120Z',Sh(c,.24))+Ln('M-16 -116Q4 -96 18 -72M14 -116Q0 -100 -16 -76',dk(c,.28),1.5,op(.7))
 :Pa(w?'M-15 -120C-22 -96 -24 -50 -32 -6L2 -2L27 -6C24 -50 20 -96 15 -120Z':'M-15 -120C-21 -96 -21 -50 -22 -5Q0 1 22 -5C22 -50 20 -96 15 -120Z',Sh(c,.22))+Ln(w?'M4 -116C4 -80 4 -40 2 -4M-6 -112C-10 -80 -16 -40 -20 -8':'M5 -116C7 -80 8 -40 8 -3M-6 -112C-9 -80 -10 -40 -10 -4',dk(c,.3),1.5,op(.65))+Ln(w?'M-31 -9L2 -5L26 -9':'M-21 -8Q0 -2 21 -8','#c79a3a',3);
function man(x,y,s,f,o){LR=f;const sk=o.sk||SKIN[0],p=o.pose||'stand',la=o.la||ARMS.down,ra=o.ra||[21,-134,20,-108],v=o.v||'#f8f2e2';o={moust:1,...o};let b='';
 if(p==='sit')b=`<g transform="translate(0 -20)">${arm([-15,-38],o.la||[-27,-16,-14,0],sk,o,1)}${bust(o,sk)}</g>`+limb([-10,-16],[-36,-12],[4,-2],[9,7,5],dk(sk,.12))+Pa('M-42 -8C-42 -22 -18 -32 0 -30C18 -32 42 -22 42 -8C28 2 -28 2 -42 -8Z',Sh(v,.24))+Ln('M-38 -8Q0 6 38 -8','#c79a3a',2.5)+Ln('M-24 -20Q-4 -10 14 -10',dk(v,.3),1.5,op(.6))+`<g transform="translate(0 -20)">${arm([15,-38],o.ra||[27,-16,16,-2],sk,o)}${o.hold||''}</g>`;
 else{const w=p==='walk',sh=o.short;b=(o.behind||'')+arm([-16,-157],la,sk,o,1);
  if(sh)b+=(w?limb([-8,-84],[-14,-44],[-28,-5],[9,7,4.5],dk(sk,.14))+limb([8,-84],[18,-46],[16,-4],[9,7,4.5],sk)+El(-24,-1,9,3.5,dk(sk,.14))+El(21,0,9,3.5,sk):limb([-8,-84],[-9,-44],[-9,-4],[9,7,4.5],dk(sk,.14))+limb([9,-84],[10,-44],[9,-4],[9,7,4.5],sk)+El(-6,0,9,3.5,dk(sk,.14))+El(13,0,9,3.5,sk));else b+=El(w?-24:-7,0,9,3.5,dk(sk,.14))+El(w?22:11,0,9,3.5,sk);
  b+=veshti(v,w,sh)+`<g transform="translate(0 -118)">${bust(o,sk)}</g>`+(o.mid||'')+arm([15,-157],ra,sk,o)+(o.hold||'')}
 LR=1;return p==='sit'?At(x,y,s,f,b):fig(x,y,s,f,b)}
/* children, about 130 tall: girl in a pavadai, boy in shorts; run, stand, throw */
function kid(x,y,s,f,o){LR=f;const sk=o.sk||SKIN[1],p=o.pose||'stand',r=p==='run';let b=o.behind||'';const la=o.la||(r?[-24,-82,-32,-62]:[-18,-76,-16,-56]),ra=o.ra||(r?[24,-84,36,-92]:[19,-76,17,-56]);
 const ar=(q,a,back)=>limb(q,[a[0],a[1]],[a[2],a[3]],[5.5,4.6,3.5],back?dk(sk,.18):sk)+seg(q,[q[0]+(a[0]-q[0])*.6,q[1]+(a[1]-q[1])*.6],7,6,back?dk(o.b,.28):o.b)+Ci(a[2],a[3],4.3,back?dk(sk,.18):sk);
 const hx0=r?8:0;b+=ar([hx0-10,-98],la,1);
 if(o.girl){b+=(r?limb([0,-40],[-16,-22],[-34,-16],[7,6,4],dk(sk,.15))+limb([4,-40],[18,-20],[14,-2],[7,6,4],sk)+El(18,0,8,3.2,sk):El(-7,0,7,3,sk)+El(9,0,7,3,sk))
  +Pa(r?'M-9 -72C-22 -50 -34 -34 -36 -24Q-6 -8 26 -20C26 -40 18 -58 13 -72Z':'M-11 -70C-18 -46 -23 -24 -25 -5Q0 3 25 -5C22 -26 18 -48 11 -70Z',Sh(o.c,.32))+Ln(r?'M-34 -25Q-6 -11 25 -22':'M-24 -8Q0 0 24 -8',GOLD,5.5)+Ln(r?'M0 -68C-4 -48 -12 -32 -14 -20M6 -68C8 -48 8 -34 8 -20':'M-4 -66C-7 -44 -9 -24 -9 -6M4 -66C7 -44 9 -24 9 -6',dk(o.c,.4),1.5,op(.6))}
 else b+=(r?limb([-2,-56],[-10,-30],[-34,-24],[8,6.5,4],dk(sk,.15))+limb([5,-56],[24,-38],[20,-6],[8,6.5,4],sk)+El(25,-3,8,3.4,sk)+El(-38,-20,4,7,dk(sk,.15)):limb([-6,-50],[-7,-28],[-7,-4],[8,6,4],dk(sk,.15))+limb([7,-50],[8,-28],[7,-4],[8,6,4],sk)+El(-4,0,8,3.2,dk(sk,.15))+El(11,0,8,3.2,sk))
  +Pa(r?'M-10 -70H14L26 -46L10 -38L4 -50L-8 -34L-20 -42Z':'M-12 -70H12L15 -36H2L0 -50L-2 -36H-15Z',Sh(o.c,.3));
 b+=`<g transform="translate(${r?2:0} 0)${r?' rotate(6 0 -70)':''}">`+Pa('M-13 -100C-8 -105 8 -105 13 -100L12 -66H-12Z',Sh(o.b,.26))+(o.girl?Ln('M-9 -101q9 8 17 0',GOLD,1.8):Ln('M0 -103V-68',dk(o.b,.3),1.2))+Pa('M-4 -112H5V-100H-4Z',dk(sk,.16))+`<g transform="translate(2 -120) rotate(${o.tilt||0})">${head(sk,{braid:o.girl,ribbon:o.ribbon,tilak:0})}</g></g>`;
 b+=(o.mid||'')+ar([hx0+10,-98],ra)+(o.hold||'');LR=1;return fig(x,y,s,f,b,1,22)}
/* the milkman: an old roadster bicycle with cans on both sides */
function cycle(deco){const k='#22242c',w=x=>`<g fill="none">${Ln(reps(10,i=>{const a=i*.628;return`M${x} -43L${n1(x+Math.cos(a)*38)} ${n1(-43+Math.sin(a)*38)}`}),'#b9bec8',.9,op(.8))}<circle cx="${x}" cy="-43" r="40" stroke="${T(k)}" stroke-width="5"/><circle cx="${x}" cy="-43" r="36" stroke="${T('#c4c9d2')}" stroke-width="1.8"/></g>`+Ci(x,-43,4,'#c4c9d2');
 return w(-68)+w(66)+Ln('M-68 -43L-6 -42L44 -100M-6 -42L-20 -108M-68 -43L-19 -98L44 -98M46 -118L42 -96L66 -43',deco?'#1f63b8':'#2a4a3c',4.5)+Ln('M46 -118Q34 -128 24 -122M-34 -112H-8',k,5)+Ln('M-26 -92L-98 -90L-68 -43M-98 -90V-84',k,3)+Ci(-6,-42,9,'none',` stroke="${T('#c4c9d2')}" stroke-width="3"`)+Ln('M-6 -42L6 -26M1 -26h10',k,3.5)+Ln('M-104 -60A44 44 0 0 1 -44 -80M34 -72A44 44 0 0 1 106 -56',deco?'#1f63b8':'#2a4a3c',4)+Ci(52,-104,6,G('r','#ffffff','#9aa0ac'))}
const can=(x,y,h=52)=>Pa(`M${x-15} ${y}V${y-h+12}Q${x-15} ${y-h+2} ${x-8} ${y-h}H${x+8}Q${x+15} ${y-h+2} ${x+15} ${y-h+12}V${y}Q${x} ${y+5} ${x-15} ${y}Z`,G('h','#7d8796','#f4f7fa','#a3adba'))+Re(x-9,y-h-9,18,10,G('h','#8d97a6','#ffffff','#9aa4b2'))+El(x,y-h-9,10,3,'#dfe5ec')+Ln(`M${x-14} ${y-14}H${x+14}M${x-14} ${y-h+16}H${x+14}`,'#76808e',1.3,op(.7));
function milkman(x,y,s,f,c,sk){LR=f;const o={c,turban:'#f3ead2',moust:1},b=limb([-16,-112],[14,-86],[-10,-60],[10,8,4.5],dk(sk,.16))+El(-6,-57,9,3.5,dk(sk,.16))+can(-62,-46)+cycle()+can(-90,-44)+limb([-14,-114],[26,-92],[8,-32],[10,8,4.5],sk)+El(13,-28,10,3.6,sk)+Pa('M-30 -118C-30 -130 0 -130 4 -118L30 -98L22 -80L-8 -92L-26 -98Z',Sh('#f8f2e2',.24))+Ln('M28 -96L20 -82','#c4262e',3)+`<g transform="translate(-14 -116) rotate(16)">${bust(o,sk)}</g>`+limb([8,-154],[18,-130],[36,-124],[6.5,5.2,4],sk)+seg([8,-154],[15,-137],8.5,7,c)+Ci(36,-124,4.6,sk);LR=1;return fig(x,y,s,f,b,1,90)}
/* a white Kangayam cow with a hump and long horns */
function cow(x,y,s,f,o={}){LR=f;const c=o.c||'#f3ecdf',d=dk(c,.26),h=o.deco,leg=(a,k,e,w,q)=>Pa(`M${a-w} -78L${k-6} -38L${e-6} -4H${e+7}L${k+6} -38L${a+w} -78Z`,q)+Pa(`M${e-7} -7H${e+8}L${e+9} 0H${e-8}Z`,'#3a2c2a');let b='';
 b+=leg(-66,-70,-62,13,d)+leg(44,48,42,11,d)+Ln('M-90 -116C-104 -104 -102 -76 -106 -54',c,4.5)+Pa('M-106 -58C-114 -44 -110 -34 -104 -28C-100 -38 -100 -48 -102 -58Z','#3a2c2a');
 b+=Ln('M88 -152C80 -172 88 -190 104 -200',h?'!'.slice(1)+'#1f63d8':'#8a7a68',7)+Pa('M86 -148C82 -130 84 -120 92 -112L82 -112C72 -104 70 -90 60 -72C50 -60 38 -60 28 -62C0 -54 -40 -56 -64 -64C-84 -70 -100 -92 -92 -114C-88 -126 -60 -128 -30 -123C0 -121 12 -126 20 -138C28 -158 46 -154 52 -138C62 -138 72 -146 80 -152Z',Sh(c,.2));
 b+=Pa('M-90 -100C-60 -74 0 -78 30 -80C48 -82 62 -92 72 -112C74 -92 66 -78 60 -72C50 -60 38 -60 28 -62C0 -54 -40 -56 -64 -64C-80 -69 -92 -84 -90 -100Z',dk(c,.2),op(.5))+Pa('M82 -112C78 -92 72 -74 56 -58C60 -72 58 -84 62 -96Z',dk(c,.12))+Ln('M22 -132q8 10 26 4M-60 -118q-10 18 -4 40M60 -128q-6 20 -2 36',d,1.8,op(.6));
 b+=Pa('M-94 -104C-98 -84 -92 -60 -90 -40L-84 -4H-71L-74 -40C-66 -58 -58 -76 -62 -100C-70 -114 -88 -116 -94 -104Z',G('v',c,c,dk(c,.16)))+Pa('M-85 -7H-70L-69 0H-86Z','#3a2c2a')+Pa('M42 -108C40 -84 44 -60 54 -40L50 -4H63L68 -40C76 -62 76 -86 70 -106C62 -116 48 -116 42 -108Z',G('v',c,c,dk(c,.16)))+Pa('M49 -7H64L65 0H48Z','#3a2c2a');
 b+=Pa('M80 -154C92 -160 104 -152 106 -140C110 -126 122 -118 122 -109C120 -100 110 -100 102 -104C92 -108 84 -122 80 -134Z',Sh(c,.16))+Pa('M112 -116C120 -118 125 -112 122 -106C118 -100 110 -101 106 -104Z','#6a5450')+Ln('M112 -103q5 0 8 -3','#3a2c2a',1.3)+El(100,-136,2.6,3.2,'#1a0f12')+Ln('M95 -141q5 -3 10 1','#4a3a36',1.6)+Pa('M82 -148C70 -152 62 -144 58 -136C68 -132 78 -136 84 -142Z',G('h',d,'#e8b8a4'))+Ci(117,-110,1.4,'#1a0f12');
 b+=Ln('M94 -154C92 -174 104 -188 118 -192',h?'#e0246a':'#b3a48e',7)+(h?Ln('M95 -162l5 -1M97 -172l5 1M85 -164l5 0M86 -176l5 1','#ffd23f',2.5)+Ci(119,-193,5,GOLD)+Ci(105,-201,5,GOLD):'');
 if(h)b+=garland(54,-134,86,-116,34,12,['#f28c13','#ffd23f','#e0246a'],5.5)+Pa('M-44 -124C-20 -122 0 -122 14 -128L20 -78C-4 -72 -30 -72 -48 -78Z',Sh(h===2?'#1f7a4a':'#c4262e',.28))+Ln('M-47 -83C-30 -77 -4 -77 19 -83M-44 -120C-20 -118 0 -118 14 -124',GOLD,4)+reps(6,i=>Ci(-34+i*10,-100+(i%2)*6,3,'#ffd23f'))+Ci(101,-148,3.2,'#d8142c')+Pa('M92 -156l10 -3l7 8l-9 3Z','#ffd23f')+Ln('M80 -122q14 6 24 -4','#c4262e',3)+Ci(90,-114,5,GOLD);
 else b+=Ln('M74 -146Q70 -124 78 -112','#a8452a',3.5)+Ci(74,-114,4.5,GOLD);
 LR=1;return fig(x,y,s,f,b,1,96)}
/* a village dog, asleep or resting in the shade */
function dog(x,y,s,f){const c='#c98f55',b=Pa('M-44 -6C-50 -30 -26 -42 0 -38C22 -40 40 -28 42 -8C30 0 -30 2 -44 -6Z',Sh(c,.32))+Pa('M-40 -8C-58 -8 -58 -26 -46 -28C-50 -20 -44 -14 -34 -14Z',c)+Ln('M-26 -8Q-30 -26 -12 -26',dk(c,.35),1.8,op(.7))+Ln('M10 -3H44M20 -7H50',lt(c,.2),7)+Pa('M22 -30C26 -44 46 -44 52 -32C60 -28 68 -22 66 -16C58 -10 44 -8 34 -10C24 -14 20 -22 22 -30Z',Sh(lt(c,.1),.25))+Pa('M30 -40C24 -42 20 -30 24 -20C30 -20 34 -28 36 -36Z',dk(c,.35))+Ci(65,-19,3.2,'#2a1a18')+Ln('M44 -26q4 3 8 0',HAIR,1.7)+Ln('M52 -14q6 1 10 -2',dk(c,.5),1.2);return fig(x,y,s,f,b,1,54)}
const crow=(x,y,s,f)=>At(x,y,s,f,Ln('M-2 -8V0M4 -8V0','#2a2a30',2)+Pa('M-28 -6C-20 -14 -14 -26 2 -28C6 -36 18 -38 22 -30L34 -26L22 -23C20 -10 4 -4 -8 -8Z',G('v','#4a4c60','#15151c'))+Pa('M-28 -6C-16 -14 -4 -20 8 -18C0 -8 -14 -6 -28 -6Z','#0f0f15')+Ci(20,-31,1.5,'#f2efe6'));
/* the rooster who starts the day */
const rooster=(x,y,s,f)=>At(x,y,s,f,Ln('M-4 -14V0M6 -14V0M-8 0h8M2 0h8','#e8a52a',2.5)+Pa('M-14 -26C-34 -30 -46 -52 -36 -72C-34 -58 -28 -52 -22 -50C-32 -64 -26 -78 -18 -82C-20 -66 -14 -52 -4 -46Z',G('h','#0f4a44','#2f8a5a'))+Pa('M-18 -30C-16 -46 2 -44 8 -56C10 -68 14 -76 22 -74C30 -72 28 -60 24 -48C22 -26 8 -12 -4 -12C-12 -14 -18 -20 -18 -30Z',G('h','#8a2a14','#e8701f'))+Pa('M8 -58C12 -46 22 -44 24 -48C28 -60 30 -72 22 -74C14 -76 10 -68 8 -58Z','#f0a02a')+Pa('M-14 -30C-6 -38 6 -36 10 -30C4 -20 -8 -20 -14 -30Z','#6a1f12')+Pa('M12 -74C10 -84 16 -82 17 -78C18 -88 24 -86 23 -78C28 -84 31 -78 27 -72Z','#e0142c')+Pa('M27 -72L40 -78L30 -67L38 -64L27 -65Z','#ffc83a')+Pa('M25 -64c5 3 5 11 1 13c-4 -3 -4 -9 -1 -13Z','#e0142c')+Ci(22,-70,1.7,'#1a0f12'));
/* ---- things people carry and things that belong to one festival ---- */
const HOLD={
 basket:()=>El(0,-214,40,13,G('h','#8a5a2a','#d9a860'))+reps(15,i=>Ci(-33+i*4.7,-220-Math.sin(i/14*3.14)*11,5.5,['#fffdf2','#f28c13','#fffdf2','#ffd23f','#e0246a'][i%5]))+Ln('M-39 -211Q0 -198 39 -211','#6e4420',2),
 nungu:()=>El(0,-214,40,13,G('h','#8a5a2a','#d9a860'))+reps(9,i=>Ci(-28+i*7,-222-(i%2)*8,8.5,G('r','#7a4a5c','#2a1626'))),
 plate:()=>El(36,-126,22,5.5,G('h','#a8741e','#ffe08a'))+Ci(26,-132,6,'#ffc93a')+Ci(38,-133,6,'#e0442c')+Pa('M44 -130q8 -12 12 -2Z','#ffe04a')+Ci(32,-139,4.5,'#7fae3a'),
 lamp:()=>El(37,-124,21,5,G('h','#a8741e','#ffe08a')),
 rice:()=>Pa('M12 -128Q36 -116 62 -130Q38 -110 12 -128Z','#4c9a3c')+Pa('M22 -128Q36 -146 50 -128Z','#fffdf4'),
 pot:()=>Pa('M22 -120C12 -128 14 -150 28 -154H42C56 -150 58 -128 48 -120Z',G('h','#8a5a16','#ffd97a','#b8822a'))+El(35,-155,13,4,'#ffe6a0')+Ln('M17 -138H53','#8a5a16',1.5),
 umbrella:()=>Ln('M36 -112V-236','#4a3020',3.5)+Pa('M-36 -206C-24 -262 96 -262 108 -206Q96 -216 84 -206Q72 -216 60 -206Q48 -216 36 -206Q24 -216 12 -206Q0 -216 -12 -206Q-24 -216 -36 -206Z',Sh('#23233a',.3))+Ln('M36 -248C16 -240 12 -222 12 -206M36 -248C56 -240 60 -222 60 -206','#6c6c92',1.5)+Ci(36,-250,3,'#6c6c92'),
 stick:()=>Ln('M34 -176L18 2','#7a5028',5),
 tiffin:()=>Re(8,-104,24,14,G('h','#8d97a6','#ffffff','#9aa4b2'))+Re(8,-89,24,14,G('h','#8d97a6','#ffffff','#9aa4b2'))+Re(8,-74,24,14,G('h','#8d97a6','#ffffff','#9aa4b2'))+Ln('M10 -104Q20 -120 30 -104','#76808e',2.5),
 towel:()=>'',
 drum:()=>El(30,-112,26,20,G('h','#8a5226','#d99a52'))+El(48,-112,10,19,'#f6ead0')+Ln('M8 -124L48 -130M8 -100L48 -94M8 -112H40','#f6ead0',1.5),
 paper:()=>Pa('M4 -30L40 -42L46 -8L10 2Z','#fbf6e6')+Pa('M4 -30L-6 -36L0 -2L10 2Z','#dcd4be')+Ln('M12 -26L38 -35M13 -20L39 -29M15 -13L41 -22M16 -7L30 -12','#6a645a',1.7),
 sweets:()=>Pa('M12 -64H52L46 -52H18Z',G('h','#a8741e','#ffe08a'))+reps(6,i=>Ci(20+(i%4)*8,-68-Math.floor(i/4)*7,5,i%2?'#f6b52a':'#e8701f')),
 ball:()=>Ci(42,-128,11,G('r','#ff8a5a','#c4262e')),
 balloon:()=>Ln('M36 -92Q30 -140 26 -168M36 -92Q44 -140 54 -160M36 -92Q36 -130 42 -190','#8a8a92',1.2)+[[24,-186,'#e0246a'],[56,-180,'#1f8fe0'],[42,-212,'#ffc21a']].map(([a,b,c])=>El(a,b,16,20,G('d',lt(c,.45),c,dk(c,.25)))+Ci(a-5,b-8,3.5,'#ffffff',op(.7))).join(''),
 cane:()=>Ln('M30 -104L22 -2',"#6a2a56",8)+Ln('M32 -104L42 -196','#6a2a56',8)+Ln('M26 -60h8M32 -120h8M36 -150h8','#e8cfa0',1.7)+[[-30,0],[-10,-30],[22,-30],[38,4]].map(([a,b])=>Pa(`M42 -194Q${42+a*.5} ${-204+b} ${42+a} ${-184+b}Q${46+a*.5} ${-192+b} 42 -194Z`,'#7dba46')).join(''),
 spark:()=>Ln('M38 -96L58 -124','#8a8a92',2)+glow(58,-124,46,.95,'#ffd27a')+Ln(reps(22,i=>{const a=i*.2856,q=i%2?26:16;return`M58 -124l${n1(Math.cos(a)*q)} ${n1(Math.sin(a)*q)}`}),'!#fff2b0',1.8)+Ci(58,-124,5,'!#ffffff')};
const hold=k=>k&&HOLD[k]?HOLD[k]():'';
/* pongal cooking in a new clay pot on three stones */
function pongalPot(x,y,s,boil){let b=El(0,0,74,14,'#5a4030',op(.6))+[-40,0,40].map(v=>Pa(`M${v-17} 2Q${v-19} -26 ${v} -27Q${v+19} -26 ${v+17} 2Z`,G('v','#8a7a70','#4a3e3a'))).join('')+Ln('M-66 -2L-6 -14M66 0L10 -12M-52 6L4 -8',boil?'#5a3018':'#2e2422',8);
 if(boil)b+=glow(0,-22,96,.95,'#ff9a2a')+Pa('M-34 -4C-44 -30 -22 -36 -24 -58C-10 -46 -8 -36 -2 -48C4 -40 6 -34 14 -56C20 -40 42 -32 32 -4Z','!#ff7a1a')+Pa('M-20 -4C-26 -22 -12 -28 -12 -40C-2 -32 2 -26 8 -38C12 -26 24 -20 18 -4Z','!#ffd23f')+Pa('M-9 -4C-10 -14 -2 -18 0 -26C6 -18 10 -12 8 -4Z','!#fff6c8');
 b+=Pa('M-46 -72C-50 -104 -30 -112 -24 -118V-130H24V-118C30 -112 50 -104 46 -72C42 -44 24 -34 0 -34C-24 -34 -42 -44 -46 -72Z',G('h','#7a3018','#d9744a','#a04628'))+Pa('M-30 -138H30L26 -126H-26Z',G('h','#8a3a1e','#e88a5a','#a84a2a'))+Ln('M-46 -80Q0 -66 46 -80M-46 -66Q0 -50 46 -66','#fff6e4',3)+reps(7,i=>Ci(-33+i*11,-68+Math.sin(i/6*3.14)*8,3,'#fff6e4'))+Ln('M-26 -122C-54 -118 -58 -96 -52 -84M26 -122C54 -120 60 -98 52 -86','#5a9a3a',5)+Pa('M-52 -84q-10 14 2 22q8 -10 -2 -22ZM52 -86q12 12 2 22q-10 -8 -2 -22Z','#f2b632')+[[-50,-150],[-38,-166],[50,-152],[36,-168]].map(([a,c])=>Pa(`M${a>0?22:-22} -126Q${a*.9} ${c+4} ${a*1.3} ${c+22}Q${a*.7} ${c+20} ${a>0?22:-22} -126Z`,'#6fb03c')).join('');
 b+=boil?Pa('M-34 -132C-46 -120 -42 -100 -36 -98C-30 -104 -28 -118 -18 -118C-10 -118 -12 -92 -4 -92C4 -92 2 -118 12 -118C22 -118 22 -104 30 -102C38 -106 42 -122 32 -134C34 -152 16 -154 10 -148C2 -160 -12 -156 -14 -148C-28 -154 -38 -146 -34 -132Z','#fffdf4')+Pa('M-26 -134C-20 -144 -8 -142 -4 -136C4 -146 18 -144 22 -136C12 -130 -14 -128 -26 -134Z','#e8dcc4')+Ln('M-12 -160C-26 -178 -2 -192 -14 -214M12 -160C0 -180 26 -194 12 -220','!#ffffff',6,op(.35)):El(0,-137,27,8,'#fff6dc')+El(0,-139,20,5,'#e8b84a');
 return fig(x,y,s,1,b,1,70)}
/* the family's clay Vinayagar with his paper umbrella, on the thinnai */
const vinayagar=(x,y,s)=>At(x,y,s,1,Re(-44,-16,88,16,G('v','#d42a3a','#8a1626'))+Re(-44,-16,88,3,GOLD)+Ln('M34 -16V-150','#8a5a2a',3)+Pa('M-16 -132C0 -176 68 -176 84 -132Q72 -140 60 -132Q48 -140 34 -132Q20 -140 8 -132Q-4 -140 -16 -132Z',G('h','#c41e5a','#ff6a9a'))+Ln('M-16 -132Q-4 -140 8 -132Q20 -140 34 -132Q48 -140 60 -132Q72 -140 84 -132','#ffd23f',3)
 +Pa('M-36 -16C-40 -34 -22 -40 0 -40C22 -40 40 -34 36 -16Z',G('h','#e8a52a','#ffd97a'))+Pa('M-28 -36C-32 -62 -18 -74 0 -74C18 -74 32 -62 28 -36C16 -26 -16 -26 -28 -36Z',G('h','#8f7a68','#d8c4a8'))+Ln('M-24 -66C-40 -58 -38 -44 -28 -42M24 -66C40 -60 40 -48 30 -46','#b8a288',9)
 +Pa('M-14 -98C-44 -108 -46 -76 -20 -76ZM14 -98C44 -108 46 -76 20 -76Z',G('h','#a08a74','#e0ccb0'))+Pa('M-19 -92C-19 -112 19 -112 19 -92C20 -78 10 -72 6 -66C4 -52 -6 -46 -14 -48C-20 -50 -18 -58 -12 -56C-6 -56 -6 -66 -8 -70C-16 -74 -19 -82 -19 -92Z',G('h','#a08a74','#e6d4b8'))+Ln('M-4 -62h9M-5 -56h7','#8a7460',1.3)+Ci(-8,-88,1.9,'#1a0f12')+Ci(8,-88,1.9,'#1a0f12')+Ln('M-7 -99h14M-7 -102h14','#f6efe0',1.5)+Ci(0,-97,1.7,'#d8142c')
 +Pa('M-17 -104C-14 -110 14 -110 17 -104L8 -124L0 -134L-8 -124Z',G('h','#b8822a','#ffe08a'))+garland(-24,-68,24,-68,30,12,['#f28c13','#ffd23f','#fff6dd'],4)+Ci(24,-40,6,'#f6e2b0')+Ln('M-10 -18l-6 -10M-6 -18v-12M-2 -18l5 -10','#6fb03c',2));
/* bicycle and tools dressed up for Ayudha Puja */
const pujaCycle=(x,y,s)=>fig(x,y,s,1,cycle(1)+garland(-68,-86,66,-88,34,24,['#f28c13','#ffd23f'],5.5)+garland(46,-118,46,-60,0,8,['#fff6dd','#f28c13'],5)+Ln('M48 -118L38 -196M52 -118L78 -192','#7dba46',5)+Pa('M38 -196Q0 -206 -12 -170Q18 -186 38 -196ZM78 -192Q112 -196 118 -158Q94 -182 78 -192Z','#6fb03c')+Ci(-68,-43,6,'#d8142c')+Ci(66,-43,6,'#d8142c')+Ci(66,-43,3,'#ffd23f')+Pa('M-90 -92H-44L-48 -118H-86Z',G('h','#8a5226','#d99a52'))+Ln('M-78 -118L-86 -140M-66 -118V-146M-56 -118L-46 -138','#8d97a6',5),1,96);
const ashPumpkin=(x,y,s)=>At(x,y,s,1,El(0,2,34,7,Fade('#1a0a22',.5))+Pa('M-28 -14C-28 -34 28 -34 28 -14C28 4 -28 4 -28 -14Z',G('h','#8fae8a','#e6f0dc'))+Ln('M-14 -28C-20 -16 -18 -6 -12 0M0 -29V1M14 -28C20 -16 18 -6 12 0','#9ab894',1.5)+Ci(0,-26,6,'#d8142c')+Pa('M-3 -28q3 -14 8 -14l-2 14Z','#6a7a3a'));
/* red paper left by crackers */
const scraps=D=>{const r=rng(D*5);return reps(130,()=>{const y=420+r()*126,k=(y-330)/170;return`<rect x="${n1(380+r()*560)}" y="${n1(y)}" width="${n1(7*k)}" height="${n1(4*k)}" fill="${T(['#e0142c','#ff4a3a','#ffc21a','#b80f2a'][Math.floor(r()*4)])}" transform="rotate(${Math.floor(r()*60-30)} ${n1(500)} ${n1(y)})"/>`})};
const flowerpot=(x,y)=>glow(x,y-90,150,.8,'#ffc45a')+Pa(`M${x-16} ${y}L${x-3} ${y-32}H${x+3}L${x+16} ${y}Z`,G('h','#a81c3a','#ff6a5a'))+reps(38,i=>{const a=-1.57+(i/37-.5)*1.5,l=90+((i*53)%60),X=x+Math.cos(a)*l*.8,Y=y-32+Math.sin(a)*l;return Ln(`M${x} ${y-32}Q${n1(x+Math.cos(a)*l*.3)} ${n1(y-32+Math.sin(a)*l*.9)} ${n1(X)} ${n1(Y)}`,i%3?'!#ffd86a':'!#fff6cc',1.5,op(.85))+Ci(X,Y+3,2.6,i%2?'!#ffffff':'!#ffb03a')});
/* rockets far off in the Deepavali sky */
const rockets=()=>[[560,90,'#ff6a9a',1],[668,52,'#8ad8ff',.8],[760,120,'#ffd86a',.7]].map(([x,y,c,s])=>glow(x,y,70*s,.6,c)+Ln(reps(26,i=>{const a=i*.2417,l=(i%2?46:30)*s;return`M${n1(x+Math.cos(a)*l*.35)} ${n1(y+Math.sin(a)*l*.35)}L${n1(x+Math.cos(a)*l)} ${n1(y+Math.sin(a)*l+3)}`}),'!'+c,2)+reps(26,i=>{const a=i*.2417,l=(i%2?50:34)*s;return Ci(x+Math.cos(a)*l,y+Math.sin(a)*l+3,1.8,'!#ffffff')})).join('');
/* Bhogi: old things burned before sunrise */
const bonfire=(x,y,s)=>El(x,y+4,190*s,34*s,Fade('#ffa040',.85,.5),' style="mix-blend-mode:screen"')+glow(x,y-70*s,210*s,.9,'#ff9a3a')+At(x,y,s,1,El(0,0,72,13,'!#3a1a14')+Ln('M-62 2L24 -40M60 2L-26 -44M-20 6L10 -56M34 6L-6 -50','!#5a2a16',10)+Pa('M-52 -4C-66 -46 -34 -62 -40 -100C-18 -84 -14 -66 -8 -80C-14 -112 6 -130 2 -156C28 -132 22 -104 30 -88C36 -96 38 -104 36 -114C58 -86 62 -36 50 -4Z','!#f4511e')+Pa('M-36 -4C-46 -36 -20 -48 -24 -74C-8 -62 -4 -52 2 -66C4 -88 10 -96 10 -110C26 -88 20 -70 28 -58C40 -44 44 -22 34 -4Z','!#ff9d1f')+Pa('M-20 -4C-24 -24 -8 -32 -8 -48C2 -40 4 -36 10 -52C22 -34 26 -18 18 -4Z','!#ffe27a')+Ln('M-14 -160C-30 -190 6 -210 -12 -250M18 -170C4 -196 34 -214 20 -244','#b8a8b8',10,op(.25)))+reps(18,i=>Ci(x+(((i*47)%130)-65)*s,y-(90+(i*61)%170)*s,1.8+(i%3)*.6,i%2?'!#ffb84a':'!#ff7a2a'));
/* kavadi: a decorated arch carried on the shoulders */
const kavadi=()=>Ln('M-74 -164H74','#7a4a1e',6)+Ln('M-70 -166C-66 -262 66 -262 70 -166','#e8641b',15)+Ln('M-70 -166C-66 -262 66 -262 70 -166','#ffd23f',3)+reps(11,i=>{const a=Math.PI+i/10*Math.PI,x=Math.cos(a)*70,y=-168+Math.sin(a)*70,u=Math.cos(a)*36,v=Math.sin(a)*44-6;return Pa(`M${n1(x-4)} ${n1(y)}Q${n1(x+u*.5-9)} ${n1(y+v*.6)} ${n1(x+u)} ${n1(y+v)}Q${n1(x+u*.5+9)} ${n1(y+v*.6)} ${n1(x+4)} ${n1(y)}Z`,i%2?'#1f7a5a':'#2f9a6a')+Ci(x+u*.86,y+v*.86,5.5,'#1f4fc0')+Ci(x+u*.86,y+v*.86,2.5,'#ffc83a')})+garland(-68,-160,-40,-160,16,5)+garland(40,-160,68,-160,16,5);
/* uriyadi: the pot on a rope for Krishna Jayanthi */
const uriyadi=()=>Ln('M590 130Q690 170 812 150','#6b4a22',3)+garland(592,131,810,151,26,26,['#f28c13','#ffd23f','#3c8a2e'],4)+Ln('M694 158V196M694 196L676 214M694 196L712 214','#6b4a22',2)+Pa('M668 236C664 214 678 210 682 206H706C710 210 724 214 720 236C716 254 672 254 668 236Z',G('h','#8a3a1e','#e88a5a'))+El(694,206,14,4,'#fffdf4')+Ln('M668 232Q694 242 720 232','#fff6e4',2.5);
const footprints=()=>reps(9,i=>{const u=i/8,y=520-u*122,x=430-u*118+(i%2)*(24-u*8),k=1.250-u*.5;return El(x,y,8.5*k,4.2*k,'#fffaf0')+reps(5,j=>Ci(x+(-6+j*3)*k,y-(5.5+Math.sin(j/4*3.14)*1.5)*k,1.5*k,'#fffaf0'))});
/* the wedding or festival canopy of plaited palm leaves */
const pandal=()=>Ln('M452 470V150M850 470V150',"#7a5028",8)+Pa('M420 158Q650 92 884 158L872 178Q650 118 432 178Z',G('v','#a8b04e','#6f7a2e'))+Ln(reps(30,i=>{const x=430+i*15.2,u=(x-420)/464,y=158-Math.sin(u*3.14)*33;return`M${n1(x)} ${n1(y)}l-7 20M${n1(x)} ${n1(y)}l7 20`}),'#4f5a22',1.5)+garland(452,172,650,160,34,24,['#f28c13','#ffd23f','#fff6dd'])+garland(650,160,850,172,34,24,['#f28c13','#ffd23f','#fff6dd']);
/* moonlit family dinner on a mat */
const dinner=()=>Pa('M448 482L520 436H806L868 482Z',G('h','#8a3a4a','#d98a5a'))+Ln('M462 474L528 440H798L852 474Z','#ffd98a',2.5)+[[548,464],[650,470],[758,464]].map(([x,y])=>Pa(`M${x-34} ${y}Q${x} ${y-13} ${x+34} ${y}Q${x} ${y+13} ${x-34} ${y}Z`,'#4c9a3c')+El(x-6,y-3,13,6,'#fffdf4')+Ci(x+14,y-1,4,'#f2a52a')+Ci(x+5,y+4,3,'#c4362e')).join('');
const nadas=(x,y,s,f,o)=>man(x,y,s,f,{...o,la:[8,-140,34,-146],ra:[28,-140,50,-138],hold:Pa('M12 -176L16 -180L66 -124L58 -118Z',G('h','#2a1614','#6b3a24'))+Pa('M56 -122L72 -132L82 -108L62 -104Z',G('h','#b8822a','#ffe08a'))+Ci(28,-160,1.5,'#f6ead0')+Ci(36,-151,1.5,'#f6ead0')+Ci(44,-142,1.5,'#f6ead0')});
const kite=(x,y,c,s,tx,ty)=>Ln(`M${x} ${y}Q${(x+tx)/2-20} ${(y+ty)/2+40} ${tx} ${ty}`,'#ffffff',1,op(.7))+At(x,y,s,1,Pa('M0 -26L20 0L0 30L-20 0Z',G('d',lt(c,.35),c))+Ln('M0 -26V30M-20 0Q0 -12 20 0',dk(c,.35),1.5)+Ln('M0 30q12 16 -4 32q-12 16 6 34',c,3)+Pa('M-4 60l-9 -5v10ZM-4 60l9 -5v10ZM2 94l-9 -4v9ZM2 94l9 -4v9Z',lt(c,.4)),14);
/* clay pot of drinking water in its stand */
const waterPot=(x,y,s)=>At(x,y,s,1,El(0,0,30,6,Fade('#1a0a22',.5))+Ln('M-20 0L-14 -30M20 0L14 -30M0 2V-28','#5a3a22',4)+Pa('M-26 -52C-26 -72 -12 -76 -10 -82H10C12 -76 26 -72 26 -52C26 -34 14 -26 0 -26C-14 -26 -26 -34 -26 -52Z',G('h','#8a3a1e','#e88a5a','#b0502e'))+El(0,-83,14,4,'#c98a5a')+Pa('M-5 -86L-7 -100H7L5 -86Z',G('h','#a8741e','#ffe08a')));
/* water stand for passers-by in Panguni */
const thanneer=(x,y,s)=>fig(x,y,s,1,Ln('M-92 0V-196M92 0V-196','#7a5028',7)+Re(-86,-84,172,10,'#8a5a30')+Ln('M-78 -76V0M78 -76V0','#6a4020',6)+[-52,0,52].map(v=>Pa(`M${v-25} -106C${v-25} -126 ${v-12} -130 ${v-10} -136H${v+10}C${v+12} -130 ${v+25} -126 ${v+25} -106C${v+25} -90 ${v+14} -84 ${v} -84C${v-14} -84 ${v-25} -90 ${v-25} -106Z`,G('h','#8a3a1e','#e88a5a','#b0502e'))+Re(v-13,-141,26,6,'#d98a5a')).join('')+Pa('M-118 -186Q0 -236 118 -186L104 -168Q0 -212 -104 -168Z',G('v','#d9b45a','#9a7a34'))+Ln(reps(22,i=>`M${-104+i*10} ${n1(-186-Math.sin(i/21*3.14)*20)}l-3 20`),'#7a5e24',1.5)+thoranam(-88,88,-180),1,110);
const haystack=(x,y,s)=>fig(x,y,s,1,Pa('M-96 0C-104 -70 -64 -130 0 -150C64 -130 104 -70 96 0Q0 12 -96 0Z',G('h','#a8782a','#e8bc5a','#ffe08a'))+Ln(reps(40,i=>{const a=(i%10)/9*2-1,k=Math.floor(i/10);return`M${n1(a*86)} ${n1(-6-k*30+Math.abs(a)*k*12)}l${n1(-a*9)} -24`}),'#8a6220',1.7,op(.6))+Ln('M0 -146V-186','#6b4a22',5)+Ln('M-14 -144L-8 -160M12 -144L10 -162','#e8bc5a',3),1,100);
const tulasi=(x,y,s)=>fig(x,y,s,1,Pa('M-40 0L-34 -14H34L40 0Z','#8a3a2a')+Re(-28,-72,56,58,G('h','#b8502e','#f08a52'))+Pa('M-36 -72H36L30 -84H-30Z',G('h','#8a3a2a','#d9744a'))+Pa('M-10 -26V-48Q0 -62 10 -48V-26Z','#5a2018')+Ln('M-22 -66V-20M22 -66V-20','#ffd98a',2)+Pa(clump(0,-120,34,40,rng(5)),'#2f6a34')+Pa(clump(-4,-128,24,26,rng(8)),'#4f8f42')+Ln('M-12 -150v-18M4 -154v-20M16 -146v-16','#7a5a9a',3),1,46);
const mangoes=(x,y,s)=>fig(x,y,s,1,Pa('M-46 -22H46L34 4H-34Z',G('h','#8a5a2a','#d9a860'))+Ln('M-42 -14H42M-38 -5H38','#6e4420',1.7)+[[-28,-28],[-8,-30],[13,-29],[31,-26],[-18,-42],[3,-45],[22,-41],[-4,-57]].map(([a,b],i)=>Pa(`M${a-11} ${b}C${a-11} ${b-14} ${a+11} ${b-15} ${a+12} ${b-1}C${a+11} ${b+11} ${a-10} ${b+11} ${a-11} ${b}Z`,G('d',i%3?'#ffd23f':'#b9cf4a',i%3?'#ee7a1a':'#6f9a30'))).join(''),1,44);
const boats=()=>[[470,500,1],[560,522,1.3],[420,534,1.1]].map(([x,y,s],i)=>At(x,y,s,i%2?-1:1,Pa('M-26 -8L26 -8L16 6H-16Z',G('h','#c8ccd8','#ffffff'))+Pa('M0 -8V-32L18 -8Z','#ffffff')+Pa('M0 -8V-32L-15 -8Z','#d4d8e4')+Ln('M-30 8q8 4 15 0t15 0t15 0t15 0','#e8f4fa',1.7,op(.8)))).join('');
/* ---- the whole picture, 1000 × 551; the sky is left clear because it is painted under this ---- */
const HT=y=>(y-290)*1.07/200; /* people get bigger as they come nearer */
function art(z,t){const k=tam(t),m=k.m,D=Math.round(t/DAY),r=rng(D*977+z*131+7),rd=rng(D*31),fx=fest(t),mu=muh(t)&&!fx,rain=wet(t);
 gz=z;GM=GRADE[z];if(rain&&z<4)GM=[GM[0].map((v,i)=>v*[.84,.9,.98][i]),'#8fa0b4',.16];DEF={};FI=0;LR=1;
 const day=z>=1&&z<=3,pick=a=>a[Math.floor(r()*a.length)],sk=()=>pick(SKIN);let sq=Math.floor(r()*10);const sa=()=>SAREE[(sq+=3)%10],shr=()=>pick(SHIRT);
 const sea=fx==='magam'||fx==='kaanum',wed=mu||fx==='uthiram'||(m===4&&!fx&&rd()<.4),many=fx==='deepam'||fx==='deepavali';
 let o=land(m,z,fx,rng(D+5),rain);
 /* trees behind the house, then the lane */
 if(m===1)o+=palmyra(656,322,150,.9,r,1)+palmyra(600,330,240,1.150,r,1);else o+=coco(652,326,138,m===3?18:8,.66,rng(D+1))+coco(600,340,238,m===3?26:10,.98,rng(D+2));
 if(m!==1)o+=coco(832,326,150,-10,.72,rng(D+3));else o+=palmyra(838,322,140,.85,r,0);
 o+=ground(rain,sea,rng(D+9));
 o+=neighbour(D,z,z===4,wed,rng(D+11));
 const open=z>=1&&z<=4&&!(fx==='kaanum'&&z>=2);
 o+=house(D,z,rng(D+4),{open,lit:z===4,golu:fx==='golu'});
 /* what the month or the festival puts on the house */
 if(m===0||['newyear','pongal','uthiram','mattu','ayudha','vinayagar'].includes(fx)||wed)o+=thoranam(244,358,192);
 if(fx&&!['amavasai','pournami','perukku','magam','pusam'].includes(fx)||m===0)o+=garland(14,184,214,184,26,24)+garland(214,184,386,184,14,20)+garland(386,184,566,184,26,22);
 if(fx==='uthiram')o+=banana(238,416,190)+banana(364,416,190,-1);else if(wed&&D%2)o+=banana(236,416,170)+banana(366,416,170,-1);
 if(m===9||fx==='pongal'||fx==='bhogi')o+=cane(206,420,-26,250)+cane(222,422,10,262)+cane(384,422,-12,258)+cane(398,420,26,248);
 if(fx==='bhogi')o+=[14,566].map(x=>Ln(`M${x} 200l-12 -26M${x} 200l2 -32M${x} 200l14 -24`,'#5a9a3a',4)+Ci(x-8,172,5,'#ffd23f')+Ci(x+10,174,5,'#fffdf2')).join('');
 /* the kolam: half drawn before dawn, worn by night */
 const bigK=m===8||['pongal','newyear','mattu','bhogi','deepavali','deepam'].includes(fx);
 if(fx==='gokul')o+=footprints();
 else o+=kolamArt(D,bigK,['pongal','newyear','mattu','deepavali'].includes(fx)||m===8&&D%3===0&&z>0,z===0?.62:0,[1,1,.95,.8,.75,.5][z]);
 /* lamps: only after dusk. Two at the door; many in Karthigai; everywhere on Deepam and Deepavali */
 if(z>=4){const L=[[234,416,1.150],[366,416,1.150]].concat(m===7||many?[[60,372,.9],[130,372,.9],[186,372,.9],[424,372,.9],[480,372,.9],[540,372,.9],[216,398,1],[384,398,1]]:[],many?[[20,416,1],[90,418,1],[160,418,1],[440,418,1],[510,418,1],[576,416,1],[228,384,.9],[372,384,.9],[830,342,.8],[930,342,.8],[980,342,.8],[190,470,1.3],[430,470,1.3],[250,500,1.4],[372,500,1.4]]:[],['pournami','newyear','golu','mattu','pongal'].includes(fx)?[[60,372,.9],[540,372,.9]]:[]);
  L.forEach(([x,y,s],i)=>{o+=agal(x,y,z===4||(many||m===7)&&i%3!==2,s)})}
 o+=streetLamp(z>=4||z===0);
 if(m!==10||fx)o+=bigTree(m===0?'neem':m===2?'mango':'other',rng(D*7));else o+=bigTree('neem',rng(D*7));
 if(many&&z===4&&fx==='deepavali')o+=rockets();
 if(fx==='uthiram')o+=pandal();
 if(fx==='gokul')o+=uriyadi();

 /* sunlight in the air behind the people */
 if(z===1&&!rain)o+=glow(738,215,330,.8,'#ffe6a0');
 if(z===3&&!rain)o+=glow(770,190,400,.75,'#ffb04a');
 if(z>0&&z<5&&!rain){const b=rng(D*31+z),X=640+b()*40,Y=34+b()*36;o+=Ln(reps(3+Math.floor(b()*4),i=>{const c=i+1>>1,x=X+c*17,y=Y+(i%2?-1:1)*c*7+b()*6;return`M${n1(x-8)} ${n1(y-3)}q5 -5 8 1.5q3 -6.5 8 -1.5`}),z===4?'!#2a1638':'!#2c3a50',2.2)}
 /* ---- the people who are out at this hour ---- */
 const F=[],add=(y,s)=>F.push([y,s]),TH=.66;
 const W=(x,y,f,q={})=>add(y,woman(x,y,q.s||HT(y),f,{c:sa(),b:sa(),sk:sk(),...q,hold:hold(q.h)+(q.hold||'')}));
 const M_=(x,y,f,q={})=>add(y,man(x,y,q.s||HT(y),f,{c:shr(),sk:sk(),...q,hold:hold(q.h)+(q.hold||'')}));
 const K=(x,y,f,q={})=>add(y,kid(x,y,q.s||HT(y),f,{c:sa(),b:sa(),sk:sk(),ribbon:sa(),...q,hold:hold(q.h)+(q.hold||'')}));
 const C=(x,y,f,q={})=>add(y,cow(x,y,(q.s||HT(y))*.98,f,q));
 const head2=[26,-166,20,-204],tray=[22,-136,34,-124],um=[22,-134,36,-118];
 const paati=(x=512)=>W(x,374,-1,{pose:'sit',s:TH,old:1,c:'#8a2a3a',b:'#f2e6d0'}),thatha=(x=436,h='paper')=>M_(x,374,1,{pose:'sit',s:TH,bare:1,old:1,elder:1,h,ra:h==='paper'?[26,-14,14,-20]:0,la:h==='paper'?[-22,-14,8,-10]:0});
 const lampLady=(x=408,y=440)=>{F.push([y,warm(.62,()=>woman(x,y,HT(y),-1,{c:sa(),b:sa(),sk:sk(),ra:tray,la:[-22,-134,6,-122],hold:hold('lamp')})+agal(x-37*HT(y),y-126*HT(y),1,.8))])};
 const tyre=El(74,-30,28,30,'none',` stroke="${T('#26242c')}" stroke-width="9"`)+El(74,-30,28,30,'none',` stroke="${T('#5a5866')}" stroke-width="1.5"`)+Ln('M36 -92L56 -52','#8a5a30',4);
 const ballUp=()=>add(1,Ci(700,316,12,G('r','#ff8a5a','#c4262e')));
 const leafFood=(x,y)=>Pa(`M${x-26} ${y}Q${x} ${y-10} ${x+26} ${y}Q${x} ${y+10} ${x-26} ${y}Z`,'#4c9a3c')+El(x,y-3,12,5,'#fffdf4');
 const fz={
  newyear:[()=>base[0](),()=>{W(480,452,1,{h:'plate',ra:tray,c:'#e8641b'});M_(610,462,-1,{c:'#fbf6ea',trim:'#c79a3a',ra:ARMS.wave});K(700,480,-1,{girl:1,c:'#d0245e',b:'#ffc21a'});K(780,470,-1,{h:'sweets',ra:[18,-78,18,-62]});thatha(130,'')},()=>{thatha(436,'');paati();K(640,480,-1,{h:'sweets',ra:[18,-78,18,-62]})},()=>{K(560,484,1,{girl:1,pose:'run'});K(740,476,-1,{pose:'run',h:'ball'});paati()},()=>{lampLady();K(620,484,-1,{girl:1});M_(720,470,-1)},null],
  pournami:[null,null,null,null,()=>{F.push([436,dinner()]);W(500,452,1,{pose:'sit',s:.9});M_(806,452,-1,{pose:'sit',s:.9});K(610,446,1,{girl:1,s:.78});K(700,446,-1,{s:.78})},()=>{F.push([436,dinner()]);W(500,452,1,{pose:'sit',s:.9});M_(806,452,-1,{pose:'sit',s:.9});K(660,444,-1,{girl:1,s:.78})}],
  perukku:[null,()=>{W(500,476,1,{pose:'walk',h:'rice',ra:tray});W(620,462,1,{pose:'walk',h:'pot',ra:tray});K(720,452,1,{girl:1,pose:'run'})},()=>{W(560,470,1,{pose:'walk',h:'rice',ra:tray});W(690,456,1,{pose:'walk',h:'pot',ra:tray})},()=>{paati();W(540,478,-1,{h:'rice',ra:tray});K(680,478,-1,{girl:1,pose:'run'})},null,null],
  amavasai:[null,()=>{M_(560,472,1,{bare:1,h:'rice',ra:tray,elder:1});add(420,leafFood(706,420)+crow(690,416,1.250,1)+crow(742,428,1.250,-1));add(430,crow(790,400,1,-1)+crow(650,300,.8,1))},()=>{add(420,leafFood(690,430)+crow(668,426,1.3,1)+crow(728,440,1.3,-1)+crow(776,408,1,-1));paati()},null,null,null],
  gokul:[null,()=>{add(374,At(472,374,.62,1,HOLD_POT()));K(560,484,-1,{c:'#ffc21a',b:'#ffc21a',ra:[20,-84,8,-106],hold:Ln('M-8 -110L34 -104','#8a5a2a',5)+Ln('M4 -138q2 -20 10 -24','#1f7a5a',6)+Ci(14,-162,4,'#1f4fc0')});W(700,466,-1,{h:'plate',ra:tray})},()=>{add(374,At(472,374,.62,1,HOLD_POT()));add(431,dog(640,430,.7,1))},()=>{K(600,490,1,{pose:'run',c:'#ffc21a',ra:[20,-120,26,-146]});K(730,486,-1,{pose:'run',ra:[20,-120,26,-146]});K(800,466,-1,{girl:1});paati()},()=>{lampLady();K(680,484,-1,{girl:1,pose:'run'});K(780,470,-1,{pose:'run'})},null],
  vinayagar:[null,()=>{add(374,vinayagar(478,374,.86));M_(610,470,-1,{bare:1,h:'plate',ra:tray,la:[-22,-134,6,-122]});K(720,482,-1,{la:[-8,-84,6,-88],ra:[20,-80,8,-88]});K(790,468,-1,{girl:1})},()=>add(374,vinayagar(478,374,.86)),()=>{add(374,vinayagar(478,374,.86));K(610,488,1,{pose:'run',h:'ball'});K(740,480,-1,{girl:1,pose:'run'})},()=>{add(374,warm(.6,()=>vinayagar(478,374,.86))+agal(420,374,1,.9)+agal(540,374,1,.9));W(640,468,-1,{h:'plate',ra:tray})},()=>add(374,vinayagar(478,374,.86))],
  golu:[null,()=>{paati();W(600,470,-1,{h:'basket',ra:head2,pose:'walk'})},()=>base[2](),()=>{W(560,476,-1,{pose:'walk',h:'plate',ra:tray});W(690,462,-1,{pose:'walk'});K(780,474,-1,{girl:1})},()=>{W(520,460,-1,{h:'plate',ra:tray});W(630,472,-1,{c:'#1f7a5a'});K(740,482,-1,{girl:1,c:'#ffc21a',b:'#d0245e'})},null],
  ayudha:[null,()=>{add(476,pujaCycle(640,476,HT(476)*.95));add(424,ashPumpkin(300,424,.8));M_(800,470,-1,{la:[-8,-134,10,-132],ra:[24,-134,12,-134]})},()=>{add(476,pujaCycle(640,476,HT(476)*.95));add(424,ashPumpkin(300,424,.8))},()=>{add(470,pujaCycle(700,470,HT(470)*.95));K(530,490,1,{pose:'run'})},()=>{add(476,pujaCycle(680,476,HT(476)*.95));lampLady()},null],
  deepavali:[null,()=>{add(400,scraps(D));K(520,484,1,{h:'sweets',ra:[18,-78,18,-62],c:'#7a2ea0',b:'#ffc21a'});K(610,494,-1,{girl:1,c:'#d0245e',b:'#2f8a3e'});M_(810,468,-1,{c:'#fbf6ea'});W(710,470,-1,{h:'plate',ra:tray,c:'#7a2ea0'})},()=>{add(400,scraps(D));thatha();K(600,490,1,{h:'sweets',ra:[18,-78,18,-62]})},()=>{add(400,scraps(D));K(560,488,1,{girl:1,pose:'run',h:''});K(740,480,-1,{pose:'run'});paati()},()=>{add(402,scraps(D));add(500,flowerpot(700,506));K(500,484,1,{h:'spark',ra:[24,-88,36,-94]});K(850,474,-1,{girl:1,h:'spark',ra:[24,-88,36,-94]});W(420,436,1,{c:'#c4262e'});M_(590,440,1,{c:'#fbf6ea'})},()=>{add(400,scraps(D));base[5]()}],
  deepam:[null,null,null,null,()=>{F.push([478,warm(.55,()=>woman(520,478,HT(478),-1,{c:'#7a2ea0',b:'#ffc21a',sk:SKIN[1],ra:tray,la:[-22,-134,6,-122],hold:hold('lamp')})+agal(520-37*HT(478),478-126*HT(478),1,1))]);F.push([462,warm(.5,()=>woman(680,462,HT(462),-1,{c:'#c4262e',b:'#1f7a5a',sk:SKIN[0],ra:tray,la:[-22,-134,6,-122],hold:hold('lamp')})+agal(680-37*HT(462),462-126*HT(462),1,.9))]);K(790,480,-1,{girl:1})},null],
  bhogi:[()=>{add(470,bonfire(640,470,1.050));K(510,492,1,{h:'drum',ra:[24,-90,40,-92],la:[10,-84,24,-94]});K(790,484,-1,{ra:[20,-86,32,-94],la:[-2,-84,20,-92]});W(850,452,-1,{ra:[22,-134,36,-128]});M_(430,446,1,{ra:[22,-134,36,-128]})},()=>{W(420,480,-1,{pose:'bend',s:.92});add(470,El(650,470,80,14,'#4a3c3c')+El(650,468,56,9,'#8a8084')+Ln('M640 462C628 440 652 424 640 400','#c8c0c8',7,op(.4)));K(770,480,-1,{girl:1})},()=>base[2](),()=>{K(590,490,1,{pose:'run',behind:tyre});K(730,480,-1,{h:'drum',ra:[24,-90,40,-92],la:[10,-84,24,-94]})},null,null],
  pongal:[()=>base[0](),()=>{add(478,pongalPot(630,480,1.1,1));W(500,472,1,{ra:[22,-136,36,-130],la:[-2,-134,22,-138],c:'#e8641b',b:'#1f7a5a'});M_(772,470,-1,{ra:ARMS.wave,la:[-28,-168,-38,-196],c:'#fbf6ea'});K(846,478,-1,{h:'cane',ra:[24,-88,30,-104]})},()=>{add(478,pongalPot(620,478,1.050,0));paati();K(760,482,-1,{girl:1,h:'cane',ra:[24,-88,30,-104]})},()=>{add(478,pongalPot(560,476,1,0));K(690,488,-1,{h:'cane',ra:[24,-88,30,-104]});K(800,474,-1,{girl:1,pose:'run'})},()=>{lampLady();K(640,484,-1,{h:'cane',ra:[24,-88,30,-104]})},null],
  mattu:[()=>base[0](),()=>{C(560,470,1,{deco:1});C(790,482,-1,{deco:2,c:'#c9a48a'});M_(440,480,1,{short:1,h:'stick',turban:'#c4262e',ra:[26,-134,32,-122]})},()=>{C(530,472,1,{deco:1});C(780,466,-1,{deco:2,c:'#c9a48a'})},()=>{C(660,474,-1,{deco:1});K(490,488,1,{ra:[22,-100,32,-116]});K(820,480,-1,{girl:1})},()=>{C(700,470,-1,{deco:1});lampLady()},null],
  kaanum:[null,()=>{M_(480,476,1,{pose:'walk',h:'tiffin',ra:[20,-134,20,-114]});W(590,468,1,{pose:'walk',ra:ARMS.swing});K(690,484,1,{girl:1,pose:'run',h:'balloon',ra:[24,-90,36,-94]});K(780,474,1,{pose:'run'})},()=>{W(700,460,1,{pose:'walk'});K(600,476,1,{h:'balloon',ra:[24,-90,36,-94],pose:'run'})},()=>{M_(720,470,-1,{pose:'walk',h:'tiffin',ra:[20,-134,20,-114]});W(830,460,-1,{pose:'walk'});K(600,486,-1,{girl:1,h:'balloon',ra:[24,-90,36,-94],pose:'run'});add(2,kite(560,90,'#e0246a',1,800,330))},null,null],
  pusam:[null,()=>{const q={bare:1,trim:'#e8641b',v:'#ffb81a',pose:'walk'};M_(490,482,1,{...q,behind:kavadi(),la:[-34,-150,-40,-166],ra:[34,-150,40,-166]});M_(640,462,1,{...q,ra:head2,mid:At(0,-86,1,1,HOLD_POT())});W(740,470,1,{pose:'walk',c:'#ffb81a',b:'#e8641b',h:'pot',ra:tray});M_(840,446,1,{...q,behind:kavadi(),la:[-34,-150,-40,-166],ra:[34,-150,40,-166]})},()=>{const q={bare:1,trim:'#e8641b',v:'#ffb81a',pose:'walk'};M_(560,478,1,{...q,behind:kavadi(),la:[-34,-150,-40,-166],ra:[34,-150,40,-166]});M_(740,456,1,{...q,ra:head2,mid:At(0,-86,1,1,HOLD_POT())})},null,null,null],
  magam:[null,()=>{M_(500,478,1,{pose:'walk',bare:1,trim:'#1f63b8'});W(620,466,1,{pose:'walk',h:'pot',ra:tray});K(720,474,1,{pose:'run'});K(790,452,1,{girl:1,pose:'run'})},()=>{W(600,472,-1,{pose:'walk',h:'pot',ra:tray});M_(730,462,-1,{pose:'walk',bare:1})},null,null,null],
  uthiram:[null,()=>{const y=468;M_(590,y,1,{c:'#fbf6ea',turban:'#ffd98a',mid:garland(-12,-156,12,-156,58,14,['#fff6dd','#e0246a'],5)});W(690,y,-1,{c:'#c4262e',b:'#ffc21a',mid:garland(-12,-156,12,-156,58,14,['#fff6dd','#e0246a'],5),ra:tray});add(480,nadas(480,480,HT(480),1,{c:'#fbf6ea',bare:1,sk:SKIN[2]}));W(796,472,-1,{h:'plate',ra:tray});K(850,484,-1,{girl:1})},()=>{W(600,466,1,{h:'plate',ra:tray});M_(700,470,-1,{c:'#fbf6ea'});K(780,484,-1,{girl:1,pose:'run'})},()=>{thatha();paati();K(640,486,1,{girl:1,pose:'run'})},()=>{lampLady();W(620,466,1);M_(720,470,-1,{c:'#fbf6ea'})},null]};
 function HOLD_POT(){return Pa('M-30 -22C-32 -48 -14 -52 -12 -58H12C14 -52 32 -48 30 -22C26 2 -26 2 -30 -22Z',G('h','#8a3a1e','#e88a5a','#b0502e'))+El(0,-60,16,6,'#fffdf4')+Ln('M-29 -28Q0 -18 29 -28','#fff6e4',2.5)}
 const base=[
  ()=>{F.push([478,warm(.32,()=>woman(420,486,.96,-1,{pose:'bend',c:'#d0245e',b:'#ffc21a',sk:SKIN[1]}))]);add(492,El(470,492,24,6,Fade('#1a0a22',.5))+Pa('M452 490C446 470 456 464 460 460H480C484 464 494 470 488 490Z',G('h','#8a5a16','#ffd97a','#b8822a'))+El(470,460,11,3,'#fffaf0'))},
  ()=>{thatha();add(374,At(494,374,.7,1,Pa('M-12 -4H12L9 0H-9Z',GOLD)+Pa('M-7 -18H7L5 -3H-5Z',G('h','#a8741e','#ffe08a'))+Ln('M-3 -24q-5 -8 0 -14t0 -14M4 -24q-4 -8 1 -14t0 -12','!#ffffff',2.5,op(.6))));add(484,milkman(620,484,HT(484)*.97,1,shr(),SKIN[0]));W(790,470,-1,{pose:'walk',h:m===1?'nungu':'basket',ra:head2});if(rain)W(380,474,1,{pose:'walk',h:'umbrella',ra:um})},
  ()=>{add(374,dog(500,373,.62,1));C(800,440,-1);W(620,474,-1,{pose:'walk',h:'umbrella',ra:um});add(376,waterPot(410,374,.72));if(m===1&&!rain)W(730,486,-1,{pose:'walk',h:'nungu',ra:head2})},
  ()=>{paati();if(rain){K(520,492,1,{ra:[24,-84,36,-74]});add(3,'');F.push([540,boats()]);K(700,484,-1,{girl:1,pose:'run'})}else{K(560,492,1,{pose:'run',behind:tyre,ra:[26,-94,36,-94]});K(700,476,1,{girl:1,ra:[22,-122,30,-144],la:[-22,-120,-8,-142]});ballUp();K(806,482,-1,{pose:'run',ra:[24,-116,34,-138],la:[6,-112,22,-138]})}},
  ()=>{C(600,474,-1);C(740,446,-1,{c:'#b98a6a'});M_(830,474,-1,{short:1,pose:'walk',h:'stick',turban:'#f3ead2',ra:[26,-134,32,-122]});lampLady(404,440);if(m===7)K(480,486,-1,{girl:1})},
  ()=>{add(474,dog(560,476,1.050,1));add(374,At(470,374,.66,1,Pa('M-92 -2C-96 -14 -80 -20 -60 -18C-20 -34 40 -34 96 -14L100 -2Z',Sh('#5a6ab0',.3))+Ln('M-40 -24C-30 -14 -30 -8 -34 -2M0 -29C8 -18 8 -8 4 -2M44 -26C50 -16 50 -8 46 -2',dk('#5a6ab0',.4),1.7)+Pa('M-104 -2C-108 -14 -96 -18 -78 -14L-72 -2Z','#efe6d6')+At(-88,-20,.95,1,head(SKIN[1],{awake:0,moust:1}),-82)))}];
 /* what belongs to the month on an ordinary day */
 if(!fx){
  if(m===11&&day)add(430,thanneer(700,428,.82));
  if(m===10)add(400,haystack(724,400,.78));
  if(m===5)add(446,tulasi(446,448,.8));
  if((m===2||m===0)&&day)add(374,mangoes(538,374,.62));
  if(m===9&&(z===0||z===3||z===5))C(z===3?860:800,z===3?430:436,-1,{});
  if(m===3){add(0,Ln('M566 214Q680 250 800 222','#6b4a22',1.7)+Pa(`M610 226Q650 238 690 238L${z===2?692:712} 306Q668 292 ${z===2?612:636} 300Z`,G('h','#c4245a','#ff6a8a'))+Pa(`M706 238L746 234L${z===2?748:768} 282L${z===2?708:730} 288Z`,G('h','#d79a12','#ffd98a')));if(z===3||z===1)add(1,kite(600,70,'#e0246a',1,560,360)+kite(700,40,'#1f8fe0',.85,820,350)+(z===3?kite(500,40,'#ffc21a',.7,560,360):''))}}
 const fn=fx&&fz[fx]&&fz[fx][z];(fn||base[z])();
 if(z===0)add(374,rooster(516,374,.8,1));
 F.sort((a,b)=>a[0]-b[0]).forEach(f=>o+=f[1]);

 /* ---- air and light over everything ---- */
 if(z===1&&!rain)o+=`<g style="mix-blend-mode:screen">${reps(6,i=>`<path d="M740 210L${-60+i*150} 551H${20+i*150}Z" fill="${Down('#fff0b8',.2,0)}"/>`)}</g>`;
 if(z===3)o+=glow(860,150,330,.45,'#ffb04a');
 if(z===4)o+=glow(705,292,330,.75,'#ff7a3a')+glow(300,300,230,.55,'#ffb347')+El(330,436,240,44,Fade('#ffb347',.6,.5),' style="mix-blend-mode:screen"');
 if(z===2&&!rain)o+=glow(660,20,330,.5,'#ffffff')+(m<=1||m===11?Ln(reps(7,i=>`M${560+i*44} ${352+i%3*7}q11 -5 22 0t22 0`),'!#ffffff',1.7,op(.45)):'');
 if(z===5)o+=glow(640,60,320,.35,'#7a94e8');
 if(z===0||(z===1&&(m===8||m===9)))o+=reps(z===0?4:3,i=>El([720,420,860,200][i],[318,372,392,404][i],[300,360,240,300][i],[26,22,24,18][i],Fade(z===0?'#cfc4e8':'#fff4e4',m===8?.85:.6,.6)));
 if(z===4&&!rain)o+=El(690,470,260,34,Fade('#ffa86a',.32,.6));
 if(rain){const q=rng(D*13+z);let a='',b='';for(let i=0;i<150;i++){const x=q()*1060,y=q()*560-10,l=18+q()*20,e=`M${n1(x)} ${n1(y)}l${n1(-l*.28)} ${n1(l)}`;i%3?a+=e:b+=e}
  o+=[[520,486,90],[700,520,120],[600,446,60],[860,500,80],[380,530,90]].map(([x,y,w])=>El(x,y,w,w*.13,G('v',z>=4?'#8a7a9a':'#b8c6d4','#e4eef4'),op(.55))+Ln(`M${x-w*.5} ${y}q10 -4 20 0M${x+w*.1} ${y+3}q12 -5 24 0`,'#ffffff',1.5,op(.7))).join('')+Ln(a,'!#e6eff8',1.2,op(.5))+Ln(b,'!#ffffff',1.9,op(.6))}
 const rim=[['#ffb8b0',.6],['#fff3c4',.85],['#ffffff',.6],['#ffe0a0',.95],['#ffa066',.85],['#a8c0ff',.6]][z],[rx,ry]=z===2?[-.6,2.2]:[-2.3,1];
 return`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1000 551" width="1000" height="551"><defs><filter id="rim" x="-5%" y="-5%" width="110%" height="110%" color-interpolation-filters="sRGB"><feOffset in="SourceAlpha" dx="${rx}" dy="${ry}" result="a"/><feComposite in="SourceAlpha" in2="a" operator="out" result="b"/><feFlood flood-color="${rim[0]}" flood-opacity="${rim[1]}"/><feComposite in2="b" operator="in" result="c"/><feMerge><feMergeNode in="SourceGraphic"/><feMergeNode in="c"/></feMerge></filter><filter id="sil" x="-10%" y="-10%" width="120%" height="120%" color-interpolation-filters="sRGB"><feColorMatrix values="0 0 0 0 .16 0 0 0 0 .06 0 0 0 0 .18 0 0 0 .36 0"/><feGaussianBlur stdDeviation="1.6"/></filter>${Object.values(DEF).map(d=>d[1]).join('')}</defs>${o}</svg>`}

/* ---- the sky is painted first, then the street is laid over it ---- */
const AIR=[['#1c1f55','#5a4a94','#d9789a','#ffc49a'],['#4f9fd8','#9fd4ea','#ffe9b8','#ffd08a'],['#1f7fd6','#5fb4ee','#bfe6fa','#eaf7ff'],['#4f8fc0','#a8c4c4','#ffd58a','#ff9f4a'],['#2a1a58','#7a2f78','#e8586a','#ffb05a'],['#040820','#0c1744','#1f3270','#4a62a4']];
const CLOUD=[[[120,90,160],[255,170,170],.75],[[214,206,220],[255,250,236],.85],[[196,216,236],[255,255,255],.95],[[226,150,120],[255,240,200],.85],[[110,50,110],[255,140,100],.85],[[30,42,96],[112,132,196],.5]];
const pics={},pic=u=>pics[u]||(pics[u]=new Promise(ok=>{const i=new Image;i.onload=()=>ok(i);i.onerror=()=>ok(null);i.src=u}));
/* soft clouds, lit from below at dawn and dusk and from above by day */
function clouds(seed,z){const w=250,h=84,c=document.createElement('canvas'),r=rng(seed*13+5),N=64,A=Float32Array.from({length:N*N},r),x=c.getContext('2d');c.width=w;c.height=h;const im=x.createImageData(w,h),[S,L,O]=CLOUD[z],cover=.36+.17*rng(seed+99)();
 const at=(a,b)=>{const i=Math.floor(a),j=Math.floor(b),s=a-i,t=b-j,u=s*s*(3-2*s),v=t*t*(3-2*t),g=(p,q)=>A[(p&63)+(q&63)*N];return(g(i,j)*(1-u)+g(i+1,j)*u)*(1-v)+(g(i,j+1)*(1-u)+g(i+1,j+1)*u)*v};
 const den=(X,y)=>{let n=0,a=.5,f=1;for(let o=0;o<5;o++){n+=a*at(X*f/34+o*7,y*f/13+o*3);a*=.5;f*=2}return n};const up=z===0||z===4?2.5:-2.5;
 for(let y=0;y<h;y++)for(let X=0;X<w;X++){const n=den(X,y),e=Math.max(0,Math.min(1,(n-(1-cover))/.16)),i=(y*w+X)*4;if(!e)continue;const l=Math.max(0,Math.min(1,.55+(n-den(X+1.5,y+up))*5));for(let k=0;k<3;k++)im.data[i+k]=S[k]+(L[k]-S[k])*l;im.data[i+3]=255*O*e*e*(3-2*e)}
 x.putImageData(im,0,0);return c}
function moon(x,X,Y,R,f){const g=x.createRadialGradient(X,Y,R*.8,X,Y,R*5.5),b=.42*(1-Math.abs(1-2*f))+.06;g.addColorStop(0,`rgba(255,240,196,${b})`);g.addColorStop(.35,`rgba(255,236,190,${b*.35})`);g.addColorStop(1,'rgba(255,240,196,0)');x.fillStyle=g;x.fillRect(X-R*6,Y-R*6,R*12,R*12);x.fillStyle='rgba(110,126,176,.28)';x.beginPath();x.arc(X,Y,R,0,7);x.fill();
 const lit=f<.5,k=Math.cos(2*Math.PI*f),q=Math.PI/2;x.fillStyle='#fff6d6';x.beginPath();x.arc(X,Y,R,-q,q,!lit);x.ellipse(X,Y,Math.abs(k)*R,R,0,q,-q,(k>0)===lit);x.fill();
 x.save();x.clip();x.fillStyle='rgba(206,184,140,.38)';[[-.3,-.35,.26],[.32,-.1,.2],[-.1,.35,.3],[.4,.45,.16]].forEach(([a,c,d])=>{x.beginPath();x.arc(X+a*R,Y+c*R,d*R,0,7);x.fill()});x.restore()}
const svgs={},artURL=(z,t)=>{const k=t+'-'+z;return svgs[k]||(svgs[k]='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(art(z,t)))};
async function scene(cv,z,t,s){const im=await pic(artURL(z,t));if(!im)return;const w=1000,h=551,K=s||1.3,x=cv.getContext('2d');cv.width=w*K;cv.height=h*K;x.scale(K,K);
 const H=310,D=Math.round(t/DAY),v=rng(D*17+3),g=x.createLinearGradient(0,0,0,H),wt=wet(t);AIR[z].forEach((c,i)=>g.addColorStop([0,.42,.8,1][i],c));x.fillStyle=g;x.fillRect(0,0,w,h);
 if((z===0||z>=4)&&!wt){const n=z===5?320:z===4?40:80;if(z===5){x.save();x.translate(560,90);x.rotate(-.5);x.scale(1,.2);const q=x.createRadialGradient(0,0,20,0,0,420);q.addColorStop(0,'rgba(150,170,240,.34)');q.addColorStop(1,'rgba(150,170,240,0)');x.fillStyle=q;x.fillRect(-500,-500,1000,1000);x.restore()}
  for(let i=0;i<n;i++){const a=v(),X=v()*w,Y=v()*H*(z===5?.92:.5);x.fillStyle=`rgba(255,${240+15*v()|0},${220+35*v()|0},${.3+.65*v()})`;x.beginPath();x.arc(X,Y,a>.93?2.3:a>.7?1.4:.9,0,7);x.fill()}}
 const [px,py]=[[748,96],[742,206],[728,56],[762,140],[750,104],[742,84]][z],sx=px+(v()-.5)*30,sy=py+(v()-.5)*12;
 if(z>0&&z<4){const c=['','255,240,190','255,255,240','255,214,130'][z],R=[0,24,20,28][z],q=x.createRadialGradient(sx,sy,0,sx,sy,z===2?170:340);q.addColorStop(0,`rgba(${c},.95)`);q.addColorStop(.22,`rgba(${c},.42)`);q.addColorStop(1,`rgba(${c},0)`);x.fillStyle=q;x.fillRect(0,0,w,h);x.fillStyle=['','#fffbe6','#ffffff','#fff0bc'][z];x.beginPath();x.arc(sx,sy,R,0,7);x.fill()}
 x.imageSmoothingQuality='high';x.drawImage(clouds(D,z),0,0,w,H*.92);
 if(z===0||z>=4)moon(x,sx,sy,z===5?25:21,phase(t+(z?22:4)*36e5));
 if(z===0){const q=x.createRadialGradient(700,190,0,700,190,20);q.addColorStop(0,'#fff');q.addColorStop(.2,'rgba(255,250,230,.6)');q.addColorStop(1,'rgba(255,250,230,0)');x.fillStyle=q;x.fillRect(676,166,48,48)}
 if(wt){x.fillStyle=z>=4?'rgba(40,44,70,.55)':'rgba(112,126,146,.62)';x.fillRect(0,0,w,H+20)}x.drawImage(im,0,0,w,h)}

/* ---- what the app calls ----
   o: z hour 0-5, t the day (UTC midnight, ms), m month, d day, fest, muh, k pixels per unit */
self.naal={async paint(o){let u='';try{SPEC=o;const c=document.createElement('canvas');await scene(c,o.z,o.t,o.k);u=c.toDataURL('image/webp',.92);if(u.length<5000)u=''}catch(e){u=''}self.Naal&&Naal.painted(u);return u}};
})();
