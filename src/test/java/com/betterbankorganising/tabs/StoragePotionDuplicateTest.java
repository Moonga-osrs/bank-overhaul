package com.betterbankorganising.tabs;

import com.betterbankorganising.*;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxItemSearch;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StoragePotionDuplicateTest
{
    @Test public void storagePotionDuplicatesTheSavedSlotWithOrWithoutNativePlaceholderExamine() throws Exception
    {
        for (boolean examine : new boolean[]{false, true})
        {
            Client client = mock(Client.class); ItemManager items = mock(ItemManager.class);
            LayoutManager layouts = mock(LayoutManager.class); BankSearch search = mock(BankSearch.class);
            TabInterface tabs = new TabInterface(client, mock(ClientThread.class), mock(BetterBankOrganisingPlugin.class), items,
                mock(TagManager.class), mock(TabManager.class), layouts, mock(ChatboxPanelManager.class), mock(BankTagsConfig.class),
                search, mock(ChatboxItemSearch.class), mock(ChatMessageManager.class));
            Layout layout = new Layout("pvm", new int[]{1004, -1});
            tabs.openTag("pvm", layout, BankTagsService.OPTION_ALLOW_MODIFICATIONS, false);
            Widget container = mock(Widget.class), item = mock(Widget.class); ItemContainer bank = mock(ItemContainer.class);
            when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(container); when(container.getChild(0)).thenReturn(item);
            when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
            when(bank.contains(1002)).thenReturn(true); when(bank.count(1002)).thenReturn(0);
            when(item.getActions()).thenReturn(examine ? new String[]{"Withdraw-All-but-1", "Release", "Examine", "Doses"}
                : new String[]{"Withdraw-All-but-1", "Doses"});
            when(items.canonicalize(1002)).thenReturn(1002);
            ItemComposition definition = mock(ItemComposition.class); when(definition.getName()).thenReturn("Potion(4)");
            when(items.getItemComposition(1004)).thenReturn(definition);
            Map<String, MenuEntry> entries = new HashMap<>(); Map<String, Consumer<MenuEntry>> clicks = new HashMap<>();
            when(client.createMenuEntry(anyInt())).thenAnswer(i -> {
                MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF); String[] option = {""}; int[] slot = {-1};
                doAnswer(call -> { option[0] = call.getArgument(0); entries.put(option[0], entry); return entry; }).when(entry).setOption(anyString());
                doAnswer(call -> { slot[0] = call.getArgument(0); return entry; }).when(entry).setParam0(anyInt());
                when(entry.getParam0()).thenAnswer(call -> slot[0]); when(entry.getItemId()).thenReturn(1002);
                doAnswer(call -> { clicks.put(option[0], call.getArgument(0)); return entry; }).when(entry).onClick(any());
                return entry;
            });
            Method menus = TabInterface.class.getDeclaredMethod("onMenuEntryAdded", MenuEntryAdded.class); menus.setAccessible(true);
            MenuEntry anchor = mock(MenuEntry.class);
            when(anchor.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(anchor.getParam0()).thenReturn(0); when(anchor.getItemId()).thenReturn(1002);
            when(anchor.getOption()).thenReturn("Withdraw-All-but-1"); menus.invoke(tabs, new MenuEntryAdded(anchor));
            if (examine) { when(anchor.getOption()).thenReturn("Examine"); menus.invoke(tabs, new MenuEntryAdded(anchor)); }
            assertNotNull(clicks.get(TabInterface.DUPLICATE_ITEM));
            clicks.get(TabInterface.DUPLICATE_ITEM).accept(entries.get(TabInterface.DUPLICATE_ITEM));
            assertArrayEquals(new int[]{1004, 1004}, layout.getLayout());
            verify(layouts).saveLayout(layout); verify(search).layoutBank();
            verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
        }
    }
}
