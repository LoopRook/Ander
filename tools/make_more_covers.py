"""More made-up covers for the phone demos' Search and Library pages.

Run:  python tools/make_more_covers.py
Writes covers/n1.svg ... Every artist, title and picture here is invented. The drawings are simple
poster motifs (sun, stripes, arches, waves, dots, stacks, rings, hills), each built around one main
colour (MORE below), which the pages also use for tints.
"""
import math
import random

from make_covers import OUT, mix, wrap

# key: (main colour, artist or maker, title, motif)
MORE = {
    "n1": ("#c4553a", "Harbor Lights", "Orange Ferry", "sun"),
    "n2": ("#3d6b8f", "Tin Orchard", "Blue Hour Drive", "waves"),
    "n3": ("#6b8f3d", "Paper Kites", "Green Room", "hills"),
    "n4": ("#8f3d6b", "Velour Society", "Late Bloomer", "arches"),
    "n5": ("#2e2e3a", "Night Ferry", "After the Rain", "dots"),
    "n6": ("#b88a2e", "Amber Static", "Gold Leaf", "rings"),
    "n7": ("#4e3d8f", "Glass Owls", "Violet Hours", "stack"),
    "n8": ("#3a8f7a", "Lantern Club", "Sea Glass", "stripes"),
    "n9": ("#a33a4e", "Red Alder", "Embers", "sun"),
    "n10": ("#5a6470", "Quiet Machines", "Grey Areas", "stripes"),
    "n11": ("#d0743c", "Sunbeam Choir", "Warm Front", "rings"),
    "n12": ("#2f5f8a", "Northbound", "Cold Coast", "hills"),
    "n13": ("#7a8f2e", "Field Notes", "Long Grass", "waves"),
    "n14": ("#8a2f5f", "Plum Theory", "Midnight Bus", "dots"),
    "n15": ("#2e7a8f", "Tidewater", "Low Tide", "arches"),
    "n16": ("#8f5a2e", "Oak and Ash", "Woodsmoke", "stack"),
    "n17": ("#3a3a8f", "Orbit Hall", "Satellite Songs", "rings"),
    "n18": ("#8f7a3a", "Dust Bowl Radio", "Dry County", "sun"),
    "n19": ("#5f2e8a", "Lilac Engine", "Soft Motors", "waves"),
    "n20": ("#2e8a4e", "Green Signal", "Go Slow", "stripes"),
    "n21": ("#8a4e2e", "Brick Lane Band", "Red Brick", "stack"),
    "n22": ("#4e5f2e", "Moss and Stone", "Old Paths", "hills"),
    "n23": ("#2e4e8a", "Blue Note Kids", "Indigo", "dots"),
    "n24": ("#a8603a", "Clay Pigeons", "Terracotta", "arches"),
    "n25": ("#6a3a3a", "Velvet Room", "Slow Dance", "rings"),
    "n26": ("#3a6a6a", "Slate Roof", "Rain on Tin", "stripes"),
    "n27": ("#9a8a5a", "Sand Script", "Dune Letters", "waves"),
    "n28": ("#5a3a6a", "Dusk Patrol", "Last Light", "sun"),
}


def sun(c, rnd):
    top, low = mix(c, "#fff4dc", .55), mix(c, "#1a1214", .35)
    d = (f'<linearGradient id="sk" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{top}"/>'
         f'<stop offset="1" stop-color="{mix(c, "#fff4dc", .2)}"/></linearGradient>')
    r = rnd.randint(110, 150)
    b = [f'<rect width="600" height="600" fill="url(#sk)"/>',
         f'<circle cx="{rnd.randint(220, 380)}" cy="{rnd.randint(230, 290)}" r="{r}" fill="{mix(c, "#fff8e8", .82)}"/>']
    for i in range(5):
        y = 380 + i * 46
        b.append(f'<rect y="{y}" width="600" height="{46 if i < 4 else 60}" fill="{mix(c, low.replace("#", "#"), .15 + i * .17)}"/>')
    return wrap(d, "".join(b), .1)


def waves(c, rnd):
    b = [f'<rect width="600" height="600" fill="{mix(c, "#f4efe6", .7)}"/>']
    for i in range(7):
        y = 140 + i * 66
        a = rnd.randint(18, 34)
        f = mix(c, "#101820", i / 9)
        b.append(f'<path d="M0 {y} C150 {y - a} 250 {y + a} 400 {y} S560 {y - a} 600 {y} V600H0Z" fill="{f}"/>')
    return wrap("", "".join(b), .1)


def hills(c, rnd):
    d = (f'<linearGradient id="sk" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{mix(c, "#eef4f6", .7)}"/>'
         f'<stop offset="1" stop-color="{mix(c, "#f7e9d6", .5)}"/></linearGradient>')
    b = [f'<rect width="600" height="600" fill="url(#sk)"/>',
         f'<circle cx="{rnd.randint(380, 470)}" cy="150" r="46" fill="#fffaf0" opacity=".9"/>']
    for i in range(4):
        y = 300 + i * 70
        cx = rnd.randint(120, 480)
        b.append(f'<path d="M-40 600 L-40 {y + 60} Q{cx} {y - 90} 640 {y + 50} L640 600Z" fill="{mix(c, "#14201a", .1 + i * .2)}"/>')
    return wrap(d, "".join(b), .09)


def arches(c, rnd):
    b = [f'<rect width="600" height="600" fill="{mix(c, "#f3ebe2", .78)}"/>']
    for i, r in enumerate((250, 200, 150, 100, 50)):
        b.append(f'<path d="M{300 - r} 600 V{560 - r} A{r} {r} 0 0 1 {300 + r} {560 - r} V600Z" fill="{mix(c, "#1e1418", i * .14)}"/>')
    b.append(f'<circle cx="{rnd.randint(110, 160)}" cy="120" r="30" fill="{mix(c, "#fff8e8", .6)}"/>')
    return wrap("", "".join(b), .1)


def dots(c, rnd):
    bg = mix(c, "#0c0c10", .55)
    b = [f'<rect width="600" height="600" fill="{bg}"/>']
    for y in range(6):
        for x in range(6):
            r = 14 + 26 * (0.5 + 0.5 * math.sin((x + y) * 0.9 + rnd.random()))
            b.append(f'<circle cx="{60 + x * 96}" cy="{60 + y * 96}" r="{r:.0f}" fill="{mix(c, "#ffe9d6", (x + y) / 14)}"/>')
    return wrap("", "".join(b), .12)


def rings(c, rnd):
    b = [f'<rect width="600" height="600" fill="{mix(c, "#f6efe4", .6)}"/>']
    cx, cy = rnd.randint(250, 350), rnd.randint(260, 340)
    for i in range(8, 0, -1):
        b.append(f'<circle cx="{cx}" cy="{cy}" r="{i * 34}" fill="{mix(c, "#181216" if i % 2 else "#fff6ea", .25 + (8 - i) * .06)}"/>')
    return wrap("", "".join(b), .1)


def stack(c, rnd):
    b = [f'<rect width="600" height="600" fill="{mix(c, "#efe8dc", .75)}"/>']
    y = 470
    for i in range(5):
        w = rnd.randint(260, 420)
        h = rnd.randint(54, 80)
        x = 300 - w / 2 + rnd.randint(-40, 40)
        b.append(f'<rect x="{x:.0f}" y="{y - h}" width="{w}" height="{h}" rx="6" fill="{mix(c, "#141012", i * .15)}"/>')
        y -= h + 10
    b.append(f'<rect y="470" width="600" height="130" fill="{mix(c, "#141012", .55)}"/>')
    return wrap("", "".join(b), .1)


def stripes(c, rnd):
    b = [f'<rect width="600" height="600" fill="{mix(c, "#f2ede6", .7)}"/>']
    n = rnd.randint(7, 10)
    w = 600 / n
    for i in range(n):
        if i % 2:
            b.append(f'<rect x="{i * w:.1f}" width="{w:.1f}" height="600" fill="{mix(c, "#141418", .1 + (i / n) * .5)}"/>')
    b.append(f'<circle cx="300" cy="300" r="{rnd.randint(90, 130)}" fill="{mix(c, "#fff6ea", .75)}"/>')
    return wrap("", "".join(b), .1)


MOTIF = {"sun": sun, "waves": waves, "hills": hills, "arches": arches, "dots": dots, "rings": rings, "stack": stack,
         "stripes": stripes}

if __name__ == "__main__":
    for i, (key, (colour, _maker, _title, motif)) in enumerate(MORE.items()):
        (OUT / f"{key}.svg").write_text(MOTIF[motif](colour, random.Random(100 + i)), encoding="utf-8")
    print("wrote", len(MORE), "covers to", OUT)
