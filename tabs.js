/* The smaller features share one spot per group, picked with a row of tabs (owner chose this 2026-12-22 to halve the page).
   Without this script every section simply shows, one after another. */
(() => {
  const groups = [['On the home screen', ['.part.today', '.part.fresh', '#try-something-new', '#podcasts']],
                  ['While a song plays', ['#player', '#lyrics', '#automix']]];
  const opens = [];
  groups.forEach(([name, sels], g) => {
    const secs = sels.map(s => document.querySelector(s)).filter(Boolean);
    if (secs.length < 2) return;
    const box = document.createElement('div'); box.className = 'tabbox';
    const lab = document.createElement('p'); lab.className = 'lab'; lab.id = 'tabs' + g; lab.textContent = name;
    const bar = document.createElement('div'); bar.className = 'tabbar seg'; bar.setAttribute('role', 'tablist'); bar.setAttribute('aria-labelledby', lab.id);
    const stack = document.createElement('div'); stack.className = 'tabstack';
    secs[0].before(box); box.append(lab, bar, stack);
    const tabs = secs.map((s, i) => {
      if (!s.id) s.id = 'tabp' + g + i;
      const b = document.createElement('button'); b.type = 'button'; b.id = s.id + '-tab';
      b.setAttribute('role', 'tab'); b.setAttribute('aria-controls', s.id);
      b.textContent = s.querySelector('h2').textContent.replace(/\u00a0/g, ' ');
      s.setAttribute('role', 'tabpanel'); s.setAttribute('aria-labelledby', b.id);
      b.onclick = () => show(i);
      b.onkeydown = e => { const k = { ArrowRight: 1, ArrowLeft: -1 }[e.key]; if (k) { e.preventDefault(); const j = (i + k + secs.length) % secs.length; show(j); tabs[j].focus(); } };
      bar.append(b); stack.append(s); return b;
    });
    const show = i => {
      secs.forEach((s, j) => { s.hidden = j !== i; });
      tabs.forEach((b, j) => { b.setAttribute('aria-pressed', j === i); b.setAttribute('aria-selected', j === i); b.tabIndex = j === i ? 0 : -1; });
      const t = tabs[i]; if (t.offsetLeft < bar.scrollLeft || t.offsetLeft + t.offsetWidth > bar.scrollLeft + bar.clientWidth) bar.scrollLeft = t.offsetLeft - 20;   // only the row slides, never the page
      dispatchEvent(new Event('resize'));   // demos that were hidden measure themselves again
    };
    show(0);
    secs.forEach((s, i) => opens.push([s.id, () => show(i), box]));
  });
  const fromHash = () => { const o = opens.find(([id]) => '#' + id === location.hash); if (o) { o[1](); o[2].scrollIntoView(); } };
  addEventListener('hashchange', fromHash); fromHash();
})();
