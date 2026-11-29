package com.betterbankorganising;

import net.runelite.api.*;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BankInventoryActionsTest
{
    private final Client client = mock(Client.class);
    private final BankTagsConfig config = mock(BankTagsConfig.class);
    private final BankInventoryActions actions = new BankInventoryActions(client, config);
    private final Widget bank = mock(Widget.class);

    @Before public void setup()
    {
        when(config.shiftBankInventoryActions()).thenReturn(true);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bank);
    }

    private MenuEntry entry(String text, int operation, int slot, int widget, MenuAction type)
    {
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getOption()).thenReturn(text); when(entry.getIdentifier()).thenReturn(operation);
        when(entry.getParam0()).thenReturn(slot); when(entry.getParam1()).thenReturn(widget);
        when(entry.getItemId()).thenReturn(385); when(entry.getType()).thenReturn(type);
        return entry;
    }

    @Test public void promotesOnlyExistingNativeExtraOpForTheHoveredInventoryItem()
    {
        for (String option : new String[]{"Eat", "Wear", "Wield", "Drink", "Configure", "Invigorate"})
        {
            MenuEntry extra = entry(option, 9, 3, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP_LOW_PRIORITY);
            MenuEntry deposit = entry("Deposit-All", 1, 3, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP);
            MenuEntry otherSlot = entry("Drink", 9, 2, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP_LOW_PRIORITY);
            when(client.getMenuEntries()).thenReturn(new MenuEntry[]{extra, otherSlot, deposit});
            actions.onPostMenuSort(new PostMenuSort());
            ArgumentCaptor<MenuEntry[]> sorted = ArgumentCaptor.forClass(MenuEntry[].class);
            verify(client).setMenuEntries(sorted.capture()); assertSame(extra, sorted.getValue()[2]);
            verify(extra).setType(MenuAction.CC_OP); verify(extra, never()).setIdentifier(anyInt());
            verify(otherSlot, never()).setType(any()); clearInvocations(client);
        }
    }

    @Test public void leavesDepositsUnchangedWithoutShiftSettingBankOrAvailableExtraOp()
    {
        MenuEntry deposit = entry("Deposit-All", 1, 3, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP);
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{deposit}); actions.onPostMenuSort(new PostMenuSort());
        MenuEntry extra = entry("Eat", 9, 3, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP_LOW_PRIORITY);
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{extra, deposit});
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false); actions.onPostMenuSort(new PostMenuSort());
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        when(config.shiftBankInventoryActions()).thenReturn(false); actions.onPostMenuSort(new PostMenuSort());
        when(config.shiftBankInventoryActions()).thenReturn(true);
        when(bank.isHidden()).thenReturn(true); actions.onPostMenuSort(new PostMenuSort());
        verify(client, never()).setMenuEntries(any()); verify(extra, never()).setType(any());
    }

    @Test public void neverTakesOverThirdPartyMenusBankStacksOrAnOpenContextMenu()
    {
        MenuEntry extra = entry("Eat", 9, 3, InterfaceID.Bankside.ITEMS, MenuAction.CC_OP_LOW_PRIORITY);
        MenuEntry foreign = entry("Custom action", 9, 3, InterfaceID.Bankside.ITEMS, MenuAction.RUNELITE);
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{extra, foreign}); actions.onPostMenuSort(new PostMenuSort());
        MenuEntry withdrawal = entry("Withdraw-1", 1, 3, InterfaceID.Bankmain.ITEMS, MenuAction.CC_OP);
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{extra, withdrawal});
        actions.onPostMenuSort(new PostMenuSort());
        when(client.isMenuOpen()).thenReturn(true); actions.onPostMenuSort(new PostMenuSort());
        verify(client, never()).setMenuEntries(any()); verify(extra, never()).setType(any());
    }
}
