package com.betterbankorganising;

import com.google.gson.Gson;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.events.BeforeRender;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;

/** Session undo/redo of our organisation data only; never native bank state or settings. */
@Singleton
public class BankEditHistory
{
    static final String GROUP = "betterbankorganising";
    private final ConfigManager config;
    private final Gson gson;
    private final Deque<Map<String,String>> past = new ArrayDeque<>(), future = new ArrayDeque<>();
    private Map<String,String> current;
    private String scope;
    private boolean active, dirty, applying;

    @Inject public BankEditHistory(ConfigManager config, Gson gson) { this.config = config; this.gson = gson; }

    static boolean organisationKey(String key)
    {
        return key.equals("tagtabs") || key.startsWith("item_") || key.startsWith("layout_")
            || key.startsWith("icon_") || key.startsWith("folder_") || key.startsWith("hidden_") || key.startsWith("origin_");
    }

    private String scope()
    { var profile = config.getProfile(); return (profile == null ? "none" : Long.toString(profile.getId())) + ":" + config.getRSProfileKey(); }

    public synchronized void start() { active = true; scope = scope(); past.clear(); future.clear(); current = snapshot(); dirty = false; }
    public synchronized void stop() { active = dirty = false; past.clear(); future.clear(); current = null; }

    private boolean valid()
    {
        if (!active) return false;
        if (!Objects.equals(scope, scope())) { start(); return false; }
        return true;
    }

    @Subscribe public synchronized void onConfigChanged(ConfigChanged event)
    {
        if (!active || applying) return;
        if (BankLibraryStore.ENGINE.equals(event.getGroup()) && organisationKey(event.getKey())
            || GROUP.equals(event.getGroup()) && Arrays.asList("libraryV1", BankRecovery.TRASH, BankRecovery.STORAGE).contains(event.getKey())) dirty = true;
    }

    @Subscribe(priority = -90) public void onBeforeRender(BeforeRender event) { checkpoint(); }

    public synchronized void checkpoint()
    {
        if (!valid() || !dirty) return;
        Map<String,String> next = snapshot(); dirty = false;
        if (next.equals(current)) return;
        past.addLast(current); while (past.size() > 50) past.removeFirst();
        current = next; future.clear();
    }

    public synchronized boolean canUndo() { return valid() && (!past.isEmpty() || dirty && !snapshot().equals(current)); }
    public synchronized boolean canRedo() { return valid() && !dirty && !future.isEmpty(); }

    public synchronized boolean undo()
    {
        checkpoint(); if (!valid() || past.isEmpty()) return false;
        Map<String,String> target = past.peekLast(); apply(target);
        past.removeLast(); future.addLast(current); current = target; dirty = false; return true;
    }

    public synchronized boolean redo()
    {
        checkpoint(); if (!valid() || future.isEmpty()) return false;
        Map<String,String> target = future.peekLast(); apply(target);
        future.removeLast(); past.addLast(current); current = target; dirty = false; return true;
    }

    private Map<String,String> snapshot()
    {
        Map<String,String> result = new TreeMap<>();
        for (String full : config.getConfigurationKeys(BankLibraryStore.ENGINE + "."))
        {
            String key = full.substring(BankLibraryStore.ENGINE.length() + 1);
            if (organisationKey(key)) { String value = config.getConfiguration(BankLibraryStore.ENGINE,key); if (value != null) result.put(key,value); }
        }
        String raw = config.getConfiguration(GROUP,"libraryV1");
        BankLibrary library = raw == null ? new BankLibrary() : gson.fromJson(raw,BankLibrary.class);
        BankLibrary folders = new BankLibrary();
        if (library != null)
        {
            folders.folders = library.folders == null ? new ArrayList<>() : library.folders;
            folders.rootOrder = library.rootOrder == null ? new ArrayList<>() : library.rootOrder;
            if (library.folderSettings != null) library.folderSettings.forEach((name, value) -> {
                BankFolder folder = new BankFolder(); folder.iconItemId = value == null ? -1 : value.iconItemId;
                folders.folderSettings.put(name,folder);
            });
        }
        result.put("@library",gson.toJson(folders));
        for (String key : Arrays.asList(BankRecovery.TRASH,BankRecovery.STORAGE))
        { String value = config.getConfiguration(GROUP,key); if (value != null) result.put("@" + key,value); }
        return result;
    }

    private void apply(Map<String,String> state)
    {
        Map<String,String> before = snapshot();
        String rawLibrary = config.getConfiguration(GROUP,"libraryV1");
        applying = true;
        try { write(state); }
        catch (RuntimeException error)
        {
            write(before);
            if (rawLibrary == null) config.unsetConfiguration(GROUP,"libraryV1");
            else config.setConfiguration(GROUP,"libraryV1",rawLibrary);
            throw error;
        }
        finally { applying = false; }
    }

    private void write(Map<String,String> state)
    {
        Set<String> keys = new HashSet<>(state.keySet()); keys.addAll(snapshot().keySet());
        for (String key : keys)
        {
            String group = key.startsWith("@") ? GROUP : BankLibraryStore.ENGINE;
            String suffix = key.equals("@library") ? "libraryV1" : key.startsWith("@") ? key.substring(1) : key;
            String value = state.get(key);
            if (Objects.equals(value,config.getConfiguration(group,suffix))) continue;
            if (value == null) config.unsetConfiguration(group,suffix); else config.setConfiguration(group,suffix,value);
        }
    }
}
