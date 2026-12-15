#!/usr/bin/env python3
"""Replace the name "Metrolist" (and "MetroLoop") with "Ander" in every translated strings.xml.

Why a script: Metrolist's updates arrive every week and their translations still say Metrolist. Run this after
each upstream merge and commit the result.

    python -I scripts/metroloop/rebrand_translations.py            # rewrite the files
    python -I scripts/metroloop/rebrand_translations.py --check    # change nothing; exit 1 if a file would change

It changes only the text inside <string> and <item> elements of composeResources/values-*/ files. It never touches
keys, attributes, comments or the base English files (values/), which are edited by hand because each sentence needs
its own wording. Keys listed in metrolist-name-allowlist.txt keep the name. Running it twice changes nothing more.

A plain swap of the name reads wrongly in a few languages; those are fixed up below (see FIXUPS) and listed in
docs/metroloop/rebranding.md.
"""

import argparse
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
RESOURCES = REPO / "shared" / "src" / "commonMain" / "composeResources"
ALLOWLIST = HERE / "metrolist-name-allowlist.txt"

NAME = re.compile(r"metrolist|metroloop", re.IGNORECASE)
ELEMENT = re.compile(r"(<(?P<tag>string|item)(?![\w-])(?P<attrs>[^>]*)>)(?P<text>.*?)(</(?P=tag)>)", re.DOTALL)
KEY = re.compile(r'\bname="([^"]+)"')
# Scripts other than Latin that spell the name out in their own letters (found by searching every translation).
TRANSLITERATIONS = re.compile("مترولیست|मेट्रोलिस्ट")

# Language-specific repairs, applied after the swap. Each is (regex, replacement) on the already-swapped text.
FIXUPS = {
    # Finnish: the endings that were attached to "Metrolisti-" follow the vowels of "Ander" instead.
    "fi": [
        (r"Anderillä", "Anderilla"),
        (r"Anderistä", "Anderista"),
        (r"Anderissä", "Anderissa"),
    ],
    # Turkish: the ending after an apostrophe follows the last sound, and "r" is voiced.
    "tr": [
        (r"Ander([’'])te\b", r"Ander\1de"),
        (r"Ander([’'])ten\b", r"Ander\1den"),
    ],
    # Slovak: "Andere" is not a form of the name; say "in the app Ander", which is how the other strings talk.
    "sk": [(r"\b([Vv]) Andere\b", r"\1 aplikácii Ander"), (r"\b([Nn])a Andere\b", r"v aplikácii Ander")],
    # Swedish: "Anders" reads as the first name, and the compound needs a hyphen.
    "sv": [(r"Anders inställningar", "inställningarna för Ander"), (r"Andersäkerhetskopia", "Ander-säkerhetskopia")],
    # Hungarian: "az" before a vowel, and the accusative of a name ending in a consonant.
    "hu": [(r"\bA Ander", "Az Ander"), (r"\ba Ander", "az Ander"), (r"Anderet\b", "Andert")],
    # Elision before a vowel.
    "fr": [(r"\b([Dd])e Ander\b", r"\1’Ander")],
    "ca": [(r"\b([Dd])e Ander\b", r"\1’Ander"), (r"\bal Ander\b", "a Ander"), (r"\bAl Ander\b", "A Ander")],
}


def allowed_keys():
    """Lines are "key" (every language), "lang:key" (one language, e.g. pl:credits_creator_section) or "code: regex"
    (for the Kotlin literal test; ignored here)."""
    keys = set()
    for line in ALLOWLIST.read_text(encoding="utf-8").splitlines():
        line = line.split("#", 1)[0].strip()
        if line and not line.startswith("code:"):
            keys.add(line)
    return keys


# Left exactly as written: XML comments and web addresses (metrolist.cc, github.com/MetrolistGroup, ...).
PROTECTED = re.compile(r"(<!--.*?-->|https?://[^\s<\"]+|github\.com/MetrolistGroup[^\s<\",]*|(?:[\w-]+\.)*metrolist\.cc[^\s<\",]*)", re.DOTALL | re.IGNORECASE)


def swap(text, language):
    parts = PROTECTED.split(text)  # odd entries are the protected pieces
    for index in range(0, len(parts), 2):
        piece = TRANSLITERATIONS.sub("Ander", parts[index])
        piece = NAME.sub("Ander", piece)
        for pattern, replacement in FIXUPS.get(language, []):
            piece = re.sub(pattern, replacement, piece)
        parts[index] = piece
    return "".join(parts)


def self_test():
    """python -I scripts/metroloop/rebrand_translations.py --self-test"""
    assert swap("Open https://metrolist.cc/privacy in Metrolist", "en") == "Open https://metrolist.cc/privacy in Ander"
    assert swap("see github.com/MetrolistGroup/Metrolist, Metrolist", "en").endswith("Ander")
    assert "github.com/MetrolistGroup/Metrolist" in swap("see github.com/MetrolistGroup/Metrolist, Metrolist", "en")
    assert swap("a <!-- Metrolist note --> Metrolist", "en") == "a <!-- Metrolist note --> Ander"
    assert swap("Metrolist metrolist.cc/party", "en") == "Ander metrolist.cc/party"
    source = '<!-- Metrolist -->\n<string name="a">Metrolist <!-- c Metrolist --></string>\n<string name="b">Metrolist</string>'
    out, changed = rewrite(source, "en", {"b", "pl:b"})
    assert out == '<!-- Metrolist -->\n<string name="a">Ander <!-- c Metrolist --></string>\n<string name="b">Metrolist</string>', out
    assert changed == 1
    out, _ = rewrite('<string name="b">Metrolist</string>', "pl", {"pl:b"})
    assert out == '<string name="b">Metrolist</string>'
    assert swap("Hrať na Metroliste", "sk") == "Hrať v aplikácii Ander"
    assert swap("Ändra Metrolists inställningar", "sv") == "Ändra inställningarna för Ander"
    assert swap("Skapa Metrolistsäkerhetskopia", "sv") == "Skapa Ander-säkerhetskopia"
    print("self-test ok")


def rewrite(source, language, keep):
    """Returns the new text and the number of elements that changed. A plurals element has no text of its own, so
    its <item>s carry the parent's key: the nearest preceding <plurals name=...>."""
    changed = 0
    out = []
    pos = 0
    plural_key = None
    plural_spans = [(m.start(), m.end(), m.group(1)) for m in re.finditer(r'<plurals\b[^>]*\bname="([^"]+)"[^>]*>.*?</plurals>', source, re.DOTALL)]
    array_spans = [(m.start(), m.end(), m.group(1)) for m in re.finditer(r'<string-array\b[^>]*\bname="([^"]+)"[^>]*>.*?</string-array>', source, re.DOTALL)]
    for m in ELEMENT.finditer(source):
        key = None
        if m.group("tag") == "string":
            found = KEY.search(m.group("attrs"))
            key = found.group(1) if found else None
        else:
            for start, end, name in plural_spans + array_spans:
                if start <= m.start() < end:
                    key = name
        out.append(source[pos : m.start("text")])
        text = m.group("text")
        if key not in keep and f"{language}:{key}" not in keep and (NAME.search(text) or TRANSLITERATIONS.search(text)):
            new = swap(text, language)
            if new != text:
                changed += 1
            text = new
        out.append(text)
        pos = m.end("text")
    out.append(source[pos:])
    return "".join(out), changed


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="change nothing; exit 1 if any file would change")
    parser.add_argument("--self-test", action="store_true", help="check the script's own rules and exit")
    parser.add_argument("--resources", type=Path, default=RESOURCES)
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return 0

    keep = allowed_keys()
    total_files = total_strings = 0
    for path in sorted(args.resources.glob("values-*/*.xml")):
        language = path.parent.name[len("values-") :]
        # newline="" keeps each file's own line endings.
        with open(path, encoding="utf-8", newline="") as handle:
            source = handle.read()
        rewritten, changed = rewrite(source, language, keep)
        if changed:
            total_files += 1
            total_strings += changed
            print(f"{path.parent.name}/{path.name}: {changed}")
            if not args.check:
                with open(path, "w", encoding="utf-8", newline="") as handle:
                    handle.write(rewritten)
    print(f"{total_strings} strings in {total_files} files {'would change' if args.check else 'changed'}")
    return 1 if args.check and total_files else 0


if __name__ == "__main__":
    sys.exit(main())
