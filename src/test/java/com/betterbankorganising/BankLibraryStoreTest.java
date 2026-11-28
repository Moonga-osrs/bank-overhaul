package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import com.betterbankorganising.tabs.LayoutManager;
import com.google.gson.Gson;
import java.util.*;
import java.util.stream.Collectors;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankLibraryStoreTest
{
    @Test public void resetClearsAll61TabsLibraryFoldersAndTagsSoSourceTabsCanBeImportedAgain()
    {
        String tabs = java.util.stream.IntStream.range(0, 61).mapToObj(i -> "tab" + i).collect(Collectors.joining(","));
        data.put("banktags.tagtabs", tabs); data.put("banktags.item_385", tabs);
        data.put("banktaglayouts.layout_tab0", "385:0");
        data.put(BankLibraryStore.ENGINE + ".tagtabs", tabs);
        data.put(BankLibraryStore.ENGINE + ".item_385", tabs);
        data.put(BankLibraryStore.ENGINE + ".layout_tab0", "385");
        data.put(BankLibraryStore.ENGINE + ".hidden_tab0", "true");
        data.put(BankLibraryStore.ENGINE + ".tab", "tab0");
        data.put("betterbankorganising-engine-extra.setting", "keep");
        store.capture(); store.createFolder("Raids"); store.moveToFolder("tab0", "Raids");
        Map<String, String> source = data.entrySet().stream().filter(e -> !e.getKey().startsWith(BankLibraryStore.ENGINE + ".")
            && !e.getKey().startsWith("betterbankorganising.")).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        store.reset();
        assertTrue(store.names().isEmpty()); assertTrue(store.library.tabs.isEmpty()); assertTrue(store.library.folders.isEmpty());
        assertTrue(store.library.folderSettings.isEmpty()); assertTrue(store.library.rootOrder.isEmpty());
        assertEquals(source, data); store.load(); assertTrue(store.library.tabs.isEmpty());
        RuneLiteTabImport.Result prepared = store.prepareRuneLiteImport();
        assertEquals(61, prepared.activeTabs); assertEquals(0, prepared.existingTabs); assertEquals(61, prepared.data.tabs.size());
        store.importRuneLiteTabs(prepared.data, mock(TagManager.class), mock(LayoutManager.class));
        assertEquals(61, store.names().size());
    }

    @Test public void resetClearsOnlyCurrentAccountsOwnScopedKeys()
    {
        when(config.getRSProfileKey()).thenReturn("rsprofile.current");
        when(config.getRSProfileConfigurationKeys(BankLibraryStore.ENGINE, "rsprofile.current", ""))
            .thenReturn(Arrays.asList("bankPotions", "potionPlacement", "dislikedPotions"));
        store.reset();
        verify(config).unsetConfiguration(BankLibraryStore.ENGINE, "rsprofile.current", "bankPotions");
        verify(config).unsetConfiguration(BankLibraryStore.ENGINE, "rsprofile.current", "potionPlacement");
        verify(config, never()).unsetConfiguration(anyString(), eq("rsprofile.other"), anyString());
        verify(config, never()).unsetConfiguration(eq("banktags"), anyString());
    }
    private final Map<String, String> data = new LinkedHashMap<>();
    private ConfigManager config;
    private BankLibraryStore store;

    @Test public void folderSnapshotsIncludeEmptyNewFoldersAndStayIndependent()
    {
        store.createFolder("Raids");
        List<String> previous = store.folderNames();
        store.createFolder("Fresh");
        assertEquals(Arrays.asList("Raids", "Fresh"), store.folderNames());
        assertEquals(Collections.singletonList("Raids"), previous);
        store.renameFolder("Fresh", "Bosses");
        assertEquals(Arrays.asList("Raids", "Bosses"), store.folderNames());
        store.removeFolder("Bosses");
        assertEquals(Collections.singletonList("Raids"), store.folderNames());
    }

    private com.betterbankorganising.tabs.TagTab tab(String name)
    {
        com.betterbankorganising.tabs.TagTab tab = new com.betterbankorganising.tabs.TagTab();
        tab.setTag(name); tab.setIconItemId(385); return tab;
    }

    @Test public void openFolderShowsAllItsTabsAndClosedFolderHidesOnlyChildren()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox,tob,food");
        store.capture();
        store.createFolder("Raids");
        store.moveToFolder("cox", "Raids");
        store.moveToFolder("tob", "Raids");
        java.util.List<com.betterbankorganising.tabs.TagTab> nativeTabs = java.util.Arrays.asList(tab("cox"), tab("tob"), tab("food"));
        java.util.List<com.betterbankorganising.tabs.TagTab> rows = store.bankRows(nativeTabs);
        assertEquals(4, rows.size());
        assertEquals("food", rows.get(0).getTag());
        assertTrue(rows.get(1) instanceof com.betterbankorganising.tabs.FolderTab);
        assertEquals("cox", rows.get(2).getTag());
        assertEquals("tob", rows.get(3).getTag());
        store.setFolderExpanded("Raids", false);
        assertEquals(2, store.bankRows(nativeTabs).size());
        assertEquals("cox,tob,food", data.get(BankLibraryStore.ENGINE + ".tagtabs"));
        store.setFolderExpanded("Raids", true);
        assertEquals(4, store.bankRows(nativeTabs).size());
    }

    @Test public void folderRenameIconAndExpansionSurviveReloadAndKeepTabMembership()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        store.capture();
        store.createFolder("Raids");
        store.moveToFolder("cox", "Raids");
        store.setFolderIcon("Raids", 20851);
        store.setFolderExpanded("Raids", false);
        store.renameFolder("Raids", "Bossing");
        store.load();
        assertFalse(store.library.folders.contains("Raids"));
        assertEquals("Bossing", store.folderOf("cox"));
        assertEquals(20851, store.folderSettings("Bossing").iconItemId);
        assertFalse(store.folderSettings("Bossing").expanded);
        assertEquals("Bossing", store.library.tabs.get(0).folder);
        assertEquals("cox", data.get(BankLibraryStore.ENGINE + ".tagtabs"));
    }

    @Test public void moveToNoFolderRestoresRootTabAndMovingIntoFolderOpensIt()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        store.capture(); store.createFolder("Raids");
        store.setFolderExpanded("Raids", false);
        store.moveToFolder("cox", "Raids");
        assertTrue(store.folderSettings("Raids").expanded);
        store.setFolderExpanded("Raids", false);
        store.moveToFolder("cox", "");
        assertTrue(store.bankRows(java.util.Collections.singletonList(tab("cox"))).stream().anyMatch(t -> t.getTag().equals("cox")));
    }

    @Test public void oldStringFoldersAreUpgradedWithoutLosingData()
    {
        data.put("betterbankorganising.libraryV1", "{\"version\":1,\"folders\":[\"Raids\"],\"tabs\":[]}");
        store.load();
        assertTrue(store.folderSettings("Raids").expanded);
        assertEquals(-1, store.folderSettings("Raids").iconItemId);
        store.setFolderExpanded("Raids", false);
        store.load();
        assertFalse(store.folderSettings("Raids").expanded);
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsDuplicateFolderNameIgnoringCase()
    { store.createFolder("Raids"); store.createFolder("raids"); }

    @Test public void folderSwapMovesWholeGroupsAndSurvivesReload()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox,tob,food");
        store.capture(); store.createFolder("Raids"); store.createFolder("Skills");
        store.moveToFolder("cox", "Raids"); store.moveToFolder("tob", "Raids");
        store.setFolderIcon("Raids", 20851); store.setFolderExpanded("Skills", false);
        assertTrue(store.reorderRoot("Folder: Raids", "Folder: Skills", false));
        store.load();
        List<com.betterbankorganising.tabs.TagTab> rows = store.bankRows(Arrays.asList(tab("cox"), tab("tob"), tab("food")));
        assertEquals("food", rows.get(0).getTag());
        assertEquals("Skills", ((com.betterbankorganising.tabs.FolderTab) rows.get(1)).folder);
        assertEquals("Raids", ((com.betterbankorganising.tabs.FolderTab) rows.get(2)).folder);
        assertEquals("cox", rows.get(3).getTag()); assertEquals("tob", rows.get(4).getTag());
        assertEquals(20851, store.folderSettings("Raids").iconItemId);
        assertFalse(store.folderSettings("Skills").expanded);
        assertEquals("cox,tob,food", data.get(BankLibraryStore.ENGINE + ".tagtabs"));
    }

    @Test public void folderCanBeInsertedAmongUnfiledTabsAndRenameKeepsItsPosition()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "food,runes,cox");
        store.capture(); store.createFolder("Raids"); store.moveToFolder("cox", "Raids");
        assertTrue(store.reorderRoot("Folder: Raids", "runes", true));
        assertEquals(Arrays.asList("tag:food", "folder:Raids", "tag:runes"), store.library.rootOrder);
        store.renameFolder("Raids", "PvM"); store.load();
        assertEquals(Arrays.asList("tag:food", "folder:PvM", "tag:runes"), store.library.rootOrder);
        assertEquals("PvM", store.folderOf("cox"));
    }

    @Test public void droppingFolderOnAnotherFoldersChildTargetsTheWholeGroup()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox,tob");
        store.capture(); store.createFolder("A"); store.createFolder("B");
        store.moveToFolder("cox", "A"); store.moveToFolder("tob", "B");
        assertTrue(store.reorderRoot("Folder: A", "tob", true));
        assertEquals(Arrays.asList("folder:B", "folder:A"), store.library.rootOrder);
        assertEquals("A", store.folderOf("cox")); assertEquals("B", store.folderOf("tob"));
        assertTrue(store.reorderRoot("Folder: A", "cox", false));
        assertEquals(Arrays.asList("folder:B", "folder:A"), store.library.rootOrder);
    }

    @Test public void normalRootTabsStillReorderAndInvalidSourcesDoNothing()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "a,b"); store.capture();
        assertTrue(store.reorderRoot("a", "b", false));
        assertEquals("b", store.bankRows(Arrays.asList(tab("a"), tab("b"))).get(0).getTag());
        List<String> before = new ArrayList<>(store.library.rootOrder);
        assertFalse(store.reorderRoot("bank item", "a", true));
        assertFalse(store.reorderRoot("Folder: missing", "a", false));
        assertEquals(before, store.library.rootOrder);
    }

    @Test public void removingFolderKeepsTabsLayoutsAndMembershipAtTheGroupsPosition()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "food,cox,tob,runes");
        data.put(BankLibraryStore.ENGINE + ".item_385", "cox,tob");
        data.put(BankLibraryStore.ENGINE + ".layout_cox", "385,-1,385");
        store.capture(); store.createFolder("Raids"); store.moveToFolder("cox", "Raids"); store.moveToFolder("tob", "Raids");
        store.reorderRoot("Folder: Raids", "runes", true);
        store.setFolderExpanded("Raids", false);
        store.removeFolder("Raids"); store.load();
        assertFalse(store.library.folders.contains("Raids"));
        assertFalse(store.library.folderSettings.containsKey("Raids"));
        assertEquals(Arrays.asList("tag:food","tag:cox","tag:tob","tag:runes"), store.library.rootOrder);
        assertEquals("", store.folderOf("cox")); assertEquals("", store.folderOf("tob"));
        assertEquals("cox,tob", data.get(BankLibraryStore.ENGINE + ".item_385"));
        assertEquals("385,-1,385", data.get(BankLibraryStore.ENGINE + ".layout_cox"));
        assertEquals("food,cox,tob,runes", data.get(BankLibraryStore.ENGINE + ".tagtabs"));
    }

    @Test public void emptyFolderRemovalLeavesOtherFolderAndRootEntriesUntouched()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox"); store.capture();
        store.createFolder("Empty"); store.createFolder("Raids"); store.moveToFolder("cox", "Raids");
        store.removeFolder("Empty");
        assertEquals(Collections.singletonList("Raids"), store.library.folders);
        assertEquals(Collections.singletonList("folder:Raids"), store.library.rootOrder);
        assertEquals("Raids", store.folderOf("cox"));
    }

    @Test public void runeLiteImportReadsOnlyCurrentBankPluginDataIncludingLegacyLayouts()
    {
        data.put("banktags.tagtabs", "cox"); data.put("banktags.item_-3024", "cox");
        data.put("banktaglayouts.layout_cox", "385:0,385:2");
        data.put("banktags.useTabs", "false"); data.put("unrelated.secret", "ignored");
        data.put("other-profile.banktags.tagtabs", "tob");
        BankTabImport.Data imported = store.currentRuneLiteData();
        assertEquals(Collections.singleton("cox"), imported.tabs);
        assertEquals(1, imported.tags.size());
        assertTrue(imported.tags.get("cox").tab.itemIds.contains(-3024));
        assertEquals(Integer.valueOf(385), imported.tags.get("cox").tab.layout.get(2));
        assertEquals("false", data.get("banktags.useTabs"));
        assertEquals("ignored", data.get("unrelated.secret"));
    }

    @Test public void runeLiteImportReadsFreshActiveProfileInsteadOfCachedPreviousProfile()
    {
        data.put("banktags.tagtabs", "cox");
        assertTrue(store.currentRuneLiteData().tabs.contains("cox"));
        data.put("banktags.tagtabs", "tob");
        BankTabImport.Data next = store.currentRuneLiteData();
        assertEquals(Collections.singleton("tob"), next.tabs);
        assertFalse(next.tags.containsKey("cox"));
    }

    @Test public void runeLiteImportWithNoCurrentDataDoesNotUseAnotherProfilesData()
    {
        data.put("other-profile.banktags.tagtabs", "cox");
        data.put("banktags.useTabs", "true");
        assertNull(store.currentRuneLiteData());
        data.put("banktags.tagtabs", "");
        assertNull(store.currentRuneLiteData());
    }

    @Test public void overviewContainsCollapsedFolderTabsInSavedRootOrder()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "food,cox,tob");
        store.capture(); store.createFolder("Raids");
        store.moveToFolder("cox", "Raids"); store.moveToFolder("tob", "Raids");
        store.setFolderExpanded("Raids", false);
        store.reorderRoot("Folder: Raids", "food", false);
        java.util.List<com.betterbankorganising.tabs.TagTabOverview.Section> sections = store.overviewSections(Arrays.asList(tab("food"),tab("cox"),tab("tob")));
        assertEquals("Raids", sections.get(0).folder); assertEquals(2, sections.get(0).tabs.size());
        assertNull(sections.get(1).folder); assertEquals("food", sections.get(1).tabs.get(0).getTag());
        assertFalse(store.folderSettings("Raids").expanded);
    }

    @Before public void setup()
    {
        config = mock(ConfigManager.class);
        when(config.getConfiguration(anyString(), anyString())).thenAnswer(i -> data.get(i.getArgument(0) + "." + i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i -> data.keySet().stream()
            .filter(k -> k.startsWith(i.getArgument(0))).collect(Collectors.toList()));
        doAnswer(i -> { data.put(i.getArgument(0) + "." + i.getArgument(1), String.valueOf((Object)i.getArgument(2))); return null; })
            .when(config).setConfiguration(anyString(), anyString(), any());
        doAnswer(i -> { data.remove(i.getArgument(0) + "." + i.getArgument(1)); return null; })
            .when(config).unsetConfiguration(anyString(), anyString());
        store = new BankLibraryStore(config, new Gson());
    }

    @Test public void fileImportRollsBackOwnSettingsOnWriteFailure()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "other");
        data.put(BankLibraryStore.ENGINE + ".icon_other", "385");
        data.put(BankLibraryStore.ENGINE + ".takeFromStorage", "true");
        Map<String, String> original = new LinkedHashMap<>(data);
        TagManager tags = mock(TagManager.class);
        LayoutManager layouts = mock(LayoutManager.class);
        doAnswer(i -> { data.put(BankLibraryStore.ENGINE + ".item_385", "cox"); return null; })
            .when(tags).addTag(385, "cox", false);
        doThrow(new IllegalStateException("synthetic failure")).when(layouts).saveLayout(any());
        data.put("banktags.tagtabs", "cox"); data.put("banktags.layout_cox", "385");
        original = new LinkedHashMap<>(data);
        try { store.importRuneLiteTabs(store.prepareRuneLiteImport().data, tags, layouts); fail("Expected import failure"); }
        catch (IllegalStateException expected) { assertEquals(original, data); }
        verify(config, never()).unsetConfiguration(BankLibraryStore.ENGINE, "takeFromStorage");
        verify(config, never()).setConfiguration(eq(BankLibraryStore.ENGINE), eq("takeFromStorage"), any());
    }

    @Test public void runeLitePreparationLeavesOwnTabsAndFoldersUntouchedAndSkipsExistingNames()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox"); store.capture();
        store.createFolder("Raids"); store.moveToFolder("cox", "Raids");
        data.put("banktags.tagtabs", "cox,tob"); data.put("banktags.item_385", "cox,tob,food");
        Map<String, String> before = new LinkedHashMap<>(data);
        RuneLiteTabImport.Result prepared = store.prepareRuneLiteImport();
        assertEquals(Collections.singleton("tob"), prepared.data.tabs); assertEquals(1, prepared.existingTabs);
        assertEquals(before, data); assertEquals("Raids", store.folderOf("cox"));
    }

    @Test public void newRuneLiteTabDoesNotInheritSettingsLeftByADeletedDestinationTab()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        data.put(BankLibraryStore.ENGINE + ".layout_cox", "13441");
        for (String prefix : Arrays.asList("layout_", "icon_", "hidden_", "folder_"))
            data.put(BankLibraryStore.ENGINE + "." + prefix + "tob", "stale");
        data.put("banktags.tagtabs", "tob"); data.put("banktags.item_385", "tob,food");
        Map<String, String> source = data.entrySet().stream().filter(e -> e.getKey().startsWith("banktags."))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        TagManager tags = mock(TagManager.class); LayoutManager layouts = mock(LayoutManager.class);
        store.importRuneLiteTabs(store.prepareRuneLiteImport().data, tags, layouts);
        assertEquals("cox,tob", data.get(BankLibraryStore.ENGINE + ".tagtabs"));
        assertEquals("13441", data.get(BankLibraryStore.ENGINE + ".layout_cox"));
        for (String prefix : Arrays.asList("layout_", "icon_", "hidden_", "folder_"))
            assertNull(data.get(BankLibraryStore.ENGINE + "." + prefix + "tob"));
        verify(tags).removeTag("tob"); verify(tags, never()).removeTag("cox");
        verify(tags).addTag(385, "tob", false); verify(tags, never()).addTag(anyInt(), eq("food"), anyBoolean());
        source.forEach((key, value) -> assertEquals(value, data.get(key)));
    }

    @Test public void failedRuneLiteImportRestoresDeletedTabResidueAndLeavesLibraryAndSourceUntouched()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        data.put(BankLibraryStore.ENGINE + ".hidden_tob", "true");
        data.put(BankLibraryStore.ENGINE + ".layout_tob", "13441");
        data.put("banktags.tagtabs", "tob"); data.put("banktags.layout_tob", "385");
        Map<String, String> original = new LinkedHashMap<>(data);
        TagManager tags = mock(TagManager.class); LayoutManager layouts = mock(LayoutManager.class);
        doThrow(new IllegalStateException("write failed")).when(layouts).saveLayout(any());
        try { store.importRuneLiteTabs(store.prepareRuneLiteImport().data, tags, layouts); fail("Expected failure"); }
        catch (IllegalStateException expected) { assertEquals(original, data); }
    }

    @Test public void loadingOwnLibraryDoesNotAutomaticallyCopyAnyRuneLiteSettings()
    {
        data.put("banktags.tagtabs", "cox");
        data.put("banktags.item_-3024", "cox,old");
        data.put("banktags.useTabs", "false");
        data.put("banktaglayouts.layout_old", "invalid-stale-data");
        Map<String, String> original = new LinkedHashMap<>(data);
        store.load();
        assertEquals(original, data);
        assertTrue(store.names().isEmpty());
        assertTrue(store.library.tabs.isEmpty());
    }
    @Test public void appliesBothTagMembersAndLayoutOnlyItemsAndDoesNotResetAnEditedLayout()
    {
        BankTab tab = new TagCodec(new Gson()).decode("banktaglayoutsplugin:cox,385:0,385:4,banktag:cox,20851,-3024");
        tab.folder = "Raids";
        store.library.tabs.add(tab);
        TagManager tags = mock(TagManager.class);
        LayoutManager layouts = mock(LayoutManager.class);
        store.applyMissingTabs(tags, layouts);
        verify(tags).addTag(-3024, "cox", true);
        verify(tags, times(2)).addTag(385, "cox", false);
        org.mockito.ArgumentCaptor<Layout> layout = org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(layouts).saveLayout(layout.capture());
        assertEquals(385, layout.getValue().getItemAtPos(4));
        store.applyMissingTabs(tags, layouts);
        verify(layouts, times(1)).saveLayout(any());
        assertEquals("Raids", data.get(BankLibraryStore.ENGINE + ".folder_cox"));
    }

    @Test public void exportCapturesCurrentNativeLayoutAndSignedMembers()
    {
        data.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        data.put(BankLibraryStore.ENGINE + ".icon_cox", "20851");
        data.put(BankLibraryStore.ENGINE + ".item_-3024", "cox");
        data.put(BankLibraryStore.ENGINE + ".layout_cox", "385,-1,385");
        data.put(BankLibraryStore.ENGINE + ".folder_cox", "Raids");
        store.capture();
        BankTab tab = store.library.tabs.get(0);
        assertEquals("Raids", tab.folder);
        TagCodec codec = new TagCodec(new Gson());
        BankTab restored = codec.decode(codec.encode(tab));
        assertEquals(Integer.valueOf(-3024), restored.itemIds.get(0));
        assertEquals(Integer.valueOf(385), restored.layout.get(2));
        assertFalse(restored.layout.containsKey(1));
        store.selectFolder("Other");
        assertFalse(store.visible("cox"));
        store.selectFolder("Raids");
        assertTrue(store.visible("cox"));
        store.selectFolder("");
        assertTrue(store.visible("cox"));
    }
}
