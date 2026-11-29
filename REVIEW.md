# Bank Overhaul review notes

Source version: 1.2.5. The initial RuneLite Plugin Hub submission was merged and its descriptor currently pins 1.0.5. Publishing this source does not update that descriptor or establish review approval for1.2.5.

## Build and validation

- Java 11, RuneLite 1.13.8, build=standard; no additional production dependency.
- Local check/jar: 209 regression tests and release metadata/icon/JAR checks pass.
- Official clean standard-build/package/manifest and API audit pass for1.2.5:558 entries, no disallowed matches. Tooling commit:c9e2fb4fb1d49a860ef68bc6fe34c0dab4f60aa9.
- Owner-supplied 48x72 icon; upstream BSD notices retained in source and JAR.
- GitHub Actions runs a separate Java 11 headless regression build. Its status is available on the repository's Actions page.

These local checks do not establish remote Hub CI or review approval. The owner accepted the current Moonga-tested implementation for submission. The ordinary-client regression checklist in TESTING.md remains open; no independent completion of that entire matrix is claimed.

## Interaction behavior

Potion shortcuts redirect only the current player-selected native menu action. There is no Client.menuAction call, queued dose-selection/withdrawal sequence, synthetic click, packet-permission override or automatic closing of Potion Storage. If the desired dose differs, the player receives a manual-selection instruction and must withdraw again after selecting it.

The plugin draws and rearranges bank widgets, changes menus, and uses native data-reading/scrollbar scripts. Those UI operations are scoped to the bank. It does not modify RuneLite's config-panel component tree, global input focus or client root layout. The optional sidepanel uses the normal ClientToolbar API and defaults off.

## Import and saved data

Import requires an explicit Yes confirmation. It reads only the current RuneLite profile's active banktags.tagtabs list and the listed tabs' memberships, icons and explicit layouts. Existing destination tabs are skipped. There is no profile-file discovery or broad settings migration. Source configuration is retained. Pending actions are guarded against account/profile/lifecycle changes.

Native Reset removes this plugin's own data and restores its declared config defaults; other plugins' data and other accounts are retained. Remove offers tab-and-tags, tab-only, tags-only and Cancel. Tags-only retains the empty tab and its metadata.

## Conflicts and compatibility

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot are declared conflicts because they manage the same interface. Their saved source data is retained.

Bank Overhaul is the display name. The Java package, configuration groups and clipboard format retain earlier identifiers so existing local testers' data continues to load. This repository contains the standalone Hub implementation; the earlier private client adapter and automated dose handling are absent.

## Support

Author/maintainer: Moonga. Report problems at https://github.com/Moonga-osrs/bank-overhaul/issues.

Official references: [submission](https://github.com/runelite/plugin-hub#submitting-a-plugin), [restricted features/APIs](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features), [review scope](https://github.com/runelite/runelite/wiki/Plugin-Hub-Review).

Version 1.0.2 renames the plugin to Bank Overhaul as requested during review. The internal Hub identity is bank-overhaul and the description is "Manage bank tabs, folders, layouts and potion storage." Configuration group identifiers are unchanged; no tab-data migration is needed. The development release check validates the Hub identity before publication.

Version 1.0.5 replaces inherited sprite registrations with free-key allocation and image-identity cleanup, cancels stale lifecycle jobs and binds local actions to actual menu entries. It leaves third-party RuneLite actions untouched in bank/layout handlers. Collision and lifecycle regressions are covered by 175 tests. See COMPATIBILITY.md for the audit boundaries and remaining declared conflicts.

Local 1.1.1 includes camera Off, Shift-drag folder placement, Shift-only native bank-inventory extra-op promotion and a Show/Hide Storage-button setting. Storage relocation and its proxy/menu forwarding have been removed. Native Close stays visible while Storage is open. Tests cover visibility restoration, native action selection and defaults needed by native settings, including repair of the removed last-in-tabs enum value.

Local1.2.0 adds explicit opt-in cosmetic and armour-state display replacements, retaining source tags/layout IDs and native withdrawal routing.151 cosmetic and30 armour families are bundled as static positive-ID data. No wiki/network read occurs at runtime. Upgrade path now includes three explicit owner-supplied chains; BUT I DO HAVE IT now supports only the explicit Amulet of the damned used/full pair. See ITEM_REPLACEMENTS.md for exact scope and pending manual checks.

Local1.2.1 selects one visible candidate per original tagged request, resolves cosmetics/upgrades in both directions, preserves exact layout indices and saved request IDs, and keeps native withdrawal routed to the displayed actual bank item. No candidate tag membership is created. Added tests exercise both-direction layout/visibility/withdrawal and ordered path composition; source profiles and native bank contents remain unchanged. These changes were first prepared and tested in Moonga before the source release.

Local1.2.2 adds one explicit used/full variant pair under BUT I DO HAVE IT, using the same temporary slot/visibility/native-withdrawal mechanism. No generic name matching or runtime lookup added.

Local1.2.3 fixes the fallback item-menu anchor for zero-quantity bank entries backed by Potion Storage (quantity rather than membership). Duplication copies the original layout-slot request and stays local; no server withdrawal/action is generated. New tests cover quantity0-present entries, single menu anchoring with/without Examine, click-to-duplicate/save/rebuild and retained original dose. Bank tab settings is a separate native collapsible section, with unchanged keys/defaults.

Local1.2.4 adds38 explicit imbue-origin families and15 cape/max-cape upgrade paths including Dizana. Static rule data only; no new API calls or automated game actions. Same native bank-slot withdrawal and unchanged source request contract apply. Manual testing remains pending.

Local1.2.5 changes only configuration default return values and the Barrows display label, with unchanged keys and valid saved preferences retained. Java11 check/jar and release verification pass209 tests; existing default/reset assertions updated. Official clean standard-build/package/manifest and API audit also pass for1.2.5 (558 entries, no disallowed matches).
