/* Ander phone demos: the Search tab (Explore, before anything is typed) and the Library tab, as in the app's 1.0 code
   (shared/.../ui/metroloop/explore and .../library in MetroLoop). Drawn for Mural ('a') or Slate ('b').
   Everything shown is invented (app-data.js). The phone owns the pages that open from here (opts.open) and playback (opts.play). */
(() => {
  'use strict';
  const D = window.ANDER_DATA;
  const P = {
    search: 'M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
    back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
    close: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
    add: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
    shuffle: 'M10.59 9.17 5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z',
    right: 'M10 6 8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z',
    play: 'M8 5v14l11-7z',
    grid: 'M3 3v8h8V3H3zm6 6H5V5h4v4zm-6 4v8h8v-8H3zm6 6H5v-4h4v4zm4-16v8h8V3h-8zm6 6h-4V5h4v4zm-6 4v8h8v-8h-8zm6 6h-4v-4h4v4z',
    list: 'M3 13h2v-2H3v2zm0 4h2v-2H3v2zm0-8h2V7H3v2zm4 4h14v-2H7v2zm0 4h14v-2H7v2zM7 7v2h14V7H7z',
    down: 'M7.41 8.59 12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z',
    up: 'M7.41 15.41 12 10.83l4.59 4.58L18 14l-6-6-6 6z',
    mic: 'M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z',
    dots: 'M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z',
    fill: 'M5 5v2h9.59L5 16.59 6.41 18 16 8.41V18h2V5z',
    hist: 'M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.95 8.95 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z',
    save: 'M14 10H3v2h11v-2zm0-4H3v2h11V6zm4 8v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM3 16h7v-2H3v2z',
    heart: 'M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5 22 5.42 19.58 3 16.5 3zm-4.4 15.55-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z',
    shift: 'M12 8.41 16.59 13H14v6h-4v-6H7.41L12 8.41M12 5.5 4 14h4v7h8v-7h4l-8-8.5z',
    bksp: 'M22 3H7c-.69 0-1.23.35-1.59.88L0 12l5.41 8.11c.36.53.9.89 1.59.89h15c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm0 16H7.07L2.4 12l4.66-7H22v14zm-11.59-2L14 13.41 17.59 17 19 15.59 15.41 12 19 8.41 17.59 7 14 10.59 10.41 7 9 8.41 12.59 12 9 15.59z',
  };
  const ic = (k, extra = '') => `<svg viewBox="0 0 24 24" aria-hidden="true"${extra}><path d="${P[k]}"/></svg>`;
  const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const cov = k => `covers/${k}.svg`;
  const RM = matchMedia('(prefers-reduced-motion: reduce)');
  const smooth = () => RM.matches ? 'auto' : 'smooth';

  /* Who made it, as short as it can be said (exploreLine) */
  const line = it => it.type === 'album' || it.type === 'song' || it.type === 'video' ? it.a : it.type === 'playlist' ? (it.by || `${it.n} songs`) : it.type === 'artist' ? it.subs : it.type === 'show' ? it.by : it.type === 'episode' ? it.show : it.type === 'profile' ? 'Profile' : '';
  /* the second line under a search result, as the app writes it (type, then who, then a number) */
  const B = ' \u2022 ';
  const subOf = it => ({
    song: `${it.a}${it.plays ? B + it.plays : it.len ? B + it.len : ''}`, video: `${it.a}${B}${it.len}`, album: `${it.kind || 'Album'}${B}${it.a}${B}${it.year}`,
    artist: 'Artist', playlist: `Playlist${B}${it.by}`, show: `Podcast${B}${it.by}`, episode: it.show, profile: 'Profile',
  })[it.type] || '';
  const KIND = { song: 'Song', video: 'Video', album: 'Album', artist: 'Artist', playlist: 'Playlist', show: 'Podcast', episode: 'Episode', profile: 'Profile' };
  /* Mural cuts round pictures (artists, people) into its shapes: cookie, flower, clover, circle */
  const blob = (n, d) => { let p = ''; for (let i = 0; i <= 120; i++) { const a = i / 120 * 2 * Math.PI, r = .5 - d + d * Math.cos(n * a); p += (i ? 'L' : 'M') + (.5 + r * Math.cos(a)).toFixed(4) + ' ' + (.5 + r * Math.sin(a)).toFixed(4); } return p + 'Z'; };
  const SHAPES = `<svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>${[[11, .018], [6, .045], [4, .06], [9, .03]].map(([n, d], i) => `<clipPath id="aps${i}" clipPathUnits="objectBoundingBox"><path d="${blob(n, d)}"/></clipPath>`).join('')}</defs></svg>`;
  const shapeOf = k => [...k].reduce((s, c) => s + c.charCodeAt(0), 0) % 5;
  /* The page title shrinks for long names (PageTitle) */
  const titleClass = t => t.length <= 9 ? '' : t.length <= 13 ? ' s1' : ' s2';
  /* Mural's band tint and Slate's lead colour */
  const tint = it => D.colour(it.k);

  /* ---------------------------------------------------------------- item pages (upstream album, playlist and artist pages in the look's colours,
     as in the 1.0 screenshots: big cover, an info panel, Shuffle and Play all; the artist's picture runs under the status bar) */
  const J = o => esc(JSON.stringify(o));
  const prow = (k, t, a, len, n) => `<button class="prw" data-ps="${esc(k + '|' + t + '|' + a)}">${n ? `<span class="pn2">${n}</span>` : `<img src="${cov(k)}" alt="" loading="lazy">`}<div><b class="tx">${esc(t)}</b><span class="tx">${esc(a)}${len ? ' \u2022 ' + len : ''}</span></div><i class="pdots" aria-hidden="true">${ic('dots')}</i></button>`;
  const pcard = (it, round) => `<button class="pcd${round ? ' rd' : ''}" ${it.type === 'artist' ? `data-artist="${it.k}"` : `data-item="${J(it)}"`}><img src="${cov(it.k)}" alt="" loading="lazy"><b class="tx">${esc(it.t)}</b><span class="tx">${esc(round ? 'Artist' : `${it.kind || 'Album'} \u2022 ${it.year || 2026}`)}</span></button>`;
  const keysFor = id => { const all = Object.keys(D.C), s = [...String(id)].reduce((a, c) => a * 31 + c.charCodeAt(0), 7) >>> 0; return Array.from({ length: 14 }, (_, i) => all[(s + i * 7) % all.length]); };
  const mins = n => `${Math.round(n * 3.4)} minutes`;
  function page(it, look) {
    const top = (title, light) => `<div class="pbar${light ? ' on-pic' : ''}"><button class="ib" data-back aria-label="Back">${ic('back')}</button><b class="tx">${title ? esc(title) : ''}</b><button class="ib" data-pmenu aria-label="More">${ic('dots')}</button></div>`;
    const btns = (third, label) => `<div class="pbtns"><button class="pfill" data-shuf>${ic('shuffle')}Shuffle</button><button class="pfill" data-pl>${ic('play')}Play all</button><button class="pround" data-p3 aria-label="${label}">${ic(third)}</button></div>`;
    let h = '';
    if (it.type === 'artist' || it.type === 'profile') {
      const art = it.type === 'artist', k = it.k, fans = keysFor(k).filter(x => x !== k).slice(0, 8);
      h = `<div class="ahero"><img src="${cov(k)}" alt=""><i></i>${top('', true)}<h1>${esc(it.t)}</h1></div>` +
        `<p class="asub">${art ? `${esc(it.subs || '12K subscribers')} \u2022 ${D.plays(k).replace(' plays', '')} monthly audience` : 'Profile'}</p>` +
        (art ? `<div class="abtns"><button class="psoft" data-sub>${ic('add')}<span>Subscribe</span></button><button class="pfill" data-pl>${ic('play')}Play</button><button class="psq" data-shuf aria-label="Shuffle">${ic('shuffle')}</button><button class="psq" data-radio aria-label="Radio">${ic('list')}</button></div>` +
          `<h2 class="ph2">Latest release</h2><div class="plat"><button class="plm" data-item="${J(D.album(k, 2026, 'Single'))}"><img src="${cov(k)}" alt=""><div><b>${esc(D.titleOf(k))}</b><span>Single \u2022 2026</span></div></button><button class="pfill sm" data-pl>${ic('play')}Play</button></div>` +
          `<h2 class="ph2">Top songs</h2>${D.songsOf(k, 5).map((t, i) => prow(k, t, it.t, D.plays(k, i))).join('')}` +
          `<h2 class="ph2">Albums</h2><div class="pstrip">${[D.album(k, 2024), D.album(fans[0], 2022, 'EP')].map(a => pcard({ ...a, a: it.t })).join('')}</div>` +
          `<h2 class="ph2">Fans might also like</h2><div class="pstrip">${fans.map(x => pcard(D.ART(x), true)).join('')}</div>`
          : `<h2 class="ph2">Playlists</h2>${(it.lists || []).map(p => `<button class="prw" data-item="${J(p)}"><img src="${cov(p.k)}" alt=""><div><b class="tx">${esc(p.t)}</b><span class="tx">Playlist \u2022 ${p.n} songs</span></div></button>`).join('') || '<p class="empty">No public playlists yet</p>'}`);
    } else if (it.type === 'album') {
      const n = 8, songs = D.songsOf(it.k, n);
      h = top(it.t) + `<img class="pcov" src="${cov(it.k)}" alt="">` +
        `<div class="pinfo"><b class="pt">${esc(it.t)}</b><button class="pby" data-artist="${it.k}">${esc(it.a)}</button><span>${it.year || 2026} \u2022 ${n} songs \u2022 ${mins(n)}</span></div>` +
        btns('heart', 'Like') + songs.map((t, i) => prow(it.k, t, it.a, D.lengthOf(it.k, i), i + 1)).join('');
    } else {
      const n = it.type === 'auto' ? 12 : Math.min(14, it.n || 12), keys = keysFor(it.id || it.k), by = it.by || 'You';
      h = top('') + `<img class="pcov" src="${cov(it.k)}" alt="">` +
        `<div class="pinfo"><b class="pt">${esc(it.t)}</b>${it.type === 'auto' ? '' : `<span class="pown"><img src="${cov(keys[3])}" alt="">${esc(by)}</span>`}<span>${it.type === 'auto' ? 'Auto playlist' : `${D.plays(it.id || it.k).replace(' plays', '')} views`} \u2022 ${n} songs \u2022 ${mins(n)}</span>${it.type === 'auto' ? '' : `<span>Playlist \u2022 ${esc(by)}</span>`}</div>` +
        btns('add', 'Add to library') + keys.slice(0, n).map((k, i) => prow(k, D.songsOf(k, 3)[i % 3], D.artistOf(k), D.lengthOf(k, i))).join('');
    }
    return `<div class="ap ap-${look} apg">${h}</div>`;
  }

  function make(root, opts) {
    const look = opts.look, A = look === 'a';
    root.classList.add('ap', 'ap-' + look);
    let reg = [];
    const put = it => { reg.push(it); return reg.length - 1; };
    const st = {
      tab: null,
      open: null, swaps: {}, mood: 0, list: null, ex: 0, // explore
      filter: 'all', albums: 'liked', grid: true, sort: 'Date added', asc: false, lib: 0, // library
      sq: null, rf: 'all', typing: false, hist: D.RECENT.slice(), tmode: 'all', pchip: null, // search
    };
    root.insertAdjacentHTML('beforebegin', SHAPES);

    /* ---------------------------------------------------------------- shared pieces */
    const libLine = it => it.type === 'playlist' && st.tab === 'lib' ? `${it.n} songs \u2022 ${it.by}` : it.type === 'artist' && st.tab === 'lib' ? 'Artist' : line(it);
    const cell = (it, cls = '') => `<button class="cell${cls}" data-i="${put(it)}"><img src="${cov(it.k)}" alt="" loading="lazy"><b class="tx">${esc(it.t)}</b><span class="tx">${esc(libLine(it))}</span></button>`;
    const row = (it, rank, cls = '') => `<button class="lrow${cls}" data-i="${put(it)}">${rank ? `<span class="rk">${rank}</span>` : ''}<img src="${cov(it.k)}" alt="" loading="lazy"><div><b class="tx">${esc(it.t)}</b><span class="tx">${esc(libLine(it))}</span></div></button>`;
    const playBtn = (it, size) => `<button class="pbtn" data-play="${put(it)}" aria-label="Play ${esc(it.t)}" style="width:${size}px;height:${size}px">${ic('play')}</button>`;
    const threeOf = (items, swaps, skipLead) => {
      if (items.length <= 3) return items;
      const start = swaps * 3 + (skipLead ? 1 : 0);
      return [0, 1, 2].map(i => items[(start + i) % items.length]);
    };
    const three = (items, popped) => `<div class="three">${items.map(it => cell(it, popped ? ' pop' : '')).join('')}</div>`;
    const wayRow = w => `<div class="brow"><button class="tmore" data-more="${w.kind}">${ic('shuffle')}<em>Three more</em></button><button class="all" data-list="${w.kind}"><em>${D.wayCount(w)}</em>${ic('right')}</button></div>`;

    /* ---------------------------------------------------------------- Explore: Mural */
    function muralWays(popKind) {
      return `<div class="bands">${D.WAYS.map(w => {
        const open = st.open === w.kind, lead = w.items[0], sw = st.swaps[w.kind] || 0;
        return `<div class="band${open ? ' open' : ''}" style="--k:${tint(lead)}"><button class="bh" data-way="${w.kind}" aria-expanded="${open}"><img src="${cov(lead.k)}" alt=""><div><b class="tx">${w.name}</b><span class="tx">${esc(D.wayFact(w))}</span></div>${ic('add')}</button>` +
          `<div class="bo"><div>${three(threeOf(w.items, sw, true), popKind === w.kind)}${wayRow(w)}</div></div></div>`;
      }).join('')}</div>`;
    }
    const leadCard = (it, caption, cls = '', list = '') => `<div class="lcard${cls}" role="button" tabindex="0" ${list ? `data-list="${esc(list)}"` : `data-i="${put(it)}"`} aria-label="${esc(caption)}: ${esc(it.t)}"><img src="${cov(it.k)}" alt=""><i></i><div class="lr"><div><small>${esc(caption)}</small><b>${esc(it.t)}</b><span>${esc(line(it))}</span></div>${playBtn(it, 62)}</div></div>`;
    function muralMoods() {
      return `<h2 class="hd">What's the mood?</h2><div class="words" role="tablist">${D.MOODS.map((m, i) => `<button role="tab" data-word="${i}" aria-selected="${i === st.mood}" class="${i === st.mood ? 'on' : ''}">${m.name.toLowerCase()}</button>`).join('')}</div>` +
        `<div class="cards">${D.MOODS.map(m => leadCard(m.items[0], `For ${m.name.toLowerCase()}`, '', 'mood:' + m.name)).join('')}</div>`;
    }

    /* ---------------------------------------------------------------- Explore: Slate */
    /* where each panel stands, closed or with one open (slateSpots, at the phone's own text size) */
    function slateSpots(n, open) {
      if (open != null) {
        const tall = 62 + 101 + 45 + 14 + 48;
        const rowAt = { 3: [[14, 0, 122], [133, 8, 122], [253, -4, 125]], 2: [[14, 0, 180], [190, 8, 188]], 1: [[16, 0, 360]] }[n - 1] || [];
        let next = 0;
        return Array.from({ length: n }, (_, i) => {
          if (i === open) return { x: 16, y: 0, w: 360, h: tall, t: 34, pic: 0, z: 5 };
          const [x, down, w] = rowAt[next++];
          return { x, y: tall + 18 + down, w, h: 128, t: 19, pic: 50, z: next };
        });
      }
      const lead = { x: 16, y: 0, w: 238, h: 246, t: 40, pic: 116, z: 3 };
      const dark = { x: 236, y: 34, w: 142, h: 196, t: 25, pic: 78, z: 1, inset: 30, fact: 100 };
      return [lead, dark, { x: 14, y: 262, w: 172, h: 142, t: 25, pic: 62, z: 2, fact: 90, name: 138 }, { x: 174, y: 232, w: 206, h: 150, t: 27, pic: 74, z: 4, fact: 110 }].slice(0, n);
    }
    function slateWays() {
      const ways = D.WAYS.slice(0, 4), oi = ways.findIndex(w => w.kind === st.open), open = oi < 0 ? null : oi;
      const spots = slateSpots(ways.length, open), H = Math.max(...spots.map(s => s.y + s.h));
      return `<div class="wscene" style="height:${H}px">${ways.map((w, i) => {
        const s = spots[i], isOpen = i === open, dk = i === 1, sw = st.swaps[w.kind] || 0;
        return `<div class="wp pn${dk ? ' pdk' : ''}${isOpen ? ' open' : ''}" data-wp="${w.kind}" ${isOpen ? '' : `role="button" tabindex="0" aria-label="${w.name}, ${esc(D.wayFact(w))}, closed"`} style="left:${s.x}px;top:${s.y}px;width:${s.w}px;height:${s.h}px;z-index:${s.z}">` +
          `<img class="wi" src="${cov(w.items[0].k)}" alt="" style="transform:scale(${(s.pic / 116).toFixed(3)});opacity:${isOpen ? 0 : 1}">` +
          `<div class="wtx" style="padding-left:${s.inset || 16}px;padding-right:${isOpen ? 52 : 8}px"><b style="font-size:${s.t}px;max-width:${s.name || 360}px">${w.name}</b>${open == null ? `<span class="sf" style="max-width:${s.fact || 150}px">${esc(D.wayFact(w))}</span>` : ''}</div>` +
          (isOpen ? `<div class="win">${three(threeOf(w.items, sw, false), false)}${wayRow(w)}</div><button class="ib x" data-close aria-label="Close">${ic('close')}</button>` : '') +
          `</div>`;
      }).join('')}</div>`;
    }
    function slateMoods() {
      return `<h2 class="hd">What's the mood?</h2><div class="moods"><div class="stacks">${D.MOODS.map(m => {
        const it = m.items[0];
        return `<div class="stk" data-list="mood:${esc(m.name)}" role="button" tabindex="-1" aria-label="For ${esc(m.name)}: ${esc(it.t)}"><div class="cv pn"><img src="${cov(it.k)}" alt=""></div><div class="tp pn"><b>${esc(it.t)}</b><span class="sf">${esc(line(it))}</span></div>${playBtn(it, 62)}</div>`;
      }).join('')}</div><div class="wheel" role="listbox" aria-label="Moods">${D.MOODS.map((m, i) => `<button role="option" data-wheel="${i}">${esc(m.name)}</button>`).join('')}</div><i class="mark"></i></div>`;
    }

    /* ---------------------------------------------------------------- Explore: the full list of a way or a mood */
    function listOf(key) {
      if (key.startsWith('mood:')) {
        const m = D.MOODS.find(x => x.name === key.slice(5));
        return m && { title: m.name, caption: `For ${A ? m.name.toLowerCase() : m.name.toLowerCase()}`, items: m.items, ranked: false };
      }
      const w = D.WAYS.find(x => x.kind === key);
      return w && { title: w.name, caption: w.kind === 'charts' ? 'Number 1' : D.wayFact(w), items: w.items, ranked: w.kind === 'charts' };
    }
    function fullList(key) {
      const L = listOf(key), lead = L.items[0], rest = L.items.slice(1);
      const head = `<button class="ib back" data-shut aria-label="Back">${ic('back')}</button><h1 class="ptitle${titleClass(L.title)}">${esc(L.title)}</h1>`;
      if (A) {
        const body = L.ranked ? rest.map((it, i) => row(it, i + 2)).join('') : chunk(rest, 3).map(r => three(r, false)).join('');
        return head + `<div style="padding-bottom:18px">${leadCard(lead, L.caption, ' lbig')}</div><div class="rest">${body}</div>`;
      }
      const slead = `<div class="slead"><div class="cv pn" data-i="${put(lead)}" role="button" tabindex="0" aria-label="${esc(L.caption)}: ${esc(lead.t)}"><img src="${cov(lead.k)}" alt=""></div><div class="tp pn"><small class="sf">${esc(L.caption)}</small><b>${esc(lead.t)}</b><span class="sf">${esc(line(lead))}</span></div>${playBtn(lead, 96)}</div>`;
      return head + slead + `<div class="sheet">${rest.map((it, i) => row(it, L.ranked ? i + 2 : 0)).join('')}</div>`;
    }
    const chunk = (a, n) => a.reduce((o, x, i) => (i % n ? o[o.length - 1].push(x) : o.push([x]), o), []);

    /* ---------------------------------------------------------------- Search: results (upstream search, in the look's colours) */
    const RF = [['all', 'All'], ['tracks', 'Tracks'], ['videos', 'Videos'], ['albums', 'Albums'], ['artists', 'Artists'], ['featured', 'Featured playlists'], ['community', 'Community playlists'], ['podcasts', 'Podcasts'], ['episodes', 'Episodes'], ['profiles', 'Profiles']];
    let found = null;
    const results = () => { if (!found || found.q !== st.sq) found = { q: st.sq, r: D.search(st.sq, opts.shows || []) }; return found.r; };
    const pic = (it, cls = '') => {
      const round = it.type === 'artist' || it.type === 'profile';
      const clip = A && round ? (shapeOf(it.k) < 4 ? ` style="clip-path:url(#aps${shapeOf(it.k)})"` : ' style="border-radius:50%"') : '';
      return `<img class="${cls}${round ? ' rd' : ''}" src="${cov(it.k)}" alt="" loading="lazy"${clip}>`;
    };
    const rrow = (it, tall) => `<div class="rr${tall ? ' tall' : ''}"><button class="rm" data-i="${put(it)}">${pic(it)}<div><b class="tx">${esc(it.t)}</b><span class="tx">${esc(subOf(it))}</span></div></button><button class="ib dots" data-menu="${reg.length - 1}" aria-label="More for ${esc(it.t)}">${ic('dots')}</button></div>`;
    const rcard = (it, wide) => `<button class="rc${wide ? ' wide' : ''}" data-i="${put(it)}">${pic(it)}<b class="tx">${esc(it.t)}</b><span class="tx">${esc(wide ? `${it.a}${B}${it.views}` : subOf(it))}</span></button>`;
    const rhead = (k, t) => `<button class="rh" data-rf="${k}">${t}</button>`;
    function resultsPage() {
      const r = results(), f = st.rf;
      const chips = `<div class="rchips" role="tablist" aria-label="Show only">${RF.map(([k, t]) => `<button class="rchip" role="tab" data-rf="${k}" aria-selected="${k === f}">${t}</button>`).join('')}</div>`;
      if (f !== 'all') {
        const L = r[f].items, name = RF.find(x => x[0] === f)[1].toLowerCase();
        return chips + (L.length ? `<div class="rlist">${L.map(it => rrow(it)).join('')}</div>` : `<p class="empty">No ${name} for \u201c${esc(st.sq)}\u201d</p>`);
      }
      const top = r.top, pl = top.type === 'song' || top.type === 'video' || top.type === 'episode';
      const card = `<h2 class="rh0">Top results</h2><div class="tcard" style="--k:${tint(top)}"><div class="tr"><button class="tm" data-i="${put(top)}">${pic(top)}<div><b>${esc(top.t)}</b><span class="tx">${esc(KIND[top.type])} \u00b7 ${esc(top.type === 'artist' ? top.subs : line(top))}</span></div></button><button class="ib dots" data-menu="${reg.length - 1}" aria-label="More for ${esc(top.t)}">${ic('dots')}</button></div>` +
        `<div class="tb"><button class="tplay" data-play="${put(top)}">${ic('play')}Play</button><button class="tsave" data-saved="${esc(top.t)}">${ic(top.type === 'artist' ? 'add' : 'save')}${top.type === 'artist' ? 'Subscribe' : pl ? 'Add to playlist' : 'Save'}</button></div></div>`;
      const strip = (k, t, wide) => r[k].items.length ? rhead(k, t) + `<div class="rstrip">${r[k].items.slice(0, 8).map(it => rcard(it, wide)).join('')}</div>` : '';
      const rows = (k, t, n = 3) => r[k].items.length ? rhead(k, t) + r[k].items.slice(0, n).map(it => rrow(it, k === 'tracks')).join('') : '';
      return chips + card + rows('tracks', 'Tracks', 4) + strip('videos', 'Videos', true) + strip('albums', 'Albums') + rows('artists', 'Artists') +
        strip('community', 'Community playlists') + strip('featured', 'Featured playlists') + strip('podcasts', 'Podcasts') + rows('episodes', 'Episodes') + rows('profiles', 'Profiles');
    }

    /* ---------------------------------------------------------------- Search: typing (the field floats above the keyboard) */
    const KEYS = { abc: ['qwertyuiop', 'asdfghjkl', 'zxcvbnm'], num: ['1234567890', '-/:;()&@"', '.,?!\'#'] };
    let sk = null, caps = false, layout = 'abc';
    function keyboard() {
      const k = KEYS[layout], key = (c, w = '') => `<button class="ky${w}" data-k="${esc(c)}" tabindex="-1">${esc(caps && layout === 'abc' ? c.toUpperCase() : c)}</button>`;
      return `<div class="kr">${[...k[0]].map(c => key(c)).join('')}</div><div class="kr in">${[...k[1]].map(c => key(c)).join('')}</div>` +
        `<div class="kr"><button class="ky fn${caps ? ' on' : ''}" data-shift tabindex="-1" aria-label="Shift">${layout === 'abc' ? ic('shift') : ''}</button>${[...k[2]].map(c => key(c)).join('')}<button class="ky fn" data-del tabindex="-1" aria-label="Delete">${ic('bksp')}</button></div>` +
        `<div class="kr"><button class="ky fn wd" data-lay tabindex="-1">${layout === 'abc' ? '123' : 'ABC'}</button>${key(',')}<button class="ky spc" data-k=" " tabindex="-1" aria-label="Space"></button>${key('.')}<button class="ky fn wd go" data-go tabindex="-1" aria-label="Search">${ic('search')}</button></div>`;
    }
    function libMatches(q) {
      const n = q.trim().toLowerCase(); if (!n) return [];
      const pool = [...D.MINE, ...D.catalog().filter(x => x.type === 'song').slice(0, 60)];
      return pool.filter(x => (x.t + ' ' + (x.a || '') + ' ' + (x.by || '')).toLowerCase().includes(n)).slice(0, 30);
    }
    function typingList(q) {
      if (st.tmode === 'lib') {
        if (!q.trim()) return `<p class="empty">Search your songs, albums, artists and playlists</p>`;
        const m = libMatches(q);
        return m.length ? `<h2 class="sh">In your library</h2><div class="rlist">${m.map(it => rrow(it)).join('')}</div>` : `<p class="empty">Nothing in your library matches \u201c${esc(q.trim())}\u201d</p>`;
      }
      if (!q.trim()) {
        if (!st.hist.length) return `<p class="empty">Search for songs, artists, podcasts and more</p>`;
        return `<h2 class="sh">Recent searches</h2><div class="sgrp">${st.hist.map(h => `<div class="sg"><button class="sgm" data-sq="${esc(h)}"><i>${ic('hist')}</i><span class="tx">${esc(h)}</span></button><button class="ib" data-forget="${esc(h)}" aria-label="Remove ${esc(h)}">${ic('close')}</button></div>`).join('')}</div>`;
      }
      const sug = D.suggest(q), r = D.search(q, opts.shows || []);
      const rec = [r.top, ...r.tracks.items.slice(0, 2)].filter((x, i, a) => a.indexOf(x) === i);
      return `<h2 class="sh">Suggestions</h2><div class="sgrp">${sug.map(h => `<div class="sg"><button class="sgm" data-sq="${esc(h)}"><i>${ic('search')}</i><span class="tx">${esc(h)}</span></button><button class="ib" data-fill="${esc(h)}" aria-label="Put ${esc(h)} in the box">${ic('fill')}</button></div>`).join('')}</div>` +
        `<h2 class="sh">Recommended</h2><div class="rlist">${rec.map(it => rrow(it)).join('')}</div>`;
    }
    function openTyping(mode = 'all') {
      if (sk) return;
      st.typing = true; layout = 'abc'; caps = false; st.tmode = mode;
      sk = document.createElement('div');
      sk.className = `ap ap-${look} sk on`;
      sk.setAttribute('role', 'dialog'); sk.setAttribute('aria-label', 'Search');
      sk.innerHTML = `<div class="skp"></div><div class="skf"><button class="ib" data-skback aria-label="Back">${ic('back')}</button><input type="search" inputmode="none" enterkeyhint="search" autocomplete="off" spellcheck="false" placeholder="${mode === 'lib' ? 'Search your library' : 'Songs, artists, podcasts'}" aria-label="${mode === 'lib' ? 'Search your library' : 'Search'}"><button class="ib" data-skclear aria-label="Clear">${ic('close')}</button></div><div class="kbd" aria-hidden="true">${keyboard()}</div>`;
      (opts.phone || root.parentNode).append(sk);
      const inp = sk.querySelector('input');
      inp.value = mode === 'lib' ? '' : (st.sq || '');
      const list = () => { const v = inp.value; reg = reg.slice(0, keepReg()); sk.querySelector('.skp').innerHTML = typingList(v); sk.querySelector('[data-skclear]').hidden = !v; };
      inp.addEventListener('input', list);
      inp.addEventListener('keydown', e => {
        if (e.key === 'Enter') { e.preventDefault(); if (st.tmode === 'lib') inp.blur(); else commit(inp.value); }
        else if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); closeTyping(true); }
      });
      sk.addEventListener('pointerdown', e => { if (e.target.closest('.kbd,[data-skclear],[data-fill]')) e.preventDefault(); }); // the drawn keys keep the box focused
      sk.addEventListener('click', e => {
        const t = e.target;
        const k = t.closest('[data-k]');
        if (k) { let c = k.dataset.k; if (caps && layout === 'abc') { c = c.toUpperCase(); caps = false; redrawKeys(); } inp.setRangeText(c, inp.selectionStart, inp.selectionEnd, 'end'); return list(); }
        if (t.closest('[data-del]')) { const a = inp.selectionStart, b = inp.selectionEnd; if (a === b && a > 0) inp.setRangeText('', a - 1, a, 'end'); else if (a !== b) inp.setRangeText('', a, b, 'end'); return list(); }
        if (t.closest('[data-shift]')) { caps = !caps; return redrawKeys(); }
        if (t.closest('[data-lay]')) { layout = layout === 'abc' ? 'num' : 'abc'; caps = false; return redrawKeys(); }
        if (t.closest('[data-go]')) return st.tmode === 'lib' ? undefined : commit(inp.value);
        if (t.closest('[data-skback]')) return closeTyping(true);
        if (t.closest('[data-skclear]')) { inp.value = ''; inp.focus(); return list(); }
        const fl = t.closest('[data-fill]');
        if (fl) { inp.value = fl.dataset.fill + ' '; inp.focus(); inp.setSelectionRange(inp.value.length, inp.value.length); return list(); }
        const fg = t.closest('[data-forget]');
        if (fg) { st.hist = st.hist.filter(h => h !== fg.dataset.forget); return list(); }
        const sq = t.closest('[data-sq]');
        if (sq) return commit(sq.dataset.sq);
        const m = t.closest('[data-menu]');
        if (m) return menu(reg[+m.dataset.menu]);
        const it = t.closest('[data-i]');
        if (it) { const x = reg[+it.dataset.i]; if (st.tmode === 'lib') closeTyping(false); else commit(inp.value, true); return openItem(x, it.querySelector('img')); }
      });
      const redrawKeys = () => { sk.querySelector('.kbd').innerHTML = keyboard(); };
      list();
      requestAnimationFrame(() => { inp.focus({ preventScroll: true }); inp.setSelectionRange(inp.value.length, inp.value.length); });
      paintRow();
    }
    const keepReg = () => st.tab ? reg.length : 0;
    function closeTyping(toExplore) {
      if (!sk) return;
      const el = sk; sk = null; st.typing = false;
      el.classList.remove('on'); setTimeout(() => el.remove(), 230);
      if (toExplore && st.tab === 'search' && st.sq !== null) { st.sq = null; draw(); root.scrollTop = st.ex; }
      paintRow();
      const b = opts.srow && opts.srow.querySelector('button'); b && b.focus({ preventScroll: true });
    }
    function commit(q, quiet) {
      q = q.trim();
      if (!q) return;
      st.hist = [q, ...st.hist.filter(h => h !== q)].slice(0, 6);
      const was = st.sq; st.sq = q; st.rf = 'all';
      if (sk) { const el = sk; sk = null; st.typing = false; el.classList.remove('on'); setTimeout(() => el.remove(), 230); }
      if (was === null) st.ex = root.scrollTop;
      if (!quiet || was !== q) { draw(); root.scrollTop = 0; }
      paintRow();
    }
    /* the row in the bar: a box to tap on Explore and Library, the search itself on results */
    function paintRow() {
      const row = opts.srow; if (!row) return;
      const on = st.tab === 'search' || (st.tab === 'lib' && st.filter !== 'podcast');
      opts.searchRow && opts.searchRow(on && !st.typing && !(opts.pageOpen && opts.pageOpen()));
      if (!on) return;
      row.className = 'hm-srow srw-' + look;
      row.innerHTML = st.tab === 'search' && st.sq !== null
        ? `<div class="srw"><button class="si" data-sback aria-label="Back to Explore">${ic('back')}</button><button class="sx tx" data-sopen aria-label="Change the search: ${esc(st.sq)}">${esc(st.sq)}</button><button class="si" data-sclear aria-label="Clear the search">${ic('close')}</button></div>`
        : st.tab === 'lib' ? `<div class="srw"><button class="sb" data-sopen aria-label="Search your library">${ic('search')}<span class="tx">Search your library</span></button></div>`
        : `<div class="srw"><button class="sb" data-sopen aria-label="Search songs, artists, podcasts">${ic('search')}<span class="tx">Songs, artists, podcasts</span></button><button class="si" data-mic aria-label="Search by voice">${ic('mic')}</button></div>`;
    }
    if (opts.srow) opts.srow.addEventListener('click', e => {
      const t = e.target;
      if (t.closest('[data-mic]')) return toast('In the app this listens and searches by voice');
      if (t.closest('[data-sback]')) { st.sq = null; draw(); root.scrollTop = st.ex; return paintRow(); }
      if (t.closest('[data-sclear]')) { st.sq = ''; openTyping(); return; }
      if (t.closest('[data-sopen]')) openTyping(st.tab === 'lib' ? 'lib' : 'all');
    });
    /* the dots beside a result: the app's menu, said in one line here */
    function menu(it) {
      const say = { song: 'Play next, Add to queue, Add to playlist, Go to artist', video: 'Play next, Add to queue, Add to playlist, Go to artist', album: 'Play next, Add to queue, Save to library, Go to artist', artist: 'Shuffle, Radio, Subscribe', playlist: 'Play next, Add to queue, Save to library', show: 'Subscribe, Go to podcast', episode: 'Play next, Add to queue, Save for later', profile: 'Open profile' }[it.type] || '';
      toast(`${it.t}: ${say}`);
    }
    function openItem(it, img) {
      if (it.type === 'song' || it.type === 'video' || it.type === 'episode') return opts.play && opts.play(it, img);
      return opts.open && opts.open(it);
    }
    let toastEl = null, toastT = 0;
    function toast(msg) {
      if (opts.toast) return opts.toast(msg);
      if (!toastEl) { toastEl = document.createElement('div'); toastEl.className = 'aptoast'; toastEl.setAttribute('role', 'status'); (opts.phone || root.parentNode).append(toastEl); }
      toastEl.textContent = msg; toastEl.classList.add('on');
      clearTimeout(toastT); toastT = setTimeout(() => toastEl.classList.remove('on'), 2600);
    }

    function explore(popKind) {
      if (st.sq !== null && st.sq !== '') return resultsPage();
      if (st.list) return fullList(st.list);
      return `<h1 class="ptitle">Search</h1><div style="height:6px"></div>` + (A ? muralWays(popKind) + muralMoods() : slateWays() + slateMoods());
    }

    /* ---------------------------------------------------------------- Library */
    const FILTERS = [['all', 'All'], ['playlist', 'Playlists'], ['artist', 'Artists'], ['album', 'Albums'], ['podcast', 'Podcasts'], ['downloaded', 'Downloaded'], ['liked', 'Liked'], ['song', 'Songs']];
    const DOT = { liked: '#E0245E', downloaded: '#D9822B', top100: '#2F9E5B', cached: '#5867C9', uploaded: '#2F86D6' };
    const SORTS = { all: ['Date added', 'Name', 'Last updated'], playlist: ['Date added', 'Name', 'Song count', 'Last updated'], artist: ['Date added', 'Name', 'Song count', 'Play time'], album: ['Date added', 'Name', 'Artist', 'Year', 'Song count', 'Play time'], song: ['Date added', 'Name', 'Artist', 'Play time'] };
    const DOWNLOADED = new Set(['a2', 'g1', 'l3', 'n3']);
    function libItems() {
      const f = st.filter, mine = D.MINE;
      let items;
      if (f === 'all') items = mine.slice();
      else if (f === 'downloaded') items = mine.filter(x => DOWNLOADED.has(x.id || x.k));
      else if (f === 'liked' || f === 'song') items = D.catalog().filter(x => x.type === 'song').slice(0, f === 'liked' ? 24 : 40);
      else if (f === 'album') items = st.albums === 'liked' ? mine.filter(x => x.type === 'album') : D.catalog().filter(x => x.type === 'album').slice(0, 21);
      else if (f === 'podcast') items = (opts.shows || []).map(s => ({ type: 'show', id: s.id, k: s.k, t: s.n, by: s.by || 'Podcast', show: s.id }));
      else items = mine.filter(x => x.type === f);
      if (st.sort === 'Name') items.sort((a, b) => a.t.localeCompare(b.t));
      if (st.sort === 'Name' ? !st.asc : st.asc) items.reverse();
      return items;
    }
    function library() {
      const f = st.filter;
      const top = `<div class="lt"><h1>Library</h1><button class="ib" data-new aria-label="New playlist">${ic('add')}</button></div>` +
        `<div class="chips" role="tablist">${FILTERS.map(([k, t]) => `<button class="chip" role="tab" data-filter="${k}" aria-pressed="${k === f}">${t}</button>`).join('')}</div>`;
      let second = '';
      if (f === 'all') second = `<div class="chips">${D.AUTO.map(a => `<button class="chip" data-auto="${a.type}"><i style="background:${DOT[a.type] || '#7A7D86'}"></i>${a.t}</button>`).join('')}</div>`;
      else if (f === 'podcast') second = `<div class="chips">${['Episodes', 'Channels', 'Downloaded'].map(t => `<button class="chip" data-pchip="${t}" aria-pressed="${st.pchip === t}">${t}</button>`).join('')}</div>`;
      else if (f === 'album') second = `<div class="chips">${[['liked', 'Liked'], ['library', 'Library']].map(([k, t]) => `<button class="chip" data-albums="${k}" aria-pressed="${st.albums === k}">${t}</button>`).join('')}</div>`;
      const items = libItems(), rowsOnly = f === 'song' || f === 'liked';
      const sorts = SORTS[f] || SORTS.all;
      if (!sorts.includes(st.sort)) st.sort = 'Date added';
      const sort = `<div class="sort"><button class="sl" data-sort aria-haspopup="menu">${st.sort}</button><button class="ib" data-dir aria-label="${st.asc ? 'Ascending' : 'Descending'}">${ic(st.asc ? 'up' : 'down')}</button><span class="gap"></span>${rowsOnly ? '' : `<button class="ib" data-view aria-label="${st.grid ? 'List' : 'Grid'}" style="margin-right:-11px">${ic(st.grid ? 'list' : 'grid')}</button>`}</div>`;
      const grid = st.grid && !rowsOnly;
      if (f === 'podcast') {
        const auto = [['New episodes', 'mic', '#c58be6'], ['Episodes for later', 'save', '#6f9be8']].map(([t, i, c]) => `<div class="rr pauto"><button class="rm" data-auto="${t === 'New episodes' ? 'newep' : 'later'}"><i class="ptile" style="--k:${c}">${ic(i)}</i><div><b class="tx">${t}</b><span class="tx">Auto playlist</span></div></button><button class="ib dots" data-menu-t="${t}" aria-label="More for ${t}">${ic('dots')}</button><i class="chev">${ic('right')}</i></div>`).join('');
        const shows = items.map(it => `<div class="rr"><button class="rm" data-i="${put(it)}"><img src="${cov(it.k)}" alt="" loading="lazy"><div><b class="tx">${esc(it.t)}</b><span class="tx">${esc(it.by)}</span></div></button><i class="chev">${ic('right')}</i></div>`).join('');
        const list = `<div class="plist">${auto}<p class="psmall">Podcasts</p>${shows}</div>`;
        return top + second + (A ? list : `<div class="lsheet">${list}</div>`);
      }
      const body = items.length ? (grid ? `<div class="lgrid">${items.map(it => cell(it, it.type === 'artist' ? ' artc' : '')).join('')}</div>` : `<div class="list">${items.map(it => row(it, 0, it.type === 'artist' ? ' artc' : '')).join('')}</div>`) : `<p class="empty">${f === 'album' && st.albums === 'liked' ? 'No liked albums. Select Library to see albums from your library songs.' : 'Nothing here yet'}</p>`;
      return top + second + (A ? sort + body : `<div class="lsheet">${sort}${body}</div>`);
    }

    /* ---------------------------------------------------------------- drawing and wiring */
    function draw(popKind) {
      reg = [];
      const view = document.createElement('div');
      view.className = 'view';
      view.innerHTML = st.tab === 'lib' ? library() : explore(popKind);
      root.replaceChildren(view);
      if (st.tab === 'search' && !st.list) A ? wireWords() : wireWheel();
    }
    /* the band or panel changes in place, so its open animation runs (no redraw of the whole page) */
    function refreshWays(popKind) {
      const old = root.querySelector(A ? '.bands' : '.wscene');
      if (!old) return draw(popKind);
      const keepReg = reg.length;
      const tmp = document.createElement('div');
      tmp.innerHTML = A ? muralWays(popKind) : slateWays();
      const fresh = tmp.firstElementChild;
      if (A) { // keep the band elements so grid-template-rows animates
        [...fresh.children].forEach((b, i) => {
          const o = old.children[i];
          o.className = b.className; o.querySelector('.bh').setAttribute('aria-expanded', b.querySelector('.bh').getAttribute('aria-expanded'));
          o.querySelector('.bo').replaceWith(b.querySelector('.bo'));
        });
        requestAnimationFrame(() => {}); // layout settles next frame
      } else {
        old.style.height = fresh.style.height;
        [...fresh.children].forEach((p, i) => {
          const o = old.children[i];
          o.className = p.className; o.style.cssText = p.style.cssText;
          for (const a of ['role', 'tabindex', 'aria-label']) p.hasAttribute(a) ? o.setAttribute(a, p.getAttribute(a)) : o.removeAttribute(a);
          o.innerHTML = p.innerHTML;
        });
      }
      void keepReg;
    }

    /* Mural: the words and the card are two scrollers showing one choice (KeepMoodsInStep) */
    function wireWords() {
      const words = root.querySelector('.words'), cards = root.querySelector('.cards');
      if (!words || !cards) return;
      const wordAt = i => words.children[i].offsetLeft - 20, cardAt = i => cards.children[i].offsetLeft - 12;
      words.scrollLeft = wordAt(st.mood); cards.scrollLeft = cardAt(st.mood);
      let lead = null, t1 = 0, t2 = 0;
      const choose = i => {
        if (i === st.mood) return;
        st.mood = i;
        [...words.children].forEach((b, j) => { b.classList.toggle('on', j === i); b.setAttribute('aria-selected', j === i); });
      };
      const nearest = (box, at) => { let best = 0, d = 1e9; [...box.children].forEach((_, i) => { const x = Math.abs(at(i) - box.scrollLeft); if (x < d) { d = x; best = i; } }); return best; };
      // Like the app: the one being moved leads, and the other follows the moment the choice changes,
      // not after the leader stops. At rest they are put back in step, then either may lead again.
      let tr = 0;
      const follow = (who, other, otherAt, i) => {
        if (i !== st.mood) { choose(i); other.scrollTo({ left: otherAt(i), behavior: smooth() }); }
        clearTimeout(who === 'words' ? t1 : t2);
        const t = setTimeout(() => {
          if (Math.abs(other.scrollLeft - otherAt(st.mood)) > 2) other.scrollTo({ left: otherAt(st.mood), behavior: smooth() });
          clearTimeout(tr); tr = setTimeout(() => { lead = null; }, 400);
        }, 120);
        if (who === 'words') t1 = t; else t2 = t;
      };
      words.addEventListener('scroll', () => {
        if (lead === 'cards') return;
        lead = 'words'; clearTimeout(tr); follow('words', cards, cardAt, nearest(words, wordAt));
      }, { passive: true });
      cards.addEventListener('scroll', () => {
        if (lead === 'words') return;
        lead = 'cards'; clearTimeout(tr); follow('cards', words, wordAt, nearest(cards, cardAt));
      }, { passive: true });
      words.addEventListener('click', e => { const b = e.target.closest('[data-word]'); if (b) words.scrollTo({ left: wordAt(+b.dataset.word), behavior: smooth() }); });
    }
    /* Slate: the names wheel (Home's Your Mix wheel) and the stack beside it */
    const measure = document.createElement('canvas').getContext('2d');
    const fit = name => { for (let sp = 33; sp > 18; sp -= 2) { measure.font = `500 ${sp}px I, system-ui`; if (measure.measureText(name).width * (1 - .045 * 0) <= 166 && sp * 1.2 <= 46) return sp; } return 18; };
    function wireWheel() {
      const wheel = root.querySelector('.wheel'), stacks = root.querySelector('.stacks');
      if (!wheel || !stacks) return;
      [...wheel.children].forEach(b => { b.style.fontSize = fit(b.textContent) + 'px'; });
      const paint = () => [...wheel.children].forEach((b, i) => {
        const d = Math.min(2.2, Math.abs(i - wheel.scrollTop / 46));
        b.style.transform = `scale(${1 - .17 * d})`; b.style.opacity = Math.max(.4, 1 - .28 * d);
        b.setAttribute('aria-selected', i === st.mood);
      });
      wheel.scrollTop = st.mood * 46; stacks.scrollLeft = st.mood * 212; paint();
      let lead = null, t1 = 0, t2 = 0, tl = 0;
      const fade = () => [...stacks.children].forEach((s, i) => { s.style.opacity = Math.max(0, Math.min(1, 1 - 2.5 * Math.max(0, (stacks.scrollLeft - i * 212) / 212))); });
      wheel.addEventListener('scroll', () => {
        paint();
        if (lead === 'stacks') return;
        lead = 'wheel';
        const i = Math.max(0, Math.min(D.MOODS.length - 1, Math.round(wheel.scrollTop / 46)));
        // follow at once, like the app; at rest put the stack back in step
        if (i !== st.mood) { st.mood = i; stacks.scrollTo({ left: i * 212, behavior: smooth() }); }
        clearTimeout(t1); t1 = setTimeout(() => { if (Math.abs(stacks.scrollLeft - st.mood * 212) > 2) stacks.scrollTo({ left: st.mood * 212, behavior: smooth() }); clearTimeout(tl); tl = setTimeout(() => { lead = null; }, 450); }, 120);
      }, { passive: true });
      stacks.addEventListener('scroll', () => {
        fade();
        if (lead === 'wheel') return;
        lead = 'stacks';
        const j = Math.max(0, Math.min(D.MOODS.length - 1, Math.round(stacks.scrollLeft / 212)));
        if (j !== st.mood) { st.mood = j; wheel.scrollTo({ top: j * 46, behavior: smooth() }); }
        clearTimeout(t2); t2 = setTimeout(() => { if (Math.abs(wheel.scrollTop - st.mood * 46) > 2) wheel.scrollTo({ top: st.mood * 46, behavior: smooth() }); clearTimeout(tl); tl = setTimeout(() => { lead = null; }, 450); }, 120);
      }, { passive: true });
      wheel.addEventListener('click', e => { const b = e.target.closest('[data-wheel]'); if (b) wheel.scrollTo({ top: +b.dataset.wheel * 46, behavior: smooth() }); });
      /* a mouse drags the wheel as a finger would */
      let y = null, s0 = 0, mv = 0;
      wheel.addEventListener('pointerdown', e => { if (e.pointerType === 'mouse') { y = e.clientY; s0 = wheel.scrollTop; mv = 0; } });
      addEventListener('pointermove', e => { if (y === null) return; mv = e.clientY - y; if (Math.abs(mv) > 3) { wheel.style.scrollSnapType = 'none'; wheel.scrollTop = s0 - mv; } });
      addEventListener('pointerup', () => { if (y === null) return; y = null; if (Math.abs(mv) > 3) { wheel.scrollTo({ top: Math.round(wheel.scrollTop / 46) * 46, behavior: smooth() }); setTimeout(() => { wheel.style.scrollSnapType = ''; }, 350); } });
      wheel.addEventListener('click', e => { if (Math.abs(mv) > 3) { e.stopPropagation(); mv = 0; } }, true);
    }

    function openList(key) { st.ex = root.scrollTop; st.list = key; draw(); root.scrollTop = 0; }
    function shutList() { st.list = null; draw(); root.scrollTop = st.ex; }

    // Redraw after a chip tap like the app: the chip row keeps its sideways place,
    // the picked chip is brought fully into view, and the list starts at the top.
    // Only the row and the page scroll; nothing outside the phone screen moves.
    function chipSwap(rowSel, redraw, chipSel) {
      const r0 = root.querySelector(rowSel), x = r0 ? r0.scrollLeft : 0;
      redraw(); root.scrollTop = 0;
      const row = root.querySelector(rowSel), c = row && row.querySelector(chipSel);
      if (!row) return;
      row.scrollLeft = x;
      if (c) {
        const pad = 16, l = c.getBoundingClientRect().left - row.getBoundingClientRect().left + row.scrollLeft, rgt = l + c.offsetWidth;
        if (l - pad < row.scrollLeft) row.scrollLeft = Math.max(0, l - pad);
        else if (rgt + pad > row.scrollLeft + row.clientWidth) row.scrollLeft = rgt + pad - row.clientWidth;
      }
    }
    root.addEventListener('click', e => {
      const t = e.target;
      const pb = t.closest('[data-play]');
      if (pb) { e.stopPropagation(); const it = reg[+pb.dataset.play]; const img = pb.closest('.lcard,.stk,.slead,.tcard')?.querySelector('img'); return opts.play && opts.play(it, img); }
      const rf = t.closest('[data-rf]');
      if (rf) { if (st.rf !== rf.dataset.rf) { st.rf = rf.dataset.rf; chipSwap('.rchips', () => draw(), `.rchip[data-rf="${st.rf}"]`); } return; }
      const mn = t.closest('[data-menu]');
      if (mn) return menu(reg[+mn.dataset.menu]);
      const sv = t.closest('[data-saved]');
      if (sv) { const on = sv.classList.toggle('on'); return toast(on ? `Saved ${sv.dataset.saved} to your library` : `Removed ${sv.dataset.saved} from your library`); }
      const ri = t.closest('.rm[data-i],.rc[data-i],.tm[data-i]');
      if (ri) return openItem(reg[+ri.dataset.i], ri.querySelector('img'));
      const way = t.closest('[data-way]');
      if (way) { st.open = st.open === way.dataset.way ? null : way.dataset.way; return refreshWays(); }
      if (t.closest('[data-close]')) { st.open = null; return refreshWays(); }
      const wp = t.closest('[data-wp]');
      if (wp && !wp.classList.contains('open') && !t.closest('[data-i],[data-more],[data-list]')) { st.open = wp.dataset.wp; return refreshWays(); }
      const more = t.closest('[data-more]');
      if (more) { const k = more.dataset.more; st.swaps[k] = (st.swaps[k] || 0) + 1; return swapThree(k); }
      const ls = t.closest('[data-list]');
      if (ls) return openList(ls.dataset.list);
      if (t.closest('[data-shut]')) return shutList();
      const f = t.closest('[data-filter]');
      if (f) { if (st.filter !== f.dataset.filter) { st.filter = f.dataset.filter; chipSwap('.chips', () => draw(), `.chip[data-filter="${st.filter}"]`); paintRow(); } return; }
      const pc = t.closest('[data-pchip]');
      if (pc) { st.pchip = st.pchip === pc.dataset.pchip ? null : pc.dataset.pchip; return draw(); }
      const mt = t.closest('[data-menu-t]');
      if (mt) return toast(`${mt.dataset.menuT}: Play, Shuffle, Add to queue`);
      const al = t.closest('[data-albums]');
      if (al) { st.albums = al.dataset.albums; return draw(); }
      if (t.closest('[data-dir]')) { st.asc = !st.asc; return draw(); }
      if (t.closest('[data-view]')) { st.grid = !st.grid; return draw(); }
      const so = t.closest('[data-sort]');
      if (so) return sortMenu(so);
      const au = t.closest('[data-auto]');
      if (au) { const a = D.AUTO.find(x => x.type === au.dataset.auto) || { type: au.dataset.auto, t: au.dataset.auto === 'newep' ? 'New episodes' : 'Episodes for later' }; return opts.open && opts.open({ type: 'auto', id: a.type, t: a.t, k: autoCover(a.type) }); }
      if (t.closest('[data-new]')) return toast('In the app this makes a new playlist or brings one in');
      const it = t.closest('[data-i]');
      if (it) return opts.open && opts.open(reg[+it.dataset.i]);
    });
    root.addEventListener('keydown', e => {
      if ((e.key === 'Enter' || e.key === ' ') && e.target.matches('[role=button]')) { e.preventDefault(); e.target.click(); }
    });
    const autoCover = t => ({ liked: 'a1', downloaded: 'g1', top100: 'a6', cached: 'g12', uploaded: 'n10', newep: 'g3', later: 'g6' })[t] || 'a1';

    /* Three more: only the three covers change, popping (Mural) or turning (Slate) in one after the other */
    function swapThree(kind) {
      const w = D.WAYS.find(x => x.kind === kind), box = root.querySelector(A ? `.band .bh[data-way="${kind}"]` : `[data-wp="${kind}"]`)?.closest(A ? '.band' : '.wp');
      const old = box && box.querySelector('.three');
      if (!old) return;
      const tmp = document.createElement('div');
      tmp.innerHTML = three(threeOf(w.items, st.swaps[kind], A), true);
      [...tmp.firstElementChild.children].forEach((c, i) => { c.style.animationDelay = i * 70 + 'ms'; });
      old.replaceWith(tmp.firstElementChild);
    }
    function sortMenu(anchor) {
      const old = root.querySelector('.smenu');
      if (old) { old.remove(); return; }
      const m = document.createElement('div');
      m.className = 'smenu'; m.setAttribute('role', 'menu');
      m.innerHTML = (SORTS[st.filter] || SORTS.all).map(s => `<button role="menuitemradio" aria-checked="${s === st.sort}" data-so="${s}">${s}</button>`).join('');
      const r = anchor.getBoundingClientRect(), rr = root.getBoundingClientRect();
      m.style.top = (r.bottom - rr.top + root.scrollTop) + 'px'; m.style.left = (r.left - rr.left) + 'px';
      root.firstElementChild.append(m);
      m.addEventListener('click', e => { const b = e.target.closest('[data-so]'); if (b) { st.sort = b.dataset.so; st.asc = st.sort === 'Name'; draw(); } e.stopPropagation(); });
      setTimeout(() => addEventListener('pointerdown', function off(e) { if (!m.contains(e.target)) { m.remove(); removeEventListener('pointerdown', off, true); } }, true));
    }

    return {
      show(tab) {
        if (st.tab !== tab) { if (st.tab === 'search') st.ex = root.scrollTop; else if (st.tab === 'lib') st.lib = root.scrollTop; }
        st.tab = tab; draw(); root.classList.add('on');
        root.scrollTop = tab === 'lib' ? st.lib : (st.list || st.sq ? 0 : st.ex);
        paintRow();
      },
      hide() { if (sk) closeTyping(false); if (st.tab === 'search' && st.sq === null) st.ex = root.scrollTop; else if (st.tab === 'lib') st.lib = root.scrollTop; st.tab = null; root.classList.remove('on'); paintRow(); },
      /* a second tap on the Search tab goes back to Explore (the app's rule); otherwise the page goes back to its top */
      again() {
        if (st.tab === 'search' && (st.sq !== null || sk)) { if (sk) closeTyping(false); st.sq = null; draw(); root.scrollTop = 0; st.ex = 0; return paintRow(); }
        if (st.tab === 'search' && st.list) return shutList();
        root.scrollTo({ top: 0, behavior: smooth() });
      },
      /* Back inside the tab; false when there is nothing to go back from */
      back() {
        const sm = root.querySelector('.smenu'); if (sm) { sm.remove(); return true; }
        if (sk) { closeTyping(true); return true; }
        if (st.tab === 'search' && st.sq !== null) { st.sq = null; draw(); root.scrollTop = st.ex; paintRow(); return true; }
        if (st.tab === 'search' && st.list) { shutList(); return true; }
        if (st.tab === 'lib' && st.filter !== 'all') { st.filter = 'all'; draw(); paintRow(); return true; }
        return false;
      },
      type() { openTyping(); },
      refresh() { paintRow(); },
      get typing() { return !!sk; },
      get tab() { return st.tab; },
    };
  }
  window.AnderPages = { make, page, icon: ic };
})();
