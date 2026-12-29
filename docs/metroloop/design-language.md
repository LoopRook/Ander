# Ander's design language

How Mural and Slate look and behave, so a new page can be drawn without guessing. Read it before any mockup or screen. Values are taken from the code (`shared/.../ui/metroloop/home/`); if the two disagree, the code wins and this file gets fixed in the same change.

Code names: Mural is `HOME_A` (`home/a/`), Slate is `HOME_B` (`home/b/`). Sizes are in the design's units on a 392-wide phone.

## Both styles

1. **One thing leads.** Each section has one large item. Everything else is clearly smaller.
2. **Ease in.** Show a little, then more when asked: a name and one fact, then a few covers, then the full page. Never open on a wall of rows or shelves.
3. **Ask, then answer with one thing.** "How long have you got?" gives three choices and one result with a play button, not a list.
4. **Facts, not slogans.** Small text says something true and specific: "1 new", "21 min left", "Not since March". With nothing true to say, the part is hidden.
5. **One background for the whole page.** No hard lines or colour steps between sections.
6. **The cover brings the colour.** Pages are grey; colour comes from the music's own covers.
7. **Playing is obvious and always looks the same** within a style (see below). Nothing else borrows that look.
8. **Plain words.** Short headings in sentence case. No em dashes.
9. **Titles have the style's own typeface, the rest is Inter** (T153). Mural: Geologica. Slate: Rubik. A title is text drawn at 21 or larger, in Mural only when it is also bold or heavier: page titles, titles on pictures, section headings and big numbers. Text drawn as a title that shrinks to fit stays a title. Everything else is Inter: small text, lists, all of Settings apart from its big page title (owner, 2026-12-27: "like library"), and Mural's giant light words. A font picked in the app's font setting replaces Inter and leaves the titles alone. It all goes through `HomeFont.kt`: `homeTitleFamily(style)`, `homeTitleSpacing` and `homeFontFamily()`; no page names a font itself. Every big page heading follows this rule, on Metrolist's own pages too (owner, 2026-12-27): `collapsingPageTitle()` and `inPageTitleFont()` in `PageTitle.kt`, at Mural's Black 900 or Slate's Bold 700. Their large section headings and big numbers use `inSectionTitleFont()` (ExtraBold 800 or Bold 700). The classic look keeps the phone's own font. Text reaches 4.5:1 against what is behind it; a control that cannot be used is dimmed and exempt from that (WCAG 1.4.3). Touch areas are at least 48 dp.
10. Every movement has a still version for phones with animations off.
11. The floating bar stays: mini player above, icon-only tabs below. Content scrolls behind it, and the last item can always scroll clear of it. On a phone held sideways (T146) nothing scrolls behind the mini player on Home and Podcasts: the list beside the rail runs the whole height, and the mini player stands at the bottom right under the column that stands still (Your Mix, or Carry on), which ends above it. The round buttons stand still at the top of that column. Other sideways pages keep the card at the same place, and what is under it can scroll clear.
12. **Search sits by the thumb.** On Search and Library the bar's panel grows by one row, on top, with the search box; while typing, the box sits right above the keyboard. No search box or icon at the top of a page.
13. **What was pressed moves while it loads.** Only after a fifth of a second, only until the music starts or the try fails: Mural bounces, Slate lifts off the wall. Use `movesWhileWaiting` (`PressWait.kt`). Pages that open at once need nothing.

**Never:** rows of same-size shelves as a first screen, record crates or stacks to flip through, hard section lines, wiggling hints, boxes around the top buttons in Slate, a page that changes colour with every cover.

## Mural: a poster

Very large type and big, soft-edged pictures on a light page.

| | Value |
|---|---|
| Page | `#F3F3F5`, with the leading cover's colour faded in at the top; dark `#0D0D0F` |
| Ink | `#141416`; white on dark |
| Typefaces | Titles Geologica (sharpness 100, upright), only in 800 and 900; the rest Inter |
| Title spacing | Five sixths of what was drawn for Inter: `homeTitleSpacing`. The values here are the ones on screen |
| Page title | Geologica Black 900, 66 to 84, letter spacing -0.05 em (-0.054 at 84, on Your Mix), tight lines |
| Title on a picture | Geologica, 28 to 42, ExtraBold or heavier, -0.03 to -0.04 em |
| Section heading | Geologica ExtraBold 800, 22, -0.017 em |
| Small text | Inter Regular, 13 to 15 |
| Corners | Cards and panels 32. Covers 15 to 20. Pills fully round |
| Shapes | Wavy and round covers belong to **artists**: a circle, petals (5, 6, 7, 8 or 11) and the bottle cap (18 small waves). In Try something new an artist keeps their shape; in Your Mix the shape belongs to the place. Albums, shows and playlists keep rounded squares, except the small round covers in pills and the bottom bar |
| Side margin | 20 for text, 12 for full-width cards |
| Play | A circle: black on the page, white on a picture or a coloured panel. 48 to 84 |
| Motion | Soft, with a slight overshoot where things move, 500 to 550 ms |

**Pieces to reuse**
- **Picture card:** the cover fills a full-width card, darkened at the bottom, with the title, one line and a white play control on it: a circle on Carry on and the Search moods, a pill with the word Play on Three for today.
- **Colour bands:** edge-to-edge rows, about 80 high, each tinted 26% with its own cover, with a 54 cover, a 22 name and one fact (Your shows).
- **Question panel:** a panel in the cover's deep colour, three big choices, the chosen one white, one result with play (How long have you got?).
- **Pills:** 48 to 52 high, with a small round cover (Library of shows), or black when selected (Music, Podcasts).
- **Floating caption:** a white card overlapping the corner of a picture (New this week).
- **Giant words:** Inter, light, 104 (78 for the Search moods), lower case, sliding sideways with the strip. Once on a page at most.
- **Band that opens:** a colour band with a plus. It opens in place to three covers, a dark "Three more" pill and a link with the count. New covers pop in one after the other (Search).
- **Now playing line (recap):** a white pill, 56 high, 12 from the sides and 10 above the navigation bar, on light and dark pages alike: a round 40 cover, "Now playing" at 12, the song and artist Bold 15 on one line, three dots. A tap opens the song's menu. The page gets a little smaller so nothing stands under it.
- **Picture and card:** one cover with a white card over its lower left corner, as a link to another page (More to explore).

The bar is a frosted panel with round corners; the mini player has a round cover with the song's progress as a ring.

## Slate: paper on a wall

Square panels floating at different depths in front of a grey wall.

| | Value |
|---|---|
| Wall | `#C9CACB`, lighter near the top and darker at the floor; dark `#3A3B3F` |
| Panels | White `#F5F5F3` and dark `#33353A`. One or two dark panels in a group |
| Ink | `#141517` |
| Accent | Red `#E4354A` means **play**, plus the liked heart, "new" dots, the bar beside the chosen name and the song's progress line on the bar. Nothing else |
| Typefaces | Titles, big numbers and headings Rubik (400, 500 and 700); the rest Inter |
| Page title | Rubik Bold 700, about 52, -0.05 em (-0.06 on Your Mix) |
| Section heading | Rubik Bold 24 |
| Panel title | Rubik Bold, 24 to 52, sized by how much the panel matters |
| Artist names on Home | Rubik: Medium in the names wheel, Bold on the artist panels |
| Song title in the player | Rubik, at the weight the player already uses, in every player layout: MetroLoop's and Metrolist's own, upright, sideways, beside fullscreen lyrics and over fullscreen video. The small 16 title over compact lyrics stays Inter (below 21, rule 9). Not on TV, which has no Home look |
| Small text | Inter Regular or Medium, 12.5 to 16 |
| Corners | 2. Covers are square, with no rounding |
| Depth | Panels overlap a little and cast one soft shadow (14). They tilt slightly with the scroll; perspective 900 |
| Play | A red square with a white triangle, 50 to 115, overlapping the panel's edge |
| Motion | Calm, no bounce, 360 to 500 ms |

**Pieces to reuse**
- **Panel group:** three to six overlapping panels of different sizes. The largest leads. Each has a title, one fact and its cover set into the bottom right corner (Three for today, Try something new).
- **Big fact:** one number takes the panel (21 minutes left, 31 songs).
- **Number choices:** three panels side by side; the chosen one is dark, larger and a little forward (How long have you got?).
- **Names wheel:** names only, the chosen one large with a red bar (Your Mix, Search moods).
- **Panel that opens:** one panel of a group takes the page's width with three covers, a "Three more" button and a link with the count; the others line up under it. New covers turn in one after the other (Search).
- **One sheet:** a long list sits on a single white sheet, or as wide panels with a red play square. Never loose rows on the wall (Your shows, It's been a while).
- **Glass cubes:** for one or two small extras. A treat, not a list.
- **Paper bar:** the bar is a sheet of paper, dark in the light theme and light in the dark one, with corners of 2. The mini player has a square cover and square buttons, and the song's progress is a thin red line along the bar's bottom edge (above the tabs when the bar fills the screen's edge).

## Settings

Settings follows the long-list rule of each style (owner, T124 round 1). Code: `shared/.../ui/settings/SettingsLook.kt` and `SettingsLookParts.kt`; the classic look, tablets, landscape and desktop keep Metrolist's.

| | Mural | Slate |
|---|---|---|
| Rows | On the page, no box, at least 66 high; text 20 from the edge. Pressed: a pill in the panel colour, corners 32 | On one white sheet per group, 12 from the edge, rows 16 inside, at least 72 high, a 1 line between rows |
| Page icon | In a 44 circle in the panel colour | Bare, in the ink |
| Typeface | Inter, titles too | Inter, titles too |
| Group heading | ExtraBold 22 | Bold 24, on the wall |
| Page title | Black 60, -0.06 em, shrinks to fit one line (as Library) | Bold 54, -0.05 em, shrinks to fit one line |
| Search box | Fully round, 52 high, panel colour, at the top | Square paper panel, 52 high, at the top |
| Switch | Round track 52 by 32, black when on, white round thumb | Square track 52 by 28, dark when on (never red), square thumb |
| Slider | A 4 line in the ink to a round 20 knob | A 2 line, 4 in the ink up to a small square knob |
| Choice opened | A white card, corners 32; the chosen line is a black pill | Square panels; the chosen one dark and 3 forward |
| Dialogs | Panel colour, corners 32 | The sheet, corners 2 |
| Back button | In a 48 circle in the panel colour | Plain (no boxes around top buttons) |
| Pages that draw their own content | Cards and boxes go: the content stands on the page; other boxes take the panel colour and corners 32 | One sheet per block; other boxes take corners 2 |

Pages that draw their own rows (About, equalizer, Storage, Android Auto, Devtools, Playback benchmark, Discord, Listen Together, AI setup) use the same pieces: `settingsLookRow`, `SettingsGroupBox`, `SettingsSlider`, `settingsShape`, `settingsRowTitleStyle`. Without a style they draw as before.

**Two copies side by side** (Tidy doubles, T156): one row per song, two equal columns 12 apart. Each has its cover (20 round in Mural, square in Slate), what it is and how long, the name, the artist, and an outlined Unlike button at least 48 high, on one line at the bottom of both. The button asks first. Pairs YouTube links stand apart from pairs that only share a name, and the heading says which.

## Menus

The sheet that opens from a long press or the three dots, and the player's menu (owner, T141, option A). Code: `ui/metroloop/menu/MenuLook.kt`. The player's menu follows the app's light or dark theme, not the player's colors.

| | Mural | Slate |
|---|---|---|
| Sheet | The page color, top corners 32. Dark: the panel color, so the edge shows on the dark page; on a dark color of your own, that color a step lighter | The wall, light at the top, top corners 2 |
| Header | Cover 64 with corners 16 (artists keep their shape), name Inter ExtraBold 20 | Square cover 72, name Rubik Bold 22 |
| Name too long | One line that scrolls sideways once | The same |
| Play and the heart | A 56 circle in the lettering color; the heart in a 48 circle | A 56 red square; the heart bare. In both, the heart is red unless what it stands on hides it, then the ink |
| Quick actions | A 56 circle with the words below | Square panels, at least 80 high, 8 apart |
| Two short actions | Pills, at least 52 high | Square panels, at least 52 high |
| Rows | On the sheet, at least 56 high, the icon in a 44 circle, which starts 20 from the edge | One white panel per group, 12 from the edge, rows at least 56 high with a 1 line between them |
| Volume and switches | As in Settings | As in Settings |
| Cannot be used | Only the icon and words dim | The same |

Row names are Bold 16 and the line under them 13. Groups stand 16 apart.

## Resting poster

New with T147 (owner, 2026-12-24), and the first time the player follows the Home style. With music playing on a phone held sideways and no touch for 15 seconds, the controls make way for a poster that can be read from across a desk. It needed a new piece because every other one is made to be tapped; this one only tells. Code: `ui/metroloop/player/RestingPoster.kt`; the rules are in `RestingPosterPlan.kt`.

| | Mural | Slate |
|---|---|---|
| Cover | The player's own, whole and as tall as the window, fading toward the words. With Immersive artwork off, the player's card | A square panel, corners 2, 24 from the top and bottom, with its shadow |
| Song | Geologica Black 900, 66 or the largest that fits two lines, -0.05 em | Rubik Bold 700, 52 or the largest that fits two lines, -0.05 em |
| Artist | Inter Medium 28 | Rubik Medium 24 |
| Progress | A line of 4 with round ends, in the color of the words | A line of 3 in the accent, square ends |
| One fact | "1:09 left", Medium 18 | The same, Medium 16 |

- The first touch only brings the controls back. The volume keys do not. A pause, a new song, the lyrics, the queue, a menu or turning the phone upright does too.
- A live stream has no end, so the line and the fact are hidden.
- It never shows while a screen reader or another accessibility tool is on. Should one find it all the same, it has one action, "Show the controls".
- It drifts at most 5 dp over minutes to spare the screen, with animations off too; the change itself is then instant.
- The classic Home gets Mural's poster, with its song in Inter. A song name never breaks inside a word unless it is too long at the smallest size.

## Custom

The owner of the phone picks the colours; the app moves a picked colour lighter or darker only as far as it needs to read.

- **Mural:** one flat background, with no cover colour faded in at the top. Titles take the lettering colour, and so does Play on the page. Play on a picture stays white.
- **Slate:** the picked accent replaces the red everywhere except the liked heart. It still means **play**.
- Buttons that don't play never take the accent in Slate. "Try again" is a plain square panel.

## Opened pages (T155)

History, Statistics, albums, artists, playlists, Liked and the other automatic lists, podcast shows, See all, the Your Mix list, search, Recognition, Listen Together and Downloads. On an upright phone they are drawn from the pieces in `shared/.../ui/metroloop/page/`; `openedPageLook()` is null on a tablet, sideways, on TV and on the computer, and Metrolist's page stays there.

- **Order:** Back and at most three buttons, the title (60 in Mural, 54 in Slate, one line that shrinks to fit), one true line under it, the lead, then the rest. A page whose lead already names it (album, playlist, Liked) has no title above it.
- **Lead** (`PageLead`): one item. Mural's picture card with the title on it; Slate's panel with the picture in its corner and the red play square on its edge. 210 to 380 high by how much the page is about it.
- **Rows** (`PageRow`): at least 64 high, cover 52 (r15 in Mural, square in Slate), name Bold 15.5, one line of 13. On the page in Mural; on one sheet per group in Slate, which `OnSheet` marks and the list draws behind its items.
- **Three covers** (`PageThree`): albums, artists and playlists that follow the lead. Artists take the flower shape in Mural.
- **A link** (`PageLink`) opens the full list and says how much is in it where that is known.
- **Sort line** (`PageSort`): one quiet line, no boxes. A tap opens the choices, the arrow turns the order around.
- **Buttons** (`PagePill`): black in Mural, the dark panel in Slate. Red stays for play.
- **Search** of a page is a row in the bottom bar (`OpenedPageSearch`), as in Library. An album has it in the three dots.
- **The account menu** is a bottom sheet: four places as buttons, the rest as rows.
- **A question** (Listen Together) is Mural's dark blue card `#23394B` with the chosen answer white, and Slate's two panels with the chosen one dark, larger and in front.
- **One big button** (Recognition) is 196: an ink circle in Mural, a dark panel in Slate.
- Metrolist's own parts inside such a page take its inks through `PageColors`.
- **Opening** (T160, History): the title and the page's own shapes in quiet grey stand there from the first frame. What was read fades in over them and rises 12, in 320 ms; at once with animations off. The shapes stay still, and they only show on the first load. Code: `HistoryOpening.kt`.

## Rarely seen pages (T163)

The parts are in `PageNotes.kt` and `dialog/DialogLook.kt`. Where no look applies (tablet, sideways, TV, computer, the classic Home) Metrolist's own version stays.

- **Nothing to show** (`PageMessage`): a title of 28, one line of 16 and at most one button, at the page's left side. The button is there only when there is something to do. A page that could not be read (`PageFailed`) names what it was about and offers "Try again".
- **A search without a match** (`PageNoMatch`): one line of 15.5 with what was typed, so the page does not jump.
- **The page's button** (`PageButton`): at least 52 high, a pill in the ink in Mural, a square panel in Slate. It stands right under the title or the text it belongs to, never in a bar of its own, and is never red.
- **What matters now** (`NowCard`): the dark blue card `#23394B` in Mural, the dark panel in Slate, with one white button. The playing device and "Keep this private".
- **Dialogs** (`DialogLook`): every dialog made with the app's own `AlertDialog` gets the panel, the title and two filled buttons; the answer is the darker one. When the words are too long for one row the buttons stand above each other with the answer first. Deleting is not red: the title and the button say what goes. An extra choice is a switch in the dialog.
- **Connected devices** is a sheet: the playing device leads as the now card, the others are rows.
- **About an artist:** the photo leads with the name on it, in at most two lines. Swipe for more photos. Genres are one plain line.
- **An update:** "Ander 9.9.0", one line of facts, the button, then what is new. The same line counts up, and says what went wrong.
- **Login token:** the token reads "Hidden" until its switch is on.
- **Sign in and Switch channel:** only the top row is ours, with a small title. Google's page stands in a frame 12 from the sides.
- **Every tab hidden:** the page says so and opens Settings. The bar keeps only the mini player.

## The same page in both styles

Keep the content, order and words the same. Change how it is built.

| Meaning | Mural | Slate |
|---|---|---|
| The lead item | Picture card | Largest panel, big picture |
| A few ways to go | Colour bands | Panel group |
| A choice | Question panel, chosen is white | Panels, chosen is dark and forward |
| A long list | Rows or a grid on the page | One white sheet |
| The playing song in the recap | White pill, round cover | Panel, square cover |
| Open something | It grows in place, same colour | It comes forward and the others move back |
| Filters | Pills, chosen is black | Small panels, chosen is dark |

## Check before showing a page

- Could the first screen be described in one sentence?
- Is there one lead, and does it look like this style's lead?
- Does every piece come from the lists above? A new kind of piece needs a reason and gets added here.
- Mural: would it still work with only type and one picture? Slate: is red used only for play?
- Is it drawn in both styles, with the real bottom bar?
- Very long names, no covers, nothing to show, largest text size, dark theme.
