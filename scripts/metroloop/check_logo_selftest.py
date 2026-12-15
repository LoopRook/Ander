#!/usr/bin/env python3
"""Shows that every logo rule fails when it should: makes a scratch copy of the repo parts the rules read, breaks it one way at
a time, and expects check_logo.py (or generate_logo.py --check) to complain. Nothing in the real repo is touched.

    python scripts/metroloop/check_logo_selftest.py [scratch-folder]
"""

from __future__ import annotations

import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
import logo_svg as sv  # noqa: E402


def copy_repo(dest: Path) -> None:
    ignore = shutil.ignore_patterns("build", "values-*", "*.png", "*.webp", "*.jpg", "*.ttf", "*.otf")
    for rel in ("androidApp/src", "shared/src/androidMain", "shared/src/commonMain/kotlin", "shared/src/iosMain", "iosApp", "branding", "scripts/metroloop"):
        if (ROOT / rel).is_dir():
            shutil.copytree(ROOT / rel, dest / rel, ignore=ignore)
    for rel in ("metroloop.properties",):
        shutil.copy(ROOT / rel, dest / rel)
    (dest / "shared/src/commonMain/composeResources").mkdir(parents=True, exist_ok=True)
    for sub in ("values", "drawable"):
        shutil.copytree(ROOT / "shared/src/commonMain/composeResources" / sub, dest / "shared/src/commonMain/composeResources" / sub, ignore=ignore)


def run(dest: Path, tool: str, *args: str) -> tuple[int, str]:
    p = subprocess.run([sys.executable, str(dest / "scripts/metroloop" / tool), *args], capture_output=True, text=True)
    return p.returncode, p.stdout + p.stderr


def put(dest: Path, rel: str, text: str) -> None:
    f = dest / rel
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(text, encoding="utf-8")


def edit(dest: Path, rel: str, old: str, new: str) -> None:
    f = dest / rel
    t = f.read_text(encoding="utf-8")
    assert old in t, (rel, old)
    f.write_text(t.replace(old, new, 1), encoding="utf-8")


RES = "androidApp/src/main/res"
MANIFEST = "androidApp/src/main/AndroidManifest.xml"


def same_winding_path(dest: Path) -> str:
    subs = sv.parse_path(re.search(r'pathData="([^"]+)"', (dest / RES / "drawable/logo_monochrome.xml").read_text(encoding="utf-8")).group(1).replace("M", " M").replace("C", " C").replace("Z", " Z"))
    outer = sv.signed_area(subs[0])
    fixed = [subs[0]] + [sv.reverse(s) if sv.signed_area(s) * outer < 0 else s for s in subs[1:]]
    return sv.path_data(fixed)


def main() -> int:
    base = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(tempfile.mkdtemp(prefix="logo_selftest_"))
    cases = [
        ("old gradient icon file in the debug source set", lambda d: put(d, "androidApp/src/debug/res/drawable/app_icon_gradient_full.xml", "<x/>")),
        ("app_icon_train_monochrome named in izzy code", lambda d: put(d, "androidApp/src/izzy/kotlin/X.kt", "val a = R.drawable.app_icon_train_monochrome\n")),
        ("ic_launcher_foreground named in shared androidMain", lambda d: put(d, "shared/src/androidMain/kotlin/Y.kt", "val a = \"ic_launcher_foreground\"\n")),
        ("old ic_launcher_monochrome.xml file back", lambda d: put(d, f"{RES}/drawable/ic_launcher_monochrome.xml", "<vector/>")),
        ("old Metrolist alias icon in a release manifest-side Kotlin file", lambda d: put(d, "androidApp/src/release/kotlin/Z.kt", "val a = \"aurum_dark\"\n")),
        ("default mipmap-anydpi-v26/ic_launcher.xml missing", lambda d: (d / RES / "mipmap-anydpi-v26/ic_launcher.xml").unlink()),
        ("default mipmap-anydpi/ic_launcher.xml points at a missing drawable", lambda d: edit(d, f"{RES}/mipmap-anydpi/ic_launcher.xml", "logo_red_at_night_legacy", "logo_gone_legacy")),
        ("a choice's adaptive icon lacks its foreground file", lambda d: (d / RES / "drawable/logo_blue_foreground.xml").unlink()),
        ("alias android:icon points at a missing mipmap", lambda d: edit(d, MANIFEST, "@mipmap/ic_launcher_lilac", "@mipmap/ic_launcher_gone")),
        ("a legacy alias removed from the manifest", lambda d: edit(d, MANIFEST, 'android:name=".MainActivityAurumDark"', 'android:name=".MainActivityOther"')),
        ("eye holes wound like the body (fill in under non-zero)", lambda d: edit(d, f"{RES}/drawable/logo_monochrome.xml", re.search(r'pathData="([^"]+)"', (d / RES / "drawable/logo_monochrome.xml").read_text(encoding="utf-8")).group(1), same_winding_path(d))),
        ("themed icon with one subpath only (no holes at all)", lambda d: edit(d, f"{RES}/drawable/logo_monochrome.xml", re.search(r'pathData="([^"]+)"', (d / RES / "drawable/logo_monochrome.xml").read_text(encoding="utf-8")).group(1), re.search(r'pathData="([^"]+)"', (d / RES / "drawable/logo_monochrome.xml").read_text(encoding="utf-8")).group(1).split("Z")[0] + "Z")),
    ]
    failures = 0
    d0 = base / "baseline"
    copy_repo(d0)
    rc, out = run(d0, "check_logo.py", str(d0))
    print(("ok  " if rc == 0 else "BAD ") + "baseline copy passes:", out.strip().splitlines()[-1])
    failures += rc != 0
    for i, (name, mutate) in enumerate(cases):
        d = base / f"case{i}"
        copy_repo(d)
        mutate(d)
        rc, out = run(d, "check_logo.py", str(d))
        print(("ok  " if rc == 1 else "BAD ") + f"rule fires: {name}  ->  {out.strip().splitlines()[0][:110] if out.strip() else ''}")
        failures += rc != 1
    # generator: the safe-zone check
    gens = [
        ("a rectangle far from the middle in one-colour.svg", "branding/logo/source/one-colour.svg", "</svg>", '<rect fill="#000" x="0" y="0" width="1024" height="1024"/></svg>'),
        ("a rectangle in foreground.svg", "branding/logo/source/foreground.svg", "</svg>", '<rect fill="#F2485C" width="1024" height="1024"/></svg>'),
        ("background.svg without a covering rectangle", "branding/logo/source/background.svg", '<rect width="1024" height="1024"', '<rect width="100" height="100"'),
    ]
    for j, (name, rel, old, new) in enumerate(gens):
        d = base / f"gen{j}"
        copy_repo(d)
        edit(d, rel, old, new)
        rc, out = run(d, "generate_logo.py", "--check")
        print(("ok  " if rc != 0 else "BAD ") + f"generator stops: {name}  ->  {out.strip().splitlines()[-1][:110]}")
        failures += rc == 0
    print("selftest:", "all rules fire" if not failures else f"{failures} problem(s)")
    print("scratch copies in", base)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
