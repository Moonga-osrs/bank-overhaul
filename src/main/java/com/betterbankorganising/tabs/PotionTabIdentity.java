package com.betterbankorganising.tabs;

import java.util.*;

/** Follow whole native tab contents, rather than reusing the number of a deleted tab. */
final class PotionTabIdentity
{
    static String encode(Map<Integer, Set<Integer>> tabs)
    {
        StringJoiner text = new StringJoiner(";");
        new TreeMap<>(tabs).forEach((tab, ids) -> {
            StringJoiner items = new StringJoiner("."); new TreeSet<>(ids).forEach(id -> items.add(id.toString()));
            text.add(tab + ":" + items);
        });
        return text.toString();
    }

    static Map<Integer, Set<Integer>> parse(String raw)
    {
        Map<Integer, Set<Integer>> result = new TreeMap<>();
        if (raw == null || raw.isEmpty()) return result;
        try
        {
            for (String part : raw.split(";"))
            {
                String[] fields = part.split(":", -1); if (fields.length != 2) return new TreeMap<>();
                int tab = Integer.parseInt(fields[0]); if (tab < 0 || tab > 9 || result.containsKey(tab)) return new TreeMap<>();
                Set<Integer> ids = new TreeSet<>();
                if (!fields[1].isEmpty()) for (String value : fields[1].split("\\."))
                { int id = Integer.parseInt(value); if (id <= 0) return new TreeMap<>(); ids.add(id); }
                result.put(tab, ids);
            }
        }
        catch (NumberFormatException ignored) { return new TreeMap<>(); }
        return result;
    }

    static Map<Integer, Integer> follow(Map<Integer, Set<Integer>> old, Map<Integer, Set<Integer>> now)
    {
        Map<Integer, Integer> result = new TreeMap<>(); result.put(0, 0);
        Map<Integer, Integer> homes = new HashMap<>(); now.forEach((tab, ids) -> ids.forEach(id -> homes.put(id, tab)));
        Set<Integer> retained = new HashSet<>(Collections.singleton(0));
        Map<Integer, Map<Integer, Integer>> votes = new TreeMap<>();
        old.forEach((tab, ids) -> {
            Map<Integer, Integer> counts = new TreeMap<>();
            for (int id : ids) if (homes.containsKey(id)) counts.merge(homes.get(id), 1, Integer::sum);
            votes.put(tab, counts); if (counts.containsKey(tab)) retained.add(tab);
        });
        for (int tab : old.keySet())
        {
            if (tab == 0) continue;
            if (retained.contains(tab)) { result.put(tab, tab); continue; }
            int best = 0, count = 0; boolean tie = false;
            for (Map.Entry<Integer, Integer> vote : votes.get(tab).entrySet())
                if (!retained.contains(vote.getKey()))
                {
                    if (vote.getValue() > count) { best = vote.getKey(); count = vote.getValue(); tie = false; }
                    else if (vote.getValue() == count) tie = true;
                }
            result.put(tab, tie ? 0 : best);
        }
        // Never give two old tabs the same new identity; uncertain/deleted tabs return to Main.
        Map<Integer, Integer> claims = new HashMap<>(); result.values().forEach(tab -> claims.merge(tab, 1, Integer::sum));
        result.replaceAll((tab, target) -> target > 0 && claims.get(target) > 1 ? 0 : target);
        return result;
    }
}
