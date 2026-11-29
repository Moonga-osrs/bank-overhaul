package com.betterbankorganising;

import net.runelite.api.*;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BankItemMenusTest
{
    @Test public void actualPluginCreatesExactlyOneEditTagsForBothNativeMenuAnchors() throws Exception
    {
        Client client = mock(Client.class); Widget container = mock(Widget.class), item = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(container); when(container.getChild(7)).thenReturn(item);
        when(item.getItemId()).thenReturn(1004); when(item.getActions()).thenReturn(new String[]{"Withdraw-All-but-1", "Release", "Examine", "Doses"});
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(mock(ItemContainer.class));
        TagManager tags = mock(TagManager.class);
        when(tags.getTags(anyInt(), anyBoolean())).thenAnswer(i -> new java.util.ArrayList<String>());
        BetterBankOrganisingPlugin plugin = new BetterBankOrganisingPlugin();
        java.lang.reflect.Field field = BetterBankOrganisingPlugin.class.getDeclaredField("client"); field.setAccessible(true); field.set(plugin, client);
        field = BetterBankOrganisingPlugin.class.getDeclaredField("tagManager"); field.setAccessible(true); field.set(plugin, tags);
        MenuEntry added = mock(MenuEntry.class, RETURNS_SELF); when(client.createMenuEntry(anyInt())).thenReturn(added);
        MenuEntry nativeEntry = mock(MenuEntry.class); when(nativeEntry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
        when(nativeEntry.getParam0()).thenReturn(7); when(nativeEntry.getItemId()).thenReturn(1004);
        when(nativeEntry.getOption()).thenReturn("Withdraw-All-but-1"); plugin.onMenuEntryAdded(new MenuEntryAdded(nativeEntry));
        when(nativeEntry.getOption()).thenReturn("Examine"); plugin.onMenuEntryAdded(new MenuEntryAdded(nativeEntry));
        verify(client, times(1)).createMenuEntry(anyInt()); verify(added).setOption("Edit-tags");
    }

    @Test public void storageBackedPlaceholderAddsTagsThroughExamineOnlyAndPlainStorageStillHasAnAnchor()
    {
        Client client = mock(Client.class); Widget container = mock(Widget.class), item = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(container); when(container.getChild(7)).thenReturn(item);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(mock(ItemContainer.class));
        when(item.getActions()).thenReturn(new String[]{"Withdraw-1", null, null, null, null, null, null, "Withdraw-All-but-1", "Release", "Examine", "Doses"});
        MenuEntry entry = mock(MenuEntry.class); when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(entry.getParam0()).thenReturn(7);
        when(entry.getOption()).thenReturn("Withdraw-All-but-1");
        assertFalse(BankItemMenus.isTagAnchor(client, new MenuEntryAdded(entry)));
        when(entry.getOption()).thenReturn("Examine"); assertTrue(BankItemMenus.isTagAnchor(client, new MenuEntryAdded(entry)));
        when(entry.getOption()).thenReturn("Withdraw-All-but-1"); when(item.getActions()).thenReturn(new String[]{"Withdraw-1", null, "Doses"});
        assertTrue(BankItemMenus.isTagAnchor(client, new MenuEntryAdded(entry)));
    }

    @Test public void zeroCountBankEntryDoesNotBlockStorageMenuAnchor()
    {
        Client client = mock(Client.class); Widget container = mock(Widget.class), item = mock(Widget.class);
        ItemContainer bank = mock(ItemContainer.class);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(container); when(container.getChild(7)).thenReturn(item);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(item.getActions()).thenReturn(new String[]{"Withdraw-1", "Withdraw-All-but-1", "Doses"});
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(entry.getParam0()).thenReturn(7);
        when(entry.getItemId()).thenReturn(1004); when(entry.getOption()).thenReturn("Withdraw-All-but-1");
        when(bank.contains(1004)).thenReturn(true); when(bank.count(1004)).thenReturn(0);
        assertTrue(BankItemMenus.isTagAnchor(client, new MenuEntryAdded(entry)));
        when(bank.count(1004)).thenReturn(3);
        assertFalse(BankItemMenus.isTagAnchor(client, new MenuEntryAdded(entry)));
    }
}
