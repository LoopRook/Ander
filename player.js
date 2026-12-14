/* Ander page: the player, lyrics and Automix parts. Plain script, no libraries. Everything here is silent.
   The numbers (sizes, timings, falloffs) are the app's own, drawn in CSS and JS. Sizes are in "u": one dp of the
   410 wide phone, scaled to the card. */
(() => {
  'use strict';
  const $ = (s, e = document) => e.querySelector(s);
  const $$ = (s, e = document) => [...e.querySelectorAll(s)];
  const RM = matchMedia('(prefers-reduced-motion: reduce)');
  const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
  const lerp = (a, b, t) => a + (b - a) * t;
  const el = (tag, cls, html) => { const e = document.createElement(tag); if (cls) e.className = cls; if (html != null) e.innerHTML = html; return e; };
  const fmt = s => { s = Math.max(0, Math.floor(s)); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'); };
  const cover = k => `covers/${k}.svg`;
  const esc = s => s.replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const ease = t => t < .5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
  const bez = (x1, y1, x2, y2) => t => { // cubic-bezier easing by bisection
    let lo = 0, hi = 1, s = t;
    for (let i = 0; i < 18; i++) { s = (lo + hi) / 2; const x = 3 * (1 - s) * (1 - s) * s * x1 + 3 * (1 - s) * s * s * x2 + s * s * s; if (x < t) lo = s; else hi = s; }
    return 3 * (1 - s) * (1 - s) * s * y1 + 3 * (1 - s) * s * s * y2 + s * s * s;
  };

  /* The invented songs of the player. The four mesh colours are taken from each cover. */
  const SONGS = [
    { k: 'a1', t: 'Paper Lighthouse', a: 'Pale Cartographer', d: 214, m: ['#5e6a7f', '#894147', '#d9b98c', '#191d25'] },
    { k: 'g2', t: 'Kiln Season', a: 'Sunday Foundry', d: 187, m: ['#be684a', '#7e3b27', '#e9c3a8', '#4a2114'] },
    { k: 'g5', t: 'Quiet Engine Room', a: 'Lowfield Choir', d: 251, m: ['#66589d', '#2e2f62', '#ffd98a', '#111128'] },
    { k: 'g4', t: 'Moss Telephone', a: 'Fernhouse', d: 198, m: ['#4d7f41', '#88ae6f', '#365a2d', '#c9dfa8'] }
  ];
  /* The four drifting Live colours for every drawn cover the phones can play (the four demo songs come from SONGS above). */
  const MESH = {
    a1: ['#5e6a7f', '#894147', '#d9b98c', '#191d25'], a2: ['#965e59', '#5c3431', '#e6b7a4', '#211416'],
    a3: ['#82242c', '#3f1118', '#e9a27d', '#1a0c10'], a4: ['#7f4646', '#49282b', '#e8bfae', '#1d1316'],
    a5: ['#776d5c', '#474137', '#e8d7b5', '#1c1a16'], a6: ['#567a98', '#2d4763', '#c4e0f0', '#101a26'],
    a7: ['#7f5658', '#4a2d33', '#ecc5bd', '#201417'], g1: ['#26788c', '#124b5e', '#b7e6e8', '#0d1d24'],
    g2: ['#be684a', '#7e3b27', '#e9c3a8', '#4a2114'], g3: ['#832c78', '#441540', '#f0b6e4', '#210d20'],
    g4: ['#4d7f41', '#88ae6f', '#365a2d', '#c9dfa8'], g5: ['#66589d', '#2e2f62', '#ffd98a', '#111128'],
    g6: ['#9a6f26', '#553b12', '#f4d894', '#211a0c'], g7: ['#4a5d7a', '#2a3852', '#c4d4e8', '#101722'],
    g8: ['#8a5a3f', '#523222', '#e8c3a4', '#1e1410'], g9: ['#6f4a2e', '#402a1a', '#dfc09c', '#1a120c'],
    g10: ['#a85a72', '#643247', '#f0c0cf', '#22121a'], g11: ['#2f7f6a', '#175246', '#b6e6d8', '#0c1f1a'],
    g12: ['#8a8f99', '#525862', '#dfe3ea', '#181b20'], g13: ['#a08a2a', '#5e5017', '#f0e0a0', '#211c0c']
  };

  const IC = {
    play: 'M8 5v14l11-7z',
    pause: 'M6 5h4v14H6zm8 0h4v14h-4z',
    prev: 'M6 6h2.2v12H6zm3.6 6L18 18V6z',
    next: 'M15.8 6H18v12h-2.2zM6 18l8.4-6L6 6z',
    shuffle: 'M10.6 9.2 7.7 6.3 6.3 7.7l2.9 2.9zM14.5 4l2.3 2.3L4 19.1l1.4 1.4L18.2 7.7 20.5 10V4zm.5 9.4-1.4 1.4 2.8 2.8L14.5 20H20v-5.5l-2.3 2.3z',
    repeat: 'M7 7h10v3l4-4-4-4v3H5v6h2zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2z',
    heart: 'M12 21.3 10.6 20C5.4 15.3 2 12.2 2 8.5 2 5.4 4.4 3 7.5 3c1.7 0 3.4.8 4.5 2.1C13.1 3.8 14.8 3 16.5 3 19.6 3 22 5.4 22 8.5c0 3.7-3.400 6.800-8.600 11.500z',
    dots: 'M12 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4zm0 6a2 2 0 1 0 0-4 2 2 0 0 0 0 4zm0 6a2 2 0 1 0 0-4 2 2 0 0 0 0 4z',
    lyrics: 'M20 2H4a2 2 0 0 0-2 2v18l4-4h14a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2zm-2 12H6v-2h12zm0-3H6V9h12zm0-3H6V6h12z',
    bed: 'M7 13a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm12-6h-8v7H3V5H1v15h2v-3h18v3h2v-9a4 4 0 0 0-4-4z',
    queue: 'M15 6H3v2h12zm0 4H3v2h12zM3 16h8v-2H3zM17 6v8.2a3 3 0 1 0 2 2.800V8h3V6z',
    /* the bar's tabs (outlined when idle, filled when chosen), the playlist button and the outlined play on a paused cover */
    home: 'M12 5.69l5 4.5V18h-2v-6H9v6H7v-7.81l5-4.5M12 3L2 12h3v8h6v-6h2v6h6v-8h3L12 3z',
    homeF: 'M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z',
    search: 'M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
    searchF: 'M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zM9.5 14C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z M9.5 6.2a3.3 3.3 0 1 0 0 6.6 3.3 3.3 0 0 0 0-6.6z',
    lib: 'M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm0 14H8V4h12v12zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm11.5 8c1.38 0 2.5-1.12 2.5-2.5V7h2.5V5h-4v4.51c-.42-.32-.93-.51-1.5-.51-1.38 0-2.5 1.12-2.5 2.5s1.12 2.5 2.5 2.5z',
    libF: 'M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 5h-3v5.5c0 1.38-1.12 2.5-2.5 2.5S10 13.88 10 12.5s1.12-2.5 2.5-2.5c.57 0 1.08.19 1.5.51V5h4v2zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6z',
    plAdd: 'M14 10H3v2h11v-2zm0-4H3v2h11V6zm4 8v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM3 16h7v-2H3v2z',
    playO: 'M10 8.64 15.27 12 10 15.36V8.64M8 5v14l11-7L8 5z',
    /* the podcast and music-note tabs of the phones (the note is used on the swapped bar tab) */
    note: 'M9.3 5.1v10.7a3.4 3.4 0 1 0 2.3 3.2V9.3l7-1.6v5.8a3.4 3.4 0 1 0 2.3 3.2V3.9c0-.7-.6-1.2-1.3-1.1l-9 2c-.7.1-1.3.6-1.3 1.3z',
    noteF: 'M9.3 5.1v10.7a3.4 3.4 0 1 0 2.3 3.2V9.3l7-1.6v5.8a3.4 3.4 0 1 0 2.3 3.2V3.9c0-.7-.6-1.2-1.3-1.1l-9 2c-.7.1-1.3.6-1.3 1.3z'
  };
  const ic = (n, c) => `<svg class="${c || 'i'}" viewBox="0 0 24 24" aria-hidden="true"><path d="${IC[n]}"/></svg>`;
  /* two-tone tab glyphs (the podcast ring and its dot) drawn as their own SVG */
  const TIC = {
    pod: '<path d="M12 8.6a2.9 2.9 0 1 1 0 5.8 2.9 2.9 0 0 1 0-5.8zM9.7 15.8h4.6c.6 0 1 .5.9 1.1l-.7 4c-.1.6-.6 1-1.2 1h-2.6c-.6 0-1.1-.4-1.2-1l-.7-4c-.1-.6.3-1.1.9-1.1z"/><path d="M6.3 17.2a7.6 7.6 0 1 1 11.4 0" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round"/>',
    podF: '<path d="M12 8.6a2.9 2.9 0 1 1 0 5.8 2.9 2.9 0 0 1 0-5.8zM9.7 15.8h4.6c.6 0 1 .5.9 1.1l-.7 4c-.1.6-.6 1-1.2 1h-2.6c-.6 0-1.1-.4-1.2-1l-.7-4c-.1-.6.3-1.1.9-1.1z"/><path d="M6.3 17.2a7.6 7.6 0 1 1 11.4 0" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round"/>'
  };
  const tabIcon = n => TIC[n] ? `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${TIC[n]}</svg>` : ic(n);
  const DEFAULT_TABS = [
    { k: 'home', label: 'Home', i: 'home', iF: 'homeF' },
    { k: 'search', label: 'Search', i: 'search', iF: 'searchF' },
    { k: 'lib', label: 'Library', i: 'lib', iF: 'libF' }
  ];

  /* Runs fn every frame while on. With reduced motion it runs once a second instead, so a clock the reader started still moves
     but nothing animates. */
  function runner(fn) {
    let on = false, raf = 0, last = 0, iv = 0;
    const frame = t => { if (!on) return; fn(Math.min(100, last ? t - last : 16)); last = t; raf = requestAnimationFrame(frame); };
    const api = {
      start() { if (on) return; on = true; last = 0; if (RM.matches) iv = setInterval(() => fn(1000), 1000); else raf = requestAnimationFrame(frame); },
      stop() { on = false; cancelAnimationFrame(raf); clearInterval(iv); },
      get on() { return on; }
    };
    RM.addEventListener('change', () => { if (on) { api.stop(); api.start(); } });
    return api;
  }
  /* Calls cb(true) while node is on screen and the tab is showing */
  function presence(node, cb) {
    let vis = false, doc = !document.hidden;
    const upd = () => cb(vis && doc);
    new IntersectionObserver(es => { vis = es[es.length - 1].isIntersecting; upd(); }, { rootMargin: '60px' }).observe(node);
    document.addEventListener('visibilitychange', () => { doc = !document.hidden; upd(); });
  }
  let uid = 0;
  function seg(label, opts, init, cb) {
    const id = 'pl-lab-' + (++uid);
    const wrap = el('div', 'ctl');
    wrap.append(el('p', 'lab', esc(label)));
    wrap.firstChild.id = id;
    const g = el('div', 'seg'); g.setAttribute('role', 'group'); g.setAttribute('aria-labelledby', id);
    for (const [v, txt] of opts) {
      const b = el('button'); b.type = 'button'; b.textContent = txt; b.dataset.v = v; b.setAttribute('aria-pressed', String(v === init)); g.append(b);
    }
    g.addEventListener('click', e => {
      const b = e.target.closest('button'); if (!b) return;
      for (const c of g.children) c.setAttribute('aria-pressed', String(c === b));
      cb(b.dataset.v);
    });
    wrap.append(g);
    return wrap;
  }

  /* One SVG filter for the pencil look of the Sketch Wave change */
  document.body.insertAdjacentHTML('beforeend',
    '<svg width="0" height="0" style="position:absolute" aria-hidden="true"><filter id="ip-pencil" color-interpolation-filters="sRGB" x="0" y="0" width="100%" height="100%">' +
    '<feColorMatrix type="saturate" values="0"/>' +
    '<feConvolveMatrix order="3" kernelMatrix="-1 -1 -1 -1 8 -1 -1 -1 -1" preserveAlpha="true"/>' +
    '<feColorMatrix type="matrix" values="-9 0 0 0 .96  -9 0 0 0 .93  -9 0 0 0 .86  0 0 0 0 1"/>' +
    '</filter></svg>');

  /* ============================================================ the progress bar: a glowing line, or a squiggly one */
  function makeBar(host, o) {
    host.classList.add('ipbar'); host.setAttribute('role', 'slider'); host.tabIndex = 0;
    host.setAttribute('aria-label', o.label || 'Song position'); host.setAttribute('aria-valuemin', '0');
    host.innerHTML = '<i class="ipb-u"></i><div class="ipb-in"><i class="ipb-track"></i><i class="ipb-mix"></i>' +
      '<span class="ipb-g"><i class="g1"></i><i class="g2"></i><i class="g3"></i></span>' +
      '<svg class="ipb-sq" aria-hidden="true"><path class="sq-rest"/><path class="sq-wave"/></svg><b class="ipb-thumb"></b></div>';
    const probe = $('.ipb-u', host), inner = $('.ipb-in', host), mix = $('.ipb-mix', host), thumb = $('.ipb-thumb', host);
    const wave = $('.sq-wave', host), rest = $('.sq-rest', host), svg = $('.ipb-sq', host);
    let kind = 'glow', f = 0, dur = 1, playing = false, amp = RM.matches ? 1 : 0, phase = 0, w = 0, h = 0, u = 1, drag = false;
    const measure = () => {
      u = probe.getBoundingClientRect().width || 1;
      w = inner.clientWidth; h = host.clientHeight;
      svg.setAttribute('width', w); svg.setAttribute('height', h);
      render();
    };
    new ResizeObserver(measure).observe(host);
    function render() {
      const px = f * w;
      host.style.setProperty('--f', f);
      host.setAttribute('aria-valuemax', Math.round(dur));
      host.setAttribute('aria-valuenow', Math.round(f * dur));
      host.setAttribute('aria-valuetext', fmt(f * dur) + ' of ' + fmt(dur));
      if (kind === 'squiggly') {
        const k = 2 * Math.PI / (56 * u), A = 4 * u * amp, mid = h / 2, y = x => mid + A * Math.sin(x * k + phase);
        let d = 'M0 ' + y(0).toFixed(1);
        for (let x = 4 * u; x < px; x += 4 * u) d += 'L' + x.toFixed(1) + ' ' + y(x).toFixed(1);
        d += 'L' + px.toFixed(1) + ' ' + y(px).toFixed(1);
        wave.setAttribute('d', d);
        rest.setAttribute('d', `M${px.toFixed(1)} ${mid}L${w} ${mid}`);
        thumb.style.top = y(px).toFixed(1) + 'px';
      } else thumb.style.top = '';
      thumb.style.left = px + 'px';
    }
    const fracAt = e => { const r = inner.getBoundingClientRect(); return clamp((e.clientX - r.left) / Math.max(1, r.width), 0, 1); };
    host.addEventListener('pointerdown', e => {
      drag = true; host.classList.add('drag'); host.setPointerCapture(e.pointerId); o.onSeek(fracAt(e)); e.preventDefault();
    });
    host.addEventListener('pointermove', e => { if (drag) o.onSeek(fracAt(e)); });
    const end = () => { drag = false; host.classList.remove('drag'); };
    host.addEventListener('pointerup', end); host.addEventListener('pointercancel', end);
    host.addEventListener('keydown', e => {
      const t = { ArrowRight: 5, ArrowUp: 5, ArrowLeft: -5, ArrowDown: -5, PageUp: 15, PageDown: -15 }[e.key];
      if (t != null) { o.onSeek(clamp(f + t / dur, 0, 1)); e.preventDefault(); }
      else if (e.key === 'Home') { o.onSeek(0); e.preventDefault(); } else if (e.key === 'End') { o.onSeek(1); e.preventDefault(); }
    });
    return {
      set(frac, d) { f = clamp(frac, 0, 1); dur = d || dur; render(); },
      kind(k) { kind = k; host.dataset.kind = k; render(); },
      playing(b) { playing = b; },
      mix(a, b) { if (a == null) { mix.style.display = 'none'; return; } mix.style.display = ''; mix.style.left = a * 100 + '%'; mix.style.width = (b - a) * 100 + '%'; },
      tick(dt) { // the squiggle: crests move along at 8 rad/s, the amplitude eases in and out over 600 ms
        if (kind !== 'squiggly') return;
        if (RM.matches) { amp = 1; return; }
        amp = clamp(amp + (playing ? 1 : -1) * dt / 600, 0, 1);
        phase -= 8 * dt / 1000; render();
      },
      get animating() { return kind === 'squiggly' && !RM.matches && (playing || amp > 0); },
      measure
    };
  }

  /* ============================================================ the bar, the mini player and the way it opens (player part)
     The app's mini player is the top 66 dp of the home bar (with the tabs under it). Tapping it, or dragging it up, grows the
     card into the full player on one value p (0 = bar, 1 = open). Everything below is a function of p. */
  const fast = ph => { if (ph <= 0) return 0; if (ph >= 1) return 1; const u = 6.64 * ph; return 1 - (1 + u) * Math.exp(-u); }; // the Material fast-effects spring
  const sstep = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
  function miniShell(layers, o) {
    const hosted = !!(o && o.hosted), tabs = (o && o.tabs) || DEFAULT_TABS;
    const tab = (t, i) => `<button type="button" class="hm-tab" data-t="${t.k}" data-i="${t.i || t.k}" data-if="${t.iF || t.i || t.k}" aria-pressed="${i === 0}" aria-label="${t.label}">${tabIcon(i === 0 ? (t.iF || t.i || t.k) : (t.i || t.k))}</button>`;
    return (hosted ? '' : '<div class="hm-page" aria-hidden="true"></div>') + '<i class="hm-scrim"></i>' +
      `<div class="hm-bar"><i class="hm-grain"></i><i class="hm-wash" aria-hidden="true"></i><div class="hm-tabs" role="group" aria-label="Pages of the app (a demo)">${tabs.map(tab).join('')}</div></div>` +
      '<div class="ip-full"><i class="hm-fill"></i><div class="ip-content">' + layers + '<div class="hm-grab"></div>' +
        '<button type="button" class="ip-min" aria-label="Minimize player"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9.2l6 6 6-6" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/></svg></button>' +
      '</div></div>' +
      '<div class="hm-mini"><div class="hm-mrow">' +
        '<button type="button" class="mopen" aria-label="Open the full player"></button>' +
        `<button type="button" class="mpp" aria-label="Pause"><svg class="mrg" viewBox="0 0 48 48" aria-hidden="true"><circle class="rt" cx="24" cy="24" r="24"/><circle class="ra" cx="24" cy="24" r="24" pathLength="100"/></svg><img class="mth" alt="" width="40" height="40"><span class="mpv">${ic('playO')}</span></button>` +
        '<span class="mtx"><b></b><span></span></span>' +
        `<button type="button" class="mact madd" aria-label="Add to playlist">${ic('plAdd')}</button>` +
        `<button type="button" class="mact like mlike" aria-pressed="false" aria-label="Like this song">${ic('heart')}</button>` +
      '</div></div><div class="hm-prism-wrap" aria-hidden="true"><canvas class="hm-prism"></canvas></div>';
  }

  function makeMini(host, o) {
    const q = s => $(s, host);
    const page = q('.hm-page'), mini = q('.hm-mini'), mrow = q('.hm-mrow'), ra = q('.ra'), full = q('.ip-full'), cvs = q('.hm-prism'), g2 = cvs.getContext('2d');
    let p = o.hosted ? 0 : 1, anim = 0, wasOpen = null, gone = false, dx = 0, dy = 0, g = null, swallow = false, drawn = false, tint = [217, 185, 140];
    const upx = () => host.clientWidth / 410 || 1;
    const set = (k, v) => host.style.setProperty(k, v);
    /* The page behind the bar is the page's own home: phone-a.html (Mural) or phone-b.html (Slate), drawn without its bar, so it is the
       same Your Mix first screen as in the phones above, in the current style and theme. Nothing on it can be tapped. */
    /* In the standalone player card the home screen behind the bar is phone-a/b without its bar, in an iframe. Inside the phones
       (hosted) the page behind the bar is already the phone's own screen, so none of that is made. */
    if (!o.hosted) {
      const HOME = { a: { src: 'phone-a.html?bare', key: 'th', v: { light: 'soft', dark: 'dark' } }, b: { src: 'phone-b.html?bare', key: 'lgt', v: { light: 'light', dark: 'dark' } } };
      const homes = {}, root = document.documentElement;
      let near = false;
      const styleNow = () => root.dataset.style === 'b' ? 'b' : 'a';
      const themeHome = k => {
        const h = homes[k];
        if (h && h.ready) h.f.contentWindow.postMessage({ t: 'set', k: HOME[k].key, v: HOME[k].v[root.dataset.theme === 'dark' ? 'dark' : 'light'] }, '*');
      };
      const sizeHome = () => { const s = host.clientWidth / 392 || 1; for (const k in homes) homes[k].f.style.transform = `scale(${s})`; };
      const showHome = () => {
        const k = styleNow();
        if (near && !homes[k]) {
          const f = document.createElement('iframe');
          f.className = 'hm-home'; f.src = HOME[k].src; f.title = 'The Ander home screen behind the player (a picture, not interactive)';
          f.width = 392; f.height = 820; f.tabIndex = -1; f.inert = true; f.setAttribute('aria-hidden', 'true');
          homes[k] = { f, ready: false }; page.append(f); sizeHome();
        }
        for (const o in homes) homes[o].f.hidden = o !== k;
      };
      addEventListener('message', e => {
        if (!e.data || e.data.t !== 'ready') return;
        for (const k in homes) if (e.source === homes[k].f.contentWindow) { homes[k].ready = true; homes[k].f.classList.add('on'); themeHome(k); }
      });
      new MutationObserver(() => { showHome(); for (const k in homes) themeHome(k); }).observe(root, { attributes: true, attributeFilter: ['data-style', 'data-theme'] });
      new ResizeObserver(sizeHome).observe(host);
      new IntersectionObserver(x => { if (x[0].isIntersecting && !near) { near = true; showHome(); } }, { rootMargin: '800px 0px' }).observe(host);
    } else {
      /* the hosted card fills the phone screen: its height in the card's units (u) drives the sheet's clip and the prism origin */
      const fitIH = () => { const u = upx(); set('--ih', (host.clientHeight / u || 838).toFixed(2)); };
      new ResizeObserver(fitIH).observe(host); fitIH();
    }

    /* the Prism wave over the opening card (the app draws it with a shader on Android 13 and up; this is the same rings drawn as one radial gradient) */
    function prism() {
      const on = !RM.matches && p > 0 && p < 1;
      if (!on) { if (drawn) { g2.clearRect(0, 0, cvs.width, cvs.height); drawn = false; } return; }
      const W = Math.ceil(host.clientWidth / 2), H = Math.ceil(host.clientHeight / 2);
      if (!W || !H) { if (drawn) { g2.clearRect(0, 0, cvs.width, cvs.height); drawn = false; } return; } // host collapsed: W/H would make the gradient NaN
      if (cvs.width !== W || cvs.height !== H) { cvs.width = W; cvs.height = H; }
      g2.clearRect(0, 0, W, H); drawn = true;
      const inten = clamp((1 - p) / .2, 0, 1) * Math.pow(clamp(p / .24, 0, 1), 2);
      if (inten <= 0) return;
      const ih = (host.clientHeight / upx()) || 838; // the card's height in u (838 in the standalone card, taller inside the phones)
      const ox = W / 2, oy = H * 33 / ih, reach = Math.hypot(.5 * W / H, 1 - 33 / ih) + .18, front = .04 + (reach - .04) * p, span = front + .15;
      const lt = tint.map((v, i) => v + (255 * [.95, .97, 1][i] - v) * .65);
      const gr = g2.createRadialGradient(ox, oy, 0, ox, oy, span * H);
      for (let i = 0; i <= 30; i++) {
        const t = i / 30, off = t * span - front;
        const wake = 1 - sstep(-.24, .08, off), rim = sstep(-.14, 0, off) * (1 - sstep(0, .14, off)), echo = sstep(-.34, -.16, off) * (1 - sstep(-.16, -.02, off));
        const body = (.26 * wake + .16 * echo) * inten, edge = .48 * rim * inten, a = clamp(body + edge, 0, .72), s = body + edge || 1;
        gr.addColorStop(t, `rgba(${Math.round((tint[0] * body + lt[0] * edge) / s)},${Math.round((tint[1] * body + lt[1] * edge) / s)},${Math.round((tint[2] * body + lt[2] * edge) / s)},${a.toFixed(3)})`);
      }
      g2.fillStyle = gr; g2.fillRect(0, 0, W, H);
    }
    const apply = () => {
      /* The mini player morph, ported from the app (read only):
         Fill: BottomSheet.kt:224 expandedColor = MaterialTheme.colorScheme.surfaceContainer; :368-378 fillAlpha =
         progress / HOME_BAR_SHEET_FILL_END (0.08, HomeBarLayout.kt:36) and the colour is
         lerp(style.color, expandedColor, progress), i.e. the bar's paint to a plain theme surface over the whole
         progress, not to the cover.
         Content: PlayerSheetContainer.kt:166-177, expandedAlpha = fastEffects((p - .5) * 2) and collapsedAlpha =
         fastEffects(1 - p * 2); the fast() below is that fast-effects curve.
         Bar: HomeBarLayout.kt:45 HomeBarSheetCoverHeadroom = 96dp; :131-155 homeBarHeightForSheet (the bar's top
         follows the sheet, up to bar height + 96dp); :182-190 homeBarAlphaForProgress = 1 up to 0.08, then
         collapsedAlpha of the rescaled progress.
         Wave: HomeBarLayout.kt:42 HOME_BAR_WAVE_FADE_IN_END = 0.24; MetrolistApp.kt:2284; alpha cap 0.72 at
         morph/PrismShaderSource.kt:54; fade start 0.8 at morph/PrismOverlay.android.kt:23; origin at the mini
         player's centre (my = miniPlayerHeight / 2 / maxHeight = 33 / 838 at the sheet's top).
         Spring 0.86 / 295: morph/SheetMotion.kt:19-20. */
      const fill = Math.min(1, p / .08);
      set('--p', p.toFixed(4)); set('--fa', fill.toFixed(3)); set('--ea', fast(2 * p - 1).toFixed(3));
      set('--hfill', `color-mix(in srgb, var(--hbar-base) ${(100 * (1 - p)).toFixed(1)}%, var(--hsurf))`);
      set('--ma', fast(1 - 2 * p).toFixed(3)); set('--ba', (p <= .08 ? 1 : fast(1 - 2 * (p - .08) / .92)).toFixed(3)); set('--sa', (p * .5).toFixed(3));
      const open = p >= .5, act = document.activeElement, mine = act === document.body || host.contains(act);
      mini.inert = open || gone; full.inert = !open; host.dataset.open = open ? '1' : '0';
      /* The control that had the focus goes inert as the card opens or closes: carry the focus over, so the next Tab starts in the right place */
      if (wasOpen !== null && open !== wasOpen && mine) (open ? q('.pp') : q('.mopen')).focus({ preventScroll: true });
      wasOpen = open;
      prism();
    };
    const setP = v => { p = clamp(v, 0, 1); apply(); };
    const place = () => { mrow.style.transform = `translate(${dx.toFixed(1)}px,${dy.toFixed(1)}px)`; };
    const cancel = () => { if (anim) { cancelAnimationFrame(anim); anim = 0; } };
    /* a spring in closed form: x(t) = target + e^(-z w t) (A cos wd t + B sin wd t); damping 1 is the critical case */
    function spring(x0, put, target, v0, z, w0, done) {
      cancel();
      if (RM.matches || Math.abs(x0 - target) < 1e-4 && Math.abs(v0) < 1e-3) { put(target); if (done) done(); return; }
      const wd = w0 * Math.sqrt(Math.max(0, 1 - z * z)), A = x0 - target, B = z < 1 ? (v0 + z * w0 * A) / wd : v0 + w0 * A, t0 = performance.now();
      const step = now => {
        const t = (now - t0) / 1000, e = Math.exp(-z * w0 * t);
        const x = target + (z < 1 ? e * (A * Math.cos(wd * t) + B * Math.sin(wd * t)) : e * (A + B * t));
        if (t < 1.2 && (Math.abs(x - target) > .0008 || t < .08)) { put(x); anim = requestAnimationFrame(step); } else { put(target); anim = 0; if (done) done(); }
      };
      anim = requestAnimationFrame(step);
    }
    const SPRING = [.86, Math.sqrt(295)];
    function goP(target, v, silent) {
      spring(p, setP, target, v || 0, SPRING[0], SPRING[1]);
      if (!silent && o.onMode) o.onMode(target ? 'full' : 'mini');
    }
    /* A mode change from the page's own controls has no gesture behind it: bring the dismissed row straight back.
       The old unhide() started a dy spring that the following goP() spring cancelled, leaving .hm-mrow translated. */
    function restore() {
      const had = gone || dx || dy;
      if (gone) { gone = false; host.dataset.gone = '0'; }
      if (dx || dy) { dx = 0; dy = 0; place(); }
      if (had) apply();
    }
    const row = () => { if (dx || dy) { dx = 0; dy = 0; place(); } };

    /* the pointer: sideways follows the finger and skips past 100, up opens with the bar's drag, down pushes the row into the tabs */
    const dpv = gg => { const h = gg.hist, a = h[0], b = h[h.length - 1], dt = Math.max(1e-3, (b[2] - a[2]) / 1000); return [(b[0] - a[0]) / dt, (b[1] - a[1]) / dt]; };
    const down = from => e => {
      if (e.button > 0 || (from === 'mini' && gone)) return;
      swallow = false; cancel();
      g = { id: e.pointerId, x: e.clientX, y: e.clientY, from, axis: null, p0: p, hist: [[e.clientX, e.clientY, e.timeStamp]] };
    };
    const move = e => {
      if (!g || e.pointerId !== g.id) return;
      const ddx = e.clientX - g.x, ddy = e.clientY - g.y;
      g.hist.push([e.clientX, e.clientY, e.timeStamp]); if (g.hist.length > 6) g.hist.shift();
      if (!g.axis) {
        if (Math.hypot(ddx, ddy) < 8) return;
        if (g.from === 'mini') g.axis = Math.abs(ddx) > Math.abs(ddy) ? 'x' : ddy < 0 ? 'up' : 'down';
        else if (ddy > 0 && Math.abs(ddy) >= Math.abs(ddx)) g.axis = 'col'; else { g = null; return; }
        try { e.currentTarget.setPointerCapture(e.pointerId); } catch (_) {}
        swallow = true; host.classList.add('drag');
      }
      const u = upx();
      if (g.axis === 'x') { dx = ddx; place(); }
      else if (g.axis === 'down') { dy = Math.max(0, ddy); place(); }
      else setP(g.p0 - ddy / (680 * u));
    };
    const end = e => {
      if (!g || e.pointerId !== g.id) return;
      const gg = g; g = null; host.classList.remove('drag');
      if (!gg.axis) {
        // A tap during a dx/dy spring cancelled it above; settle the row instead of leaving it mid-offset.
        if (dy) spring(dy, v => { dy = v; place(); }, 0, 0, 1, Math.sqrt(200));
        else if (dx) spring(dx, v => { dx = v; place(); }, 0, 0, 1, Math.sqrt(200));
        return;
      }
      const [vx, vy] = e.type === 'pointercancel' ? [0, 0] : dpv(gg), u = upx();
      if (gg.axis === 'x') {
        if (Math.abs(dx) > 100 * u && o.onSkip) o.onSkip(dx < 0 ? 1 : -1);
        spring(dx, v => { dx = v; place(); }, 0, vx, 1, Math.sqrt(200));
      } else if (gg.axis === 'down') {
        if (dy > 33 * u || vy / u > 250) {
          spring(dy, v => { dy = v; place(); }, 66 * u, Math.max(0, vy), 1, Math.sqrt(200), () => { gone = true; host.dataset.gone = '1'; apply(); if (o.onDismiss) o.onDismiss();
            const a = document.activeElement; if (a === document.body || host.contains(a)) q('.hm-tab').focus({ preventScroll: true }); });
        } else spring(dy, v => { dy = v; place(); }, 0, vy, 1, Math.sqrt(200));
      } else {
        const fling = Math.abs(vy) / u > 420, open = fling ? vy < 0 : p > (gg.p0 > .5 ? .78 : .22);
        goP(open ? 1 : 0, -vy / (680 * u));
      }
    };
    for (const [n, from] of [['.hm-mini', 'mini'], ['.hm-grab', 'col'], ['.ip-title', 'col']]) {
      const t = q(n); t.addEventListener('pointerdown', down(from)); t.addEventListener('pointermove', move); t.addEventListener('pointerup', end); t.addEventListener('pointercancel', end);
    }
    host.addEventListener('click', e => { if (swallow) { e.stopPropagation(); e.preventDefault(); swallow = false; } }, true);
    q('.mopen').addEventListener('click', () => { row(); goP(1, 0); });
    q('.ip-min').addEventListener('click', () => { row(); goP(0, 0); }); // same spring as a drag down; apply() returns focus to .mopen
    document.addEventListener('keydown', e => { // after a tap on the mini the focus is on the page, so Escape is read from there
      const a = document.activeElement;
      if (e.key === 'Escape' && p >= .5 && (a === document.body || host.contains(a))) {
        goP(0, 0); e.preventDefault(); e.stopPropagation(); // the phone page's own Escape must not also close the page behind
      }
    });
    /* Search and Library only move the highlight: the page behind stays Home (the app's other pages are not drawn here).
       Hosted inside a phone the tabs call back into the phone, which owns the pages, the podcast swap and the highlight. */
    for (const b of $$('.hm-tab', host)) b.addEventListener('click', () => {
      if (o.onTab) { o.onTab(b.dataset.t); return; }
      for (const c of $$('.hm-tab', host)) { const s = c === b; c.setAttribute('aria-pressed', String(s)); c.innerHTML = tabIcon(s ? c.dataset.if : c.dataset.i); }
    });
    apply();
    return {
      song(s) {
        q('.mth').src = cover(s.k); q('.mtx b').textContent = s.t; q('.mtx span').textContent = s.a;
        set('--himg', `url("${cover(s.k)}")`);
        tint = [1, 3, 5].map(i => parseInt(s.m[2].slice(i, i + 2), 16));
      },
      pos(f) { ra.style.strokeDasharray = (f * 100).toFixed(2) + ' 100'; ra.style.visibility = f > .002 ? '' : 'hidden'; },
      playing(b) { host.dataset.playing = b ? '1' : '0'; q('.mpp').setAttribute('aria-label', b ? 'Pause' : 'Play'); },
      tab(k) {
        for (const c of $$('.hm-tab', host)) { const s = c.dataset.t === k; c.setAttribute('aria-pressed', String(s)); c.innerHTML = tabIcon(s ? c.dataset.if : c.dataset.i); }
      },
      tabDef(k, def) {
        const c = $(`.hm-tab[data-t="${k}"]`, host); if (!c) return;
        c.dataset.i = def.i; c.dataset.if = def.iF || def.i; c.setAttribute('aria-label', def.label);
        c.innerHTML = tabIcon(c.getAttribute('aria-pressed') === 'true' ? c.dataset.if : c.dataset.i);
      },
      /* from the page's own control: no gesture, no echo back */
      mode(m, snap) {
        restore(); // both directions: a Full player opened after a dismiss must not come back with gone still true
        if (snap || RM.matches) { cancel(); setP(m === 'full' ? 1 : 0); } else goP(m === 'full' ? 1 : 0, 0, true);
      },
      get open() { return p >= .5; },
      get away() { return gone; }
    };
  }

  /* ============================================================ the immersive player card */
  function makeCard(host, o) {
    host.className = 'ip' + (o.hosted ? ' host' : ''); host.dataset.view = o.lyrics ? 'lyrics' : 'art'; host.dataset.mode = 'full';
    const layers =
      '<div class="ip-bg"><i class="m m1"></i><i class="m m2"></i><i class="m m3"></i><i class="scrim"></i></div>' +
      '<div class="ip-own"></div>' +
      '<div class="ip-sheet">' +
        '<div class="ip-art"></div>' +
        '<div class="ip-lyr"></div>' +
        '<div class="ip-deck">' +
          '<div class="ip-title"><img class="ip-th" alt="" width="48" height="48"><div class="tx"><b class="ti"></b><span class="ar"></span></div>' +
            `<button type="button" class="rb like" aria-pressed="false" aria-label="Like this song">${ic('heart')}</button>` +
            `<span class="rb" aria-hidden="true">${ic('dots')}</span></div>` +
          '<div class="ip-bar"><div class="ipbar-host"></div><div class="ip-times"><span class="t0">0:00</span><span class="t1">0:00</span></div></div>' +
          '<div class="ip-codec"><span>Opus 160 kbps</span></div>' +
          '<div class="ip-ctl">' +
            `<button type="button" class="mode sh" aria-pressed="false" aria-label="Shuffle">${ic('shuffle')}</button>` +
            `<button type="button" class="sk pv" aria-label="${o.lyrics ? 'Back to the start' : 'Previous song'}">${ic('prev')}</button>` +
            `<button type="button" class="pp" aria-label="Pause">${ic('pause')}</button>` +
            `<button type="button" class="sk nx" aria-label="${o.lyrics ? 'Next (starts again)' : 'Next song'}">${ic('next')}</button>` +
            `<button type="button" class="mode rp" aria-pressed="false" aria-label="Repeat">${ic('repeat')}</button></div>` +
          '<div class="ip-act">' +
            `<span class="rb${o.lyrics ? ' on' : ''}" aria-hidden="true">${ic('lyrics')}</span><span class="rb" aria-hidden="true">${ic('bed')}</span>` +
            `<span class="rb" aria-hidden="true">${ic('queue')}</span><span class="rb" aria-hidden="true">${ic('dots')}</span></div>` +
        '</div>' +
      '</div>';
    host.innerHTML = o.mini ? miniShell(layers, o) : layers;
    const art = $('.ip-art', host), sheet = $('.ip-sheet', host);
    const ppBtn = $('.pp', host);
    const bar = makeBar($('.ipbar-host', host), { label: 'Song position', onSeek: f => o.onSeek && o.onSeek(f) });
    let song = null, pane = null, running = null;
    const mini = o.mini ? makeMini(host, o) : null, liked = new Set();
    const paintLike = () => { const v = !!song && liked.has(song.k); for (const b of $$('.like', host)) b.setAttribute('aria-pressed', String(v)); };
    const setText = s => {
      $('.ti', host).textContent = s.t; $('.ar', host).textContent = s.a; $('.ip-th', host).src = cover(s.k);
      if (mini) mini.song(s);
      paintLike();
    };
    const setMesh = s => { s.m.forEach((c, i) => { if (i < 3) host.style.setProperty('--m' + (i + 1), c); }); host.style.setProperty('--m4', s.m[3]); host.style.setProperty('--acc', s.m[2]); };
    const mkPane = s => { const p = el('div', 'pane'); const i = el('img'); i.src = cover(s.k); i.alt = ''; i.width = 600; i.height = 600; p.append(i); return p; };
    const finish = () => { if (running) { running(); running = null; } };

    function change(s, dir) {
      finish();
      setMesh(s);
      const prev = pane;
      const tx = $('.tx', host);
      pane = mkPane(s);
      art.append(pane);
      song = s; setText(s);
      if (!prev) return;
      if (RM.matches || o.lyrics || (mini && !mini.open)) { prev.remove(); return; } // no hidden wave behind the bar
      const sign = dir < 0 ? -1 : 1;
      tx.animate([{ opacity: 0, transform: `translateX(${sign * 14}px)` }, { opacity: 1, transform: 'none' }], { duration: 300, easing: 'cubic-bezier(.4,0,.2,1)' });
      sketch(prev, pane, sign);
    }
    /* Sketch Wave, drawn with CSS masks and one SVG filter: the old cover turns to pencil, a wave front carries the pencil of
       the new cover across, then the new cover blooms back to colour. (The app does this in a shader.) */
    function sketch(oldP, newP, sign) {
      const MS = 1150, band = 16;
      const wo = el('div', 'sk-o'), wn = el('div', 'sk-n'), wv = el('i', 'sk-wave');
      const oldPen = oldP.cloneNode(true); oldPen.classList.add('pen');
      const newPen = newP.cloneNode(true); newPen.classList.add('pen');
      art.append(wo, wn, wv);
      wo.append(oldP, oldPen); wn.append(newPen, newP);
      newP.style.opacity = 0;
      const ang = sign > 0 ? '90deg' : '270deg';
      let raf = 0, t0 = 0, stopped = false;
      const done = () => { stopped = true; cancelAnimationFrame(raf); newP.style.opacity = ''; newP.style.transform = ''; art.append(newP); wo.remove(); wn.remove(); wv.remove(); newPen.remove(); oldP.remove(); running = null; };
      const frame = now => {
        if (stopped) return;
        t0 = t0 || now;
        const t = clamp((now - t0) / MS, 0, 1);
        const p0 = clamp(t / .25, 0, 1), tw = ease(clamp((t - .25) / .45, 0, 1)), p3 = clamp((t - .7) / .3, 0, 1);
        const fr = -band + tw * (100 + band);
        oldPen.style.opacity = p0;
        wo.style.transform = wn.style.transform = `scale(${1 + .04 * Math.min(p0, 1 - p3)})`;
        const mo = `linear-gradient(${ang},transparent ${fr}%,#000 ${fr + band}%)`, mn = `linear-gradient(${ang},#000 ${fr}%,transparent ${fr + band}%)`;
        wo.style.webkitMaskImage = wo.style.maskImage = mo;
        wn.style.webkitMaskImage = wn.style.maskImage = mn;
        newP.style.opacity = p3;
        wv.style.opacity = tw > 0 && tw < 1 ? .9 : 0;
        wv.style.left = sign > 0 ? (fr + band / 2) + '%' : (100 - fr - band / 2) + '%';
        if (t >= 1) done(); else raf = requestAnimationFrame(frame);
      };
      running = done;
      raf = requestAnimationFrame(frame);
    }

    return {
      host, bar, change,
      setSong(s) { song = s; setMesh(s); setText(s); if (!pane) { pane = mkPane(s); art.append(pane); } },
      setPos(pos, dur) { bar.set(pos / dur, dur); $('.t0', host).textContent = fmt(pos); $('.t1', host).textContent = fmt(dur); if (mini) mini.pos(pos / dur); },
      setPlaying(b) {
        ppBtn.innerHTML = ic(b ? 'pause' : 'play'); ppBtn.setAttribute('aria-label', b ? 'Pause' : 'Play'); bar.playing(b);
        host.dataset.playing = b ? '1' : '0'; if (mini) mini.playing(b);
      },
      toggleLike() { if (!song) return; if (liked.has(song.k)) liked.delete(song.k); else liked.add(song.k); paintLike(); },
      setMode(m, snap) { if (mini) mini.mode(m, snap); },
      tab(k) { if (mini) mini.tab(k); },
      tabDef(k, def) { if (mini) mini.tabDef(k, def); },
      get open() { return !mini || mini.open; },
      live(b) { host.classList.toggle('live', b); },
      $: s => $(s, host)
    };
  }

  /* ============================================================ the player hosted inside the phones
     The same card (mini bar, app-port morph, immersive player) mounted in #bar of phone-a/b.html, over the phone's own home
     screen instead of the demo's iframe. The phone owns the queue, the pages and the theme; this drives the shared card. */
  function initHost(root, o) {
    const st = { pos: 0, dur: 1, playing: false, active: false, cur: null };
    let curMode = 'mini';
    const loop = runner(dt => {
      if (st.playing) {
        st.pos += dt / 1000;
        if (st.pos >= st.dur) { st.pos = st.dur; paint(); play(false); return; }
        paint();
      }
      card.bar.tick(dt);
      if (!st.playing && !card.bar.animating) sync();
    });
    const card = makeCard(root, {
      mini: true, hosted: true, tabs: o.tabs,
      onTab: k => { if (o.onTab) o.onTab(k); },
      onSeek: f => { st.pos = clamp(f, 0, 1) * st.dur; paint(); },
      onSkip: d => { if (o.onSkip) o.onSkip(d); },
      onDismiss: () => { play(false); if (o.onDismiss) o.onDismiss(); },
      onMode: m => { curMode = m; if (o.onMode) o.onMode(m); }
    });
    const paint = () => card.setPos(st.pos, st.dur);
    const sync = () => {
      const need = st.active && (st.playing || card.bar.animating);
      card.live(st.active && !RM.matches);
      if (need) loop.start(); else loop.stop();
    };
    function play(b) { st.playing = b; card.setPlaying(b); if (o.onPlaying) o.onPlaying(b); sync(); }
    card.setMode('mini', true);
    root.addEventListener('click', e => {
      const b = e.target.closest('button'); if (!b || !root.contains(b)) return;
      if (b.classList.contains('pp') || b.classList.contains('mpp')) { if (o.onToggle) o.onToggle(); else play(!st.playing); }
      else if (b.classList.contains('nx')) { if (o.onSkip) o.onSkip(1); }
      else if (b.classList.contains('pv')) { if (st.pos > 5) { st.pos = 0; paint(); } else if (o.onSkip) o.onSkip(-1); }
      else if (b.classList.contains('like')) { card.toggleLike(); if (o.onLike) o.onLike(b); }
      else if (b.classList.contains('madd')) b.setAttribute('aria-pressed', String(b.getAttribute('aria-pressed') !== 'true'));
      else if (b.classList.contains('mode')) b.setAttribute('aria-pressed', String(b.getAttribute('aria-pressed') !== 'true'));
    });
    presence(root, on => { st.active = on; sync(); });
    RM.addEventListener('change', sync);
    const make = t => {
      const k = t.k;
      const m = t.m || MESH[k] || meshFrom(t.base || '#5e6a7f');
      const d = t.d || (MESH[k] ? 180 + ([...k].reduce((a, c) => a + c.charCodeAt(0), 0) % 70) : 210);
      return { k, t: t.t, a: t.a, m, d };
    };
    return {
      show(track, opts) {
        const s = make(track); opts = opts || {};
        const same = st.cur && st.cur.k === s.k && st.cur.t === s.t && st.cur.a === s.a;
        if (same && !opts.restart) st.dur = s.d;
        else {
          st.pos = 0; st.dur = s.d;
          if (st.cur) card.change(s, opts.dir || 1); else card.setSong(s);
          st.cur = s;
        }
        paint();
        play(!opts.paused);
      },
      play(b) { play(!!b); },
      setMode(m, snap) { curMode = m; card.setMode(m, snap); },
      get mode() { return curMode; },
      get open() { return card.open; },
      get playing() { return st.playing; },
      get track() { return st.cur; },
      tab(k) { card.tab(k); },
      tabDef(k, def) { card.tabDef(k, def); },
      toggleLike() { card.toggleLike(); }
    };
  }
  /* the mesh for a cover the shared table does not list: four close colours mixed from the cover's main colour */
  function hexRgb(h) { h = h.replace('#', ''); if (h.length === 3) h = [...h].map(c => c + c).join(''); return [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16)); }
  function mixHex(a, b, t) { const A = hexRgb(a), B = hexRgb(b); return '#' + A.map((v, i) => Math.round(v + (B[i] - v) * t).toString(16).padStart(2, '0')).join(''); }
  function meshFrom(base) { return [base, mixHex(base, '#16161c', .45), mixHex(base, '#f3e7cf', .55), mixHex(base, '#0c0d12', .82)]; }

  /* ============================================================ part 1: the player */
  function initPlayer(root) {
    const st = { i: 0, pos: 42, playing: !RM.matches, active: false, bar: 'glow', mode: 'full' };
    const stage = el('div', 'pp-stage'), cardHost = el('div'), panel = el('div', 'pp-ctl');
    stage.append(cardHost, panel); root.append(stage);
    const dur = () => SONGS[st.i].d;
    const card = makeCard(cardHost, {
      mini: true,
      onSeek: f => { st.pos = f * dur(); paint(); },
      onSkip: d => go(d),
      onDismiss: () => { play(false); setMode('mini', true); },
      onMode: m => setMode(m, true)
    });
    card.setSong(SONGS[0]); card.bar.kind('glow'); card.setMode('full', true);
    const wash = () => stage.style.setProperty('--pc', SONGS[st.i].m[0]);
    const paint = () => { card.setPos(st.pos, dur()); };
    const go = d => {
      st.i = (st.i + d + SONGS.length) % SONGS.length; st.pos = 0; wash();
      card.change(SONGS[st.i], d); paint();
    };
    const play = b => { st.playing = b; card.setPlaying(b); sync(); };
    const loop = runner(dt => {
      if (st.playing) { st.pos += dt / 1000; if (st.pos >= dur()) { go(1); return; } paint(); }
      card.bar.tick(dt);
      if (!st.playing && !card.bar.animating) sync();
    });
    const sync = () => {
      const need = st.active && (st.playing || card.bar.animating);
      card.live(st.active && !RM.matches);
      if (need) loop.start(); else loop.stop();
    };
    cardHost.addEventListener('click', e => {
      const b = e.target.closest('button'); if (!b) return;
      if (b.classList.contains('pp') || b.classList.contains('mpp')) play(!st.playing);
      else if (b.classList.contains('nx')) go(1);
      else if (b.classList.contains('pv')) { if (st.pos > 5) { st.pos = 0; paint(); } else go(-1); }
      else if (b.classList.contains('like')) card.toggleLike();
      else if (b.classList.contains('mode')) b.setAttribute('aria-pressed', String(b.getAttribute('aria-pressed') !== 'true'));
    });
    const setMode = (m, fromCard) => { st.mode = m; if (!fromCard) card.setMode(m); for (const c of $$('.seg[data-w=mode] button', panel)) c.setAttribute('aria-pressed', String(c.dataset.v === m)); };
    const c1 = seg('Progress bar', [['glow', 'Glow'], ['squiggly', 'Squiggly']], 'glow', v => { st.bar = v; card.bar.kind(v); card.bar.playing(st.playing); sync(); });
    const c3 = seg('Player', [['full', 'Full player'], ['mini', 'Mini player']], 'full', v => setMode(v));
    $('.seg', c3).dataset.w = 'mode';
    panel.append(c1, c3, el('p', 'help', 'Press next, or drag the bar. Drag the player down to shrink it to the bar. On the bar, tap or drag up to open, swipe sideways to change song, and swipe down to dismiss it.'));
    wash(); paint(); card.setPlaying(st.playing);
    presence(root, on => { st.active = on; sync(); });
    RM.addEventListener('change', sync);
  }

  /* ============================================================ part 2: lyrics */
  const LS = { k: 'a6', t: 'Cold Swim', a: 'Saltglass', d: 53, m: ['#2d4a61', '#6890ac', '#d5463b', '#a9d7e8'] };
  /* Invented lyrics for an invented song. [start, end, text, options] in seconds; a line with no text is an instrumental break.
     hold: a longer share of the line's time for one word (by its place); bk: [start, end, text] of a backing voice. */
  const RAW = [
    [1.5, 4.6, 'The lake is holding still for us'],
    [5.0, 8.0, 'We leave our shoes along the pier'],
    [8.4, 11.6, 'The water takes the sky apart', { hold: { 5: 2.6 } }],
    [12.0, 15.4, 'And puts it back when we get near', { bk: [13.5, 15.4, 'hold still'] }],
    [15.6, 20.0, ''],
    [20.2, 23.2, 'Count to three and do not look down', { bk: [21.8, 23.2, 'one, two, three'] }],
    [23.6, 26.6, 'The cold is only just a door'],
    [27.0, 30.4, 'We come up laughing, out of breath'],
    [30.8, 34.0, 'The sun is warmer than before'],
    [34.8, 37.8, 'So let the morning find us here'],
    [38.2, 41.2, 'With salt on both our sleeves'],
    [41.6, 44.8, 'Nobody is counting any more'],
    [45.2, 48.8, 'Just the light between the leaves', { hold: { 5: 3.2 } }]
  ];
  const LINES = RAW.map(([s, e, text, o], i) => {
    const gap = !text, words = gap ? [] : text.split(' '), hold = (o && o.hold) || {};
    const wt = words.map((w, j) => (w.length + 1.5) * (hold[j] || 1)), tot = wt.reduce((a, b) => a + b, 0) || 1;
    let at = s;
    const ws = words.map((w, j) => { const a = at, b = at + (e - s - .12) * wt[j] / tot; at = b; return { w, s: a, e: b }; });
    return { i, s, e, text, gap, words: ws, bk: o && o.bk };
  });
  const CONN = new Set(['the', 'of', 'with', 'and', 'a', 'to', 'is', 'it', 'in', 'on', 'at', 'for', 'so', 'we', 'us', 'our', 'than', 'just', 'when', 'only']);
  const LEN = 53;

  /* colour helpers: HSL <-> RGB, luminance, contrast (the app's palette rules use them) */
  const hsl = hex => {
    const r = parseInt(hex.slice(1, 3), 16) / 255, g = parseInt(hex.slice(3, 5), 16) / 255, b = parseInt(hex.slice(5, 7), 16) / 255;
    const mx = Math.max(r, g, b), mn = Math.min(r, g, b), l = (mx + mn) / 2, d = mx - mn;
    let h = 0, s = 0;
    if (d) { s = d / (1 - Math.abs(2 * l - 1)); h = mx === r ? ((g - b) / d + (g < b ? 6 : 0)) : mx === g ? (b - r) / d + 2 : (r - g) / d + 4; h *= 60; }
    return [h, s, l];
  };
  const rgbOf = (h, s, l) => { const k = n => (n + h / 30) % 12, a = s * Math.min(l, 1 - l), f = n => l - a * Math.max(-1, Math.min(k(n) - 3, Math.min(9 - k(n), 1))); return [f(0), f(8), f(4)].map(v => Math.round(v * 255)); };
  const hex = c => '#' + c.map(v => clamp(Math.round(v), 0, 255).toString(16).padStart(2, '0')).join('');
  const lum = c => { const f = v => { v /= 255; return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }; return .2126 * f(c[0]) + .7152 * f(c[1]) + .0722 * f(c[2]); };
  const contrast = (a, b) => { const x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); };

  function initLyrics(root) {
    const st = { pos: 0, playing: !RM.matches, active: false, view: 'fluid', hold: 0 };
    const stage = el('div', 'pp-stage'), cardHost = el('div'), panel = el('div', 'pp-ctl');
    stage.append(cardHost, panel); root.append(stage);
    stage.style.setProperty('--pc', LS.m[0]);
    const card = makeCard(cardHost, { lyrics: true, onSeek: f => seek(f * LEN) });
    card.setSong(LS); card.setMode('full'); card.setPlaying(st.playing);
    const lyr = card.$('.ip-lyr'), own = card.$('.ip-own');
    lyr.innerHTML = '<div class="lx lx-fluid"></div><div class="lx lx-kin"></div><div class="lx lx-tl"></div>';
    const views = { fluid: fluid($('.lx-fluid', lyr)), kinetic: kinetic($('.lx-kin', lyr), own), timeline: timeline($('.lx-tl', lyr), own) };
    const cur = () => views[st.view];
    const activeLine = p => { let a = -1; for (const l of LINES) if (p >= l.s) a = l.i; return a; };
    function seek(p) { st.pos = clamp(p, 0, LEN); st.hold = 0; cur().update(st.pos, true); card.setPos(st.pos, LEN); sync(); }
    const loop = runner(dt => {
      if (st.playing) {
        if (st.pos >= LEN) { st.hold += dt; if (st.hold > 2200) { st.hold = 0; st.pos = 0; cur().update(0, true); } }
        else st.pos = Math.min(LEN, st.pos + dt / 1000);
        card.setPos(st.pos, LEN); cur().update(st.pos, false);
      }
    });
    const sync = () => {
      const on = st.active && st.playing;
      card.live(st.active && !RM.matches); cur().run(st.active);
      if (on) loop.start(); else loop.stop();
    };
    const setPlay = b => { st.playing = b; card.setPlaying(b); sync(); };
    cardHost.addEventListener('click', e => {
      const b = e.target.closest('button'); if (!b) return;
      if (b.classList.contains('pp')) setPlay(!st.playing);
      else if (b.classList.contains('nx') || b.classList.contains('pv')) seek(0);
      else if (b.classList.contains('mode') || b.classList.contains('like')) b.setAttribute('aria-pressed', String(b.getAttribute('aria-pressed') !== 'true'));
    });
    const setView = v => {
      cur().run(false); st.view = v; cardHost.dataset.lyr = v;
      for (const k in views) views[k].host.hidden = k !== v;
      cur().show(); cur().update(st.pos, true); sync();
    };
    panel.append(
      seg('Lyrics style', [['fluid', 'Fluid'], ['kinetic', 'Kinetic'], ['timeline', 'Timeline']], 'fluid', setView),
      el('p', 'help', 'Tap a line, a block or a word to jump to it. The three styles read the same timing, word by word.'));
    for (const k in views) views[k].host.hidden = k !== 'fluid';
    cardHost.dataset.lyr = 'fluid';
    views.fluid.show(); card.setPos(0, LEN); views.fluid.update(0, true);
    addEventListener('resize', () => { for (const k in views) views[k].resize(); cur().update(st.pos, true); });
    document.fonts && document.fonts.ready.then(() => { for (const k in views) views[k].resize(); cur().update(st.pos, true); });
    presence(root, on => { st.active = on; sync(); });
    RM.addEventListener('change', sync);
    root.dataset.ready = '1';
    new ResizeObserver(() => { for (const k in views) views[k].resize(); cur().update(st.pos, true); }).observe(lyr);

    /* ---------------- Fluid: the app's list. Lines on the left, the lit line near the top, the rest dimmed, shrunk a little and blurred by
       how far they are. Sung words are wiped in from the left (the app's Apple word style), long words bloom letter by letter. */
    function fluid(host) {
      host.innerHTML = '<div class="fl-list"></div>';
      const list = $('.fl-list', host);
      const E = bez(.41, 0, .12, .99), EL = bez(.4, 0, .2, 1);
      const FOCUS = 130, ROOM = 10, GAPH = 56, TOPL = 140;
      const ALPHA = [1, .8, .7, .58, .46], BLUR = [0, 1, 1, 1.7, 2.4];
      const rows = LINES.map(l => ({ ...l, lead: 0 }));
      rows.forEach((r, i) => { const n = rows[i + 1]; r.lead = !n ? .35 : clamp(n.s - r.e, .35, .5); });
      const bloomOk = w => (w.e - w.s) >= 1 && [...w.w.replace(/[^\p{L}\p{N}]/gu, '')].length <= 7;
      const els = rows.map((r, i) => {
        const b = el('button', 'fl-i' + (r.gap ? ' fl-gap' : '')); b.type = 'button';
        if (r.gap) {
          b.setAttribute('aria-label', 'Instrumental break, jump to it');
          b.innerHTML = '<span class="fl-l"><span class="dots"><i></i><i></i><i></i></span></span>';
        } else {
          b.setAttribute('aria-label', 'Jump to: ' + r.text);
          const words = r.words.map(w => {
            if (!bloomOk(w)) return `<span class="w">${esc(w.w)}</span>`;
            const g = [...w.w]; let n = 0; const main = g.filter(c => /[\p{L}\p{N}]/u.test(c)).length;
            return '<span class="w bl">' + g.map(c => /[\p{L}\p{N}]/u.test(c) ? `<span class="lt">${esc(c)}</span>` : esc(c)).join('') + '</span>';
          });
          b.innerHTML = '<span class="fl-l"><span class="fl-t">' + words.join(' ') + '</span>' +
            (r.bk ? '<span class="fl-bkw"><span class="fl-bk">' + esc(r.bk[2]) + '</span></span>' : '') + '</span>';
        }
        b.addEventListener('click', () => seek(r.s));
        list.append(b); return b;
      });
      const layer = els.map(b => $('.fl-l', b));
      const words = els.map(b => $$('.w', b));
      const bkw = els.map(b => $('.fl-bkw', b)), bkt = els.map(b => $('.fl-bk', b));
      const dots = els.map(b => $$('.dots i', b));
      let u = 1, TH = [], BH = [], GEO = [], dirty = true, P = 0, S = 0, S0 = 0, run = null, fIdx = -1, last = -1, loopOn = false, lastP = -1, raf = 0, placed = false;
      const sw = rows.map(() => ({ v: 0, from: 0, to: 0, t0: 0 })), bp = rows.map(() => ({ v: 0, from: 0, to: 0, t0: 0 }));
      const lastCss = rows.map(() => ''), lastTf = rows.map(() => NaN), bl = rows.map(() => ({ st: -1 }));
      const tweenTo = (o, to, now, dur) => { if (o.to !== to) { o.from = o.v; o.to = to; o.t0 = now; o.dur = dur; } };
      const tweenStep = (o, now) => { if (o.v === o.to) return false; const t = clamp((now - o.t0) / o.dur, 0, 1); o.v = o.from + (o.to - o.from) * E(t); if (t >= 1) o.v = o.to; return o.v !== o.to; };

      const measure = () => {
        if (host.hidden || !lyr.clientWidth) { dirty = true; return false; }
        u = lyr.clientWidth / 410;
        TH = rows.map((r, i) => r.gap ? 0 : $('.fl-t', els[i]).offsetHeight);
        BH = rows.map((r, i) => r.bk ? bkt[i].offsetHeight : 0);
        GEO = rows.map((r, i) => {
          if (r.gap) return null;
          const t = $('.fl-t', els[i]);
          return words[i].map(w => ({ w, left: w.offsetLeft, width: w.offsetWidth, row: Math.round(w.offsetTop / (39 * u)),
            cl: w.classList.contains('bl') ? $$('.lt', w).map(c => ({ c, left: c.offsetLeft + w.offsetLeft, width: c.offsetWidth })) : null }));
        });
        dirty = false; return true;
      };
      const latestOf = p => { let f = -1; rows.forEach((r, i) => { if (p >= r.s) f = i; }); return f; };
      const litOf = (i, latest) => i === latest || (i < latest && i >= latest - 8 && P < rows[i].e && rows[i].s <= P);
      const heightOf = i => rows[i].gap ? GAPH * u * sw[i].v : TH[i] + (BH[i] || 0) * bp[i].v + (2 * ROOM + 4) * u;
      const setWipe = (c, wl) => { const v = wl === Infinity ? 99999 : wl === -Infinity ? -99999 : wl; c.style.setProperty('--wl', v.toFixed(1) + 'px'); };

      const bloom = (i, g, wd, pos, lit) => {
        // the app's per-letter bloom of a long word: a critically damped spring per letter, staggered
        const e = Math.max(wd.e - wd.s, .001), n = g.cl.length, amp = clamp(e - 1, 0, 1), glowMax = .45 * clamp((e - 1) / .5, 0, 1);
        const delay = Math.min(e / n * .4, .4), hold = 2 * e / n, resp = Math.min(3, e), span = hold + 2 * resp;
        const sp = (t, r) => { if (t <= 0) return 0; const k = 2 * Math.PI * t / r; return 1 - (1 + k) * Math.exp(-k); };
        let busy = false;
        g.cl.forEach((L, k) => {
          const f = clamp((pos - wd.s - (k + 1) * delay) / span, 0, 1), t = f * span;
          const lift = f >= 1 ? 1 : sp(t, resp), pulse = f >= 1 ? 0 : lift * (1 - sp(t - hold, resp));
          const mode = f > 0 && f < 1 ? 'dyn' : (f >= 1 ? 'up' : 'rest');
          if (mode === 'dyn') {
            busy = true;
            const normX = (k - (n - 1) / 2) / Math.max(1, (n - 1) / 2), pa = pulse * amp;
            const ly = -.05 * 32 * lift * (lit ? 1 : 0) - .035 * 32 * pa, sx = normX * .05 * 32 * pa, sc = 1 + .1 * pa;
            const env = f <= 0 || f >= 1 ? 0 : f < .15 ? .8 * f / .15 : f < .3 ? .8 + .2 * (f - .15) / .15 : f < .6 ? 1 - .7 * (f - .3) / .3 : .3 * (1 - f) / .4;
            L.c.style.transition = 'none';
            L.c.style.transform = `translate(${(sx * u).toFixed(2)}px,${(ly * u).toFixed(2)}px) scale(${sc.toFixed(4)})`;
            L.c.style.filter = glowMax * env > .01 ? `drop-shadow(0 0 ${(3.2 * u).toFixed(1)}px rgba(255,255,255,${(glowMax * env).toFixed(3)}))` : 'none';
            L.mode = 'dyn';
          } else {
            const want = mode === 'up' && lit;
            if (L.mode !== 'st' || L.up !== want) {
              L.c.style.transition = ''; L.c.style.transform = ''; L.c.style.filter = ''; L.c.classList.toggle('up', want); L.mode = 'st'; L.up = want;
            }
          }
        });
        return busy;
      };

      const frame = now => {
        if (dirty && !measure()) return false;
        let busy = P !== lastP; lastP = P;
        const latest = latestOf(P), primary = Math.max(0, latest);
        // the focus: the row the lit row will be one scroll-lead from now
        const lead = latest >= 0 ? rows[latest].lead : .35;
        const fi = Math.max(0, latestOf(P + lead));
        rows.forEach((r, i) => {
          if (r.gap) { tweenTo(sw[i], litOf(i, latest) ? 1 : 0, now, litOf(i, latest) ? 400 : 350); }
          else if (r.bk) tweenTo(bp[i], (P >= r.bk[0] - .25 && P < r.bk[1]) ? 1 : 0, now, (P >= r.bk[0] - .25 && P < r.bk[1]) ? 400 : 450);
        });
        const tweens = rows.map((r, i) => r.gap ? tweenStep(sw[i], now) : r.bk ? tweenStep(bp[i], now) : false);
        if (tweens.some(Boolean)) busy = true;
        // tops, from the current heights
        const tops = []; let y = 0; rows.forEach((r, i) => { tops.push(y); y += heightOf(i); });
        const T = tops[fi] - FOCUS * u;
        if (!placed) { S = T; placed = true; fIdx = fi; run = null; }
        if (fi !== fIdx) {
          const onScreen = tops[fi] - S > -heightOf(fi) && tops[fi] - S < 480 * u;
          if (RM.matches || !onScreen) { S = T; run = null; }
          else run = { t0: now, D: lead * 1000, S0: S, delta: T - S, fi, fw: fi > fIdx };
          fIdx = fi;
        }
        let casc = null;
        if (run) {
          const R = run, t = now - R.t0, D = R.D, span = D * (1 + 3 * .06);
          S = R.S0 + (T - R.S0) * E(clamp(t / D, 0, 1));
          casc = i => { const steps = clamp(R.fw ? i - R.fi : R.fi - i, 0, 3); if (!steps) return 0; const d = steps * .06 * D; return R.delta * (E(clamp(t / D, 0, 1)) - E(clamp((t - d) / D, 0, 1))); };
          if (t >= span) run = null; else busy = true;
        } else S = T;
        // each row: where it sits, and how it looks
        rows.forEach((r, i) => {
          const lit = litOf(i, latest), d = lit ? 0 : Math.min(Math.abs(i - primary), 4);
          const ty = tops[i] - S + (casc ? casc(i) : 0);
          if (Math.abs(ty - lastTf[i]) > .05 || isNaN(lastTf[i])) { els[i].style.transform = `translateY(${ty.toFixed(1)}px)`; lastTf[i] = ty; }
          if (r.gap) {
            const s = sw[i].v;
            layer[i].style.opacity = s.toFixed(3); layer[i].style.transform = `scale(${(.76 + .24 * s).toFixed(3)})`;
            els[i].style.height = (GAPH * u * s).toFixed(1) + 'px';
            const f = clamp((P - r.s) / (r.e - r.s), 0, 1);
            dots[i].forEach((c, j) => c.style.opacity = (clamp(3 * f - j, 0, 1) * .75 + .25).toFixed(3));
            return;
          }
          const css = lit ? 'L' : String(d);
          if (css !== lastCss[i]) {
            lastCss[i] = css;
            layer[i].style.opacity = ALPHA[d]; layer[i].style.transform = `scale(${lit ? 1 : .98})`;
            layer[i].style.filter = BLUR[d] ? `blur(${(BLUR[d] * u).toFixed(2)}px)` : 'none';
          }
          if (r.bk) {
            const p = bp[i].v;
            bkw[i].style.height = (BH[i] * p).toFixed(1) + 'px';
            bkt[i].style.opacity = (.72 * p).toFixed(3);
            bkt[i].style.transform = `translateY(${((1 - p) * 6 * u).toFixed(2)}px) scale(${(.94 + .06 * p).toFixed(3)})`;
          }
          // the words: an unlit line is solid; a lit line is wiped
          const B = bl[i];
          const live = lit && P >= r.s - .01;
          if (!lit || !live) {
            if (B.st !== 0 || B.lit !== lit) {
              GEO[i].forEach(g => { if (g.cl) g.cl.forEach(L => setWipe(L.c, Infinity)); else setWipe(g.w, Infinity); g.w.classList.remove('up'); });
              if (lit) GEO[i].forEach(g => { if (g.cl) g.cl.forEach(L => setWipe(L.c, -Infinity)); else setWipe(g.w, -Infinity); });
              GEO[i].forEach((g, j) => { if (g.cl) bloom(i, g, r.words[j], P, lit); });
              B.st = 0; B.lit = lit;
            } else GEO[i].forEach((g, j) => { if (g.cl && bloom(i, g, r.words[j], P, lit)) busy = true; });
            return;
          }
          B.st = 1; B.lit = true;
          let a = -1; r.words.forEach((w, j) => { if (P >= w.s) a = j; });
          const gA = a >= 0 ? GEO[i][a] : null, w = a >= 0 ? r.words[a] : null;
          const x = gA ? gA.left + gA.width * clamp((P - w.s) / Math.max(w.e - w.s, .001), 0, 1) : -1e5, row = gA ? gA.row : -1;
          GEO[i].forEach((g, j) => {
            const unit = g.cl ? g.cl.map(L => ({ c: L.c, left: L.left, row: g.row })) : [{ c: g.w, left: g.left, row: g.row }];
            unit.forEach(c => setWipe(c.c, c.row < row ? Infinity : c.row > row || a < 0 ? -Infinity : x - c.left));
            g.w.classList.toggle('up', !g.cl && P >= r.words[j].s);
            if (g.cl && bloom(i, g, r.words[j], P, true)) busy = true;
          });
        });
        return busy;
      };
      const tick = now => { raf = 0; if (frame(now)) raf = requestAnimationFrame(tick); else loopOn = false; };
      const kick = () => {
        if (RM.matches) { run = null; placed = false; frame(performance.now()); sw.forEach(o => o.v = o.to); bp.forEach(o => o.v = o.to); frame(performance.now()); return; }
        if (raf) return; loopOn = true; raf = requestAnimationFrame(tick);
      };
      return {
        host, show() { dirty = true; placed = false; lastCss.fill(''); bl.forEach(b => b.st = -1); lastTf.fill(NaN); },
        resize() { dirty = true; placed = false; lastCss.fill(''); bl.forEach(b => b.st = -1); },
        run() { },
        update(p, force) { if (force) { run = null; } P = p; kick(); }
      };
    }

    /* ---------------- Kinetic: the app's stage. Centred blocks of bold words (one boxed, one outlined, small italic joiners), a
       cursor after the last word, a turning disc behind the sung block, and a near-black backdrop. The numbers are the app's. */
    function kinetic(host, ownEl) {
      const card = ownEl.closest('.ip');
      const AREA = 480, ANCHOR = 369, DISC = 222;      // the lyrics area, where the sung block sits, the disc (all in u)
      const MAXC = 16, MAXW = 4, ROWW = 342, CURS = 62, LINEH = 35, ROWGAP = 3, PADX = 8, PADY = 12, GAPH = 52;
      const E = bez(.28, 0, .14, 1);
      const eo3 = t => 1 - Math.pow(1 - clamp(t, 0, 1), 3);
      const KC = new Set(['into', 'with', 'the', 'a', 'an', 'to', 'of', 'on', 'in', 'for', 'and', 'or', 'but', 'by', 'at', 'from', 'as', 'my', 'her', 'his', 'our', 'your', 'their', 'it', 'is', 'are', 'was', 'were', 'be', 'im', "i'm"]);
      const letters = w => [...w.replace(/[^\p{L}\p{N}']/gu, '')].length;
      const bare = w => w.replace(/[^\p{L}\p{N}']/gu, '').toLowerCase();

      /* The palette: from the first two mesh colours of the cover, the way the app does it (HSL rules) */
      const palette = () => {
        const [h1, s1, l1] = hsl(LS.m[0]), [h2, s2, l2] = hsl(LS.m[1]);
        const acc = s1 < .08 ? rgbOf(h1, 0, clamp(l1, .74, .88)) : rgbOf(h1, clamp(s1, .62, .96), clamp(l1, .56, .72));
        const on = [[9, 10, 13], [255, 255, 255], [0, 0, 0]].find(c => contrast(acc, c) >= 4.5) || (contrast(acc, [0, 0, 0]) > contrast(acc, [255, 255, 255]) ? [0, 0, 0] : [255, 255, 255]);
        const glow = rgbOf(s1 < .06 ? h1 : h2, Math.min((s1 < .06 ? s1 : s2) * .9, .85), clamp(s1 < .06 ? l1 : l2, .24, .42));
        const stroke = acc.map(v => v + (255 - v) * .45);
        const tint = rgbOf(h1, Math.min(s1, .6), clamp(l1 * .25, .05, .13));
        return { acc: hex(acc), on: hex(on), glow: hex(glow), stroke: hex(stroke), tint: hex(tint) };
      };
      const P = palette();
      for (const [k, v] of [['--kacc', P.acc], ['--kon', P.on], ['--kglow', P.glow], ['--kstroke', P.stroke], ['--ktint', P.tint]]) card.style.setProperty(k, v);

      /* The planner: roles and rows of each lyric block, from the block's place among the lyric blocks */
      let seedAt = 0;
      const planned = LINES.map(l => {
        if (l.gap) return null;
        const seed = seedAt++, W = l.words, n = W.length;
        const role = W.map(() => 'solid');
        if (n >= 3) for (let j = 1; j < n - 1; j++) if (role[j - 1] !== 'conn' && KC.has(bare(W[j].w))) role[j] = 'conn';
        const solids = role.map((r, j) => r === 'solid' ? j : -1).filter(j => j >= 0);
        const boxable = j => letters(W[j].w) >= 2 && letters(W[j].w) <= 11;
        let boxed = -1;
        if (n > 1) {
          if (solids.length >= 3) { const c = solids.slice(1).filter(boxable); if (c.length) boxed = c[seed % c.length]; }
          else if (solids.length === 2) { const o = seed % 2 === 0 ? [solids[1], solids[0]] : [solids[0], solids[1]]; boxed = o.find(boxable) ?? -1; }
          else if (solids.length === 1 && boxable(solids[0])) boxed = solids[0];
        }
        if (boxed >= 0) role[boxed] = 'boxed';
        const rest = solids.filter(j => j !== boxed);
        if (n > 1 && rest.length >= 3) {
          const from = boxed >= 0 ? boxed : 0;
          let o = rest.find(j => j > from && letters(W[j].w) >= 4 && letters(W[j].w) <= 10);
          if (o == null) o = [...rest].reverse().find(j => j !== 0 && letters(W[j].w) >= 4);
          if (o != null) role[o] = 'outl';
        }
        const rows = []; let row = [], w = 0;
        W.forEach((x, j) => {
          const cells = [...x.w].length, tok = role[j] === 'conn' ? Math.max(Math.round(cells * .65), 2) : cells;
          if (row.length && (w + 1 + tok > MAXC || row.length >= MAXW)) { rows.push(row); row = []; w = 0; }
          w += (row.length ? 1 : 0) + tok; row.push(j);
        });
        if (row.length) rows.push(row);
        return { role, rows };
      });

      host.innerHTML = '<div class="kn-stage"></div>';
      const stage = $('.kn-stage', host);
      ownEl.innerHTML = '<div class="own-k"><div class="kn-base"><i class="kn-wash"></i><i class="kn-top"></i><i class="kn-bot"></i></div><div class="kn-halo"></div>' +
        '<div class="kn-disc"><div class="kn-rot"><img alt="" width="222" height="222"><i class="kn-tint"></i></div></div></div>';
      $('.kn-rot img', ownEl).src = cover(LS.k);

      const blocks = LINES.map((l, bi) => {
        const b = el('button', 'kn-b' + (l.gap ? ' gap' : '')); b.type = 'button';
        if (l.gap) {
          b.setAttribute('aria-label', 'Instrumental break, jump to it');
          b.innerHTML = '<span class="kn-bi"><span class="kn-g"><span class="kn-gb"><i></i><i></i><i></i><i></i><i></i></span></span></span>';
        } else {
          const pl = planned[bi];
          b.setAttribute('aria-label', 'Jump to: ' + l.text);
          const word = j => { const r = pl.role[j], t = l.words[j].w; const txt = esc(r === 'conn' ? t.toLowerCase() : t.toUpperCase()); return `<span class="kw ${r}"><span class="kt">${txt}</span></span>`; };
          b.innerHTML = '<span class="kn-bi">' + pl.rows.map((r, k) => '<span class="kn-r"><span class="kn-rw">' + r.map(word).join('') + '</span>' +
            (k === pl.rows.length - 1 ? '<span class="kn-cb"><i class="kn-cur"></i></span>' : '') + '</span>').join('') + '</span>';
        }
        b.addEventListener('click', () => seek(l.s));
        stage.append(b); return b;
      });
      const inner = blocks.map(b => $('.kn-bi', b));
      const rowsOf = blocks.map(b => $$('.kn-r', b));
      const kws = blocks.map(b => $$('.kw', b));
      const curs = blocks.map(b => $('.kn-cur', b));
      const bars = $$('.kn-gb i', blocks[LINES.findIndex(l => l.gap)] || document.createElement('div'));
      const GAPI = LINES.findIndex(l => l.gap);
      const nStart = i => LINES[i + 1] ? LINES[i + 1].s : LINES[i].e;
      const leadOf = i => i <= 0 ? .46 : clamp((LINES[i].s - LINES[i - 1].e), .46, .6);   // the move to block i starts this long before it
      let u = 1, H = [], RS = [], dirty = true, key = '', state = [], flags = LINES.map(() => -1), lastFocus = -2, lastScroll = -2;
      const sizes = () => {
        if (host.hidden || !lyr.clientWidth) { dirty = true; return false; }
        u = lyr.clientWidth / 410;
        // rows first at full size, then shrunk to fit: never below 55%
        rowsOf.forEach(rs => rs.forEach(r => r.style.setProperty('--rs', 1)));
        RS = rowsOf.map(rs => rs.map((r, k) => {
          const w = $('.kn-rw', r).getBoundingClientRect().width, last = k === rs.length - 1;
          const avail = (last ? Math.max(ROWW - CURS, 110) : ROWW) * u;
          return w > avail ? clamp(avail / w, .55, 1) : 1;
        }));
        rowsOf.forEach((rs, i) => rs.forEach((r, k) => r.style.setProperty('--rs', RS[i][k].toFixed(4))));
        H = blocks.map((b, i) => LINES[i].gap ? 0 : b.offsetHeight);
        dirty = false; key = ''; return true;
      };
      const fo_of = p => { let f = -1; LINES.forEach((l, i) => { if (p >= l.s) f = i; }); return f < 0 ? 0 : f; };
      const sf_of = p => { let f = -1; LINES.forEach((l, i) => { if (p >= l.s - leadOf(i)) f = i; }); return f < 0 ? 0 : f; };
      const ALPHA = [1, .46, .26, .14], SCALE = [1, .85, .78, .72], BLUR = [0, 1.15, 1.85, 2.5];
      const apply = (sf, fo, oldSf, snap) => {
        const dur = leadOf(sf);
        let y = 0; const tops = [], hs = [];
        blocks.forEach((b, i) => {
          const g = LINES[i].gap, h = g ? ((i === sf || i === fo) ? GAPH * u : 0) : H[i];
          tops.push(y); hs.push(h); y += h; if (g) b.style.height = h + 'px';
        });
        const shift = ANCHOR * u - (tops[sf] + hs[sf] / 2);
        const lim = (AREA - 14) * u;
        blocks.forEach((b, i) => {
          const d = Math.abs(i - fo), g = LINES[i].gap;
          const steps = oldSf < 0 || snap ? 0 : clamp((sf > oldSf ? i - oldSf : oldSf - i) + 1, 0, 4);
          b.style.transitionDuration = snap ? '0s' : dur + 's';
          b.style.transitionDelay = snap ? '0s' : (steps * .085 * dur) + 's';
          const ty = tops[i] + shift;
          b.style.transform = `translateY(${ty.toFixed(1)}px)`;
          const el_ = inner[i], dd = Math.min(d, 3), act = i === fo;
          const s = g ? (act || i === sf ? 1 : .78) : SCALE[dd];
          const was = el_.dataset.act === '1';
          el_.dataset.act = act ? '1' : '0';
          el_.style.transitionDuration = (snap ? 0 : (act && !was ? .26 : .52)) + 's,' + (snap ? 0 : .52) + 's,' + (snap ? 0 : .52) + 's';
          el_.style.opacity = g ? (act ? 1 : 0) : act ? 1 : (ALPHA[dd] * (dd <= 1 && i < fo ? .36 / .46 : 1)).toFixed(3);
          el_.style.transform = `scale(${s})`;
          el_.style.filter = g || act || !BLUR[dd] ? 'none' : `blur(${(BLUR[dd] * u).toFixed(2)}px)`;
          // a row that would not sit wholly inside the lyrics area fades away; nothing is ever cut by the edge
          if (!g) {
            const cy = ty + hs[i] / 2; let rb = PADY * u;
            rowsOf[i].forEach((r, k) => {
              rb += LINEH * u * RS[i][k] + (k ? ROWGAP * u : 0);
              const bottom = cy + (rb - hs[i] / 2) * s;
              r.style.opacity = clamp(1 - (bottom - lim) / (14 * u), 0, 1).toFixed(2);
            });
          }
        });
        if (snap) stage.getBoundingClientRect();
        if (snap) blocks.forEach(b => { b.style.transitionDuration = ''; b.style.transitionDelay = ''; });
      };
      const wordsStatic = (i, st) => {
        kws[i].forEach(k => { k.style.setProperty('--e', st === 2 ? 1 : 0); k.style.setProperty('--lv', 1); k.style.setProperty('--gl', 0); k.style.setProperty('--pop', 1); k.classList.toggle('on', st === 2); k.classList.toggle('lit', st === 2); });
        curs[i].style.setProperty('--cg', st === 2 ? 1 : 0);
      };
      const wordsLive = (i, p) => {
        const l = LINES[i], W = l.words, last = W[W.length - 1];
        const cin = eo3((p - (W[0].s - .095)) / .26), cout = 1 - clamp((p - l.e) / .52, 0, 1), c = cin * cout;
        W.forEach((w, j) => {
          const k = kws[i][j], n = j < W.length - 1 ? W[j + 1].s : w.e, st = w.s - .095;
          const prog = clamp((p - st) / Math.max(w.e - st, .16), 0, 1.35), fill = clamp((p - w.s) / clamp(w.e - w.s, .14, .26), 0, 1);
          const rise = clamp((p - st) / .095, 0, 1), fall = clamp((p - n) / .16, 0, 1);
          const cur = p <= n ? rise : 1 - fall, lv0 = p <= n ? .5 + .5 * rise : 1 - .25 * fall;
          const lv = 1 + (lv0 - 1) * c;
          const boxed = k.classList.contains('boxed');
          k.style.setProperty('--e', eo3(fill).toFixed(3));
          k.style.setProperty('--lv', lv.toFixed(3));
          k.style.setProperty('--gl', boxed ? 0 : (.55 * cur * c).toFixed(3));
          k.style.setProperty('--pop', p < l.e && prog >= .01 && prog <= .35 ? (.95 + .07 * prog / .35).toFixed(3) : 1);
          k.classList.toggle('on', prog > .35 && fill > .42);
          k.classList.toggle('lit', prog > .2 && fill > .15);
        });
        const over = clamp((p - l.s) / Math.max(l.e - l.s, .3), 0, 1), tail = clamp((p - last.e) / .42, 0, 1);
        curs[i].style.setProperty('--cg', eo3(.18 * over + .82 * tail).toFixed(3));
      };
      const bar = (p, fo) => {
        if (GAPI < 0) return;
        const l = LINES[GAPI], prog = clamp((p - l.s) / (l.e - l.s), 0, 1), phase = (p * 1000 / 1600) * Math.PI * 2;
        bars.forEach((b, j) => {
          const fill = clamp(prog * 5 - j, 0, 1), wave = Math.sin(phase - j * .72) * .5 + .5;
          b.style.height = (clamp(.32 + wave * .42 + fill * .26, .26, 1) * 100).toFixed(1) + '%';
          b.style.opacity = (fill * .72 + .28).toFixed(2);
        });
      };

      /* The window opens like the app's: the backdrop first, the disc and its halo after, on spring(0.88, 235) */
      let sp = 0;
      const zeta = .88, w0 = Math.sqrt(235), wd = w0 * Math.sqrt(1 - zeta * zeta);
      const spring = t => 1 - Math.exp(-zeta * w0 * t) * (Math.cos(wd * t) + (zeta * w0 / wd) * Math.sin(wd * t));
      const setOpen = v => ownEl.style.setProperty('--open', v.toFixed(3));
      const open = () => {
        cancelAnimationFrame(sp);
        if (RM.matches) { setOpen(1); return; }
        const t0 = performance.now();
        const f = now => { const t = (now - t0) / 1000; setOpen(spring(t)); if (t < 1.6) sp = requestAnimationFrame(f); else setOpen(1); };
        setOpen(0); sp = requestAnimationFrame(f);
      };

      return {
        host,
        show() { lastFocus = lastScroll = -2; key = ''; dirty = true; open(); },
        resize() { dirty = true; key = ''; },
        run(on) { ownEl.classList.toggle('spin', on && !RM.matches); if (!on) { cancelAnimationFrame(sp); setOpen(1); } },
        update(p, force) {
          if (dirty && !sizes()) return;
          const fo = fo_of(p), sf = sf_of(p), k = sf + '/' + fo;
          if (k !== key || force) {
            const first = lastScroll === -2 || key === '';
            apply(sf, fo, first ? -1 : lastScroll, first || RM.matches);
            lastScroll = sf; key = k;
            for (let i = 0; i < LINES.length; i++) flags[i] = -2;
          }
          lastFocus = fo;
          LINES.forEach((l, i) => {
            if (l.gap) return;
            const livex = i === fo && p >= l.s - .1 && p < l.e + .62;
            if (livex) { wordsLive(i, p); flags[i] = 1; return; }
            const st = p >= l.e ? 2 : 0;
            if (flags[i] !== st) { wordsStatic(i, st); flags[i] = st; }
          });
          if (fo === GAPI || sf === GAPI) bar(p, fo);
        }
      };
    }

    /* ---------------- Timeline: the app's staircase. Each line is a track; an S-shaped connector climbs to the next. Every word has a dot,
       a glow is handed from dot to dot, a pale trail covers what has been sung, and the camera glides after the ribbon point. */
    function timeline(host, ownEl) {
      const card = ownEl.closest('.ip');
      host.innerHTML = '<canvas class="tl-cv" aria-hidden="true"></canvas><div class="tl-hits" role="group" aria-label="The words of the song, on a path, in time"></div>';
      const cv = $('.tl-cv', host), cx = cv.getContext('2d'), hits = $('.tl-hits', host);
      ownEl.append(el('div', 'own-t', '<div class="tb-base"><img class="tb-art" alt="" width="256" height="256"><i class="tb-wash"></i><i class="tb-halo"></i></div>'));
      $('.tb-art', ownEl).src = cover(LS.k);

      /* The palette from the cover's four mesh colours (the app's rules) */
      const hd = (a, b) => { const d = Math.abs(a - b) % 360; return Math.min(d, 360 - d); };
      const hslOf = c => hsl(hex(c));
      const mixc = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
      const css = (c, a) => a == null || a === 1 ? `rgb(${c.map(v => Math.round(v)).join(',')})` : `rgba(${c.map(v => Math.round(v)).join(',')},${(+a).toFixed(3)})`;
      const WHITE = [255, 255, 255], BASE = [6, 7, 10];
      const pal = (() => {
        const slots = LS.m.map(hsl), col = slots.filter(s => s[1] >= .1), h1 = slots[0][0];
        const score = ([h, s, l]) => .65 * s + .35 * (1 - Math.abs(l - .52)) + .45 * hd(h, h1) / 180 - (h >= 38 && h <= 66 ? .4 : 0);
        col.sort((a, b) => score(b) - score(a));
        const best = col[0], second = col.slice(1).find(x => hd(x[0], best[0]) >= 34) || col[1] || slots[1];
        const boost = (c, lo, hi) => c[1] < .08 ? rgbOf(c[0], 0, clamp(c[2], .76, .9)) : rgbOf(c[0], clamp(c[1], .82, 1), clamp(c[2], lo, hi));
        const end = boost(best, .64, .78), eH = hslOf(end);
        let start = boost(second, .6, .76);
        const sH = hslOf(start);
        if (!(hd(sH[0], eH[0]) >= 54 || Math.abs(lum(start) - lum(end)) >= .18)) start = eH[1] < .08 ? rgbOf(0, 0, .58) : rgbOf(eH[0] + 84, clamp(eH[1], .82, .98), clamp(eH[2] - .03, .56, .74));
        const sH2 = hslOf(start);
        const tc = col.find(x => hd(x[0], eH[0]) >= 42 && hd(x[0], sH2[0]) >= 42);
        const tert = tc ? boost(tc, .62, .78) : rgbOf(eH[0] + 148, clamp(eH[1], .82, .96), clamp(eH[2], .6, .76));
        const halo = rgbOf(eH[0], eH[1] * .96, .64);
        const deep = (raw, fb, lo, hi) => { const s = raw[1] < .06 ? fb : raw; return rgbOf(s[0], Math.min(s[1], .55), clamp(s[2], lo, hi)); };
        return { start, end, tert, halo, washTop: deep(slots[2], best, .05, .12), washBottom: deep(slots[0], slots[2], .03, .08) };
      })();
      for (const [k, v] of [['--twt', pal.washTop], ['--twb', pal.washBottom], ['--tgl', pal.halo], ['--tas', pal.start]]) card.style.setProperty(k, css(v));
      const phraseCol = i => [pal.start, pal.end, pal.tert][i % 3], wordAcc = i => [pal.start, pal.tert, pal.end][i % 3];
      const PALE = [194, 198, 210];

      /* Phrases: the lines, the break, and one trailing break to the end of the song */
      const thirds = (s, e) => [0, 1, 2].map(k => ({ w: '', s: s + (e - s) * k / 3, e: s + (e - s) * (k + 1) / 3 }));
      const PH = LINES.map(l => l.gap ? { instr: true, s: l.s, e: l.e, words: thirds(l.s, l.e) } : { instr: false, s: l.s, e: l.e, text: l.text, words: l.words.map(w => ({ ...w })) });
      { const le = PH[PH.length - 1].e; if (LEN - le >= 4) PH.push({ instr: true, s: le, e: LEN, words: thirds(le, LEN) }); }
      const NP = PH.length;

      const W = 410, HH = 480, AY = 240, R = 8.584, SW = 7.4, STEP = 64, SPAN = 88, RAIL = 15, SPC = 12;
      const fluidE = bez(.32, 0, .16, 1), decel = bez(.22, 1, .36, 1), fosi = bez(.4, 0, .2, 1);
      const FONT = w => `${w} 22px Inter, system-ui, sans-serif`;
      let N = [], u = 1, dpr = 1, dirty = true, P = 0, lastP = -1, lastPAt = 0, raf = 0, cutNext = true, cam = { x: 0, y: 0 }, ring = { x: 0, y: 0 };
      let rev = PH.map(() => 0), dot = PH.map(p => p.words.map(() => ({ g: 0, p: 0, q: 0 }))), hitEls = [], sp = 0;
      let samp = null;

      const build = () => {
        if (host.hidden || !lyr.clientWidth) { dirty = true; return false; }
        u = lyr.clientWidth / 410; dpr = Math.min(2, window.devicePixelRatio || 1);
        cv.width = Math.round(lyr.clientWidth * dpr); cv.height = Math.round(lyr.clientHeight * dpr);
        cx.letterSpacing = '0.25px';
        const m = (t, wt) => { cx.font = FONT(wt); return cx.measureText(t).width; };
        let entry = 0;
        N = PH.map((p, i) => {
          let width, centres, reg = [], bold = [], scl = [];
          if (p.instr) { width = Math.max(3.2 * 12 + 72, 118); const mid = entry + 59; centres = [mid - 36, mid, mid + 36]; }
          else {
            reg = p.words.map(w => m(w.w, 400)); bold = p.words.map(w => m(w.w, 800));
            scl = reg.map(w => w > .8 * W ? Math.max(.55, .8 * W / w) : 1);
            const ws = reg.map((w, k) => w * scl[k]);
            width = Math.max(ws.reduce((a, b) => a + b, 0) + SPC * (ws.length - 1) + 24, 96);
            let c = 12; centres = ws.map(w => { const x = entry + c + w / 2; c += w + SPC; return x; });
          }
          const n = { i, entry, exit: entry + width, y: -i * STEP, width, centres, reg, bold, scl, instr: p.instr };
          entry = n.exit + SPAN; return n;
        });
        // the word buttons: transparent targets over the canvas
        hits.innerHTML = ''; hitEls = PH.map((p, i) => p.instr
          ? [Object.assign(el('button', 'tl-hit'), { type: 'button', ariaLabel: 'Instrumental break, jump to it' })]
          : p.words.map(w => Object.assign(el('button', 'tl-hit'), { type: 'button', ariaLabel: 'Jump to: ' + w.w })));
        hitEls.forEach((arr, i) => arr.forEach((b, k) => { b.type = 'button'; b.hidden = true; b.addEventListener('click', () => seek(PH[i].instr ? PH[i].s : PH[i].words[k].s)); hits.append(b); }));
        dirty = false; cutNext = true; return true;
      };

      /* time -> where the ribbon point is */
      const sample = pos => {
        let a = -1; PH.forEach((p, i) => { if (p.s <= pos) a = i; });
        if (a < 0) return { leadIn: true, a: 0, k: 0, glide: 0, f: 0 };
        const p = PH[a], nx = PH[a + 1], last = p.words.length - 1;
        if (nx && pos >= p.e) {
          const gap = nx.s - p.e; let f;
          if (gap < .12) f = 1; else if (gap <= 1.8) f = (pos - p.e) / gap;
          else { const w = Math.min(1.6, gap - Math.min(.32, gap / 4)); f = (pos - (nx.s - w)) / w; }
          return { a, k: last, glide: 1, f: clamp(f, 0, 1) };
        }
        let k = 0; p.words.forEach((w, j) => { if (w.s <= pos) k = j; });
        const w = p.words[k], nw = p.words[k + 1], ns = nw && nw.s > w.s ? nw.s : (w.e > w.s ? w.e : w.s + .12);
        const glide = clamp((pos - w.s) / (ns - w.s), 0, 1);
        let f = 0;
        if (k === last && nx && nx.s - p.e < .12) f = clamp((glide - .72) / .28, 0, 1);
        return { a, k, glide, f };
      };
      const cubicAt = (p0, p1, p2, p3, t) => { const m = 1 - t; return m * m * m * p0 + 3 * m * m * t * p1 + 3 * m * t * t * p2 + t * t * t * p3; };
      const sCurve = j => { const A = N[j], B = N[j + 1], half = (B.entry - A.exit) / 2; return [[A.exit, A.y], [A.exit + half, A.y], [B.entry - half, B.y], [B.entry, B.y]]; };
      const ringOf = s => {
        const n = N[s.a], p = PH[s.a];
        if (s.leadIn) return { x: n.centres[0], y: n.y };
        const kt = s.k + 1 < p.words.length ? s.k + 1 : s.k;
        let x = n.centres[s.k];
        if (s.glide > .76 && kt !== s.k) x = lerp(n.centres[s.k], n.centres[kt], fluidE((s.glide - .76) / .24));
        if (s.f > 0 && N[s.a + 1]) {
          const q = N[s.a + 1], f = s.f, c = sCurve(s.a);
          if (f <= .14) return { x: lerp(n.centres[n.centres.length - 1], n.exit, fluidE(f / .14)), y: n.y };
          if (f < .85) { const t = fluidE((f - .14) / .71); return { x: cubicAt(c[0][0], c[1][0], c[2][0], c[3][0], t), y: cubicAt(c[0][1], c[1][1], c[2][1], c[3][1], t) }; }
          return { x: lerp(q.entry, q.centres[0], fluidE((f - .85) / .15)), y: q.y };
        }
        return { x, y: n.y };
      };
      const followX = (n, rx) => { const mid = n.entry + n.width / 2, follow = clamp(n.width / (.62 * W), .45, .88); return mid + (rx + W * .04 - mid) * follow; };

      /* the per-frame step: reveals, dot glows, camera */
      const rate = (dt, r) => 1 - Math.exp(-r * dt);
      const appr = (v, t, up, dn, dt) => { const nv = v + (t - v) * rate(dt, t > v ? up : dn); return Math.abs(nv - t) < .002 ? t : nv > .998 && t === 1 ? 1 : nv; };
      let hold = { busy: false };
      const step = (dt, snap) => {
        const s = samp = sample(P), a = s.a, rg = ringOf(s); ring = rg;
        let busy = false;
        const first = cutNext || snap;
        // reveal of each phrase
        PH.forEach((p, i) => {
          if (first) { rev[i] = i <= a + 1 ? 1 : 0; return; }
          const t = i <= a ? 1 : i === a + 1 ? 1 : 0, rt = i <= a ? 1 / .24 : i === a + 1 ? 1 / .8 : 1 / .36;
          const nv = clamp(rev[i] + (t > rev[i] ? 1 : -1) * dt * rt, 0, 1);
          const o = rev[i]; rev[i] = (t > o ? Math.min(nv, t) : Math.max(nv, t)); if (rev[i] !== t) busy = true;
        });
        // dots
        const cen = (n, k) => n.centres[k];
        PH.forEach((p, i) => {
          const n = N[i], nw = p.words.length;
          for (let k = 0; k < nw; k++) {
            let gl = false, sung;
            if (s.leadIn) sung = false;
            else if (i < a) sung = true;
            else if (i > a) sung = false;
            else sung = s.f > 0 ? true : k <= s.k;
            if (!s.leadIn && i === a && s.f <= .12) {
              const kn = s.k + 1 < nw ? s.k + 1 : -1;
              const ho = kn >= 0 && (s.glide >= (p.instr ? .9 : .94) || Math.abs(rg.x - cen(n, kn)) <= (kn === nw - 1 && !p.instr ? 1.36 : 1.15) * R);
              gl = ho ? k === kn : k === s.k;
            } else if (!s.leadIn && i === a + 1 && s.f >= .9) gl = k === 0;
            if (s.leadIn && i === 0 && k === 0 && !playing()) gl = true;
            const d = dot[i][k];
            const tg = gl ? 1 : 0, tp = sung && !gl ? 1 : 0;
            if (first) { d.g = tg; d.p = tp; d.q = tg; continue; }
            const g0 = d.g, p0 = d.p, q0 = d.q;
            d.g = appr(d.g, tg, 18, 4.8, dt); d.p = appr(d.p, tp, 4.8, 18, dt); d.q = appr(d.q, tg, 16, 5.6, dt);
            if (d.g !== tg || d.p !== tp || d.q !== tg) busy = true;
          }
        });
        // camera
        const n = N[a]; let tx = followX(n, rg.x), ty = rg.y;
        if (s.f > 0 && N[a + 1]) tx = lerp(followX(n, rg.x), followX(N[a + 1], rg.x), fluidE(s.f));
        const far = Math.abs(ty - cam.y) > 3.2 * STEP || Math.abs(tx - cam.x) > 2.4 * W;
        if (first || far) { cam.x = tx; cam.y = ty; }
        else { const k = rate(dt, 8.2); cam.x += (tx - cam.x) * k; cam.y += (ty - cam.y) * k; if (Math.abs(tx - cam.x) > .05 || Math.abs(ty - cam.y) > .05) busy = true; }
        cutNext = false;
        return busy;
      };
      const playing = () => performance.now() - lastPAt < 250;

      /* drawing */
      const haloGrad = (x, y, rad, c) => {
        const g = cx.createRadialGradient(x, y, 0, x, y, rad);
        const mc = (t, al) => css(mixc(WHITE, c, t), al);
        g.addColorStop(0, css(WHITE, .98)); g.addColorStop(.16, css(WHITE, .84)); g.addColorStop(.3, mc(.42, .56)); g.addColorStop(.46, mc(.65, .3));
        g.addColorStop(.64, css(c, .13)); g.addColorStop(.82, css(c, .04)); g.addColorStop(1, css(c, 0)); return g;
      };
      const split = (c, t) => { const L = (p, q) => [lerp(p[0], q[0], t), lerp(p[1], q[1], t)]; const a = L(c[0], c[1]), b = L(c[1], c[2]), d = L(c[2], c[3]), e = L(a, b), f = L(b, d), g = L(e, f); return [c[0], a, e, g]; };
      const draw = () => {
        const s = samp || sample(P), a = s.a;
        cx.setTransform(1, 0, 0, 1, 0, 0); cx.clearRect(0, 0, cv.width, cv.height);
        const sc = dpr * u; cx.setTransform(sc, 0, 0, sc, 0, 0);
        cx.translate(W / 2 - cam.x, AY - cam.y);
        cx.lineCap = 'round'; cx.lineJoin = 'round'; cx.lineWidth = SW;
        const R2 = i => fluidE(rev[i] <= .001 ? 0 : rev[i] >= .999 ? 1 : rev[i]);
        const tnow = (performance.now() / 1000) % 10, pul = k => .5 + .5 * Math.sin(4.523894 * tnow - .95 * k), play = playing();
        let comet = null;
        // the coloured ribbon
        PH.forEach((p, i) => {
          const r = R2(i); if (r <= .004) return;
          const n = N[i], col = phraseCol(i);
          cx.strokeStyle = css(col, clamp(r / .28, 0, 1)); cx.beginPath();
          let reveals = true;
          if (i === 0) cx.moveTo(n.entry, n.y);
          else {
            const A = N[i - 1], c = sCurve(i - 1), cc = fluidE(clamp(r / .42, 0, 1)), sub = split(c, cc);
            cx.moveTo(A.centres[A.centres.length - 1], A.y); cx.lineTo(A.exit, A.y);
            cx.bezierCurveTo(sub[1][0], sub[1][1], sub[2][0], sub[2][1], sub[3][0], sub[3][1]);
            if (r < .36) comet = { x: sub[3][0], y: sub[3][1], r, col };
          }
          if (r >= .36 || i === 0) {
            const tr = fluidE(clamp((r - (i === 0 ? 0 : .36)) / (i === 0 ? 1 : .64), 0, 1));
            const endX = i === NP - 1 ? n.exit : n.centres[n.centres.length - 1];
            const hx = n.entry + (endX - n.entry) * tr; cx.lineTo(hx, n.y);
            if (r < .985 && r >= .36) comet = { x: hx, y: n.y, r, col };
          }
          cx.stroke();
        });
        // the pale trail over what has been sung
        if (!s.leadIn) {
          cx.strokeStyle = css(mixc(PALE, phraseCol(a), .28)); cx.beginPath(); cx.moveTo(N[0].entry, N[0].y);
          for (let j = 0; j < a; j++) { cx.lineTo(N[j].exit, N[j].y); const c = sCurve(j); cx.bezierCurveTo(c[1][0], c[1][1], c[2][0], c[2][1], c[3][0], c[3][1]); }
          if (s.f > .14 && N[a + 1]) {
            cx.lineTo(N[a].exit, N[a].y); const c = sCurve(a), t = fluidE(clamp((s.f - .14) / .71, 0, 1)), sub = split(c, t);
            cx.bezierCurveTo(sub[1][0], sub[1][1], sub[2][0], sub[2][1], sub[3][0], sub[3][1]);
            if (s.f > .85) cx.lineTo(ring.x, N[a + 1].y);
          } else cx.lineTo(ring.x, N[a].y);
          cx.stroke();
        }
        // dots and their halos
        PH.forEach((p, i) => {
          const r = R2(i); if (r <= .004) return;
          const n = N[i], nw = p.words.length, col = phraseCol(i), nxc = phraseCol(i + 1);
          for (let k = 0; k < nw; k++) {
            const d = dot[i][k], from = .36 + .42 * k / (nw + 1), ap = r >= .998 ? 1 : fosi(clamp((r - from) / Math.max(1 - from, .16), 0, 1));
            if (ap <= .002) continue;
            const isLast = !p.instr && k === nw - 1, pu = p.instr ? (play ? pul(k) : .32) : 0;
            const rad = R * ap * (p.instr ? .94 + .1 * pu : isLast ? 1.28 : 1) * (1 + .28 * d.g);
            const pale = mixc([200, 204, 214], col, .26);
            const fill = mixc(mixc(BASE, pale, d.p), WHITE, d.g);
            const ringc = mixc(isLast ? mixc(WHITE, nxc, .35) : col, WHITE, .85 * d.g);
            const x = n.centres[k], y = n.y;
            const hs = Math.max(d.g, p.instr && i === a && play ? pu * .22 * (1 - d.p) : 0);
            if (hs > .008) { cx.save(); cx.globalCompositeOperation = 'lighter'; cx.globalAlpha = Math.min(1, hs); cx.fillStyle = haloGrad(x, y, rad * 4.5, col); cx.beginPath(); cx.arc(x, y, rad * 4.5, 0, 7); cx.fill(); cx.restore(); }
            cx.globalAlpha = ap; cx.fillStyle = css(fill); cx.beginPath(); cx.arc(x, y, rad, 0, 7); cx.fill();
            const ra = clamp(Math.max(1 - d.p, d.g) * ap, 0, 1);
            if (ra > .01) { cx.globalAlpha = ra; cx.strokeStyle = css(ringc); cx.lineWidth = 3; cx.beginPath(); cx.arc(x, y, rad, 0, 7); cx.stroke(); cx.lineWidth = SW; }
            cx.globalAlpha = 1;
          }
        });
        // the head of a connector that is being drawn
        if (comet && comet.r > .03 && comet.r <= .96) {
          const rad = R * 2.3, g = cx.createRadialGradient(comet.x, comet.y, 0, comet.x, comet.y, rad);
          g.addColorStop(0, css(WHITE, .85)); g.addColorStop(.38, css(comet.col, .42)); g.addColorStop(1, css(comet.col, 0));
          cx.save(); cx.globalCompositeOperation = 'lighter'; cx.globalAlpha = Math.sin(Math.PI * comet.r); cx.fillStyle = g; cx.beginPath(); cx.arc(comet.x, comet.y, rad, 0, 7); cx.fill(); cx.restore();
        }
        // the words
        cx.letterSpacing = '0.25px'; cx.textAlign = 'center'; cx.textBaseline = 'middle';
        PH.forEach((p, i) => {
          if (p.instr) return;
          const r = R2(i); if (r <= .004) return;
          const n = N[i], nw = p.words.length, d0 = Math.abs(i - a);
          let ps = d0 === 0 ? 1 : d0 === 1 ? .88 : .8, pa = 1;
          if (s.f > 0 && N[a + 1]) { const F = fluidE(s.f); if (i === a) { ps = lerp(1, .88, F); pa = lerp(1, .56, F); } else if (i === a + 1) { ps = lerp(.88, 1, F); pa = lerp(.56, 1, F); } }
          // the sung word grows: its neighbours make room
          const ex = n.reg.map((rw, k) => { const q = dot[i][k].q; if (q < .004) return 0; const wide = Math.max(n.bold[k], rw) * n.scl[k]; return Math.max(0, wide * (1 + .13 * q) / 2 - (rw * n.scl[k] / 2 + 4)); });
          const bold = !s.leadIn && i === a && s.f === 0 ? s.k : -1;
          for (let k = 0; k < nw; k++) {
            const from = .38 + .42 * k / (nw + 1), aw = r >= .998 ? 1 : decel(clamp((r - from) / Math.max(1 - from, .18), 0, 1));
            if (aw <= .003) continue;
            const q = dot[i][k].q;
            let sh = 0; for (let j = 0; j < k; j++) sh += ex[j]; for (let j = k + 1; j < nw; j++) sh -= ex[j];
            const x = n.centres[k] + sh, top = n.y + RAIL + (1 - aw) * 11 - 1.6 * q;
            const sc = ps * (1 + .13 * q) * (.92 + .08 * aw) * n.scl[k];
            const isB = k === bold, txt = p.words[k].w;
            cx.save(); cx.translate(x, top); cx.scale(sc, sc);
            if (q > .004) {
              cx.save(); cx.globalCompositeOperation = 'lighter'; cx.font = FONT(isB ? 800 : 400);
              cx.shadowColor = css(mixc(WHITE, phraseCol(i), .45), .92 * q * aw * pa); cx.shadowBlur = 8 * u * dpr;
              cx.fillStyle = css(mixc(WHITE, phraseCol(i), .36), .72 * q * aw * pa); cx.fillText(txt, 0, 15); cx.restore();
            }
            cx.font = FONT(isB ? 800 : 400); cx.globalAlpha = aw * pa;
            cx.fillStyle = isB ? '#fff' : css(mixc(WHITE, wordAcc(i), .36)); cx.fillText(txt, 0, 15);
            cx.restore();
          }
        });
        // the word buttons follow the words
        cx.setTransform(1, 0, 0, 1, 0, 0);
        PH.forEach((p, i) => {
          const n = N[i], r = rev[i];
          hitEls[i].forEach((b, k) => {
            const w = p.instr ? n.width : n.reg[k] * n.scl[k] + SPC;
            const cxw = p.instr ? n.entry + n.width / 2 : n.centres[k];
            const sx = cxw - cam.x + W / 2, sy = n.y - cam.y + AY;
            const vis = r > .3 && sx + w / 2 > 0 && sx - w / 2 < W && sy > -40 && sy < HH + 10;
            if (b.hidden === vis) b.hidden = !vis;
            if (vis) { b.style.left = ((sx - w / 2) * u).toFixed(1) + 'px'; b.style.top = ((sy - 18.4) * u).toFixed(1) + 'px'; b.style.width = (w * u).toFixed(1) + 'px'; b.style.height = (63 * u).toFixed(1) + 'px'; }
          });
        });
      };

      const frame = now => {
        if (dirty && !build()) return false;
        const dt = clamp((now - (frame.t || now)) / 1000, .001, .05); frame.t = now;
        if (P !== lastP) { lastP = P; lastPAt = performance.now(); }
        const busy = step(dt, false); draw();
        return busy || playing() || (samp && samp.a < NP && N[samp.a] && N[samp.a].instr && playing());
      };
      const tick = now => { raf = 0; if (frame(now)) raf = requestAnimationFrame(tick); else frame.t = 0; };
      const kick = () => {
        if (RM.matches) { if (dirty && !build()) return; lastP = P; step(1, true); draw(); return; }
        if (!raf) raf = requestAnimationFrame(tick);
      };

      /* the open: the backdrop first (the app's spring), the stage drawn at once */
      const zeta = .88, w0 = Math.sqrt(235), wd = w0 * Math.sqrt(1 - zeta * zeta);
      const spring = t => 1 - Math.exp(-zeta * w0 * t) * (Math.cos(wd * t) + (zeta * w0 / wd) * Math.sin(wd * t));
      const setOpen = v => ownEl.style.setProperty('--open', v.toFixed(3));
      const open = () => {
        cancelAnimationFrame(sp);
        if (RM.matches) { setOpen(1); return; }
        const t0 = performance.now();
        const f = now => { const t = (now - t0) / 1000; setOpen(spring(t)); if (t < 1.6) sp = requestAnimationFrame(f); else setOpen(1); };
        setOpen(0); sp = requestAnimationFrame(f);
      };
      return {
        host,
        show() { dirty = true; cutNext = true; open(); },
        resize() { dirty = true; cutNext = true; },
        run(on) { if (!on) { cancelAnimationFrame(sp); setOpen(1); } },
        update(p, force) { P = p; if (force) cutNext = cutNext; kick(); }
      };
    }

  }

  /* ============================================================ part 3: Automix */
  /* Two invented songs. The numbers come from the app's planner rules: a fade of 4 to 12 seconds, a mix that starts no earlier
     than max(fade + 4, 18) seconds before the end, tempos matched only inside 0.9 to 1.1, and a meeting in the middle where each
     song moves about half of the change. */
  const AA = { k: 'g5', t: 'Quiet Engine Room', a: 'Lowfield Choir', bpm: 124, d: 160 };
  const AB = { k: 'g1', t: 'Glass Weather', a: 'Kestrel Bloom', bpm: 118, d: 192, cue: 12 };
  const AX = { span: 40, t0: 128 }; // the strips show the first song from 2:08, 40 seconds wide
  const PX = 10;                    // strip units per second (the strips are 400 units wide)

  function initAutomix(root) {
    const st = { mode: 'automix', T: 0, playing: !RM.matches, active: false };
    const rate = AA.bpm / AB.bpm, outRate = 1 / Math.sqrt(rate), meet = AA.bpm * outRate;   // 1.0508, 0.9755, 120.96 BPM
    const mg = 60 / meet, bA = 60 / AA.bpm, bB = 60 / AB.bpm;
    const plan = {
      off: { a: null, bStart: AA.d - AX.t0, bFrom: 0, br: 1 },
      crossfade: { a: [AA.d - 6, AA.d], bStart: AA.d - 6 - AX.t0, bFrom: 0, br: 1 },
      automix: { a: [142, 150], bStart: 142 - AX.t0, bFrom: AB.cue, br: rate * outRate }
    };
    const TEXT = {
      off: "Silence, then the next song.",
      crossfade: "A plain fade, wherever the beats land.",
      automix: `Both songs meet at ${Math.round(meet)} BPM, beat for beat.`
    };
    const wrap = el('div', 'am-wrap'); root.append(wrap);
    const modeSeg = seg('Between songs', [['off', 'Off'], ['crossfade', 'Crossfade'], ['automix', 'Automix']], 'automix', v => { st.mode = v; build(); paint(); });
    const sum = el('p', 'am-sum'); sum.setAttribute('aria-live', 'polite');
    const panel = el('div', 'am-panel pn');
    panel.innerHTML =
      '<div class="am-rows">' +
        `<div class="am-row a"><img src="${cover(AA.k)}" alt="" width="40" height="40"><span class="nm"><b>${AA.t}</b><small>${AA.a}</small></span><span class="bp"></span></div>` +
        '<svg class="am-wv a" viewBox="0 0 400 64" preserveAspectRatio="none" aria-hidden="true"></svg>' +
        `<div class="am-row b"><img src="${cover(AB.k)}" alt="" width="40" height="40"><span class="nm"><b>${AB.t}</b><small>${AB.a}</small></span><span class="bp"></span></div>` +
        '<svg class="am-wv b" viewBox="0 0 400 64" preserveAspectRatio="none" aria-hidden="true"></svg>' +
        '<p class="vl" aria-hidden="true">Volume <span class="k a"></span>first song <span class="k b"></span>next song</p><svg class="am-vol" viewBox="0 0 400 44" preserveAspectRatio="none" aria-hidden="true"></svg><i class="am-ov"></i><i class="am-head"></i>' +
      '</div>' +
      '<div class="am-axis" aria-hidden="true"></div>' +
      '<div class="am-zoom"><p class="zl">The beats, four seconds in the middle of the mix</p><div class="am-beats" aria-hidden="true"></div><p class="zn"></p></div>' +
      '<div class="am-now"><div class="np"><span class="nl"></span><span class="nt"></span></div><div class="ipbar-host"></div><div class="am-tm"><span class="t0"></span><span class="t1"></span></div><p class="mk"><span>Mix</span></p></div>' +
      '<div class="am-tools"><button type="button" class="plb"></button><div class="seg"><button type="button" class="am-jump">Back to the start</button></div></div>';
    wrap.append(modeSeg, sum, panel);
    const $p = s => $(s, panel);
    const bar = makeBar($p('.ipbar-host'), { label: 'Position in the playing song', onSeek: () => { } });
    // this bar only shows where the demo is. The strips above it are the control that moves the demo.
    const shown = $p('.ipbar-host'); shown.removeAttribute('tabindex'); shown.setAttribute('role', 'progressbar');
    bar.kind('glow');
    const playBtn = $p('.plb');

    // an invented loudness curve for each song, in seconds of its own time
    const energy = (who, t) => {
      const wob = .12 * Math.sin(t * 2.3) + .08 * Math.sin(t * 5.1 + 1);
      if (who === 'a') return clamp(t > 138 ? lerp(.8, .12, clamp((t - 138) / 22, 0, 1)) : .78 + wob, .06, 1);
      return clamp(t < AB.cue ? .26 + .05 * Math.sin(t * 3) : .8 + wob, .06, 1);
    };
    const bars = (who, x0, x1, tOf, cls) => {
      let s = '';
      for (let x = x0; x < x1; x += 2) {
        const h = Math.max(3, energy(who, tOf(x)) * 50);
        s += `<rect x="${x.toFixed(1)}" y="${((64 - h) / 2).toFixed(1)}" width="1.4" height="${h.toFixed(1)}" rx=".7" class="${cls(x)}"/>`;
      }
      return s;
    };
    const win = () => { const P = plan[st.mode]; return P.a ? [(P.a[0] - AX.t0) * PX, (P.a[1] - AX.t0) * PX] : null; };

    function build() {
      const P = plan[st.mode], bS = P.bStart * PX, endA = (AA.d - AX.t0) * PX, w = win();
      const aStop = st.mode === 'automix' ? w[1] : endA;
      let a = bars('a', 0, endA, x => AX.t0 + x / PX, x => x > aStop ? 'cut' : 'on');
      let b = bars('b', bS, 400, x => P.bFrom + (x - bS) / PX * P.br, () => 'on');
      // beat ticks. Automix: both songs on one grid inside the mix. Otherwise each on its own tempo.
      for (let k = 0; ; k++) {
        const t = k * bA - AX.t0 % bA, x = t * PX; if (x > aStop) break; if (x < 0) continue;
        a += `<line x1="${x.toFixed(1)}" x2="${x.toFixed(1)}" y1="${Math.round((AX.t0 + t) / bA) % 4 === 0 ? 3 : 9}" y2="15" class="tk"/>`;
      }
      const stepB = (st.mode === 'automix' ? mg : bB) * PX;
      for (let k = 0; ; k++) {
        const x = bS + k * stepB; if (x > 400) break;
        b += `<line x1="${x.toFixed(1)}" x2="${x.toFixed(1)}" y1="${k % 4 === 0 ? 49 : 55}" y2="61" class="tk"/>`;
      }
      $p('.am-wv.a').innerHTML = a; $p('.am-wv.b').innerHTML = b;
      // the overlap, and the gain of each song across it
      const ov = $p('.am-ov'), vol = $p('.am-vol');
      if (st.mode === 'off') { ov.style.display = 'none'; vol.innerHTML = ''; }
      else {
        const a0 = bS, a1 = st.mode === 'crossfade' ? endA : w[1];
        ov.style.display = ''; ov.style.left = a0 / 4 + '%'; ov.style.width = (a1 - a0) / 4 + '%';
        let da = '', db = '';
        for (let i = 0; i <= 20; i++) {
          const q = i / 20, x = lerp(a0, a1, q), c = i ? 'L' : 'M';
          da += c + x.toFixed(1) + ' ' + (4 + 36 * (1 - Math.cos(q * Math.PI / 2))).toFixed(1);
          db += c + x.toFixed(1) + ' ' + (4 + 36 * (1 - Math.sin(q * Math.PI / 2))).toFixed(1);
        }
        vol.innerHTML = `<path d="${da}" class="va"/><path d="${db}" class="vb"/>`;
      }
      // the bar's mix marker sits over the first song's whole length
      const m = st.mode === 'off' ? null : plan[st.mode].a.map(x => x / AA.d);
      bar.mix(...(m || [null]));
      const mk = $p('.mk'); mk.style.display = m ? '' : 'none'; if (m) mk.style.setProperty('--mf', m[0]);
      // the close-up of the beats
      const mid = P.a ? (P.a[0] + P.a[1]) / 2 : AA.d, z0 = mid - 2;
      let z = '';
      const dot = (t, row, down) => `<i class="zb ${row}${down ? ' dn' : ''}" style="left:${((t - z0) / 4 * 100).toFixed(2)}%"></i>`;
      if (st.mode === 'automix') {
        const ph = Math.round(mid / mg) * mg;
        for (let k = -8; k <= 8; k++) { const t = ph + k * mg; if (t < z0 - .05 || t > z0 + 4.05) continue; const dn = ((k % 4) + 4) % 4 === 0; z += dot(t, 'a', dn) + dot(t, 'b', dn); if (dn) z += `<i class="zg" style="left:${((t - z0) / 4 * 100).toFixed(2)}%"></i>`; }
      } else {
        for (let k = Math.ceil(z0 / bA); k * bA < z0 + 4.05; k++) { if (st.mode === 'off' && k * bA > AA.d) break; z += dot(k * bA, 'a', k % 4 === 0); }
        const b0 = st.mode === 'off' ? AA.d : AA.d - 6 + .13;
        if (st.mode !== 'off') for (let k = 0; b0 + k * bB < z0 + 4.05; k++) { const t = b0 + k * bB; if (t >= z0 - .05) z += dot(t, 'b', k % 4 === 0); }
      }
      $p('.am-beats').innerHTML = z;
      $p('.zn').textContent = st.mode === 'off' ? 'The songs do not overlap, so there are no beats to line up.' :
        st.mode === 'crossfade' ? 'The beats of the two songs drift apart. Each plays at its own speed.' :
          `Both songs now run at about ${Math.round(meet)} BPM, and their beats fall at the same moments.`;
      sum.textContent = TEXT[st.mode];
      $p('.am-axis').innerHTML = [0, 10, 20, 30, 40].map(t => `<span style="left:${t / AX.span * 100}%">${fmt(AX.t0 + t)}</span>`).join('');
    }
    function paint() {
      const P = plan[st.mode], T = st.T, aT = AX.t0 + T;
      $p('.am-head').style.left = (T / AX.span * 100) + '%';
      $p('.am-rows').setAttribute('aria-valuenow', T.toFixed(1)); $p('.am-rows').setAttribute('aria-valuetext', fmt(aT) + ' in ' + AA.t + (P.a ? ', mix from ' + fmt(P.a[0]) : ''));
      const mixStart = P.a ? P.a[0] : AA.d, mixEnd = P.a ? P.a[1] : AA.d;
      let gA = 1, gB = 0;
      if (P.a) { const q = clamp((aT - mixStart) / (mixEnd - mixStart), 0, 1); gA = Math.cos(q * Math.PI / 2); gB = Math.sin(q * Math.PI / 2); if (aT >= mixEnd) { gA = 0; gB = 1; } }
      else if (aT >= AA.d) { gA = 0; gB = 1; }
      const bT = P.bFrom + Math.max(0, aT - (AX.t0 + P.bStart)) * P.br;
      const onB = gB > gA, mixing = gA > 0 && gB > 0;
      $p('.nl').textContent = onB ? AB.t : AA.t;
      $p('.nt').textContent = mixing ? 'Mixing' : 'Playing';
      $p('.am-now').dataset.mixing = mixing ? '1' : '0';
      const pos = onB ? bT : aT, dd = onB ? AB.d : AA.d;
      bar.set(pos / dd, dd);
      $p('.t0').textContent = fmt(pos); $p('.t1').textContent = fmt(dd);
      $p('.ipbar-host').setAttribute('aria-label', 'Position in ' + (onB ? AB.t : AA.t));
      const m = st.mode === 'off' ? null : P.a.map(x => x / AA.d);
      bar.mix(...(onB || !m ? [null] : m));
      $p('.mk').style.visibility = onB ? 'hidden' : '';
      // tempo readouts: in a matched mix the two songs move to the meeting tempo while they overlap
      const mt = st.mode === 'automix' && mixing, q = clamp((aT - mixStart) / 3, 0, 1);
      $p('.am-row.a .bp').textContent = Math.round(mt ? lerp(AA.bpm, meet, q) : AA.bpm) + ' BPM';
      $p('.am-row.b .bp').textContent = Math.round(st.mode === 'automix' && gB > 0 ? (mt ? meet : AB.bpm * P.br) : AB.bpm) + ' BPM';
      panel.style.setProperty('--ga', gA.toFixed(3)); panel.style.setProperty('--gb', gB.toFixed(3));
    }
    const loop = runner(dt => { st.T += dt / 1000; if (st.T > AX.span + 1.5) st.T = 0; paint(); });
    const sync = () => { if (st.active && st.playing) loop.start(); else loop.stop(); };
    const icon = () => { playBtn.innerHTML = ic(st.playing ? 'pause' : 'play'); playBtn.setAttribute('aria-label', st.playing ? 'Pause the demo' : 'Play the demo'); };
    playBtn.addEventListener('click', () => { st.playing = !st.playing; icon(); sync(); });
    $p('.am-jump').addEventListener('click', () => { st.T = 0; paint(); });
    // the strips are a slider: click or drag to move the demo, or use the arrow keys (1 s), Page Up and Down (5 s), Home and End
    const rows = $p('.am-rows');
    rows.setAttribute('role', 'slider'); rows.tabIndex = 0; rows.setAttribute('aria-label', 'Demo position, from 2:08 in the first song');
    rows.setAttribute('aria-valuemin', '0'); rows.setAttribute('aria-valuemax', String(AX.span));
    const seek = t => { st.T = clamp(t, 0, AX.span); paint(); };
    const atX = e => { const r = rows.getBoundingClientRect(); seek((e.clientX - r.left) / r.width * AX.span); };
    let drag = false;
    rows.addEventListener('pointerdown', e => { drag = true; rows.setPointerCapture(e.pointerId); atX(e); });
    rows.addEventListener('pointermove', e => { if (drag) atX(e); });
    rows.addEventListener('pointerup', () => { drag = false; }); rows.addEventListener('pointercancel', () => { drag = false; });
    rows.addEventListener('keydown', e => {
      const d = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 5, PageDown: -5 }[e.key];
      if (d != null) { seek(st.T + d); e.preventDefault(); }
      else if (e.key === 'Home') { seek(0); e.preventDefault(); } else if (e.key === 'End') { seek(AX.span); e.preventDefault(); }
    });
    icon(); build(); paint();
    presence(root, on => { st.active = on; sync(); });
    RM.addEventListener('change', sync);
  }

  /* The one public entry for the phone pages: a hosted card in `root` with the phone's tabs and callbacks. */
  window.AnderPlayer = { host: (root, o) => initHost(root, o || {}) };
  function init() {
    const p = $('#pp-root'), l = $('#lp-root'), a = $('#ap-root');
    if (p) initPlayer(p);
    if (l) initLyrics(l);
    if (a) initAutomix(a);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init); else init();
})();
