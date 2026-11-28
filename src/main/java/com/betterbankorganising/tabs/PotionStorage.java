/*
 * Copyright (c) 2024, Adam <Adam@sigterm.info>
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
package com.betterbankorganising.tabs;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.ScriptID;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import com.betterbankorganising.BankTag;
import com.betterbankorganising.BetterBankOrganisingPlugin;

class Potion
{
	int enumId;
	int idx;
	EnumComposition potionEnum;
	int itemId;
	int doses;
	int withdrawDoses;

	int withdrawChildId()
	{
		return idx * PotionStorage.COMPONENTS_PER_POTION;
	}

	int dosesChildId()
	{
		return withdrawChildId() + 1;
	}
}

@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
@Slf4j
class PotionStorage
{
	static final int BANKTAB_POTIONSTORE = 15;
	static final int COMPONENTS_PER_POTION = 5;

	private final Client client;
	private final BetterBankOrganisingPlugin plugin;
	private final ItemManager itemManager;
	private final BankSearch bankSearch;
	private final PotionStorageOrganiser organiser;
    private final com.betterbankorganising.BankTagsConfig preferences;
    private final net.runelite.client.config.ConfigManager config;

	private Potion[] potions;
    private Potion[] indexedPotions;
    private final java.util.Map<Integer, Potion> families = new java.util.HashMap<>();
	boolean cachePotions;
	private boolean layout;
	private Set<Integer> potionStoreVars;
    private Widget triggerWidget;
    private int[] triggerSnapshot;
    private final java.util.Map<Integer, StockWatch> stockWatches = new java.util.HashMap<>();
    private int lastStockEnum = -1;
    private StockWatch lastStockContext;
    private volatile boolean clearStocksRequested;

    private static final class StockWatch
    {
        int ticks = 100;
        final long profile;
        final String account;
        final Widget bank;
        StockWatch(long profile, String account, Widget bank) { this.profile = profile; this.account = account; this.bank = bank; }
    }

    private long profileId() { return config.getProfile() == null ? Long.MIN_VALUE : config.getProfile().getId(); }

	@Subscribe
	public void onClientTick(ClientTick event)
	{
        if (clearStocksRequested) { clearStockWatches(); clearStocksRequested = false; }
        refreshTriggers();
		if (cachePotions)
		{
			log.debug("Rebuilding potions");
			cachePotions = false;
			rebuildPotions();

		}
        refreshWatchedStock();
        if (layout)
        {
            layout = false;
            if (plugin.getActiveBankTag() != null) bankSearch.layoutBank();
        }
	}

    private void refreshTriggers()
    {
        Widget widget = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        int[] triggers = widget == null ? null : widget.getVarTransmitTrigger();
        if (widget == triggerWidget && Arrays.equals(triggers, triggerSnapshot)) return;
        triggerWidget = widget; triggerSnapshot = triggers == null ? null : triggers.clone();
        potionStoreVars = triggers == null ? null : new HashSet<>();
        if (triggers != null) Arrays.stream(triggers).forEach(potionStoreVars::add);
    }

    private void watch(Potion potion)
    {
        if (clearStocksRequested) { clearStockWatches(); clearStocksRequested = false; }
        Widget bank = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (potion != null && bank != null)
        {
            StockWatch watched = new StockWatch(profileId(), config.getRSProfileKey(), bank);
            stockWatches.put(potion.enumId, watched); lastStockEnum = potion.enumId; lastStockContext = watched;
        }
    }

    @Subscribe
    public void onItemContainerChanged(net.runelite.api.events.ItemContainerChanged event)
    {
        StockWatch previous = lastStockContext;
        if (clearStocksRequested || event.getContainerId() != net.runelite.api.gameval.InventoryID.INV || previous == null || potions == null
            || previous.profile != profileId() || !java.util.Objects.equals(previous.account, config.getRSProfileKey())
            || previous.bank != client.getWidget(InterfaceID.Bankmain.ITEMS) || client.getGameState() != net.runelite.api.GameState.LOGGED_IN) return;
        // Withdraw-X may be entered after the short polling window; the inventory update starts a fresh one.
        for (Potion potion : potions) if (potion != null && potion.enumId == lastStockEnum) { watch(potion); break; }
    }

    private void clearStockWatches() { stockWatches.clear(); lastStockEnum = -1; lastStockContext = null; }

    private void refreshWatchedStock()
    {
        if (stockWatches.isEmpty()) return;
        Widget bank = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN || bank == null || potions == null)
        { clearStockWatches(); return; }
        var iterator = stockWatches.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next(); StockWatch watched = entry.getValue();
            if (--watched.ticks <= 0 || watched.bank != bank || watched.profile != profileId()
                || !java.util.Objects.equals(watched.account, config.getRSProfileKey())) { iterator.remove(); continue; }
            Potion potion = null;
            for (Potion candidate : potions) if (candidate != null && candidate.enumId == entry.getKey()) { potion = candidate; break; }
            if (potion == null) { iterator.remove(); continue; }
            client.runScript(ScriptID.POTIONSTORE_DOSES, potion.enumId); int doses = client.getIntStack()[0];
            client.runScript(ScriptID.POTIONSTORE_WITHDRAW_DOSES, potion.enumId); int withdrawn = client.getIntStack()[0];
            if (withdrawn <= 0 || potion.potionEnum.getIntValue(withdrawn) <= 0) withdrawn = potion.withdrawDoses;
            if (potion.doses != doses || potion.withdrawDoses != withdrawn)
            {
                potion.doses = doses; potion.withdrawDoses = withdrawn; potion.itemId = potion.potionEnum.getIntValue(withdrawn);
                layout = true;
            }
        }
    }

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() == ScriptID.POTIONSTORE_BUILD) organiser.beginNativeBuild();
		else if (event.getScriptId() == 6557) organiser.beginResize();
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == ScriptID.POTIONSTORE_BUILD) organiser.request();
		else if (event.getScriptId() == 6557) organiser.endResize();
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		organiser.tick();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
        if ("betterbankorganising-engine".equals(event.getGroup()) && "takeFromStorage".equals(event.getKey()))
        { clearStocksRequested = true; }
		if ("betterbankorganising-engine".equals(event.getGroup()) &&
			("organisePotionStorage".equals(event.getKey()) || "mergePotionMixes".equals(event.getKey()) || "divinePotionOrder".equals(event.getKey())
				|| "smoothPotionScrolling".equals(event.getKey()) || PotionDislikes.KEY.equals(event.getKey()) || PotionBankSettings.KEY.equals(event.getKey()))) organiser.request();
	}

	void restoreOrganisation() { clearStockWatches(); organiser.restore(); }
	void registerOrganisation() { organiser.register(); }
	void unregisterOrganisation() { clearStocksRequested = true; organiser.unregister(); }

	@Subscribe(priority = 100)
	public void onMenuEntryAdded(MenuEntryAdded event) { organiser.onMenuEntryAdded(event); }

	@Subscribe(priority = 100)
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        organiser.onMenuOptionClicked(event);
        if (!event.isConsumed() && event.getParam1() == InterfaceID.Bankmain.POTIONSTORE_ITEMS && potions != null
            && (event.getMenuAction() == net.runelite.api.MenuAction.CC_OP || event.getMenuAction() == net.runelite.api.MenuAction.CC_OP_LOW_PRIORITY))
            for (Potion potion : potions) if (potion != null && (event.getParam0() == potion.withdrawChildId() || event.getParam0() == potion.dosesChildId()))
            { watch(potion); break; }
    }

	// Use varp change event instead of a widget change listener so that we can recache the potions prior to
	// the cs2 vm running.
	@Subscribe
	public void onVarbitChanged(VarbitChanged varbitChanged)
	{
		int id = varbitChanged.getVarpId();;
		if (potionStoreVars != null && potionStoreVars.contains(id) // quantity changing
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_1 // doses changing
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_2
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_3
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_4
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_5
			|| id == VarPlayerID.POTIONSTORE_BASE_VAR_6)
		{
			cachePotions = true;
			layout = true; // trigger a bank rebuild
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload())
		{
			log.debug("Invalidating potions");
			potions = null;
            clearStockWatches(); cachePotions = false; layout = false;
            potionStoreVars = null; triggerWidget = null; triggerSnapshot = null;
			organiser.clear();
		}
	}

	private void rebuildPotions()
	{
		var potionStorePotions = client.getEnum(EnumID.POTIONSTORE_POTIONS);
		var potionStoreUnfinishedPotions = client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS);
		potions = new Potion[potionStorePotions.size() + potionStoreUnfinishedPotions.size()];
		int potionsIdx = 0;
		for (EnumComposition e : new EnumComposition[]{potionStorePotions, potionStoreUnfinishedPotions})
		{
			for (int potionEnumId : e.getIntVals())
			{
				var potionEnum = client.getEnum(potionEnumId);
				client.runScript(ScriptID.POTIONSTORE_DOSES, potionEnumId);
				int doses = client.getIntStack()[0];
				client.runScript(ScriptID.POTIONSTORE_WITHDRAW_DOSES, potionEnumId);
				int withdrawDoses = client.getIntStack()[0];

                if (withdrawDoses <= 0) for (int dose = 4; dose >= 1; dose--)
                    if (potionEnum.getIntValue(dose) > 0) { withdrawDoses = dose; break; }
				if (withdrawDoses > 0 && potionEnum.getIntValue(withdrawDoses) > 0)
				{
					Potion p = new Potion();
					p.idx = potionsIdx;
					p.enumId = potionEnumId;
					p.potionEnum = potionEnum;
					p.itemId = potionEnum.getIntValue(withdrawDoses);
					p.doses = doses;
					p.withdrawDoses = withdrawDoses;
					potions[potionsIdx] = p;

					if (log.isDebugEnabled())
					{
						log.debug("Potion store has {} doses of {}", p.doses, itemManager.getItemComposition(p.itemId).getName());
					}
				}

				++potionsIdx;
			}
		}
	}

	int matches(Set<Integer> bank, int itemId)
	{
		if (itemId == ItemID.VIAL_EMPTY)
		{
			if (hasVialsInPotionStorage())
			{
				return ItemID.VIAL_EMPTY;
			}

			return -1;
		}

        Potion potion = forItem(itemId);
        return potion != null && potion.withdrawDoses > 0 && potion.doses >= potion.withdrawDoses ? potion.itemId : -1;
	}

	int count(int itemId)
	{
		if (itemId == ItemID.VIAL_EMPTY)
		{
			return getVialsInPotionStorage();
		}

        Potion potion = forItem(itemId);
        return potion == null || potion.withdrawDoses <= 0 ? 0 : potion.doses / potion.withdrawDoses;
	}

	Potion findPotion(int itemId) { return forItem(itemId); }

	java.util.List<Potion> availablePotions()
	{
		return potions == null ? java.util.Collections.emptyList() : Arrays.stream(potions).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toList());
	}

    static final class Choice
    {
        final int itemId, quantity;
        final PotionWithdrawalPolicy.Source source;
        Choice(int itemId, int quantity, PotionWithdrawalPolicy.Source source)
        { this.itemId = itemId; this.quantity = quantity; this.source = source; }
    }

    private int realItem(int id)
    {
        var definition = itemManager.getItemComposition(id);
        return definition != null && definition.getPlaceholderTemplateId() >= 0 && definition.getPlaceholderId() > 0
            ? definition.getPlaceholderId() : id;
    }

    Potion forItem(int item)
    {
        if (potions == null || item <= 0) return null;
        if (indexedPotions != potions)
        {
            families.clear();
            for (Potion p : potions) if (p != null) for (int dose = 1; dose <= 4; dose++)
            { int id = p.potionEnum.getIntValue(dose); if (id > 0) families.put(id, p); }
            indexedPotions = potions;
        }
        item = realItem(item);
        Potion p = families.get(item);
        if (p == null) return null;
        if (p.itemId == item) return p;
        for (int dose = 1; dose <= 4; dose++) if (p.potionEnum.getIntValue(dose) == item)
        {
            Potion variant = new Potion(); variant.enumId = p.enumId; variant.idx = p.idx; variant.potionEnum = p.potionEnum;
            variant.itemId = item; variant.withdrawDoses = dose; variant.doses = p.doses; return variant;
        }
        return null;
    }

    Choice choice(int item)
    {
        Potion variant = forItem(item);
        if (variant == null) return null;
        var bank = client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK);
        int bankQuantity = bank == null ? 0 : bank.count(variant.itemId);
        int storedQuantity = count(variant.itemId);
        var source = PotionWithdrawalPolicy.choose(preferences.takeFromStorage(), bankQuantity, storedQuantity);
        return new Choice(variant.itemId, source == PotionWithdrawalPolicy.Source.BANK ? bankQuantity
            : source == PotionWithdrawalPolicy.Source.POTION_STORAGE ? storedQuantity : 0, source);
    }

    /** Route only the current user operation; dose selection is always performed by the player. */
    boolean routeWithdrawal(MenuOptionClicked event, int displayedItem)
    {
        var action = event.getMenuAction();
        if (action != net.runelite.api.MenuAction.CC_OP && action != net.runelite.api.MenuAction.CC_OP_LOW_PRIORITY) return false;
        int op = event.getId();
        boolean withdraw = op >= 1 && op <= 8 && event.getMenuOption() != null && event.getMenuOption().startsWith("Withdraw-");
        boolean dose = (op & 0xffff) == 11 && (op >> 16) >= 7 && (op >> 16) <= 10;
        if (!withdraw && !dose) return false;
        Choice selected = choice(displayedItem);
        if (selected == null) return false;
        var menu = event.getMenuEntry();
        if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN
            || (menu.getItemId() > 0 && menu.getItemId() != displayedItem)
            || selected.source == PotionWithdrawalPolicy.Source.NONE)
        { event.consume(); return true; }
        if (selected.source == PotionWithdrawalPolicy.Source.BANK)
        {
            var bank = client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK);
            int slot = bank == null ? -1 : bank.find(selected.itemId);
            if (dose || slot < 0) { event.consume(); return true; }
            menu.setParam1(InterfaceID.Bankmain.ITEMS); menu.setParam0(slot); menu.setItemId(selected.itemId); return true;
        }
        Potion requested = forItem(selected.itemId);
        Potion current = requested == null ? null : families.get(selected.itemId);
        if (withdraw && requested != null && current != null && requested.withdrawDoses != current.withdrawDoses)
        {
            event.consume();
            client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "",
                "Select " + requested.withdrawDoses + " doses in Potion Storage first, then withdraw again.", null);
            return true;
        }
        if (current == null || current.doses < current.withdrawDoses
            || (dose && current.potionEnum.getIntValue((op >> 16) - 6) <= 0))
        { event.consume(); return true; }
        prepareWidgets();
        Widget content = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        int child = dose ? current.dosesChildId() : current.withdrawChildId();
        if (content == null || content.getChild(child) == null) { event.consume(); return true; }
        watch(current);
        menu.setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS); menu.setParam0(child); menu.setItemId(-1);
        if (dose) menu.setIdentifier((op >> 16) - 1);
        return true;
    }

	boolean hasVialsInPotionStorage()
	{
		return getVialsInPotionStorage() > 0;
	}

	int getVialsInPotionStorage()
	{
		return client.getVarpValue(VarPlayerID.POTIONSTORE_VIALS);
	}

	int getVialsChildIdx()
	{
		return hasVialsInPotionStorage() && potions != null ? potions.length * COMPONENTS_PER_POTION + 4 : -1;
	}

	void prepareWidgets()
	{
		// if the potion store hasn't been opened yet, the client components won't have been made yet.
		// they need to exist for the click to work correctly.
		Widget potStoreContent = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
		if (potStoreContent == null || potions == null) return;
		if (potStoreContent.getChildren() == null)
		{
			int childIdx = 0;
			for (int i = 0; i < potions.length; ++i) // NOPMD: ForLoopCanBeForeach
			{
				for (int j = 0; j < COMPONENTS_PER_POTION; ++j)
				{
					potStoreContent.createChild(childIdx++, WidgetType.GRAPHIC);
				}
			}

			// Add widgets so that we can also take out vials
			potStoreContent.createChild(childIdx++, WidgetType.GRAPHIC);
			potStoreContent.createChild(childIdx++, WidgetType.RECTANGLE);
			potStoreContent.createChild(childIdx++, WidgetType.TEXT);
			potStoreContent.createChild(childIdx++, WidgetType.RECTANGLE);
			potStoreContent.createChild(childIdx++, WidgetType.TEXT);
		}
	}
}
