package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.*;
import java.util.*;
import java.util.stream.Collectors;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class InventorySetupsImportTest
{
    Map<String,String> values=new LinkedHashMap<>(); ConfigManager config=mock(ConfigManager.class); ItemManager items=mock(ItemManager.class);
    BankLibraryStore store; InventorySetupsImport reader; TagManager tags; LayoutManager layouts=mock(LayoutManager.class);
    @Before public void setup() throws Exception
    {
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i->values.get(i.getArgument(0)+"."+i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i->values.keySet().stream().filter(k->k.startsWith(i.getArgument(0))).collect(Collectors.toList()));
        doAnswer(i->{values.put(i.getArgument(0)+"."+i.getArgument(1),String.valueOf((Object)i.getArgument(2)));return null;}).when(config).setConfiguration(anyString(),anyString(),any());
        doAnswer(i->{values.put(i.getArgument(0)+"."+i.getArgument(1),String.valueOf((Object)i.getArgument(2)));return null;}).when(config).setConfiguration(anyString(),anyString(),any(Object.class));
        doAnswer(i->{values.remove(i.getArgument(0)+"."+i.getArgument(1));return null;}).when(config).unsetConfiguration(anyString(),anyString());
        when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); reader=new InventorySetupsImport(new Gson(),items,AutoLayoutStyle.ZIGZAG);
        store=new BankLibraryStore(config,new Gson());
        var constructor=TagManager.class.getDeclaredConstructor(ItemManager.class,ConfigManager.class); constructor.setAccessible(true); tags=constructor.newInstance(items,config);
        doAnswer(i->{Layout layout=i.getArgument(0); values.put(BankLibraryStore.ENGINE+".layout_"+layout.getTag(),Arrays.stream(layout.getLayout()).mapToObj(String::valueOf).collect(Collectors.joining(",")));return null;}).when(layouts).saveLayout(any());
    }
    void source(String name,String json)
    { values.put("inventorysetups.setupsV3_"+InventorySetupsImport.hash(name),json); }
    String setup(String name) { return "{\"name\":\""+name+"\",\"inv\":[{\"id\":385},null,{\"id\":385}],\"eq\":[null,null,null,{\"id\":4151}]}"; }
    InventorySetupsImport.Result plan() { return reader.plan(reader.read(config),config,store.library); }
    @Test public void combinedRuneLiteImportReservesBothSourcesAndRepeatedImportIsNoOp()
    {
        values.put("banktags.tagtabs","boss"); values.put("banktags.item_11802","boss");
        source("Boss",setup("Boss")); values.put("inventorysetups.sections","[{\"name\":\"Raids\",\"setups\":[\"Boss\"]}]");
        Map<String,String> before=new LinkedHashMap<>(values);
        CombinedRuneLiteImport result=CombinedRuneLiteImport.read(store,config,new Gson(),items,AutoLayoutStyle.ZIGZAG);
        assertEquals(1,result.bankTabs); assertEquals(1,result.inventoryTabs); assertEquals(1,result.newFolders);
        assertTrue(result.data.tabs.containsAll(Arrays.asList("boss","boss (2)"))); assertEquals(before,values);
        store.importRuneLiteTabs(result.data,tags,layouts);
        assertEquals("Raids",values.get(BankLibraryStore.ENGINE+".folder_boss (2)"));
        result=CombinedRuneLiteImport.read(store,config,new Gson(),items,AutoLayoutStyle.ZIGZAG);
        assertFalse(result.changes()); assertEquals(2,result.kept);
        before.forEach((key,value)->assertEquals(value,values.get(key)));
    }
    @Test public void combinedImportIncludesInventoryOnlyAndValidatesBothSourcesBeforeWriting()
    {
        source("Boss",setup("Boss")); assertEquals(1,CombinedRuneLiteImport.read(store,config,new Gson(),items,AutoLayoutStyle.ZIGZAG).inventoryTabs);
        values.put("banktags.tagtabs","fresh"); values.put("inventorysetups.sections","invalid-json"); Map<String,String> before=new LinkedHashMap<>(values);
        try { CombinedRuneLiteImport.read(store,config,new Gson(),items,AutoLayoutStyle.ZIGZAG); fail(); } catch(RuntimeException expected) { }
        assertEquals(before,values);
    }

    @Test public void profileFoldersAndOrderImportAllContainerKindsWithoutSourceWrites()
    {
        source("CoX",setup("CoX")); source("ToB",setup("ToB"));
        values.put("inventorysetups.setupsOrderV3_",new Gson().toJson(Arrays.asList(InventorySetupsImport.hash("ToB"),InventorySetupsImport.hash("CoX"))));
        values.put("inventorysetups.sections","[{\"name\":\"Raids\",\"setups\":[\"CoX\",\"ToB\",\"deleted setup\"]},{\"name\":\"Empty\",\"setups\":[]}]");
        Map<String,String> before=new LinkedHashMap<>(values); InventorySetupsImport.Result result=plan();
        assertEquals(Arrays.asList("cox","tob"),new ArrayList<>(result.data.tabs)); assertEquals("Raids",result.data.tags.get("cox").tab.folder);
        store.importRuneLiteTabs(result.data,tags,layouts); assertTrue(store.library.folders.containsAll(Arrays.asList("Raids","Empty")));
        assertEquals("Raids",values.get(BankLibraryStore.ENGINE+".folder_cox")); assertEquals("4151",values.get(BankLibraryStore.ENGINE+".icon_cox"));
        before.forEach((key,value)->assertEquals(value,values.get(key)));
        assertEquals(2,plan().skipped); assertTrue(plan().data.tabs.isEmpty());
    }
    @Test public void portableExamplePreservesNullsDuplicatesExactLayoutAndAllMembership()
    {
        String json="{\"setup\":{\"name\":\"Example\",\"inv\":[{\"id\":385},null,{\"id\":385}],\"eq\":[{\"id\":1163}],\"rp\":[{\"id\":560,\"q\":1000}],\"bp\":[{\"id\":9144}],\"qv\":[{\"id\":21326}],\"afi\":{\"3024\":{\"id\":3024,\"f\":true}},\"iId\":4151},\"layout\":[385,-1,385,560,21326,9144,11802]}";
        BankTab tab=reader.clipboard(json,config).setups.get("Example");
        assertEquals(4151,tab.iconItemId); assertFalse(tab.layout.containsKey(1)); assertEquals(tab.layout.get(0),tab.layout.get(2));
        assertTrue(tab.itemIds.containsAll(Arrays.asList(385,1163,560,9144,21326,11802))); assertTrue(tab.itemIds.stream().anyMatch(id->id<0));
        assertEquals(Integer.valueOf(11802),tab.layout.get(6));
    }
    @Test public void coreLayoutsWinOverLegacyAndMigrationDoesNotResurrectOldLayouts()
    {
        source("Boss",setup("Boss")); String core="banktags.layout__invsetup_"+InventorySetupsImport.hash("Boss");
        values.put(core,"385,-1,385"); values.put("banktaglayouts.inventory_setups_layout_Boss","11802:7");
        assertEquals(Integer.valueOf(385),reader.read(config).setups.get("Boss").layout.get(2));
        values.remove(core); assertEquals(Integer.valueOf(11802),reader.read(config).setups.get("Boss").layout.get(7));
        values.put("inventorysetups.migratedCoreBTL","true"); assertFalse(reader.read(config).setups.get("Boss").layout.containsValue(11802));
        values.put(core,""); assertTrue(reader.read(config).setups.get("Boss").layout.isEmpty());
    }
    @Test public void collisionsMakeFreshNamesAndMultipleSectionsProduceSeparateTabs()
    {
        values.put(BankLibraryStore.ENGINE+".tagtabs","boss"); values.put(BankLibraryStore.ENGINE+".item_385","boss,detached"); store.capture();
        source("Boss",setup("Boss")); source("detached",setup("detached"));
        values.put("inventorysetups.sections","[{\"name\":\"One\",\"setups\":[\"Boss\"]},{\"name\":\"Two\",\"setups\":[\"Boss\"]}]");
        InventorySetupsImport.Result result=plan(); assertEquals(3,result.data.tabs.size());
        assertTrue(result.data.tabs.containsAll(Arrays.asList("boss (one)","boss (two)","detached (2)")));
        assertEquals("One",result.data.tags.get("boss (one)").tab.folder);
        store.importRuneLiteTabs(result.data,tags,layouts); assertEquals("boss",store.names().get(0));
        assertEquals("One",values.get(BankLibraryStore.ENGINE+".folder_boss (one)"));
        assertNotNull(values.get(BankLibraryStore.ENGINE+".layout_boss (one)"));
        assertFalse(store.library.tabs.stream().filter(tab->tab.name.equals("boss (one)")).findFirst().orElseThrow().itemIds.isEmpty());
        assertTrue(plan().data.tabs.isEmpty());
    }
    @Test public void originSurvivesRenameAndTrashRestoreAndHistoryIncludesIt()
    {
        source("Boss",setup("Boss")); InventorySetupsImport.Result result=plan(); store.importRuneLiteTabs(result.data,tags,layouts);
        String origin=values.get(BankLibraryStore.ENGINE+".origin_boss"); tags.renameTag("boss","renamed"); values.put(BankLibraryStore.ENGINE+".tagtabs","renamed"); store.capture();
        assertEquals(origin,values.get(BankLibraryStore.ENGINE+".origin_renamed")); assertTrue(plan().data.tabs.isEmpty());
        BankRecovery recovery=new BankRecovery(config,new Gson(),store); recovery.remember("renamed",true); String id=recovery.entries(true).get(0).id;
        tags.removeTag("renamed"); values.put(BankLibraryStore.ENGINE+".tagtabs",""); tags.forgetImportOrigin("renamed"); store.capture();
        recovery.restore(true,id,"restored",tags,layouts); assertTrue(plan().data.tabs.isEmpty()); assertEquals(origin,values.get(BankLibraryStore.ENGINE+".origin_restored"));
        assertTrue(BankEditHistory.organisationKey("origin_restored"));
    }
    @Test public void oldListsAreUsedOnlyBeforeMigrationAndUnorderedV3RecordsAreIncluded()
    {
        values.put("inventorysetups.setupsV2","["+setup("Old")+"]"); assertTrue(reader.read(config).setups.containsKey("Old"));
        values.put("inventorysetups.migratedV3","true"); assertTrue(reader.read(config).setups.isEmpty());
        source("New",setup("New")); assertEquals(Collections.singleton("New"),reader.read(config).setups.keySet());
    }
    @Test public void generatedLayoutsIncludePouchQuiverBoltsAdditionalAndSparseInventory()
    {
        String json="{\"name\":\"Generated\",\"inv\":[null,{\"id\":385}],\"eq\":[{\"id\":1163}],\"rp\":[{\"id\":560}],\"bp\":[{\"id\":9144}],\"qv\":[{\"id\":21326}],\"afi\":{\"3024\":{\"id\":3024}}}";
        BankTab zigzag=reader.clipboard(json,config).setups.get("Generated"); assertEquals(Integer.valueOf(1163),zigzag.layout.get(0)); assertEquals(Integer.valueOf(385),zigzag.layout.get(16));
        BankTab presets=new InventorySetupsImport(new Gson(),items,AutoLayoutStyle.PRESETS).clipboard(json,config).setups.get("Generated");
        assertEquals(Integer.valueOf(1163),presets.layout.get(1)); assertEquals(Integer.valueOf(385),presets.layout.get(5));
        assertTrue(presets.layout.values().containsAll(Arrays.asList(560,9144,21326,3024)));
    }
    @Test public void fallbackPreservesLargeDuplicateRunsAndSpecialContainerHoles()
    {
        String json="{\"name\":\"Food\",\"inv\":["+String.join(",",Collections.nCopies(28,"{\"id\":385}"))+"],\"rp\":[null,{\"id\":560}],\"bp\":[{\"id\":9144}],\"qv\":[{\"id\":21326}]}";
        BankTab tab=new InventorySetupsImport(new Gson(),items,AutoLayoutStyle.PRESETS).clipboard(json,config).setups.get("Food");
        assertEquals(28,tab.layout.values().stream().filter(id->id==385).count()); assertEquals(Integer.valueOf(560),tab.layout.get(41));
        assertEquals(Integer.valueOf(9144),tab.layout.get(48)); assertEquals(Integer.valueOf(21326),tab.layout.get(2));
    }

    @Test public void invalidInputAndOverflowNeverProducePartialImports()
    {
        source("Good",setup("Good")); source("Bad","{\"name\":\"Bad\",\"inv\":[{\"id\":4294967681}]} ");
        Map<String,String> before=new LinkedHashMap<>(values); try { plan(); fail(); } catch(IllegalArgumentException expected) { } assertEquals(before,values);
        for(String invalid:Arrays.asList("{\"name\":\"bad\",\"inv\":[{\"id\":1.5}]}","{\"setup\":{\"name\":\"bad\"},\"layout\":[null]}","{\"name\":\"bad\",\"inv\":[{\"id\":0}]}"))
        { try { reader.clipboard(invalid,config); fail(invalid); } catch(IllegalArgumentException expected) { } }
    }
    @Test public void importFailureRollsBackFolderMetadataAndAllOwnKeys()
    {
        source("Boss",setup("Boss")); values.put("inventorysetups.sections","[{\"name\":\"New folder\",\"setups\":[\"Boss\"]}]");
        InventorySetupsImport.Result result=plan(); Map<String,String> before=new LinkedHashMap<>(values);
        doThrow(new IllegalStateException("write failed")).when(layouts).saveLayout(any());
        try { store.importRuneLiteTabs(result.data,tags,layouts); fail(); } catch(IllegalStateException expected) { }
        assertEquals(before,values); assertFalse(store.library.folders.contains("New folder"));
    }
    @Test public void bulkAndSectionClipboardExportsBecomeFoldersAndTabs()
    {
        String bulk="{\"setups\":[{\"setup\":"+setup("First")+",\"layout\":[385]},"+setup("Second")+"],\"sections\":[{\"name\":\"Group\",\"setups\":[\"Second\",\"First\"]}]}";
        InventorySetupsImport.Result result=reader.plan(reader.clipboard(bulk,config),config,store.library); assertEquals(2,result.data.tabs.size()); assertEquals("Group",result.data.tags.get("first").tab.folder);
        source("First",setup("First")); result=reader.plan(reader.clipboard("{\"name\":\"Imported group\",\"setups\":[\"First\"]}",config),config,store.library); assertEquals("Imported group",result.data.tags.get("first").tab.folder);
        result=reader.plan(reader.clipboard("[{\"name\":\"Mass group\",\"setups\":[\"First\"]},{\"name\":\"Empty group\",\"setups\":[]}]",config),config,store.library);
        assertEquals("Mass group",result.data.tags.get("first").tab.folder); assertTrue(result.data.folders.containsKey("Empty group"));

    }
}
