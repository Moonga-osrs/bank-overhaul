# Item replacement rules

Version 1.0.9. Automatic display matching retains saved tags and layout IDs. Only an explicit Save shown item or Save all shown replacements action changes the saved request. Withdrawals use the displayed real bank item through the existing native bank-slot mapping; no extra click or automated repair is introduced.

## Controls

- Upgrade path: default On; three owner-supplied paths: Tormented bracelet -> ornamented bracelet -> Confliction gauntlets; Anguish -> ornamented Anguish -> Rupture; Torture -> ornamented Torture -> Rancour -> Rancour(s). Keep the requested owned item, try subsequent steps in order, then earlier steps in reverse order. It works in both directions. Cosmetic selection cannot reorder these explicit steps. No inferred stats/value rankings.
- Cosmetic replacements: default On;160 explicit cosmetic families. Normal items and ornaments match in either direction. The requested available appearance wins; otherwise take the first owned listed counterpart. Charge states stay separate. Coverage includes clue jewellery/dragon kits, raid ornaments, selected league/Bounty Hunter cosmetics, crystal/Graceful/Eye recolours and state-specific Ahrim/Echo Ahrim pairs. Unsupported cosmetics are not guessed.
- BUT I DO HAVE IT: default On;71 explicit families: 38 imbue-origin groups, used/full Amulet of the damned, 31 usable locked/unlocked counterpart pairs and one eight-form Avernic treads family. Keep the requested owned version, otherwise temporarily use the other in the same slot. Works in both directions; does not enable arbitrary same-name matching.
- BETA Barrows & moons: default Off;30 armour families, comprising18 standard Barrows pieces,3 Echo Ahrim pieces and9 Moons pieces. Barrows weapons are outside this armour-specific switch. The requested usable state wins when owned. Fallback order75,50,25,new,100,broken; saved broken requests prefer usable pieces. Moons uses used,new,broken. Broken is a real owned broken item, not an invented stack. If nothing is owned, the existing missing-layout-item display remains.

## Data and isolation

`src/main/resources/com/betterbankorganising/item-replacements.csv` contains positive IDs only; no runtime name matching or external lookups. Cosmetic families never merge charged/uncharged weapons, damaged/repaired Torva, unfortified/fortified wards, unrelated minigame copies or different equipment slots. The armour setting explicitly permits degradation states. Both switches compose for Echo Ahrim. Existing explicit variation tags remain saved; no tag rewrite/migration is performed. Changed controls refresh the bank on the client thread with the current library-session guard.

Sources: [ornament-kit relationships](https://oldschool.runescape.wiki/w/Ornament_kit), [Moons states](https://oldschool.runescape.wiki/w/Blood_Moon_chestplate), and constants from the supported RuneLite1.13.8 API. Facts are recorded as explicit mappings. No wiki prose or imagery is packaged. RuneLite attribution is retained in THIRD_PARTY_NOTICES.md.

## Validation

Automated coverage checks disabled/independent switches, exact Barrows fallback order, usable-before-broken selection, Moons minigame exclusion, charge/functional-upgrade isolation, composed Echo Ahrim states, tag filtering without config writes, real bank quantity checks, and a complete layout rebuild retaining the original ID with one slot. A separate regression checks an empty original placeholder beside an owned75 variant: the latter fills the original slot and the placeholder does not get appended or saved as another layout item. Full check/jar passes209 tests. Manual appearance, withdrawal, setting changes and bank reopening require client testing.

## Temporary slot contract (1.0.6)

Replacement visibility never grants actual tag membership. For each tagged request, bank filtering selects one owned candidate using current quantities. A missing original placeholder is suppressed while a usable counterpart is owned. When no candidate is owned, the original missing/placeholder display is retained. With settings Off, normal saved membership applies again. A live bank rebuild recalculates from current quantities; no replacement selection is persisted.

A layout keeps its original requested ID at its original index, even while drawing a different actual ID. Any new layout slot for a previously tagged request uses the original tag's requested ID, not the temporarily displayed counterpart. Unassigned family states and placeholders are not appended as extra layout items. Explicit separately stored requests are preserved. Existing native bank-slot routing withdraws the displayed real item.

Added tests cover Ancestral/Twisted Ancestral in both directions, no extra visibility when both are owned, restoration and missing-placeholder behavior, all three ordered upgrade chains, backward fallback, both switches enabled, a complete layout with the replacement at index3 and unchanged saved ID, and withdrawal mapped to the actual item's bank slot. Manual client verification remains pending.

adds the first explicit variant pair, controlled solely by BUT I DO HAVE IT. Tests verify its independent setting, used/full candidate order, one visible item, original restoration, reverse fallback, unchanged source membership/layout index and native withdrawal of the displayed item.

: duplicating a displayed replacement or Storage dose copies the saved request at the source layout index, preserving the original item/dose contract. No new replacement families are added.

## Imbue origins and max capes (1.0.6)

Added38 origin-equivalence families:10 ring-state families (nine ring types, suffering recoil state separate), two Salve enchantments,11 Black mask charge counts and15 Slayer helmet styles. Each has the three supported origins. The nine rings are Berserker, Archer, Seers, Warrior, gods, Tyrannical, Treasonous, suffering and Granite. No unimbued counterpart, LMS clone, different mask charge, different helmet colour or different Salve enchantment is admitted. No generic name search is performed. Wristbands have no repeated three-origin family in the supported API and are not guessed from beta content.

Added15 cape paths (18 total including the three jewellery paths). Fourteen pair the original cape/device with its own max version: fire, infernal, three god capes, their three imbued capes, imbued ancient, Ardougne4, mythical, accumulator, assembler and Masori assembler. Dizana's charged quiver -> blessed quiver -> Dizana's max cape is the fifteenth. Usable locked forms appear beside their normal step. Broken/mangled, uncharged quivers, hoods and generic Max cape are excluded; fire does not cross into infernal and unimbued god capes do not cross into imbued capes. Existing forward/backward temporary-slot rules apply.

Sources checked: [Max cape variants](https://oldschool.runescape.wiki/w/Max_cape#Variants), [Soul Wars rewards](https://oldschool.runescape.wiki/w/Soul_Wars/Rewards), [Nightmare Zone imbues](https://oldschool.runescape.wiki/w/Nightmare_Zone) and supported RuneLite1.13.8 public constants. The direct Scroll of Imbuing URL was blocked; equivalent supported source information was checked through indexed wiki results. No beta-only IDs or wiki prose are bundled.

Six added regression tests cover all ring origins and exclusions, armour/salve charge/style boundaries, each cape pair both ways, Dizana order/locked states/exclusions, single selected origin with original membership retained, and full layout rendering/native withdrawal for rings/capes/quivers. Client testing remains pending.

## Delayed hover explanation (local1.0.7)

Replacement tooltip delay under Bank tab settings defaults to3 seconds. Only a currently shown explicit alternative to the saved request qualifies. The tooltip displays saved and shown names and resets when the target/context changes. No item data is persisted. Layouts use the saved item at that exact index; non-layout tabs use the original tagged request.


## Explicit save actions and new variants (1.0.9)

Temporary alternatives show a small cyan corner marker and the existing delayed Saved/Shown explanation (default three seconds). Right-click Save shown item changes the clicked slot in this tab. The Save all shown replacements footer button appears only while the active tab contains alternatives; Manage offers the same action. It includes offscreen cells, writes one new layout and groups the edit into one undo step. Non-layout tabs update their own membership without adding a layout. Unchanged slots, other tabs and duplicate slots that still request the original item retain their data. Menu/footer actions validate context and current bank stock before saving; merely hovering never changes memberships.

The locked family list follows [(l)](https://oldschool.runescape.wiki/w/%28l%29): rune/divine rune pouches, infernal capes/max capes, Dizana variants, Void/elite Void pieces, Fighter torso, ancient sceptre and the four elemental sceptres. Ornamented locked counterparts compose with Cosmetic replacements; damage, charges and functional variants remain separate. Only the eight ordinary [Avernic treads](https://oldschool.runescape.wiki/w/Avernic_treads) forms are included: base, pr, pe, et, pr-pe, pr-et, pe-et, max. Keep the saved owned form first, then try alternatives in that order. Replacements remain in the same slot until explicitly saved.
