package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.Layout;
import com.betterbankorganising.tabs.LayoutManager;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/** Profile-owned recoverable tab snapshots, separate from active membership. */
@Singleton
public class BankRecovery
{
    static final String TRASH = "tabTrashV1", STORAGE = "tabStorageV1";
    public static final class SavedTab
    {
        public String id, layout;
        public BankTab tab;
        public BankFolder folder;
        public int position, rootPosition;
        public long savedAt;
        public String hidden;
    }
    private final ConfigManager config;
    private final Gson gson;
    private final BankLibraryStore store;
    @Inject public BankRecovery(ConfigManager config, Gson gson, BankLibraryStore store)
    { this.config = config; this.gson = gson; this.store = store; }

    public List<SavedTab> entries(boolean trash)
    {
        String raw = config.getConfiguration(BankEditHistory.GROUP,trash ? TRASH : STORAGE);
        if (raw == null) return new ArrayList<>();
        SavedTab[] saved = gson.fromJson(raw,SavedTab[].class);
        if (saved == null) throw new IllegalArgumentException("Invalid saved tab collection; data was retained.");
        List<SavedTab> result = new ArrayList<>(Arrays.asList(saved));
        for (SavedTab tab : result) if (tab == null || tab.id == null || tab.tab == null || tab.tab.name == null
            || tab.tab.itemIds == null || tab.tab.layout == null) throw new IllegalArgumentException("Invalid saved tab; data was retained.");
        return result;
    }

    private void save(boolean trash,List<SavedTab> entries)
    { config.setConfiguration(BankEditHistory.GROUP,trash ? TRASH : STORAGE,gson.toJson(entries)); }

    public void remember(String name, boolean trash)
    {
        String tag = Text.standardize(name); store.capture();
        BankTab tab = store.library.tabs.stream().filter(t -> Text.standardize(t.name).equals(tag)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("This tab no longer exists."));
        SavedTab saved = new SavedTab(); saved.id = UUID.randomUUID().toString(); saved.savedAt = System.currentTimeMillis();
        saved.tab = gson.fromJson(gson.toJson(tab),BankTab.class);
        saved.layout = config.getConfiguration(BankLibraryStore.ENGINE,"layout_" + tag);
        saved.hidden = config.getConfiguration(BankLibraryStore.ENGINE,"hidden_" + tag);
        saved.folder = gson.fromJson(gson.toJson(store.library.folderSettings.get(tab.folder)),BankFolder.class);
        saved.position = store.names().indexOf(tag); saved.rootPosition = store.library.rootOrder.indexOf("tag:" + tag);
        List<SavedTab> entries = entries(trash); entries.add(0,saved);
        if (trash) while (entries.size() > 10) entries.remove(entries.size()-1);
        save(trash,entries);
    }

    public SavedTab find(boolean trash,String id)
    { return entries(trash).stream().filter(t -> t.id.equals(id)).findFirst().orElse(null); }

    public boolean nameUsed(String name)
    {
        String tag = Text.standardize(name);
        if (store.names().stream().anyMatch(n -> Text.standardize(n).equals(tag))) return true;
        for (String key : config.getConfigurationKeys(BankLibraryStore.ENGINE + ".item_"))
        {
            String raw = config.getConfiguration(BankLibraryStore.ENGINE,key.substring(BankLibraryStore.ENGINE.length()+1));
            if (raw != null && Text.fromCSV(raw).stream().anyMatch(n -> Text.standardize(n).equals(tag))) return true;
        }
        return false;
    }

    static String validName(String value)
    {
        String name = value == null ? "" : Text.standardize(value.trim());
        if (name.isEmpty() || name.length() > 80 || name.equals("tagtabs") || name.matches(".*[<>,/:\\r\\n].*"))
            throw new IllegalArgumentException("Choose a tab name of 1-80 characters without commas or angle brackets.");
        return name;
    }

    public void restore(boolean trash,String id,String value,TagManager tags,LayoutManager layouts)
    {
        SavedTab saved = find(trash,id); if (saved == null) throw new IllegalArgumentException("This saved tab is no longer available.");
        String name = validName(value); if (nameUsed(name)) throw new IllegalArgumentException("That tab or tag name is already in use.");
        // Validate snapshot contents before creating any membership.
        if (saved.layout != null) for (String item : saved.layout.split(","))
            if (!item.isEmpty() && Integer.parseInt(item) < -1) throw new IllegalArgumentException("Invalid saved layout.");
        for (int item : saved.tab.itemIds) if (item == 0 || item == Integer.MIN_VALUE) throw new IllegalArgumentException("Invalid saved item.");
        Map<String,String> before = ownData();
        try
        {
            tags.removeTag(name);
            for (int item : saved.tab.itemIds) tags.addTag(item,name,item < 0);
            config.setConfiguration(BankLibraryStore.ENGINE,"icon_" + name,saved.tab.iconItemId);
            if (saved.layout == null) layouts.removeLayout(name);
            else
            {
                config.setConfiguration(BankLibraryStore.ENGINE,"layout_" + name,saved.layout);
                for (int item : saved.tab.layout.values()) if (item > 0) tags.addTag(item,name,false);
            }
            if (saved.hidden == null) config.unsetConfiguration(BankLibraryStore.ENGINE,"hidden_"+name);
            else config.setConfiguration(BankLibraryStore.ENGINE,"hidden_"+name,saved.hidden);
            List<String> names = store.names(); names.add(Math.max(0,Math.min(saved.position,names.size())),name);
            config.setConfiguration(BankLibraryStore.ENGINE,"tagtabs",Text.toCSV(names));
            String folder = saved.tab.folder == null ? "" : saved.tab.folder;
            if (!folder.isEmpty() && !store.library.folders.contains(folder))
            {
                store.library.folders.add(folder);
                store.library.folderSettings.put(folder,saved.folder == null ? new BankFolder() : saved.folder);
            }
            if (!folder.isEmpty()) store.library.folderSettings.get(folder).expanded = true;
            config.setConfiguration(BankLibraryStore.ENGINE,"folder_"+name,folder);
            if(saved.tab.origin!=null) config.setConfiguration(BankLibraryStore.ENGINE,"origin_"+name,saved.tab.origin);
            else config.unsetConfiguration(BankLibraryStore.ENGINE,"origin_"+name);
            store.library.rootOrder.add(Math.max(0,Math.min(saved.rootPosition,store.library.rootOrder.size())),"tag:"+name);
            store.capture();
            if (trash) { List<SavedTab> entries = entries(true); entries.removeIf(t -> t.id.equals(id)); save(true,entries); }
        }
        catch (RuntimeException error)
        {
            Map<String,String> now = ownData(); Set<String> keys = new HashSet<>(before.keySet()); keys.addAll(now.keySet());
            for (String key : keys)
            {
                String group = key.startsWith("@") ? BankEditHistory.GROUP : BankLibraryStore.ENGINE;
                String suffix = key.startsWith("@") ? key.substring(1) : key;
                String old = before.get(key); if (Objects.equals(old,config.getConfiguration(group,suffix))) continue;
                if (old == null) config.unsetConfiguration(group,suffix); else config.setConfiguration(group,suffix,old);
            }
            store.load(); throw error;
        }
    }

    private Map<String,String> ownData()
    {
        Map<String,String> result = new LinkedHashMap<>();
        for (String full : config.getConfigurationKeys(BankLibraryStore.ENGINE+"."))
        {
            String key = full.substring(BankLibraryStore.ENGINE.length()+1);
            if (BankEditHistory.organisationKey(key)) result.put(key,config.getConfiguration(BankLibraryStore.ENGINE,key));
        }
        for (String key : Arrays.asList("libraryV1",TRASH,STORAGE))
        { String value = config.getConfiguration(BankEditHistory.GROUP,key); if (value != null) result.put("@"+key,value); }
        return result;
    }
}
