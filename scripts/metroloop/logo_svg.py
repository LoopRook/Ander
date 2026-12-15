"""Small SVG and vector-drawable helpers for the logo scripts. Standard library only.

The logo SVGs use filled paths made of absolute M, C, L and Z commands and plain rects. Anything else makes the parser stop,
so a redrawn logo that uses other commands is reported instead of being converted wrongly.
"""

from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

SVG_NS = "{http://www.w3.org/2000/svg}"
TOKEN = re.compile(r"[MCLZmclz]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")
Point = tuple[float, float]


@dataclass
class Segment:
    kind: str  # "L" or "C"
    points: list[Point]  # L: [end]; C: [control1, control2, end]


@dataclass
class Subpath:
    start: Point
    segments: list[Segment]

    @property
    def end(self) -> Point:
        return self.segments[-1].points[-1] if self.segments else self.start


@dataclass
class SvgPath:
    color: str  # "#RRGGBB"
    subpaths: list[Subpath]


@dataclass
class SvgRect:
    color: str
    width: float
    height: float


@dataclass
class Svg:
    width: float
    height: float
    viewbox: tuple[float, float, float, float]
    shapes: list  # SvgPath | SvgRect, in drawing order


def fmt(value: float) -> str:
    text = f"{value:.2f}".rstrip("0").rstrip(".")
    return "0" if text in ("", "-0") else text


def parse_path(d: str) -> list[Subpath]:
    tokens = TOKEN.findall(d)
    subpaths: list[Subpath] = []
    current: Subpath | None = None
    i = 0
    command = ""
    while i < len(tokens):
        if tokens[i].isalpha():
            command = tokens[i]
            i += 1
            if command in "mclz":
                raise ValueError(f"relative path command '{command}' is not supported; save the SVG with absolute coordinates")
            if command == "Z":
                current = None
                continue
        if command == "M":
            current = Subpath((float(tokens[i]), float(tokens[i + 1])), [])
            subpaths.append(current)
            i += 2
            command = "L"  # extra pairs after M are implicit lines
        elif command == "L" and current is not None:
            current.segments.append(Segment("L", [(float(tokens[i]), float(tokens[i + 1]))]))
            i += 2
        elif command == "C" and current is not None:
            values = [float(t) for t in tokens[i : i + 6]]
            current.segments.append(Segment("C", [(values[0], values[1]), (values[2], values[3]), (values[4], values[5])]))
            i += 6
        else:
            raise ValueError(f"unsupported path command '{command}'")
    return subpaths


def path_data(
    subpaths: list[Subpath],
    dx: float = 0.0,
    dy: float = 0.0,
    scale: float = 1.0,
    ox: float = 0.0,
    oy: float = 0.0,
) -> str:
    """Path data with every point moved to (point - (dx, dy)) * scale + (ox, oy)."""

    def p(pt: Point) -> str:
        return f"{fmt((pt[0] - dx) * scale + ox)},{fmt((pt[1] - dy) * scale + oy)}"

    parts = []
    for sub in subpaths:
        parts.append("M" + p(sub.start))
        for seg in sub.segments:
            parts.append(seg.kind + " ".join(p(pt) for pt in seg.points))
        parts.append("Z")
    return "".join(parts)


def flatten(sub: Subpath, steps: int = 16) -> list[Point]:
    pts = [sub.start]
    cur = sub.start
    for seg in sub.segments:
        if seg.kind == "L":
            cur = seg.points[0]
            pts.append(cur)
        else:
            (x1, y1), (x2, y2), (x3, y3) = seg.points
            x0, y0 = cur
            for k in range(1, steps + 1):
                t = k / steps
                u = 1 - t
                pts.append(
                    (
                        u**3 * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t**3 * x3,
                        u**3 * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t**3 * y3,
                    )
                )
            cur = (x3, y3)
    return pts


def signed_area(sub: Subpath) -> float:
    pts = flatten(sub)
    return sum(pts[i][0] * pts[(i + 1) % len(pts)][1] - pts[(i + 1) % len(pts)][0] * pts[i][1] for i in range(len(pts))) / 2


def reverse(sub: Subpath) -> Subpath:
    ends = [sub.start] + [seg.points[-1] for seg in sub.segments]
    out: list[Segment] = []
    for i in range(len(sub.segments) - 1, -1, -1):
        seg = sub.segments[i]
        target = ends[i]
        if seg.kind == "L":
            out.append(Segment("L", [target]))
        else:
            c1, c2, _ = seg.points
            out.append(Segment("C", [c2, c1, target]))
    return Subpath(ends[-1], out)


def holes_wound_opposite(subpaths: list[Subpath]) -> list[Subpath]:
    """Return the subpaths with every later subpath wound opposite to the first, so a non-zero fill leaves holes.

    Android and Compose differ in how they treat fill rules; opposite winding gives the same picture in all of them.
    """
    outer = signed_area(subpaths[0])
    result = [subpaths[0]]
    for sub in subpaths[1:]:
        result.append(reverse(sub) if signed_area(sub) * outer > 0 else sub)
    return result


def bounds(subpaths: list[Subpath]) -> tuple[float, float, float, float]:
    pts = [pt for sub in subpaths for pt in flatten(sub)]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    return min(xs), min(ys), max(xs), max(ys)


def read_svg(path: Path) -> Svg:
    root = ET.parse(path).getroot()
    vb = tuple(float(v) for v in root.attrib.get("viewBox", f"0 0 {root.attrib['width']} {root.attrib['height']}").split())
    shapes: list = []
    for el in root:
        tag = el.tag.replace(SVG_NS, "")
        fill = el.attrib.get("fill", "").upper()
        if tag == "path":
            if len(fill) == 4:  # #RGB
                fill = "#" + "".join(c * 2 for c in fill[1:])
            shapes.append(SvgPath(fill, parse_path(el.attrib["d"])))
        elif tag == "rect":
            shapes.append(SvgRect(fill, float(el.attrib["width"]), float(el.attrib["height"])))
        else:
            raise ValueError(f"{path}: unsupported element <{tag}>")
    return Svg(float(root.attrib.get("width", vb[2])), float(root.attrib.get("height", vb[3])), vb, shapes)  # type: ignore[arg-type]


def argb(color: str) -> str:
    return "#FF" + color[1:].upper()


def recolor(svg: Svg, mapping: dict[str, str]) -> Svg:
    """Copy of `svg` with every fill replaced through `mapping` (source colour to new colour); an unknown colour stops the run."""
    shapes = []
    for shape in svg.shapes:
        if shape.color not in mapping:
            raise ValueError(f"colour {shape.color} is not one of the source palette colours {sorted(mapping)}")
        if isinstance(shape, SvgRect):
            shapes.append(SvgRect(mapping[shape.color], shape.width, shape.height))
        else:
            shapes.append(SvgPath(mapping[shape.color], shape.subpaths))
    return Svg(svg.width, svg.height, svg.viewbox, shapes)
