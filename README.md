# Ander product page

A static product page for Ander, with two working phone demos. No build step, no framework, nothing loaded from another site.
Artwork, artists, songs and shows on it are fictional.

## Open it

Serve the folder and open the address (opening `index.html` straight from disk also works in most browsers):

    python -m http.server 8000

Then go to http://localhost:8000/

## Files

- `index.html`, `site.css`, `site.js`: the page. It has two styles, Mural and Slate (the Style switch in the opening and the floating one, which stay in step), and
  no theme switch: the page is light, and dark when the device is set to dark.
- `player.css`, `player.js`: the Player, Lyrics and Automix parts (the immersive player card with its mini player and bar, three lyric styles, the Automix demo). They read the page's style and theme but do not use `site.js`.
- `web.js`: the Try something new piece on the page itself. The same drawing as in the phones, with made-up samples played by Web Audio (only when you tap a cover).
- `phone-a.html`, `phone-b.html`: the two demos (Mural and Slate). The page shows them in frames, and `phone.js` takes the page's messages
  (set a choice, pick a Custom colour, play a song, stop).
  `phone-a.html?bare` and `phone-b.html?bare` draw only the screen (no bar, no bezel, no taps): the player demo uses them as the home page behind its mini bar.
  There is one phone at the top, beside the opening. Under Style, the controls of Make it yours (Theme with Custom colours, Bottom bar material and shape, and in Slate the Your Mix look and cube sides) change that phone, and Theme also sets the page's light or dark (System follows the device; Custom and From cover leave the page as it is).
  The web is Petals in Mural and Floating panels in Slate. Your shows on the podcast side is a washed
  list with chips in Mural, and a slim list of floating panels with a sort button in Slate.
- `covers/`: the 20 drawn covers. `python tools/make_covers.py` redraws them.
- `share.jpg`: the 1200 by 630 picture for link previews. `python tools/make_share.py` redraws it from `tools/share.html`.
- `fonts/`: Inter (`OFL.txt`), plus Geologica and Rubik for the phones' titles (`OFL-geologica.txt`, `OFL-rubik.txt`), each with its license.
- `title-type.js`: sets titles in the style's own typeface, as Ander 1.1.0 does (Mural Geologica, Slate Rubik).

All links are relative, so the folder works under a sub-path such as `/Ander/`.
The page address in the share tags is `https://looprook.github.io/Ander/`.
