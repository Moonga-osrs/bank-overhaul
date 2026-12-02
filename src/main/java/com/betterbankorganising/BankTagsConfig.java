/*
 * Copyright (c) 2018, Ron Young <https://github.com/raiyni>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.betterbankorganising;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup("betterbankorganising-engine")
public interface BankTagsConfig extends Config
{
    @ConfigSection(name = "Bank settings", description = "General bank controls", position = 10, closedByDefault = false)
    String BANK_SETTINGS = "bankSettings";

    @ConfigSection(name = "Bank tab settings", description = "Tabs, folders, layouts and item alternatives", position = 15, closedByDefault = true)
    String BANK_TAB_SETTINGS = "bankTabSettings";

    @ConfigItem(keyName = "upgradePath", name = "Upgrade path",
        description = "Temporarily show an owned item from the configured equipment or cape/max-cape path in the same slot. Keeps the saved item unchanged.", position = 12, section = BANK_TAB_SETTINGS)
    default boolean upgradePath() { return true; }

    @ConfigItem(keyName = "cosmeticReplacements", name = "Cosmetic replacements",
        description = "Temporarily show an owned normal or cosmetic counterpart in the same slot, in either direction. Keeps the saved item unchanged.", position = 13, section = BANK_TAB_SETTINGS)
    default boolean cosmeticReplacements() { return true; }

    @ConfigItem(keyName = "iDoHaveIt", name = "BUT I DO HAVE IT",
        description = "Temporarily show an owned equivalent: used/full Amulet of the damned, imbue-source variants, or usable locked/unlocked equipment (including ornamented versions). Works both ways.", position = 14, section = BANK_TAB_SETTINGS)
    default boolean iDoHaveIt() { return true; }

    @ConfigItem(keyName = "barrowsAndMoons", name = "BETA Barrows & moons",
        description = "One layout slot per armour piece: requested state, then 75, 50, 25, new, 100, and broken last. Moons: used, new, broken.", position = 15, section = BANK_TAB_SETTINGS)
    default boolean barrowsAndMoons() { return false; }

    @net.runelite.client.config.Range(min = 0, max = 30)
    @net.runelite.client.config.Units(net.runelite.client.config.Units.SECONDS)
    @ConfigItem(keyName = "replacementTooltipDelay", name = "Replacement tooltip delay",
        description = "Seconds to hover a temporary item alternative before showing the saved and displayed item names. Zero shows it immediately.", position = 16, section = BANK_TAB_SETTINGS)
    default int replacementTooltipDelay() { return 3; }

    @ConfigSection(name = "Potion Storage settings", description = "Potion organisation and withdrawal sources", position = 20, closedByDefault = false)
    String POTION_SETTINGS = "potionSettings";

    @ConfigItem(keyName = "sidePanel", name = "Sidepanel",
        description = "Show the organiser sidepanel and its toolbar button.", position = 30)
    default boolean sidePanel() { return false; }

    @ConfigItem(keyName = "takeFromStorage", name = "Take from storage",
        description = "On: use Potion Storage, falling back to Bank when empty. Off: use Bank only. The bank check/cross changes this same setting.", position = 14, section = POTION_SETTINGS)
    default boolean takeFromStorage() { return true; }

    @ConfigItem(keyName = "organisePotionStorage", name = "Organise potion storage",
        description = "Group potion storage into combat, utility, antifire, antidotes, skilling, mixes, other and unfinished potions.", position = 10, section = POTION_SETTINGS)
    default boolean organisePotionStorage() { return true; }

    @ConfigItem(keyName = "mergePotionMixes", name = "Merge mixes with normal potions",
        description = "Place barbarian mixes in their normal potion category instead of a separate Mixes group.", position = 11, section = POTION_SETTINGS)
    default boolean mergePotionMixes() { return false; }

    @ConfigItem(keyName = "divinePotionOrder", name = "Divine potions",
        description = "Within each category, show divine potions separately first, merged beside normal potions, or separately after.", position = 12, section = POTION_SETTINGS)
    default DivinePotionOrder divinePotionOrder() { return DivinePotionOrder.SEPARATED_FIRST; }

    @ConfigItem(keyName = "smoothPotionScrolling", name = "Smooth potion scrolling",
        description = "Animate mouse-wheel scrolling in organised potion storage. Scrollbar dragging stays immediate.", position = 13, section = POTION_SETTINGS)
    default boolean smoothPotionScrolling() { return true; }

    @ConfigItem(keyName = "dislikedPotions", name = "Disliked potions",
        description = "Saved potion enum IDs selected with the dislike buttons.", hidden = true)
    default String dislikedPotions() { return ""; }

    @ConfigItem(keyName = "importFromRuneLite", name = "Import bank tag tabs from runelite",
        description = "Import listed Bank Tags and Inventory Setups with folders from the current RuneLite profile. Existing tabs stay unchanged. Resets automatically.", hidden = true)
    default boolean importFromRuneLite() { return false; }

    @ConfigItem(keyName = "importFromFiles", name = "Legacy import action", description = "Compatibility key for earlier versions.", hidden = true)
    default boolean importFromFiles() { return false; }

    @ConfigItem(keyName = "groupAllTagTabs", name = "Group All tabs",
        description = "On: show all tabs together without folder lines. Off: show tabs under their folder headings.", position = 5, section = BANK_TAB_SETTINGS)
    default boolean groupAllTagTabs() { return false; }

    @ConfigItem(keyName = "smoothBankScrolling", name = "Smooth bank scrolling",
        description = "Animate mouse-wheel scrolling in the bank. Scrollbar dragging stays immediate. Independent of Potion Storage scrolling.", position = 6, section = BANK_SETTINGS)
    default boolean smoothBankScrolling() { return true; }

    @ConfigItem(keyName = "screenshotButtonPosition", name = "Screenshot button position",
        description = "Place the screenshot button inside the bank, under the tabs, next to Undo/Redo, or turn the button off. Screenshot menu actions remain available.", position = 7, section = BANK_SETTINGS)
    default ScreenshotButtonPosition screenshotButtonPosition() { return ScreenshotButtonPosition.IN_BANK; }

    @ConfigItem(keyName = "autoLayoutStyle", name = "Auto-layout style",
        description = "Arrange current equipment and inventory using Zigzag pairs of rows or the Presets equipment/inventory shape. Used by the first setup button and Manage > Auto layout.",
        position = 6, section = BANK_TAB_SETTINGS)
    default AutoLayoutStyle autoLayoutStyle() { return AutoLayoutStyle.ZIGZAG; }

    @ConfigItem(keyName = "shiftDragIntoFolders", name = "Shift + drag tab into folder",
        description = "Hold Shift while dropping a tab onto a folder to put it inside. Ordinary dragging still reorders tabs and folders.", position = 8, section = BANK_TAB_SETTINGS)
    default boolean shiftDragIntoFolders() { return true; }

    @ConfigItem(keyName = "shiftBankInventoryActions", name = "Shift-click bank inventory actions",
        description = "While banking, hold Shift to Eat/Wield/Drink/Configure/etc. instead of depositing. Enable Eat/Wield/Etc. in the Jagex bank settings too.", position = 9, section = BANK_SETTINGS)
    default boolean shiftBankInventoryActions() { return false; }

    @ConfigItem(keyName = "potionStorageButtonPosition", name = "Potion Storage button",
        description = "Show or hide the native Potion Storage button. Close remains available while Potion Storage is open.", position = 9, section = POTION_SETTINGS)
    default PotionStorageButtonPosition potionStorageButtonPosition() { return PotionStorageButtonPosition.SHOW; }

	@ConfigItem(
		keyName = "useTabs",
		name = "Use tabs",
		description = "Enable the ability to add tabs to your bank which allow fast access to tags.",
		position = 1, section = BANK_TAB_SETTINGS
	)
	default boolean tabs()
	{
		return true;
	}

	@ConfigItem(
		keyName = "rememberTab",
		name = "Remember last tab",
		description = "Enable the ability to remember last tab when closing/opening the bank.",
		position = 2, section = BANK_TAB_SETTINGS
	)
	default boolean rememberTab()
	{
		return true;
	}

	@ConfigItem(
		keyName = "position",
		name = "",
		description = "",
		hidden = true
	)
	default int position()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "position",
		name = "",
		description = ""
	)
	void position(int idx);

	@ConfigItem(
		keyName = "tab",
		name = "",
		description = "",
		hidden = true
	)
	default String tab()
	{
		return "";
	}

	@ConfigItem(
		keyName = "tab",
		name = "",
		description = ""
	)
	void tab(String tab);
}
