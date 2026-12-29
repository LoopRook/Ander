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
    download: 'M5 20h14v-2H5v2zM19 9h-4V3H9v6H5l7 7 7-7z',
    edit: 'M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z',
    stats: 'M3.5 18.49l6-6.01 4 4L22 6.92l-1.41-1.41-7.09 7.97-4-4L2 16.99z',
    group: 'M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z',
    gear: 'M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.49.49 0 0 0-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54a.48.48 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96a.49.49 0 0 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z',
    link: 'M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1s-1.39 3.1-3.1 3.1h-4V17h4c2.76 0 5-2.24 5-5s-2.24-5-5-5z',
    logout: 'M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z',
    share: 'M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92s2.92-1.31 2.92-2.92-1.31-2.92-2.92-2.92z',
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

  /* ---------------------------------------------------------------- opened pages, as in Ander 1.1.0 (T155, design language "Opened pages"):
     back and at most three buttons, one lead (Mural: a picture card with the title on it; Slate: a paper panel with the picture in its
     corner and the red play square on its edge), then rows (on the page in Mural, on one sheet in Slate). Albums, playlists and Liked
     have no title above the lead, because the lead names them. Playlists and the automatic lists search from a row in the bottom bar. */
  const J = o => esc(JSON.stringify(o));
  const prow = (k, t, a, len, n, rank) => `<button class="prw" data-ps="${esc(k + '|' + t + '|' + a)}">${rank ? `<span class="pn2">${rank}</span>` : ''}${n ? `<span class="pn2">${n}</span>` : `<img src="${cov(k)}" alt="" loading="lazy">`}<div><b class="tx">${esc(t)}</b><span class="tx">${esc(a)}${len ? ' \u2022 ' + len : ''}</span></div><i class="pdots" aria-hidden="true">${ic('dots')}</i></button>`;
  const keysFor = id => { const all = Object.keys(D.C), s = [...String(id)].reduce((a, c) => a * 31 + c.charCodeAt(0), 7) >>> 0; return Array.from({ length: 14 }, (_, i) => all[(s + i * 7) % all.length]); };
  const mins = n => `${Math.round(n * 3.4)} minutes`;
  /* Statistics by period: invented, and consistent with each other */
  const STATS = { week: { name: '1 week', when: 'Last 7 days', time: '5h 0m', plays: 288, songs: 144, top: 15 }, month: { name: '1 month', when: 'Last 30 days', time: '21h 40m', plays: '1,214', songs: 502, top: 61 },
    three: { name: '3 months', when: 'Last 3 months', time: '62h 15m', plays: '3,507', songs: '1,130', top: 170 }, six: { name: '6 months', when: 'Last 6 months', time: '118h 5m', plays: '6,688', songs: '1,904', top: 311 } };
  const AUTO_NAME = { liked: 'Liked songs', downloaded: 'Downloaded', top100: 'My top 100', cached: 'Cached', uploaded: 'Uploaded', newep: 'New episodes', later: 'Episodes for later' };
  /* a title on a picture shrinks for long names; the lead is taller when the page is about one thing */
  const leadSize = t => t.length <= 12 ? '' : t.length <= 18 ? ' ls1' : ' ls2';
  function page(it, look) {
    const A = look === 'a';
    const ib = (k, label, attr = '') => `<button class="ib" ${attr} aria-label="${label}">${ic(k)}</button>`;
    const top = right => `<div class="pbar">${ib('back', 'Back', 'data-back')}<span class="gap"></span>${right || ''}</div>`;
    /* the lead: one item, with its picture, title, one true line and Play */
    const lead = (k, title, who, facts, h, round) => A
      ? `<div class="plead" style="height:${h}px"><img class="pcov${round ? ' art' : ''}" src="${cov(k)}" alt=""><i></i><div class="plt"><b class="pt${leadSize(title)}">${esc(title)}</b>${who ? `<span class="pwho">${who}</span>` : ''}${facts ? `<span class="pfx">${facts}</span>` : ''}</div><button class="pplay" data-pl aria-label="Play ${esc(title)}">${ic('play')}</button></div>`
      : `<div class="slead pn" style="height:${h}px"><div class="slt"><b class="pt${leadSize(title)}">${esc(title)}</b>${who ? `<span class="pwho">${who}</span>` : ''}${facts ? `<span class="pfx">${facts}</span>` : ''}</div><img class="pcov" src="${cov(k)}" alt=""><button class="pplay" data-pl aria-label="Play ${esc(title)}">${ic('play')}</button></div>`;
    const icons = (list) => `<div class="picons">${list.map(([k, label, a]) => ib(k, label, a)).join('')}<span class="gap"></span>${ib('dots', 'More', 'data-tog')}</div>`;
    const sheet = rows => A ? `<div class="prows">${rows}</div>` : `<div class="psheet pn">${rows}</div>`;
    const h2 = t => `<h2 class="ph2">${t}</h2>`;
    let h = '', search = '';
    if (it.type === 'artist' || it.type === 'profile') {
      const art = it.type === 'artist', k = it.k, fans = keysFor(k).filter(x => x !== k).slice(0, 3);
      const facts = art ? `${esc(it.subs || '12K subscribers')}, ${D.plays(k).replace(' plays', '')} monthly audience` : 'Profile';
      h = top(ib('dots', 'More', 'data-tog')) + lead(k, it.t, '', facts, A ? 300 : 236, true);
      if (art) {
        const latest = D.album(k, 2026, 'Single');
        h += `<div class="ppills"><button class="ppill" data-sub><span>Subscribe</span></button><button class="ppill" data-shuf>Shuffle</button><button class="ppill" data-pl>Radio</button></div>` +
          h2('Latest release') + sheet(`<div class="plat"><button class="prw" data-item="${J(latest)}"><img src="${cov(k)}" alt=""><div><b class="tx">${esc(D.titleOf(k))}</b><span class="tx">2026</span></div></button><button class="pplay sm" data-pl aria-label="Play ${esc(D.titleOf(k))}">${ic('play')}</button><i class="pdots" aria-hidden="true">${ic('dots')}</i></div>`) +
          h2('Top tracks') + sheet(D.songsOf(k, 5).map((t, i) => prow(k, t, D.titleOf(k), D.plays(k, i))).join('')) +
          h2('Albums') + `<div class="pthree">${[D.album(k, 2024), D.album(fans[0], 2022, 'EP'), D.album(fans[1], 2020)].map(a => `<button class="p3" data-item="${J({ ...a, a: it.t })}"><img src="${cov(a.k)}" alt="" loading="lazy"><b class="tx">${esc(a.t)}</b><span class="tx">${a.kind || 'Album'} \u2022 ${a.year}</span></button>`).join('')}</div>` +
          h2('Fans might also like') + `<div class="pthree">${fans.map((x, i) => `<button class="p3 pa f${i}" data-artist="${x}"><img src="${cov(x)}" alt="" loading="lazy"><b class="tx">${esc(D.artistOf(x))}</b><span class="tx">Artist</span></button>`).join('')}</div>`;
      } else {
        h += h2('Playlists') + sheet((it.lists || []).map(p => `<button class="prw" data-item="${J(p)}"><img src="${cov(p.k)}" alt=""><div><b class="tx">${esc(p.t)}</b><span class="tx">Playlist \u2022 ${p.n} songs</span></div></button>`).join('') || '<p class="empty">No public playlists yet</p>');
      }
    } else if (it.type === 'history') {
      const ks = keysFor('history'), most = D.artistOf(ks[0]);
      const ago = i => i < 4 ? `${i + 2}h ago` : i < 7 ? `${i + 4}h ago` : 'Yesterday';
      search = 'History';
      h = top(ib('dots', 'More', 'data-tog')) + `<h1 class="ptitle">History</h1>` +
        lead(ks[0], 'Today', '', `${ks.length + 5} songs, mostly ${esc(most)}`, A ? 236 : 210) +
        `<div class="psort"><span>Date listened${ic('down')}</span></div>` +
        sheet(ks.slice(0, 8).map((k, i) => prow(k, D.songsOf(k, 3)[i % 3], D.artistOf(k), ago(i))).join('')) +
        h2('This week') + sheet(ks.slice(6, 12).map((k, i) => prow(k, D.songsOf(k, 3)[(i + 1) % 3], D.artistOf(k), ['Monday', 'Monday', 'Sunday', 'Saturday', 'Saturday', 'Friday'][i])).join(''));
    } else if (it.type === 'stats') {
      const ks = keysFor('stats'), top1 = ks[0], P = STATS[it.range || 'week'];
      const chips = Object.entries(STATS).map(([k, v]) => `<button class="chip" data-srange="${k}" aria-pressed="${k === (it.range || 'week')}">${v.name}</button>`).join('');
      h = top(`${ib('share', 'Share', 'data-tog')}<button class="pyear" data-tog>Your year</button>`) + `<h1 class="ptitle">Statistics</h1>` +
        `<div class="chips">${chips}</div><div class="psort"><span>${P.when}</span></div>` +
        (A ? `<div class="pbig"><b${P.time.length > 6 ? ' class="lg"' : ''}>${P.time}</b><button class="pplay sm" data-shuf aria-label="Shuffle your top songs">${ic('shuffle')}</button></div><p class="pbigl">${P.plays} plays of ${P.songs} songs</p>` +
             lead(top1, D.artistOf(top1), '', `Your most played artist, ${P.top} plays`, 240, true)
           : `<div class="sstats"><div class="pn sbig"><b${P.time.length > 6 ? ' class="lg"' : ''}>${P.time}</b><span>of listening</span><button class="pplay" data-shuf aria-label="Shuffle your top songs">${ic('shuffle')}</button></div>` +
             `<div class="pn ssm"><b>${P.plays}</b><span>plays of ${P.songs} songs</span></div><div class="pn pdk sart"><b>${esc(D.artistOf(top1))}</b><span>Most played artist, ${P.top} plays</span><img class="pcov" src="${cov(top1)}" alt=""></div></div>`) +
        h2('Top songs') + sheet(ks.slice(0, 6).map((k, i) => prow(k, D.songsOf(k, 3)[i % 3], D.artistOf(k), `${Math.max(2, P.top - i * 2)} plays`, 0, i + 1)).join(''));
    } else if (it.type === 'album') {
      const n = 8, songs = D.songsOf(it.k, n);
      h = top() + lead(it.k, it.t, `<button class="pby" data-artist="${it.k}">${esc(it.a)}</button>`, `${it.year || 2026} \u2022 ${n} songs \u2022 ${mins(n)}`, A ? 284 : 236) +
        icons([['shuffle', 'Shuffle', 'data-shuf'], ['heart', 'Like', 'data-tog'], ['download', 'Download', 'data-tog'], ['save', 'Add to queue', 'data-tog']]) +
        sheet(songs.map((t, i) => prow(it.k, t, it.a, D.lengthOf(it.k, i), i + 1)).join(''));
    } else {
      const auto = it.type === 'auto', name = auto ? (AUTO_NAME[it.id] || it.t) : it.t;
      const n = auto ? 12 : Math.min(14, it.n || 12), keys = keysFor(it.id || it.k), by = it.by || 'You';
      const facts = auto ? `${n} songs \u2022 ${mins(n)}` : `${D.plays(it.id || it.k).replace(' plays', '')} views \u2022 ${n} songs \u2022 ${mins(n)}`;
      search = name;
      h = top(auto && it.id === 'liked' ? ib('edit', 'Edit', 'data-tog') : '') + lead(it.k, name, auto ? '' : esc(by), facts, A ? 252 : 220) +
        icons([['shuffle', 'Shuffle', 'data-shuf'], ['download', 'Download', 'data-tog']]) +
        (auto ? '' : `<p class="pkind">Playlist \u2022 ${esc(by)}</p>`) +
        `<div class="psort"><span>${auto ? `Date added${ic('down')}` : 'Playlist order'}</span><span class="gap"></span><span class="preo">Reorder</span></div>` +
        sheet((by === 'You' && !auto ? `<div class="padd">${ic('add')}<span>Add a song</span></div>` : '') + keys.slice(0, n).map((k, i) => prow(k, D.songsOf(k, 3)[i % 3], D.artistOf(k), D.lengthOf(k, i))).join(''));
    }
    return `<div class="ap ap-${look} apg"${search ? ` data-psearch="${esc(search)}" data-plabel="${esc(it.type === 'history' ? 'Search history' : 'Search in ' + search)}"` : ''}>${h}</div>`;
  }
  /* Statistics: a period button redraws the page in place and keeps what the phone wired to its play buttons */
  document.addEventListener('click', e => {
    const b = e.target.closest('.apg [data-srange]'); if (!b) return;
    const pgEl = b.closest('.apg'), look = pgEl.classList.contains('ap-a') ? 'a' : 'b', y = pgEl.parentNode.scrollTop;
    const tmp = document.createElement('div'); tmp.innerHTML = page({ type: 'stats', range: b.dataset.srange }, look);
    const fresh = tmp.firstElementChild, oldB = [...pgEl.querySelectorAll('[data-shuf],[data-pl]')], newB = [...fresh.querySelectorAll('[data-shuf],[data-pl]')];
    newB.forEach((n, i) => { if (oldB[i]) n.onclick = oldB[i].onclick; });
    pgEl.replaceChildren(...fresh.childNodes); pgEl.parentNode.scrollTop = y;
    const now = pgEl.querySelector(`[data-srange="${b.dataset.srange}"]`); now && now.focus({ preventScroll: true });
  });
  /* buttons on an opened page that only show their state here */
  document.addEventListener('click', e => { const b = e.target.closest('.apg [data-tog]'); if (b) { const on = b.classList.toggle('on'); b.setAttribute('aria-pressed', on); } });

  function make(root, opts) {
    const look = opts.look, A = look === 'a';
    root.classList.add('ap', 'ap-' + look);
    let reg = [];
    const put = it => { reg.push(it); return reg.length - 1; };
    const st = {
      tab: null,
      open: null, swaps: {}, mood: 0, list: null, ex: 0, // explore
      filter: 'all', albums: 'liked', grid: true, sort: 'Date added', asc: false, lib: 0, // library
      sq: null, rf: 'all', typing: false, hist: D.RECENT.slice(), tmode: 'all', pchip: null, opened: [], // search
    };
    { /* what the box shows as opened lately the first time: invented albums, artists and playlists */
      const cat = D.catalog(), nth = (t, i) => cat.filter(x => x.type === t)[i];
      st.opened = [nth('album', 0), nth('artist', 2), nth('playlist', 0), nth('artist', 5), nth('album', 3), nth('playlist', 2)].filter(Boolean);
    }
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
    /* Search as in Ander 1.1.0 (T155, SearchPage): once the box is open, what you opened and searched for lately; while you
       type, what you may mean; the results with the best one leading. Built from the opened pages' pieces: on the page in
       Mural, on one sheet in Slate; albums, artists, playlists and podcasts stand as three covers, the rest as rows. */
    const isCover = it => it.type === 'album' || it.type === 'artist' || it.type === 'playlist' || it.type === 'show';
    const wrapS = h => `<div class="apg ap-${look} psr">${h}</div>`;
    const onSheet = h => A ? `<div class="prows">${h}</div>` : `<div class="psheet pn">${h}</div>`;
    const sHead = (t, first) => `<h2 class="ph2${first ? ' first' : ''}">${esc(t)}</h2>`;
    const sLink = (t, attr, arrow = true) => `<button class="plink" ${attr}>${esc(t)}${arrow ? ic('right') : ''}</button>`;
    const sRow = (it, dots = true) => `<div class="plat"><button class="prw" data-i="${put(it)}">${pic(it)}<div><b class="tx">${esc(it.t)}</b><span class="tx">${esc(subOf(it))}</span></div></button>${dots ? `<button class="ib pdots" data-menu="${reg.length - 1}" aria-label="More for ${esc(it.t)}">${ic('dots')}</button>` : ''}</div>`;
    const sThree = items => chunk(items, 3).map(r => `<div class="pthree">${r.map(it => `<button class="p3${it.type === 'artist' ? ' pa f' + (shapeOf(it.k) % 3) : ''}" data-i="${put(it)}"><img src="${cov(it.k)}" alt="" loading="lazy"><b class="tx">${esc(it.t)}</b>${line(it) ? `<span class="tx">${esc(line(it))}</span>` : ''}</button>`).join('')}</div>`).join('');
    const sWords = (icon, w) => `<div class="pwd"><button class="pwm" data-sq="${esc(w)}">${ic(icon)}<span class="tx">${esc(w)}</span></button><button class="ib pins" data-fill="${esc(w)}" aria-label="Use search text: ${esc(w)}">${ic('fill')}</button></div>`;
    const sLead = (it, label) => {
      const t = esc(it.t), fx = esc(`${KIND[it.type]}${B}${it.type === 'artist' ? it.subs : line(it)}`), pi = put(it);
      const play = `<button class="pplay" data-play="${pi}" aria-label="${label} ${t}">${ic(label === 'Shuffle' ? 'shuffle' : 'play')}</button>`;
      return A ? `<div class="plead sl" data-i="${pi}" role="button" tabindex="0" aria-label="${t}" style="height:230px"><img class="pcov" src="${cov(it.k)}" alt=""><i></i><div class="plt"><b class="pt${leadSize(it.t)}">${t}</b><span class="pfx">${fx}</span></div>${play}</div>`
        : `<div class="slead pn sl" data-i="${pi}" role="button" tabindex="0" aria-label="${t}" style="height:210px"><div class="slt"><b class="pt${leadSize(it.t)}">${t}</b><span class="pfx">${fx}</span></div><img class="pcov" src="${cov(it.k)}" alt="">${play}</div>`;
    };
    function resultsPage() {
      const r = results(), f = st.rf;
      const chips = `<div class="chips pschips" role="tablist" aria-label="Show only">${RF.map(([k, t]) => `<button class="chip" role="tab" data-rf="${k}" aria-selected="${k === f}" aria-pressed="${k === f}">${t}</button>`).join('')}</div>`;
      if (f !== 'all') {
        const L = r[f].items;
        return wrapS(chips + (L.length ? onSheet(L.every(isCover) ? sThree(L) : L.map(x => sRow(x)).join('')) : '<p class="empty">No results found</p>'));
      }
      const top = r.top, tr = r.tracks.items.filter(x => x !== top);
      const extra = top.type === 'artist' ? `<button class="ppill" data-play="${put(top)}">Mix</button>`
        : top.type === 'song' || top.type === 'show' ? `<button class="ppill" data-saved="${esc(top.t)}">Save</button>` : '';
      const part = (k, t, n) => {
        const L = (k === 'tracks' ? tr.slice(2) : r[k].items.filter(x => x !== top)).slice(0, n); if (!L.length) return '';
        return sHead(t) + onSheet((L.every(isCover) ? sThree(L) : L.map(x => sRow(x)).join('')) + (r[k].items.length > n ? sLink(`More ${t}`, `data-rf="${k}"`) : ''));
      };
      return wrapS(chips + sLead(top, top.type === 'artist' ? 'Shuffle' : 'Play') + (extra ? `<div class="ppills sx">${extra}</div>` : '') +
        (tr.length ? onSheet(tr.slice(0, 2).map(x => sRow(x)).join('')) : '') +
        part('tracks', 'Tracks', 4) + part('videos', 'Videos', 3) + part('albums', 'Albums', 3) + part('artists', 'Artists', 3) + part('community', 'Community playlists', 3) +
        part('featured', 'Featured playlists', 3) + part('podcasts', 'Podcasts', 3) + part('episodes', 'Episodes', 3) + part('profiles', 'Profiles', 3));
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
    /* the open playlist or automatic list that searches from the bar (data-psearch), or null */
    function openPageEl() { const ph = opts.phone || document; const p = opts.pageOpen && opts.pageOpen() && ph.querySelector('#pg .pgs > .apg[data-psearch]'); return p || null; }
    function openPageName() { const p = openPageEl(); return p ? p.dataset.psearch : null; }
    function openPageLabel() { const p = openPageEl(); return p ? p.dataset.plabel || 'Search in ' + p.dataset.psearch : ''; }
    function libMatches(q) {
      const n = q.trim().toLowerCase(); if (!n) return [];
      const pool = [...D.MINE, ...D.catalog().filter(x => x.type === 'song').slice(0, 60)];
      return pool.filter(x => (x.t + ' ' + (x.a || '') + ' ' + (x.by || '')).toLowerCase().includes(n)).slice(0, 30);
    }
    function typingList(q) {
      if (st.tmode === 'page') {
        const p = openPageEl(), n = q.trim().toLowerCase();
        const rows = p ? [...p.querySelectorAll('.prw[data-ps]')] : [];
        const m = n ? rows.filter(r => r.textContent.toLowerCase().includes(n)) : rows;
        return m.length ? `<div class="apg ap-${look} pmatch">${m.map(r => r.outerHTML).join('')}</div>` : `<p class="empty">No songs here match \u201c${esc(q.trim())}\u201d</p>`;
      }
      if (st.tmode === 'lib') {
        if (!q.trim()) return `<p class="empty">Search your songs, albums, artists and playlists</p>`;
        const m = libMatches(q);
        return m.length ? `<h2 class="sh">In your library</h2><div class="rlist">${m.map(it => rrow(it)).join('')}</div>` : `<p class="empty">Nothing in your library matches \u201c${esc(q.trim())}\u201d</p>`;
      }
      if (!q.trim()) {  /* SearchIdlePage: up to nine covers opened lately, then the recent searches; holding one removes it */
        let h = '';
        if (st.opened.length) h += sHead('Opened lately', true) + onSheet(sThree(st.opened.slice(0, 9)) + sLink('Clear', 'data-oclear', false));
        if (st.hist.length) h += sHead('Recent searches', !st.opened.length) + onSheet(st.hist.map(w => sWords('hist', w)).join('') + sLink('Clear', 'data-hclear', false));
        return h ? wrapS(h) : '<p class="empty">Start typing to search YouTube Music</p>';
      }
      /* SearchTypingPage: what you may mean, then a few things it may be (no dots; holding one opens its menu) */
      const sug = D.suggest(q), r = D.search(q, opts.shows || []);
      const rec = [r.top, ...r.tracks.items.slice(0, 2)].filter((x, i, a) => a.indexOf(x) === i);
      return wrapS((sug.length ? sHead('Suggestions', true) + onSheet(sug.map(w => sWords('search', w)).join('')) : '') +
        (rec.length ? sHead('Maybe one of these', !sug.length) + onSheet(rec.map(x => sRow(x, false)).join('')) : ''));
    }
    function openTyping(mode = 'all') {
      if (sk) return;
      st.typing = true; layout = 'abc'; caps = false; st.tmode = mode;
      sk = document.createElement('div');
      sk.className = `ap ap-${look} sk on`;
      sk.setAttribute('role', 'dialog'); sk.setAttribute('aria-label', 'Search');
      sk.innerHTML = `<div class="skp"></div><div class="skf"><button class="ib" data-skback aria-label="Back">${ic('back')}</button><input type="search" inputmode="none" enterkeyhint="search" autocomplete="off" spellcheck="false" placeholder="${mode === 'page' ? esc(openPageLabel()) : mode === 'lib' ? 'Search your library' : 'Songs, artists, podcasts'}" aria-label="${mode === 'page' ? esc(openPageLabel()) : mode === 'lib' ? 'Search your library' : 'Search'}"><button class="ib" data-skclear aria-label="Clear">${ic('close')}</button></div><div class="kbd" aria-hidden="true">${keyboard()}</div>`;
      (opts.phone || root.parentNode).append(sk);
      const inp = sk.querySelector('input');
      inp.value = mode === 'lib' || mode === 'page' ? '' : (st.sq || '');
      const list = () => { const v = inp.value; reg = reg.slice(0, keepReg()); sk.querySelector('.skp').innerHTML = typingList(v); sk.querySelector('[data-skclear]').hidden = !v; };
      inp.addEventListener('input', list);
      inp.addEventListener('keydown', e => {
        if (e.key === 'Enter') { e.preventDefault(); if (st.tmode === 'lib' || st.tmode === 'page') inp.blur(); else commit(inp.value); }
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
        if (t.closest('[data-go]')) return st.tmode === 'lib' || st.tmode === 'page' ? undefined : commit(inp.value);
        if (t.closest('[data-skback]')) return closeTyping(true);
        if (t.closest('[data-skclear]')) { inp.value = ''; inp.focus(); return list(); }
        const fl = t.closest('[data-fill]');
        if (fl) { inp.value = fl.dataset.fill + ' '; inp.focus(); inp.setSelectionRange(inp.value.length, inp.value.length); return list(); }
        if (t.closest('[data-oclear]')) { st.opened = []; return list(); }
        if (t.closest('[data-hclear]')) { st.hist = []; return list(); }
        const fg = t.closest('[data-forget]');
        if (fg) { st.hist = st.hist.filter(h => h !== fg.dataset.forget); return list(); }
        const sq = t.closest('[data-sq]');
        if (sq) return commit(sq.dataset.sq);
        const m = t.closest('[data-menu]');
        if (m) return menu(reg[+m.dataset.menu]);
        const it = t.closest('[data-i]');
        if (it) { const x = reg[+it.dataset.i]; if (st.tmode === 'lib' || !inp.value.trim()) closeTyping(false); else commit(inp.value, true); return openItem(x, it.querySelector('img')); }
      });
      sk.addEventListener('contextmenu', e => {  // holding a recent search removes it; holding a row opens its menu
        const w = !inp.value.trim() && e.target.closest('.pwd [data-sq]'), it = e.target.closest('.prw[data-i]');
        if (w) { e.preventDefault(); st.hist = st.hist.filter(h => h !== w.dataset.sq); toast(`Removed \u201c${w.dataset.sq}\u201d from recent searches`); return list(); }
        if (it) { e.preventDefault(); menu(reg[+it.dataset.i]); }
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
      if (toExplore && st.tmode !== 'page' && st.tab === 'search' && st.sq !== null) { st.sq = null; draw(); root.scrollTop = st.ex; }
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
      const pgName = openPageName();
      const on = pgName !== null || (!(opts.pageOpen && opts.pageOpen()) && (st.tab === 'search' || (st.tab === 'lib' && st.filter !== 'podcast')));
      opts.searchRow && opts.searchRow(on && !st.typing);
      if (!on) return;
      row.className = 'hm-srow srw-' + look;
      row.innerHTML = pgName !== null ? `<div class="srw"><button class="sb" data-sopen aria-label="${esc(openPageLabel())}">${ic('search')}<span class="tx">${esc(openPageLabel())}</span></button></div>`
        : st.tab === 'search' && st.sq !== null
        ? `<div class="srw"><button class="si" data-sback aria-label="Back to Explore">${ic('back')}</button><button class="sx tx" data-sopen aria-label="Change the search: ${esc(st.sq)}">${esc(st.sq)}</button><button class="si" data-sclear aria-label="Clear the search">${ic('close')}</button></div>`
        : st.tab === 'lib' ? `<div class="srw"><button class="sb" data-sopen aria-label="Search your library">${ic('search')}<span class="tx">Search your library</span></button></div>`
        : `<div class="srw"><button class="sb" data-sopen aria-label="Search songs, artists, podcasts">${ic('search')}<span class="tx">Songs, artists, podcasts</span></button><button class="si" data-mic aria-label="Search by voice">${ic('mic')}</button></div>`;
    }
    if (opts.srow) opts.srow.addEventListener('click', e => {
      const t = e.target;
      if (t.closest('[data-mic]')) return toast('In the app this listens and searches by voice');
      if (t.closest('[data-sback]')) { st.sq = null; draw(); root.scrollTop = st.ex; return paintRow(); }
      if (t.closest('[data-sclear]')) { st.sq = ''; openTyping(); return; }
      if (t.closest('[data-sopen]')) openTyping(openPageName() !== null ? 'page' : st.tab === 'lib' ? 'lib' : 'all');
    });
    /* the dots beside a result: the app's menu, said in one line here */
    function menu(it) {
      const say = { song: 'Play next, Add to queue, Add to playlist, Go to artist', video: 'Play next, Add to queue, Add to playlist, Go to artist', album: 'Play next, Add to queue, Save to library, Go to artist', artist: 'Shuffle, Radio, Subscribe', playlist: 'Play next, Add to queue, Save to library', show: 'Subscribe, Go to podcast', episode: 'Play next, Add to queue, Save for later', profile: 'Open profile' }[it.type] || '';
      toast(`${it.t}: ${say}`);
    }
    function openItem(it, img) {
      if (st.tab === 'search' || st.typing) st.opened = [it, ...st.opened.filter(x => !(x.type === it.type && x.k === it.k && x.t === it.t))].slice(0, 9);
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
      if (pb) { e.stopPropagation(); const it = reg[+pb.dataset.play]; const img = pb.closest('.lcard,.stk,.slead,.plead,.tcard,.plat')?.querySelector('img'); return opts.play && opts.play(it, img); }
      const rf = t.closest('[data-rf]');
      if (rf) { if (st.rf !== rf.dataset.rf) { st.rf = rf.dataset.rf; chipSwap('.pschips', () => draw(), `.chip[data-rf="${st.rf}"]`); } return; }
      const mn = t.closest('[data-menu]');
      if (mn) return menu(reg[+mn.dataset.menu]);
      const sv = t.closest('[data-saved]');
      if (sv) { const on = sv.classList.toggle('on'); return toast(on ? `Saved ${sv.dataset.saved} to your library` : `Removed ${sv.dataset.saved} from your library`); }
      const ri = t.closest('.rm[data-i],.rc[data-i],.tm[data-i],.psr [data-i]');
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

    /* the account sheet (T155): four places as buttons, the rest as rows; History and Statistics open as pages */
    let acs = null;
    function account(on) {
      if (!on) { if (acs) { const el = acs; acs = null; el.classList.remove('on'); setTimeout(() => el.remove(), 260); } return; }
      if (acs) return;
      acs = document.createElement('div'); acs.className = `ap ap-${look} acs`;
      acs.innerHTML = `<button class="acscrim" data-acclose aria-label="Close"></button><div class="acsh" role="dialog" aria-label="Account"><i class="acgrab"></i>` +
        `<div class="achd"><span class="acav">${ic('group')}</span><div><b class="tx">Your account</b><span class="tx">Signed in with YouTube Music</span><span class="tx">Switch channel</span></div></div>` +
        `<div class="acq">${[['hist', 'History', 'history'], ['stats', 'Statistics', 'stats'], ['mic', 'Recognition', 'rec'], ['group', 'Listen Together', 'lt']].map(([i, t, k]) => `<button data-acgo="${k}"><i>${ic(i)}</i><span>${t}</span></button>`).join('')}</div>` +
        `<div class="acrows">${[['link', 'Integrations'], ['gear', 'Settings'], ['logout', 'Log out']].map(([i, t]) => `<button data-acrow="${t}"><i>${ic(i)}</i><span>${t}</span></button>`).join('')}</div>` +
        `<p class="acver">Ander 1.1.0</p></div>`;
      (opts.phone || root.parentNode).append(acs);
      requestAnimationFrame(() => { acs.classList.add('on'); const f = acs.querySelector('[data-acgo]'); f && f.focus({ preventScroll: true }); });
      acs.addEventListener('click', e => {
        const t = e.target;
        if (t.closest('[data-acclose]')) return account(false);
        const g = t.closest('[data-acgo]');
        if (g) {
          const k = g.dataset.acgo;
          if (k === 'history' || k === 'stats') { account(false); const ks = keysFor(k); return opts.open && opts.open({ type: k, k: ks[0], t: k === 'history' ? 'History' : 'Statistics' }); }
          return toast(k === 'rec' ? 'In the app this listens and tells you what is playing' : 'In the app this listens along with friends');
        }
        const r = t.closest('[data-acrow]');
        if (r) toast(r.dataset.acrow === 'Log out' ? 'Log out stays in the app' : `In the app this opens ${r.dataset.acrow}`);
      });
      acs.addEventListener('keydown', e => { if (e.key === 'Escape') { e.stopPropagation(); account(false); } });
    }
    if (opts.phone) opts.phone.addEventListener('click', e => { if (e.target.closest('[data-acct]')) account(true); });

    return {
      account,
      get accountOpen() { return !!acs; },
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
        if (acs) { account(false); return true; }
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
