// v3: richer rendering — textures, lighting, body art per pedal family
function h(s){let x=2166136261;for(const c of s){x^=c.charCodeAt(0);x=Math.imul(x,16777619)}return x>>>0}
const PAL=['#2f8f4e','#e6c229','#c0392b','#2c6fbb','#e67e22','#8e44ad','#16a085','#d35400','#6c7a89','#b03a48','#3b5bdb','#232326','#e8e3d6','#c2185b'];
const KEY=[[/sansamp/i,'#2b2b2e'],[/green|tube screamer|ts-/i,'#2f8f4e'],[/yellow/i,'#e6c229'],[/blue|bluesbreaker|sustainer/i,'#2c6fbb'],[/red|crunch/i,'#c0392b'],[/orange|tang/i,'#e67e22'],[/purple|rebel/i,'#8e44ad'],[/ocd|force|pristine|white/i,'#ece8dc'],[/black|zen/i,'#232326'],[/big muff|big pie|silver|steel/i,'#b9bcc0'],[/gold|xotic|affinity/i,'#c9a227'],[/pink|ekopress|sweet/i,'#e0489a'],[/fuzz face|face fuzz/i,'#c0392b'],[/ross|comprosso/i,'#6d7f87'],[/keeley|comparoma/i,'#d8d4cc']];
function color(m){for(const [r,c] of KEY) if(r.test(m.n+' '+m.r)) return c; return PAL[h(m.n)%PAL.length]}
function rgb(c){const n=parseInt(c.slice(1),16);return [n>>16,n>>8&255,n&255]}
function shade(c,f){const [r,g,b]=rgb(c);const k=v=>Math.max(0,Math.min(255,Math.round(f<0?v*(1+f):v+(255-v)*f)));return '#'+[k(r),k(g),k(b)].map(v=>v.toString(16).padStart(2,'0')).join('')}
function light(c){const [r,g,b]=rgb(c);return (r*.3+g*.59+b*.11)>150}
const FONTS=['Roboto:900','Black Ops One','Righteous','Pacifico','Bungee','Oswald:600'];
function fnt(m){return FONTS[h(m.n+'f')%FONTS.length]}
function label(t,x,y,w,size,col,f,extra=''){const fam=f.split(':')[0],wt=f.split(':')[1]||400;return `<text x="${x}" y="${y}" fill="${col}" font-family="${fam}" font-weight="${wt}" font-size="${size}" text-anchor="middle" textLength="${Math.min(w,t.length*size*.62)}" lengthAdjust="spacingAndGlyphs" ${extra}>${t}</text>`}
// shared defs (filters, gradients)
const DEFS=`<defs>
<filter id="brushed" x="0" y="0" width="1" height="1"><feTurbulence type="fractalNoise" baseFrequency="0.02 0.9" numOctaves="2" seed="3"/><feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0 0 0 .18 0"/><feComposite in2="SourceGraphic" operator="in"/></filter>
<filter id="tolex" x="0" y="0" width="1" height="1"><feTurbulence type="fractalNoise" baseFrequency="1.6" numOctaves="2" seed="7"/><feColorMatrix values="0 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 .55 0"/><feComposite in2="SourceGraphic" operator="in"/></filter>
<filter id="fabric" x="0" y="0" width="1" height="1"><feTurbulence type="turbulence" baseFrequency="0.9" numOctaves="1" seed="2"/><feColorMatrix values="0 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 .35 0"/><feComposite in2="SourceGraphic" operator="in"/></filter>
<filter id="grain" x="0" y="0" width="1" height="1"><feTurbulence type="fractalNoise" baseFrequency="0.04 0.6" numOctaves="3" seed="9"/><feColorMatrix values="0 0 0 0 .25  0 0 0 0 .12  0 0 0 0 .03  0 0 0 .45 0"/><feComposite in2="SourceGraphic" operator="in"/></filter>
<filter id="drop" x="-20%" y="-20%" width="140%" height="150%"><feGaussianBlur in="SourceAlpha" stdDeviation="2.2"/><feOffset dy="2.5"/><feComponentTransfer><feFuncA type="linear" slope=".7"/></feComponentTransfer><feMerge><feMergeNode/><feMergeNode in="SourceGraphic"/></feMerge></filter>
<filter id="glow"><feGaussianBlur stdDeviation="1.4"/><feMerge><feMergeNode/><feMergeNode in="SourceGraphic"/></feMerge></filter>
<linearGradient id="gloss" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".38"/><stop offset=".35" stop-color="#fff" stop-opacity=".06"/><stop offset=".7" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".35"/></linearGradient>
<linearGradient id="side" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#000" stop-opacity=".35"/><stop offset=".12" stop-color="#000" stop-opacity="0"/><stop offset=".88" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".35"/></linearGradient>
<radialGradient id="chrome" cx=".38" cy=".32" r=".75"><stop offset="0" stop-color="#ffffff"/><stop offset=".35" stop-color="#c9ccd0"/><stop offset=".7" stop-color="#6d7075"/><stop offset="1" stop-color="#2b2c2e"/></radialGradient>
<linearGradient id="chromeBar" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#f2f3f4"/><stop offset=".45" stop-color="#a7abb0"/><stop offset=".55" stop-color="#8b8f94"/><stop offset="1" stop-color="#d9dbde"/></linearGradient>
<radialGradient id="knobTop" cx=".4" cy=".35" r=".7"><stop offset="0" stop-color="#4a4a4e"/><stop offset="1" stop-color="#0d0d0e"/></radialGradient>
<radialGradient id="cap" cx=".4" cy=".35" r=".7"><stop offset="0" stop-color="#5a5a5a"/><stop offset=".6" stop-color="#1c1c1c"/><stop offset="1" stop-color="#050505"/></radialGradient>
</defs>`;
function knob(x,y,r=3.4,col='#151517'){return `<circle cx="${x}" cy="${y+.9}" r="${r+.6}" fill="#000" opacity=".45"/><circle cx="${x}" cy="${y}" r="${r+.4}" fill="url(#chrome)"/><circle cx="${x}" cy="${y}" r="${r*.8}" fill="url(#knobTop)"/><line x1="${x}" y1="${y}" x2="${x+r*.55}" y2="${y-r*.55}" stroke="#eee" stroke-width=".8" stroke-linecap="round"/>`}
function footswitch(x,y,r=9){const pts=[...Array(6)].map((_,i)=>{const a=i*Math.PI/3+Math.PI/6;return `${x+Math.cos(a)*r*1.15},${y+Math.sin(a)*r*1.15}`}).join(' ');return `<polygon points="${pts}" fill="url(#chrome)" stroke="#222" stroke-width=".5" filter="url(#drop)"/><circle cx="${x}" cy="${y}" r="${r*.78}" fill="url(#chrome)" stroke="#444" stroke-width=".5"/><circle cx="${x}" cy="${y}" r="${r*.5}" fill="none" stroke="#fff" stroke-opacity=".5" stroke-width=".7"/><ellipse cx="${x-r*.25}" cy="${y-r*.3}" rx="${r*.3}" ry="${r*.15}" fill="#fff" opacity=".6"/>`}
function led(x,y,on='#ff3b30'){return `<circle cx="${x}" cy="${y}" r="2.6" fill="#222"/><circle cx="${x}" cy="${y}" r="1.7" fill="${on}" filter="url(#glow)"/><circle cx="${x-.5}" cy="${y-.5}" r=".6" fill="#fff" opacity=".8"/>`}
function screws(x0,y0,x1,y1){return [[x0,y0],[x1,y0],[x0,y1],[x1,y1]].map(([x,y])=>`<circle cx="${x}" cy="${y}" r="1.4" fill="url(#chrome)"/><line x1="${x-.9}" y1="${y}" x2="${x+.9}" y2="${y}" stroke="#333" stroke-width=".4"/>`).join('')}
// body art by pedal family (our own motifs)
function art(m,c){const s=(m.n+' '+m.r+' '+m.m).toLowerCase(),L=light(c),ink=L?shade(c,-.45):shade(c,.45),ink2=L?shade(c,-.25):shade(c,.25);
 if(/chorus|liquid/.test(s)) return [0,1,2].map(i=>`<path d="M16 ${58+i*4} q8 -6 17 0 t17 0 t17 0 t17 0" stroke="${i%2?ink:ink2}" stroke-width="1.4" fill="none" opacity=".8"/>`).join('');
 if(/flang/.test(s)) return [0,1,2,3,4].map(i=>`<path d="M${18+i*2} 84 Q50 ${40+i*4} ${82-i*2} 84" stroke="${ink}" stroke-width="1" fill="none" opacity=".7"/>`).join('');
 if(/phas|vibe|rotary|revolv/.test(s)) return [10,16,22,28].map((r,i)=>`<circle cx="50" cy="68" r="${r}" fill="none" stroke="${i%2?ink:ink2}" stroke-width="1.2" stroke-dasharray="${4+i*2} 3" opacity=".7"/>`).join('');
 if(/trem|pulse|vibrato/.test(s)) return `<path d="M14 66 l6 -8 l6 8 l6 -8 l6 8 l6 -8 l6 8 l6 -8 l6 8 l6 -8 l6 8 l6 -8" stroke="${ink}" stroke-width="1.4" fill="none" opacity=".75"/>`;
 if(/delay|echo|dly/.test(s)) return [14,10,7,4.5].map((r,i)=>`<circle cx="${34+i*12}" cy="66" r="${r}" fill="none" stroke="${ink}" stroke-width="1.3" opacity="${.9-i*.18}"/>`).join('');
 if(/rvb|plate|spring|hall|room|studio|club|concert|arena|shimmer|cloud|verb/.test(s)) return `<path d="M14 84 L32 60 L42 72 L56 52 L86 84 Z" fill="${ink}" opacity=".35"/><path d="M14 84 L32 60 L42 72 L56 52 L86 84" stroke="${ink}" stroke-width="1" fill="none" opacity=".7"/><circle cx="70" cy="56" r="4" fill="${ink2}" opacity=".6"/>`;
 if(/fuzz|muff|pie/.test(s)) return [...Array(9)].map((_,i)=>{const a=i*40*Math.PI/180;return `<line x1="${50+Math.cos(a)*9}" y1="${68+Math.sin(a)*9}" x2="${50+Math.cos(a)*17}" y2="${68+Math.sin(a)*17}" stroke="${ink}" stroke-width="1.6" stroke-linecap="round" opacity=".7"/>`}).join('');
 if(/drive|od|overdrive|scream|blues|clipper|dist|crunch|metal|shred|lead|grinder|hammer/.test(s)) return `<path d="M26 86 C24 74 34 72 32 62 C40 68 40 74 44 76 C44 66 50 62 48 52 C58 60 60 70 58 78 C62 74 64 70 64 64 C72 72 74 80 70 86 Z" fill="${ink}" opacity=".4"/>`;
 if(/comp|sustain|squeez|limit|gate/.test(s)) return [0,1,2,3,4,5,6].map(i=>{const hgt=[18,14,11,9,9,9,9][i];return `<rect x="${22+i*8.4}" y="${84-hgt}" width="5" height="${hgt}" rx="1" fill="${ink}" opacity=".55"/>`}).join('')+`<line x1="18" y1="${75}" x2="82" y2="75" stroke="${ink2}" stroke-dasharray="2 2" stroke-width=".8"/>`;
 if(/boost|ranger|enhanc/.test(s)) return `<path d="M50 54 L64 70 H56 V86 H44 V70 H36 Z" fill="${ink}" opacity=".45"/>`;
 if(/octa|pitch|harmon|detune|shift|tune|vocal/.test(s)) return `<path d="M36 82 v-20 l16 -4 v20" stroke="${ink}" stroke-width="1.6" fill="none" opacity=".7"/><ellipse cx="33" cy="82" rx="4" ry="3" fill="${ink}" opacity=".7"/><ellipse cx="49" cy="78" rx="4" ry="3" fill="${ink}" opacity=".7"/>`;
 if(/filter|pass|notch|peak|shelf|vcf|envelope|crier|touch/.test(s)) return `<path d="M14 82 C30 82 36 56 50 56 C64 56 70 82 86 82" stroke="${ink}" stroke-width="1.6" fill="none" opacity=".7"/>`;
 return `<circle cx="50" cy="68" r="14" fill="none" stroke="${ink}" stroke-width="1.2" opacity=".5"/>`}
function stompBody(m,c,x,y,w,hh,rx){return `<g filter="url(#drop)"><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="${rx}" fill="${c}"/></g>
 <rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="${rx}" fill="#fff" filter="url(#brushed)" opacity=".6"/>
 <rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="${rx}" fill="url(#side)"/><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="${rx}" fill="url(#gloss)"/>
 <rect x="${x+.6}" y="${y+.6}" width="${w-1.2}" height="${hh-1.2}" rx="${rx-.5}" fill="none" stroke="#fff" stroke-opacity=".25" stroke-width=".8"/>`}
function visor(m,c,x,y,w,hh){const style=h(m.n+'v')%3;const t=m.n.replace(/ (M|S|HQ)$/,'').toUpperCase();const f=fnt(m);const fs=Math.min(11,(w-6)/Math.max(6,t.length)*1.7);
 if(style==0) return `<rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="#0c0c0e" stroke="#000"/><rect x="${x}" y="${y}" width="${w}" height="${hh/2}" rx="1.5" fill="#fff" opacity=".07"/>${label(t,x+w/2,y+hh*.68,w-6,fs,light(c)?shade(c,-.1):shade(c,.55),f,'filter="url(#glow)"')}`;
 if(style==1) return `<rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="url(#chromeBar)" stroke="#555" stroke-width=".5"/>${label(t,x+w/2,y+hh*.7,w-6,fs,'#1a1a1a',f)}`;
 return label(t,x+w/2,y+hh*.72,w-4,fs*1.15,light(c)?'#1b1b1b':'#ffffff',f,`stroke="${light(c)?'#fff':'#000'}" stroke-width=".35" paint-order="stroke"`)}
function stomp(m){const c=color(m);const knobs=/4/.test(m.r)?4:(h(m.n)%2?3:2);let k='';const xs=knobs==2?[38,62]:knobs==3?[32,50,68]:[28,42,58,72];for(const x of xs)k+=knob(x,22);
 return stompBody(m,c,14,7,72,84,6)+art(m,c)+k+led(76,14)+visor(m,c,20,32,60,15)+footswitch(50,74,8.5)+screws(18,11,82,87)}
function fuzzface(m){const c=color(m);return `<g filter="url(#drop)"><circle cx="50" cy="52" r="39" fill="${c}"/></g><circle cx="50" cy="52" r="39" fill="#fff" filter="url(#brushed)" opacity=".6"/><circle cx="50" cy="52" r="39" fill="url(#gloss)"/><circle cx="50" cy="52" r="37.5" fill="none" stroke="#fff" stroke-opacity=".3"/>
 ${knob(35,30,4.6)}${knob(65,30,4.6)}<path d="M30 46 Q50 38 70 46" stroke="#fff" stroke-width="2.2" fill="none" opacity=".85"/>${label(m.n.toUpperCase(),50,60,46,10,'#fff',fnt(m),'stroke="#000" stroke-width=".4" paint-order="stroke"')}${footswitch(50,76,7.5)}`}
function muff(m){const c=color(m);return stompBody(m,c,6,15,88,74,3)+knob(24,28,5)+knob(50,28,5)+knob(76,28,5)+`<rect x="12" y="40" width="76" height="17" fill="#c0392b"/><rect x="12" y="40" width="76" height="8" fill="#fff" opacity=".12"/>`+label(m.n.toUpperCase(),50,53.2,68,12.5,'#111',fnt(m))+led(84,20)+footswitch(50,73,8)}
function graphic(m){const c=color(m);let sl='';const n=/7/.test(m.n)?7:/para/i.test(m.n)?4:6;const sp=58/(n-1);for(let i=0;i<n;i++){const y=30+((h(m.n+i)%14)-7);const x=21+i*sp;sl+=`<rect x="${x-1}" y="19" width="2" height="25" rx="1" fill="#050505"/><rect x="${x-3.2}" y="${y-2}" width="6.4" height="4" rx=".8" fill="url(#chromeBar)" stroke="#333" stroke-width=".3"/>`}
 return stompBody(m,c,14,7,72,84,6)+`<rect x="17" y="15" width="66" height="33" rx="2" fill="#000" opacity=".45"/>`+sl+visor(m,c,20,51,60,11)+footswitch(50,76,8)+led(76,64)}
function stompFor(m){const s=m.n+' '+m.r;if(/fuzz face|face fuzz/i.test(s))return fuzzface(m);if(/big muff|big pie/i.test(s))return muff(m);if(/graphic|guitar eq|bass eq|v-eq|para eq/i.test(s))return graphic(m);return stomp(m)}
function wah(m){const c=/clay|voxy|cry|bass|petrus/i.test(m.n)?'#26262a':color(m);
 return `<g filter="url(#drop)"><path d="M22 90 L27 14 Q29 8 36 8 H64 Q71 8 73 14 L78 90 Z" fill="${c}"/></g><path d="M22 90 L27 14 Q29 8 36 8 H64 Q71 8 73 14 L78 90 Z" fill="#fff" filter="url(#brushed)" opacity=".5"/><path d="M22 90 L27 14 Q29 8 36 8 H64 Q71 8 73 14 L78 90 Z" fill="url(#side)"/>
 <path d="M30 14 H70 L73 64 H27 Z" fill="#141416"/>${[...Array(10)].map((_,i)=>`<rect x="${30.5-i*.15}" y="${18+i*4.4}" width="${39+i*.3}" height="2.2" rx="1" fill="#2c2c30"/><rect x="${30.5-i*.15}" y="${18+i*4.4}" width="${39+i*.3}" height=".7" fill="#4a4a50"/>`).join('')}
 <rect x="29" y="68" width="42" height="15" rx="1.5" fill="${light(c)?'#1a1a1a':'url(#chromeBar)'}"/>${label(m.n.replace(/\+$/,'').toUpperCase(),50,79,36,9,light(c)?'#eee':'#1a1a1a',fnt(m))}`}
const TOLEX={bogner:['#141414','basket'],tweed:['#c9a45c','tweed'],black:['#1c1c1e','silver'],brown:['#6b4a2e','wheat'],silver:['#d4d6d9','silver'],vox:['#1f1f20','diamond'],marshall:['#141414','basket'],mesa:['#151515','mesh'],orange:['#e07a1f','basket'],def:['#2a2a2c','basket']};
function family(m){const s=(m.n+' '+m.r).toLowerCase();if(/tweed|twd/.test(s))return'tweed';if(/brown/.test(s))return'brown';if(/silver/.test(s))return'silver';if(/black|blackface/.test(s))return'black';if(/vox/.test(s))return'vox';if(/marsh|uk|jcm|jtm/.test(s))return'marshall';if(/mesa|messe|rector|recti/.test(s))return'mesa';if(/orange|tang/.test(s))return'orange';return'def'}
function grille(id,kind){const p={tweed:`<pattern id="${id}" width="4" height="4" patternUnits="userSpaceOnUse"><rect width="4" height="4" fill="#5a3a2a"/><path d="M0 4L4 0" stroke="#86593a" stroke-width="1.4"/></pattern>`,
 silver:`<pattern id="${id}" width="2.6" height="2.6" patternUnits="userSpaceOnUse"><rect width="2.6" height="2.6" fill="#2e2e30"/><path d="M0 1.3H2.6M1.3 0V2.6" stroke="#a8a8aa" stroke-width=".55"/></pattern>`,
 wheat:`<pattern id="${id}" width="3" height="3" patternUnits="userSpaceOnUse"><rect width="3" height="3" fill="#8a6a4a"/><path d="M0 1.5H3" stroke="#b9936a" stroke-width=".8"/></pattern>`,
 diamond:`<pattern id="${id}" width="6" height="6" patternUnits="userSpaceOnUse"><rect width="6" height="6" fill="#4a3426"/><path d="M0 3L3 0L6 3L3 6Z" fill="none" stroke="#9a7a52" stroke-width=".8"/></pattern>`,
 basket:`<pattern id="${id}" width="4" height="4" patternUnits="userSpaceOnUse"><rect width="4" height="4" fill="#232323"/><path d="M0 2H4M2 0V4" stroke="#4e4e4e" stroke-width="1.2"/></pattern>`,
 mesh:`<pattern id="${id}" width="5" height="5" patternUnits="userSpaceOnUse"><rect width="5" height="5" fill="#1d1d1d"/><path d="M0 2.5L2.5 0L5 2.5L2.5 5Z" fill="none" stroke="#9a9a9a" stroke-width=".7"/></pattern>`};return p[kind]}
function cabinet(m,f,id,x,y,w,hh,inner){const [tol,gk]=TOLEX[f];return `<defs>${grille(id,gk)}<radialGradient id="${id}v" cx=".5" cy=".45" r=".7"><stop offset=".55" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".55"/></radialGradient></defs>
 <g filter="url(#drop)"><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="5" fill="${tol}"/></g><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="5" fill="#fff" filter="url(#${f=='tweed'?'fabric':'tolex'})" opacity=".9"/>
 <rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="5" fill="url(#gloss)" opacity=".7"/><rect x="${x+.7}" y="${y+.7}" width="${w-1.4}" height="${hh-1.4}" rx="4.4" fill="none" stroke="${f=='tweed'?'#7a5a2a':'#fff'}" stroke-opacity=".35"/>${inner}`}
function grillePanel(id,x,y,w,hh,spk){return `<rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="url(#${id})"/><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="#fff" filter="url(#fabric)" opacity=".6"/>${spk}<rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="url(#${id}v)"/><rect x="${x}" y="${y}" width="${w}" height="${hh}" rx="1.5" fill="none" stroke="#000" stroke-opacity=".6" stroke-width="1.2"/>`}
// heads with a look of their own: Mesa Rectifier (diamond plate), Mesa Mark (chrome panel + graphic EQ),
// ENGL (brushed aluminium face), Diezel (wide blue or silver panel)
function brand(m){const s=(m.n+' '+m.r).toLowerCase();if(/rector|rectifier/.test(s))return'recto';if(/diezel|dizzle/.test(s))return'diezel';if(/engl/.test(s))return'engl';if(/mark |mark ii|petrus|jp-2c|bass 400|messe/.test(s))return'mark';return null}
const PLATE=`<pattern id="dplate" width="6" height="6" patternUnits="userSpaceOnUse"><rect width="6" height="6" fill="#b9bdc2"/><path d="M1 2.2 l1.6 -1.2 M4 5.2 l1.6 -1.2" stroke="#f4f5f6" stroke-width="1.1" stroke-linecap="round"/><path d="M1.2 2.6 l1.6 -1.2 M4.2 5.6 l1.6 -1.2" stroke="#6d7075" stroke-width=".6" stroke-linecap="round"/></pattern>`;
function headShell(m,id,inner){return `<defs>${PLATE}<pattern id="${id}g" width="2.4" height="2.4" patternUnits="userSpaceOnUse"><rect width="2.4" height="2.4" fill="#141414"/><circle cx="1.2" cy="1.2" r=".55" fill="#2c2c2e"/></pattern></defs>
 <g filter="url(#drop)"><rect x="5" y="24" width="90" height="56" rx="4" fill="#161617"/></g><rect x="5" y="24" width="90" height="56" rx="4" fill="#fff" filter="url(#tolex)"/><rect x="5" y="24" width="90" height="56" rx="4" fill="url(#gloss)" opacity=".6"/>
 <rect x="38" y="17" width="24" height="7" rx="3" fill="#0e0e0e"/><rect x="38" y="17" width="24" height="2" rx="1" fill="#555"/>${inner}`}
function chromeKnobs(n,x0,x1,y,r,top){return [...Array(n)].map((_,i)=>{const x=x0+(x1-x0)*i/(n-1);return `<circle cx="${x}" cy="${y+.6}" r="${r+.3}" fill="#000" opacity=".5"/><circle cx="${x}" cy="${y}" r="${r}" fill="${top||'url(#chrome)'}"/>`}).join('')}
function special(m,b){const id='s'+h(m.n);const nm=m.n.split(' ').slice(0,2).join(' ');
 if(b=='recto') return headShell(m,id,`<rect x="9" y="28" width="82" height="26" rx="2" fill="url(#dplate)"/><rect x="9" y="28" width="82" height="26" rx="2" fill="url(#gloss)" opacity=".5"/><rect x="27" y="34" width="46" height="13" rx="2" fill="#0d0d0d" stroke="#888" stroke-width=".6"/>${label(nm,50,43.5,40,8.5,'#e8e8e8','Black Ops One')}
  <rect x="9" y="56" width="82" height="20" rx="1.5" fill="url(#chromeBar)"/>${chromeKnobs(9,15,85,61.5,2.1,'url(#knobTop)')}${chromeKnobs(9,15,85,70,2.1,'url(#knobTop)')}<circle cx="88" cy="58.5" r=".8" fill="#ff3a2a" filter="url(#glow)"/>`);
 if(b=='mark') return headShell(m,id,`<rect x="9" y="28" width="82" height="17" rx="1.5" fill="#0c0c0c"/>${chromeKnobs(6,15,58,36.5,2.4)}${[...Array(5)].map((_,i)=>{const x=65+i*5.2,y=36+((h(m.n+i)%6)-3);return `<rect x="${x-.5}" y="30" width="1" height="12" fill="#333"/><rect x="${x-1.8}" y="${y-1.2}" width="3.6" height="2.4" rx=".5" fill="url(#chromeBar)"/>`}).join('')}
  <rect x="9" y="48" width="82" height="28" rx="1.5" fill="url(#${id}g)"/><rect x="31" y="55" width="38" height="12" rx="6" fill="url(#chromeBar)"/>${label(nm,50,63.8,32,7.5,'#111','Pacifico')}`);
 if(b=='engl') return headShell(m,id,`<rect x="9" y="28" width="82" height="22" rx="1.5" fill="#c9ccd0"/><rect x="9" y="28" width="82" height="22" rx="1.5" fill="#fff" filter="url(#brushed)"/><rect x="9" y="28" width="82" height="8" fill="#fff" opacity=".18"/>${chromeKnobs(7,15,85,40,2.5,'url(#knobTop)')}${[18,30,42].map(x=>`<circle cx="${x}" cy="31.5" r="1" fill="#3aa0ff" filter="url(#glow)"/>`).join('')}
  <rect x="9" y="53" width="82" height="23" rx="1.5" fill="url(#${id}g)"/>${label(nm.toUpperCase(),50,68,50,9,'#d9dcdf','Roboto:900')}`);
 if(b=='diezel'){const blue=/blue/.test(m.r.toLowerCase());const pc=blue?'#2b55b8':'#e9eaec';
  let rows='';for(let r=0;r<4;r++){const y=48+r*6.6,x0=26-r*4,x1=x0+38;rows+=`<line x1="${x0}" y1="${y}" x2="${x1}" y2="${y}" stroke="#111" stroke-width="3" stroke-linecap="round"/>`;
   for(let i=0;i<5;i++){const x=x0+(x1-x0)*i/4;rows+=`<circle cx="${x}" cy="${y+.6}" r="2.4" fill="#000" opacity=".5"/><circle cx="${x}" cy="${y}" r="2.1" fill="url(#knobTop)"/>`}
   rows+=`<circle cx="${x1+5}" cy="${y}" r=".9" fill="#ff3a2a" filter="url(#glow)"/>`}
  const right=[0,1,2].map(i=>`<line x1="72" y1="${52+i*7}" x2="84" y2="${52+i*7}" stroke="#111" stroke-width="2.6" stroke-linecap="round"/><circle cx="84" cy="${52+i*7}" r="2" fill="url(#knobTop)"/>`).join('');
  return headShell(m,id,`<rect x="9" y="28" width="82" height="13" rx="1.5" fill="url(#${id}g)"/>${label('DIZZLE',50,38,30,8,'#f2f2f2','Pacifico')}
  <rect x="9" y="42" width="82" height="34" rx="1.5" fill="${pc}"/><rect x="9" y="42" width="82" height="34" rx="1.5" fill="#fff" filter="url(#brushed)" opacity="${blue?.4:.8}"/>${rows}${right}
  <text x="88" y="73" fill="${blue?'#cfe0ff':'#333'}" font-size="4.5" font-family="Roboto" font-weight="900" text-anchor="end">${/\+/.test(m.n)?'VH+':'VH'}</text>`)}
 return null}
// ---- heads (cabeçotes): amps best known as heads are drawn as heads, in each maker's own look
const HEAD_REFS=/amp head|bass amp head| head \(| head$|trainwreck|peavey 5150|route 66|bandmaster/i;
const COMBO_REFS=/combo|b-15/i;
function isHead(m){const r=m.r||'';if(/power amp/i.test(m.n))return true;if(COMBO_REFS.test(r))return false;return HEAD_REFS.test(r+' ')}
function makerLook(m){const s=(m.n+' '+m.r).toLowerCase();
 if(/marshall/.test(s))return{tol:'#151515',grille:'basket',logo:'#f2f2f2',font:'Pacifico',panel:'#c9a227',brushed:1,knob:'black',n:6,pipe:'#f2f2f2'};
 if(/soldano/.test(s))return{tol:'#121212',grille:'black',logo:'#d8d8d8',font:'Black Ops One',plate:'url(#chromeBar)',plateText:'#111',panel:'url(#chromeBar)',knob:'black',n:7,jewel:'#ff3a2a'};
 if(/bogner/.test(s))return{tol:'#121212',grille:'basket',logo:'#e6e6e6',font:'Pacifico',panel:'#c9ccd0',brushed:1,knob:'black',n:8,led:'#3aa0ff'};
 if(/uk-style boutique|friedman/.test(s))return{tol:'#141414',grille:'salt',logo:'#d4a64a',font:'Pacifico',panel:'#1a1a1a',knob:'chrome',n:7,pipe:'#d4a64a'};
 if(/orange/.test(s))return{tol:'#e07a1f',grille:'beige',logo:'#111',font:'Bungee',panel:'#efe9dc',knob:'black',n:6};
 if(/hiwatt/.test(s))return{tol:'#141414',grille:'black',logo:'#111',font:'Roboto:900',plate:'#efefef',plateText:'#111',panel:'#bfc2c4',knob:'black',n:6};
 if(/peavey|5150/.test(s))return{tol:'#121212',grille:'black',logo:'#f2f2f2',font:'Black Ops One',panel:'#2a2a2c',knob:'black',n:8,jewel:'#ff3a2a',pipe:'#9a9a9a'};
 if(/dumble/.test(s))return{tol:'#151515',grille:'salt',logo:'#d8d8d8',font:'Pacifico',panel:'#c9ccd0',brushed:1,knob:'chicken',n:6};
 if(/trainwreck/.test(s))return{tol:'#5a3a22',wood:1,grille:'beige',logo:'#f2e6c8',font:'Pacifico',panel:'#161616',knob:'chicken',n:5};
 if(/fender/.test(s))return{tol:'#161617',grille:'silverweave',logo:'#f2f2f2',font:'Pacifico',panel:'#c9ccd0',brushed:1,knob:'black',n:6,jewel:'#ff3a2a',pipe:'#c9ccd0'};
 if(/dr\. z|route 66/.test(s))return{tol:'#151515',grille:'basket',logo:'#e04040',font:'Pacifico',panel:'#1c1c1c',knob:'chrome',n:5};
 if(/ampeg|svt/.test(s))return{tol:'#121212',grille:'black',logo:'#f2f2f2',font:'Pacifico',panel:'#c9ccd0',brushed:1,knob:'black',n:8,stripe:'#2b6fd6'};
 if(/vox/.test(s))return{tol:'#1a1a1a',grille:'diamond',logo:'#e8d9b0',font:'Righteous',panel:'#8a4b2a',knob:'cream',n:6};
 return{tol:'#161617',grille:'basket',logo:'#e8e8e8',font:'Roboto:900',panel:'#2a2a2c',knob:'chrome',n:6}}
function headGrille(id,kind){const p={basket:`<rect width="4" height="4" fill="#1d1d1d"/><path d="M0 2H4M2 0V4" stroke="#3a3a3a" stroke-width="1.1"/>`,
 black:`<rect width="2.4" height="2.4" fill="#121212"/><circle cx="1.2" cy="1.2" r=".5" fill="#262628"/>`,
 salt:`<rect width="3" height="3" fill="#3a3a3a"/><circle cx=".7" cy=".8" r=".45" fill="#bdbdbd"/><circle cx="2.2" cy="2.1" r=".4" fill="#8a8a8a"/>`,
 beige:`<rect width="4" height="4" fill="#cdbb95"/><path d="M0 2H4M2 0V4" stroke="#a9966f" stroke-width="1"/>`,
 diamond:`<rect width="6" height="6" fill="#4a3426"/><path d="M0 3L3 0L6 3L3 6Z" fill="none" stroke="#9a7a52" stroke-width=".8"/>`,
 silverweave:`<rect width="2.6" height="2.6" fill="#2e2e30"/><path d="M0 1.3H2.6M1.3 0V2.6" stroke="#a8a8aa" stroke-width=".55"/>`}[kind];
 return `<pattern id="${id}" width="${kind=='diamond'?6:kind=='salt'?3:kind=='black'?2.4:kind=='silverweave'?2.6:4}" height="${kind=='diamond'?6:kind=='salt'?3:kind=='black'?2.4:kind=='silverweave'?2.6:4}" patternUnits="userSpaceOnUse">${p}</pattern>`}
function headKnob(x,y,r,k){if(k=='chicken')return `<circle cx="${x}" cy="${y+.6}" r="${r+.3}" fill="#000" opacity=".5"/><circle cx="${x}" cy="${y}" r="${r*.8}" fill="#1a1a1a"/><path d="M${x} ${y-r*1.25} L${x+r*.45} ${y+r*.6} L${x-r*.45} ${y+r*.6} Z" fill="#1a1a1a" stroke="#000" stroke-width=".3"/><line x1="${x}" y1="${y-r*1.1}" x2="${x}" y2="${y-r*.2}" stroke="#eee" stroke-width=".5"/>`;
 const top=k=='black'?'url(#knobTop)':k=='cream'?'#efe6cf':'url(#chrome)';return `<circle cx="${x}" cy="${y+.6}" r="${r+.3}" fill="#000" opacity=".5"/><circle cx="${x}" cy="${y}" r="${r}" fill="${top}"/>${k=='black'?`<circle cx="${x}" cy="${y}" r="${r*.45}" fill="url(#chrome)" opacity=".8"/>`:''}`}
function genericHead(m){const L=makerLook(m);const id='hd'+h(m.n);const nm=m.n.split(' ').slice(0,2).join(' ');
 if(/power amp/i.test(m.n)) return `<defs>${headGrille(id,'black')}</defs><g filter="url(#drop)"><rect x="3" y="30" width="94" height="40" rx="2" fill="#141414"/></g><rect x="3" y="30" width="94" height="40" rx="2" fill="#fff" filter="url(#brushed)" opacity=".3"/>
  <rect x="3" y="30" width="7" height="40" fill="url(#chromeBar)"/><rect x="90" y="30" width="7" height="40" fill="url(#chromeBar)"/><rect x="14" y="36" width="44" height="28" rx="1" fill="url(#${id})"/>${headKnob(68,44,3.4,'chrome')}${headKnob(80,44,3.4,'chrome')}${label('POWER AMP',73,60,26,5.5,'#ddd','Roboto:900')}<circle cx="86" cy="58" r="1" fill="#3aa0ff" filter="url(#glow)"/>`;
 const shell=`<defs>${headGrille(id,L.grille)}</defs><g filter="url(#drop)"><rect x="5" y="24" width="90" height="56" rx="4" fill="${L.tol}"/></g>
  <rect x="5" y="24" width="90" height="56" rx="4" fill="#fff" filter="url(#${L.wood?'grain':'tolex'})" opacity="${L.wood?1:.9}"/><rect x="5" y="24" width="90" height="56" rx="4" fill="url(#gloss)" opacity=".6"/>
  <rect x="5.7" y="24.7" width="88.6" height="54.6" rx="3.5" fill="none" stroke="${L.pipe||'#fff'}" stroke-opacity="${L.pipe?.55:.2}" stroke-width=".8"/>
  <rect x="38" y="17" width="24" height="7" rx="3" fill="#0e0e0e"/><rect x="38" y="17" width="24" height="2" rx="1" fill="#555"/>`;
 const grille=`<rect x="9" y="28" width="82" height="24" rx="1.5" fill="url(#${id})"/>`+(L.plate?`<rect x="30" y="33" width="40" height="13" rx="2" fill="${L.plate}"/>${label(nm.toUpperCase(),50,42.5,34,7.5,L.plateText,L.font)}`:label(nm,50,44,62,10,L.logo,L.font));
 const panel=`<rect x="9" y="54" width="82" height="22" rx="1.5" fill="${L.panel}"/>${L.brushed?`<rect x="9" y="54" width="82" height="22" rx="1.5" fill="#fff" filter="url(#brushed)"/>`:''}<rect x="9" y="54" width="82" height="7" fill="#fff" opacity=".12"/>${L.stripe?`<rect x="9" y="72" width="82" height="2" fill="${L.stripe}"/>`:''}${L.pipe?`<rect x="9" y="53.4" width="82" height=".8" fill="${L.pipe}" opacity=".7"/>`:''}`;
 let k='';for(let i=0;i<L.n;i++){const x=16+(66)*i/(L.n-1);k+=headKnob(x,65,L.n>7?2.3:2.7,L.knob)}
 const lamp=L.jewel?`<circle cx="87" cy="58" r="1.4" fill="${L.jewel}" filter="url(#glow)"/>`:L.led?`<circle cx="87" cy="58" r="1" fill="${L.led}" filter="url(#glow)"/>`:'';
 return shell+grille+panel+k+lamp}
function amp(m){const sb=brand(m);if(sb){const r=special(m,sb);if(r)return r}if(isHead(m))return genericHead(m);let f=family(m);if(/bogner/i.test(m.r))f='bogner';const id='a'+h(m.n);const panel=f=='bogner'?'#c9ccd0':f=='mesa'?'#262626':f=='marshall'?'#c9a227':f=='orange'?'#e07a1f':f=='black'||f=='silver'?'#c9ccd0':f=='vox'?'#7a1f1f':'#1a1a1a';
 const scr=['tweed','black','brown','silver','marshall'].includes(f);const kc=f=='marshall'||f=='silver'||f=='black'?'#111':'#eee';
 const knobs=[...Array(6)].map((_,i)=>`<circle cx="${24+i*10.4}" cy="${30.6}" r="2.5" fill="#000" opacity=".5"/><circle cx="${24+i*10.4}" cy="30" r="2.3" fill="${f=='tweed'||f=='brown'?'url(#knobTop)':kc=='#111'?'url(#knobTop)':'url(#chrome)'}"/>`).join('');
 const spk=`<circle cx="50" cy="62" r="17" fill="#000" opacity=".22"/>`;
 return cabinet(m,f,id,10,13,80,75,`<rect x="16" y="18" width="68" height="18" rx="1.5" fill="${panel}"/><rect x="16" y="18" width="68" height="18" rx="1.5" fill="#fff" filter="url(#brushed)" opacity=".7"/><rect x="16" y="18" width="68" height="7" fill="#fff" opacity=".12"/>${knobs}${led(80,22,'#ff4a3a')}
 ${grillePanel(id,16,40,68,42,spk)}<rect x="27" y="43.5" width="46" height="11" rx="2" fill="${f=='mesa'?'url(#chromeBar)':'rgba(0,0,0,.6)'}"/>${label(m.n.split(' ').slice(0,2).join(' '),50,52,42,scr?9.5:8.5,f=='mesa'?'#111':f=='marshall'?'#e2c25a':'#f4f4f4',scr?'Pacifico':fnt(m))}
 <rect x="38" y="8.5" width="24" height="6" rx="3" fill="#0e0e0e"/><rect x="38" y="8.5" width="24" height="2" rx="1" fill="#555"/>${f=='mesa'?[[10,13],[84,13],[10,82],[84,82]].map(([x,y])=>`<rect x="${x}" y="${y}" width="6" height="6" rx="1.2" fill="url(#chromeBar)"/>`).join(''):''}`)}
function speakers(n){const m=n.match(/(\d)x1[02]/);return m?+m[1]:1}
function specialCab(m,b){const id='sc'+h(m.n);const n=speakers(m.n);const nm=m.n.split(' ')[0];
 const pos=n==2?[[33,54,14.5],[67,54,14.5]]:[[33,38,13],[67,38,13],[33,70,13],[67,70,13]];const spk=pos.map(([x,y,r])=>`<circle cx="${x}" cy="${y}" r="${r}" fill="#000" opacity=".3"/>`).join('');
 const grid=`<pattern id="${id}g" width="2.6" height="2.6" patternUnits="userSpaceOnUse"><rect width="2.6" height="2.6" fill="#121212"/><path d="M0 1.3H2.6M1.3 0V2.6" stroke="#2e2e30" stroke-width=".7"/></pattern>`;
 const shell=(extra,logo)=>`<defs>${PLATE}${grid}</defs><g filter="url(#drop)"><rect x="11" y="9" width="78" height="82" rx="4" fill="#161617"/></g><rect x="11" y="9" width="78" height="82" rx="4" fill="#fff" filter="url(#tolex)"/><rect x="11" y="9" width="78" height="82" rx="4" fill="url(#gloss)" opacity=".6"/>
  <rect x="17" y="15" width="66" height="${extra?62:70}" rx="1.5" fill="url(#${id}g)"/>${spk}${extra}${logo}<text x="80" y="88" fill="#eee" font-size="6" font-family="Roboto" text-anchor="end" opacity=".85">${(m.n.match(/\dx1[02]/)||[''])[0]}</text>`;
 if(b=='recto'||b=='mark') return shell(b=='recto'?`<rect x="11" y="78" width="78" height="13" rx="2" fill="url(#dplate)"/>`:'',`<rect x="35" y="18" width="30" height="9" rx="4.5" fill="url(#chromeBar)"/>${label(nm,50,25,26,7,'#111','Pacifico')}`);
 if(b=='engl') return shell('',`<rect x="32" y="17" width="36" height="9" rx="1" fill="#c9ccd0"/>${label(nm.toUpperCase(),50,24.4,30,7,'#111','Roboto:900')}`);
 if(b=='diezel') return shell('',`<rect x="30" y="17" width="40" height="10" rx="5" fill="#0c0c0c" stroke="#c9ccd0" stroke-width=".8"/>${label(nm.toUpperCase(),50,24.6,32,7,'#e8e8e8','Roboto:900')}`);
 return null}
function cab(m){const sb=brand(m);if(sb){const r=specialCab(m,sb);if(r)return r}const f=family(m);const id='c'+h(m.n);const n=speakers(m.n);const pos=n==1?[[50,54,22]]:n==2?[[33,54,14.5],[67,54,14.5]]:[[33,38,13],[67,38,13],[33,70,13],[67,70,13]];
 const spk=pos.map(([x,y,r])=>`<circle cx="${x}" cy="${y}" r="${r}" fill="#000" opacity=".25"/><circle cx="${x}" cy="${y}" r="${r*.35}" fill="#000" opacity=".15"/>`).join('');
 return cabinet(m,f,id,11,9,78,82,`${grillePanel(id,17,15,66,70,spk)}<rect x="33" y="17" width="34" height="10" rx="1.5" fill="${f=='orange'?'#fafafa':f=='mesa'?'url(#chromeBar)':'rgba(0,0,0,.65)'}"/>${label(m.n.split(' ')[0],50,24.8,30,7.5,f=='orange'||f=='mesa'?'#111':'#e9d9a6','Pacifico')}<text x="80" y="88" fill="#eee" font-size="6" font-family="Roboto" text-anchor="end" opacity=".85">${(m.n.match(/\dx1[02]/)||[''])[0]}</text>`)}
function cone(x,y,r,col,id){return `<defs><radialGradient id="${id}" cx=".5" cy=".5" r=".5"><stop offset=".3" stop-color="${shade(col,-.55)}"/><stop offset=".85" stop-color="${shade(col,-.2)}"/><stop offset="1" stop-color="${shade(col,.2)}"/></radialGradient></defs>
 <circle cx="${x}" cy="${y+1.5}" r="${r+1}" fill="#000" opacity=".5"/><circle cx="${x}" cy="${y}" r="${r}" fill="url(#chrome)"/>${[...Array(8)].map((_,i)=>{const a=i*Math.PI/4+Math.PI/8;return `<circle cx="${x+Math.cos(a)*r*.93}" cy="${y+Math.sin(a)*r*.93}" r="${r*.045}" fill="#333"/>`}).join('')}
 <circle cx="${x}" cy="${y}" r="${r*.86}" fill="${col}"/><circle cx="${x}" cy="${y}" r="${r*.8}" fill="url(#${id})"/><circle cx="${x}" cy="${y}" r="${r*.8}" fill="#fff" filter="url(#fabric)" opacity=".35"/>
 ${[.42,.56,.7].map(k=>`<circle cx="${x}" cy="${y}" r="${r*k}" fill="none" stroke="#000" stroke-opacity=".25" stroke-width="${r*.02}"/>`).join('')}<circle cx="${x}" cy="${y}" r="${r*.28}" fill="url(#cap)"/><ellipse cx="${x-r*.08}" cy="${y-r*.12}" rx="${r*.12}" ry="${r*.07}" fill="#fff" opacity=".5"/>`}
function guitar(m){const n=m.n;const wood=/classical/i.test(n)?'#c98a4a':/mandolin/i.test(n)?'#a0521d':/double/i.test(n)?'#7a3e18':/dread/i.test(n)&&/2/.test(n)?'#26262a':/jumbo/i.test(n)?'#c47a3a':'#e2b27a';
 const body=/mandolin/i.test(n)?`M50 38c-15 0-21 13-21 26 0 14 10 25 21 25s21-11 21-25c0-13-6-26-21-26z`:/double/i.test(n)?`M50 26c-13 0-16 9-14 15 2 6-10 9-10 25 0 15 11 26 24 26s24-11 24-26c0-16-12-19-10-25 2-6-1-15-14-15z`:`M50 34c-12 0-17 6-15 14 1 4-9 7-9 20 0 13 10 22 24 22s24-9 24-22c0-13-10-16-9-20 2-8-3-14-15-14z`;
 const s=/jumbo/i.test(n)?1.06:/orchestral|auditorium|classical/i.test(n)?0.94:1;const id='gw'+h(n);
 return `<defs><radialGradient id="${id}" cx=".5" cy=".6" r=".6"><stop offset="0" stop-color="${shade(wood,.25)}"/><stop offset="1" stop-color="${shade(wood,-.35)}"/></radialGradient></defs>
 <g transform="translate(50 55) scale(${s}) translate(-50 -55)" filter="url(#drop)"><rect x="47" y="0" width="6" height="${/double/i.test(n)?28:36}" fill="#3a2414"/><rect x="47" y="0" width="6" height="36" fill="#000" filter="url(#grain)" opacity=".5"/>
 <path d="${body}" fill="url(#${id})"/><path d="${body}" fill="#fff" filter="url(#grain)" opacity=".8"/><path d="${body}" fill="none" stroke="#f0e0c0" stroke-opacity=".6" stroke-width=".9"/>
 ${/double|mandolin/i.test(n)?`<path d="M40 58q-3 8 0 16M60 58q3 8 0 16" stroke="#1a1008" stroke-width="1.8" fill="none"/>`:`<circle cx="50" cy="58" r="5.6" fill="#120a05"/><circle cx="50" cy="58" r="7" fill="none" stroke="#f0e0c0" stroke-opacity=".6" stroke-width=".7"/>${/classical/i.test(n)?'':`<path d="M57 60 q7 4 5 13 l-7 -3z" fill="#2a160a" opacity=".75"/>`}`}
 <rect x="43" y="${/double/i.test(n)?78:75}" width="14" height="2.8" rx=".8" fill="#2a1a0e"/>${[0,1,2,3,4,5].map(i=>`<line x1="${48.2+i*.7}" y1="2" x2="${45.8+i*1.7}" y2="76" stroke="#eee" stroke-width=".25"/>`).join('')}</g>`}
function userIr(m){const id='uir';return cabinet(m,'def',id,11,9,78,82,`${grillePanel(id,17,15,66,70,'<circle cx="50" cy="52" r="22" fill="#000" opacity=".22"/>')}<rect x="30" y="40" width="40" height="15" rx="2" fill="url(#chromeBar)"/>${label('USER IR',50,51,34,9,'#111','Roboto:900')}`)}
function ir(m){if(/^User IR/.test(m.n))return userIr(m);if(!/\dx1[02]/.test(m.n))return guitar(m);const n=speakers(m.n);const col=/blue/i.test(m.n)?'#3a5fc8':/green/i.test(m.n)?'#7f9a5e':/v30/i.test(m.n)?'#cbc4b0':/65/.test(m.n)?'#b8b8b8':'#dccb98';
 const pos=n==1?[[50,50,34]]:n==2?[[28,50,21]].concat([[72,50,21]]):[[29,29,19],[71,29,19],[29,71,19],[71,71,19]];return pos.map(([x,y,r],i)=>cone(x,y,r,col,'cn'+h(m.n)+i)).join('')}
function vol(m){return `<g filter="url(#drop)"><path d="M20 88 L26 22 Q28 16 34 16 H66 Q72 16 74 22 L80 88 Z" fill="#c8961e"/></g><path d="M20 88 L26 22 Q28 16 34 16 H66 Q72 16 74 22 L80 88 Z" fill="#fff" filter="url(#brushed)" opacity=".6"/><path d="M20 88 L26 22 Q28 16 34 16 H66 Q72 16 74 22 L80 88 Z" fill="url(#side)"/><path d="M30 22 H70 L73 58 H27 Z" fill="#141416"/>${[...Array(8)].map((_,i)=>`<rect x="31" y="${25+i*4.2}" width="38" height="2.2" rx="1" fill="#2c2c30"/><rect x="31" y="${25+i*4.2}" width="38" height=".7" fill="#4a4a50"/>`).join('')}<rect x="31" y="63" width="38" height="13" rx="1.5" fill="#141414"/>${label('VOLUME',50,72.5,32,8.5,'#e8c34a','Righteous','filter="url(#glow)"')}`}
// FX loop modules: a metal plate with the loop jacks and the signal direction
function jack(x,y,r){const pts=[...Array(6)].map((_,i)=>{const a=i*Math.PI/3;return `${x+Math.cos(a)*r*1.25},${y+Math.sin(a)*r*1.25}`}).join(' ');
 return `<polygon points="${pts}" fill="url(#chrome)" stroke="#333" stroke-width=".5"/><circle cx="${x}" cy="${y}" r="${r}" fill="url(#chromeBar)"/><circle cx="${x}" cy="${y}" r="${r*.55}" fill="#050505"/><circle cx="${x}" cy="${y}" r="${r*.55}" fill="none" stroke="#666" stroke-width=".5"/>`}
function arrowHead(x,y,ang){const a=ang*Math.PI/180,l=5,w=3.2;const bx=x-Math.cos(a)*l,by=y-Math.sin(a)*l;return `<path d="M${x} ${y} L${bx+Math.sin(a)*w} ${by-Math.cos(a)*w} L${bx-Math.sin(a)*w} ${by+Math.cos(a)*w} Z" fill="#f08a2a"/>`}
function fxLoop(m){const plate=`<g filter="url(#drop)"><rect x="10" y="10" width="80" height="80" rx="6" fill="#1b1b1d"/></g><rect x="10" y="10" width="80" height="80" rx="6" fill="#fff" filter="url(#brushed)" opacity=".35"/><rect x="10" y="10" width="80" height="80" rx="6" fill="url(#gloss)"/>${screws(15,15,85,85)}`;
 const tag=(t)=>`<rect x="24" y="72" width="52" height="11" rx="1.5" fill="#0c0c0c" stroke="#555" stroke-width=".5"/>${label(t,50,80.3,46,7,'#f08a2a','Roboto:900')}`;
 const st='stroke="#f08a2a" stroke-width="2.4" fill="none" stroke-linecap="round"';
 if(m.m=='FX SND') return plate+jack(42,48,11)+`<path d="M52 38 Q62 28 72 26" ${st}/>`+arrowHead(74,25.6,-12)+tag('FX SEND');
 if(m.m=='FX RTN') return plate+jack(58,48,11)+`<path d="M26 26 Q38 28 48 38" ${st}/>`+arrowHead(49.5,39.5,45)+tag('FX RETURN');
 return plate+jack(32,50,10)+jack(68,50,10)+`<path d="M32 36 Q50 14 68 36" ${st}/>`+arrowHead(68.6,37.4,62)+tag('FX LOOP')}
// PRE AMP: the same amp, with three glowing valves standing on top (only the preamp section is modelled);
// acoustic preamps are pedals and the bass rack preamp is a rack unit, as the real gear
function tubes(x0,top){return [0,1,2].map(i=>{const x=x0+i*9.5;return `<rect x="${x-3.4}" y="${top-15}" width="6.8" height="14" rx="3.4" fill="#ffcf8a" opacity=".22"/><rect x="${x-3.4}" y="${top-15}" width="6.8" height="14" rx="3.4" fill="none" stroke="#e8e8e8" stroke-width=".7" opacity=".85"/>
 <rect x="${x-1.6}" y="${top-10.5}" width="3.2" height="7" rx="1.2" fill="#ff8a2a" filter="url(#glow)"/><rect x="${x-4}" y="${top-1.8}" width="8" height="2.6" rx=".7" fill="#2a2a2a"/>`}).join('')}
// the preamp alone: the chassis with its valves exposed and the faceplate (knobs and name) in the
// amp's own colours; no cabinet, grille or speaker - those belong to the full amp
function preLook(m){const s=(m.n+' '+m.r).toLowerCase();const b=brand(m);
 if(b=='recto')return{panel:'url(#dplate)',knob:'black',text:'#111',plate:'#0d0d0d',plateText:'#eee',font:'Black Ops One'};
 if(b=='mark')return{panel:'#141414',knob:'chrome',text:'#e6e6e6',font:'Pacifico'};
 if(b=='engl')return{panel:'#c9ccd0',brushed:1,knob:'black',text:'#111',font:'Roboto:900'};
 if(b=='diezel')return{panel:/blue/.test(s)?'#2b55b8':'#e9eaec',knob:/blue/.test(s)?'chrome':'black',text:/blue/.test(s)?'#cfe0ff':'#111',font:'Roboto:900'};
 if(isHead(m)){const L=makerLook(m);return{panel:L.panel,brushed:L.brushed,knob:L.knob,text:L.plate?L.plateText:(/^#(f|e|d|c)/i.test(L.panel)?'#111':L.logo),plate:L.plate,plateText:L.plateText,font:L.font}}
 const f=/bogner/.test(s)?'bogner':family(m);
 return {tweed:{panel:'#c9ccd0',brushed:1,knob:'black',text:'#3a2a10',font:'Pacifico'},black:{panel:'#141414',knob:'black',text:'#f2f2f2',font:'Pacifico'},
  brown:{panel:'#6b4a2e',knob:'cream',text:'#f2e6c8',font:'Pacifico'},silver:{panel:'#c9ccd0',brushed:1,knob:'black',text:'#111',font:'Pacifico'},
  vox:{panel:'#8a4b2a',knob:'cream',text:'#f2e6c8',font:'Righteous'},marshall:{panel:'#c9a227',brushed:1,knob:'black',text:'#111',font:'Pacifico'},
  mesa:{panel:'#141414',knob:'chrome',text:'#e6e6e6',font:'Pacifico'},orange:{panel:'#efe9dc',knob:'black',text:'#e07a1f',font:'Bungee'},
  bogner:{panel:'#c9ccd0',brushed:1,knob:'black',text:'#111',font:'Pacifico'}}[f]||{panel:'#2a2a2c',knob:'chrome',text:'#eee',font:'Roboto:900'}}
function preChassis(m){const L=preLook(m);const nm=m.n.split(' ').slice(0,2).join(' ');
 // chassis tray seen from above with the valves standing on it
 let v='';for(let i=0;i<4;i++){const x=24+i*17;v+=`<ellipse cx="${x}" cy="40.5" rx="5.6" ry="2" fill="#1a1a1a"/><rect x="${x-4.6}" y="15" width="9.2" height="25" rx="4.6" fill="#ffcf8a" opacity=".2"/>
  <rect x="${x-4.6}" y="15" width="9.2" height="25" rx="4.6" fill="none" stroke="#e8e8e8" stroke-width=".8" opacity=".85"/><rect x="${x-2.2}" y="23" width="4.4" height="12" rx="1.6" fill="#ff8a2a" filter="url(#glow)"/>
  <rect x="${x-1.4}" y="15.6" width="2.8" height="2.4" rx="1" fill="#bbb" opacity=".6"/>`}
 const tray=`<g filter="url(#drop)"><path d="M10 38 L90 38 L95 46 L5 46 Z" fill="#8e9398"/></g><path d="M10 38 L90 38 L95 46 L5 46 Z" fill="#fff" filter="url(#brushed)"/>`;
 const face=`<g filter="url(#drop)"><rect x="5" y="46" width="90" height="32" rx="2" fill="${L.panel.startsWith('url')?'#b9bdc2':L.panel}"/></g><rect x="5" y="46" width="90" height="32" rx="2" fill="${L.panel}"/>
  ${L.brushed?`<rect x="5" y="46" width="90" height="32" rx="2" fill="#fff" filter="url(#brushed)"/>`:''}<rect x="5" y="46" width="90" height="9" fill="#fff" opacity=".1"/>${screws(8.5,49.5,91.5,74.5)}`;
 const name=L.plate?`<rect x="28" y="48.5" width="44" height="10" rx="1.5" fill="${L.plate}"/>${label(nm,50,56,38,7,L.plateText,L.font)}`:label(nm,50,57,60,8.5,L.text,L.font);
 let k='';for(let i=0;i<6;i++){const x=17+i*13.2;k+=headKnob(x,68,3.1,L.knob)}
 return v+tray+face+name+k}
function preAmp(m){const s=(m.n+' '+m.r).toLowerCase();
 if(/alembic|alchemy/.test(s)) return `<g filter="url(#drop)"><rect x="3" y="32" width="94" height="34" rx="2" fill="#151515"/></g><rect x="3" y="32" width="94" height="34" rx="2" fill="#fff" filter="url(#brushed)" opacity=".3"/>
  <rect x="3" y="32" width="7" height="34" fill="url(#chromeBar)"/><rect x="90" y="32" width="7" height="34" fill="url(#chromeBar)"/>${chromeKnobs(6,22,70,45,3.2)}${label('ALCHEMY PRE',46,60,40,6,'#ddd','Roboto:900')}${tubes(68,32)}`;
 if(/aer|acoustic|^ac /.test(s)) return stomp({...m,n:m.n,r:'acoustic preamp'});
 return preChassis(m)}
function render(m){const b={'FX SND':fxLoop,'FX RTN':fxLoop,'FX LOOP':fxLoop,DRV:stompFor,DYN:stompFor,MOD:stompFor,DLY:stompFor,RVB:stompFor,EQ:stompFor,FREQ:stompFor,WAH:wah,AMP:amp,'PRE AMP':preAmp,CAB:cab,IR:ir,VOL:vol}[m.m](m);return `<svg viewBox="0 0 100 100" width="84" height="84">${DEFS}${b}</svg>`}

if(typeof module!=='undefined')module.exports={render};

if(typeof module!=='undefined')module.exports.isHead=isHead;
