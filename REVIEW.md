# Bank Overhaul review notes

Update version: 1.0.8, based on the merged RuneLite Hub version1.0.7. This update requires separate verification.

## Build and validation

- Java 11, RuneLite 1.13.8, build=standard; no additional production dependency.
- Local check/jar: 260 regression tests and release metadata/icon/JAR checks pass.
- Official clean standard-build/package/manifest and API audit pass for1.0.8:597 entries, no disallowed matches. Tooling commit:c9e2fb4fb1d49a860ef68bc6fe34c0dab4f60aa9.
- Owner-supplied 48x72 icon; upstream BSD notices retained in source and JAR.
- GitHub Actions runs a separate Java 11 headless regression build. Its status is available on the repository's Actions page.

These local checks do not establish remote Hub CI or review approval. The owner accepted the current Moonga-tested implementation for submission. The ordinary-client regression checklist in TESTING.md remains open; no independent completion of that entire matrix is claimed.

## Interaction behavior

Potion shortcuts redirect only the current player-selected native menu action. There is no Client.menuAction call, queued dose-selection/withdrawal sequence, synthetic click, packet-permission override or automatic closing of Potion Storage. If the desired dose differs, the player receives a manual-selection instruction and must withdraw again after selecting it.

The plugin draws and rearranges bank widgets, changes menus, and uses native data-reading/scrollbar scripts. Those UI operations are scoped to the bank. It does not modify RuneLite's config-panel component tree, global input focus or client root layout. The optional sidepanel uses the normal ClientToolbar API and defaults off.

## Import and saved data

Import requires an explicit Yes confirmation. It reads only the current RuneLite profile's active banktags.tagtabs list and the listed tabs' memberships, icons and explicit layouts. Existing destination tabs are skipped. There is no profile-file discovery or broad settings migration. Source configuration is retained. Pending actions are guarded against account/profile/lifecycle changes.

Native Reset removes this plugin's own data and restores its declared config defaults; other plugins' data and other accounts are retained. Remove offers tab-and-tags, tab-only, tags-only, Store tab and tags, and Cancel. Tags-only retains the empty tab and its metadata.

## Conflicts and compatibility

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot are declared conflicts because they manage the same interface. Their saved source data is retained.

Bank Overhaul is the display name. The Java package, configuration groups and clipboard format retain earlier identifiers so existing local testers' data continues to load. This repository contains the standalone Hub implementation; the earlier private client adapter and automated dose handling are absent.

## Support

Author/maintainer: Moonga. Report problems at https://github.com/Moonga-osrs/bank-overhaul/issues.

Official references: [submission](https://github.com/runelite/plugin-hub#submitting-a-plugin), [restricted features/APIs](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features), [review scope](https://github.com/runelite/runelite/wiki/Plugin-Hub-Review).

Version 1.0.2 renames the plugin to Bank Overhaul as requested during review. The internal Hub identity is bank-overhaul and the description is "Manage bank tabs, folders, layouts and potion storage." Configuration group identifiers are unchanged; no tab-data migration is needed. The development release check validates the Hub identity before publication.

Version 1.0.5 replaces inherited sprite registrations with free-key allocation and image-identity cleanup, cancels stale lifecycle jobs and binds local actions to actual menu entries. It leaves third-party RuneLite actions untouched in bank/layout handlers. Collision and lifecycle regressions are covered by 175 tests. See COMPATIBILITY.md for the audit boundaries and remaining declared conflicts.

## Update from1.0.5 to1.0.6

- Camera Off option; native Show/Hide Potion Storage button. The native Close operation remains available in Storage.
- Shift-drag tabs into folders while ordinary dragging reorders; optional native Shift bank-inventory actions. No extra action is synthesized.
- Temporary same-slot item alternatives:151 cosmetic families,30 armour-state families,39 equivalent-variant families and18 upgrade paths. Requests/membership are not rewritten and native withdrawal uses the displayed real bank item. BETA Barrows & moons remains disabled by default.
- Storage-backed potion duplication works with zero-count bank placeholders and retains the saved item/dose request.
- Separate Bank tab settings and owner-requested defaults, preserving valid saved choices and existing data namespaces.

All209 tests and local release checks pass. The official standard build/package/manifest and558-entry API audit pass with no disallowed matches. The ordinary-client manual regression matrix remains documented as pending in TESTING.md. Automated checks do not establish RuneLite review approval for this update.

The replacement explanation is a standard native RuneLite tooltip overlay, without added item actions or persistent labels. It validates current visible bank, native item menu context, actual widget bounds, original request vs shown counterpart, enabled explicit rule and account/profile/tab context. A monotonic hover clock is reset on target/context/delay changes, menu opening, drag, bank closure and lifecycle reset/disable. It does not send game actions or change user data.


## Recovery and auto-layout update (1.0.7)

Recovery stores only this plugin's organisation data in the selected RuneLite profile. Undo/redo is session-only, capped at 50 snapshots, and excludes native bank state and preferences. Persistent Trash is capped at 10 tabs; explicit Storage is separate. Restoring uses a fresh name when the original tab/tag name exists, with validation and rollback. Account/profile/library revision and bank context guard menu/prompt callbacks. Hover thumbnails compose saved item sprites locally and never mutate the bank.

The two title arrows and Trash are owned widgets; native title space is restored only if its geometry still matches this plugin's adjustment. Auto-layout adapts the BSD-licensed Bank Tag Layouts Zigzag/Presets generator, with source/license in both notices files. Its Keep/Cancel preview requires an explicit current-bank action; no server actions or bank-item moves are automated. The first setup footer button also uses the selected style; Gear layout remains separate.


## Update from1.0.7 to1.0.8

Converts current-profile Inventory Setups sections/containers/icons/layouts into ordinary plugin tabs/folders. Portable JSON and bulk/section exports use the same validated conversion. The main RuneLite import now prepares Bank Tags and Inventory Setups together before a single rollback-capable destination transaction. Source settings stay read-only; incoming names are reserved across both sources and existing tabs/tags are preserved. Per-tab origins support idempotent imports and survive rename/Trash restore. Quantity targets, notes, spellbooks and highlight preferences are not activated as bank behavior.

Adds folder navigation to the native Show worn items menu without replacing the original action. Adds matching tabs above native bank search results with a separator. Search changes only guarded UI geometry and owned widgets; native item IDs/filtering/actions remain unchanged. Large result lists are virtualized. Context-bound callbacks reject changed profile/account/library/query/widget state. Reset/shutdown/bank rebuild/close restore owned UI modifications. No new dependencies, remote endpoints, profile-file access or server-action automation.

Validation:260 Java11 regression tests and release checks, plus the official standard package/manifest/API audit. Live manual appearance checks remain in TESTING.md. Reference format: Inventory Setups16f2c0a319672c2e19738276a17de63aea7216fa.
