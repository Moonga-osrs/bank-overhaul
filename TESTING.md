# Better banking manual release checks

Release: 1.0.1. The owner accepted the Moonga-tested version for initial submission. This ordinary-client regression checklist remains open; automated tests and owner acceptance do not mark individual cases as passed.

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
