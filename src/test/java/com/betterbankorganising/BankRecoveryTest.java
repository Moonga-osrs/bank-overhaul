package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.LayoutManager;
import java.util.*;
import java.util.stream.Collectors;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankRecoveryTest
{
    final Map<String,String> data = new LinkedHashMap<>();
    ConfigManager config;
    BankLibraryStore store;
    BankRecovery recovery;
    BankEditHistory history;
    TagManager tags;
    LayoutManager layouts;
    final String engine = BankLibraryStore.ENGINE;
    @Before public void setup() throws Exception
    {
        config = mock(ConfigManager.class); Gson gson = new Gson();
        when(config.getRSProfileKey()).thenReturn("account-a");
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i -> data.get(i.getArgument(0)+"."+i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i -> data.keySet().stream().filter(k -> k.startsWith(i.getArgument(0))).collect(Collectors.toList()));
        doAnswer(i -> { put(i.getArgument(0),i.getArgument(1),String.valueOf((Object)i.getArgument(2))); return null; }).when(config).setConfiguration(anyString(),anyString(),any());
        doAnswer(i -> { put(i.getArgument(0),i.getArgument(1),null); return null; }).when(config).unsetConfiguration(anyString(),anyString());
        store = new BankLibraryStore(config,gson); recovery = new BankRecovery(config,gson,store); history = new BankEditHistory(config,gson);
        ItemManager items = mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        var constructor = TagManager.class.getDeclaredConstructor(ItemManager.class,ConfigManager.class); constructor.setAccessible(true); tags = constructor.newInstance(items,config);
        layouts = mock(LayoutManager.class);
        doAnswer(i -> { config.unsetConfiguration(engine,"layout_"+i.getArgument(0)); return null; }).when(layouts).removeLayout(anyString());
    }
    void put(String group,String key,String value)
    {
        String full = group+"."+key; if(value == null) data.remove(full); else data.put(full,value);
        if(history != null) { ConfigChanged event = new ConfigChanged(); event.setGroup(group); event.setKey(key); history.onConfigChanged(event); }
    }
    void seed()
    {
        put(engine,"tagtabs","cox"); put(engine,"item_385","cox,food"); put(engine,"item_-4151","cox");
        put(engine,"layout_cox","385,-1,4151,385"); put(engine,"icon_cox","4151");
        store.createFolder("Raids"); put(engine,"folder_cox","Raids"); store.capture();
        store.folderSettings("Raids").iconItemId=20997; store.save();
    }
    void delete() { tags.removeTag("cox"); put(engine,"tagtabs",""); put(engine,"layout_cox",null); store.capture(); }

    @Test public void trashKeepsLatestTenAndStorageSurvivesNewService()
    {
        seed(); for(int i=0;i<12;i++) recovery.remember("cox",true);
        assertEquals(10,recovery.entries(true).size());
        recovery.remember("cox",false);
        assertEquals(1,new BankRecovery(config,new Gson(),store).entries(false).size());
        assertEquals(10,recovery.entries(true).size());
    }
    @Test public void restoresExactSlotsVariationMembershipFolderAndConsumesTrash()
    {
        seed(); recovery.remember("cox",true); String id=recovery.entries(true).get(0).id; delete(); store.removeFolder("Raids");
        recovery.restore(true,id,"restored",tags,layouts);
        assertEquals("385,-1,4151,385",data.get(engine+".layout_restored"));
        assertEquals("restored",data.get(engine+".item_-4151"));
        assertEquals("food,restored",data.get(engine+".item_385"));
        assertEquals("Raids",data.get(engine+".folder_restored"));
        assertEquals(20997,store.folderSettings("Raids").iconItemId);
        assertTrue(recovery.entries(true).isEmpty()); assertEquals(Collections.singletonList("restored"),store.names());
    }
    @Test public void conflictDoesNotMutateAndArchiveCanBeRestoredUnderFreshName()
    {
        seed(); recovery.remember("cox",false); String id=recovery.entries(false).get(0).id; Map<String,String> before=new LinkedHashMap<>(data);
        try { recovery.restore(false,id,"cox",tags,layouts); fail(); } catch(IllegalArgumentException expected) { }
        assertEquals(before,data);
        recovery.restore(false,id,"cox copy",tags,layouts);
        assertEquals(Arrays.asList("cox copy","cox"),store.names());
        assertTrue(data.get(engine+".item_385").contains("cox copy"));
        assertEquals(1,recovery.entries(false).size());
    }
    @Test public void emptyEnabledAndDisabledLayoutsAreDistinct()
    {
        seed(); put(engine,"layout_cox",""); recovery.remember("cox",false); String first=recovery.entries(false).get(0).id;
        put(engine,"layout_cox",null); recovery.remember("cox",false); String second=recovery.entries(false).get(0).id;
        recovery.restore(false,first,"empty",tags,layouts); recovery.restore(false,second,"disabled",tags,layouts);
        assertEquals("",data.get(engine+".layout_empty")); assertFalse(data.containsKey(engine+".layout_disabled"));
    }
    @Test public void undoRedoGroupsOrganisationAndNeverTouchesNativeBankOrPreferences()
    {
        seed(); history.start(); put(engine,"tagtabs","cox,tob"); put(engine,"item_11802","tob");
        put(engine,"takeFromStorage","false"); put("banktags","tagtabs","source"); history.checkpoint();
        assertTrue(history.undo()); store.load(); store.capture(); history.checkpoint();
        assertEquals("cox",data.get(engine+".tagtabs")); assertFalse(data.containsKey(engine+".item_11802"));
        assertEquals("false",data.get(engine+".takeFromStorage")); assertEquals("source",data.get("banktags.tagtabs"));
        assertTrue(history.redo()); assertEquals("cox,tob",data.get(engine+".tagtabs"));
        assertTrue(history.undo()); put(engine,"icon_cox","995"); history.checkpoint(); assertFalse(history.canRedo());
    }
    @Test public void deletingAndRestoringTrashIsOneReversibleChange()
    {
        seed(); history.start(); recovery.remember("cox",true); delete(); history.checkpoint();
        assertTrue(history.undo()); store.load(); store.capture(); history.checkpoint();
        assertEquals("cox",data.get(engine+".tagtabs")); assertTrue(recovery.entries(true).isEmpty());
        assertTrue(history.redo()); assertEquals(1,recovery.entries(true).size()); assertEquals("",data.get(engine+".tagtabs"));
    }
    @Test public void folderExpansionAndSelectionDoNotCreateHistoryButFolderRenameDoes()
    {
        seed(); history.start(); store.folderSettings("Raids").expanded=false; store.save(); put(engine,"lastTag","cox"); history.checkpoint(); assertFalse(history.canUndo());
        store.renameFolder("Raids","Bosses"); history.checkpoint(); assertTrue(history.undo()); store.load(); store.capture();
        assertTrue(store.folderNames().contains("Raids")); assertEquals("Raids",data.get(engine+".folder_cox"));
    }
    @Test public void accountSwitchAndResetClearHistoryAndSavedTabs()
    {
        seed(); history.start(); put(engine,"icon_cox","995"); history.checkpoint(); assertTrue(history.canUndo());
        when(config.getRSProfileKey()).thenReturn("account-b"); assertFalse(history.undo());
        recovery.remember("cox",true); recovery.remember("cox",false); history.stop(); store.reset(); history.start();
        assertTrue(recovery.entries(true).isEmpty()); assertTrue(recovery.entries(false).isEmpty()); assertFalse(history.undo());
    }
    @Test public void restoreWriteFailureRollsBackOnlyOwnData()
    {
        seed(); recovery.remember("cox",true); String id=recovery.entries(true).get(0).id; delete(); Map<String,String> before=new LinkedHashMap<>(data);
        doThrow(new IllegalStateException("write failed")).when(config).setConfiguration(engine,"icon_restored",4151);
        try { recovery.restore(true,id,"restored",tags,layouts); fail(); } catch(IllegalStateException expected) { }
        assertEquals(before,data);
    }
}
