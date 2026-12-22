// Gemeinsamer Unterbau: Leinwand in Displaygröße, höchstens rund 40 Bilder pro Sekunde, Antippen, Uhrzeit.
const C=document.getElementById('c'),X=C.getContext('2d'),TAU=Math.PI*2;let W=0,H=0,S=1;
const rnd=(a,b)=>a+Math.random()*(b-a),clamp=(v,a,b)=>Math.max(a,Math.min(b,v)),mix=(a,b,t)=>a+(b-a)*t;
const Q=new URLSearchParams(location.search),HOUR=()=>Q.has('h')?+Q.get('h'):new Date().getHours()+new Date().getMinutes()/60,MONTH=()=>Q.has('m')?+Q.get('m'):new Date().getMonth();
function layer(w,h,f){const c=document.createElement('canvas');c.width=Math.max(1,Math.round(w));c.height=Math.max(1,Math.round(h));f(c.getContext('2d'),c.width,c.height);return c}
function resize(){const r=Math.min(devicePixelRatio||1,2.82),w=innerWidth||976,h=innerHeight||w*596/976;C.style.width=w+'px';C.style.height=h+'px';W=C.width=Math.round(w*r);H=C.height=Math.round(h*r);S=H/596;setup()}
let last=0,T=0,taps=0;const HOLD=Q.has('hold'),cyc=n=>taps++%n,ease=t=>{t=clamp(t,0,1);return t*t*(3-2*t)},env=(t,d,a=.2,b=.35)=>t<0||t>d?0:Math.min(1,t/(d*a),(d-t)/(d*b));
function loop(ms){requestAnimationFrame(loop);if(HOLD||ms-last<22)return;const dt=Math.min(.05,(ms-last)/1000);last=ms;T+=dt;draw(T,dt)}
addEventListener('click',e=>{const r=C.getBoundingClientRect();tap((e.clientX-r.left)/r.width*W,(e.clientY-r.top)/r.height*H)});
addEventListener('resize',resize);
// Bausteine, die mehrere Szenen brauchen
function glowAt(x,y,r,c,a){const q=X.createRadialGradient(x,y,0,x,y,r);q.addColorStop(0,`rgba(${c},${a})`);q.addColorStop(.35,`rgba(${c},${a*.32})`);q.addColorStop(1,`rgba(${c},0)`);X.fillStyle=q;X.fillRect(x-r,y-r,r*2,r*2)}
function streak(x,y,a,l,w,f,c='150,185,255'){const x0=x-Math.cos(a)*l,y0=y-Math.sin(a)*l,q=X.createLinearGradient(x,y,x0,y0);q.addColorStop(0,`rgba(255,255,255,${f})`);q.addColorStop(.2,`rgba(${c},${.6*f})`);q.addColorStop(1,`rgba(${c},0)`);X.strokeStyle=q;X.lineWidth=w;X.lineCap='round';X.beginPath();X.moveTo(x0,y0);X.lineTo(x,y);X.stroke()}
