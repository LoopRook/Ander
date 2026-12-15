"""PNG pictures of the logo for the places that cannot take a vector: the iOS app icons, the Play Store and F-Droid icon.

Run through `generate_logo.py --rasters` (needs Pillow and numpy). Draws icon.svg of each choice, full square.
"""

from __future__ import annotations

import json
import re
import shutil
from pathlib import Path

import numpy as np
from PIL import Image

import logo_proof as proof
import logo_svg as sv

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "branding" / "logo"
SS = 4


def render_icon(choice: dict, source_palette: dict, size: int) -> Image.Image:
    svg = sv.read_svg(SRC / "source" / "icon.svg")
    roles = {v.upper(): k for k, v in source_palette.items()}
    svg = sv.recolor(svg, {colour: choice["palette"][role].upper() for colour, role in roles.items()})
    big = size * SS
    canvas = np.zeros((big, big, 4), dtype=np.float32)
    k = big / svg.viewbox[2]
    for shape in svg.shapes:
        if isinstance(shape, sv.SvgRect):
            canvas[..., :3] = proof.parse_color(sv.argb(shape.color))[:3]
            canvas[..., 3] = 255
        else:
            proof.fill_nonzero(canvas, [sv.flatten(s, 24) for s in shape.subpaths], proof.parse_color(sv.argb(shape.color)), k, 0, 0, 0, 0)
    return Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8)).resize((size, size), Image.LANCZOS)


def write_all() -> list[Path]:
    config = json.loads((SRC / "logo.json").read_text(encoding="utf-8"))
    written: list[Path] = []
    default = next(c for c in config["choices"] if c["id"] == config["defaultChoice"])
    for target, size in (
        (ROOT / "assets" / "ic_launcher-playstore.png", 512),
        (ROOT / "fastlane" / "metadata" / "android" / "en-US" / "images" / "icon.png", 512),
    ):
        render_icon(default, config["sourcePalette"], size).save(target)
        written.append(target)

    catalog = ROOT / "iosApp" / "Assets.xcassets"
    contents = (catalog / "AppIcon.appiconset" / "Contents.json").read_text(encoding="utf-8")
    wanted = {"AppIcon.appiconset"} | {f"{c['id']}.appiconset" for c in config["choices"] if c["id"] != default["id"]}
    for old in catalog.glob("*.appiconset"):
        if old.name not in wanted:
            shutil.rmtree(old)
    for choice in config["choices"]:
        name = "AppIcon.appiconset" if choice["id"] == default["id"] else f"{choice['id']}.appiconset"
        folder = catalog / name
        folder.mkdir(exist_ok=True)
        # iOS wants an opaque 1024 square.
        render_icon(choice, config["sourcePalette"], 1024).convert("RGB").save(folder / "AppIcon.png")
        (folder / "Contents.json").write_text(contents, encoding="utf-8", newline="\n")
        written.append(folder / "AppIcon.png")

    # The Xcode project lists the alternate icon sets by name.
    pbx = ROOT / "iosApp" / "iosApp.xcodeproj" / "project.pbxproj"
    text = pbx.read_text(encoding="utf-8")
    names = ",\n".join(f'\t\t\t\t\t"{c["id"]}"' for c in config["choices"] if c["id"] != default["id"])
    text = re.sub(
        r"(ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES = \(\n).*?(\n\t\t\t\t\);)",
        lambda m: m.group(1) + names + "," + m.group(2),
        text,
        flags=re.S,
    )
    pbx.write_text(text, encoding="utf-8", newline="\n")
    return written
