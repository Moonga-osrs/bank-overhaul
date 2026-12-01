package com.betterbankorganising;

import com.google.gson.Gson;
import java.util.*;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class WornTabMenusTest
{
    Client client=mock(Client.class); ConfigManager config=mock(ConfigManager.class); BetterBankOrganisingPlugin plugin=mock(BetterBankOrganisingPlugin.class);
    Widget root=mock(Widget.class), button=mock(Widget.class); BankLibraryStore store;
    Map<String,String> values=new HashMap<>(); Node nativeMenu=new Node(); WornTabMenus menus;
    static class Entry
    {
        MenuEntry entry=mock(MenuEntry.class,RETURNS_SELF); String option="",target=""; MenuAction type; int id; Consumer<MenuEntry> callback; Node sub;
        Entry()
        {
            when(entry.getOption()).thenAnswer(i->option); doAnswer(i->{option=i.getArgument(0);return entry;}).when(entry).setOption(anyString());
            when(entry.getTarget()).thenAnswer(i->target); doAnswer(i->{target=i.getArgument(0);return entry;}).when(entry).setTarget(anyString());
            when(entry.getType()).thenAnswer(i->type); doAnswer(i->{type=i.getArgument(0);return entry;}).when(entry).setType(any());
            when(entry.getIdentifier()).thenAnswer(i->id); doAnswer(i->{id=i.getArgument(0);return entry;}).when(entry).setIdentifier(anyInt());
            doAnswer(i->{callback=i.getArgument(0);return entry;}).when(entry).onClick(any());
            when(entry.createSubMenu()).thenAnswer(i->{sub=new Node();return sub.menu;});
        }
        void click(){callback.accept(entry);}
    }
    static class Node
    {
        Menu menu=mock(Menu.class); List<Entry> entries=new ArrayList<>();
        Node(){when(menu.createMenuEntry(anyInt())).thenAnswer(i->{Entry entry=new Entry();entries.add(entry);return entry.entry;});}
        Entry find(String label){return entries.stream().filter(e->e.option.equals(label)).findFirst().orElseThrow();}
    }
    @Before public void setup()
    {
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i->values.get(i.getArgument(0)+"."+i.getArgument(1)));
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root); when(client.getWidget(InterfaceID.Bankmain.WORNITEMS_BUTTON)).thenReturn(button);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(config.getRSProfileKey()).thenReturn("a"); when(client.getMenu()).thenReturn(nativeMenu.menu);
        values.put(BankLibraryStore.ENGINE+".tagtabs","cox,food"); values.put(BankLibraryStore.ENGINE+".folder_cox","Raids");
        store=new BankLibraryStore(config,new Gson()); store.library.folders.add("Raids"); menus=new WornTabMenus(client,config,plugin,store);
    }
    MenuEntry original(Widget widget)
    {
        MenuEntry entry=mock(MenuEntry.class); when(entry.getOption()).thenReturn("Show worn items"); when(entry.getWidget()).thenReturn(widget); when(entry.getType()).thenReturn(MenuAction.CC_OP); return entry;
    }
    @Test public void showsFolderSubmenusAndUnassignedTabsWithoutChangingNativeAction()
    {
        MenuEntry original=original(button); menus.onMenuEntryAdded(new MenuEntryAdded(original));
        Node folders=nativeMenu.find("Bank Overhaul").sub; assertEquals(2,folders.entries.size());
        Entry open=folders.find("Raids").sub.find("Open"); assertTrue(open.target.contains("cox")); assertTrue(folders.find("No folder").sub.find("Open").target.contains("food"));
        verify(original,never()).setType(any()); verify(original,never()).onClick(any());
        open.click(); verify(plugin).openBankTag("cox"); when(plugin.bankLibraryRevision()).thenReturn(1L); open.click(); verify(plugin,times(1)).openBankTag("cox");
    }
    @Test public void rejectsForeignButtonReusedEntryAndChangedAccount()
    {
        menus.onMenuEntryAdded(new MenuEntryAdded(original(mock(Widget.class)))); assertTrue(nativeMenu.entries.isEmpty());
        menus.onMenuEntryAdded(new MenuEntryAdded(original(button))); Entry open=nativeMenu.find("Bank Overhaul").sub.find("Raids").sub.find("Open");
        open.entry.setType(MenuAction.CC_OP); open.click(); verify(plugin,never()).openBankTag(anyString());
        open.entry.setType(MenuAction.RUNELITE); when(config.getRSProfileKey()).thenReturn("b"); open.click(); verify(plugin,never()).openBankTag(anyString());
    }
}
