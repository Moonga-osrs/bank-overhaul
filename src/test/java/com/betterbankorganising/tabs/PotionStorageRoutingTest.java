package com.betterbankorganising.tabs;

import com.betterbankorganising.*;
import java.util.*;
import net.runelite.api.*;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionStorageRoutingTest
{
    private final Client client = mock(Client.class);
    private final BankTagsConfig config = mock(BankTagsConfig.class);
    private final ItemManager items = mock(ItemManager.class);
    private final ItemContainer bank = mock(ItemContainer.class);
    private final net.runelite.client.config.ConfigManager account = mock(net.runelite.client.config.ConfigManager.class);
    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final BankSearch search = mock(BankSearch.class);
    private final PotionStorage storage = new PotionStorage(client, plugin, items,
        search, mock(PotionStorageOrganiser.class), config, account);
    private final Potion potion = new Potion();
    private final Widget nativeIcon = mock(Widget.class);
    private final Map<Integer, Integer> quantities = new HashMap<>();
    private final boolean[] enabled = {true};

    @Before public void setup() throws Exception
    {
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(account.getRSProfileKey()).thenReturn("synthetic-a");
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(mock(Widget.class));
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(bank.count(anyInt())).thenAnswer(i -> quantities.getOrDefault(i.getArgument(0), 0));
        when(bank.find(anyInt())).thenAnswer(i -> quantities.getOrDefault(i.getArgument(0), 0) > 0 ? 7 : -1);
        when(config.takeFromStorage()).thenAnswer(i -> enabled[0]);
        ItemComposition normal = mock(ItemComposition.class); when(normal.getPlaceholderTemplateId()).thenReturn(-1);
        when(items.getItemComposition(anyInt())).thenReturn(normal);
        ItemComposition placeholder = mock(ItemComposition.class);
        when(placeholder.getPlaceholderTemplateId()).thenReturn(14401); when(placeholder.getPlaceholderId()).thenReturn(1004);
        when(items.getItemComposition(2004)).thenReturn(placeholder);
        potion.idx = 2; potion.enumId = 50; potion.itemId = 1004; potion.withdrawDoses = 4; potion.doses = 20;
        potion.potionEnum = mock(EnumComposition.class);
        for (int dose = 1; dose <= 4; dose++) when(potion.potionEnum.getIntValue(dose)).thenReturn(1000 + dose);
        java.lang.reflect.Field cached = PotionStorage.class.getDeclaredField("potions"); cached.setAccessible(true); cached.set(storage, new Potion[]{potion});
        Widget nativeContent = mock(Widget.class);
        when(nativeContent.getChildren()).thenReturn(new Widget[0]); when(nativeContent.getChild(anyInt())).thenReturn(nativeIcon);
        when(nativeIcon.getOnOpListener()).thenReturn(new Object[]{ScriptID.POTIONSTORE_DOSE_CHANGE});
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS)).thenReturn(nativeContent);
        quantities.put(1004, 42);
    }

    private int[] liveStock()
    {
        int[] stock = {356 * 4}, stack = {0}; potion.doses = stock[0];
        when(client.getIntStack()).thenReturn(stack);
        doAnswer(i -> {stack[0] = stock[0]; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_DOSES), eq(50));
        doAnswer(i -> {stack[0] = 4; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_WITHDRAW_DOSES), eq(50));
        return stock;
    }

    @Test public void twoOrdinaryWithdrawalsUpdate356To354WithoutTabSwitchOrWholeCacheRebuild()
    {
        int[] stock = liveStock(); when(plugin.getActiveBankTag()).thenReturn(id -> true);
        for (int i = 0; i < 2; i++)
        {
            MenuOptionClicked click = event("Withdraw-1", 2, 1004); storage.onMenuOptionClicked(click);
            storage.routeWithdrawal(click, 1004); assertFalse(click.isConsumed());
            verify(click.getMenuEntry()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        }
        assertFalse(storage.cachePotions); assertEquals(356, storage.count(1004));
        storage.onClientTick(new net.runelite.api.events.ClientTick()); assertEquals(356, storage.count(1004));
        stock[0] -= 8; storage.onClientTick(new net.runelite.api.events.ClientTick());
        assertEquals(354, storage.count(1004)); assertEquals(354, storage.choice(1004).quantity); verify(search).layoutBank();
        storage.onClientTick(new net.runelite.api.events.ClientTick()); verify(search, times(1)).layoutBank();
        verify(client, never()).getEnum(anyInt());
        verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
    }

    @Test public void initiallyMissingQuantityTriggersAreLearnedLaterAndFollowChangedArrays()
    {
        Widget content = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        storage.onClientTick(new net.runelite.api.events.ClientTick());
        net.runelite.api.events.VarbitChanged changed = new net.runelite.api.events.VarbitChanged(); changed.setVarpId(777);
        when(content.getVarTransmitTrigger()).thenReturn(new int[]{777});
        storage.onClientTick(new net.runelite.api.events.ClientTick()); storage.onVarbitChanged(changed); assertTrue(storage.cachePotions);
        storage.cachePotions = false;
        when(content.getVarTransmitTrigger()).thenReturn(new int[]{888}); storage.onClientTick(new net.runelite.api.events.ClientTick());
        storage.onVarbitChanged(changed); assertFalse(storage.cachePotions);
        changed.setVarpId(888); storage.onVarbitChanged(changed); assertTrue(storage.cachePotions);
        storage.onWidgetClosed(new net.runelite.api.events.WidgetClosed(InterfaceID.BANKMAIN, 0, true));
        storage.onVarbitChanged(changed); assertFalse(storage.cachePotions);
    }

    @Test public void targetedStockPollingExpiresAndCannotReadAnotherAccountsStock()
    {
        liveStock(); storage.routeWithdrawal(event("Withdraw-1", 2, 1004), 1004);
        for (int i = 0; i < 102; i++) storage.onClientTick(new net.runelite.api.events.ClientTick());
        verify(client, times(99)).runScript(ScriptID.POTIONSTORE_DOSES, 50);
        storage.routeWithdrawal(event("Withdraw-1", 2, 1004), 1004);
        when(account.getRSProfileKey()).thenReturn("synthetic-b"); storage.onClientTick(new net.runelite.api.events.ClientTick());
        verify(client, times(99)).runScript(ScriptID.POTIONSTORE_DOSES, 50);
    }

    @Test public void delayedWithdrawXInventoryConfirmationRestartsTheCounterRefresh()
    {
        int[] stock = liveStock(); storage.routeWithdrawal(event("Withdraw-X", 6, 1004), 1004);
        for (int i = 0; i < 102; i++) storage.onClientTick(new net.runelite.api.events.ClientTick());
        assertEquals(356, storage.count(1004)); stock[0] -= 8;
        storage.onItemContainerChanged(new net.runelite.api.events.ItemContainerChanged(InventoryID.INV, mock(ItemContainer.class)));
        storage.onClientTick(new net.runelite.api.events.ClientTick()); assertEquals(354, storage.count(1004));
        verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
    }

    private int[] nativeDoseBuild()
    {
        potion.itemId = 1003; potion.withdrawDoses = 3; potion.doses = 12;
        EnumComposition finished = mock(EnumComposition.class), unfinished = mock(EnumComposition.class);
        when(finished.size()).thenReturn(1); when(finished.getIntVals()).thenReturn(new int[]{50});
        when(unfinished.getIntVals()).thenReturn(new int[0]);
        when(client.getEnum(EnumID.POTIONSTORE_POTIONS)).thenReturn(finished);
        when(client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS)).thenReturn(unfinished);
        when(client.getEnum(50)).thenReturn(potion.potionEnum);
        int[] stack = {0}, dose = {3}; when(client.getIntStack()).thenReturn(stack);
        doAnswer(i -> {stack[0] = 12; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_DOSES), any());
        doAnswer(i -> {stack[0] = dose[0]; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_WITHDRAW_DOSES), any());
        return dose;
    }

    @Test public void differentDoseRequiresManualSelectionAndNeverQueuesAWithdrawal()
    {
        int[] dose = nativeDoseBuild();
        MenuOptionClicked click = event("Withdraw-1", 2, 1004);
        assertTrue(storage.routeWithdrawal(click, 1004)); assertTrue(click.isConsumed());
        verify(client).addChatMessage(eq(ChatMessageType.CONSOLE), eq(""), contains("Select 4 doses"), isNull());
        dose[0] = 4; storage.cachePotions = true;
        for (int i = 0; i < 110; i++) storage.onClientTick(new net.runelite.api.events.ClientTick());
        verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
        verify(click.getMenuEntry(), never()).setParam0(anyInt());
        MenuOptionClicked next = event("Withdraw-1", 2, 1004);
        storage.routeWithdrawal(next, 1004); assertFalse(next.isConsumed());
        verify(next.getMenuEntry()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
    }

    @Test public void fewerThanFourTotalDosesUsesBankWithoutAttemptingToMakeAFourDosePotion()
    {
        nativeDoseBuild(); potion.doses = 3;
        MenuOptionClicked click = event("Withdraw-1", 2, 1004); storage.routeWithdrawal(click, 1004);
        assertFalse(click.isConsumed()); verify(click.getMenuEntry()).setParam1(InterfaceID.Bankmain.ITEMS);
        verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
    }

    private MenuOptionClicked event(String option, int op, int item)
    {
        MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF); when(entry.getType()).thenReturn(MenuAction.CC_OP);
        when(entry.getOption()).thenReturn(option); when(entry.getIdentifier()).thenReturn(op); when(entry.getItemId()).thenReturn(item);
        return new MenuOptionClicked(entry);
    }

    @Test public void storagePreferenceReplacesASameDoseBankStackAndFallsBackImmediatelyWhenEmpty()
    {
        assertEquals(PotionWithdrawalPolicy.Source.POTION_STORAGE, storage.choice(1004).source);
        assertEquals(5, storage.choice(1004).quantity);
        for (int op = 1; op <= 8; op++)
        {
            MenuOptionClicked click = event("Withdraw-1", op, 1004); assertTrue(storage.routeWithdrawal(click, 1004));
            assertFalse(click.isConsumed()); verify(click.getMenuEntry()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
            verify(click.getMenuEntry()).setParam0(10);
        }
        potion.doses = 3; // Not enough for the displayed four-dose potion.
        MenuOptionClicked bankClick = event("Withdraw-1", 1, 1004);
        storage.routeWithdrawal(bankClick, 1004); verify(bankClick.getMenuEntry()).setParam1(InterfaceID.Bankmain.ITEMS);
        verify(bankClick.getMenuEntry()).setParam0(7); assertEquals(42, storage.choice(1004).quantity);
        MenuOptionClicked strict = event("Withdraw-1", 1, 1004); storage.routeWithdrawal(strict, 1004);
        assertFalse(strict.isConsumed()); verify(strict.getMenuEntry()).setParam1(InterfaceID.Bankmain.ITEMS);
    }

    @Test public void offUsesBankOnlyAndPlaceholderOrOtherDoseIsNotStock()
    {
        enabled[0] = false;
        assertEquals(PotionWithdrawalPolicy.Source.BANK, storage.choice(1004).source);
        quantities.clear(); quantities.put(1001, 7);
        assertEquals(PotionWithdrawalPolicy.Source.NONE, storage.choice(2004).source);
        MenuOptionClicked click = event("Withdraw-All", 7, 1004); storage.routeWithdrawal(click, 1004);
        assertTrue(click.isConsumed()); verify(click.getMenuEntry(), never()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        potion.doses = 0;
        assertEquals(PotionWithdrawalPolicy.Source.NONE, storage.choice(1004).source);
        MenuOptionClicked empty = event("Withdraw-1", 1, 1004); storage.routeWithdrawal(empty, 1004); assertTrue(empty.isConsumed());
        assertEquals(PotionWithdrawalPolicy.Source.BANK, storage.choice(1001).source);
    }

    @Test public void onWithZeroStorageAlwaysUsesBankForAllWithdrawOperations()
    {
        potion.doses = 0;
        for (int op = 1; op <= 8; op++)
        {
            MenuOptionClicked click = event("Withdraw-1", op, 1004); assertTrue(storage.routeWithdrawal(click, 1004));
            assertFalse(click.isConsumed()); verify(click.getMenuEntry()).setParam1(InterfaceID.Bankmain.ITEMS);
            verify(click.getMenuEntry()).setParam0(7); verify(click.getMenuEntry()).setItemId(1004);
        }
        verify(client, never()).getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
    }

    @Test public void doseChoicesOnlyTargetStorageAndStaleMenusCannotWithdrawDifferentItems()
    {
        MenuOptionClicked dose = event("1 Dose", (7 << 16) | 11, 1004); storage.routeWithdrawal(dose, 1004);
        verify(dose.getMenuEntry()).setParam0(11); verify(dose.getMenuEntry()).setIdentifier(6);
        enabled[0] = false;
        MenuOptionClicked oldDose = event("1 Dose", (7 << 16) | 11, 1004); storage.routeWithdrawal(oldDose, 1004);
        assertTrue(oldDose.isConsumed());
        MenuOptionClicked stale = event("Withdraw-1", 1, 1001); storage.routeWithdrawal(stale, 1004); assertTrue(stale.isConsumed());
    }

    @Test public void cacheRetainsEmptyFamiliesSoBankFallbackCanStillBeResolved() throws Exception
    {
        EnumComposition finished = mock(EnumComposition.class), unfinished = mock(EnumComposition.class);
        when(finished.size()).thenReturn(1); when(finished.getIntVals()).thenReturn(new int[]{50});
        when(unfinished.getIntVals()).thenReturn(new int[0]);
        when(client.getEnum(EnumID.POTIONSTORE_POTIONS)).thenReturn(finished);
        when(client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS)).thenReturn(unfinished);
        when(client.getEnum(50)).thenReturn(potion.potionEnum);
        int[] stack = {0}; when(client.getIntStack()).thenReturn(stack);
        doAnswer(i -> {stack[0] = 0; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_DOSES), any());
        doAnswer(i -> {stack[0] = 4; return null;}).when(client).runScript(eq(ScriptID.POTIONSTORE_WITHDRAW_DOSES), any());
        java.lang.reflect.Method rebuild = PotionStorage.class.getDeclaredMethod("rebuildPotions"); rebuild.setAccessible(true); rebuild.invoke(storage);
        assertEquals(1, storage.availablePotions().size()); assertEquals(0, storage.availablePotions().get(0).doses);
        assertEquals(PotionWithdrawalPolicy.Source.BANK, storage.choice(1004).source);
        assertEquals(42, storage.choice(1004).quantity);
    }
}
