# Bank Overhaul

Manage bank tabs, folders, layouts and potion storage.

Version 1.0.5 adds the bank-chest button and stronger isolation of sprite registration and menu actions. It is submitted for RuneLite Plugin Hub review; approval is pending. See [COMPATIBILITY.md](COMPATIBILITY.md).

## Features

- Create, rename, reorder and group tabs into folders with item icons.
- Import active tabs from the selected RuneLite profile or import shared tabs from the clipboard.
- Keep existing tabs unchanged when importing from RuneLite. The import requires an explicit Yes confirmation.
- Create rows or an equipment/inventory layout from your current setup, including rune pouch contents.
- Organise Potion Storage into categories, with dislikes and optional smooth scrolling.
- Add virtual potion shortcuts, select the withdrawal source, and use bank stock when Storage is empty.
- Copy the current bank view to the clipboard with the screenshot button.

## Support

Report bugs or feature requests through [GitHub Issues](https://github.com/Moonga-osrs/bank-overhaul/issues). Include the plugin/RuneLite version and steps to reproduce; do not attach account credentials or private profile files.

## Getting started

Enable the plugin and open a bank. The bank plus menu contains All tabs, Screenshot bank, New tab, Import and Create folder. Import > From RuneLite reads only the current profile's saved tab list, memberships, icons and explicit layouts. Source plugins can remain disabled. The original RuneLite settings are never changed by the import.

When no plugin tabs exist, a hover-highlighted import button appears at the bottom of the bank. It opens the same Yes/No confirmation and disappears as soon as a tab is created or imported. Native numbered bank tabs do not count as plugin tabs.

The optional Sidepanel setting is off by default. Enable it to use the plugin's own import button and folder tree. The native RuneLite settings interface is not modified. New installations start empty; there is no automatic example setup or broad migration of old settings.

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot are declared conflicts because they manage the same bank interface. Their saved data is retained. A warning above the bank tabs identifies any conflict still enabled/running.

## Remove a tab or its contents

Right-click a tab and choose Remove. The choices are Tab and tag from all items, Tab only, Tags only and Cancel. Tags only removes that tag from every item and clears its layout positions, retaining the empty tab, its icon, folder and layout mode. Other tags and physical bank items are unchanged. The cleared state is saved immediately.

## Reset

The native Reset action removes all Bank Overhaul tabs, item tags, layouts, folders and saved library data in the selected RuneLite profile. It also clears the current-account potion preferences/placements owned by this plugin. Other accounts and the source Bank Tags/Bank Tag Layouts configuration are retained. After clearing stored data, the plugin reapplies RuneLite configuration defaults so native dropdowns remain usable. Startup also repairs missing/invalid defaults left by earlier versions, preserving valid preferences. Nothing is automatically reimported after a reset; the empty-bank import button appears again. Use Import and confirm Yes if you want to copy your original RuneLite tabs back.

Group All tabs on combines every tab into one grid without folder separators. Off displays folder-name headings. New profiles default to the combined grid; saved switch values are not migrated.

## Potion Storage behavior

One click routes one existing native action. This version does not automatically change a potion's dose and then withdraw it. If the selected Storage dose differs from the displayed potion, select the desired dose in Potion Storage yourself before withdrawing again. Opening a plugin tab while Storage is open asks you to close Storage first; the plugin does not close it automatically.

## Development

Use Java 11 and run:

```text
./gradlew check jar --console=plain
```

The development build defaults to RuneLite 1.13.8, the Hub baseline verified during preparation. Override with `-PruneliteVersion=latest.release` when checking a newer release. The Hub uses `build=standard`; production needs only RuneLite and its normal transitive dependencies, Lombok and the standard annotations dependency.

To start a development client with a separate empty home directory:

```text
./gradlew runIsolated
```

This uses `build/test-home`. Log in manually if you want to perform the in-game checks. It does not copy existing RuneLite profiles or account sessions. `./gradlew run` uses your normal development environment instead.

See [REVIEW.md](REVIEW.md) for the changes from the private build, validation and remaining live checks.

The repository includes a GitHub Actions build that runs the regression suite and release checks on Java 11. See [TESTING.md](TESTING.md) for the ordinary-client release checklist. Its checks remain pending until performed by a tester.

## Name and compatibility

The plugin is named Bank Overhaul from version 1.0.2. The Java package, saved configuration groups and clipboard format retain their previous identifiers so existing tabs, folders and settings continue to load. RuneLite requires the internal plugin identity to match the Hub entry: bank-overhaul. Install this as an update to the existing plugin, rather than enabling a second copy.

## License and attribution

BSD 2-Clause. Modified RuneLite Bank Tags/layout code and Potion Storage code retain their original notices in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and in the distributed JAR. The repository icon was supplied by the plugin owner and is 48x72 pixels.
