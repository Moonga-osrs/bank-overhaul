package com.betterbankorganising.tabs;

import com.betterbankorganising.*;
import java.util.*;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxItemSearch;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class FolderMenuTest
{
    @Test public void removeTagUsesTheDisplayedCellAndKeepsItsOriginalTabContext() throws Exception
    {
        for(String name:new String[]{"activeTag","activeLayout","activeOptions"})
        {
            var field=TabInterface.class.getDeclaredField(name); field.setAccessible(true);
            field.set(tabs,name.equals("activeTag")?"tfa":name.equals("activeLayout")?new Layout("tfa",new int[]{19544}):BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        }
        Widget parent=mock(Widget.class), cell=mock(Widget.class); when(parent.getChild(0)).thenReturn(cell);
        when(cell.getItemId()).thenReturn(31106); when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        Map<String,Consumer<MenuEntry>> callbacks=new HashMap<>();
        when(client.createMenuEntry(anyInt())).thenAnswer(i->{
            MenuEntry entry=mock(MenuEntry.class,RETURNS_SELF); String[] label={""};
            doAnswer(a->{label[0]=a.getArgument(0);return entry;}).when(entry).setOption(anyString());
            doAnswer(a->{callbacks.put(label[0],a.getArgument(0));return entry;}).when(entry).onClick(any()); return entry;
        });
        MenuEntry nativeEntry=mock(MenuEntry.class); when(nativeEntry.getOption()).thenReturn("Examine");
        when(nativeEntry.getParam1()).thenReturn(net.runelite.api.gameval.InterfaceID.Bankmain.ITEMS); when(nativeEntry.getItemId()).thenReturn(19544);
        var method=TabInterface.class.getDeclaredMethod("onMenuEntryAdded",net.runelite.api.events.MenuEntryAdded.class); method.setAccessible(true);
        method.invoke(tabs,new net.runelite.api.events.MenuEntryAdded(nativeEntry));
        Consumer<MenuEntry> remove=callbacks.get("Remove-tag (tfa)"); assertNotNull(remove);
        remove.accept(nativeEntry); verify(plugin).removeShownItemTag("tfa",0,31106);
        // Native rebuilds may replace layout/cell objects without changing the displayed slot.
        var layoutField=TabInterface.class.getDeclaredField("activeLayout"); layoutField.setAccessible(true);
        layoutField.set(tabs,new Layout("tfa",new int[]{19544}));
        Widget rebuilt=mock(Widget.class); when(rebuilt.getItemId()).thenReturn(31106); when(parent.getChild(0)).thenReturn(rebuilt);
        remove.accept(nativeEntry); verify(plugin,times(2)).removeShownItemTag("tfa",0,31106);
        var field=TabInterface.class.getDeclaredField("activeTag"); field.setAccessible(true); field.set(tabs,"other");
        remove.accept(nativeEntry); verify(plugin,times(2)).removeShownItemTag(anyString(),anyInt(),anyInt());
    }

    @Test public void removalMenuHasFiveOptionsAndTagsOnlyKeepsTheTab() throws Exception
    {
        ClientThread thread = mock(ClientThread.class);
        doAnswer(i -> { ((Runnable)i.getArgument(0)).run(); return null; }).when(thread).invoke(any(Runnable.class));
        ChatboxPanelManager chatbox = mock(ChatboxPanelManager.class);
        net.runelite.client.game.chatbox.ChatboxTextMenuInput input = mock(net.runelite.client.game.chatbox.ChatboxTextMenuInput.class, RETURNS_SELF);
        when(chatbox.openTextMenuInput(anyString())).thenReturn(input);
        Map<String, Runnable> choices = new LinkedHashMap<>();
        doAnswer(i -> { choices.put(i.getArgument(0), i.getArgument(1)); return input; }).when(input).option(anyString(), any(Runnable.class));
        TagManager tags = mock(TagManager.class); TabManager manager = mock(TabManager.class);
        TabInterface controller = new TabInterface(client, thread, plugin, mock(ItemManager.class), tags, manager, layouts,
            chatbox, settings, mock(BankSearch.class), mock(ChatboxItemSearch.class, RETURNS_SELF), mock(ChatMessageManager.class));
        controller.handleTabAction(6, "cox", mock(Widget.class));
        assertEquals(Arrays.asList("1. Tab and tag from all items", "2. Tab only", "3. Tags only", "4. Store tab and tags", "5. Cancel"), new ArrayList<>(choices.keySet()));
        choices.get("5. Cancel").run(); verify(plugin, never()).clearBankTabItems(anyString());
        choices.get("3. Tags only").run(); verify(plugin).clearBankTabItems("cox");
        verify(manager, never()).remove(anyString()); verify(manager, never()).save();
        // An old confirmation must not modify a library after reset/profile replacement.
        when(plugin.bankLibraryRevision()).thenReturn(1L);
        choices.get("3. Tags only").run(); verify(plugin, times(1)).clearBankTabItems("cox");
    }
    @Test public void openingTabWhileStorageIsOpenDoesNotCloseStorageOrSwitchTabs()
    {
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB)).thenReturn(15);
        tabs.handleTabAction(1, "cox", mock(Widget.class));
        verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), anyString(), anyString());
        verify(client, never()).setVarbit(anyInt(), anyInt());
        verify(plugin, never()).openTag(anyString(), any());
    }
    @Test public void lowerTabArrowLeavesRoomForCameraAboveNativeLeftControls() throws Exception
    {
        Widget parent = mock(Widget.class), viewport = mock(Widget.class), up = mock(Widget.class), down = mock(Widget.class);
        when(parent.getHeight()).thenReturn(500); when(viewport.getOriginalY()).thenReturn(61);
        Widget nativeControl = mock(Widget.class); when(nativeControl.getRelativeY()).thenReturn(420);
        when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.INCINERATOR_TARGET)).thenReturn(nativeControl);
        String[] names = {"parent", "scrollComponent", "upButton", "downButton"}; Widget[] values = {parent, viewport, up, down};
        for (int i = 0; i < names.length; i++) { java.lang.reflect.Field f = TabInterface.class.getDeclaredField(names[i]); f.setAccessible(true); f.set(tabs, values[i]); }
        java.lang.reflect.Method reposition = TabInterface.class.getDeclaredMethod("repositionButtons"); reposition.setAccessible(true); reposition.invoke(tabs);
        org.mockito.ArgumentCaptor<Integer> arrowY = org.mockito.ArgumentCaptor.forClass(Integer.class); verify(down).setOriginalY(arrowY.capture());
        int cameraTop = 420 - SetupToolbar.CAMERA_STRIP_SPACE;
        assertTrue(arrowY.getValue() + 20 <= cameraTop); assertTrue(cameraTop + 40 < 420);
        verify(viewport).setOriginalHeight(8 * 36);
        java.lang.reflect.Field count = TabInterface.class.getDeclaredField("tabCount"); count.setAccessible(true);
        assertEquals(8, count.getInt(tabs));

        // Row frames, native-size icons and labels must follow the same compact pitch.
        Widget[] children = new Widget[4 + 8 * 3];
        for (int i = 4; i < children.length; i++) children[i] = mock(Widget.class);
        when(parent.getChildren()).thenReturn(children);
        java.lang.reflect.Method layout = TabInterface.class.getDeclaredMethod("layoutTabs"); layout.setAccessible(true); layout.invoke(tabs);
        for (int i = 0; i < 8; i++)
        {
            int rowY = 62 + i * 36;
            verify(children[4 + i * 3]).setOriginalY(rowY);
            verify(children[4 + i * 3]).setOriginalHeight(35);
            verify(children[5 + i * 3]).setOriginalY(rowY + 1);
            verify(children[6 + i * 3]).setOriginalY(rowY + 23);
            assertTrue(rowY + 35 <= arrowY.getValue());
        }

        // Resizing must recompute spacing rather than retaining the previous compact height.
        when(nativeControl.getRelativeY()).thenReturn(500);
        when(parent.getHeight()).thenReturn(600);
        clearInvocations(viewport, down);
        reposition.invoke(tabs);
        verify(viewport).setOriginalHeight(10 * 37);
        verify(down).setOriginalY(432);
        assertEquals(10, count.getInt(tabs));
    }

    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final LayoutManager layouts = mock(LayoutManager.class);
    private final Client client = mock(Client.class);
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final TabInterface tabs = new TabInterface(client, mock(ClientThread.class), plugin,
        mock(ItemManager.class), mock(TagManager.class), mock(TabManager.class), layouts,
        mock(ChatboxPanelManager.class), settings, mock(BankSearch.class),
        mock(ChatboxItemSearch.class, RETURNS_SELF), mock(ChatMessageManager.class));

    @Test public void freeLeftSpaceTracksVisibleControlsAndCameraSettingOnNextFrame() throws Exception
    {
        Widget parent = mock(Widget.class), viewport = mock(Widget.class), up = mock(Widget.class), down = mock(Widget.class);
        when(parent.getHeight()).thenReturn(600); when(parent.getCanvasLocation()).thenReturn(new Point(100, 100));
        when(parent.getChildren()).thenReturn(new Widget[4]); when(viewport.getOriginalY()).thenReturn(61);
        Widget storage = mock(Widget.class), incinerator = mock(Widget.class);
        when(storage.getCanvasLocation()).thenReturn(new Point(100, 420));
        when(incinerator.getCanvasLocation()).thenReturn(new Point(100, 460));
        when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(storage);
        when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.INCINERATOR_TARGET)).thenReturn(incinerator);
        String[] names = {"parent", "scrollComponent", "upButton", "downButton"}; Widget[] values = {parent, viewport, up, down};
        for (int i = 0; i < names.length; i++) { java.lang.reflect.Field f = TabInterface.class.getDeclaredField(names[i]); f.setAccessible(true); f.set(tabs, values[i]); }
        java.lang.reflect.Field enabled = TabInterface.class.getDeclaredField("enabled"); enabled.setAccessible(true); enabled.setBoolean(tabs, true);
        java.lang.reflect.Field count = TabInterface.class.getDeclaredField("tabCount"); count.setAccessible(true);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender()); assertEquals(5, count.getInt(tabs));
        when(storage.isHidden()).thenReturn(true);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender()); assertEquals(6, count.getInt(tabs));
        when(incinerator.isHidden()).thenReturn(true);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender()); assertEquals(11, count.getInt(tabs));
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.IN_BANK);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender()); assertEquals(12, count.getInt(tabs));
        when(storage.isHidden()).thenReturn(false);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender()); assertEquals(6, count.getInt(tabs));
        // No repeated widget writes when the geometry and setting stay unchanged.
        clearInvocations(down, viewport);
        tabs.onBeforeRender(new net.runelite.api.events.BeforeRender());
        verifyNoInteractions(down, viewport);
    }

    private static final class HoverMenu
    {
        final MenuEntry parent = mock(MenuEntry.class, RETURNS_SELF);
        final Menu menu = mock(Menu.class);
        final Map<String, Runnable> actions = new LinkedHashMap<>();

        HoverMenu(String option)
        {
            when(parent.getOption()).thenReturn(option);
            when(parent.createSubMenu()).thenReturn(menu);
            doAnswer(i -> {actions.clear(); return null;}).when(menu).setMenuEntries(any(MenuEntry[].class));
            when(menu.createMenuEntry(0)).thenAnswer(i -> {
                MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF);
                final String[] label = new String[1];
                doAnswer(a -> { label[0] = a.getArgument(0); return entry; }).when(entry).setOption(anyString());
                doAnswer(a -> {
                    Consumer<MenuEntry> callback = a.getArgument(0);
                    actions.put(label[0], () -> callback.accept(entry));
                    return entry;
                }).when(entry).onClick(any());
                return entry;
            });
        }
    }

    private Widget widget(String name)
    {
        Widget widget = mock(Widget.class);
        when(widget.getName()).thenReturn(name);
        return widget;
    }

    @Test public void nativeTabRootContainsOnlyFourClearActions()
    {
        Widget widget = widget("cox");
        tabs.addTabActions(new TagTab(385, "cox"), widget);
        verify(widget).setAction(1, "Open");
        verify(widget).setAction(2, "Manage tab");
        verify(widget).setAction(3, "Move to folder");
        verify(widget).setAction(4, "Export");
        verify(widget, times(4)).setAction(anyInt(), anyString());
    }

    @Test public void moveUsesNativeSubmenuAndCorrectDestinationCallbacks()
    {
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Raids", "Skilling"));
        HoverMenu hover = new HoverMenu("Move to folder");
        tabs.attachHoverMenu(hover.parent, widget("<col=ff0000>cox</col>"));
        verify(hover.parent).createSubMenu();
        verify(hover.parent).setType(MenuAction.RUNELITE);
        assertArrayEquals(new String[]{"No folder", "Raids", "Skilling", "New folder..."}, hover.actions.keySet().toArray(new String[0]));
        hover.actions.get("Raids").run();
        verify(plugin).moveBankTab("cox", "Raids");
        hover.actions.get("No folder").run();
        verify(plugin).moveBankTab("cox", "");
        hover.actions.get("New folder...").run();
        verify(plugin).createBankFolder("cox");
    }

    @Test public void openingReusedMoveMenuImmediatelyReflectsCreatedRenamedAndRemovedFolders()
    {
        TabInterface refreshing = spy(tabs);
        Widget widget = widget("cox");
        doReturn(true).when(refreshing).isOwnMenuWidget(widget);
        HoverMenu hover = new HoverMenu("Move to folder");
        when(hover.parent.getWidget()).thenReturn(widget);
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Raids"));
        refreshing.attachHoverMenu(hover.parent, widget);
        assertTrue(hover.actions.containsKey("Raids"));
        net.runelite.api.events.MenuOpened opened = new net.runelite.api.events.MenuOpened();
        opened.setMenuEntries(new MenuEntry[]{hover.parent});
        // No new MenuEntryAdded event or bank/widget rebuild after a folder edit.
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Raids", "New folder"));
        refreshing.onMenuOpened(opened);
        assertArrayEquals(new String[]{"No folder", "Raids", "New folder", "New folder..."}, hover.actions.keySet().toArray(new String[0]));
        hover.actions.get("New folder").run(); verify(plugin).moveBankTab("cox", "New folder");
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Renamed"));
        refreshing.onMenuOpened(opened);
        assertArrayEquals(new String[]{"No folder", "Renamed", "New folder..."}, hover.actions.keySet().toArray(new String[0]));
        refreshing.onMenuOpened(opened);
        assertEquals(3, hover.actions.size());
        verify(hover.menu, times(4)).setMenuEntries(any(MenuEntry[].class));
    }

    @Test public void convertedEntriesResolveCurrentWidgetAndForeignMenusAreUntouched()
    {
        TabInterface refreshing = spy(tabs);
        Widget widget = widget("cox"), container = mock(Widget.class);
        doReturn(true).when(refreshing).isOwnMenuWidget(widget);
        HoverMenu hover = new HoverMenu("Move to folder");
        when(hover.parent.getParam1()).thenReturn(123);
        when(hover.parent.getParam0()).thenReturn(7);
        when(client.getWidget(123)).thenReturn(container);
        when(container.getChild(7)).thenReturn(widget);
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Fresh"));
        net.runelite.api.events.MenuOpened opened = new net.runelite.api.events.MenuOpened();
        opened.setMenuEntries(new MenuEntry[]{hover.parent});
        refreshing.onMenuOpened(opened);
        assertTrue(hover.actions.containsKey("Fresh"));
        HoverMenu foreign = new HoverMenu("Move to folder");
        opened.setMenuEntries(new MenuEntry[]{foreign.parent});
        refreshing.onMenuOpened(opened);
        verify(foreign.parent, never()).createSubMenu();
    }

    @Test public void folderRootKeepsOnlyToggleAndManagement()
    {
        Widget widget = mock(Widget.class);
        final JavaScriptCallback[] callback = new JavaScriptCallback[1];
        doAnswer(i -> { callback[0] = i.getArgument(0); return widget; }).when(widget).setOnOpListener(any(JavaScriptCallback.class));
        tabs.addFolderActions(new FolderTab("Raids", -1, true), widget);
        verify(widget).setAction(1, "Close");
        verify(widget).setAction(2, "Manage folder");
        verify(widget).setAction(3, "New tab in this folder");
        verify(widget, times(3)).setAction(anyInt(), anyString());
        ScriptEvent event = mock(ScriptEvent.class);
        when(event.getOp()).thenReturn(2);
        callback[0].run(event);
        verify(plugin).setBankFolderExpanded("Raids", false);
    }

    @Test public void folderOffersDirectNewTabAction()
    {
        HoverMenu hover = new HoverMenu("New tab in this folder");
        tabs.attachHoverMenu(hover.parent,widget("Folder: Raids"));
        verify(hover.parent,never()).createSubMenu(); verifyNoInteractions(plugin);
        org.mockito.ArgumentCaptor<Consumer<MenuEntry>> click = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(hover.parent).onClick(click.capture()); click.getValue().accept(hover.parent);
        verify(plugin).createBankTabInFolder("Raids");
    }

    @Test public void folderManageSubmenuPreservesRenameWithoutResetOption()
    {
        HoverMenu hover = new HoverMenu("Manage folder");
        tabs.attachHoverMenu(hover.parent, widget("Folder: Raids"));
        assertArrayEquals(new String[]{"Rename", "Change icon", "Remove folder..."}, hover.actions.keySet().toArray(new String[0]));
        hover.actions.get("Rename").run();
        verify(plugin).renameBankFolder("Raids");
        hover.actions.get("Remove folder...").run();
        verify(plugin).removeBankFolder("Raids");
        verify(plugin, never()).setBankFolderIcon(anyString(), anyInt());
    }

    @Test public void overlappingTabRowWidgetsContributeOnlyOneSetOfMenuActions()
    {
        Widget background = mock(Widget.class), icon = mock(Widget.class), label = mock(Widget.class);
        tabs.bindStripRowActions(new TagTab(385, "cox"), background, icon, label);
        verify(background, times(4)).setAction(anyInt(), anyString());
        verify(icon, never()).setAction(anyInt(), anyString());
        verify(label, never()).setAction(anyInt(), anyString());
        verify(icon).setDragDeadTime(5);
    }

    @Test public void overlappingFolderRowWidgetsContributeOnlyOneSetOfMenuActions()
    {
        Widget background = mock(Widget.class), icon = mock(Widget.class), label = mock(Widget.class);
        tabs.bindStripRowActions(new FolderTab("Raids", -1, true), background, icon, label);
        verify(background, times(3)).setAction(anyInt(), anyString());
        verify(icon, never()).setAction(anyInt(), anyString());
        verify(label, never()).setAction(anyInt(), anyString());
        verify(icon).setDragDeadTime(5);
    }

    @Test public void folderDropUsesNativeInsertModeAndDoesNotTreatFolderAsItemTag()
    {
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_INSERTMODE)).thenReturn(1);
        when(plugin.reorderBankEntry("Folder: Raids", "food", true)).thenReturn(true);
        assertTrue(tabs.reorderRowDrop(widget("Folder: Raids"), widget("<col=ff0000>food</col>")));
        verify(plugin).reorderBankEntry("Folder: Raids", "food", true);
        verify(plugin, never()).moveBankTab(anyString(), anyString());
    }

    @Test public void tabManageGroupsLayoutToggleAndKeepsRemovalBehindConfirmation()
    {
        HoverMenu hover = new HoverMenu("Manage tab");
        tabs.attachHoverMenu(hover.parent, widget("cox"));
        assertArrayEquals(new String[]{"Rename", "Change icon", "Enable layout", "Auto layout", "Remove..."}, hover.actions.keySet().toArray(new String[0]));
        verify(plugin).shownReplacementCount("cox"); verifyNoMoreInteractions(plugin);
        hover.actions.get("Enable layout").run();
        verify(layouts).saveLayout(any(Layout.class));
    }

    @Test public void tabManageOffersBulkSaveOnlyWhenReplacementsExist()
    {
        when(plugin.shownReplacementCount("cox")).thenReturn(2);
        HoverMenu hover=new HoverMenu("Manage tab"); tabs.attachHoverMenu(hover.parent,widget("cox"));
        assertTrue(hover.actions.containsKey("Save all shown replacements"));
        verify(plugin,never()).saveAllShownReplacements(anyString());
        hover.actions.get("Save all shown replacements").run(); verify(plugin).saveAllShownReplacements("cox");
    }

    @Test public void shiftDropMovesTabInsideFolderOnlyWhenEnabledAndHeld()
    {
        Widget source = widget("<col=ff0000>cox</col>"), folder = widget("Folder: Raids");
        when(settings.shiftDragIntoFolders()).thenReturn(true);
        when(plugin.bankFolderNames()).thenReturn(Arrays.asList("Raids"));
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        assertTrue(tabs.reorderRowDrop(source, folder)); verify(plugin).moveBankTab("cox", "Raids");
        verify(plugin, never()).reorderBankEntry(anyString(), anyString(), anyBoolean());
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(false);
        tabs.reorderRowDrop(source, folder); verify(plugin).reorderBankEntry("cox", "Folder: Raids", false);
        when(client.isKeyPressed(KeyCode.KC_SHIFT)).thenReturn(true);
        when(settings.shiftDragIntoFolders()).thenReturn(false);
        tabs.reorderRowDrop(source, folder); verify(plugin, times(2)).reorderBankEntry("cox", "Folder: Raids", false);
        verify(plugin, times(1)).moveBankTab(anyString(), anyString());
        when(settings.shiftDragIntoFolders()).thenReturn(true);
        tabs.reorderRowDrop(widget("Folder: Other"), folder);
        verify(plugin).reorderBankEntry("Folder: Other", "Folder: Raids", false);
    }

    @Test public void exportOffersFolderAndRuneLiteFormatsWithoutChangingDataOnHover()
    {
        HoverMenu hover = new HoverMenu("Export");
        tabs.attachHoverMenu(hover.parent, widget("cox"));
        assertArrayEquals(new String[]{"With folder", "RuneLite compatible", "Screenshot"}, hover.actions.keySet().toArray(new String[0]));
        verifyNoInteractions(plugin);
        hover.actions.get("With folder").run();
        verify(plugin).exportTagWithFolder("cox");
        hover.actions.get("Screenshot").run();
        verify(plugin).takeTabScreenshot("cox");
    }

    @Test public void allTabsIsFirstAndScreenshotBankIsSecondOnPlusMenu()
    {
        Widget widget = mock(Widget.class);
        final JavaScriptCallback[] callback = new JavaScriptCallback[1];
        doAnswer(i -> { callback[0] = i.getArgument(0); return widget; }).when(widget).setOnOpListener(any(JavaScriptCallback.class));
        tabs.configureNewTabActions(widget);
        verify(widget).clearActions();
        verify(widget).setAction(1, "All tabs"); verify(widget).setAction(2, "Screenshot bank");
        verify(widget).setAction(3, "New tab"); verify(widget).setAction(4, "Import tab"); verify(widget).setAction(5, "Create folder");
        verify(widget, times(5)).setAction(anyInt(), anyString());
        ScriptEvent event = mock(ScriptEvent.class); when(event.getOp()).thenReturn(2); callback[0].run(event);
        verify(plugin).openTag("tagtabs", null, 0);
        when(event.getOp()).thenReturn(3); callback[0].run(event); verify(plugin).takeBankScreenshot();
        when(event.getOp()).thenReturn(8); callback[0].run(event); verify(plugin, never()).createTabFromSetup();
    }

    @Test public void newTabIsDirectWithoutSetupSubmenu()
    {
        TabInterface creating = spy(tabs); doNothing().when(creating).performNewTabAction(3);
        HoverMenu hover = new HoverMenu("New tab");
        creating.attachNewTabMenu(hover.parent);
        assertTrue(hover.actions.isEmpty()); verify(hover.parent, never()).createSubMenu();
        verifyNoInteractions(plugin);
        org.mockito.ArgumentCaptor<Consumer<MenuEntry>> click = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(hover.parent).onClick(click.capture()); click.getValue().accept(hover.parent);
        verify(creating).performNewTabAction(3); verify(plugin, never()).createTabFromSetup();
    }

    @Test public void menuOpenKeepsRequestedOrderAcrossNativeAndPluginOpcodes() throws Exception
    {
        Widget plus = mock(Widget.class);
        java.lang.reflect.Field field = TabInterface.class.getDeclaredField("newTab"); field.setAccessible(true); field.set(tabs, plus);
        String[] labels = {"Cancel", "New tab", "Import", "All tabs", "Create folder", "Screenshot bank"};
        MenuEntry[] entries = new MenuEntry[labels.length];
        for (int i = 0; i < labels.length; i++) { entries[i] = mock(MenuEntry.class); when(entries[i].getOption()).thenReturn(labels[i]); if(i > 0) when(entries[i].getWidget()).thenReturn(plus); }
        net.runelite.api.events.MenuOpened opened = mock(net.runelite.api.events.MenuOpened.class);
        when(opened.getMenuEntries()).thenReturn(entries); tabs.onMenuOpened(opened);
        org.mockito.ArgumentCaptor<MenuEntry[]> sorted = org.mockito.ArgumentCaptor.forClass(MenuEntry[].class);
        verify(client).setMenuEntries(sorted.capture());
        assertArrayEquals(new String[]{"Cancel", "Create folder", "Import", "New tab", "Screenshot bank", "All tabs"},
            Arrays.stream(sorted.getValue()).map(MenuEntry::getOption).toArray(String[]::new));
    }

    @Test public void importParentDefaultsToClipboardAndHoverOffersCurrentRuneLiteImport()
    {
        TabInterface importing = spy(tabs);
        doNothing().when(importing).performNewTabAction(4);
        HoverMenu hover = new HoverMenu("Import");
        importing.attachImportMenu(hover.parent);
        assertArrayEquals(new String[]{"From clipboard", "From RuneLite", "From Inventory Setups"}, hover.actions.keySet().toArray(new String[0]));
        verify(plugin).attachStoredTabs(any());
        org.mockito.ArgumentCaptor<Consumer<MenuEntry>> click = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(hover.parent).onClick(click.capture());
        click.getValue().accept(hover.parent);
        verify(importing).performNewTabAction(4);
        hover.actions.get("From clipboard").run();
        verify(importing, times(2)).performNewTabAction(4);
        hover.actions.get("From RuneLite").run();
        verify(plugin).importFromRuneLite();
        hover.actions.get("From Inventory Setups").run(); verify(plugin).importFromInventorySetups();
    }

    @Test public void overviewHeaderIsNonInteractiveAndClearsReusedIconActions()
    {
        TagTabOverview overview = TagTabOverview.layout(java.util.Collections.singletonList(new TagTabOverview.Section("Raids", java.util.Collections.emptyList())), true, 8,36,20);
        Widget widget = mock(Widget.class); tabs.configureOverviewCell(widget, overview.cells.get(0));
        verify(widget).setType(net.runelite.api.widgets.WidgetType.TEXT);
        verify(widget).setClickMask(0); verify(widget).setHasListener(false);
        verify(widget, never()).setAction(anyInt(), anyString());
        verify(widget).setText("---------- Raids ----------");
    }
}
