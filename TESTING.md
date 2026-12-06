# Bank Overhaul manual release checks

Update version: 1.0.8; baseline merged RuneLite Hub version: 1.0.7. The owner accepted the Moonga-tested version for initial submission. This ordinary-client regression checklist remains open; automated tests and owner acceptance do not mark individual cases as passed.

Run `./gradlew runIsolated` with Java 11 (Windows: `gradlew.bat runIsolated`). This starts the ordinary RuneLite development client with an empty home under `build/test-home`. The player logs in and performs all game actions manually. Do not use a valuable existing profile for Reset tests. Do not enable the private build alongside this candidate.

Record the candidate version, RuneLite version, display mode and outcome for each row. A failure should include the exact action, expected/actual result and relevant exception; do not publish profiles, account details or entire client logs.

| Check | Steps and expected result | Status |
|---|---|---|
| Fresh start | Enable, open/close bank, disable/re-enable. Starts empty, import button visible, no duplicated controls; disable restores native widgets. | Pending |
| Conflicts | Enable with each declared conflicting plugin active. RuneLite disables the conflict; its saved data survives. | Pending |
| Import cancellation | Use bank Import > From RuneLite. No and dialog close change nothing. | Pending |
| Import selection | On a disposable profile, create source tabs including one inside a collapsed folder and an unrelated detached tag. Import Yes copies only listed tabs, memberships, icons and explicit layouts in source order. Source remains unchanged. | Pending |
| Repeat import | Edit an imported tab, then import again. Existing contents, icon, layout and folder stay unchanged. Only new source tabs are added. | Pending |
| Account/profile boundary | Open confirmation, change account/profile, then confirm. No data is copied into the new context. | Pending |
| Reset and settings | On the disposable profile, Reset. Plugin tabs/tags/folders/layouts disappear, settings still open, import button returns, original source tabs can be imported again. Restart preserves the reset. | Pending |
| Remove choices | Cancel changes nothing. Tags only clears contents/layout and preserves empty tab/icon/folder after reopen and restart. Tab only removes the tab but keeps memberships; recreating that name shows them. Tab and tag removes both. Other tags survive all choices. | Pending |
| Tabs and folders | Create, rename, change icons, collapse/expand, move tabs and reorder folders. New folders appear immediately in the bank and Move to folder. Reopen/restart preserves order. | Pending |
| All tabs | Group All tabs On shows a flat grid; Off shows folder headings. Tabs in collapsed folders appear in both views. | Pending |
| Setup | On an empty editable tab, hover Rows and Gear layout: native items preview in-bank, leaving restores contents. Apply either format, including missing gear slots and rune pouch contents. Buttons disappear on populated tabs. | Pending |
| Normal bank | Withdraw 1/5/X/all, use notes, release empty placeholders, move real items between native tabs and plugin tabs. Menus are present once, quantities update without changing tab. | Pending |
| Potion placement | Add a Storage potion even when the same dose is banked. Drag the shortcut between real items, onto the boots slot and onto native/plugin tabs. Inserts at the target slot, shifts following items once and persists. | Pending |
| Potion source | Toggle Take from storage in bank and settings: both stay in sync. On prefers Storage and falls back to bank when empty; Off uses bank. One player click performs at most one native action. | Pending |
| Potion doses | Same-dose Storage withdrawal succeeds. A different selected Storage dose gives a manual-selection instruction and performs no queued withdrawal. Select dose manually and retry. Test both a shortcut and an empty bank placeholder. | Pending |
| Potion stock | Test enough stock, less than one requested potion, empty Storage with bank stock, and both empty. Quantity updates immediately; no vials or wrong potion are withdrawn. | Pending |
| Storage controls | Plus and dislike act only on the chosen potion. Disliked items move to Other. Categories, mixes and divine order follow settings; Sanfew is combat. | Pending |
| Scrolling and sizing | Test bank smooth scrolling Off/On, Storage scrolling, scrollbar dragging and rapid direction changes. Repeat fixed/resizable and small/tall bank sizes; controls do not overlap items or native buttons. | Pending |
| Screenshot | Both camera positions and tab Export > Screenshot copy the current complete view. Clipboard busy reports failure cleanly. Hidden Storage/incinerator release tab-column space. | Pending |
| Cleanup | Disable while a bank, setup preview, sidepanel or pending import is open. Controls/listeners disappear; no delayed action changes the bank or clipboard after disable. | Pending |

Moonga testing is useful but does not replace this ordinary-client check. Re-run affected cases after a fix; keep the remaining results tied to the exact tested candidate.

## controls to check

- Camera Off hides both camera layers, restores tab space and prevents stale camera clicks. Screenshot menu actions still work.
- Shift-drop onto a folder moves only that tab inside; ordinary dragging and setting Off preserve reorder behavior. Folder dragging never nests folders.
- Enable Shift-click bank inventory actions and native Eat/Wield/Etc. Test food, gear, potions and configurable items; release Shift and verify deposits resume. No action exists when the native extra operation is disabled or unavailable.
- Cycle Potion Storage Show/Hide while the bank is open. Hide removes the native button and source marker; Show restores them. Native Close stays available inside Storage. Test locked/no-Storage accounts, bank reopen and plugin disable. Upgrading an old last-in-tabs value resets it to Show; no Storage tab remains.

## item replacements

- Enable Barrows & Moons and open a layout with a100 Barrows armour request. Test75,50,25,new,broken availability in that order. Test an empty100 placeholder alongside75, multiple owned states, withdrawal of the displayed item, and close/reopen. Confirm one slot and retained original layout ID. Repeat with used/new/broken Moons armour.
- Enable Cosmetic replacements with a base requested and only its ornamented counterpart banked, then reverse them. Test both-present preference, zero-count placeholders, charged/uncharged separation and Ahrim/Echo Ahrim with both settings. Toggle both Off and confirm additional membership stops.
- BUT I DO HAVE IT supports the used/full Amulet of the damned pair; test with the switch Off and On.

## temporary replacements and upgrade paths

- Save normal Ancestral body in a non-first layout slot, own only Twisted, and confirm Twisted is drawn in exactly that slot. Reverse the saved/owned IDs. Export/reopen and confirm the original request and memberships remain unchanged. Own both and check no extra inferred item appears; withdraw the displayed item and verify its actual bank stack updates.
- Test each supplied bracelet/necklace/amulet path with the original, intermediate, final-only and earlier-only states. Keep the original if owned; otherwise follow subsequent steps, then preceding steps if needed. Enable Cosmetic replacements as well and check explicit path order wins. Toggle Off and verify original membership/layout restoration.
- Test a tab without a custom layout for single selected visibility, and an enabled layout missing a previously tagged request: initial layout insertion must retain the original request ID. Existing explicit multiple requests must remain saved.

## Amulet of the damned

Enable BUT I DO HAVE IT. Save the used amulet in a layout, own only full, and confirm full temporarily fills the exact saved slot. Own both: used wins. Reverse the saved/owned versions. Toggle Off, reopen and export: original layout IDs and memberships must remain unchanged. Withdraw the displayed version and verify the correct real bank stack. Test with only an empty original placeholder and no alternative.

## duplication/settings sections

With Take from storage On, keep a potion at quantity0 in the bank and doses in Storage. In an editable layout tab, Duplicate-item must create another copy. Test with a native placeholder (Release/Examine) and storage-only actions (Doses). Confirm both copies withdraw from Storage and Release/Examine still target the native placeholder. A selected different dose or temporary appearance must duplicate the original saved layout request. Open Bank tab settings and verify tab/folder/replacement controls, existing values and defaults; general bank and Potion Storage controls remain in their own sections.

## imbued origins/capes

Save an NMZ Berserker ring(i), own only SW, then only Arena: confirm one selected item in the original slot, unchanged export/membership and withdrawal of the displayed real stack. Reverse the request origin, own two alternatives, return the original and toggle Off. Check no unimbued/LMS ring, different mask charges, different helmet style or Salve enchantment appears.

With Upgrade path On, test Fire cape -> Fire max cape and reverse, each god/imbued cape, assembler/Masori and their own max forms. No generic Max cape/hood or different cape style should match. Test charged Dizana quiver with only blessed, only max, and reverse to quiver, including usable locked forms; verify saved slot/ID, native withdrawal and normal restoration. Broken/mangled and uncharged quiver must not substitute. Existing potion duplication remains part of the regression suite.

## defaults

Check the README defaults table on a new test profile with no plugin settings. Existing explicit Off/On and screenshot positions must survive an update. Native reset restores the new defaults but still removes saved plugin data. BETA Barrows & moons remains Off and uses the unchanged barrowsAndMoons key. Potion Storage defaults follow visible order:Show,On,Off,Separated first,On,On. Do not reset a populated profile just to change preferences.

## Delayed replacement tooltip

With a saved Ancestral top and an owned Twisted top, hover the displayed substitute: no explanation before3 seconds, then Saved/Shown names. Move within the same item and keep the timer; move to another duplicate or leave/return and wait again. Test configured delay1 and0, menu opening, dragging, bank close/reopen, tab/profile/account change and plugin disable/reset. Normal items must not get the explanation. Repeat on a non-layout tab, clipped/scrolled items and other enabled replacement families. The native item/menu hover behavior is separate.


## Recovery and auto-layout manual checks (1.0.7)

- In fixed/resizable bank sizes, check small Undo/Redo beside the wrench, Trash just left of close, readable title, and no duplicate widgets after reopening. Verify native controls remain usable and title geometry returns on disable.
- Change tags, icons, layouts and folder order/membership; undo then redo. New edits invalidate redo. Opening folders/selecting tabs, withdrawals, deposits and setting changes must not create history. History resets on plugin restart/profile/account change; Reset clears active tabs, Trash and Storage and cannot be undone.
- Remove > Tab and tag from all items / Tab only creates a Trash snapshot. Delete 11 tabs; only the newest 10 remain. Tags only keeps the tab. Store tab and tags goes to Storage, not Trash. Option 5 Cancel makes no change.
- Restore exact layout holes/duplicates, signed variation memberships, icon and folder. A used tab/tag name prompts for a new name; cancel leaves data unchanged. Restore after an account/profile/reset change must do nothing. Storage retains its copy after restore; Trash consumes it. Reopen/restart and check both persistent collections.
- Import submenu order: From clipboard, From RuneLite, From storage. Hover saved-tab entries for a thumbnail of that saved layout, without altering the open bank. Check paged lists (>20 stored tabs) and submenus near canvas edges.
- Bank tab settings > Auto-layout style defaults to Zigzag. Manage > Auto layout previews equipped gear, inventory and carried rune-pouch runes; Keep saves memberships/layout as one undoable edit. Cancel or dismiss restores the previous view, including layout-disabled tabs. Test empty/sparse inventory, >16 items, 4 versus 5 repeated items and Presets equipment/inventory gaps. Existing items outside the setup remain available; The first footer button previews/applies the selected Zigzag/Presets style; Gear layout retains its previous shape.

Automated checks exercise recovery limits/persistence, collisions/renames, exact layout restoration, rollback, history scope/coalescing, native-state/preferences isolation, reset, owned widget/menu callbacks, guarded title restoration, read-only thumbnails and auto-layout Keep/Cancel/account guards. Live appearance and mouse interactions remain to be verified in Moonga; no active client was controlled during development.


## Tab switch scrolling (1.0.7)

Scroll down and switch between plugin tabs, All tabs, numbered bank tabs and Main: each different view must start at the top. Check smooth scrolling On and Off. A queued smooth-scroll animation must not pull the new tab downward. Item refresh/rebuild in the same tab must keep the scroll position. Potion Storage retains its own scroll while open; returning to an ordinary bank tab starts at the top. Automated regression checks cover these cases; full check/jar passes240 tests.


## Empty-tab auto-layout button (1.0.7)

The old Rows button must now be labelled Zigzag or Presets according to Auto-layout style. Hover and click that first footer button and check both produce the selected arrangement; Keep in Manage is not required for this direct empty-tab action. Changing style updates the label and preview. Gear layout remains a separate fixed equipment/inventory shape. Full check/jar passes240 tests; toolbar event wiring and actual plugin preview/save routing are covered.


## Inventory Setups, worn menus and search (1.0.8)

- Confirm No and verify no import occurs. Import the current profile; verify all sections (including empty ones), per-section tab order, unassigned tabs, icons and all five containers plus additional items. Compare an explicit imported layout against its source, including empty positions and repeated items. Check fuzzy variants. Source settings must stay unchanged.
- Reimport, rename an imported tab, delete/restore from Trash and reimport again: no duplicate active copies. A conflicting existing tab/tag is preserved and the imported tab receives a fresh name. Multiple sections produce separate tabs. Test invalid JSON/IDs/layouts, a write failure and profile/account switching before queued import; no partial destination changes.
- Paste a portable setup JSON via the bank's default Import and via the optional sidebar. It must become an ordinary bank tab. Test arrays/bundles and section-only exports; the latter require matching setups in this profile. Old profile formats must not revive after V3 migration.
- Right-click the native Show worn items button: Bank Overhaul > folder > Open tab. Verify No folder, empty folders, paged long lists, changed accounts/revisions and normal native/third-party options.
- Search normal bank text: matching tab icons/names precede an Items separator, then unchanged native item results. Open a matching tab. Test no matches, no item matches, clearing/changing search, scrolling a long list, native bank rebuilds, Storage, disabling and closing. No overlapping captions, repeated offsets, duplicate controls or accidental native item actions. Live geometry/input validation remains pending.


## Combined RuneLite import (1.0.8)

The main RuneLite import must include Inventory Setups and folders even without any core Bank Tags. Test a name shared by both sources, repeat import, No, stale profile/account and malformed data in either source. Both sources prepare before one transaction; failure must not partially import Bank Tags first. Covered by two planner tests and the existing full lifecycle test extended through the real import action.

## Title controls and replacement saves (1.0.9)

Automated validation: 276 Java11 regression tests and release checks pass. The official standard Hub package build passes; its recorder reports 599 API references with no disallowed matches. The following are manual UI checks, not claims that all live scenarios have been observed:

- Confirm Undo/Redo arrows remain visible with empty history; toggle Bank tutorial and resize the bank. Verify the buttons/title move without changing the native settings/tutorial/close controls. Try each screenshot position including Next to Undo/Redo and Off; only one camera should appear and clicks must copy the current view.
- Import > From storage is last; direct Import still reads the clipboard. Create a tab from a folder's new action; test duplicate names, cancellation and deleting/renaming the folder while the prompt is open.
- Compare requested and temporary cosmetic, upgrade, imbue-source, locked/unlocked and Avernic treads variants in one slot. Exact owned items retain priority; placeholders do not outrank owned alternatives. Toggle each setting independently and test fallback in both directions. Damaged/mangled, beta and unrelated same-name copies stay excluded unless already explicitly supported by another rule.
- Cyan corner markers should appear only on temporary alternatives, clip to the item viewport and leave native withdrawal intact. Hover delay remains configurable and resets with target/account/tab changes. Individual Save shown item changes only that slot; a remaining duplicate requesting the old item keeps its membership.
- Save all shown replacements appears only when the active tab has alternatives, shows a count and includes offscreen cells. One click changes this tab only; one Undo restores it and Redo reapplies it. Test non-layout tabs, stock depletion, tab/account changes before a saved menu click and footer disappearance/height restoration when all replacements have been saved.


## Item-tag removal (1.1)

283 Java11 regression tests and release checks pass. The exact active-filter regression was reproduced failing before the fix: after removing TFA, an item retaining TFA old still appeared in the TFA tab. Coverage includes real membership/config persistence, library reload, saved replacement IDs, duplicate layout positions, unrelated tabs, canonical placeholders/Storage-only items, non-layout tabs, exact replacement requests and equivalent native menu/cell rebuilding. Free-text prefix search remains covered separately.

Manual confirmation should cover Remove-tag on ordinary items and temporary replacements, closing/reopening a tab, similarly prefixed tags, duplicate/fuzzy layouts, bank resize/rebuild while a menu is open and Undo/Redo. These are validation scenarios, not a claim that every live case was observed. Do not equate an available Moonga update with code already loaded by an existing client.
