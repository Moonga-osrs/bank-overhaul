# Plugin compatibility

Bank Overhaul uses the following boundaries to avoid changing another plugin's state.

- Sprite registration runs on the client thread, allocates unused negative keys, and never overwrites an occupied key. Backgrounds and arrows no longer reuse core Bank Tags IDs. Removal compares the exact registered image object before deleting a key, preserving later replacements by another plugin.
- A pending registration is cancelled on disable. Cleanup from an older activation owns only its original image objects and cannot remove a newer activation's images.
- Toolbar, Potion Storage and source-toggle actions are bound to the actual menu entry created or converted by this plugin, with identifier/option/context checks. Matching text or a numeric identifier alone does not claim another plugin's action.
- Layout and virtual-potion handlers process native widget operations only; third-party RuneLite menu actions, including low-priority actions, pass through. Retired owned Storage controls remain protected from native vial operations without claiming arbitrary controls with similar labels.
- Saved data is confined to the existing betterbankorganising and betterbankorganising-engine groups. Import reads Bank Tags/Bank Tag Layouts source data explicitly and does not modify those source groups. Names are retained for existing-user compatibility.
- Event subscriptions, scroll listeners, overlays and the optional toolbar panel are removed through their matching lifecycle paths. UI controls are tracked by widget identity; native widget changes are scoped to the bank.

Bank Tags, Bank Tag Layouts, Bank Tag Folders, Potion Storage and Bank Screenshot remain declared conflicts because they replace overlapping bank features. This plugin cannot guarantee compatibility with arbitrary third-party code that replaces the same interface or deliberately overwrites another plugin's registered values. Regression checks cover occupied sprite keys, foreign replacement during cleanup, lifecycle races, colliding menu identifiers and retained native operations.
