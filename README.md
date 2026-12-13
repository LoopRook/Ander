# Ander product page

A static product page for Ander, with two working phone demos. No build step, no framework, nothing loaded from another site.
Every cover, artist, song and show on it is made up.

## Open it

Serve the folder and open the address (opening `index.html` straight from disk also works in most browsers):

    python -m http.server 8000

Then go to http://localhost:8000/

## Files

- `index.html`, `site.css`, `site.js`: the page.
- `player.css`, `player.js`: the Player, Lyrics and Automix parts (the immersive player card, three lyric styles, the Automix demo). They read the page's style and theme but do not use `site.js`.
- `web.js`: the Go somewhere new piece on the page itself. The same drawing as in the phones, without sound.
- `phone-a.html`, `phone-b.html`: the two demos (style A and style B). The page shows them in frames and sets
  theme, bar material and shape through `phone.js`.
  Go somewhere new is Petals in Mural and Floating panels in Slate. Your shows on the podcast side is a washed
  list with chips in Mural, and a slim list of floating panels with a sort button in Slate.
- `covers/`: the 13 drawn covers. `python tools/make_covers.py` redraws them.
- `share.jpg`: the 1200 by 630 picture for link previews. `python tools/make_share.py` redraws it from `tools/share.html`.
- `fonts/`: Inter, with its licence (`OFL.txt`).

All links are relative, so the folder works under a sub-path such as `/Ander/`.
The page address in the share tags is `https://looprook.github.io/Ander/`.
