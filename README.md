# Bank Overhaul

Manage bank tabs, folders, layouts and potion storage.

Version 1.1 fixes Remove-tag for displayed replacements and placeholders by removing the saved request and matching layout copies, capturing the updated library and preserving unrelated tabs. Active tabs now match exact tag names: keeping a tag such as TFA old cannot keep an item visible in TFA after removal. Free-text searches retain prefix matching. Remove-tag remains valid after an equivalent native layout/cell rebuild while rejecting changed slot contents or context. The changes support the existing Undo history.

Version 1.0.9 adds native-style Undo/Redo/Trash buttons with Bank tutorial spacing, an optional screenshot button beside Undo/Redo, and New tab in this folder. From storage is the last import option. Temporary item replacements have a cyan corner marker and a delayed Saved/Shown tooltip. Save shown item updates one slot; Save all shown replacements updates the active tab in one undoable edit through its conditional footer button or Manage menu. BUT I DO HAVE IT now covers usable locked/unlocked equipment, ornamented locked counterparts and all eight Avernic treads forms, with the saved form first and fallback order base, (pr), (pe), (et), (pr)(pe), (pr)(et), (pe)(et), (max).

Version1.0.8 adds Inventory Setups profile/JSON import, combined RuneLite import, folder menus on Show worn items, and tab matches above native bank search results.

Version1.0.7 adds undo/redo, a ten-tab Trash, tab storage with hover previews, Zigzag/Presets auto-layout, tab-switch scroll reset and delayed replacement hover explanations.

Release: 1.1, updating RuneLite Plugin Hub version 1.0.9. This version includes the controls below; see [COMPATIBILITY.md](COMPATIBILITY.md).

## Features

- Create, rename, reorder and group tabs into folders with item icons.
- Import active tabs from the selected RuneLite profile or import shared tabs from the clipboard.
- Import Inventory Setups sections as folders and setups as ordinary tabs via Import > From Inventory Setups. Inventory Setups JSON in From clipboard (or the optional sidebar) is detected automatically.
- Open folders and their tabs from Show worn items > Bank Overhaul. Normal bank searches show matching tabs above a separator and native item results.
- Keep existing tabs unchanged when importing from RuneLite. The import requires an explicit Yes confirmation.
- Create rows or an equipment/inventory layout from your current setup, including rune pouch contents.
- Organise Potion Storage into categories, with dislikes and optional smooth scrolling.
- Add virtual potion shortcuts, select the withdrawal source, and use bank stock when Storage is empty.
- Changing tabs starts the bank item viewport at the top, independently of smooth scrolling. Refreshing the same tab preserves its scroll position.
- Copy the current bank view to the clipboard with the screenshot button.
- Undo/redo the last 50 organisation changes using the small title arrows. History lasts until the plugin/session/profile changes and excludes game withdrawals/deposits and settings.
- Restore the last 10 deleted tabs from Trash beside the close button. Store tab and tags archives a tab separately; Import > From storage restores an archived copy with a hover preview. Archive copies remain available; restored Trash entries are consumed. Names already in use require a fresh name, applied to the restored tab and all its item memberships.
- Choose Auto-layout style in Bank tab settings: Zigzag (default) or Presets. Open a tab, select Manage > Auto layout, then Keep or Cancel. Zigzag uses paired rows and the source plugin's default limit of four consecutive inventory duplicates; Presets keeps equipment and inventory positions. Both include carried rune-pouch contents and retain existing extra items. The first empty-tab setup button follows this style and is labelled Zigzag or Presets; the separate Gear layout button retains its shape.

## Support

Report bugs or feature requests through [GitHub Issues](https://github.com/Moonga-osrs/bank-overhaul/issues). Include the plugin/RuneLite version and steps to reproduce; do not attach account credentials or private profile files.

## Getting started

Enable the plugin and open a bank. The bank plus menu contains All tabs, Screenshot bank, New tab, Import and Create folder. Import > From RuneLite reads only the current profile's saved tab list, memberships, icons and explicit layouts. Source plugins can remain disabled. The original RuneLite settings are never changed by the import.

When no plugin tabs exist, a hover-highlighted import button appears at the bottom of the bank. It opens the same Yes/No confirmation and disappears as soon as a tab is created or imported. Native numbered bank tabs do not count as plugin tabs.

The optional Sidepanel setting is off by default. Enable it to use the plugin's own import button and folder tree. The native RuneLite settings interface is not modified. New installations start empty; there is no automatic example setup or broad migration of old settings.

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot are declared conflicts because they manage the same bank interface. Their saved data is retained. A warning above the bank tabs identifies any conflict still enabled/running.

## Remove a tab or its contents

Right-click a tab and choose Remove. The choices are Tab and tag from all items, Tab only, Tags only and Cancel. Tags only removes that tag from every item and clears its layout positions, retaining the empty tab, its icon, folder and layout mode. Other tags and physical bank items are unchanged. The cleared state is saved immediately.

## Bank controls

Screenshot button position includes Off. This hides the camera button and releases its tab-column space; screenshot menu actions remain available.

Shift + drag tab into folder is on by default. Hold Shift while dropping a tab onto a folder to move it inside. Without Shift, or with this setting off, dragging keeps the existing reorder behavior.

Shift-click bank inventory actions is off by default. Enable it and the native Eat/Wield/Etc. option in the Jagex bank settings. While the bank is open, Shift promotes the existing extra operation for the hovered inventory item, including Eat, Wear/Wield, Drink, Configure and Invigorate where available. Missing actions are not invented and no automatic action is sent.

Potion Storage button offers Show (default) and Hide. Hide removes the native closed-state button and its source marker. The native Close button remains available while Storage is open. Storage is never added to the tab list.

## Reset

The native Reset action removes all Bank Overhaul tabs, item tags, layouts, folders and saved library data in the selected RuneLite profile. It also clears the current-account potion preferences/placements owned by this plugin. Other accounts and the source Bank Tags/Bank Tag Layouts configuration are retained. After clearing stored data, the plugin reapplies RuneLite configuration defaults so native dropdowns remain usable. Startup also repairs missing/invalid defaults left by earlier versions, preserving valid preferences. Nothing is automatically reimported after a reset; the empty-bank import button appears again. Use Import and confirm Yes if you want to copy your original RuneLite tabs back.

Group All tabs on combines every tab into one grid without folder separators. Off displays folder-name headings. New profiles default to folder headings; saved switch values are not migrated.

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

## Item replacements

Four replacement controls are under Bank tab settings. Upgrade path, Cosmetic replacements and BUT I DO HAVE IT default On; BETA Barrows & moons defaults Off. All four controls are implemented. BUT I DO HAVE IT covers Amulet of the damned (used/full) and the equivalent Nightmare Zone/Soul Wars/Emir's Arena versions of imbued items.

Cosmetic replacements uses explicit ornament/recolour item-ID families, based on the [OSRS Wiki ornament-kit list](https://oldschool.runescape.wiki/w/Ornament_kit) and the RuneLite1.13.8 ItemID constants. Charge states, functional upgrades, unrelated same-name items and minigame copies are excluded. There is no live wiki request. The list is finite; unsupported cosmetics require an explicit mapping update.

Barrows & Moons keeps one layout slot per saved armour item. Prefer the requested owned state, then Barrows75,50,25,new,100, and broken last. For a saved100 item this becomes100,75,50,25,new,broken. A saved broken request prefers usable states first. Moons has used,new,broken states, rather than separate percentage IDs. Additional owned states stay in the bank but do not become extra saved layout items. A zero-count placeholder never takes priority over an owned alternative. With both switches enabled, Ahrim/Echo Ahrim cosmetics and armour states compose. See [ITEM_REPLACEMENTS.md](ITEM_REPLACEMENTS.md) for scope and validation.

All implemented replacement controls temporarily draw the selected owned item in the saved request's existing layout slot. They never replace the saved item ID or copy tags to the displayed item. Normal and cosmetic versions work in both directions, including Ancestral/Twisted Ancestral. The tab filter shows only the selected state for each tagged request; additional alternatives are not added as members. Existing separately tagged requests remain separate.

Upgrade path includes these owner-supplied jewellery chains:

- Tormented bracelet -> Tormented bracelet (or) -> Confliction gauntlets.
- Necklace of anguish -> Necklace of anguish (or) -> Necklace of rupture.
- Amulet of torture -> Amulet of torture (or) -> Amulet of rancour -> Amulet of rancour (s).

Keep the requested item when owned. Otherwise try the subsequent steps in order, then earlier steps in reverse order if no subsequent item is owned. This permits fallback from the top of a chain to an earlier owned item. The requested item returns automatically when bank availability changes. Explicit chain order takes priority when Cosmetic replacements is also enabled.

BUT I DO HAVE IT temporarily shows Amulet of the damned (full) when the saved used amulet is absent; it also supports the reverse direction. The original owned state wins if both exist. No extra tag membership or layout item is created. Default On.

Bank tab settings is a separate collapsible section for Use tabs, Remember last tab, Group All tabs, Shift-drag into folders and the four item-replacement controls. General bank settings retain scrolling, screenshot position and Shift inventory actions. Potion Storage settings remain separate. Existing configuration keys/defaults are retained.

Storage-backed potion layout items can be duplicated even when a bank entry exists only at quantity0. The duplicate copies the saved layout request rather than a temporarily displayed dose/variant. Release/Examine and native storage withdrawal remain available.

This update adds38 explicit imbue-origin families under BUT I DO HAVE IT: all nine supported ring types (with separate suffering recoil states), Salve(i)/(ei), each Black mask charge state and each Slayer helmet style. Only the origin differs; unimbued items, LMS copies, colours and different charge states are kept separate. Amulet of the damned remains supported.

Upgrade path also maps each of the14 original capes/devices to its corresponding max cape from the [Wiki variants list](https://oldschool.runescape.wiki/w/Max_cape#Variants). Dizana has its own path: Dizana's quiver -> Blessed Dizana's quiver -> Dizana's max cape. Usable locked versions are included beside the corresponding step. Broken/mangled, uncharged-quiver, max hoods and the generic max cape are not substitute steps. The request stays first, then subsequent steps, then preceding ones if needed. All matches remain temporary in the original layout slot.

## Defaults (1.0.6)

| Section | Setting | Default |
| --- | --- | --- |
| Bank | Smooth bank scrolling | On |
| Bank | Screenshot button position | In bank |
| Bank | Shift-click bank inventory actions | Off |
| Bank tab | Use tabs | On |
| Bank tab | Remember last tab | On |
| Bank tab | Group All tabs | Off |
| Bank tab | Shift + drag tab into folder | On |
| Bank tab | Upgrade path | On |
| Bank tab | Cosmetic replacements | On |
| Bank tab | BUT I DO HAVE IT | On |
| Bank tab | BETA Barrows & moons | Off |
| Potion Storage | Button | Show |
| Potion Storage | Organise potion storage | On |
| Potion Storage | Merge mixes with normal potions | Off |
| Potion Storage | Divine potions | Separated first |
| Potion Storage | Smooth potion scrolling | On |
| Potion Storage | Take from storage | On |

These values apply to new/missing preferences and reset. Valid saved user choices are preserved on update. The Barrows label changes only; its key remains barrowsAndMoons. Sidepanel remains Off by default. Reset still removes this plugin's saved tabs/tags/layouts/folders; updating to get new defaults does not require or perform a reset.

## Delayed replacement explanations (local1.0.7)

Bank tab settings includes Replacement tooltip delay, default3 seconds (range0-30;0 is immediate). Hover a temporarily substituted item to see Saved and Shown item names after that delay. There is no persistent icon/label. Normal items and ordinary Potion Storage dose/source changes do not receive this explanation. Only explicit enabled replacement families qualify.

Moving to another item, leaving it, opening a context menu, dragging, closing the bank, changing account/tab or changing the delay restarts the timer. The same behavior supports layout and non-layout plugin tabs. The overlay only explains the current view; no tags, layout requests, item definitions or bank operations are changed. Existing native/third-party tooltips retain their own behavior.


## Import Inventory Setups

Use the bank chest menu > Import > From Inventory Setups, or the optional sidebar's Import Inventory Setups button. Confirm Yes to copy the current RuneLite profile; the source plugin need not be running. No profile files or other accounts are scanned. A portable setup JSON, array of setup exports, or setup/section bundle can also be pasted through From clipboard. Section-only exports resolve their setup names from the current profile.

Sections become folders, including empty sections; missing folders are created and existing folder metadata is preserved. Section order and setup order inside each section are retained. Unassigned setups remain outside folders. A setup in multiple sections gets a distinct tab in each, with a unique name. Existing tabs and detached item tags are protected by name suffixes. Import identities survive tab rename and Trash restore; repeated imports leave those tabs unchanged. Source data is never changed. Undo can reverse the import as one organisation edit.

Inventory, equipment, rune pouch, bolt pouch, quiver, additional filtered items, icons and fuzzy memberships are converted. An explicit core layout takes precedence over a portable/legacy fallback as applicable to the source; saved positions, gaps, duplicates and layout-only items are retained. Without a layout, the selected Zigzag/Presets style generates one from the saved setup, including all duplicated slots. V3 is authoritative after migration; older V2/V1 data is read only before migration. Invalid data stops the entire import; failed writes roll back destination tabs and folders.

Bank Overhaul tabs display actual bank/storage quantities. Inventory Setups quantity targets, notes, spellbooks, attack styles and highlight colours are not bank-tab behaviors and are not activated by this conversion; the original Inventory Setups data retains them.

Format reference: [Inventory Setups persistence and serialization](https://github.com/dillydill123/inventory-setups/tree/16f2c0a319672c2e19738276a17de63aea7216fa/src/main/java/inventorysetups).


The main Import bank tag tabs from runelite action (including Import > From RuneLite and the empty-library button) imports both active Bank Tags and Inventory Setups with their folders in one confirmed transaction. Both sources are validated first; name collisions between the two sources receive a fresh Inventory Setups tab name. Repeating the combined import keeps existing copies unchanged. The separate From Inventory Setups entry remains available for importing only that source.
