/* The page's own Try something new: the same web as in the phones. Petals for Mural, Floating panels for Slate.
   It makes sound, but only after a tap: each artist has a short made-up phrase (tempo, key, scale and timbre set by the artist),
   played with Web Audio from nothing, so there are no audio files and nothing recorded. One plays at a time; it stops when the
   piece scrolls off screen, the tab is hidden, the style changes or another sound on the page starts. Every artist is made up. */
(() => {
const SRC = a => 'covers/' + a + '.svg';
const BASE_A17=`*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
.pg{--ink:var(--wi,#fff);--ink2:var(--wi2,#ffffffbd);--panel:var(--wp,#ffffff1a);--pt:var(--wi,#fff);--ln:var(--wl,#ffffff38);--sh:var(--ws,#000000a0);--w2:var(--ww,#111);--soft:color-mix(in srgb,var(--ink) 11%,transparent);position:relative;margin-top:-34px;color:var(--ink);font:15px/1.4 Inter,system-ui;overflow:hidden}
button{font:inherit;color:inherit;background:none;border:0;padding:0;cursor:pointer;text-align:left}button:focus-visible{outline:3px solid var(--wr,#fff);outline-offset:3px}button[hidden]{display:none}
img{display:block;object-fit:cover}
h1{position:absolute;left:24px;top:54px;margin:0;font-size:22px;line-height:1.02;font-weight:800;letter-spacing:-.02em}
.sub{position:absolute;left:24px;right:24px;margin:0;color:var(--ink2);font-size:15px;line-height:1.4}
.sr{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);white-space:nowrap}
.hd{position:absolute;right:12px;top:41px;display:flex;gap:8px;align-items:center}
.pl{display:flex;align-items:center;gap:4px;height:48px;padding:0 18px 0 10px;border-radius:24px;background:var(--soft);font-weight:700;font-size:15px}.pl svg{width:22px;height:22px}
.rb{position:relative;width:48px;height:48px;border-radius:24px;background:var(--soft);display:grid;place-items:center}.rb svg{width:24px;height:24px}
#mu .off{display:none}#mu[aria-pressed=true] .on{display:none}#mu[aria-pressed=true] .off{display:inline}
.vh{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%)}
.song{position:absolute;left:16px;right:16px;height:118px;background:var(--panel);color:var(--pt);border-radius:26px;overflow:hidden;padding:15px 16px}
.song b{display:block;font-size:20px;font-weight:700;letter-spacing:-.02em;line-height:1.15;margin-right:128px}.song small{font-size:14px;color:color-mix(in srgb,var(--pt) 74%,transparent);display:block;margin:4px 128px 0 0;line-height:1.3}
.ik{position:absolute;top:10px;height:80px;display:flex;flex-direction:column;align-items:center;justify-content:flex-start;padding-top:6px;text-align:center}.ik i{font:500 13px/1 Inter;font-style:normal;margin-top:5px;color:var(--pt)}
.kp{right:72px;width:56px}.kp svg{width:30px;height:30px;fill:none;stroke:var(--pt);stroke-width:2.600;stroke-linecap:round;stroke-linejoin:round}.kp[aria-pressed=true] svg{stroke:#f2486a;fill:#f2486a}
.go{right:8px;width:64px}.go svg{width:42px;height:42px;fill:var(--ink)}.song .go svg{fill:var(--pt)}.go i{margin-top:-1px}
.pbar{position:absolute;left:0;bottom:0;height:4px;width:100%;background:var(--wr,#fff);transform-origin:0 0;transform:scaleX(0)}
.trail{position:absolute;left:16px;right:16px;height:96px}.trail p{margin:0 0 4px;font-size:14px;color:var(--ink2);line-height:1.4}
.r{display:flex;gap:2px;height:52px}.tk{width:48px;height:52px;padding:3px;display:grid;place-items:center;border-radius:26px;flex:none}.tk img{width:42px;height:42px;border-radius:50%;opacity:.5}.tk.k img{opacity:1;box-shadow:0 0 0 3px #ff7a90}.tk.now img{opacity:1;box-shadow:0 0 0 3px var(--wr,#fff)}
.nd{position:absolute;left:0;top:0;transition:transform .5s cubic-bezier(.2,1,.3,1),width .5s cubic-bezier(.2,1,.3,1),height .5s cubic-bezier(.2,1,.3,1),opacity .3s;will-change:transform}
.nd .nj{display:block;width:100%;height:100%}.nd .nj img{width:100%;height:100%}.nd:active .nj{transform:scale(.95)}.nj{transition:transform .12s}
@keyframes rip{45%{transform:scale(1.09)}}@keyframes wig{25%{transform:rotate(-3deg)}70%{transform:rotate(3deg)}}
.ripple.tease .cand .nj{animation:rip .5s calc(var(--i,0)*.09s) ease-in-out}.wiggle.tease .cand .nj{animation:wig .5s calc(var(--i,0)*.09s) ease-in-out}
@media (prefers-reduced-motion:reduce){*{transition:none!important;animation:none!important}}
`;

const BASE_B17=`*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
.pg{--pt:#141517;--pt2:#141517a3;--ln:color-mix(in srgb,var(--ink) 26%,transparent);--soft:color-mix(in srgb,var(--ink) 12%,transparent);position:relative;margin-top:-34px;color:var(--ink);font:15px/1.4 Inter,system-ui}
button{font:inherit;color:inherit;background:none;border:0;padding:0;cursor:pointer;text-align:left}button:focus-visible{outline:3px solid var(--red,#e4354a);outline-offset:3px}button[hidden]{display:none}
img{display:block;object-fit:cover}
h1{position:absolute;left:24px;top:54px;margin:0;font-size:24px;line-height:1.02;font-weight:700;letter-spacing:-.04em}
.sub{position:absolute;left:24px;right:24px;top:92px;margin:0;color:var(--ink2);font-size:15px;line-height:1.4}
.sr,.vh,.vh i{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);white-space:nowrap}
.hd{position:absolute;right:12px;top:41px;display:flex;gap:8px;align-items:center}
.hb{display:flex;align-items:center;gap:2px;height:48px;padding:0 16px 0 8px;border-radius:2px;background:var(--panel);color:var(--pt);font-weight:700;font-size:15px;box-shadow:0 12px 22px -8px var(--sh),inset 0 1px 0 #ffffff80}.hb svg{width:22px;height:22px}
.hb.sq1{width:48px;padding:0;justify-content:center}.hb.sq1 svg{width:24px;height:24px}
#mu .off{display:none}#mu[aria-pressed=true] .on{display:none}#mu[aria-pressed=true] .off{display:inline}
.scene{position:absolute;left:0;width:392px;perspective:900px;perspective-origin:50% 42%}
.rig{position:absolute;inset:0;transform-style:preserve-3d;will-change:transform;transition:transform .25s ease-out;pointer-events:none}.rig>*{position:absolute;pointer-events:auto}
.p{position:absolute;transform-style:preserve-3d;box-shadow:0 26px 44px -6px var(--sh),0 3px 8px #0003,inset 0 1px 0 #ffffff80;border-radius:2px;background:var(--panel);color:var(--pt);overflow:hidden;display:flex;flex-direction:column;align-items:flex-start;justify-content:flex-start;text-align:left;transition:transform .5s cubic-bezier(.2,1.1,.35,1),left .5s cubic-bezier(.2,1.1,.35,1),top .5s cubic-bezier(.2,1.1,.35,1),width .5s cubic-bezier(.2,1.1,.35,1),height .5s cubic-bezier(.2,1.1,.35,1),opacity .3s}
.p.dk{background:var(--alt,#232427);color:#f1f1ef}.p.dk .d,.p.dk .lab{color:#f1f1efb0}
.p.fresh{opacity:0}.p:active{filter:brightness(.97)}
.n{display:block;font-weight:700;letter-spacing:-.05em;line-height:.94}.d{display:block;font-size:13px;line-height:1.3;font-weight:500;color:var(--pt2)}
.pic{position:absolute;display:block}.pic img{width:100%;height:100%;border-radius:0}
.ring{position:absolute;left:0;top:0;width:100%;height:100%;pointer-events:none;opacity:0;transition:opacity .3s;overflow:visible}.ring rect{fill:none;stroke:var(--red,#e4354a);stroke-width:5;x:2.5px;y:2.5px;width:calc(100% - 5px);height:calc(100% - 5px);stroke-dasharray:100;stroke-dashoffset:100}
.sample .mid .ring,.next .mid .ring{opacity:1}.p:not(.mid) .pbar{display:none}
.red{background:var(--red,#e4354a);color:var(--on,#fff);display:grid;place-items:center;border-radius:2px;position:absolute}.red svg{width:30px;height:30px;fill:var(--on,#fff)}
.hk{position:absolute;width:48px;height:48px;display:grid;place-items:center}.hk svg{width:28px;height:28px;fill:none;stroke:var(--pt);stroke-width:2.600;stroke-linecap:round;stroke-linejoin:round}.hk[aria-pressed=true] svg{stroke:var(--red,#e4354a);fill:var(--red,#e4354a)}
.lbl{position:absolute;font:500 12.500px/1 Inter;color:var(--pt2);text-align:center;pointer-events:none}
.pbar{position:absolute;left:0;bottom:0;height:5px;width:100%;background:var(--red,#e4354a);transform-origin:0 0;transform:scaleX(0);z-index:3}
.trail{position:absolute;left:16px;right:16px;height:96px}.trail p{margin:0 0 4px;font-size:14px;color:var(--ink2);line-height:1.4}
.r{display:flex;gap:2px;height:52px}.tk{width:48px;height:52px;padding:3px;display:grid;place-items:center;flex:none}.tk img{width:42px;height:42px;border-radius:2px;opacity:.5}.tk.k img{opacity:1;box-shadow:0 0 0 3px var(--red,#e4354a)}.tk.now img{opacity:1;box-shadow:0 0 0 3px var(--ink)}
@keyframes rip{45%{transform:scale(1.09)}}@keyframes wig{25%{transform:rotate(-3deg)}70%{transform:rotate(3deg)}}
.ripple.tease .cand .pic{animation:rip .5s calc(var(--i,0)*.09s) ease-in-out}.wiggle.tease .cand .pic{animation:wig .5s calc(var(--i,0)*.09s) ease-in-out}
@media (prefers-reduced-motion:reduce){*{transition:none!important;animation:none!important}}
`;

/* ===== round 17: alternatives for the web block (Try something new). Only this block differs from round 15. ===== */
const W17={};
const D17={a5:{n:'Dune Telegraph',k:4,s:'Long Dry Summer'},a6:{n:'Saltglass',k:2,s:'Cold Swim'},a1:{n:'Pale Cartographer',k:9,s:'Paper Lighthouse'},a2:{n:'Tallow Kings',k:0,s:'Lantern Street'},a7:{n:'Velvet Abacus',k:1,s:'Counting Rooms'},a4:{n:'Marlowe Static',k:0,s:'Signal Fade'},a3:{n:'Cinder Atlas',k:3,s:'Red Weather'},g1:{n:'Kestrel Bloom',k:0,s:'Glass Weather'},g2:{n:'Sunday Foundry',k:0,s:'Kiln Season'},g3:{n:'Moth Parade',k:1,s:'Porchlight'},g4:{n:'Fernhouse',k:0,s:'Moss Telephone'},g5:{n:'Lowfield Choir',k:2,s:'Quiet Engine Room'},g6:{n:'Brass Meridian',k:0,s:'Clockwork Noon'}};
const SPK17='<svg viewBox="0 0 24 24" aria-hidden=true><path d="M4 9.500h3.600L12.500 5v14l-4.900-4.500H4z" fill="currentColor"/><path class=on d="M15.500 8.500a5 5 0 0 1 0 7M18 6a8.500 8.500 0 0 1 0 12" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path class=off d="M16 9.500l5 5m0-5l-5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>';
const HRT17='<svg viewBox="0 0 24 24" aria-hidden=true><path d="M12 20.600C5.400 15.700 2.800 12.500 2.800 8.900 2.800 6.100 4.900 4.200 7.300 4.200c1.900 0 3.600 1.100 4.700 3 1.100-1.900 2.800-3 4.700-3 2.400 0 4.500 1.900 4.500 4.700 0 3.600-2.600 6.800-9.200 11.700z"/></svg>';
const PLY17='<svg viewBox="0 0 24 24" aria-hidden=true><path class=gp d="M6 4v16l14-8z"/></svg>';
const BACK17='<svg viewBox="0 0 24 24" aria-hidden=true><path d="M14.500 5l-7 7 7 7" fill="none" stroke="currentColor" stroke-width="2.600" stroke-linecap="round" stroke-linejoin="round"/></svg>';
function blob17(n,d){let p='';for(let i=0;i<=120;i++){const a=i/120*2*Math.PI,r=.5-d+d*Math.cos(n*a);p+=(i?'L':'M')+(.5+r*Math.cos(a)).toFixed(4)+' '+(.5+r*Math.sin(a)).toFixed(4)}return p+'Z'}
const CLIPS17='<svg width=0 height=0 style="position:absolute" aria-hidden=true><defs><clipPath id=c clipPathUnits=objectBoundingBox><circle cx=.5 cy=.5 r=.5 /></clipPath>'+[['f6',6,.045],['k11',11,.018],['f8',8,.03],['f5',5,.05],['f7',7,.04]].map(([i,n,d])=>`<clipPath id=${i} clipPathUnits=objectBoundingBox><path d="${blob17(n,d)}"/></clipPath>`).join('')+'</defs></svg>';
const clamp17=(a,b,v)=>Math.max(a,Math.min(b,v));
function webPart17(host,api,look,w,STYLE17){
const O=W17[STYLE17+w];if(!O)throw new Error('no web option '+STYLE17+w);
const R=host.attachShadow({mode:'open'}),$=s=>R.querySelector(s),$$=s=>[...R.querySelectorAll(s)];
R.innerHTML='<style>'+(STYLE17==='A'?BASE_A17:BASE_B17)+O.css+'</style><div class=pg style="height:'+O.h+'px">'+CLIPS17+'<h1>Try something new</h1>'+O.html+'<div class=sr id=live role=status aria-live=polite></div></div>';
const pg=$('.pg'),N=Object.fromEntries(Object.entries(D17).map(([k,v])=>[k,v.n]));
const G={a5:['g3','a3','g5','a4','a1'],g3:['g1','g6','a3','g4','a5'],g1:['g4','g2','g5','a4','g3'],a3:['g5','g3','g2','g6','a5'],g5:['a7','g1','g4','a3','a5'],a4:['g6','g1','g2','a6','a5'],a1:['a6','a2','a7','g2','a5'],a6:['a7','a2','g6','a4','a1'],a2:['g2','a7','a6','g5','a1'],a7:['a6','g5','a2','g4','a1'],g2:['g6','g4','a2','g1','a3'],g4:['g1','g2','a7','g5','g3'],g6:['a4','g3','g2','a6','g4']};
/*STATE*/let path=['a5'],heard=new Set(['a5']),kept=[],len=7,mode='idle',t0=0,dur=0,raf=0,auto=false,hint='ripple',tz=0,used=false,twice=true;
/* made-up sound */
let ac,out,timer,muted=false;
function stop(f=.06){clearInterval(timer);timer=0;if(out){const o=out;out=null;o.gain.cancelScheduledValues(ac.currentTime);o.gain.setTargetAtTime(0,ac.currentTime,f);setTimeout(()=>o.disconnect(),f*8000)}}
function sound(n,secs=7){stop();window.dispatchEvent(new Event('ander-sound'));ac=ac||new AudioContext();ac.resume();const i=Object.keys(N).indexOf(n),bpm=[150,92,84,104,76,118,164,124,96,132,88,140,110][i],root=[110,87,82,98,73,131,123,104,117,92,78,139,65][i],sc=[[0,3,7,10],[0,3,5,10],[0,2,7,9],[0,4,7,11],[0,1,7,8]][i%5],wave=['sawtooth','square','triangle','sine'][i%4],st=60/bpm/2,t0=ac.currentTime;let k=0,at=t0+.05;out=ac.createGain();out.gain.setValueAtTime(0,t0);out.gain.linearRampToValueAtTime(muted?0:.2,t0+.25);out.gain.setValueAtTime(muted?0:.2,t0+Math.max(.5,secs-1.2));out.gain.linearRampToValueAtTime(0,t0+secs);const lp=ac.createBiquadFilter();lp.frequency.value=900+i*170;lp.connect(out);out.connect(ac.destination);
const nt=(f,t,d,w,g,dst)=>{const o=ac.createOscillator(),a=ac.createGain();o.type=w;o.frequency.setValueAtTime(f,t);a.gain.setValueAtTime(g,t);a.gain.exponentialRampToValueAtTime(.001,t+d);o.connect(a).connect(dst);o.start(t);o.stop(t+d);return o};
timer=setInterval(()=>{if(!out)return;while(at<ac.currentTime+.25&&at<t0+secs){const b=k%16;if(b%(i%3?4:8)===0)nt(130,at,.22,'sine',.9,out).frequency.exponentialRampToValueAtTime(42,at+.16);if(b%4===0||b===6)nt(root,at,st*2,wave,.35,lp);nt(root*2*2**(sc[(k*(1+i%3)+(b>>3))%4]/12)*(b%8===7?2:1),at,st*1.4,wave,.2,lp);k++;at+=st}},60)}
const near=c=>[...new Set([...G[c],...Object.keys(N)])].filter(n=>n!==c&&!heard.has(n)).slice(0,5),pick=c=>near(c)[0];
const fact=n=>D17[n].k?{big:String(D17[n].k),unit:D17[n].k>1?'songs you know':'song you know',line:D17[n].k+(D17[n].k>1?' songs you know':' song you know')}:{big:'New',unit:'to you',line:'New to you'};
const sa=(el,k,v)=>el&&el.setAttribute(k,v),tx=(s,t)=>{const e=$(s);if(e&&e.textContent!==t)e.textContent=t};
const H={R,$,$$,pg,N,D:D17,near,fact,heard:()=>heard,kept:()=>kept,SRC:a=>SRC(a),
 keyed(box,want,make){for(const e of [...box.children])if(e.dataset.n&&!(e.dataset.n in want)){e.style.opacity=0;e.style.pointerEvents='none';e.dataset.n='';setTimeout(()=>e.remove(),320)}
  const o={};for(const id in want){let e=box.querySelector(`:scope>[data-n="${id}"]`);if(!e){e=make(id);e.dataset.n=id;e.classList.add('fresh');box.append(e);e.offsetWidth;e.classList.remove('fresh')}o[id]=e}return o}};
function draw(){const c=path.at(-1),prev=path.at(-2),ns=near(c),full=mode==='full',first=path.length<2,from=prev?N[prev]:'';
pg.className='pg '+mode+(first?' first':' deep')+(O.cls?' '+O.cls:'')+(pg.classList.contains('tease')?' tease '+hint:'');
tx('#st',first?N[c]:'A song by '+N[c]);
tx('#ss',{idle:first?'You play them most. Start here.':'Tap the cover to hear it again.',sample:'Sample. '+(from?'Similar to '+from+'.':''),full:'Playing the whole song.',next:'Finished.'}[mode]);
tx('#sub',{idle:first?'Tap an artist to hear them.':'Tap someone to keep going.',sample:ns.length?'Tap it to stop, or pick another.':'You have heard everyone in this demo.',full:'The web comes back when this ends.',next:'Where next? '+(ns[0]?N[ns[0]]:'')+' starts in five seconds.'}[mode]);
tx('#gl',mode==='full'||mode==='next'?'Stop':'Full song');$$('.gp').forEach(p=>p.setAttribute('d',mode==='full'||mode==='next'?'M6 6h12v12H6z':'M6 4v16l14-8z'));
sa($('#go'),'aria-label',mode==='full'||mode==='next'?'Stop the full song':'Play the whole song by '+N[c]);
const lk=kept.includes(c);sa($('#kp'),'aria-pressed',lk);tx('#kl',lk?'Liked':'Like');sa($('#kp'),'aria-label',lk?'Unlike this song':'Like this song');
sa($('#mu'),'aria-pressed',muted);tx('#ml',muted?'Sound off':'Sound on');sa($('#mu'),'aria-label','Sound for samples');
const bk=$('#bk');if(bk){bk.hidden=first||full;sa(bk,'aria-label','Go back to '+(prev?N[prev]:''))}
const l=path.slice(1);tx('#tp',l.length?`${l.length} new artist${l.length>1?'s':''} since Dune Telegraph`:'Your trail shows up here');
const tr=$('#tr');if(tr){const idx=path.map((n,i)=>i).slice(-7);tr.innerHTML=idx.map(i=>`<button class="tk${kept.includes(path[i])?' k':''}${i===path.length-1?' now':''}" data-j=${i} aria-label="${i===path.length-1?'You are here: ':'Go back to '}${N[path[i]]}"><img alt="" src="${SRC(path[i])}"></button>`).join('')}
O.draw({c,prev,ns,mode,full,first,path,heard,kept,lk,muted},H);
const lv=$('#live');if(lv&&draw.last!==c+mode){draw.last=c+mode;lv.textContent=N[c]+(mode==='sample'?'. Playing a sample.':mode==='full'?'. Playing the whole song.':'')}}
function setP(p){pg.style.setProperty('--p',p);$$('.rg').forEach(r=>r.style.strokeDashoffset=100*(1-p));$$('.pbar').forEach(b=>b.style.transform=`scaleX(${mode==='full'?p:0})`)}
function end(f){clearInterval(raf);stop(f);mode='idle';setP(0);draw();api?.off();quiet()}
function quiet(){clearTimeout(tz);const go=more=>{if(used||mode!=='idle'||hint==='off')return;pg.classList.add('tease',hint);setTimeout(()=>pg.classList.remove('tease',hint),1100);if(more)tz=setTimeout(go,4000,false)};tz=setTimeout(go,150,twice);twice=false}
function run(m,s){used=true;clearInterval(raf);mode=m;t0=performance.now();dur=s*1000;const f=()=>{if(api&&mode==='sample'&&api.away())return end(.2);const p=Math.min(1,(performance.now()-t0)/dur);setP(p);if(p<1)return;const nx=pick(path.at(-1));if(mode==='full'&&auto&&nx){stop();run('next',5)}else if(mode==='next'&&nx)hear(nx,true);else end()};clearTimeout(tz);api?.on(m,path.at(-1),N[path.at(-1)]);raf=setInterval(f,40);f();draw()}
function hear(n,full){if(n!==path.at(-1))path.push(n);heard.add(n);sound(n,full?14:len);run(full?'full':'sample',full?14:len)}
function jump(j){if(j<0||j>=path.length-1)return;path.length=j+1;hear(path[j])}
pg.addEventListener('click',e=>{const b=e.target.closest('button');if(!b||b.hidden)return;
 if(b.dataset.n){const n=b.dataset.n;if(n===path.at(-1)&&(mode==='sample'||mode==='full'))end();else hear(n)}
 else if(b.dataset.j!==undefined)jump(+b.dataset.j);
 else if(b.id==='go'){if(mode==='full'||mode==='next')end();else hear(path.at(-1),true)}
 else if(b.id==='kp'){const c=path.at(-1),i=kept.indexOf(c);i<0?kept.push(c):kept.splice(i,1);draw()}
 else if(b.id==='bk'){jump(path.length-2)}
 else if(b.id==='mu'){muted=!muted;if(out)out.gain.setTargetAtTime(muted?0:.2,ac.currentTime,.05);draw()}});
/* tilt, the same rule as the rest of style B */
if(O.tilt){const sc=window,ph=host;let mx=0,my=0;const tl=()=>{if(!host.isConnected)return;const s0={top:innerHeight/2-380};for(const r of $$('.rig')){const s=r.parentNode,sr=s.getBoundingClientRect(),o=((sr.top-s0.top)+sr.height/2-380)/420;r.style.transform=`rotateX(${clamp17(-9,9,-o*7+my*-4)}deg) rotateY(${mx*7}deg)`}};
 sc.addEventListener('scroll',tl,{passive:true});ph.addEventListener('pointermove',e=>{const r=ph.getBoundingClientRect();mx=(e.clientX-r.left)/r.width*2-1;my=(e.clientY-r.top)/r.height*2-1;tl()});ph.addEventListener('pointerleave',()=>{mx=my=0;tl()});O.tiltNow=tl;setTimeout(tl,60)}
O.init&&O.init(H,{hear,jump});
draw();new IntersectionObserver(x=>{if(x[0].isIntersecting)quiet();else clearTimeout(tz)},{threshold:.35}).observe(host);
return{root:R,on:()=>mode!=='idle',stop:()=>end(),mode:()=>mode,path:()=>path,hint:v=>{hint=v;quiet()}}}

/* ---- A1 Petals: the web redrawn as one Mural collage (shaped covers, giant name) ---- */
const SHP17=['f6','k11','c','f8','f5','f7'],SHPD17={f6:blob17(6,.045),k11:blob17(11,.018),f8:blob17(8,.03),f5:blob17(5,.05),f7:blob17(7,.04),c:'M.5 0A.5.5 0 1 1 .5 1A.5.5 0 1 1 .5 0Z'};
const shp17=id=>SHP17[Object.keys(D17).indexOf(id)%6];
const FOOT_A17=(top,trailTop)=>`<div class=song style="top:${top}px"><b id=st></b><small id=ss></small><button class="ik kp" id=kp aria-pressed=false>${HRT17}<i id=kl>Like</i></button><button class="ik go" id=go>${PLY17}<i id=gl>Full song</i></button><span class=pbar></span></div><div class=trail style="top:${trailTop}px"><p id=tp></p><div class=r id=tr></div></div>`;
W17.A1={h:866,css:`
.nm1{position:absolute;left:22px;right:22px;top:80px;font-weight:900;letter-spacing:-.065em;line-height:.95;white-space:nowrap;height:76px}
#stg{position:absolute;left:0;top:196px;width:392px;height:404px}
.nd{will-change:transform}.nd .nj img{clip-path:url(#f6)}.nd .nm{position:absolute;left:50%;bottom:-6px;transform:translateX(calc(-50% + var(--cs,0px)));max-width:150px;height:30px;line-height:30px;padding:0 12px;border-radius:15px;background:var(--panel);color:var(--pt);font:700 14px/30px Inter;font-style:normal;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;box-shadow:0 8px 16px -6px var(--sh)}
.nd.mid .nm{display:none}.nd.heard:not(.mid) .nj{filter:saturate(.35) opacity(.75)}
.ring{position:absolute;left:0;top:0;pointer-events:none;transform:rotate(-90deg);transition:transform .5s cubic-bezier(.2,1,.3,1),width .5s,height .5s,opacity .3s;opacity:0;overflow:visible}.ring path{fill:none;stroke:var(--wr,#fff);stroke-width:.03;stroke-linejoin:round;stroke-dasharray:100;stroke-dashoffset:100}
.sample .ring,.next .ring{opacity:1}
.sub{top:156px}
.nd .nm{display:none}
#chips{position:absolute;left:0;top:196px;width:392px;height:404px;pointer-events:none;z-index:6}
.chip{position:absolute;left:0;top:0;transform:translateX(-50%);height:30px;padding:0 12px;border-radius:15px;background:var(--panel);color:var(--pt);font-family:inherit;font-size:14px;font-weight:700;line-height:30px;white-space:nowrap;max-width:150px;overflow:hidden;text-overflow:ellipsis;box-shadow:0 8px 16px -6px var(--sh);pointer-events:auto;transition:left .5s cubic-bezier(.2,1,.3,1),top .5s cubic-bezier(.2,1,.3,1),opacity .3s}
`,html:`<div class=hd><button id=bk class=pl hidden>${BACK17}Back</button><button id=mu class=rb>${SPK17}<i id=ml class=vh></i></button></div><div class=nm1 id=nm aria-hidden=true></div><p class=sub id=sub></p><div id=stg><svg class=ring id=rg viewBox="0 0 1 1" preserveAspectRatio=none aria-hidden=true><path class=rg pathLength=100 id=rgp /></svg></div><div id=chips></div>`+FOOT_A17(628,762),
draw(s,H){const stg=H.$('#stg'),{c,ns,full}=s,nm=H.N[c];
 const SL=[[64,62,108],[330,62,116],[340,262,96],[62,300,104],[250,346,112]],MID=[196,205,full?300:236];
 const place=(e,x,y,d,z)=>{e.style.width=e.style.height=d+'px';e.style.transform=`translate(${x-d/2}px,${y-d/2}px)`;e.style.zIndex=z};
 const want={[c]:1};if(!full)ns.forEach(n=>want[n]=1);
 const nodes=H.keyed(stg,want,id=>{const b=document.createElement('button');b.className='nd';b.innerHTML=`<span class=nj><img alt="" src="${H.SRC(id)}" style="clip-path:url(#${shp17(id)})"></span><i class=nm>${H.N[id]}</i>`;place(b,MID[0],MID[1],30,1);b.style.opacity=0;return b});
 for(const id in nodes){const e=nodes[id],mid=id===c;e.style.opacity=1;if(mid)place(e,...MID,3);else{const i=ns.indexOf(id),p=SL[i];place(e,p[0],p[1],p[2],2);e.style.setProperty('--i',i);e.dataset.cx=p[0]}
  e.classList.toggle('mid',mid);e.classList.toggle('cand',!mid);e.classList.toggle('heard',H.heard().has(id));
  const f=H.fact(id);e.setAttribute('aria-label',mid?((s.mode==='sample'||full?'Stop the sample of ':'Play a sample of ')+nm):`Play a sample of ${H.N[id]}. ${f.line}. Similar to ${nm}.`);const cs=chipShift17(H.N[id].length,e.dataset.cx||0);e.style.setProperty('--cs',cs+'px')}
 const ch=H.$('#chips');for(const e of [...ch.children])if(full||!ns.includes(e.dataset.c)){e.style.opacity=0;e.style.pointerEvents='none';e.dataset.c='';setTimeout(()=>e.remove(),320)}
 if(!full)ns.forEach((id,i)=>{const p=SL[i];let e=ch.querySelector(`[data-c="${id}"]`);if(!e){e=document.createElement('button');e.className='chip';e.dataset.c=id;e.dataset.n=id;e.tabIndex=-1;e.setAttribute('aria-hidden','true');e.textContent=H.N[id];e.style.transition='opacity .3s';e.style.left=(p[0]+chipShift17(H.N[id].length,p[0]))+'px';e.style.top=(p[1]+p[2]/2-24)+'px';e.style.opacity=0;ch.append(e);e.offsetWidth;e.style.transition=''}
  e.style.opacity=1;e.style.left=(p[0]+chipShift17(H.N[id].length,p[0]))+'px';e.style.top=(p[1]+p[2]/2-24)+'px'});
 const r=H.$('#rg');r.style.width=r.style.height=(MID[2]+14)+'px';r.style.transform=`translate(${MID[0]-MID[2]/2-7}px,${MID[1]-MID[2]/2-7}px) rotate(-90deg)`;H.$('#rgp').setAttribute('d',SHPD17[shp17(c)]);
 const e=H.$('#nm');e.textContent=nm;e.style.fontSize=Math.min(78,Math.floor(348/(nm.length*.6)))+'px'}};

/* shared by the Mural options */
const ringRect17=(svg,w,h,rx)=>{svg.setAttribute('viewBox',`0 0 ${w} ${h}`);svg.setAttribute('width',w);svg.setAttribute('height',h);const r=svg.querySelector('rect');r.setAttribute('x',3);r.setAttribute('y',3);r.setAttribute('width',w-6);r.setAttribute('height',h-6);r.setAttribute('rx',rx)};
const chipShift17=(len,cx)=>{const w=Math.min(150,len*7.8+26);return Math.max(8+w/2-cx,Math.min(0,384-w/2-cx))};


/* shared by the Slate options */
const HDR_B17=`<div class=hd><button id=bk class=hb hidden>${BACK17}Back</button><button id=mu class="hb sq1">${SPK17}<i id=ml class=vh></i></button></div>`;
const RING_B17='<svg class=ring aria-hidden=true><rect class=rg pathLength=100 /></svg>';
const TRL_B17=top=>`<div class=trail style="top:${top}px"><p id=tp></p><div class=r id=tr></div></div>`;
const putB17=(e,[x,y,w,h,z])=>{e.style.left=x+'px';e.style.top=y+'px';e.style.width=w+'px';e.style.height=h+'px';e.style.transform=`translateZ(${z}px)`};
const lblB17=(s,H,id,mid)=>{const f=H.fact(id);return mid?((s.mode==='sample'||s.full?'Stop the sample of ':'Play a sample of ')+H.N[id]):`Play a sample of ${H.N[id]}. ${f.line}. Similar to ${H.N[s.c]}.`};
const mkB17=(H,html,cls)=>id=>{const b=document.createElement('button');b.className='p '+(cls||'');b.innerHTML=html(id)+'<span class=pbar></span>';b.style.opacity=0;return b};
const dkB17=i=>i%2===1;
const fsB17=(nm,w,mx,mn)=>Math.max(mn,Math.min(mx,Math.floor(w/(Math.max(...nm.split(' ').map(x=>x.length))*.54))))+'px';
const shortB17=(H,id)=>H.D[id].k?H.D[id].k+' known':'New';

/* ---- B1 Floating panels: the web as one Slate scene, panels at different depths, the current one is the big one ---- */
W17.B1={h:766,tilt:true,css:`
#sc{top:104px;height:540px}
.p{padding:12px}.p .n{font-size:21px}.p .d{margin-top:5px;font-size:12.500px}.p .pic{right:0;bottom:0;width:64px;height:64px}
.p.mid .n{font-size:42px}.p.mid .d{font-size:13px;margin-top:8px;max-width:130px}.p.mid .pic{width:150px;height:150px}.p.mid{padding:16px}
.p .d{padding-right:0}
.nd2{}
#kp{left:24px;top:214px}#go{left:24px;top:270px;width:58px;height:58px}
.fl{position:absolute;pointer-events:none}
.full .cand{opacity:0!important;pointer-events:none}
`,html:HDR_B17+`<p class=sub id=sub></p><div class=scene id=sc><div class=rig id=rg><span id=st class=vh></span><span id=ss class=vh></span><button class=hk id=kp aria-pressed=false style="transform:translateZ(50px)">${HRT17}<i id=kl class=vh>Like</i></button><button class=red id=go style="transform:translateZ(50px)">${PLY17}<i id=gl class=vh>Full song</i></button></div></div>`+TRL_B17(652),
draw(s,H){const rg=H.$('#rg'),{c,ns,full}=s;
 const HERO=[16,36,236,304,20],SL=[[262,0,114,142,-60],[268,156,108,122,30],[184,292,176,118,60],[16,352,160,136,50],[188,424,188,96,10]];
 const want={[c]:1};if(!full)ns.forEach(n=>want[n]=1);
 const nodes=H.keyed(rg,want,mkB17(H,id=>`<span class=n>${H.N[id]}</span><span class=d></span><span class=pic><img alt="" src="${H.SRC(id)}"></span>${RING_B17}`));
 for(const id in nodes){const e=nodes[id],mid=id===c,i=ns.indexOf(id);if(e.dataset.placed!=='1'){putB17(e,[130,120,40,40,-200]);e.offsetWidth;e.dataset.placed='1'}
  e.style.opacity=1;putB17(e,mid?(full?[16,36,360,340,20]:HERO):SL[i]);e.classList.toggle('mid',mid);e.classList.toggle('cand',!mid);e.classList.toggle('dk',!mid&&dkB17(i));e.style.setProperty('--i',i);e.style.zIndex=mid?2:1;
  const f=H.fact(id);const nmE=e.querySelector('.n');nmE.style.fontSize=mid?fsB17(H.N[id],204,42,28):'';e.querySelector('.d').textContent=mid?(s.mode==='sample'?'Sample playing':full?'Whole song':s.first?'You play them most':f.line):(SL[i][2]<130?shortB17(H,id):f.line);e.setAttribute('aria-label',lblB17(s,H,id,mid))}
 const kp=H.$('#kp'),go=H.$('#go');kp.style.left=full?'34px':'30px';go.style.left=full?'92px':'30px';kp.style.top=full?'306px':'214px';go.style.top=full?'302px':'270px'}};


W17.B1.css += 'h1{font-size:22px}.p:not(.mid) .n{font-size:19px}.p .pic{width:56px;height:56px}.p[style*="width:108px"] .pic{width:48px;height:48px}';
const BARS = "url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath fill='%23fff' d='M4 10h3v10H4zm6.500-6h3v16h-3zM17 8h3v12h-3z'/%3E%3C/svg%3E\")";
const QUIET = '.pg{margin-top:0}h1,#mu{display:none}' +
  /* a sound badge on the cover that is playing (the ring round it shows how far the sample has got) */
  '.sample .mid::after,.full .mid::after{content:"";position:absolute;right:8px;bottom:8px;width:34px;height:34px;border-radius:50%;background:#000000b8 ' + BARS + ' center/18px no-repeat;pointer-events:none;z-index:7}' +
  '.sample .mid .nm,.full .mid .nm{display:none}';
window.AnderWeb = {
  stopAll() { const w = document.querySelector('#web'); if (w && w._web && w._web.on()) w._web.stop(); },
  height: s => W17[s + '1'].h,
  mount(host, style, onDraw) {
    if (host._web) host._web.stop();
    if (host._webOff) host._webOff();
    const el = document.createElement('div');
    host.replaceChildren(el);
    const w = webPart17(el, null, '', '1', style);
    const st = document.createElement('style'); st.textContent = QUIET; w.root.append(st);
    host._web = w;
    /* sound stops when the piece leaves the screen or the tab is hidden */
    const io = new IntersectionObserver(x => { if (!x[0].isIntersecting && w.on()) w.stop(); });
    io.observe(host);
    const vis = () => { if (document.hidden && w.on()) w.stop(); };
    document.addEventListener('visibilitychange', vis);
    host._webOff = () => { io.disconnect(); document.removeEventListener('visibilitychange', vis); };
    return w;
  }
};
})();
