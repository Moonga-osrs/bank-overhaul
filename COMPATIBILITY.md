# Plugin compatibility

Bank Overhaul uses the following boundaries to avoid changing another plugin's state.

- Sprite registration runs on the client thread, allocates unused negative keys, and never overwrites an occupied key. Backgrounds and arrows no longer reuse core Bank Tags IDs. Removal compares the exact registered image object before deleting a key, preserving later replacements by another plugin.
- A pending registration is cancelled on disable. Cleanup from an older activation owns only its original image objects and cannot remove a newer activation's images.
- Toolbar, Potion Storage and source-toggle actions are bound to the actual menu entry created or converted by this plugin, with identifier/option/context checks. Matching text or a numeric identifier alone does not claim another plugin's action.
- Layout and virtual-potion handlers process native widget operations only; third-party RuneLite menu actions, including low-priority actions, pass through. Retired owned Storage controls remain protected from native vial operations without claiming arbitrary controls with similar labels.
- Saved data is confined to the existing betterbankorganising and betterbankorganising-engine groups. Import reads Bank Tags/Bank Tag Layouts source data explicitly and does not modify those source groups. Names are retained for existing-user compatibility.
- Event subscriptions, scroll listeners, overlays and the optional toolbar panel are removed through their matching lifecycle paths. UI controls are tracked by widget identity; native widget changes are scoped to the bank.

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot remain declared conflicts because they replace overlapping bank features. This plugin cannot guarantee compatibility with arbitrary third-party code that replaces the same interface or deliberately overwrites another plugin's registered values. Regression checks cover occupied sprite keys, foreign replacement during cleanup, lifecycle races, colliding menu identifiers and retained native operations.

The local 1.1.1 Storage setting only changes native button visibility. It creates no tab, proxy or forwarded menu action. Shift inventory swaps are opt-in, limited to the ordinary bank inventory, and promote only the existing native extra operation; third-party RuneLite actions at the top of a menu are retained.

Local1.2.0 item replacement settings expand only this plugin's tag filter and layout matching, using bundled explicit ID families. They do not rewrite bank containers, item definitions, source plugin data, saved item tags or requested layout IDs. A displayed replacement withdraws the actual bank item using the existing native slot route. There is no automatic upgrade, repair or charge action. Unknown same-name/minigame variants are excluded from the new rules.

Local1.2.1 adds three explicit upgrade paths and narrows the replacement-aware filter to the currently selected owned state. Both-direction selection is recalculated on bank builds; membership is not copied to variants. Existing source requests remain in the same layout indices and any automatic initial layout insertion uses the original tagged request, not a temporary counterpart. Neither upgrades nor cosmetics operate by item-name matching.

Local1.2.2 BUT I DO HAVE IT uses only explicit IDs12853/12851 for used/full Amulet of the damned. Other switches do not activate the pair. It inherits temporary slot matching and native withdrawal routing without changing memberships or saved item IDs.

Local1.2.4 extends only bundled positive-ID rules. Imbue-source families preserve enchantment, style and charges; each cape maps to its corresponding max form. No item repair, imbuing, cape-combination action, native definition/container mutation or external lookup is performed.
