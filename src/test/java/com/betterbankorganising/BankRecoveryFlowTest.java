package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.*;
import java.util.*;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.*;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankRecoveryFlowTest
{
    BetterBankOrganisingPlugin plugin=spy(new BetterBankOrganisingPlugin());
    Client client=mock(Client.class); ConfigManager config=mock(ConfigManager.class);
    BankRecovery recovery=mock(BankRecovery.class); BankEditHistory history=mock(BankEditHistory.class);
    LayoutManager layouts=mock(LayoutManager.class); TagManager tags=mock(TagManager.class);
    ChatboxPanelManager chatbox=mock(ChatboxPanelManager.class);
    ChatboxTextInput input=mock(ChatboxTextInput.class,RETURNS_SELF);
    ChatboxTextMenuInput menu=mock(ChatboxTextMenuInput.class,RETURNS_SELF);
    Map<String,Runnable> choices=new LinkedHashMap<>();
    Consumer<String> submission; Runnable close;
    BankLibraryStore store;
    void field(String name,Object value) throws Exception { var f=BetterBankOrganisingPlugin.class.getDeclaredField(name); f.setAccessible(true); f.set(plugin,value); }
    @Before public void setup() throws Exception
    {
        store=new BankLibraryStore(config,new Gson());
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(mock(Widget.class)); when(config.getRSProfileKey()).thenReturn("a");
        when(chatbox.openTextInput(anyString())).thenReturn(input); when(chatbox.openTextMenuInput(anyString())).thenReturn(menu);
        doAnswer(i->{submission=i.getArgument(0); return input;}).when(input).onDone(any(Consumer.class));
        doAnswer(i->{choices.put(i.getArgument(0),i.getArgument(1)); return menu;}).when(menu).option(anyString(),any(Runnable.class));
        doAnswer(i->{close=i.getArgument(0); return menu;}).when(menu).onClose(any(Runnable.class));
        ClientThread thread=mock(ClientThread.class); doAnswer(i->{((Runnable)i.getArgument(0)).run(); return null;}).when(thread).invoke(any(Runnable.class));
        field("running",true); field("client",client); field("configManager",config); field("clientThread",thread); field("chatboxPanelManager",chatbox);
        field("bankRecovery",recovery); field("bankEditHistory",history); field("libraryStore",store); field("tagManager",tags); field("layoutManager",layouts);
        field("tabInterface",mock(TabInterface.class)); field("bankSearch",mock(BankSearch.class)); field("itemManager",mock(ItemManager.class));
        field("config",new BankTagsConfig(){public void position(int i){} public void tab(String s){}});
        doNothing().when(plugin).openTag(anyString(),nullable(Layout.class)); doNothing().when(plugin).openBankTag(anyString()); doNothing().when(plugin).syncBankLibrary();
    }
    @Test public void bulkSaveIncludesOffscreenCopiesButNotHiddenUnchangedOrWrongTabItems() throws Exception
    {
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        ItemContainer bank=mock(ItemContainer.class); when(client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK)).thenReturn(bank);
        when(bank.count(24666)).thenReturn(1); when(bank.count(31106)).thenReturn(1);
        Layout original=new Layout("pvm",new int[]{21021,-1,21021,19544,385,21021});
        field("activeTag","pvm"); field("activeLayout",original); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        Widget parent=mock(Widget.class); when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        Widget a=mock(Widget.class), b=mock(Widget.class), c=mock(Widget.class), normal=mock(Widget.class), hidden=mock(Widget.class);
        when(a.getIndex()).thenReturn(0); when(a.getItemId()).thenReturn(24666);
        when(b.getIndex()).thenReturn(2); when(b.getItemId()).thenReturn(24666); when(b.getBounds()).thenReturn(new java.awt.Rectangle(0,5000,32,32));
        when(c.getIndex()).thenReturn(3); when(c.getItemId()).thenReturn(31106);
        when(normal.getIndex()).thenReturn(4); when(normal.getItemId()).thenReturn(385);
        when(hidden.getIndex()).thenReturn(5); when(hidden.getItemId()).thenReturn(24666); when(hidden.isHidden()).thenReturn(true);
        when(parent.getChildren()).thenReturn(new Widget[]{a,b,c,normal,hidden});
        assertEquals(3,plugin.shownReplacementCount("pvm")); assertEquals(0,plugin.shownReplacementCount("other"));
        plugin.saveAllShownReplacements("other"); verify(layouts,never()).saveLayout(any());
        plugin.saveAllShownReplacements("pvm");
        org.mockito.ArgumentCaptor<Layout> saved=org.mockito.ArgumentCaptor.forClass(Layout.class); verify(layouts).saveLayout(saved.capture());
        assertArrayEquals(new int[]{24666,-1,24666,31106,385,21021},saved.getValue().getLayout());
        assertArrayEquals(new int[]{21021,-1,21021,19544,385,21021},original.getLayout());
        verify(tags,never()).removeTag(21021,"pvm"); verify(tags).removeTag(19544,"pvm");
        verify(history,times(2)).checkpoint();
        when(bank.count(24666)).thenReturn(0); when(bank.count(31106)).thenReturn(0);
        assertEquals(0,plugin.shownReplacementCount("pvm")); plugin.saveAllShownReplacements("pvm");
        verify(layouts,times(1)).saveLayout(any());
    }

    @Test public void savingShownReplacementChangesOnlyOneSlotAndKeepsOtherCopiesAndTags() throws Exception
    {
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        ItemContainer bank=mock(ItemContainer.class); when(client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK)).thenReturn(bank);
        when(bank.count(24666)).thenReturn(1);
        Layout original=new Layout("pvm",new int[]{21021,-1,21021,385});
        field("activeTag","pvm"); field("activeLayout",original); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        plugin.saveShownReplacement(0,21021,24666);
        org.mockito.ArgumentCaptor<Layout> saved=org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(layouts).saveLayout(saved.capture());
        assertArrayEquals(new int[]{24666,-1,21021,385},saved.getValue().getLayout());
        assertArrayEquals(new int[]{21021,-1,21021,385},original.getLayout());
        verify(tags).addTag(24666,"pvm",false); verify(tags,never()).removeTag(anyInt(),anyString());
        verify(history,times(2)).checkpoint();
        field("activeLayout",new Layout("pvm",new int[]{21021,-1,385}));
        plugin.saveShownReplacement(0,21021,24666); verify(tags).removeTag(21021,"pvm");
        when(bank.count(24666)).thenReturn(0); plugin.saveShownReplacement(0,21021,24666);
        verify(layouts,times(2)).saveLayout(any());
    }

    @Test public void savingShownReplacementAlsoHandlesTabsWithoutLayouts() throws Exception
    {
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        ItemContainer bank=mock(ItemContainer.class); when(client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK)).thenReturn(bank); when(bank.count(24666)).thenReturn(1);
        field("activeTag","pvm"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        when(tags.requestedItemFor(24666,"pvm")).thenReturn(21021);
        plugin.saveShownReplacement(0,21021,24666);
        verify(tags).addTag(24666,"pvm",false); verify(tags).removeTag(21021,"pvm");
        verify(layouts,never()).saveLayout(any());
        java.lang.reflect.Field field=BetterBankOrganisingPlugin.class.getDeclaredField("tabInterface"); field.setAccessible(true);
        verify((TabInterface)field.get(plugin)).reloadActiveTab();
    }

    @Test public void newFolderTabUsesChosenFolderAndRejectsStaleOrDuplicateNames() throws Exception
    {
        store.createFolder("Raids");
        TabInterface tabs=mock(TabInterface.class); field("tabInterface",tabs);
        final String[] names={""};
        when(config.getConfiguration(BankLibraryStore.ENGINE,"tagtabs")).thenAnswer(i->names[0]);
        when(tabs.saveSetupTab(any())).thenAnswer(i->{Layout layout=i.getArgument(0); names[0]=layout.getTag(); return true;});
        plugin.createBankTabInFolder("Raids"); assertNotNull(submission);
        submission.accept("COX");
        verify(config,atLeastOnce()).setConfiguration(BankLibraryStore.ENGINE,"folder_cox","Raids");
        verify(tabs).refreshFolderRows(); assertTrue(store.folderSettings("Raids").expanded);
        plugin.createBankTabInFolder("Raids");
        doReturn(false).when(tabs).saveSetupTab(any()); submission.accept("cox");
        verify(tabs,times(1)).refreshFolderRows();
        plugin.createBankTabInFolder("Raids"); store.removeFolder("Raids"); submission.accept("new");
        verify(tabs,times(2)).saveSetupTab(any());
        store.createFolder("Raids"); plugin.createBankTabInFolder("Raids");
        when(config.getRSProfileKey()).thenReturn("different"); submission.accept("new");
        verify(tabs,times(2)).saveSetupTab(any());
    }

    @Test public void pastedInventorySetupUsesConfirmationAndBecomesAnOrdinaryTab() throws Exception
    {
        Map<String,String> values=new HashMap<>();
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i->values.get(i.getArgument(0)+"."+i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i->values.keySet().stream().filter(k->k.startsWith(i.getArgument(0))).collect(java.util.stream.Collectors.toList()));
        doAnswer(i->{values.put(i.getArgument(0)+"."+i.getArgument(1),String.valueOf((Object)i.getArgument(2)));return null;}).when(config).setConfiguration(anyString(),anyString(),any());
        doAnswer(i->{values.put(i.getArgument(0)+"."+i.getArgument(1),String.valueOf((Object)i.getArgument(2)));return null;}).when(config).setConfiguration(anyString(),anyString(),any(Object.class));
        net.runelite.client.config.ConfigProfile profile=mock(net.runelite.client.config.ConfigProfile.class); when(profile.getId()).thenReturn(42L); when(config.getProfile()).thenReturn(profile); field("libraryProfileId",42L); field("gson",new Gson());
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        ClientThread thread=mock(ClientThread.class); doAnswer(i->{((Runnable)i.getArgument(0)).run();return null;}).when(thread).invokeLater(any(Runnable.class)); field("clientThread",thread);
        RuneLiteImportConfirmation confirmation=mock(RuneLiteImportConfirmation.class); field("runeLiteImportConfirmation",confirmation);
        String json="{\"setup\":{\"name\":\"Exported Setup\",\"inv\":[{\"id\":385}]},\"layout\":[385,-1,385]}";
        plugin.importSharedTag(json); javax.swing.SwingUtilities.invokeAndWait(()->{}); assertTrue(values.isEmpty()); verify(layouts,never()).saveLayout(any());
        when(confirmation.confirmInventorySetups()).thenReturn(true);
        plugin.importSharedTag(json); javax.swing.SwingUtilities.invokeAndWait(()->{});
        assertEquals("exported setup",values.get(BankLibraryStore.ENGINE+".tagtabs")); verify(tags,atLeastOnce()).addTag(385,"exported setup",false);
        org.mockito.ArgumentCaptor<Layout> imported=org.mockito.ArgumentCaptor.forClass(Layout.class); verify(layouts).saveLayout(imported.capture()); assertEquals(385,imported.getValue().getItemAtPos(2));
        assertEquals("",values.get(BankLibraryStore.ENGINE+".folder_exported setup")); assertNotNull(values.get(BankLibraryStore.ENGINE+".origin_exported setup"));
        List<Runnable> queued=new ArrayList<>(); doAnswer(i->{queued.add(i.getArgument(0));return null;}).when(thread).invokeLater(any(Runnable.class));
        plugin.importSharedTag(json.replace("Exported Setup","Blocked Setup")); javax.swing.SwingUtilities.invokeAndWait(()->{});
        when(config.getRSProfileKey()).thenReturn("b"); queued.forEach(Runnable::run);
        verify(layouts,times(1)).saveLayout(any()); assertEquals("exported setup",values.get(BankLibraryStore.ENGINE+".tagtabs"));

    }

    @Test public void occupiedNamePromptsAndCancelDoesNotRestoreButFreshNameDoes()
    {
        BankRecovery.SavedTab saved=new BankRecovery.SavedTab(); saved.tab=new BankTab(); saved.tab.name="cox";
        when(recovery.find(true,"id")).thenReturn(saved); when(recovery.nameUsed("cox")).thenReturn(true);
        plugin.restoreBankTab(true,"id"); verify(chatbox).openTextInput("Name already in use. Restore tab as:");
        submission.accept(""); verify(recovery,never()).restore(anyBoolean(),anyString(),anyString(),any(),any());
        submission.accept("CoX restored"); verify(recovery).restore(true,"id","cox restored",tags,layouts);
        verify(plugin).openBankTag("cox restored");
    }
    @Test public void namePromptCannotRestoreIntoChangedAccount()
    {
        BankRecovery.SavedTab saved=new BankRecovery.SavedTab(); saved.tab=new BankTab(); saved.tab.name="cox";
        when(recovery.find(false,"id")).thenReturn(saved); when(recovery.nameUsed("cox")).thenReturn(true);
        plugin.restoreBankTab(false,"id"); when(config.getRSProfileKey()).thenReturn("b"); submission.accept("new name");
        verify(recovery,never()).restore(anyBoolean(),anyString(),anyString(),any(),any());
    }
    @Test public void autoLayoutCancelAndDismissDoNotPersistWhileKeepAddsTagsAndCanBeUndone() throws Exception
    {
        field("activeTag","cox"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        Layout previous=new Layout("cox"); previous.setItemAtPos(385,6); when(layouts.loadLayout("cox")).thenReturn(previous);
        Layout arranged=new Layout("cox"); arranged.setItemAtPos(4151,0); doReturn(arranged).when(plugin).previewAutoLayout(any());
        plugin.autoLayoutBankTab("cox"); choices.get("Cancel").run(); close.run(); verify(layouts,never()).saveLayout(any()); verifyNoInteractions(tags);
        plugin.autoLayoutBankTab("cox"); close.run(); verify(layouts,never()).saveLayout(any());
        plugin.autoLayoutBankTab("cox"); choices.get("Keep").run(); close.run(); verify(layouts).saveLayout(arranged); verify(tags).addTag(4151,"cox",false);
        verify(history,times(2)).checkpoint();
    }
    @Test public void footerAutoFormatUsesConfiguredStyleForBothPreviewAndSavedItems() throws Exception
    {
        when(config.getConfiguration(BankLibraryStore.ENGINE,"tagtabs")).thenReturn("cox");
        ItemContainer held=mock(ItemContainer.class);
        when(held.getItems()).thenReturn(new Item[]{new Item(385,1),new Item(3024,1)});
        when(client.getItemContainer(net.runelite.api.gameval.InventoryID.INV)).thenReturn(held);
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        BankTagsConfig settings=mock(BankTagsConfig.class,CALLS_REAL_METHODS); field("config",settings);
        Layout zigzag=plugin.previewSetup("cox",SetupFormat.AUTO);
        assertEquals(385,zigzag.getItemAtPos(0)); assertEquals(3024,zigzag.getItemAtPos(8));
        plugin.addCurrentSetupToTab("cox",SetupFormat.AUTO);
        org.mockito.ArgumentCaptor<Layout> saved=org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(layouts).saveLayout(saved.capture()); assertArrayEquals(zigzag.getLayout(),saved.getValue().getLayout());
        when(settings.autoLayoutStyle()).thenReturn(AutoLayoutStyle.PRESETS);
        Layout presets=plugin.previewSetup("cox",SetupFormat.AUTO);
        assertEquals(385,presets.getItemAtPos(4)); assertEquals(3024,presets.getItemAtPos(5));
        assertArrayEquals(presets.getLayout(),plugin.previewSetup("cox",SetupFormat.EQUIPMENT).getLayout());
    }

    @Test public void autoLayoutOldPromptCannotSaveAfterAccountSwitch() throws Exception
    {
        field("activeTag","cox"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        Layout previous=new Layout("cox"); when(layouts.loadLayout("cox")).thenReturn(previous); doReturn(previous).when(plugin).previewAutoLayout(any());
        plugin.autoLayoutBankTab("cox"); when(config.getRSProfileKey()).thenReturn("b"); choices.get("Keep").run(); verify(layouts,never()).saveLayout(any());
    }
}
