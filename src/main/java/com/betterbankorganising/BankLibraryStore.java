package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.Layout;
import com.betterbankorganising.tabs.LayoutManager;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/** Own storage; explicit imports leave RuneLite's source settings intact. */
@Singleton
public final class BankLibraryStore
{
    static final String ENGINE = BetterBankOrganisingPlugin.CONFIG_GROUP;
    private final ConfigManager config;
    private final Gson gson;
    BankLibrary library;

    @Inject
    BankLibraryStore(ConfigManager config, Gson gson)
    {
        this.config = config;
        this.gson = gson;
        load();
    }

    synchronized void load()
    {
        String saved = config.getConfiguration("betterbankorganising", "libraryV1");
        library = saved == null ? new BankLibrary() : gson.fromJson(saved, BankLibrary.class);
        if (library == null || library.version != 1 || library.folders == null || library.tabs == null)
            throw new IllegalArgumentException("Unsupported library; saved data was retained.");
        normalizeFolders();
    }

    /** Reset only our selected-profile data and the current account's own potion state. */
    synchronized void reset()
    {
        for (String group : Arrays.asList(ENGINE, "betterbankorganising"))
        {
            for (String full : new ArrayList<>(config.getConfigurationKeys(group + ".")))
                config.unsetConfiguration(group, full.substring(group.length() + 1));
            String account = config.getRSProfileKey();
            if (account != null) for (String key : config.getRSProfileConfigurationKeys(group, account, ""))
                config.unsetConfiguration(group, account, key);
        }
        library = new BankLibrary();
    }

    /** The active tab list is authoritative; detached tags/layouts never create tabs. */
    synchronized BankTabImport.Data currentRuneLiteData()
    {
        BankTabImport.Data data = RuneLiteTabImport.read(config, Collections.emptySet()).data;
        return data.tabs.isEmpty() ? null : data;
    }

    synchronized RuneLiteTabImport.Result prepareRuneLiteImport()
    {
        Set<String> existing = new HashSet<>();
        for (String name : names()) existing.add(Text.standardize(name));
        for (BankTab tab : library.tabs) existing.add(Text.standardize(tab.name));
        return RuneLiteTabImport.read(config, existing);
    }
    synchronized void applyMissingTabs(TagManager tags, LayoutManager layouts)
    {
        List<String> names = names();
        for (BankTab tab : library.tabs)
        {
            String name = Text.standardize(tab.name);
            if (names.contains(name)) continue;
            names.add(name);
            config.setConfiguration(ENGINE, "icon_" + name, tab.iconItemId);
            for (int id : tab.itemIds) tags.addTag(id, name, id < 0);
            if (!tab.layout.isEmpty())
            {
                Layout layout = new Layout(name);
                tab.layout.forEach((slot, id) -> layout.setItemAtPos(id, slot));
                layouts.saveLayout(layout);
                // Layout-only items must also pass the tag filter.
                for (int id : tab.layout.values()) tags.addTag(id, name, false);
            }
        }
        config.setConfiguration(ENGINE, "tagtabs", Text.toCSV(names));
        save();
    }

    List<String> names()
    {
        String value = config.getConfiguration(ENGINE, "tagtabs");
        return new ArrayList<>(Text.fromCSV(value == null ? "" : value));
    }

    /** Only genuinely new tabs reach this path; stale settings for deleted destination tabs are not reused. */
    synchronized void importRuneLiteTabs(BankTabImport.Data imported, TagManager tags, LayoutManager layouts)
    {
        if (!imported.tabs.equals(imported.tags.keySet())) throw new IllegalArgumentException("Unexpected RuneLite import data.");
        Set<String> existing = new HashSet<>();
        for (String name : names()) existing.add(Text.standardize(name));
        for (BankTab tab : library.tabs) existing.add(Text.standardize(tab.name));
        if (!Collections.disjoint(existing, imported.tabs)) throw new IllegalStateException("A tab was added while importing.");
        if (!imported.tabs.isEmpty() || !imported.folders.isEmpty()) importData(imported, tags, layouts);
    }

    private void importData(BankTabImport.Data imported, TagManager tags, LayoutManager layouts)
    {
        Map<String, String> before = new LinkedHashMap<>();
        for (String key : config.getConfigurationKeys(ENGINE + "."))
        {
            String suffix = key.substring(ENGINE.length() + 1);
            before.put(suffix, config.getConfiguration(ENGINE, suffix));
        }
        String savedLibrary = config.getConfiguration("betterbankorganising", "libraryV1");
        boolean inventoryImport=!imported.folders.isEmpty() || imported.tags.values().stream().anyMatch(entry -> entry.tab.origin!=null);
        try
        {
            for (Map.Entry<String,BankFolder> folder : imported.folders.entrySet())
                if (!library.folders.contains(folder.getKey()))
                { library.folders.add(folder.getKey()); library.folderSettings.put(folder.getKey(),folder.getValue()); }
            List<String> names = names();
            for (String name : imported.tabs) if (!names.contains(name)) names.add(name);
            for (Map.Entry<String, BankTabImport.Entry> pair : imported.tags.entrySet())
            {
                String name = pair.getKey();
                BankTabImport.Entry entry = pair.getValue();
                for (String prefix : Arrays.asList("icon_", "layout_", "hidden_", "folder_", "origin_"))
                {
                    if (config.getConfiguration(ENGINE, prefix + name) != null) config.unsetConfiguration(ENGINE, prefix + name);
                }
                tags.removeTag(name);
                for (int id : entry.tab.itemIds) tags.addTag(id, name, id < 0);
                boolean importLayout = entry.layout;
                if (importLayout)
                {
                    Layout layout = new Layout(name);
                    entry.tab.layout.forEach((slot, id) -> layout.setItemAtPos(id, slot));
                    layouts.saveLayout(layout);
                    for (int id : entry.tab.layout.values()) tags.addTag(id, name, false);
                }
                if (entry.icon)
                    config.setConfiguration(ENGINE, "icon_" + name, entry.tab.iconItemId);
                if(inventoryImport) config.setConfiguration(ENGINE,"folder_"+name,entry.tab.folder);
                if (entry.tab.origin!=null) config.setConfiguration(ENGINE,"origin_"+name,entry.tab.origin);
            }
            config.setConfiguration(ENGINE, "tagtabs", Text.toCSV(names));
            if(inventoryImport) capture();
            selectFolder("");
        }
        catch (RuntimeException ex)
        {
            Set<String> restore = new LinkedHashSet<>(before.keySet());
            for (String key : config.getConfigurationKeys(ENGINE + ".")) restore.add(key.substring(ENGINE.length() + 1));
            for (String key : restore)
            {
                String previous = before.get(key);
                if (Objects.equals(previous, config.getConfiguration(ENGINE, key))) continue;
                if (previous == null) config.unsetConfiguration(ENGINE, key);
                else config.setConfiguration(ENGINE, key, previous);
            }
            if (!Objects.equals(savedLibrary, config.getConfiguration("betterbankorganising", "libraryV1")))
            {
                if (savedLibrary == null) config.unsetConfiguration("betterbankorganising", "libraryV1");
                else config.setConfiguration("betterbankorganising", "libraryV1", savedLibrary);
            }
            load();
            throw ex;
        }
    }

    /** Refresh membership/layout before export so in-bank editing is included. */
    synchronized void capture()
    {
        List<String> names = names();
        library.tabs.removeIf(tab -> !names.contains(Text.standardize(tab.name)));
        for (String name : names)
        {
            BankTab tab = library.tabs.stream().filter(t -> Text.standardize(t.name).equals(name)).findFirst().orElse(null);
            if (tab == null)
            {
                tab = new BankTab(); tab.name = name;
                String folder = config.getConfiguration(ENGINE, "folder_" + name);
                tab.folder = folder == null ? "" : folder;
                library.tabs.add(tab);
            }
            String icon = config.getConfiguration(ENGINE, "icon_" + name);
            String folder = config.getConfiguration(ENGINE, "folder_" + name);
            if (folder != null)
            {
                tab.folder = folder;
                if (!folder.isEmpty() && !library.folders.contains(folder)) library.folders.add(folder);
            }
            tab.iconItemId = icon == null ? net.runelite.api.gameval.ItemID.SPADE : Integer.parseInt(icon);
            tab.origin = config.getConfiguration(ENGINE,"origin_"+name);
            tab.itemIds.clear();
            for (String key : config.getConfigurationKeys(ENGINE + ".item_"))
            {
                String ids = config.getConfiguration(ENGINE, key.substring(ENGINE.length() + 1));
                if (ids != null && Text.fromCSV(ids).contains(name))
                    tab.itemIds.add(Integer.parseInt(key.substring((ENGINE + ".item_").length())));
            }
            tab.layout.clear();
            String layout = config.getConfiguration(ENGINE, "layout_" + name);
            if (layout != null && !layout.isEmpty())
            {
                String[] items = layout.split(",");
                for (int i = 0; i < items.length; i++)
                {
                    int id = Integer.parseInt(items[i]);
                    if (id > 0) tab.layout.put(i, id);
                }
            }
            tab.originalExport = TagCodec.legacyExport(tab);
        }
        save();
    }

    synchronized void save()
    {
        normalizeFolders();
        for (BankTab tab : library.tabs)
            config.setConfiguration(ENGINE, "folder_" + Text.standardize(tab.name), tab.folder);
        library.rootOrder = orderedRootKeys(names());
        config.setConfiguration("betterbankorganising", "libraryV1", gson.toJson(library));
    }

    private void normalizeFolders()
    {
        if (library.folderSettings == null) library.folderSettings = new LinkedHashMap<>();
        if (library.rootOrder == null) library.rootOrder = new ArrayList<>();
        for (String name : library.folders)
            if (library.folderSettings.get(name) == null) library.folderSettings.put(name, new BankFolder());
    }

    static String validFolderName(String name)
    {
        if (name == null) throw new IllegalArgumentException("Enter a folder name.");
        String result = name.trim();
        if (result.isEmpty() || result.length() > 40 || result.matches(".*[<>\\r\\n].*"))
            throw new IllegalArgumentException("Use a folder name of 1-40 characters, without angle brackets.");
        return result;
    }

    synchronized void createFolder(String name)
    {
        name = validFolderName(name);
        for (String existing : library.folders)
            if (existing.equalsIgnoreCase(name)) throw new IllegalArgumentException("This folder already exists.");
        library.folders.add(name);
        library.folderSettings.put(name, new BankFolder());
        save();
    }

    synchronized List<String> folderNames()
    {
        return new ArrayList<>(library.folders);
    }

    synchronized void renameFolder(String oldName, String newName)
    {
        if (!library.folders.contains(oldName)) throw new IllegalArgumentException("This folder no longer exists.");
        String renamed = validFolderName(newName);
        for (String existing : library.folders)
            if (!existing.equals(oldName) && existing.equalsIgnoreCase(renamed))
                throw new IllegalArgumentException("This folder already exists.");
        BankFolder settings = library.folderSettings.remove(oldName);
        library.folders.set(library.folders.indexOf(oldName), renamed);
        library.folderSettings.put(renamed, settings == null ? new BankFolder() : settings);
        java.util.Collections.replaceAll(library.rootOrder, "folder:" + oldName, "folder:" + renamed);
        for (String tag : names())
            if (oldName.equals(folderOf(tag))) config.setConfiguration(ENGINE, "folder_" + tag, renamed);
        for (BankTab tab : library.tabs) if (tab.folder.equals(oldName)) tab.folder = renamed;
        save();
    }

    synchronized void setFolderExpanded(String name, boolean expanded)
    {
        BankFolder folder = folderSettings(name);
        folder.expanded = expanded;
        save();
    }

    synchronized void removeFolder(String name)
    {
        if (!library.folders.contains(name)) throw new IllegalArgumentException("This folder no longer exists.");
        List<String> tabs = names();
        List<String> order = orderedRootKeys(tabs);
        int position = order.indexOf("folder:" + name);
        order.remove("folder:" + name);
        if (position < 0) position = order.size();
        for (String tag : tabs)
            if (name.equals(folderOf(tag))) order.add(position++, "tag:" + tag);
        for (String key : config.getConfigurationKeys(ENGINE + ".folder_"))
        {
            String suffix = key.substring(ENGINE.length() + 1);
            if (name.equals(config.getConfiguration(ENGINE, suffix))) config.setConfiguration(ENGINE, suffix, "");
        }
        for (BankTab tab : library.tabs) if (name.equals(tab.folder)) tab.folder = "";
        library.folders.remove(name);
        library.folderSettings.remove(name);
        library.rootOrder = order;
        if (name.equals(config.getConfiguration(ENGINE, "selectedFolder"))) selectFolder("");
        save();
    }

    synchronized BankFolder folderSettings(String name)
    {
        if (!library.folders.contains(name)) throw new IllegalArgumentException("This folder no longer exists.");
        return library.folderSettings.computeIfAbsent(name, key -> new BankFolder());
    }

    synchronized void setFolderIcon(String name, int itemId)
    {
        if (itemId != -1 && itemId <= 0) throw new IllegalArgumentException("Select a valid icon.");
        folderSettings(name).iconItemId = itemId;
        save();
    }

    String folderOf(String tag)
    {
        String value = config.getConfiguration(ENGINE, "folder_" + Text.standardize(tag));
        return value == null ? "" : value;
    }

    synchronized void moveToFolder(String tag, String folder)
    {
        String name = Text.standardize(tag);
        if (!names().contains(name)) throw new IllegalArgumentException("This tab no longer exists.");
        if (!folder.isEmpty() && !library.folders.contains(folder)) throw new IllegalArgumentException("This folder no longer exists.");
        config.setConfiguration(ENGINE, "folder_" + name, folder);
        for (BankTab tab : library.tabs) if (Text.standardize(tab.name).equals(name)) tab.folder = folder;
        if (!folder.isEmpty()) folderSettings(folder).expanded = true;
        save();
    }

    public synchronized List<com.betterbankorganising.tabs.TagTab> bankRows(List<com.betterbankorganising.tabs.TagTab> tabs)
    {
        List<com.betterbankorganising.tabs.TagTab> result = new ArrayList<>();
        for (com.betterbankorganising.tabs.TagTabOverview.Section section : overviewSections(tabs))
        {
            if (section.folder == null) { result.addAll(section.tabs); continue; }
            BankFolder settings = library.folderSettings.getOrDefault(section.folder, new BankFolder());
            result.add(new com.betterbankorganising.tabs.FolderTab(section.folder, settings.iconItemId, settings.expanded));
            if (settings.expanded) result.addAll(section.tabs);
        }
        return result;
    }

    public synchronized List<com.betterbankorganising.tabs.TagTabOverview.Section> overviewSections(List<com.betterbankorganising.tabs.TagTab> tabs)
    {
        Map<String, List<com.betterbankorganising.tabs.TagTab>> groups = new LinkedHashMap<>();
        for (String folder : new ArrayList<>(library.folders)) groups.put(folder, new ArrayList<>());
        Map<String, com.betterbankorganising.tabs.TagTab> unfiled = new LinkedHashMap<>();
        for (com.betterbankorganising.tabs.TagTab tab : tabs)
        {
            String folder = folderOf(tab.getTag());
            if (folder.isEmpty()) unfiled.put("tag:" + tab.getTag(), tab);
            else groups.computeIfAbsent(folder, key -> new ArrayList<>()).add(tab);
        }
        List<com.betterbankorganising.tabs.TagTabOverview.Section> result = new ArrayList<>();
        List<String> nativeNames = new ArrayList<>();
        for (com.betterbankorganising.tabs.TagTab tab : tabs) nativeNames.add(tab.getTag());
        for (String key : orderedRootKeys(nativeNames))
        {
            if (key.startsWith("tag:")) { result.add(new com.betterbankorganising.tabs.TagTabOverview.Section(null, Collections.singletonList(unfiled.get(key)))); continue; }
            String name = key.substring("folder:".length());
            result.add(new com.betterbankorganising.tabs.TagTabOverview.Section(name, groups.getOrDefault(name, Collections.emptyList())));
        }
        return result;
    }

    private List<String> orderedRootKeys(List<String> nativeNames)
    {
        Set<String> available = new LinkedHashSet<>();
        Set<String> folderNames = new LinkedHashSet<>(library.folders);
        for (String tag : nativeNames)
        {
            String folder = folderOf(tag);
            if (folder.isEmpty()) available.add("tag:" + tag);
            else folderNames.add(folder);
        }
        for (String folder : folderNames) available.add("folder:" + folder);
        List<String> result = new ArrayList<>();
        if (library.rootOrder != null) for (String key : library.rootOrder)
            if (available.remove(key)) result.add(key);
        result.addAll(available);
        return result;
    }

    private String rootKeyForDrag(String target, boolean source)
    {
        if (target == null) return null;
        String prefix = com.betterbankorganising.tabs.FolderTab.TARGET_PREFIX;
        if (target.startsWith(prefix))
        {
            String folder = target.substring(prefix.length());
            return library.folders.contains(folder) ? "folder:" + folder : null;
        }
        String tag = Text.standardize(target);
        if (!names().contains(tag)) return null;
        String folder = folderOf(tag);
        if (!folder.isEmpty()) return source ? null : "folder:" + folder;
        return "tag:" + tag;
    }

    synchronized boolean canReorderRoot(String source, String destination)
    { return rootKeyForDrag(source, true) != null && rootKeyForDrag(destination, false) != null; }

    synchronized boolean reorderRoot(String source, String destination, boolean insert)
    {
        String from = rootKeyForDrag(source, true), to = rootKeyForDrag(destination, false);
        if (from == null || to == null) return false;
        if (from.equals(to)) return true;
        List<String> order = orderedRootKeys(names());
        int fromIndex = order.indexOf(from), toIndex = order.indexOf(to);
        if (fromIndex < 0 || toIndex < 0) return false;
        if (insert) { order.remove(fromIndex); order.add(toIndex, from); }
        else Collections.swap(order, fromIndex, toIndex);
        library.rootOrder = order;
        library.folders.sort(Comparator.comparingInt(name -> order.indexOf("folder:" + name)));
        save();
        return true;
    }

    public boolean visible(String tag)
    {
        String folder = config.getConfiguration(ENGINE, "selectedFolder");
        return folder == null || folder.isEmpty() || library.tabs.stream()
            .anyMatch(t -> Text.standardize(t.name).equals(tag) && t.folder.equals(folder));
    }

    public void selectFolder(String folder) { config.setConfiguration(ENGINE, "selectedFolder", folder); }
}
