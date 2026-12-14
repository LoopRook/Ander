/* Ander product page. Plain script, no libraries. */
(() => {
  const $ = (s, e = document) => e.querySelector(s);
  const $$ = (s, e = document) => [...e.querySelectorAll(s)];
  const reduce = matchMedia('(prefers-reduced-motion: reduce)');

  /* Every made-up artist, with the main colour of their cover */
  const N = {
    a1: 'Pale Cartographer', a2: 'Tallow Kings', a3: 'Cinder Atlas', a4: 'Marlowe Static', a5: 'Dune Telegraph',
    a6: 'Saltglass', a7: 'Velvet Abacus', g1: 'Kestrel Bloom', g2: 'Sunday Foundry', g3: 'Moth Parade',
    g4: 'Fernhouse', g5: 'Lowfield Choir', g6: 'Brass Meridian'
  };
  const cover = k => `covers/${k}.svg`;

  /* Style A's cover shapes: a wavy cookie and a six-petal flower */
  const blob = (n, d) => {
    let p = '';
    for (let i = 0; i <= 120; i++) {
      const a = i / 120 * 2 * Math.PI, r = .5 - d + d * Math.cos(n * a);
      p += (i ? 'L' : 'M') + (.5 + r * Math.cos(a)).toFixed(4) + ' ' + (.5 + r * Math.sin(a)).toFixed(4);
    }
    return p + 'Z';
  };
  $('#fl').setAttribute('d', blob(6, .045));
  $('#ck').setAttribute('d', blob(11, .018));

  /* ------------------------------------------------------------ the phone */
  const phone = $('#phone');
  const frames = { a: $('#fa'), b: $('#fb') };
  const lastC = { a: '#5e6a7f', b: '#5e6a7f' };
  /* The page is light, and dark when the device is set to dark. There is no page theme button: the themes live in Make it yours. */
  const sysDark = matchMedia('(prefers-color-scheme: dark)');
  const state = { style: 'a', theme: sysDark.matches ? 'dark' : 'light', mat: { a: 'frost', b: 'acr' } };
  const THEME = { a: { light: 'soft', dark: 'dark', cover: 'cover', custom: 'custom' }, b: { light: 'light', dark: 'dark', cover: 'cover', custom: 'custom' } };
  const HELP = {
    a: 'Very large type, full-size pictures and shaped covers.',
    b: 'Grey walls, square panels with real shadows, one big fact on each.'
  };

  const post = (k, m) => { const w = frames[k].contentWindow; if (w && frames[k].dataset.ready) w.postMessage(m, '*'); };
  const set = (k, key, v) => post(k, { t: 'set', k: key, v });
  const sendAll = k => {
    set(k, k === 'a' ? 'th' : 'lgt', THEME[k][state.theme]);
    set(k, 'mat', state.mat[k]);
  };

  /* Fit the phone to the screen: whole on a desktop, with room around it on a phone so the page still scrolls */
  const topbar = $('.topbar');
  const size = () => {
    const narrow = innerWidth < 900;
    const navH = topbar ? topbar.offsetHeight : 0;
    const hs = getComputedStyle($('.hero'));
    const w = narrow ? $('.hero').clientWidth - parseFloat(hs.paddingLeft) - parseFloat(hs.paddingRight) : 410;
    const h = narrow ? (innerHeight - navH) * .84 : innerHeight - navH - 32;
    const s = Math.max(.5, Math.min(1, w / 410, h / 838));
    phone.style.setProperty('--s', s);
    phone.style.width = 410 * s + 'px';
    phone.style.height = 838 * s + 'px';
    phone.style.borderRadius = 53 * s + 'px';
  };
  addEventListener('resize', size);
  size();

  const paintTheme = () => {
    document.documentElement.dataset.theme = state.theme;
    const meta = $('meta[name=theme-color]');
    meta.content = state.theme === 'light' ? '#c9cacb' : '#3a3b3f';
  };
  const setC = c => document.documentElement.style.setProperty('--c', c);

  /* The phones of Make it yours (two more iframes, with their own settings) */
  const demo = { a: $('#ya'), b: $('#yb') };
  const everyFrame = () => [...Object.values(frames), ...Object.values(demo)];
  const stopOthers = src => { AnderWeb.stopAll(); for (const f of everyFrame()) if (f !== src) { const w = f.contentWindow; if (w && f.dataset.ready) w.postMessage({ t: 'stop' }, '*'); } };
  /* the page's own rabbit hole starts a sound: every phone stops */
  addEventListener('ander-sound', () => stopOthers(null));

  addEventListener('message', e => {
    const k = Object.keys(frames).find(x => frames[x].contentWindow === e.source);
    const d = k ? null : Object.keys(demo).find(x => demo[x].contentWindow === e.source);
    if (!k && !d) return;
    const m = e.data || {};
    if (d) {
      if (m.t === 'ready') { demo[d].dataset.ready = 1; sendDemo(d); }
      else if (m.t === 'sound') stopOthers(demo[d]);
      return;
    }
    if (m.t === 'ready') { frames[k].dataset.ready = 1; sendAll(k); }
    else if (m.t === 'c') { lastC[k] = m.c; if (k === state.style) { setC(m.c); paintTheme(); } }
    else if (m.t === 'sound') stopOthers(frames[k]);
  });

  /* A sound never plays on in a phone you can't see */
  new IntersectionObserver(x => { if (!x[0].isIntersecting) for (const k in frames) post(k, { t: 'stop' }); }).observe(phone);

  const press = (group, v) => { for (const b of group.children) b.setAttribute('aria-pressed', b.dataset.v === v); };
  const pressKey = (key, v) => $$(`.seg[data-k=${key}]`).forEach(g => press(g, v));

  /* Changing the style changes the page's height. Keep the part the reader is looking at where it is. */
  const keepPlace = fn => {
    const y = innerHeight * .3;
    const spots = $$('.hero, #more .part, .credit');
    const el = spots.find(e => { const r = e.getBoundingClientRect(); return r.top <= y && r.bottom > y; });
    let frac = 0;
    if (el) { const r = el.getBoundingClientRect(); frac = (y - r.top) / Math.max(1, r.height); }
    fn();
    if (!el) return;
    const r = el.getBoundingClientRect();
    scrollBy({ top: r.top + frac * r.height - y, behavior: 'instant' });
  };

  const show = () => {
    const k = state.style;
    document.documentElement.dataset.style = k;
    for (const o in frames) {
      if (o !== k) { post(o, { t: 'stop' }); frames[o].hidden = true; }
    }
    const f = frames[k];
    if (!f.getAttribute('src')) f.src = f.dataset.src;
    f.hidden = false;
    $$('.only-a').forEach(e => e.hidden = k !== 'a');
    $$('.only-b').forEach(e => e.hidden = k !== 'b');
    $('#style-help').textContent = HELP[k];
    pressKey('style', k);
    setC(lastC[k]);
    paintTheme();
    showDemo();
  };


  document.addEventListener('click', e => {
    const b = e.target.closest('.seg[data-k] button');
    if (!b) return;
    const g = b.parentElement, v = b.dataset.v;
    pressKey('style', v);
    if (v !== state.style) { state.style = v; keepPlace(() => { show(); mixAll(); drawWeb(); }); }
  });
  /* The device's own light or dark moves the page and the first phone with it */
  sysDark.addEventListener('change', e => {
    state.theme = e.matches ? 'dark' : 'light';
    paintTheme();
    for (const k in frames) set(k, k === 'a' ? 'th' : 'lgt', THEME[k][state.theme]);
    if (!ys.touched) { ys.theme = state.theme; for (const k in demo) sendDemo(k); drawDemoControls(); }
  });

  /* ------------------------------------------------------------ Make it yours: a phone of its own
     Its controls change only this phone. It follows the page's style (Mural or Slate). */
  const SW = {
    a: { bg: [['#f6efe2', 'Cream'], ['#dfe8dc', 'Sage'], ['#dbe4f2', 'Pale blue'], ['#1d2433', 'Navy'], ['#20281f', 'Forest']],
         ink: [['#141416', 'Black'], ['#b3261e', 'Red'], ['#1f4aa8', 'Blue'], ['#1c6b45', 'Green'], ['#6a35b0', 'Purple']],
         kb: 'cbg', ki: 'cin', lb: 'Background', li: 'Lettering' },
    b: { bg: [['#b9c8da', 'Blue'], ['#d6cfc2', 'Sand'], ['#bfcabb', 'Sage'], ['#2c3a55', 'Navy'], ['#4a2c33', 'Wine']],
         ink: [['#e4354a', 'Red'], ['#f07a1f', 'Orange'], ['#1f8a56', 'Green'], ['#2462d6', 'Blue'], ['#7a3fd0', 'Purple']],
         kb: 'cwl', ki: 'cac', lb: 'Background', li: 'Accent' }
  };
  /* what each phone starts with (the same as the colours its own Custom theme opens on) */
  const ys = { theme: state.theme, touched: false, mat: { a: 'frost', b: 'acr' }, shp: 'float', mst: 'names', csd: 'acr',
    cus: { a: { bg: '#f6efe2', ink: '#1c6b45' }, b: { bg: '#b9c8da', ink: '#e4354a' } } };
  const dpost = (k, m) => { const w = demo[k].contentWindow; if (w && demo[k].dataset.ready) w.postMessage(m, '*'); };
  const dset = (k, key, v) => dpost(k, { t: 'set', k: key, v });
  const sendCustom = k => { dpost(k, { t: 'pick', k: SW[k].kb, c: ys.cus[k].bg }); dpost(k, { t: 'pick', k: SW[k].ki, c: ys.cus[k].ink }); };
  function sendDemo(k) {
    dset(k, k === 'a' ? 'th' : 'lgt', THEME[k][ys.theme]);
    if (ys.theme === 'custom') sendCustom(k);
    dset(k, 'mat', ys.mat[k]);
    dset(k, 'shp', ys.shp);
    if (k === 'b') { dset(k, 'mst', ys.mst); dset(k, 'csd', ys.csd); }
  }
  const ypress = (key, v) => $$(`.seg[data-y=${key}]`).forEach(g => press(g, v));
  const swatches = (list, cur) => list.map(([c, n]) =>
    `<button type="button" class="sw" data-c="${c}" style="--sw:${c}" aria-label="${n}" title="${n}" aria-pressed="${c === cur}"></button>`).join('');
  let swStyle = '';
  function drawDemoControls() {
    const k = state.style, w = SW[k];
    ypress('theme', ys.theme); ypress('mat', ys.mat[k]); ypress('shp', ys.shp); ypress('mst', ys.mst); ypress('csd', ys.csd);
    $('#ycus').hidden = ys.theme !== 'custom';
    $('#y-lbg').textContent = w.lb; $('#y-lin').textContent = w.li;
    /* the swatches are built once per style; a press only moves aria-pressed, so keyboard focus stays on the swatch */
    if (swStyle !== k) { swStyle = k; $('#y-bg').innerHTML = swatches(w.bg, ys.cus[k].bg); $('#y-in').innerHTML = swatches(w.ink, ys.cus[k].ink); }
    else for (const [id, cur] of [['#y-bg', ys.cus[k].bg], ['#y-in', ys.cus[k].ink]]) for (const b of $$(id + ' .sw')) b.setAttribute('aria-pressed', String(b.dataset.c === cur));
    $('#y-cs').hidden = !(k === 'b' && ys.mst === 'cubes');
  }
  let demoWanted = false;
  function showDemo() {
    const k = state.style;
    for (const o in demo) if (o !== k) { const w = demo[o].contentWindow; if (w && demo[o].dataset.ready) w.postMessage({ t: 'stop' }, '*'); demo[o].hidden = true; }
    if (demoWanted && !demo[k].getAttribute('src')) demo[k].src = k === 'a' ? 'phone-a.html' : 'phone-b.html';
    demo[k].hidden = false;
    drawDemoControls();
    sizeDemo();
  }
  const phone2 = $('#phone2'), yslot = $('#yslot');
  function sizeDemo() {
    const narrow = innerWidth < 900, navH = topbar ? topbar.offsetHeight : 0;
    const w = yslot.clientWidth || 410, h = narrow ? (innerHeight - navH) * .84 : innerHeight - navH - 32;
    const s = Math.max(.5, Math.min(1, w / 410, h / 838));
    phone2.style.setProperty('--s', s);
    phone2.style.width = 410 * s + 'px';
    phone2.style.height = 838 * s + 'px';
    phone2.style.borderRadius = 53 * s + 'px';
  }
  addEventListener('resize', sizeDemo);
  /* The phone loads when the reader gets near, and stops its sound when it leaves */
  new IntersectionObserver(x => {
    if (x[0].isIntersecting) { demoWanted = true; showDemo(); }
    else for (const k in demo) dpost(k, { t: 'stop' });
  }, { rootMargin: '700px 0px' }).observe(phone2);
  new IntersectionObserver(x => { if (!x[0].isIntersecting) for (const k in demo) dpost(k, { t: 'stop' }); }).observe(phone2);

  $('#yctl').addEventListener('click', e => {
    const k = state.style;
    const sw = e.target.closest('.sw');
    if (sw) {
      const isBg = sw.parentElement.id === 'y-bg';
      ys.cus[k][isBg ? 'bg' : 'ink'] = sw.dataset.c;
      dpost(k, { t: 'pick', k: isBg ? SW[k].kb : SW[k].ki, c: sw.dataset.c });
      drawDemoControls();
      return;
    }
    const b = e.target.closest('.seg[data-y] button');
    if (!b) return;
    const key = b.parentElement.dataset.y, v = b.dataset.v;
    if (key === 'theme') { ys.theme = v; ys.touched = true; dset(k, k === 'a' ? 'th' : 'lgt', THEME[k][v]); if (v === 'custom') sendCustom(k); }
    else if (key === 'mat') { ys.mat[k] = v; dset(k, 'mat', v); }
    else { ys[key] = v; dset(k, key, v); }
    drawDemoControls();
  });
  show();

  /* The floating style switch shows once the main one has scrolled out of sight above, and only then */
  const dock = $('#dock');
  const setDock = on => { dock.classList.toggle('on', on); dock.inert = !on; dock.setAttribute('aria-hidden', String(!on)); };
  /* Checked on scroll, not by an observer: a jump from far above to far below changes no visibility but still changes the answer */
  const mainStyle = $('.controls .seg[data-k=style]');
  let tick = 0;
  const checkDock = () => { tick = 0; const navH = topbar ? topbar.offsetHeight : 0; setDock(mainStyle.getBoundingClientRect().bottom < navH); };
  const queueDock = () => { if (!tick) tick = requestAnimationFrame(checkDock); };
  addEventListener('scroll', queueDock, { passive: true });
  addEventListener('resize', queueDock);
  checkDock();

  /* ------------------------------------------------------------ Your Mix */
  const K = ['a1', 'a5', 'a6', 'a2', 'a4', 'a7', 'a3'];
  const SLOT = [[78, 18, 236], [12, 54, 92], [286, 0, 92], [12, 206, 102], [284, 206, 96]];
  const CLIP = ['url(#cookie)', 'circle(50%)', 'url(#flower)', 'url(#flower)', 'circle(50%)'];
  const BSLOT = [[0, 0, 236], [176, 26, 168], [250, 4, 138], [300, 58, 92]];
  let ord = K.slice(0, 5), ordB = [...K];
  const cl = $('#cluster'), box = $('#mixbox'), nlist = $('#nlist');
  cl.innerHTML = ord.map(a => `<button type="button" data-a="${a}"><img src="${cover(a)}" alt="" width="236" height="236"></button>`).join('');
  box.insertAdjacentHTML('afterbegin', K.map(a => `<button type="button" class="bc" data-a="${a}"><img src="${cover(a)}" alt="" width="236" height="236"></button>`).join(''));
  nlist.innerHTML = K.map(a => `<li><button type="button" data-n="${a}">${N[a]}</button></li>`).join('');
  const text = o => {
    $('#led').textContent = `Led by ${N[o[0]]}`;
    $('#ledsub').textContent = `One mix, with ${N[o[1]]}, ${N[o[2]]} and songs you haven't heard.`;
  };
  const mixA = () => {
    ord.forEach((a, i) => {
      const b = $(`[data-a=${a}]`, cl), [x, y, w] = SLOT[i];
      b.style.left = x / 392 * 100 + '%';
      b.style.top = y / 322 * 100 + '%';
      b.style.width = w / 392 * 100 + '%';
      b.style.zIndex = i ? 2 : 1;
      $('img', b).style.clipPath = CLIP[i];
      b.setAttribute('aria-label', i ? `Let ${N[a]} lead the mix` : `${N[a]} leads the mix. Tap to pass the lead on.`);
    });
  };
  const mixB = () => {
    const lead = ordB[0];
    for (const b of $$('.bc', box)) {
      const i = ordB.indexOf(b.dataset.a), s = BSLOT[Math.min(i, 3)];
      b.classList.toggle('off', i > 3);
      b.classList.toggle('deep', i === 3);
      b.classList.toggle('back', i === 2);
      b.style.left = s[0] / 392 * 100 + '%';
      b.style.top = s[1] / 300 * 100 + '%';
      b.style.width = s[2] / 392 * 100 + '%';
      b.style.zIndex = 4 - Math.min(i, 3);
      b.tabIndex = i > 3 ? -1 : 0;
      b.setAttribute('aria-label', i ? `Let ${N[b.dataset.a]} lead the mix` : `${N[lead]} leads the mix`);
      if (i > 3) b.setAttribute('aria-hidden', 'true'); else b.removeAttribute('aria-hidden');
    }
    nlist.style.setProperty('--i', K.indexOf(lead));
    $$('button', nlist).forEach(b => b.setAttribute('aria-current', String(b.dataset.n === lead)));
  };
  const mixAll = () => { text(state.style === 'a' ? ord : ordB); mixA(); mixB(); };
  cl.addEventListener('click', e => {
    const b = e.target.closest('button');
    if (!b) return;
    const a = b.dataset.a;
    ord = a === ord[0] ? [...ord.slice(1), a] : [a, ...ord.filter(x => x !== a)];
    mixAll();
  });
  const takeB = a => { if (a === ordB[0]) return; ordB = [a, ...ordB.filter(x => x !== a)]; mixAll(); };
  box.addEventListener('click', e => { const b = e.target.closest('.bc'); if (b) takeB(b.dataset.a); });
  nlist.addEventListener('click', e => { const b = e.target.closest('[data-n]'); if (b) takeB(b.dataset.n); });

  /* The play buttons open the player in the phone, on this song */
  const playIn = (a, title, sub) => {
    const f = state.style;
    if (!frames[f].dataset.ready) return;
    frames[f].contentWindow.postMessage({ t: 'play', a, title, sub }, '*');
    phone.scrollIntoView({ behavior: reduce.matches ? 'auto' : 'smooth', block: 'center' });
  };
  $('#plA').addEventListener('click', () => playIn(ord[0], 'Your Mix', `Led by ${N[ord[0]]}`));
  $('#plB').addEventListener('click', () => playIn(ordB[0], 'Your Mix', `Led by ${N[ordB[0]]}`));
  mixAll();

  /* ------------------------------------------------------------ Go somewhere new (silent) */
  /* The same web as in the phones, drawn by web.js: Petals in Mural, Floating panels in Slate. */
  const web = $('#web'), webfit = $('#webfit');
  let webStyle = '';
  const fitWeb = () => {
    const h = AnderWeb.height(webStyle);
    const s = Math.min(1, webfit.clientWidth / 392);
    web.style.height = h + 'px';
    web.style.transform = `scale(${s})`;
    web.style.marginLeft = Math.max(0, (webfit.clientWidth - 392 * s) / 2) + 'px';
    webfit.style.height = h * s + 'px';
  };
  const drawWeb = () => {
    const st = state.style === 'a' ? 'A' : 'B';
    if (st === webStyle) return;
    webStyle = st;
    AnderWeb.mount(web, st);
    fitWeb();
  };
  addEventListener('resize', () => { if (webStyle) fitWeb(); });
  drawWeb();

  /* ------------------------------------------------------------ How long have you got? */
  const FIT = {
    15: { a: 'g6', show: 'How Clocks Work', t: 'Clocks with one hand', left: 9, p: 78, fk: '#9a6f26' },
    30: { a: 'g5', show: 'The Late Shift', t: 'The long way round', left: 21, p: 62, fk: '#45468f' },
    60: { a: 'g5', show: 'The Late Shift', t: 'Two left turns', len: 84, fk: '#45468f' }
  };
  let fitNow = 30;
  const fit = m => {
    fitNow = m;
    const x = FIT[m];
    for (const b of $$('.mins button')) b.setAttribute('aria-pressed', b.dataset.m === String(m));
    $('.fit').style.setProperty('--fk', x.fk);
    $('#ep').innerHTML = `<div class="et"><span class="show">${x.show}</span><b>${x.t}</b>` +
      `<div class="bar"><i style="width:${x.left ? x.p : 0}%"></i></div>` +
      (x.left ? `<span class="left">${x.left} minutes left</span>` : `<span class="left">${x.len} minutes, not started</span>`) +
      `</div><img src="${cover(x.a)}" alt="" width="112" height="112">` +
      `<button type="button" class="plb" aria-label="Play ${x.t}"><svg aria-hidden="true"><use href="#i-play"/></svg></button>`;
  };
  $('.mins').addEventListener('click', e => { const b = e.target.closest('button'); if (b) fit(+b.dataset.m); });
  $('#ep').addEventListener('click', e => { if (e.target.closest('.plb')) { const x = FIT[fitNow]; playIn(x.a, x.t, x.show); } });
  fit(30);
})();
