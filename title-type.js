/* Titles in the style's own typeface, as in Ander 1.1.0 (design language rule 9, HomeFont.kt isTitle).
   A title is text of 21 or more. Mural: Geologica, only when bold or heavier, spacing 5/6 of the drawn one.
   Slate: Rubik, any weight, spacing as drawn. Everything else stays Inter.
   Shared by phone-a.html and phone-b.html; it looks only inside the phone (#ph), shadow parts included. */
(() => {
  const st = document.documentElement.dataset.style;
  const T = st === 'a' ? { fam: 'G', from: 700, share: 5 / 6 } : st === 'b' ? { fam: 'R', from: 400, share: 1 } : null;
  const ph = document.getElementById('ph');
  if (!T || !ph) return;
  const TITLE_FROM_SIZE = 21;
  const ownText = el => { for (const n of el.childNodes) if (n.nodeType === 3 && n.nodeValue.trim()) return true; return false; };
  const fix = el => {
    if (!ownText(el)) return;
    const cs = getComputedStyle(el);
    const size = parseFloat(cs.fontSize), weight = +cs.fontWeight;
    const title = size >= TITLE_FROM_SIZE && weight >= T.from;
    const fam = cs.fontFamily.split(',')[0].trim().replace(/["']/g, '');
    if (title) {
      if (el.dataset.tt) return;
      el.dataset.tt = '1';
      el.style.fontFamily = T.fam + ',I,system-ui,sans-serif';
      if (T.share !== 1) {
        const ls = parseFloat(cs.letterSpacing);
        if (ls) el.style.letterSpacing = (ls * T.share / size) + 'em';
      }
    } else if (fam === T.fam) {
      el.style.fontFamily = 'I,system-ui,sans-serif'; // small text inside a title stays Inter
    }
  };
  const walk = root => {
    if (root.nodeType === 1) fix(root);
    root.querySelectorAll('*').forEach(el => { fix(el); if (el.shadowRoot) watch(el.shadowRoot); });
  };
  const roots = new WeakSet();
  let queued = new Set(), raf = 0;
  const flush = () => { raf = 0; const q = queued; queued = new Set(); q.forEach(n => n.isConnected && walk(n)); };
  const mo = new MutationObserver(list => {
    for (const m of list) {
      if (m.type === 'childList') m.addedNodes.forEach(n => { if (n.nodeType === 1) queued.add(n); else if (n.parentElement) queued.add(n.parentElement); });
      else if (m.target.nodeType === 3 && m.target.parentElement) queued.add(m.target.parentElement);
    }
    if (queued.size && !raf) raf = requestAnimationFrame(flush);
  });
  function watch(root) {
    if (roots.has(root)) return;
    roots.add(root);
    mo.observe(root, { childList: true, subtree: true, characterData: true });
    walk(root);
  }
  // Shadow parts can be attached after their host is in place.
  const attach = Element.prototype.attachShadow;
  Element.prototype.attachShadow = function (o) {
    const r = attach.call(this, o);
    if (ph.contains(this)) requestAnimationFrame(() => watch(r));
    return r;
  };
  const start = () => watch(ph);
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(start); else start();
})();
