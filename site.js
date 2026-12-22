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
  /* The page is light, and dark when the device is set to dark. There is no page theme button: Theme, under Make it yours, changes only the phone. */
  const sysDark = matchMedia('(prefers-color-scheme: dark)');
  const state = { style: 'a', theme: sysDark.matches ? 'dark' : 'light' };
  /* Mural: Light, Dark, System, Custom. Slate keeps From cover and has no System. */
  const THEME = {
    a: { light: 'soft', dark: 'dark', system: 'system', custom: 'custom' },
    b: { light: 'light', dark: 'dark', cover: 'cover', custom: 'custom' }
  };
  const THEMES = {
    a: [['light', 'Light'], ['dark', 'Dark'], ['system', 'System'], ['custom', 'Custom']],
    b: [['light', 'Light'], ['dark', 'Dark'], ['cover', 'From cover'], ['custom', 'Custom']]
  };
  const themeFallback = k => k === 'a' ? 'system' : (sysDark.matches ? 'dark' : 'light');

  const post = (k, m) => { const w = frames[k].contentWindow; if (w && frames[k].dataset.ready) w.postMessage(m, '*'); };
  const set = (k, key, v) => post(k, { t: 'set', k: key, v });

  /* Fit the phone to the screen: whole on a desktop, with room around it on a phone so the page still scrolls */
  const size = () => {
    const narrow = innerWidth < 900;
    const hs = getComputedStyle($('.hero'));
    const w = narrow ? $('.hero').clientWidth - parseFloat(hs.paddingLeft) - parseFloat(hs.paddingRight) : 410;
    const h = narrow ? innerHeight * .84 : innerHeight - 32;
    const s = Math.max(.5, Math.min(1, w / 410, h / 838));
    phone.style.setProperty('--s', s);
    phone.parentElement.style.setProperty('--s', s); // the shapes around the phone grow and shrink with it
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
  /* the page's light or dark: what the Theme buttons say (Light, Dark, or System for the device); Custom and From cover keep it */
  const pageTheme = () => { const t = ys.theme; state.theme = t === 'light' || t === 'dark' ? t : t === 'system' || !ys.touched ? (sysDark.matches ? 'dark' : 'light') : state.theme; paintTheme(); };

  const stopOthers = src => { AnderWeb.stopAll(); for (const f of Object.values(frames)) if (f !== src) { const w = f.contentWindow; if (w && f.dataset.ready) w.postMessage({ t: 'stop' }, '*'); } };
  /* the page's own Try something new starts a sound: every phone stops */
  addEventListener('ander-sound', () => stopOthers(null));

  addEventListener('message', e => {
    const k = Object.keys(frames).find(x => frames[x].contentWindow === e.source);
    if (!k) return;
    const m = e.data || {};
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
    if (!(ys.theme in THEME[k])) ys.theme = themeFallback(k);
    document.documentElement.dataset.style = k;
    for (const o in frames) {
      if (o !== k) { post(o, { t: 'stop' }); frames[o].hidden = true; }
    }
    const f = frames[k];
    if (!f.getAttribute('src')) f.src = f.dataset.src;
    f.hidden = false;
    $$('.only-a').forEach(e => e.hidden = k !== 'a');
    $$('.only-b').forEach(e => e.hidden = k !== 'b');
    pressKey('style', k);
    setC(lastC[k]);
    pageTheme();
    /* the controls under the phone drive whichever style is showing: bring its phone up to what they say */
    if (f.dataset.ready) sendAll(k);
    drawDemoControls();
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
    if (!ys.touched || ys.theme === 'system') { state.theme = e.matches ? 'dark' : 'light'; paintTheme(); }
    if (!ys.touched) { ys.theme = state.theme; for (const k in frames) sendTheme(k); drawDemoControls(); }
    else if (ys.theme === 'system') sendTheme(state.style);
  });

  /* ------------------------------------------------------------ Make it yours
     The controls under Style change the phone beside them. Theme also sets the page's light or dark (System follows the device). */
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
  const sendCustom = k => { post(k, { t: 'pick', k: SW[k].kb, c: ys.cus[k].bg }); post(k, { t: 'pick', k: SW[k].ki, c: ys.cus[k].ink }); };
  function sendTheme(k) {
    set(k, k === 'a' ? 'th' : 'lgt', THEME[k][ys.theme]);
    if (ys.theme === 'custom') sendCustom(k);
  }
  function sendAll(k) {
    sendTheme(k);
    set(k, 'mat', ys.mat[k]);
    set(k, 'shp', ys.shp);
    if (k === 'b') { set(k, 'mst', ys.mst); set(k, 'csd', ys.csd); }
  }
  const ypress = (key, v) => $$(`.seg[data-y=${key}]`).forEach(g => press(g, v));
  const swatches = (list, cur) => list.map(([c, n]) =>
    `<button type="button" class="sw" data-c="${c}" style="--sw:${c}" aria-label="${n}" title="${n}" aria-pressed="${c === cur}"></button>`).join('');
  let swStyle = '', themeStyle = '';
  function drawDemoControls() {
    const k = state.style, w = SW[k];
    if (themeStyle !== k) {
      themeStyle = k;
      $('.seg[data-y=theme]').innerHTML = THEMES[k].map(([v, l]) =>
        `<button type="button" data-v="${v}" aria-pressed="${v === ys.theme}">${l}</button>`).join('');
    }
    ypress('theme', ys.theme); ypress('mat', ys.mat[k]); ypress('shp', ys.shp); ypress('mst', ys.mst); ypress('csd', ys.csd);
    $('#ycus').hidden = ys.theme !== 'custom';
    $('#y-lbg').textContent = w.lb; $('#y-lin').textContent = w.li;
    /* the swatches are built once per style; a press only moves aria-pressed, so keyboard focus stays on the swatch */
    if (swStyle !== k) { swStyle = k; $('#y-bg').innerHTML = swatches(w.bg, ys.cus[k].bg); $('#y-in').innerHTML = swatches(w.ink, ys.cus[k].ink); }
    else for (const [id, cur] of [['#y-bg', ys.cus[k].bg], ['#y-in', ys.cus[k].ink]]) for (const b of $$(id + ' .sw')) b.setAttribute('aria-pressed', String(b.dataset.c === cur));
    $('#y-cs').hidden = !(k === 'b' && ys.mst === 'cubes');
  }
  $('#yctl').addEventListener('click', e => {
    const k = state.style;
    const sw = e.target.closest('.sw');
    if (sw) {
      const isBg = sw.parentElement.id === 'y-bg';
      ys.cus[k][isBg ? 'bg' : 'ink'] = sw.dataset.c;
      post(k, { t: 'pick', k: isBg ? SW[k].kb : SW[k].ki, c: sw.dataset.c });
      drawDemoControls();
      return;
    }
    const b = e.target.closest('.seg[data-y] button');
    if (!b) return;
    const key = b.parentElement.dataset.y, v = b.dataset.v;
    if (key === 'theme') { ys.theme = v; ys.touched = true; sendTheme(k); pageTheme(); }
    else if (key === 'mat') { ys.mat[k] = v; set(k, 'mat', v); }
    else { ys[key] = v; set(k, key, v); }
    drawDemoControls();
  });
  show();

  /* The floating style switch shows once the main one has scrolled out of sight above, and only then */
  const dock = $('#dock');
  const setDock = on => { dock.classList.toggle('on', on); dock.inert = !on; dock.setAttribute('aria-hidden', String(!on)); };
  /* Checked on scroll, not by an observer: a jump from far above to far below changes no visibility but still changes the answer */
  const mainStyle = $('.controls .seg[data-k=style]');
  let tick = 0;
  const checkDock = () => { tick = 0; setDock(mainStyle.getBoundingClientRect().bottom < 0); };
  const queueDock = () => { if (!tick) tick = requestAnimationFrame(checkDock); };
  addEventListener('scroll', queueDock, { passive: true });
  addEventListener('resize', queueDock);
  checkDock();

  /* ------------------------------------------------------------ Your Mix */
  const K = ['a5', 'a1', 'a6', 'a2', 'a4', 'a7', 'a3']; // led by another artist than the phone at the top, so the two don't repeat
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
    $('#ledsub').textContent = `With ${N[o[1]]}, ${N[o[2]]} and songs that are new to you.`;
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

  /* ------------------------------------------------------------ Try something new */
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
