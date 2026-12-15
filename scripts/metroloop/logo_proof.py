#!/usr/bin/env python3
"""Draw the finished Android drawables (not the SVGs) to pictures, next to the owner's reference renders (T95).

    python scripts/metroloop/logo_proof.py --out C:/dev/scratch/t95 [--reference <renders/night-red folder>]

It reads androidApp/src/main/res (vector drawables, adaptive icons, layer lists), so what it shows is what the app
draws. Needs Pillow and numpy (the proof is a review aid; the app build does not use it). Shapes drawn: circle,
squircle, rounded square, at 48, 96 and 192 px; the themed icon light and dark; the notification at 24 px on white and
black; all eight choices.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "androidApp" / "src" / "main" / "res"
ANDROID = "{http://schemas.android.com/apk/res/android}"
SS = 4  # supersampling


def attr(el: ET.Element, name: str, default: str | None = None) -> str | None:
    return el.attrib.get(ANDROID + name, default)


def number(text: str) -> float:
    return float(re.sub(r"[a-z]+$", "", text))


def parse_color(text: str) -> tuple[int, int, int, int]:
    h = text.lstrip("#")
    if len(h) == 6:
        h = "FF" + h
    a, r, g, b = (int(h[i : i + 2], 16) for i in (0, 2, 4, 6))
    return r, g, b, a


def path_subpaths(d: str) -> list[list[tuple[float, float]]]:
    """Flattened subpaths of Android pathData (M C L H V Z, either case)."""
    tokens = re.findall(r"[A-Za-z]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?", d)
    out: list[list[tuple[float, float]]] = []
    cur: list[tuple[float, float]] = []
    x = y = sx = sy = 0.0
    i = 0
    cmd = ""

    def num() -> float:
        nonlocal i
        i += 1
        return float(tokens[i - 1])

    while i < len(tokens):
        if tokens[i].isalpha():
            cmd = tokens[i]
            i += 1
            if cmd in "Zz":
                if cur:
                    out.append(cur)
                cur = []
                x, y = sx, sy
                continue
        rel = cmd.islower()
        c = cmd.upper()
        if c == "M":
            if cur:
                out.append(cur)
            nx, ny = num(), num()
            x, y = (x + nx, y + ny) if rel else (nx, ny)
            sx, sy = x, y
            cur = [(x, y)]
            cmd = "l" if rel else "L"
        elif c == "L":
            nx, ny = num(), num()
            x, y = (x + nx, y + ny) if rel else (nx, ny)
            cur.append((x, y))
        elif c == "H":
            nx = num()
            x = x + nx if rel else nx
            cur.append((x, y))
        elif c == "V":
            ny = num()
            y = y + ny if rel else ny
            cur.append((x, y))
        elif c == "C":
            v = [num() for _ in range(6)]
            if rel:
                v = [v[0] + x, v[1] + y, v[2] + x, v[3] + y, v[4] + x, v[5] + y]
            for k in range(1, 17):
                t = k / 16
                u = 1 - t
                cur.append(
                    (
                        u**3 * x + 3 * u * u * t * v[0] + 3 * u * t * t * v[2] + t**3 * v[4],
                        u**3 * y + 3 * u * u * t * v[1] + 3 * u * t * t * v[3] + t**3 * v[5],
                    )
                )
            x, y = v[4], v[5]
        else:
            raise ValueError(f"path command {cmd} not supported by the proof renderer")
    if cur:
        out.append(cur)
    return out


def fill_nonzero(canvas: np.ndarray, subpaths, color, scale: float, ox: float, oy: float, tx: float, ty: float) -> None:
    """Paint subpaths with the non-zero rule onto an RGBA float canvas (premultiplied compositing by hand)."""
    h, w = canvas.shape[:2]
    winding = np.zeros((h, w), dtype=np.int16)
    for pts in subpaths:
        poly = [((px + tx) * scale + ox, (py + ty) * scale + oy) for px, py in pts]
        area = sum(poly[k][0] * poly[(k + 1) % len(poly)][1] - poly[(k + 1) % len(poly)][0] * poly[k][1] for k in range(len(poly)))
        mask = Image.new("L", (w, h), 0)
        ImageDraw.Draw(mask).polygon(poly, fill=1)
        winding += np.asarray(mask, dtype=np.int16) * (1 if area > 0 else -1)
    cover = (winding != 0).astype(np.float32) * (color[3] / 255)
    for ch in range(3):
        canvas[..., ch] = canvas[..., ch] * (1 - cover) + color[ch] * cover
    canvas[..., 3] = canvas[..., 3] * (1 - cover) + 255 * cover


def draw_drawable(name: str, size_px: int, canvas: np.ndarray | None = None, tint=None, qualifier: str = "") -> np.ndarray:
    """Draw @drawable/<name> (vector or layer-list) at size_px x size_px (the drawable's own width fills it)."""
    path = RES / "drawable" / f"{name}.xml"
    root = ET.parse(path).getroot()
    if canvas is None:
        canvas = np.zeros((size_px, size_px, 4), dtype=np.float32)
    if root.tag != "vector":
        raise ValueError(f"{name}: only vector drawables are drawn here")
    vw, vh = number(attr(root, "viewportWidth")), number(attr(root, "viewportHeight"))
    scale = size_px / vw
    walk(root, canvas, scale, 0.0, 0.0, 0.0, 0.0, tint)
    return canvas


def walk(el, canvas, scale, ox, oy, tx, ty, tint) -> None:
    for child in el:
        if child.tag == "group":
            walk(child, canvas, scale, ox, oy, tx + number(attr(child, "translateX", "0")), ty + number(attr(child, "translateY", "0")), tint)
        elif child.tag == "path":
            color = tint or parse_color(attr(child, "fillColor"))
            if tint is not None:
                color = (*tint[:3], int(parse_color(attr(child, "fillColor"))[3] * tint[3] / 255))
            fill_nonzero(canvas, path_subpaths(attr(child, "pathData")), color, scale, ox, oy, tx, ty)


def adaptive_layers(mipmap: str) -> dict[str, str]:
    root = ET.parse(RES / "mipmap-anydpi-v26" / f"{mipmap}.xml").getroot()
    return {el.tag: attr(el, "drawable").split("/")[-1] for el in root}


def render_adaptive(slug: str, px: int, shape: str, mode: str = "color", theme: str = "light") -> Image.Image:
    """The visible 72 dp of the adaptive icon, px wide, cut to `shape` (circle, squircle, rounded)."""
    layers = adaptive_layers(f"ic_launcher_{slug}")
    canvas_px = round(px * 108 / 72)
    canvas = np.zeros((canvas_px, canvas_px, 4), dtype=np.float32)
    # Render at SS x for smooth edges, then reduce.
    big = canvas_px * SS
    canvas = np.zeros((big, big, 4), dtype=np.float32)
    if mode == "color":
        draw_drawable(layers["background"], big, canvas)
        draw_drawable(layers["foreground"], big, canvas)
    else:
        bg, fg = ((0xDC, 0xE1, 0xFF), (0x1A, 0x2B, 0x6B)) if theme == "light" else ((0x2F, 0x45, 0x78), (0xDC, 0xE1, 0xFF))
        canvas[..., :3] = bg
        canvas[..., 3] = 255
        draw_drawable(layers["monochrome"], big, canvas, tint=(*fg, 255))
    inset = (big - px * SS) // 2
    crop = canvas[inset : inset + px * SS, inset : inset + px * SS]
    img = Image.fromarray(np.clip(crop, 0, 255).astype(np.uint8))
    mask = Image.new("L", img.size, 0)
    d = ImageDraw.Draw(mask)
    n = px * SS
    if shape == "circle":
        d.ellipse([0, 0, n - 1, n - 1], fill=255)
    elif shape == "rounded":
        d.rounded_rectangle([0, 0, n - 1, n - 1], radius=int(n * 0.22), fill=255)
    else:  # squircle: |x|^5 + |y|^5 <= 1
        ax = np.linspace(-1, 1, n)
        xx, yy = np.meshgrid(ax, ax)
        mask = Image.fromarray(((np.abs(xx) ** 5 + np.abs(yy) ** 5) <= 1).astype(np.uint8) * 255)
    img.putalpha(mask)
    return img.resize((px, px), Image.LANCZOS)


def on(bg, img: Image.Image) -> Image.Image:
    out = Image.new("RGBA", img.size, bg)
    out.alpha_composite(img)
    return out


def label(img: Image.Image, text: str, color=(30, 30, 30)) -> Image.Image:
    out = Image.new("RGBA", (img.width, img.height + 16), (255, 255, 255, 255))
    out.alpha_composite(img, (0, 16))
    ImageDraw.Draw(out).text((2, 2), text, fill=color)
    return out


def row(images: list[Image.Image], gap: int = 8, bg=(255, 255, 255, 255)) -> Image.Image:
    w = sum(i.width for i in images) + gap * (len(images) + 1)
    h = max(i.height for i in images) + 2 * gap
    out = Image.new("RGBA", (w, h), bg)
    x = gap
    for i in images:
        out.alpha_composite(i, (x, gap))
        x += i.width + gap
    return out


def stack(images: list[Image.Image], gap: int = 8, bg=(255, 255, 255, 255)) -> Image.Image:
    w = max(i.width for i in images) + 2 * gap
    h = sum(i.height for i in images) + gap * (len(images) + 1)
    out = Image.new("RGBA", (w, h), bg)
    y = gap
    for i in images:
        out.alpha_composite(i, (gap, y))
        y += i.height + gap
    return out


def render_notification(px: int, fg, bg) -> Image.Image:
    big = px * 16
    canvas = np.zeros((big, big, 4), dtype=np.float32)
    draw_drawable("ic_notification", big, canvas, tint=(*fg, 255))
    img = Image.fromarray(canvas.astype(np.uint8)).resize((px, px), Image.LANCZOS)
    return on(bg, img)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--out", required=True, type=Path)
    ap.add_argument("--reference", type=Path, help="folder with the owner's finished renders (renders/night-red)")
    args = ap.parse_args()
    out: Path = args.out
    out.mkdir(parents=True, exist_ok=True)
    config = json.loads((ROOT / "branding" / "logo" / "logo.json").read_text(encoding="utf-8"))
    default = next(c for c in config["choices"] if c["id"] == config["defaultChoice"])
    slug = default["slug"]

    home = (0x7A, 0x84, 0x99, 255)
    # 1. launcher icon in three shapes at three sizes
    rows = []
    for shape in ("circle", "squircle", "rounded"):
        rows.append(label(row([on(home, render_adaptive(slug, px, shape)) for px in (48, 96, 192)], bg=home), f"app: {shape} 48/96/192"))
    mine = stack(rows)
    mine.save(out / "launcher_shapes.png")
    ref_note = ""
    if args.reference and (args.reference / "home-dark-96.png").exists():
        refs = [label(row([Image.open(args.reference / f"home-dark-{px}.png").convert("RGBA") for px in (48, 96, 192)]), "owner render: home-dark 48/96/192")]
        refs.append(label(row([Image.open(args.reference / f"home-light-{px}.png").convert("RGBA") for px in (48, 96, 192)]), "owner render: home-light"))
        side = row([mine, stack(refs)], gap=16)
        side.save(out / "launcher_vs_owner_render.png")
        ref_note = "launcher_vs_owner_render.png"

    # 2. themed monochrome light and dark
    themed = [
        label(row([render_adaptive(slug, px, "circle", "mono", th) for px in (48, 96, 192)]), f"themed {th}")
        for th in ("light", "dark")
    ]
    stack(themed).save(out / "themed_icons.png")

    # 3. notification icon at 24 px on white and black (and magnified 8x)
    parts = []
    for name, fg, bg in (("on white", (0, 0, 0), (255, 255, 255, 255)), ("on black", (255, 255, 255), (0, 0, 0, 255))):
        small = render_notification(24, fg, bg)
        parts.append(label(row([small, small.resize((192, 192), Image.NEAREST)], bg=bg), f"notification 24 px {name}, and 8x"))
    note = stack(parts)
    note.save(out / "notification_24.png")
    if args.reference and (args.reference / "one-colour-24.png").exists():
        ref = Image.open(args.reference / "one-colour-24.png").convert("RGBA")
        row([note, label(row([ref.resize((192, 192), Image.NEAREST)]), "owner render one-colour-24, 8x")], gap=16).save(
            out / "notification_vs_owner_render.png"
        )

    # 4. all eight choices (squircle, 96 px) with their names
    tiles = [label(on(home, render_adaptive(c["slug"], 96, "squircle")), c["id"].lower().replace("_", " ")[:16]) for c in config["choices"]]
    row(tiles).save(out / "all_choices.png")
    print("wrote", ", ".join(p.name for p in sorted(out.glob("*.png"))), ref_note)
    return 0


if __name__ == "__main__":
    sys.exit(main())
