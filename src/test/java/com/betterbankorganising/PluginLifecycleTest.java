package com.betterbankorganising;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.name.Names;
import com.betterbankorganising.tabs.*;
import java.util.*;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.*;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class PluginLifecycleTest
{
    @Test public void standalonePluginStartsWithCoxAndVisiblePanelAndCleansUp() throws Exception
    {
        ConfigManager config = mock(ConfigManager.class);
        net.runelite.client.config.ConfigProfile profile = mock(net.runelite.client.config.ConfigProfile.class);
        when(profile.getId()).thenReturn(42L); when(config.getProfile()).thenReturn(profile);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        Map<String, String> data = new LinkedHashMap<>();
        when(config.getConfiguration(anyString(), anyString())).thenAnswer(i -> data.get(i.getArgument(0) + "." + i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i -> data.keySet().stream().filter(k -> k.startsWith(i.getArgument(0))).collect(Collectors.toList()));
        doAnswer(i -> { data.put(i.getArgument(0) + "." + i.getArgument(1), String.valueOf((Object)i.getArgument(2))); return null; })
            .when(config).setConfiguration(anyString(), anyString(), any());
        doAnswer(i -> { data.remove(i.getArgument(0) + "." + i.getArgument(1)); return null; })
            .when(config).unsetConfiguration(anyString(), anyString());
        ClientThread clientThread = mock(ClientThread.class);
        List<Runnable> pending = new ArrayList<>();
        doAnswer(i -> { pending.add(i.getArgument(0)); return null; }).when(clientThread).invokeLater(any(Runnable.class));
        ClientToolbar toolbar = mock(ClientToolbar.class);
        ChatboxPanelManager chatbox = mock(ChatboxPanelManager.class);
        net.runelite.client.game.chatbox.ChatboxTextMenuInput removeInput = mock(net.runelite.client.game.chatbox.ChatboxTextMenuInput.class, RETURNS_SELF);
        when(chatbox.openTextMenuInput(anyString())).thenReturn(removeInput);
        final Runnable[] confirmRemoval = new Runnable[1];
        doAnswer(i -> { confirmRemoval[0] = i.getArgument(1); return removeInput; })
            .when(removeInput).option(eq("Remove folder"), any(Runnable.class));
        net.runelite.client.game.chatbox.ChatboxTextInput nameInput = mock(net.runelite.client.game.chatbox.ChatboxTextInput.class, RETURNS_SELF);
        when(chatbox.openTextInput(anyString())).thenReturn(nameInput);
        List<java.util.function.Consumer<String>> nameSubmissions = new ArrayList<>();
        doAnswer(i -> { nameSubmissions.add(i.getArgument(0)); return nameInput; })
            .when(nameInput).onDone(any(java.util.function.Consumer.class));
        Client client = mock(Client.class);
        when(client.getSpriteOverrides()).thenReturn(new HashMap<>());
        when(client.createSpritePixels(any(int[].class), anyInt(), anyInt())).thenAnswer(i -> mock(net.runelite.api.SpritePixels.class));
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        BankLibraryStore store = new BankLibraryStore(config, new Gson());
        BankTab saved = new BankTab(); saved.name = "cox"; saved.folder = "Raids"; saved.iconItemId = 385; saved.itemIds.add(385); saved.itemIds.add(13441);
        store.library.folders.add("Raids"); store.library.tabs.add(saved); store.save();
        TabInterface tabs = mock(TabInterface.class);
        LayoutManager layouts = mock(LayoutManager.class);
        BankSearch bankSearch = mock(BankSearch.class);
        BetterBankOrganisingPlugin plugin = new BetterBankOrganisingPlugin();
        RuneLiteImportConfirmation confirmation = mock(RuneLiteImportConfirmation.class);
        doReturn(true).when(confirmation).confirm();
        boolean[] sidePanel = {false};
        Guice.createInjector(new AbstractModule() {
            @Override protected void configure()
            {
                bind(Gson.class).toInstance(new Gson());
                bind(RuneLiteImportConfirmation.class).toInstance(confirmation);
                bind(BankConflictWarning.class).toInstance(mock(BankConflictWarning.class));
                bind(ReplacementTooltip.class).toInstance(mock(ReplacementTooltip.class));
                bind(BankRecoveryControls.class).toInstance(mock(BankRecoveryControls.class));
                bind(WornTabMenus.class).toInstance(mock(WornTabMenus.class));
                bind(BankTabSearch.class).toInstance(mock(BankTabSearch.class));
                bind(net.runelite.client.ui.overlay.OverlayManager.class).toInstance(mock(net.runelite.client.ui.overlay.OverlayManager.class));
                bind(BankLibraryStore.class).toInstance(store);
                bind(ConfigManager.class).toInstance(config);
                bind(ClientThread.class).toInstance(clientThread);
                bind(ClientToolbar.class).toInstance(toolbar);
                bind(Client.class).toInstance(client);
                bind(ItemManager.class).toInstance(items);
                bind(SpriteManager.class).toInstance(mock(SpriteManager.class));
                bind(ChatboxPanelManager.class).toInstance(chatbox);
                bind(TagManager.class);
                bind(TabInterface.class).toInstance(tabs);
                bind(LayoutManager.class).toInstance(layouts);
                bind(PotionBankView.class).toInstance(mock(PotionBankView.class));
                bind(BankScroll.class).toInstance(mock(BankScroll.class));
                bind(SetupToolbar.class).toInstance(new SetupToolbar(client, plugin, config, mock(BankTagsConfig.class)));
                bind(PotionSourceControl.class).toInstance(new PotionSourceControl(client, mock(BankTagsConfig.class), config, bankSearch));
                bind(EventBus.class).toInstance(mock(EventBus.class));
                bind(BankSearch.class).toInstance(bankSearch);
                bind(BankTagsConfig.class).toInstance(new BankTagsConfig() {
                    public boolean sidePanel() { return sidePanel[0]; }
                    public void position(int i) { }
                    public void tab(String s) { }
                });
                bind(boolean.class).annotatedWith(Names.named("developerMode")).toInstance(false);
            }
        }).injectMembers(plugin);
        assertEquals(Plugin.class, plugin.getClass().getSuperclass());
        assertArrayEquals(new String[]{"Bank Tags", "Bank Tag Layouts", "Bank Tag Folders", "Potion Storage", "Bank Screenshot"}, plugin.getClass().getAnnotation(PluginDescriptor.class).conflicts());
        SwingUtilities.invokeAndWait(() -> {
            try { plugin.startUp(); } catch (Exception ex) { throw new RuntimeException(ex); }
        });
        for (Runnable action : new ArrayList<>(pending)) action.run();
        pending.clear();
        SwingUtilities.invokeAndWait(() -> { });
        assertTrue(store.names().contains("cox"));
        assertTrue(store.library.folders.contains("Raids"));
        verify(toolbar, never()).addNavigation(any()); verify(toolbar, never()).openPanel(any());
        net.runelite.client.events.ConfigChanged sidePanelChange = mock(net.runelite.client.events.ConfigChanged.class);
        when(sidePanelChange.getGroup()).thenReturn(BetterBankOrganisingPlugin.CONFIG_GROUP);
        when(sidePanelChange.getKey()).thenReturn("sidePanel");
        sidePanel[0] = true; plugin.onConfigChanged(sidePanelChange); SwingUtilities.invokeAndWait(() -> {});
        org.mockito.ArgumentCaptor<NavigationButton> button = org.mockito.ArgumentCaptor.forClass(NavigationButton.class);
        verify(toolbar).addNavigation(button.capture());
        assertNotNull(button.getValue().getPanel());
        verify(toolbar).openPanel(button.getValue());
        sidePanel[0] = false; plugin.onConfigChanged(sidePanelChange); SwingUtilities.invokeAndWait(() -> {});
        verify(toolbar).removeNavigation(button.getValue());
        sidePanel[0] = true; plugin.onConfigChanged(sidePanelChange); SwingUtilities.invokeAndWait(() -> {});
        verify(toolbar, times(2)).addNavigation(button.getValue());
        verify(layouts).register();
        int[] ints = new int[]{0, 13441};
        when(client.getIntStack()).thenReturn(ints);
        when(client.getIntStackSize()).thenReturn(2);
        when(client.getObjectStack()).thenReturn(new Object[]{"tag:cox"});
        when(client.getObjectStackSize()).thenReturn(1);
        net.runelite.api.events.ScriptCallbackEvent filter = new net.runelite.api.events.ScriptCallbackEvent();
        filter.setEventName("bankSearchFilter");
        plugin.onScriptCallbackEvent(filter);
        assertEquals("CoX item must pass the actual bank filter", 1, ints[0]);
        ints[0] = 0;
        ints[1] = 999999;
        plugin.onScriptCallbackEvent(filter);
        assertEquals("Unrelated item must be excluded", 0, ints[0]);
        when(client.getGameState()).thenReturn(net.runelite.api.GameState.LOGGED_IN);
        plugin.createBankFolder(null);
        List<Runnable> inputActions = new ArrayList<>(pending); pending.clear();
        inputActions.forEach(Runnable::run);
        verify(chatbox).openTextInput("Folder name:");
        verify(nameInput).value("");
        nameSubmissions.get(nameSubmissions.size() - 1).accept("PvM");
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue(store.library.folders.contains("PvM"));
        plugin.renameBankFolder("PvM");
        inputActions = new ArrayList<>(pending); pending.clear();
        inputActions.forEach(Runnable::run);
        verify(chatbox).openTextInput("New folder name:");
        verify(nameInput).value("PvM");
        nameSubmissions.get(nameSubmissions.size() - 1).accept("Bosses");
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue(store.library.folders.contains("Bosses"));
        assertFalse(store.library.folders.contains("PvM"));
        plugin.removeBankFolder("Bosses");
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        assertTrue("Opening confirmation must retain the folder", store.library.folders.contains("Bosses"));
        assertNotNull(confirmRemoval[0]);
        confirmRemoval[0].run();
        SwingUtilities.invokeAndWait(() -> {});
        assertFalse(store.library.folders.contains("Bosses"));
        net.runelite.api.widgets.Widget bankWidget = mock(net.runelite.api.widgets.Widget.class);
        when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.ITEMS)).thenReturn(bankWidget);
        plugin.takeTabScreenshot("cox");
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        assertEquals("cox", plugin.getActiveTag());
        verify(tabs).openTag(eq("cox"), any(), eq(BankTagsService.OPTION_ALLOW_MODIFICATIONS), eq(true));
        plugin.takeBankScreenshot();
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        assertNull(plugin.getActiveTag());
        verify(client).setVarbit(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB, 0);
        verify(bankSearch).reset(true);
        data.put("banktags.tagtabs", "zulrah");
        data.put("banktags.icon_zulrah", "385");
        data.put("banktags.item_385", "zulrah");
        data.put("inventorysetups.setupsV3_"+InventorySetupsImport.hash("Zulrah"),"{\"name\":\"Zulrah\",\"inv\":[{\"id\":3024}]}");
        data.put("inventorysetups.sections","[{\"name\":\"Imported setups\",\"setups\":[\"Zulrah\"]}]");

        when(confirmation.confirm()).thenReturn(false);
        Map<String, String> beforeNo = new LinkedHashMap<>(data);
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue("No must not enqueue an import", pending.isEmpty()); assertEquals(beforeNo, data);
        when(confirmation.confirm()).thenAnswer(i -> {
            when(config.getRSProfileKey()).thenReturn("synthetic-b"); return true;
        });
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue("A changed account while confirming must cancel", pending.isEmpty()); assertEquals(beforeNo, data);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        doReturn(true).when(confirmation).confirm();
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue(store.names().contains("zulrah"));
        assertTrue("The same RuneLite action must include Inventory Setups",store.names().contains("zulrah (2)"));
        assertEquals("Imported setups",data.get(BankLibraryStore.ENGINE+".folder_zulrah (2)"));
        assertTrue(store.library.folders.contains("Imported setups"));

        assertTrue(store.names().contains("cox"));
        assertEquals("zulrah", data.get("banktags.tagtabs"));
        Map<String, String> afterImport = new LinkedHashMap<>(data);
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals("Repeated imports must be no-ops", afterImport, data);
        data.put("banktags.tagtabs", "zulrah,broken"); data.put("banktags.layout_broken", "385,invalid");
        Map<String, String> corruptSource = new LinkedHashMap<>(data);
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals("Malformed source must not partially import tabs", corruptSource, data);
        data.put("banktags.tagtabs", "zulrah,fresh"); data.remove("banktags.layout_broken");
        Map<String, String> beforeAccountChange = new LinkedHashMap<>(data);
        when(config.getConfiguration("banktags", "tagtabs")).thenAnswer(i -> {
            when(config.getRSProfileKey()).thenReturn("synthetic-b"); return data.get("banktags.tagtabs");
        });
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals("Account switch during reading must cancel without writing", beforeAccountChange, data);
        when(config.getConfiguration("banktags", "tagtabs")).thenAnswer(i -> data.get("banktags.tagtabs"));
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(config.getConfiguration("banktags", "tagtabs")).thenAnswer(i -> {
            when(profile.getId()).thenReturn(43L); return data.get("banktags.tagtabs");
        });
        plugin.importFromRuneLite();
        SwingUtilities.invokeAndWait(() -> {});
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals("Profile switch during reading must cancel without writing", beforeAccountChange, data);
        when(profile.getId()).thenReturn(42L);
        when(config.getConfiguration("banktags", "tagtabs")).thenAnswer(i -> data.get("banktags.tagtabs"));
        // Setup capture uses the native name field and rejects a changed account.
        when(client.getWidget(net.runelite.api.gameval.InterfaceID.Bankmain.ITEMS_CONTAINER)).thenReturn(bankWidget);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        net.runelite.api.ItemContainer inventory = mock(net.runelite.api.ItemContainer.class);
        when(inventory.getItems()).thenReturn(new net.runelite.api.Item[]{new net.runelite.api.Item(385, 2)});
        when(client.getItemContainer(net.runelite.api.gameval.InventoryID.INV)).thenReturn(inventory);
        doAnswer(i -> { pending.add(i.getArgument(0)); return null; }).when(clientThread).invoke(any(Runnable.class));
        plugin.createTabFromSetup();
        verify(chatbox).openTextInput("Setup tab name:");
        java.util.function.Consumer<String> oldSetup = nameSubmissions.get(nameSubmissions.size() - 1);
        when(config.getRSProfileKey()).thenReturn("synthetic-b");
        oldSetup.accept("stale");
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        verify(tabs, never()).saveSetupTab(any());
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(tabs.saveSetupTab(any())).thenReturn(true);
        plugin.createTabFromSetup();
        nameSubmissions.get(nameSubmissions.size() - 1).accept("My Setup");
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        org.mockito.ArgumentCaptor<Layout> capturedSetup = org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(tabs).saveSetupTab(capturedSetup.capture());
        assertEquals("my setup", capturedSetup.getValue().getTag());
        assertEquals(385, capturedSetup.getValue().getItemAtPos(4));
        SwingUtilities.invokeAndWait(() -> {});
        Layout existingSetup = new Layout("cox"); existingSetup.setItemAtPos(999, 6);
        when(layouts.loadLayout("cox")).thenReturn(existingSetup);
        when(inventory.getItems()).thenReturn(new net.runelite.api.Item[]{new net.runelite.api.Item(600000, 1)});
        plugin.addCurrentSetupToTab("cox");
        verify(layouts).saveLayout(argThat(layout -> layout.getTag().equals("cox")
            && layout.count(999) == 1 && layout.count(600000) == 1));
        assertTrue(data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".item_600000").contains("cox"));
        assertEquals(0, existingSetup.count(600000));
        SwingUtilities.invokeAndWait(() -> {});
        data.put(BetterBankOrganisingPlugin.CONFIG_GROUP + ".item_385", "cox,zulrah");
        data.put(BetterBankOrganisingPlugin.CONFIG_GROUP + ".item_-3024", "cox,zulrah");
        data.put(BetterBankOrganisingPlugin.CONFIG_GROUP + ".layout_cox", "999");
        String folderBeforeClear = store.folderOf("cox");
        String iconBeforeClear = data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".icon_cox");
        doAnswer(i -> {
            Layout updated = i.getArgument(0);
            if (updated.getTag().equals("cox") && updated.getLayout().length == 0)
                data.put(BetterBankOrganisingPlugin.CONFIG_GROUP + ".layout_cox", "");
            return null;
        }).when(layouts).saveLayout(any());
        plugin.openTag("cox", existingSetup);
        plugin.clearBankTabItems("cox"); SwingUtilities.invokeAndWait(() -> {}); store.load();
        assertEquals("cox", plugin.getActiveTag()); assertEquals(0, plugin.getActiveLayout().getLayout().length);
        assertTrue(store.names().contains("cox")); assertEquals(folderBeforeClear, store.folderOf("cox"));
        assertEquals(iconBeforeClear, data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".icon_cox"));
        assertEquals("zulrah", data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".item_385"));
        assertEquals("zulrah", data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".item_-3024"));
        BankTab cleared = store.library.tabs.stream().filter(tab -> tab.name.equals("cox")).findFirst().get();
        assertTrue(cleared.itemIds.isEmpty()); assertTrue(cleared.layout.isEmpty());
        assertEquals("", data.get(BetterBankOrganisingPlugin.CONFIG_GROUP + ".layout_cox"));
        clearInvocations(tabs, client, bankSearch);
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB)).thenReturn(3);
        plugin.takeCurrentTabScreenshot();
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        verify(client, never()).setVarbit(anyInt(), anyInt());
        verify(tabs, never()).openTag(anyString(), any(), anyInt(), anyBoolean());
        verify(bankSearch, never()).reset(anyBoolean());
        // Reset must invalidate a confirmed import already waiting on the client thread.
        plugin.importFromRuneLite(); SwingUtilities.invokeAndWait(() -> {});
        assertFalse(pending.isEmpty());
        Map<String, String> originalRuneLite = data.entrySet().stream().filter(e -> e.getKey().startsWith("banktags."))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        SwingUtilities.invokeAndWait(plugin::resetConfiguration);
        assertTrue(store.names().isEmpty()); assertTrue(store.library.tabs.isEmpty()); assertFalse(plugin.hasBankTabs());
        inputActions = new ArrayList<>(pending); pending.clear(); inputActions.forEach(Runnable::run);
        SwingUtilities.invokeAndWait(() -> {});
        assertTrue("Queued import cannot resurrect reset tabs", store.names().isEmpty());
        verify(config, times(2)).setDefaultConfiguration(any(BankTagsConfig.class), eq(false));
        store.load(); assertTrue(store.library.tabs.isEmpty());
        originalRuneLite.forEach((key, value) -> assertEquals(value, data.get(key)));
        assertEquals(0, store.prepareRuneLiteImport().existingTabs);
        verify(tabs).deinit();
        SwingUtilities.invokeAndWait(() -> {
            try { plugin.shutDown(); } catch (Exception ex) { throw new RuntimeException(ex); }
        });
        verify(toolbar, times(2)).removeNavigation(button.getValue());
        verify(layouts).unregister();
    }
}
