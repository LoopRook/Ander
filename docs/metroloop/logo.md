# The Ander logo (T95)

The app's logo is drawn once and painted in eight colourings. Everything the app shows comes from `branding/logo/`:

- `source/{icon,foreground,background,one-colour,notification-24}.svg`: the drawing, 1024 square, in the colours of `sourcePalette`
- `logo.json`: the source palette, the eight choices (id, alias name, palette), the default, and the names of the launcher entries of replaced icons

`python scripts/metroloop/generate_logo.py` writes the Android vector drawables, the mipmap icon files, the
launcher colour, the TV banner, the notification icon, the activity-alias block of `AndroidManifest.xml` and the shared
`logo` picture. `--check` changes nothing and exits 1 if anything is out of date. `--rasters` also writes the iOS icon
sets, the Play Store and F-Droid icons (needs Pillow and numpy). `scripts/metroloop/logo_proof.py` draws the finished
drawables for review.

To use a new drawing: `python scripts/metroloop/generate_logo.py --source <folder with the five SVGs> --rasters`. It copies
them into `source/` and paints all eight choices. The mark must sit inside the 66 dp circle of the 108 dp grid (the script
stops if not) and use only the three source palette colours. The names of the choices are in `metroloop_strings.xml`.

## Why old launcher entries stay

A phone that had an old Metrolist icon switched on has that launcher entry enabled and the default one disabled. If an
update removed the entry, the app would have no launcher icon. So every entry that ever shipped stays in the manifest
(`legacyAliases`, switched off, showing the Ander icon). The app switches the selected choice on first, then the others
off, and a stored icon name it does not know (an old backup) becomes the default. `MetroLoopLogoGuardTest` checks all of this.

## After an upstream merge

Metrolist's updates may bring its icons back (manifest aliases, `app_icon_*` strings, `drawable-nodpi/app_icon_*`,
`mipmap-anydpi*/ic_launcher_*`, iOS icon sets, `assets/app-icons`).

1. Take our side of `AndroidManifest.xml`'s alias block, `IconUtils.kt`, `AppIconSelectorDialog.kt`, `Settings.kt`'s `appIcon` default and the iOS `IosAppIcons.ios.kt`.
2. Delete the icon files and strings the merge added; run `python scripts/metroloop/generate_logo.py --rasters`.
3. Run `:shared:desktopTest --tests com.metrolist.shared.ui.metroloop.MetroLoopLogoGuardTest`; it names every Metrolist icon that came back.
