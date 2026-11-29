package com.betterbankorganising;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;

/** Explicit, read-only replacement families. Never changes saved item tags or layout IDs. */
@Singleton
public final class ItemReplacementRules
{
    private static final Map<Integer, List<Integer>> COSMETICS = new HashMap<>();
    private static final Map<Integer, List<Integer>> ARMOUR = new HashMap<>();
    private static final Map<Integer, List<Integer>> UPGRADES = new HashMap<>();
    private static final Map<Integer, List<Integer>> VARIANTS = new HashMap<>();
    private static final Set<Integer> BROKEN = new LinkedHashSet<>();

    static
    {
        InputStream resource = ItemReplacementRules.class.getResourceAsStream("item-replacements.csv");
        if (resource == null) throw new IllegalStateException("Missing item replacement rules");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] fields = line.split(",");
                Map<Integer, List<Integer>> category;
                if ("cosmetic".equals(fields[0])) category = COSMETICS;
                else if ("armour".equals(fields[0])) category = ARMOUR;
                else if ("upgrade".equals(fields[0])) category = UPGRADES;
                else if ("variant".equals(fields[0])) category = VARIANTS;
                else throw new IllegalStateException("Unknown replacement category");
                List<Integer> family = new ArrayList<>();
                for (int i = 1; i < fields.length; i++)
                {
                    int id = Integer.parseInt(fields[i]);
                    if (id <= 0 || family.contains(id)) throw new IllegalStateException("Invalid replacement item");
                    family.add(id);
                }
                if (family.size() < 2) throw new IllegalStateException("Incomplete replacement family");
                family = Collections.unmodifiableList(family);
                for (int id : family)
                    if (category.put(id, family) != null) throw new IllegalStateException("Duplicate replacement item " + id);
                if (category == ARMOUR) BROKEN.add(family.get(family.size() - 1));
            }
        }
        catch (IOException | NumberFormatException error) { throw new IllegalStateException("Invalid replacement rules", error); }
    }

    private final BankTagsConfig settings;

    @Inject public ItemReplacementRules(BankTagsConfig settings) { this.settings = settings; }

    public boolean managed(int id) { return COSMETICS.containsKey(id) || ARMOUR.containsKey(id) || UPGRADES.containsKey(id) || VARIANTS.containsKey(id); }

    public boolean enabled(int id)
    {
        return settings.cosmeticReplacements() && COSMETICS.containsKey(id)
            || settings.barrowsAndMoons() && ARMOUR.containsKey(id)
            || settings.upgradePath() && UPGRADES.containsKey(id)
            || settings.iDoHaveIt() && VARIANTS.containsKey(id);
    }

    public boolean preferUsable(int id) { return settings.barrowsAndMoons() && BROKEN.contains(id); }

    public List<Integer> candidates(int requested)
    {
        LinkedHashSet<Integer> result = new LinkedHashSet<>();
        List<Integer> states = new ArrayList<>();
        boolean upgrade = settings.upgradePath() && UPGRADES.containsKey(requested);
        if (!preferUsable(requested)) states.add(requested);
        if (settings.barrowsAndMoons()) states.addAll(ARMOUR.getOrDefault(requested, Collections.emptyList()));
        if (settings.iDoHaveIt()) states.addAll(VARIANTS.getOrDefault(requested, Collections.emptyList()));
        if (upgrade)
        {
            List<Integer> path = UPGRADES.getOrDefault(requested, Collections.emptyList());
            int at = path.indexOf(requested);
            // Try the next upgrades first, then walk back to earlier owned equipment.
            for (int i = at + 1; i < path.size(); i++) states.add(path.get(i));
            for (int i = at - 1; i >= 0; i--) states.add(path.get(i));
        }
        if (states.isEmpty()) states.add(requested);
        for (int state : states)
        {
            result.add(state);
            if (!upgrade && settings.cosmeticReplacements()) result.addAll(COSMETICS.getOrDefault(state, Collections.emptyList()));
        }
        // Explicit upgrade order outranks a cosmetic peer from an earlier path step.
        if (upgrade && settings.cosmeticReplacements())
            for (int state : states) result.addAll(COSMETICS.getOrDefault(state, Collections.emptyList()));
        return new ArrayList<>(result);
    }

    public int firstOwned(int requested, java.util.function.IntUnaryOperator count)
    {
        for (int candidate : candidates(requested)) if (count.applyAsInt(candidate) > 0) return candidate;
        return requested;
    }
}
