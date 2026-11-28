package com.betterbankorganising;

import java.util.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/** Reads only listed tabs from the selected RuneLite profile, without copying plugin settings. */
final class RuneLiteTabImport
{
    static final class Result
    {
        final BankTabImport.Data data = new BankTabImport.Data();
        int activeTabs, existingTabs;
    }

    static Result read(ConfigManager config, Set<String> existing)
    {
        Result result = new Result();
        String listed = config.getConfiguration("banktags", "tagtabs");
        if (listed == null || listed.isBlank()) return result;
        bounded(listed);
        Set<String> names = new LinkedHashSet<>();
        for (String raw : Text.fromCSV(listed))
        {
            if (raw.isBlank()) continue;
            String name = Text.standardize(raw);
            if (raw.length() > 256 || raw.chars().anyMatch(c -> "<>,:/\r\n".indexOf(c) >= 0)
                || name.isEmpty() || name.equals("tagtabs"))
                throw new IllegalArgumentException("Invalid active RuneLite tab name.");
            names.add(name);
        }
        result.activeTabs = names.size();
        for (String name : names)
        {
            if (existing.contains(name)) { result.existingTabs++; continue; }
            BankTabImport.Entry entry = result.data.tag(name);
            result.data.tabs.add(name);
            String icon = config.getConfiguration("banktags", "icon_" + name);
            if (icon != null)
            {
                bounded(icon);
                entry.tab.iconItemId = positive(icon); entry.icon = true;
            }
            String core = config.getConfiguration("banktags", "layout_" + name);
            if (core != null) coreLayout(entry, core);
            else
            {
                String legacy = config.getConfiguration("banktaglayouts", "layout_" + name);
                if (legacy != null) legacyLayout(entry, legacy);
            }
        }
        if (result.data.tabs.isEmpty()) return result;
        // Membership is keyed by item, so this is the only prefix we need to enumerate.
        for (String key : config.getConfigurationKeys("banktags.item_"))
        {
            if (!key.startsWith("banktags.item_")) continue;
            String value = config.getConfiguration("banktags", key.substring("banktags.".length()));
            if (value == null || value.isBlank()) continue;
            bounded(value);
            Set<String> members = new LinkedHashSet<>();
            for (String raw : Text.fromCSV(value))
            {
                String name = Text.standardize(raw);
                if (result.data.tabs.contains(name)) members.add(name);
            }
            if (members.isEmpty()) continue;
            int id = Integer.parseInt(key.substring("banktags.item_".length()));
            if (id == 0 || id == Integer.MIN_VALUE) throw new IllegalArgumentException("Invalid RuneLite item membership.");
            for (String name : members) result.data.tags.get(name).tab.itemIds.add(id);
        }
        return result;
    }

    private static void coreLayout(BankTabImport.Entry entry, String value)
    {
        bounded(value);
        if (value.equals("DISABLED")) return;
        String[] items = value.isEmpty() ? new String[0] : value.split(",", -1);
        if (items.length > 10_001) throw new IllegalArgumentException("RuneLite layout is too large.");
        for (int slot = 0; slot < items.length; slot++)
        {
            int id = Integer.parseInt(items[slot]);
            if (id == 0 || id < -1) throw new IllegalArgumentException("Invalid RuneLite layout item.");
            if (id > 0) entry.tab.layout.put(slot, id);
        }
        entry.layout = true;
    }

    private static void legacyLayout(BankTabImport.Entry entry, String value)
    {
        bounded(value);
        if (value.equals("DISABLED")) return;
        if (!value.isEmpty()) for (String pair : value.split(",", -1))
        {
            String[] parts = pair.split(":", -1);
            if (parts.length != 2) throw new IllegalArgumentException("Invalid RuneLite legacy layout.");
            int id = positive(parts[0]), slot = Integer.parseInt(parts[1]);
            if (slot < 0 || slot > 10_000 || entry.tab.layout.putIfAbsent(slot, id) != null)
                throw new IllegalArgumentException("Invalid RuneLite legacy layout slot.");
        }
        entry.layout = true;
    }

    private static int positive(String value)
    {
        int id = Integer.parseInt(value);
        if (id <= 0) throw new IllegalArgumentException("Invalid RuneLite item ID.");
        return id;
    }

    private static void bounded(String value)
    {
        if (value.length() > 1_048_576) throw new IllegalArgumentException("RuneLite tab data is too large.");
    }
}
