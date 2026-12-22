#!/usr/bin/env python3
"""The logo rules of MetroLoopLogoGuardTest, runnable without Gradle, on any copy of the repo (T95).

    python scripts/metroloop/check_logo.py [repo-root]     prints each broken rule; exit 1 if any

The Kotlin test is the one that runs in the gate; this twin exists so the rules can be tried against a deliberately broken
copy (scripts/metroloop/check_logo_selftest.py does that). Keep both in step.
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import logo_svg as sv  # noqa: E402

REMOVED = re.compile(
    r"aurum|arctic_haze|haze_dark|haze_light|leap_dark|leap_light|lavender_leap|metromallow|pride_aurora|pride_special|"
    r"pride_spectrum|kaye_static|zenith|train_black|train_white|gradient_dark|gradient_light|ic_launcher_gradient|"
    r"(?<![A-Za-z0-9_])app_icon_|appearance_app_icon_credit|ic_launcher_foreground|ic_launcher_monochrome",
    re.I,
)
ANDROID_SOURCE_SETS = ["androidApp/src/" + s for s in ("main", "debug", "standardRelease", "sentry", "foss", "benchmark")] + ["shared/src/androidMain"]
OTHER_ROOTS = [
    "shared/src/commonMain/kotlin",
    "shared/src/iosMain",
    "shared/src/commonMain/composeResources/values",
    "shared/src/commonMain/composeResources/drawable",
    "iosApp",
]
EXTENSIONS = {".kt", ".xml", ".swift", ".pbxproj", ".json", ".plist"}


def scanned(root: Path):
    for rel in ANDROID_SOURCE_SETS + OTHER_ROOTS:
        base = root / rel
        if base.is_dir():
            for f in base.rglob("*"):
                if f.is_file() and "build" not in f.relative_to(root).parts and f.suffix in EXTENSIONS:
                    yield f


def holes_problem(d: str, fill_type: str | None, name: str) -> str | None:
    """None if the path is an outline with real holes: later subpaths wound opposite to the first (or evenOdd) and inside it."""
    subs = sv.parse_path(re.sub(r"([MCLZ])", r" \1 ", d))
    if len(subs) < 2:
        return f"{name}: one subpath only, so nothing is cut out"
    areas = [sv.signed_area(s) for s in subs]
    ob = sv.bounds([subs[0]])
    for sub, area in zip(subs[1:], areas[1:]):
        b = sv.bounds([sub])
        if not (b[0] >= ob[0] and b[1] >= ob[1] and b[2] <= ob[2] and b[3] <= ob[3]):
            return f"{name}: a hole lies outside the body"
        if fill_type != "evenOdd" and area * areas[0] > 0:
            return f"{name}: a hole is wound the same way as the body and fills in under the non-zero rule"
    return None


def check(root: Path) -> list[str]:
    problems: list[str] = []
    res = root / "androidApp/src/main/res"
    config = json.loads((root / "branding/logo/logo.json").read_text(encoding="utf-8"))
    choices = config["choices"]
    default_id = config["defaultChoice"]
    legacy = config["legacyAliases"]
    manifest = (root / "androidApp/src/main/AndroidManifest.xml").read_text(encoding="utf-8")

    # 1. no Metrolist icon name anywhere in any Android source set (or shared and iOS code)
    for f in scanned(root):
        text = re.sub(r"MainActivity[A-Za-z]+", "", f.read_text(encoding="utf-8", errors="ignore"))
        # T128: BitChord backups name the app that wrote them, and Zenith is one of those apps, not an icon.
        text = text.replace('"tunetable", "zenith" -> version == 1', "")
        for m in REMOVED.finditer(text):
            problems.append(f"{f.relative_to(root)}: names a Metrolist icon ({m.group(0)})")
            break
        if REMOVED.search(f.name):
            problems.append(f"{f.relative_to(root)}: file name is a Metrolist icon")
    for f in (root / "androidApp/src").rglob("*"):
        if f.is_file() and "build" not in f.relative_to(root).parts and REMOVED.search(f.name):
            problems.append(f"{f.relative_to(root)}: file name is a Metrolist icon")

    # 2. every drawable or mipmap reference in the launcher files resolves
    def exists(kind: str, name: str) -> bool:
        return any((d / f"{name}{ext}").is_file() for d in res.glob(f"{kind}*") for ext in (".xml", ".png", ".webp"))

    for f in sorted(res.glob("mipmap-anydpi*/*.xml")):
        for kind, name in re.findall(r"@(drawable|mipmap)/(\w+)", f.read_text(encoding="utf-8")):
            if not exists(kind, name):
                problems.append(f"{f.relative_to(root)}: points at @{kind}/{name}, which does not exist")

    # 3. default icon files, per-choice parts, aliases
    by_slug = {c["slug"]: c for c in choices}
    default = next(c for c in choices if c["id"] == default_id)
    for sub in ("mipmap-anydpi-v26", "mipmap-anydpi"):
        f = res / sub / "ic_launcher.xml"
        if not f.is_file():
            problems.append(f"{sub}/ic_launcher.xml is missing")
        elif f"logo_{default['slug']}_" not in f.read_text(encoding="utf-8"):
            problems.append(f"{sub}/ic_launcher.xml does not use the default choice ({default_id})")
    props = (root / "metroloop.properties").read_text(encoding="utf-8")
    if "iconResource=mipmap/ic_launcher" not in props:
        problems.append("metroloop.properties: iconResource is not mipmap/ic_launcher")
    alias_re = re.compile(r"<activity-alias(.*?)>", re.S)
    found = {}
    for m in alias_re.finditer(manifest):
        attrs = dict(re.findall(r'android:(\w+)="([^"]*)"', m.group(1)))
        found[attrs["name"].lstrip(".")] = attrs
    expected = [c["alias"] for c in choices] + legacy
    if sorted(found) != sorted(expected):
        problems.append(f"manifest aliases differ from logo.json: {sorted(set(found) ^ set(expected))}")
    for c in choices:
        a = found.get(c["alias"])
        if a is None:
            continue
        want_icon = "${appIcon}" if c["id"] == default_id else f"@mipmap/ic_launcher_{c['slug']}"
        if a.get("icon") != want_icon:
            problems.append(f"alias {c['alias']}: icon is {a.get('icon')}, expected {want_icon}")
        if a.get("enabled") != ("true" if c["id"] == default_id else "false"):
            problems.append(f"alias {c['alias']}: wrong android:enabled")
        v26 = res / "mipmap-anydpi-v26" / f"ic_launcher_{c['slug']}.xml"
        if not v26.is_file() or not (res / "mipmap-anydpi" / f"ic_launcher_{c['slug']}.xml").is_file():
            problems.append(f"{c['id']}: mipmap files missing")
            continue
        for layer in ("background", "foreground", "monochrome"):
            m = re.search(rf'<{layer} android:drawable="@drawable/(\w+)"', v26.read_text(encoding="utf-8"))
            if not m or not exists("drawable", m.group(1)):
                problems.append(f"{c['id']}: no {layer} drawable")
    for name in legacy:
        a = found.get(name)
        if a and (a.get("enabled") != "false" or a.get("icon") != "${appIcon}"):
            problems.append(f"legacy alias {name} must start disabled and show ${{appIcon}}")
    if sum(1 for a in found.values() if a.get("enabled") == "true") != 1:
        problems.append("exactly one alias must start enabled")
    if manifest.count("android.intent.category.LAUNCHER") != len(expected):
        problems.append("every alias must carry the LAUNCHER category")

    # 4. the one-colour icons really have holes
    for name in ("logo_monochrome", "logo_mark_monochrome", "ic_notification"):
        f = res / "drawable" / f"{name}.xml"
        text = f.read_text(encoding="utf-8")
        m = re.search(r'android:pathData="([^"]+)"', text)
        ft = re.search(r'android:fillType="(\w+)"', text)
        problem = holes_problem(m.group(1), ft.group(1) if ft else None, name) if m else f"{name}: no path"
        if problem:
            problems.append(problem)
    # 5. every colour literal in a resource folder has 3, 4, 6 or 8 hex digits (aapt2 refuses the rest)
    literal = re.compile(r"(?<=[\"'>])#([0-9A-Za-z]*)(?=[\"'<])")
    for f in sorted((root / "androidApp/src").glob("*/res/**/*.xml")):
        for m in literal.finditer(f.read_text(encoding="utf-8", errors="ignore")):
            if len(m.group(1)) not in (3, 4, 6, 8) or not re.fullmatch(r"[0-9A-Fa-f]+", m.group(1)):
                problems.append(f"{f.relative_to(root)}: bad colour #{m.group(1)}")
    return problems


if __name__ == "__main__":
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    found = check(root)
    print("\n".join(found) if found else "logo rules: ok")
    sys.exit(1 if found else 0)
