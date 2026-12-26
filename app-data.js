/* Ander phone demos: the invented catalog behind Search and Library. Every artist, album, playlist, song,
   listener name and cover here is made up (covers/*.svg are drawn by tools/make_covers.py and
   tools/make_more_covers.py). Nothing comes from a real library. */
(() => {
  'use strict';
  /* key: [main colour, artist, title] for every cover */
  const C = {
    a1: ['#5e6a7f', 'Pale Cartographer', 'Paper Lighthouse'], a2: ['#965e59', 'Tallow Kings', 'Night Market Hymns'],
    a3: ['#82242c', 'Cinder Atlas', 'Red Weather'], a4: ['#7f4646', 'Marlowe Static', 'Signal Fade'],
    a5: ['#776d5c', 'Dune Telegraph', 'Long Dry Summer'], a6: ['#567a98', 'Saltglass', 'Cold Swim'],
    a7: ['#7f5658', 'Velvet Abacus', 'Counting Rooms'], g1: ['#26788c', 'Kestrel Bloom', 'Glass Weather'],
    g2: ['#b6593b', 'Sunday Foundry', 'Kiln Season'], g3: ['#832c78', 'Moth Parade', 'Porchlight'],
    g4: ['#4d7f41', 'Fernhouse', 'Moss Telephone'], g5: ['#45468f', 'Lowfield Choir', 'Quiet Engine Room'],
    g6: ['#9a6f26', 'Brass Meridian', 'Clockwork Noon'], g7: ['#4a5d7a', 'Wire Garden', 'Training Wires'],
    g8: ['#8a5a3f', 'Copper Kettle', 'Slow Boil'], g9: ['#6f4a2e', 'Cellar Door', 'Under the House'],
    g10: ['#a85a72', 'Kite Repair', 'Torn Panel'], g11: ['#2f7f6a', 'Cold Frame', 'Frost on the Glass'],
    g12: ['#8a8f99', 'Mill Pond', 'Still Water'], g13: ['#a08a2a', 'Bird Count', 'Sixteen Species'],
    n1: ['#c4553a', 'Harbor Lights', 'Orange Ferry'], n2: ['#3d6b8f', 'Tin Orchard', 'Blue Hour Drive'],
    n3: ['#6b8f3d', 'Paper Kites', 'Green Room'], n4: ['#8f3d6b', 'Velour Society', 'Late Bloomer'],
    n5: ['#2e2e3a', 'Night Ferry', 'After the Rain'], n6: ['#b88a2e', 'Amber Static', 'Gold Leaf'],
    n7: ['#4e3d8f', 'Glass Owls', 'Violet Hours'], n8: ['#3a8f7a', 'Lantern Club', 'Sea Glass'],
    n9: ['#a33a4e', 'Red Alder', 'Embers'], n10: ['#5a6470', 'Quiet Machines', 'Grey Areas'],
    n11: ['#d0743c', 'Sunbeam Choir', 'Warm Front'], n12: ['#2f5f8a', 'Northbound', 'Cold Coast'],
    n13: ['#7a8f2e', 'Field Notes', 'Long Grass'], n14: ['#8a2f5f', 'Plum Theory', 'Midnight Bus'],
    n15: ['#2e7a8f', 'Tidewater', 'Low Tide'], n16: ['#8f5a2e', 'Oak and Ash', 'Woodsmoke'],
    n17: ['#3a3a8f', 'Orbit Hall', 'Satellite Songs'], n18: ['#8f7a3a', 'Dust Bowl Radio', 'Dry County'],
    n19: ['#5f2e8a', 'Lilac Engine', 'Soft Motors'], n20: ['#2e8a4e', 'Green Signal', 'Go Slow'],
    n21: ['#8a4e2e', 'Brick Lane Band', 'Red Brick'], n22: ['#4e5f2e', 'Moss and Stone', 'Old Paths'],
    n23: ['#2e4e8a', 'Blue Note Kids', 'Indigo'], n24: ['#a8603a', 'Clay Pigeons', 'Terracotta'],
    n25: ['#6a3a3a', 'Velvet Room', 'Slow Dance'], n26: ['#3a6a6a', 'Slate Roof', 'Rain on Tin'],
    n27: ['#9a8a5a', 'Sand Script', 'Dune Letters'], n28: ['#5a3a6a', 'Dusk Patrol', 'Last Light'],
  };
  const colour = k => C[k][0], artistOf = k => C[k][1], titleOf = k => C[k][2];

  /* Songs on every album and playlist page, by cover. Ten made-up titles per record, rotated so pages differ. */
  const WORDS = ['Lamplight Errand', 'Copper Wire', 'Slow Ferry', 'Hollow Bell', 'Night Bus Hymn', 'Paper Moons',
    'Weathervane', 'Late Orchard', 'Distant Static', 'Long Way Home', 'Salt Road', 'Blue Kitchen', 'Lantern Walk',
    'Open Window', 'Second Floor', 'Quiet Harbor', 'Morning Static', 'Fold the Map', 'Low Sun', 'Tin Roof Rain',
    'Hand Me Down', 'Under Glass', 'Wild Garlic', 'Last Ferry Out'];
  const seed = k => [...k].reduce((s, ch) => s * 31 + ch.charCodeAt(0), 7) >>> 0;
  const songsOf = (k, n = 10) => { const s = seed(k) % WORDS.length; return Array.from({ length: n }, (_, i) => WORDS[(s + i * 5) % WORDS.length]); };
  const lengthOf = (k, i) => { const v = (seed(k) + i * 97) % 150; return `${2 + Math.floor(v / 60)}:${String(v % 60).padStart(2, '0')}`; };

  /* Albums: [cover key, year, kind] */
  const album = (k, year = 2026, kind = 'Album') => ({ type: 'album', k, t: titleOf(k), a: artistOf(k), year, kind });
  /* Playlists: own covers, a maker and a song count */
  const playlist = (id, t, k, by, n) => ({ type: 'playlist', id, t, k, by, n });

  /* Explore: the ways in, in the order the page shows them */
  const NEW = ['n1', 'n2', 'n3', 'n4', 'n5', 'n6', 'n7', 'n8', 'n9', 'n10', 'n11', 'n12', 'n13', 'n14']
    .map((k, i) => album(k, 2026, i % 3 === 1 ? 'Single' : 'Album'));
  const CHARTS = ['g1', 'n17', 'a3', 'n11', 'g5', 'n20', 'a6', 'n9', 'g2', 'n23', 'a2', 'n15', 'g10', 'n28', 'a4',
    'n6', 'g4', 'n19', 'a7', 'n25'].map(k => album(k, 2026));
  const YOU = [
    playlist('m1', 'My Mix 1', 'a1', 'Pale Cartographer, Saltglass and more', 50),
    playlist('m2', 'My Mix 2', 'a5', 'Dune Telegraph, Fernhouse and more', 50),
    playlist('m3', 'Discover Mix', 'n8', 'Lantern Club, Tidewater and more', 50),
    playlist('m4', 'New Release Mix', 'n2', 'Tin Orchard, Harbor Lights and more', 50),
    playlist('m5', 'My Mix 3', 'a6', 'Saltglass, Mill Pond and more', 50),
    playlist('m6', 'Replay Mix', 'a2', 'Tallow Kings, Marlowe Static and more', 50),
  ];
  /* Picked playlists: put together by YouTube Music (the app's fourth way when the page has one) */
  const PICKED = [
    playlist('p1', 'Sunday Coffee', 'n24', 'YouTube Music', 38), playlist('p2', 'Train Window', 'n12', 'YouTube Music', 52),
    playlist('p3', 'Garden Radio', 'n22', 'YouTube Music', 41), playlist('p4', 'Long Drive Home', 'n18', 'YouTube Music', 64),
    playlist('p5', 'Rainy Tuesday', 'n26', 'YouTube Music', 29), playlist('p6', 'Kitchen Dancing', 'n11', 'YouTube Music', 47),
    playlist('p7', 'Night Swim', 'n15', 'YouTube Music', 33), playlist('p8', 'Old Records', 'n21', 'YouTube Music', 75),
  ];
  /* Other listeners (invented): their public playlists and their profiles turn up in search */
  const USERS = [['mara.k', 'n24'], ['Otto Lind', 'n12'], ['june bug', 'n22'], ['Ravi P', 'n18'], ['theo writes', 'n26'], ['Ada R', 'n11'], ['lowlight', 'n15'], ['Hal Moreno', 'n21'], ['pine & paper', 'n13'], ['Wren Oduya', 'n4']];
  const COMMUNITY = [
    ['Songs for the Bus', 0, 'n14', 44], ['Porch Evenings', 1, 'g3', 36], ['Rain Day Records', 2, 'n26', 51], ['Cooking with the Window Open', 3, 'n24', 62],
    ['Slow Sundays', 4, 'n27', 28], ['Night Shift', 5, 'n5', 40], ['Swimming Songs', 6, 'n15', 33], ['Dusty Crates', 7, 'n21', 75],
    ['Field Recordings', 8, 'n13', 22], ['Bloom', 9, 'n4', 47], ['Commute Home', 1, 'n12', 39], ['Late Kitchen', 3, 'g8', 30],
  ].map(([t, u, k, n], i) => playlist('c' + i, t, k, USERS[u][0], n));
  const WAYS = [
    { kind: 'new', name: 'New releases', items: NEW },
    { kind: 'charts', name: 'Charts', items: CHARTS },
    { kind: 'you', name: 'Made for you', items: YOU },
    { kind: 'picked', name: 'Picked playlists', items: PICKED },
  ];
  const plural = (n, one, many) => n === 1 ? one.replace('%d', n) : many.replace('%d', n);
  const wayFact = w => ({
    new: plural(w.items.length, '%d new album or single', '%d new albums and singles'),
    charts: `Number 1 is ${w.items[0].t}`,
    you: plural(w.items.length, '%d mix from what you play', '%d mixes from what you play'),
    people: 'Made by other listeners',
    picked: 'Put together by YouTube Music',
  })[w.kind];
  const wayCount = w => w.kind === 'charts' ? `Top ${w.items.length}` : `All ${w.items.length}`;

  /* Moods, as YouTube Music names them, each with the editors' playlists (invented titles and covers) */
  const YT = 'YouTube Music';
  const mood = (name, list) => ({ name, items: list.map(([t, k, n], i) => playlist(`${name}-${i}`, t, k, YT, n)) });
  const MOODS = [
    mood('Chill', [['Slow Morning', 'n27', 60], ['Soft Light', 'g12', 48], ['Low and Slow', 'n5', 55], ['Hammock Hours', 'n13', 40], ['Quiet Corners', 'a6', 52], ['Late Night Calm', 'n7', 45]]),
    mood('Commute', [['Window Seat', 'n12', 50], ['Platform Two', 'g7', 46], ['City Crossing', 'n10', 58], ['Bus Stop Songs', 'n14', 44], ['Before Nine', 'n2', 50], ['Long Way Round', 'a5', 42]]),
    mood('Energize', [['Wake Up Call', 'n11', 50], ['Bright Side', 'n6', 55], ['Full Speed', 'n20', 48], ['Morning Run', 'g2', 60], ['Turn It Up', 'n9', 52], ['First Gear', 'n1', 45]]),
    mood('Feel good', [['Good Day Songs', 'n24', 70], ['Sunny Side', 'n18', 50], ['Small Wins', 'g13', 42], ['Windows Down', 'n3', 55], ['Weekend Plans', 'n8', 48], ['Big Smiles', 'g6', 50]]),
    mood('Focus', [['Deep Work', 'g5', 80], ['Paper and Pen', 'g11', 60], ['Desk Lamp', 'n16', 55], ['Thinking Music', 'n17', 50], ['Study Hall', 'a1', 65], ['No Words', 'n22', 70]]),
    mood('Party', [['House Party', 'n4', 60], ['Last Dance', 'n25', 50], ['Kitchen Disco', 'g10', 55], ['Late Late Show', 'n19', 48], ['Dance Floor', 'g3', 62], ['Strobe Lights', 'n23', 50]]),
    mood('Romance', [['Slow Dance', 'n25', 45], ['Candlelight', 'a7', 50], ['Love Letters', 'n4', 42], ['Two of Us', 'a4', 48], ['Golden Hour', 'n6', 55], ['First Date', 'g8', 40]]),
    mood('Sad', [['Rainy Window', 'n26', 50], ['Heavy Heart', 'a3', 45], ['Blue Mood', 'n23', 52], ['Long Goodbye', 'n28', 48], ['Grey Skies', 'n10', 46], ['Empty Rooms', 'g9', 44]]),
    mood('Sleep', [['Drift Off', 'n15', 60], ['Night Sounds', 'n5', 70], ['Lullaby Hour', 'g12', 50], ['Moon Glow', 'n17', 55], ['Dream State', 'n7', 65], ['Soft Static', 'a1', 50]]),
    mood('Workout', [['Lift Off', 'n20', 50], ['Power Hour', 'n9', 60], ['Sprint', 'n1', 45], ['Push Harder', 'g2', 55], ['Gym Floor', 'n21', 52], ['Cool Down', 'n13', 40]]),
  ];

  /* Library: what the listener keeps. The automatic lists stand in the second row; the grid holds the rest. */
  const AUTO = [
    { type: 'liked', t: 'Liked' }, { type: 'downloaded', t: 'Downloaded' },
    { type: 'top100', t: 'My top 100' }, { type: 'cached', t: 'Cached' }, { type: 'uploaded', t: 'Uploaded' },
  ];
  const ART = k => ({ type: 'artist', k, t: artistOf(k), subs: `${(seed(k) % 900 + 40) / 10}K subscribers` });
  const MINE = [
    playlist('l1', 'Road trip', 'n18', 'You', 42), ART('a1'), album('a2', 2025), playlist('l2', 'Kitchen songs', 'n24', 'You', 27),
    ART('a5'), album('g1', 2026), playlist('l3', 'Running', 'n20', 'You', 35), album('a6', 2024), ART('g4'),
    playlist('l4', 'Rainy days', 'n26', 'You', 19), album('n3', 2026, 'EP'), ART('a6'), album('g5', 2025), playlist('l5', 'Sunday morning', 'n27', 'You', 23),
    ART('g2'), album('a4', 2023), album('n8', 2026), ART('n11'), playlist('l6', 'Focus', 'g11', 'You', 31), album('g10', 2024),
    ART('a2'), album('n15', 2026), playlist('l7', 'Late night', 'n7', 'You', 26), ART('g1'),
  ];
  const SHOWS = []; /* podcasts come from the phone's own podcast data */

  /* Search: what the field suggests while typing, and what a search finds */
  const RECENT = ['saltglass', 'kestrel bloom glass weather', 'quiet engine room'];
  const catalog = () => {
    const seen = new Set(), out = [];
    const add = x => { const id = x.type + ':' + (x.id || x.k); if (!seen.has(id)) { seen.add(id); out.push(x); } };
    Object.keys(C).forEach(k => add(ART(k)));
    [...NEW, ...CHARTS].forEach(add);
    Object.keys(C).forEach(k => add(album(k, 2020 + seed(k) % 7)));
    [...YOU, ...PICKED, ...MOODS.flatMap(m => m.items), ...MINE.filter(x => x.type === 'playlist')].forEach(add);
    Object.keys(C).forEach(k => songsOf(k, 4).forEach((t, i) => add({ type: 'song', id: `${k}-${i}`, k, t, a: artistOf(k), al: titleOf(k), len: lengthOf(k, i) })));
    return out;
  };

  /* ---------------------------------------------------------------- search over the invented catalog
     Whatever is typed, the page fills the way a real search does: what matches comes first, then near things.
     The near things are picked by the words typed, so the same search always shows the same page. */
  const norm = s => String(s).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const score = (q, first, ...rest) => {
    const words = norm(q).split(/\s+/).filter(Boolean); if (!words.length) return 0;
    const head = norm(first), hay = ' ' + [head, ...rest.map(norm)].join(' ');
    let s = 0;
    for (const w of words) { if (!hay.includes(w)) return 0; s += hay.includes(' ' + w) ? 2 : 1; }
    if (head.startsWith(norm(q).trim())) s += 3;
    return s;
  };
  const idOf = x => x.type + ':' + (x.id || x.k);
  const pick = (q, pool, fields, n) => {
    const scored = pool.map(x => [score(q, ...fields(x)), x]);
    const found = scored.filter(p => p[0] > 0).sort((a, b) => b[0] - a[0]).map(p => p[1]);
    const near = scored.filter(p => p[0] === 0).map(p => p[1]).sort((a, b) => seed(idOf(a) + norm(q)) - seed(idOf(b) + norm(q)));
    return { found: found.length, items: [...found, ...near].slice(0, n), best: found[0] ? scored.find(p => p[1] === found[0])[0] : 0 };
  };
  const plays = (k, i = 0) => { const v = (seed(k + i) % 9800) + 120; return v >= 1000 ? `${(v / 1000).toFixed(1)}M plays` : `${v}K plays`; };
  const TAGS = ['Official Video', 'Live', 'Lyric Video', 'Acoustic', 'Live at the Lantern Room', 'Visualizer'];
  const SONGS = Object.keys(C).flatMap(k => songsOf(k, 4).map((t, i) => ({ type: 'song', id: `${k}-${i}`, k, t, a: artistOf(k), al: titleOf(k), len: lengthOf(k, i), plays: plays(k, i) })));
  const VIDEOS = Object.keys(C).flatMap(k => songsOf(k, 2).map((t, i) => ({ type: 'video', id: `v${k}-${i}`, k, t: `${t} (${TAGS[(seed(k) + i) % TAGS.length]})`, a: artistOf(k), len: lengthOf(k, i + 5), views: plays(k, i + 9).replace('plays', 'views') })));
  const ALBUMS = Object.keys(C).map(k => album(k, 2020 + seed(k) % 7, ['Album', 'Single', 'EP', 'Album'][seed(k) % 4]));
  const ARTISTS = Object.keys(C).map(ART);
  const FEATURED = [...MOODS.flatMap(m => m.items), ...PICKED];
  const PROFILES = USERS.map(([t, k], i) => ({ type: 'profile', id: 'u' + i, k, t }));
  function search(q, shows = []) {
    const pods = shows.map(s => ({ type: 'show', id: s.id, k: s.k, t: s.n, by: s.by || 'Podcast', eps: s.e }));
    const eps = shows.flatMap(s => (s.e || []).map((e, i) => ({ type: 'episode', id: `${s.id}-${i}`, k: s.k, t: e.t, show: s.n, showId: s.id, i, mins: e.m })));
    const r = {
      tracks: pick(q, SONGS, x => [x.t, x.a, x.al], 30),
      videos: pick(q, VIDEOS, x => [x.t, x.a], 20),
      albums: pick(q, ALBUMS, x => [x.t, x.a], 20),
      artists: pick(q, ARTISTS, x => [x.t], 20),
      featured: pick(q, FEATURED, x => [x.t], 20),
      community: pick(q, COMMUNITY, x => [x.t, x.by], 12),
      podcasts: pick(q, pods, x => [x.t, x.by], 12),
      episodes: pick(q, eps, x => [x.t, x.show], 20),
      profiles: pick(q, PROFILES, x => [x.t], 10),
    };
    /* the top result: the best match of any kind (an artist wins a tie), or the first picked playlist when nothing matches */
    let top = null, best = 0;
    for (const key of ['artists', 'albums', 'featured', 'tracks', 'community', 'podcasts', 'videos', 'episodes', 'profiles']) if (r[key].best > best) { best = r[key].best; top = r[key].items[0]; }
    r.top = top || r.featured.items[0];
    return r;
  }
  /* what the field suggests while typing: names that start with the words, then the words with something added */
  const NAMES = [...new Set([...Object.values(C).flatMap(c => [c[1], c[2]]), ...SONGS.map(s => s.t), ...MOODS.map(m => m.name), ...FEATURED.map(p => p.t)].map(norm))];
  const ENDS = ['mix', 'live', 'acoustic', 'radio', 'songs', 'playlist', 'remix', 'slowed'];
  function suggest(q) {
    const n = norm(q).trim(); if (!n) return [];
    const starts = NAMES.filter(x => x.startsWith(n) && x !== n), inside = NAMES.filter(x => !x.startsWith(n) && x.includes(' ' + n));
    const out = [...starts.sort((a, b) => a.length - b.length), ...inside].slice(0, 4);
    for (const e of ENDS) { if (out.length >= 5) break; const w = n + ' ' + e; if (!out.includes(w) && !n.endsWith(e)) out.push(w); }
    return [n, ...out].slice(0, 5);
  }

  window.ANDER_DATA = { C, colour, artistOf, titleOf, songsOf, lengthOf, album, playlist, ART, WAYS, wayFact, wayCount, MOODS, AUTO, MINE, SHOWS, RECENT, catalog, search, suggest, plays, USERS };
})();
