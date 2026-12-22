// Licht nach Uhrzeit und Monat (Sonnenzeiten ungefähr wie in Österreich)
const RISE=[7.7,7.1,6.2,6.2,5.3,4.9,5.1,5.8,6.5,7.2,7,7.6],SET=[16.4,17.1,17.9,19.6,20.3,20.9,20.8,20.1,19.1,18.1,16.3,16];
const hex=c=>[1,3,5].map(i=>parseInt(c.substr(i,2),16)),col=(a,b,t)=>{const p=hex(a),q=hex(b);return'#'+p.map((v,i)=>Math.round(mix(v,q[i],t)).toString(16).padStart(2,'0')).join('')},step=(a,b,v)=>{v=clamp((v-a)/(b-a),0,1);return v*v*(3-2*v)};
let stamp=-1,night=0,dusk=0,season=0;
const tone=c=>col(col(c,'#ff9a5a',dusk*.13),'#1d2a63',night*.40); // Licht der Tageszeit
function sky(){const h=HOUR(),m=MONTH(),r=RISE[m],s=SET[m];night=1-step(r-.8,r+.5,h)*(1-step(s-.4,s+1,h));dusk=clamp(Math.exp(-(((h-r)/.75)**2))+Math.exp(-(((h-s)/.8)**2)),0,1);season=m<2||m>10?0:m<5?1:m<8?2:3;stamp=Math.floor(h*6)+m*1000}
