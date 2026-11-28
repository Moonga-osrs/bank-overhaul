package com.betterbankorganising.tabs;

import com.betterbankorganising.BetterBankOrganisingPlugin;
import net.runelite.api.*;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.mockito.Mockito.*;

public class PotionLayoutPriorityTest
{
    @Test public void layoutDoesNotRemapThirdPartyLowPriorityMenuActions()
    {
        Client client = mock(Client.class); BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
        when(plugin.getActiveLayout()).thenReturn(new Layout("pvm"));
        LayoutManager manager = new LayoutManager(client, mock(ItemManager.class), plugin, mock(ChatboxPanelManager.class),
            mock(BankSearch.class), mock(ChatMessageManager.class), mock(PotionStorage.class), mock(EventBus.class), mock(ConfigManager.class));
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getType()).thenReturn(MenuAction.RUNELITE_LOW_PRIORITY);
        when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
        MenuOptionClicked event = new MenuOptionClicked(entry); manager.onMenuOptionClicked(event);
        org.junit.Assert.assertFalse(event.isConsumed());
        verify(entry, never()).setParam0(anyInt()); verify(entry, never()).setParam1(anyInt());
        verify(client, never()).getWidget(anyInt());
    }

    @Test public void storageBackedLayoutPlaceholderRetainsReleaseAndExamineForItsRealBankSlot() throws Exception
    {
        Client client = mock(Client.class); BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
        PotionStorage storage = mock(PotionStorage.class); ItemContainer bank = mock(ItemContainer.class);
        LayoutManager manager = new LayoutManager(client, mock(ItemManager.class), plugin, mock(ChatboxPanelManager.class),
            mock(BankSearch.class), mock(ChatMessageManager.class), storage, mock(EventBus.class), mock(ConfigManager.class));
        Layout layout = new Layout("pvm"); when(plugin.getActiveLayout()).thenReturn(layout);
        ItemComposition placeholder = mock(ItemComposition.class), real = mock(ItemComposition.class);
        when(placeholder.getPlaceholderTemplateId()).thenReturn(14401); when(placeholder.getPlaceholderId()).thenReturn(1004);
        when(real.getPlaceholderTemplateId()).thenReturn(-1); when(real.getName()).thenReturn("Prayer potion(4)");
        when(client.getItemDefinition(2004)).thenReturn(placeholder); when(client.getItemDefinition(1004)).thenReturn(real);
        when(storage.choice(2004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank); when(bank.find(2004)).thenReturn(7);
        Widget widget = mock(Widget.class); when(widget.getItemId()).thenReturn(1004);
        java.lang.reflect.Method draw = LayoutManager.class.getDeclaredMethod("drawItem", Layout.class, Widget.class, ItemContainer.class, int.class, int.class);
        draw.setAccessible(true); draw.invoke(manager, layout, widget, bank, 2004, 0);
        verify(widget).setAction(8, "Release"); verify(widget).setAction(9, "Examine");
        for (String option : new String[]{"Release", "Examine"})
        {
            MenuEntry menu = mock(MenuEntry.class, RETURNS_SELF); when(menu.getWidget()).thenReturn(widget);
            when(menu.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(menu.getItemId()).thenReturn(1004);
            when(menu.getOption()).thenReturn(option); when(menu.getType()).thenReturn(MenuAction.CC_OP);
            manager.onMenuOptionClicked(new MenuOptionClicked(menu));
            verify(menu).setParam0(7); verify(menu).setItemId(2004); verify(menu).setIdentifier(option.equals("Release") ? 8 : 10);
        }
        verify(storage, never()).routeWithdrawal(any(), anyInt());
    }

    @Test public void selectedStorageSourceOverridesSameDoseBankInLayout() throws Exception
    {
        Client client = mock(Client.class);
        BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
        PotionStorage storage = mock(PotionStorage.class);
        LayoutManager manager = new LayoutManager(client, mock(ItemManager.class), plugin, mock(ChatboxPanelManager.class),
            mock(BankSearch.class), mock(ChatMessageManager.class), storage, mock(EventBus.class), mock(ConfigManager.class));
        ItemContainer bank = mock(ItemContainer.class); when(bank.count(1004)).thenReturn(42);
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        ItemComposition def = mock(ItemComposition.class); when(def.getName()).thenReturn("Sanfew serum(4)");
        when(def.getPlaceholderTemplateId()).thenReturn(-1); when(client.getItemDefinition(1004)).thenReturn(def);
        Widget widget = mock(Widget.class); when(widget.getItemId()).thenReturn(1004);
        Layout layout = new Layout("pvm"); when(plugin.getActiveLayout()).thenReturn(layout);
        java.lang.reflect.Method draw = LayoutManager.class.getDeclaredMethod("drawItem", Layout.class, Widget.class, ItemContainer.class, int.class, int.class);
        draw.setAccessible(true); draw.invoke(manager, layout, widget, bank, 1004, 7);
        verify(widget).setItemQuantity(5); verify(widget).setName(contains("Potion Storage"));
        MenuEntry menu = mock(MenuEntry.class, RETURNS_SELF);
        when(menu.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(menu.getParam0()).thenReturn(7);
        when(menu.getWidget()).thenReturn(widget); when(menu.getType()).thenReturn(MenuAction.CC_OP);
        MenuOptionClicked click = new MenuOptionClicked(menu);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(storage.routeWithdrawal(click, 1004)).thenReturn(true);
        manager.onMenuOptionClicked(click);
        verify(storage).routeWithdrawal(click, 1004); verify(bank, never()).find(anyInt());
    }

    @Test public void bankStackKeepsPriorityEvenWhenItsLayoutSlotAlreadyMatchesItsBankSlot()
    {
        Client client = mock(Client.class);
        BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
        PotionStorage storage = mock(PotionStorage.class);
        LayoutManager layouts = new LayoutManager(client, mock(ItemManager.class), plugin, mock(ChatboxPanelManager.class),
            mock(BankSearch.class), mock(ChatMessageManager.class), storage, mock(EventBus.class), mock(ConfigManager.class));
        when(plugin.getActiveLayout()).thenReturn(new Layout("pvm"));
        Widget widget = mock(Widget.class); when(widget.getItemId()).thenReturn(1004);
        MenuEntry menu = mock(MenuEntry.class, RETURNS_SELF);
        when(menu.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(menu.getParam0()).thenReturn(7);
        when(menu.getWidget()).thenReturn(widget);
        when(menu.getType()).thenReturn(MenuAction.CC_OP);
        ItemContainer bank = mock(ItemContainer.class); when(bank.find(1004)).thenReturn(7);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        layouts.onMenuOptionClicked(new MenuOptionClicked(menu));
        verify(menu).setParam0(7);
        verify(storage, never()).findPotion(anyInt());
        verify(menu, never()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
    }

    @Test public void layoutCanShowStoredFourDoseBesideARealOneDose() throws Exception
    {
        Client client = mock(Client.class);
        ItemManager items = mock(ItemManager.class);
        BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
        PotionStorage storage = mock(PotionStorage.class);
        LayoutManager manager = new LayoutManager(client, items, plugin, mock(ChatboxPanelManager.class),
            mock(BankSearch.class), mock(ChatMessageManager.class), storage, mock(EventBus.class), mock(ConfigManager.class));
        ItemContainer bank = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(bank.size()).thenReturn(1); when(bank.count(143)).thenReturn(7);
        Widget parent = mock(Widget.class), first = mock(Widget.class), second = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(parent.getChild(0)).thenReturn(first); when(parent.getChild(1)).thenReturn(second);
        when(first.getItemId()).thenReturn(143);
        when(first.getOriginalHeight()).thenReturn(32); when(second.getOriginalHeight()).thenReturn(32);
        ItemComposition definition = mock(ItemComposition.class);
        when(definition.getName()).thenReturn("Prayer potion");
        when(definition.getPlaceholderId()).thenReturn(-1); when(definition.getPlaceholderTemplateId()).thenReturn(-1);
        when(client.getItemDefinition(anyInt())).thenReturn(definition);
        when(items.getItemComposition(anyInt())).thenReturn(definition);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(storage.matches(anySet(), eq(2434))).thenReturn(2434);
        when(storage.count(2434)).thenReturn(5);
        Layout layout = new Layout("pvm"); layout.setItemAtPos(2434, 0);
        java.lang.reflect.Method render = LayoutManager.class.getDeclaredMethod("layout", Layout.class);
        render.setAccessible(true); render.invoke(manager, layout);
        verify(first).setItemId(2434); verify(first).setItemQuantity(5);
        verify(second).setItemId(143); verify(second).setItemQuantity(7);
    }
}
