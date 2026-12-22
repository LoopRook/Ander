#!/usr/bin/env python3
"""Turn Metrolist's strings.xml files into Ander's: every text change Ander makes to them, in one place.

MetroLoop: T132. Ander never hand-edits shared/src/commonMain/composeResources/values*/strings.xml. During a Metrolist
sync, take Metrolist's files through this script; to change the words of a Metrolist string, add it here (OVERRIDES).
Ander's own strings live in values/metroloop_strings.xml, which this script does not touch.

    python -I scripts/metroloop/rebrand_strings.py --upstream <commit>  # write Metrolist's files at <commit>, changed
    python -I scripts/metroloop/rebrand_strings.py                      # change the files in the working tree
    python -I scripts/metroloop/rebrand_strings.py --check              # exit 1 if a file is not "upstream + script"
    python -I scripts/metroloop/rebrand_strings.py --self-test          # check the script's own rules

The Metrolist commit the files come from is recorded in upstream-strings-base.txt (--upstream updates it). What it does:
removes the icon-picker and licence-line strings from the English base (REMOVED_KEYS), swaps the name "Metrolist" (and "MetroLoop") for
"Ander" (keys in metrolist-name-allowlist.txt keep it), repairs grammar (FIXUPS) and rewrites a few sentences
(OVERRIDES). Running it twice changes nothing more.
"""

import argparse
import re
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
RESOURCES = REPO / "shared" / "src" / "commonMain" / "composeResources"
ALLOWLIST = HERE / "metrolist-name-allowlist.txt"
UPSTREAM_BASE = HERE / "upstream-strings-base.txt"
CANNOT_CHECK = 3  # exit code; MetroLoopStringsDriftTest skips on it
RESOURCES_PATH = "shared/src/commonMain/composeResources"

# Strings Ander drops from the English base: Metrolist's icon picker (its icons must not come back, MetroLoopLogoGuardTest) and the licence
# line that names MetrolistGroup. Every other string Ander does not show stays, unused.
REMOVED_KEYS = re.compile(r"app_icon_\w+|appearance_app_icon_credit|account_menu_license")

# Sentences Ander words differently: (language, key) -> (find, replace, leftover). Applied after the name swap; "" is the
# English base folder. If "leftover" still matches, Metrolist reworded the string and the entry needs a new "find".
_CLASSIC = ("classic_recommendations_desc", "classic_recommendations_desc_desktop")  # no "like Metrolist 13"
_CLASSIC_CLAUSES = {
    "": ", like Ander 13",
    "cs": ", stejně jako v Anderu 13",
    "it": ", come in Ander 13",
    "ko": "Ander 13처럼 ",
    "ro": ", la fel ca în Ander 13",
    "ru": ", как в Ander 13",
    "tr": "Ander 13'teki gibi ",
    "zh-rCN": "，就像 Ander 13 那样",
    "de": ". Wie bei Ander 13",
    "es": ", como en Ander 13",
    "es-rUS": ", como en Ander 13",
    "fi": ", kuten versiossa 13",  # "like in version 13", the name left out
    "fr": ", comme sur Ander 13",
    "lol": ", liek Ander 13",
    "pl": ", tak jak w Ander 13",
    "pt-rBR": ", como no Ander 13",
    "sv": ", som Ander 13",
    "te": "Ander 13 లాగా, ",
    "vi": ", giống Ander 13",
    "zh-rTW": "像 Ander 13 一樣",
}
OVERRIDES = {
    (language, key): (clause, "", r"\b13\b|13처럼")
    for language, clause in _CLASSIC_CLAUSES.items()
    for key in _CLASSIC
}
OVERRIDES.pop(("tr", "classic_recommendations_desc_desktop"))  # the Turkish desktop sentence never had the clause
# The long Swedish sentence words it differently and ends in a full stop, which stays.
OVERRIDES[("sv", "classic_recommendations_desc")] = (", precis som i Ander 13", "", r"\b13\b")
for _language in ("", "en"):
    OVERRIDES[(_language, "metroeq")] = ("MetroEQ", "Equalizer", "MetroEQ")
    OVERRIDES[(_language, "equalizer_usage_warning")] = ("MetroEQ", "the equalizer", "MetroEQ")
OVERRIDES[("", "edit_in_metroeq")] = ("MetroEQ", "the equalizer", "MetroEQ")
OVERRIDES[("", "backup_filename_prefix")] = ("Ander-backup", "ander-backup", "Ander-backup")  # a file name, lower case
OVERRIDES[("fi", "settings_supported_links_overview")] = ("Youtube", "YouTube", "Youtube")

NAME = re.compile(r"metrolist|metroloop", re.IGNORECASE)
ELEMENT = re.compile(r"(<(?P<tag>string|item)(?![\w-])(?P<attrs>[^>]*)>)(?P<text>.*?)(</(?P=tag)>)", re.DOTALL)
KEY = re.compile(r'\bname="([^"]+)"')
# Scripts other than Latin that spell the name out in their own letters (found by searching every translation).
TRANSLITERATIONS = re.compile("مترولیست|मेट्रोलिस्ट")

# Language-specific repairs, applied after the swap. Each is (regex, replacement) on the already-swapped text.
FIXUPS = {
    # English: "a Metrolist backup" becomes "an Ander backup".
    "": [(r"\b([Aa]) Ander\b", r"\1n Ander")],
    "en": [(r"\b([Aa]) Ander\b", r"\1n Ander")],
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
    """python -I scripts/metroloop/rebrand_strings.py --self-test"""
    assert swap("Open https://metrolist.cc/privacy in Metrolist", "de") == "Open https://metrolist.cc/privacy in Ander"
    assert "github.com/MetrolistGroup/Metrolist" in swap("see github.com/MetrolistGroup/Metrolist, Metrolist", "de")
    assert swap("a <!-- Metrolist note --> Metrolist", "de") == "a <!-- Metrolist note --> Ander"
    assert swap("Restore a Metrolist backup", "") == "Restore an Ander backup"
    source = '<!-- Metrolist -->\n<string name="a">Metrolist <!-- c Metrolist --></string>\n<string name="b">Metrolist</string>'
    out = transform(source, "de", {"b"})[0]
    assert out == '<!-- Metrolist -->\n<string name="a">Ander <!-- c Metrolist --></string>\n<string name="b">Metrolist</string>', out
    assert transform('<string name="b">Metrolist</string>', "pl", {"pl:b"})[0] == '<string name="b">Metrolist</string>'
    source = '<r>\n    <string name="app_icon_x">X</string>\n    <string name="metroeq">MetroEQ</string>\n</r>\n'
    out, stale = transform(source, "", set())
    assert out == '<r>\n    <string name="metroeq">Equalizer</string>\n</r>\n' and not stale, out
    assert transform(out, "", set())[0] == out
    reworded = '<string name="classic_recommendations_desc">Just like Metrolist version 13</string>'
    assert transform(reworded, "", set())[1] == ["classic_recommendations_desc"]
    assert swap("Hrať na Metroliste", "sk") == "Hrať v aplikácii Ander"
    assert swap("Ändra Metrolists inställningar", "sv") == "Ändra inställningarna för Ander"
    assert swap("Skapa Metrolistsäkerhetskopia", "sv") == "Skapa Ander-säkerhetskopia"
    print("self-test ok")


# The translator comment on the line above goes with its string.
ENTRY = r'(?:^[ \t]*<!--(?:(?!-->).)*-->[ \t]*\n)?^[ \t]*<(?P<tag>string|plurals|string-array)\b[^>]*?\bname="(?:%s)"[^>]*?(?:/>|(?<!/)>.*?</(?P=tag)>)[ \t]*\n'
REMOVED_ENTRY = re.compile(ENTRY % REMOVED_KEYS.pattern, re.MULTILINE | re.DOTALL)


def transform(source, language, keep):
    """One file of Metrolist's, as Ander writes it. Returns the text and the OVERRIDES keys that no longer apply."""
    if not language:  # the translations keep them, unused, as they always have
        source = REMOVED_ENTRY.sub("", source)
    text = rewrite(source, language, keep)
    stale = []
    for (override_language, key), (find, replace, leftover) in OVERRIDES.items():
        if override_language != language:
            continue
        element = re.search(r'(<string\b[^>]*\bname="%s"[^>]*>)(.*?)(</string>)' % key, text, re.DOTALL)
        if element:
            new = element.group(2).replace(find, replace)
            if re.search(leftover, new):
                stale.append(key)
            text = text[: element.start(2)] + new + text[element.end(2) :]
    return text, stale


def rewrite(source, language, keep):
    """Swaps the name in every element's text. A plurals element has no text of its own, so
    its <item>s carry the parent's key: the nearest preceding <plurals name=...>."""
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
            text = swap(text, language)
        out.append(text)
        pos = m.end("text")
    out.append(source[pos:])
    return "".join(out)


def language_of(path):
    """"" for values/, "de" for values-de/."""
    return path.split("/")[-2][len("values") :].lstrip("-")


def git(*arguments):
    result = subprocess.run(["git", "-C", str(REPO), *arguments], capture_output=True)
    if result.returncode:
        sys.exit(f"git {' '.join(arguments)} failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    return result.stdout.decode("utf-8")


def read(path):
    with open(path, encoding="utf-8") as handle:  # universal newlines: a CRLF checkout compares equal
        return handle.read()


def upstream_files(commit):
    """Repo path -> text of every values*/strings.xml Metrolist has at this commit."""
    listed = git("ls-tree", "-r", "--name-only", commit, "--", RESOURCES_PATH).splitlines()
    return {p: git("show", f"{commit}:{p}") for p in listed if re.search(r"/values[^/]*/strings\.xml$", p)}


def working_files():
    return {p.relative_to(REPO).as_posix(): read(p) for p in sorted((REPO / RESOURCES_PATH).glob("values*/strings.xml"))}


def cannot_check(commit):
    """Why --check has nothing to compare with (no git, or a shallow clone without the commit), else None."""
    try:
        if subprocess.run(["git", "-C", str(REPO), "cat-file", "-e", f"{commit}^{{commit}}"], capture_output=True).returncode == 0:
            return None
        shallow = subprocess.run(["git", "-C", str(REPO), "rev-parse", "--is-shallow-repository"], capture_output=True)
    except FileNotFoundError:
        return "git is not installed"
    if shallow.returncode:
        return "this is not a git checkout"
    if shallow.stdout.strip() == b"true":
        return f"this shallow clone does not have Metrolist's commit {commit}"
    return None  # a full clone without it is a real problem; git says which below


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--upstream", metavar="COMMIT", help="write Metrolist's strings.xml files at COMMIT, changed")
    mode.add_argument("--check", action="store_true", help="change nothing; exit 1 if a file is not upstream + script")
    mode.add_argument("--self-test", action="store_true", help="check the script's own rules and exit")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return 0

    keep = allowed_keys()
    commit = None
    if args.upstream:
        commit = git("rev-parse", "--verify", f"{args.upstream}^{{commit}}").strip()
    elif args.check:
        commit = read(UPSTREAM_BASE).strip()
        reason = cannot_check(commit)
        if reason:
            print(f"not checked: {reason}")
            return CANNOT_CHECK
    current = working_files()
    sources = upstream_files(commit) if commit else current

    problems = []
    written = 0
    for path, source in sorted(sources.items()):
        expected, stale = transform(source, language_of(path), keep)
        problems += [f"{path}: OVERRIDES entry for {key} no longer applies, Metrolist reworded it" for key in stale]
        if current.get(path) == expected:
            continue
        written += 1
        if args.check:
            problems.append(f"{path}: not the same as upstream + script")
        else:
            (REPO / path).parent.mkdir(parents=True, exist_ok=True)
            with open(REPO / path, "w", encoding="utf-8", newline="\n") as handle:
                handle.write(expected)
    for path in sorted(set(current) - set(sources)):
        problems.append(f"{path}: Metrolist has no such file; delete it")

    if args.upstream:
        with open(UPSTREAM_BASE, "w", encoding="utf-8", newline="\n") as handle:
            handle.write(commit + "\n")
    for problem in problems:
        print(problem)
    print(f"{len(sources)} files, {written} {'differ' if args.check else 'changed'}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    sys.exit(main())
