# The Ander name

In 1.0 a user sees **Ander** everywhere, in every language. The name **Metrolist** stays in exactly two places:

1. the credits and licence notices (About page credit and licence line, the account menu licence line, the
   support prompt that points at Metrolist's developers, the licence texts under `files/licenses/`);
2. the name of the style options for Home, the player and lyrics (`metroloop_option_metrolist`) and the sentences that
   refer to that style, plus sentences about Metrolist as a separate app (the stand-alone app's database that Ander can
   bring over).

The old working name **MetroLoop** is not shown anywhere. Code, class names, log tags and preference keys that say
MetroLoop or Metrolist are not user-visible and are left as they are, so Metrolist's weekly updates merge cleanly.

## Keeping it that way after each upstream merge

Metrolist's updates bring its name back. Since T132 every `values*/strings.xml`, English included, is Metrolist's file
run through one script; nobody edits them by hand.

```
python -I scripts/metroloop/rebrand_strings.py --upstream <commit>  # write Metrolist's files at <commit>, changed
python -I scripts/metroloop/rebrand_strings.py --check              # exits 1 if a file is not "upstream + script"
python -I scripts/metroloop/rebrand_strings.py --self-test          # checks the script's own rules
```

The script:

- swaps the name in the text of `<string>` and `<item>` elements, leaving XML comments and web addresses
  (`metrolist.cc`, `github.com/MetrolistGroup`) alone, except keys in the allow list;
- rewrites the sentences listed in `OVERRIDES` ("like Metrolist 13", "MetroEQ");
- removes the icon-picker and licence-line strings (`app_icon_*`, `appearance_app_icon_credit`,
  `account_menu_license`) from the English base, and the five T123 strings (collaborators, leads, Palestine, nightly
  builds) from every language. Other strings Ander does not show stay in the files, unused.

To change the words of a Metrolist string, add it to `OVERRIDES` and run the script again. Ander's own strings go in
`values/metroloop_strings.xml`. The Metrolist commit the files come from is in `scripts/metroloop/upstream-strings-base.txt`.
`MetroLoopStringsDriftTest` runs `--check` in the desktop tests. It is skipped, not failed, without Python or git, or in a
clone that lacks Metrolist's commit. GitHub's desktop job in `ci.yml` uses such a clone, so there it is skipped; it
runs on a full clone (local builds), and the weekly upstream sync runs `--check` outright.

`MetroLoopBrandNameTest` (`shared/src/desktopTest/.../ui/metroloop/`) fails when any string in any language still says
Metrolist or MetroLoop, except the keys in `scripts/metroloop/metrolist-name-allowlist.txt`. That file is short, every
line carries its reason, and the test fails if an entry stops saying Metrolist in English. Add a key there only for a
credit, a licence notice, a style name or a sentence about the separate Metrolist app. An entry like
`pl:credits_creator_section` exempts one language only (the Polish credit "Twórca Metrolist").

The same test also reads the Kotlin string literals of `androidApp/src/main` and `shared/src/{commonMain,androidMain,jvmSharedMain}`.
A literal that says Metrolist or MetroLoop must match one of the `code:` regexes in the allow list (link schemes, folders,
protocol ids, log tags, stored keys, package names, the credit). Each has a reason, and there is a cap of 40.

Run the test with `:shared:desktopTest --tests com.metrolist.shared.ui.metroloop.MetroLoopBrandNameTest`.

### Languages where a plain swap read wrongly

The script swaps the name and then repairs these languages (see `FIXUPS` in the script):

| Language | Repair |
|---|---|
| Finnish (fi) | case endings that followed "Metrolisti-" now follow "Ander": Anderilla, Anderista, Anderissa |
| Turkish (tr) | the ending after the apostrophe follows the last sound: Ander’de, Ander’den |
| Hungarian (hu) | "az" before the vowel, and the accusative: Andert |
| French (fr), Catalan (ca) | "de Ander" becomes "d’Ander"; Catalan "al Ander" becomes "a Ander" |
| Slovak (sk) | "v aplikácii Ander" instead of the locative "Andere" |
| Swedish (sv) | "Ander-säkerhetskopia" with a hyphen, and "inställningarna för Ander" instead of "Anders inställningar" (which reads as the name Anders) |
| Persian (fa), Nepali (ne) | the name was spelt in Persian or Devanagari letters; it is now written "Ander" in Latin letters |

Other endings (Korean particles, Bengali/Malayalam/Tamil/Telugu suffixes, Czech/Croatian case endings,
Estonian) are kept as the translators wrote them, attached to "Ander". A native speaker should look
over Finnish, Hungarian, Turkish and the endings listed here before 1.0.

## What was deliberately left alone

- Package and class names, log tags, trace names, wake lock names and other internal identifiers.
- Stored setting keys, backup and database file names, and any folder the app reads existing data from: the
  `Metrolist/Downloads` and `Metrolist/Cache` folders (`AudioCacheManager`), the desktop settings and cache folders,
  and the detection of an old Metrolist install.
- Names used to find or talk to other devices (Device Connect, casting, Listen Together, mDNS service names), and the
  player configuration address (`faraday`).
- Crash reporting, the privacy policy link and the welcome flow's steps.
- Desktop packaging, installer names and the Windows updater: they still use the Metrolist file names and releases.

## Files that carry an old name

- **Automatic backups.** New backups are `ander-backup-*.zip`. Older `metrolist-backup-*.zip` files are found, listed,
  restored and cleaned up exactly like new ones, because every place that lists or prunes backups matches on `.zip`, not
  on the prefix (`AutomaticBackupPruneTest`).
- **Updates.** The updater reads `releaseApkName` from `metroloop.properties` (`BuildConfig.RELEASE_APK_NAME`) and asks
  only `LoopRook/Ander` for releases. It no longer accepts any `Metrolist*.apk` asset (`ReleaseAssetNameTest`). Each
  download empties `cache/updates` first, so files an older version left there (`Metrolist-*.apk`, `.apk.part`) are
  removed.
- **Discord button.** A button that still holds the old default text ("Visit Metrolist") or address is rewritten to
  Ander's at startup and when an older backup is restored. Text the owner wrote stays (`MetroLoopDiscordDefaultsTest`).
- **Shared APK in the cache.** Cleaned up under both the `ander-` and the old `metrolist-` prefix.

## Left for later (not part of Android 1.0)

- Desktop: packaging and installer names, `awt.app.id`, secret-store labels, data folders, and the Windows desktop updater, which still reads MetrolistGroup releases. Desktop window titles and dialogs already say Ander.
- iOS: product name, bundle identifier and widget identifiers still say Metrolist (the display name and permission prompts say Ander).
- Packaging for other systems: `aur/`, `flatpak/`, `packaging/`, fastlane store titles, the inherited `.github/workflows`.
- Names that other devices or old installs depend on: Device Connect, Listen Together and mDNS names, `metrolist://` links, `metrolist.cc` share links.
- The privacy link and the welcome flow's steps (another task); `support_prompt_message` (goes unused with T92).
