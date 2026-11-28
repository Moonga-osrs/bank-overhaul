package com.betterbankorganising.tabs;

import java.util.Map;
import java.util.TreeMap;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.client.config.ConfigManager;

/** Account-scoped virtual bank selections, keyed by stable potion enum identity. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
class PotionBankSettings
{
    static final String KEY = "bankPotions";
    private static final String GROUP = "betterbankorganising-engine";
    private final ConfigManager config;
    private final PotionDislikes scopes;
    private int reveal = -1;
    private PotionDislikes.Scope revealScope;

    Map<Integer, Integer> read()
    {
        Map<Integer, Integer> result = new TreeMap<>();
        if (config.getRSProfileKey() == null) return result;
        String raw = config.getRSProfileConfiguration(GROUP, KEY);
        if (raw != null) for (String part : raw.split(","))
        {
            try
            {
                String[] pair = part.split(":");
                int id = Integer.parseInt(pair[0]), tab = pair.length == 2 ? Integer.parseInt(pair[1]) : 0;
                if (id > 0 && tab >= 0 && tab <= 9) result.put(id, tab);
            }
            catch (NumberFormatException ignored) { /* Keep valid selections. */ }
        }
        return result;
    }

    PotionDislikes.Scope scope() { return scopes.scope(); }
    boolean isCurrent(PotionDislikes.Scope expected) { return matches(expected, scope()); }

    int pendingReveal()
    {
        if (!matches(revealScope, scope())) return -1;
        return reveal;
    }

    void revealed(int potion) { if (reveal == potion) reveal = -1; }

    private boolean matches(PotionDislikes.Scope a, PotionDislikes.Scope b)
    { return a != null && b != null && a.profile == b.profile && a.account != null && Objects.equals(a.account, b.account); }

    boolean select(int potion, boolean selected, PotionDislikes.Scope expected)
    {
        PotionDislikes.Scope current = scope();
        if (potion <= 0 || !matches(expected, current)) return false;
        Map<Integer, Integer> values = read();
        if (selected) values.putIfAbsent(potion, 0);
        else values.remove(potion);
        config.setRSProfileConfiguration(GROUP, KEY, values.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(",")));
        if (selected) { reveal = potion; revealScope = current; }
        else revealed(potion);
        return true;
    }

    Map<String, String> placements()
    { return placements(0); }

    Map<String, String> placements(int tab)
    {
        if (config.getRSProfileKey() == null) return new TreeMap<>();
        return PotionPlacement.parse(config.getRSProfileConfiguration(GROUP, placementKey(tab)));
    }

    private String placementKey(int tab) { return tab == 0 ? "potionPlacement" : "potionPlacementTab" + tab; }

    boolean assign(int potion, int tab, PotionDislikes.Scope expected)
    {
        if (potion <= 0 || tab < 0 || tab > 9 || !isCurrent(expected)) return false;
        Map<Integer, Integer> values = read();
        int oldTab = values.getOrDefault(potion, 0);
        if (oldTab != tab)
        {
            for (int section : new int[]{oldTab, tab})
                config.setRSProfileConfiguration(GROUP, placementKey(section), PotionPlacement.encode(PotionPlacement.without(placements(section), "p" + potion)));
        }
        values.put(potion, tab);
        config.setRSProfileConfiguration(GROUP, KEY, values.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(",")));
        return true;
    }

    void reconcileTabs(Map<Integer, java.util.Set<Integer>> now, PotionDislikes.Scope expected)
    {
        if (!isCurrent(expected)) return;
        Map<Integer, java.util.Set<Integer>> previous = PotionTabIdentity.parse(config.getRSProfileConfiguration(GROUP, "potionTabAnchors"));
        if (!previous.isEmpty())
        {
            Map<Integer, Integer> followed = PotionTabIdentity.follow(previous, now);
            boolean changed = followed.entrySet().stream().anyMatch(e -> !e.getKey().equals(e.getValue()));
            if (changed)
            {
                Map<Integer, Integer> selections = read();
                Map<Integer, Integer> oldSelections = new TreeMap<>(selections);
                Map<Integer, Map<String, String>> orders = new TreeMap<>();
                for (int tab = 0; tab <= 9; tab++) orders.put(tab, placements(tab));
                selections.replaceAll((potion, tab) -> followed.getOrDefault(tab, now.containsKey(tab) ? tab : 0));
                for (Map.Entry<Integer, Integer> selection : selections.entrySet())
                    if (selection.getValue() == 0 && oldSelections.get(selection.getKey()) > 0)
                        orders.put(0, PotionPlacement.without(orders.get(0), "p" + selection.getKey()));
                Map<Integer, Map<String, String>> moved = new TreeMap<>(); moved.put(0, orders.get(0));
                followed.forEach((from, to) -> { if (from > 0 && to > 0) moved.put(to, orders.get(from)); });
                for (int tab = 1; tab <= 9; tab++)
                    config.setRSProfileConfiguration(GROUP, placementKey(tab), PotionPlacement.encode(moved.getOrDefault(tab, java.util.Collections.emptyMap())));
                config.setRSProfileConfiguration(GROUP, placementKey(0), PotionPlacement.encode(orders.get(0)));
                config.setRSProfileConfiguration(GROUP, KEY, selections.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(",")));
            }
        }
        config.setRSProfileConfiguration(GROUP, "potionTabAnchors", PotionTabIdentity.encode(now));
    }

    boolean move(String from, String to, java.util.List<String> order, boolean insert, PotionDislikes.Scope expected)
    { return move(from, to, order, insert, 0, expected); }

    boolean move(String from, String to, java.util.List<String> order, boolean insert, int tab, PotionDislikes.Scope expected)
    {
        if (tab < 0 || tab > 9 || !isCurrent(expected)) return false;
        Map<String, String> result = PotionPlacement.move(placements(tab), from, to, order, insert);
        config.setRSProfileConfiguration(GROUP, placementKey(tab), PotionPlacement.encode(result));
        return true;
    }

    boolean insertAt(String from, String to, java.util.List<String> order, int tab, PotionDislikes.Scope expected)
    {
        if (tab < 0 || tab > 9 || !isCurrent(expected)) return false;
        config.setRSProfileConfiguration(GROUP, placementKey(tab), PotionPlacement.encode(PotionPlacement.insertAt(placements(tab), from, to, order)));
        return true;
    }

    boolean insertBefore(String from, String to, java.util.List<String> order, int tab, PotionDislikes.Scope expected)
    {
        if (tab < 0 || tab > 9 || !isCurrent(expected)) return false;
        config.setRSProfileConfiguration(GROUP, placementKey(tab), PotionPlacement.encode(PotionPlacement.insertBefore(placements(tab), from, to, order)));
        return true;
    }
}
