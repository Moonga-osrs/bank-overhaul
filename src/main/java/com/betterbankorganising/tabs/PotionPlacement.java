package com.betterbankorganising.tabs;

import java.util.*;

/** A client-only permutation of item homes; storage keys never become server bank indices. */
final class PotionPlacement
{
    static boolean key(String key) { return key != null && key.matches("[pb][1-9][0-9]{0,8}"); }

    static Map<String, String> parse(String raw)
    {
        Map<String, String> result = new TreeMap<>();
        if (raw != null && !raw.isEmpty()) for (String part : raw.split(","))
        {
            String[] pair = part.split(":");
            if (pair.length != 2 || !key(pair[0]) || !key(pair[1]) || result.put(pair[0], pair[1]) != null) return new TreeMap<>();
        }
        // Complete cycles only; malformed or partial mappings must not overlap real items.
        if (!result.keySet().equals(new HashSet<>(result.values())) || new HashSet<>(result.values()).size() != result.size()) return new TreeMap<>();
        return result;
    }

    static String encode(Map<String, String> placement)
    {
        StringJoiner text = new StringJoiner(",");
        new TreeMap<>(placement).forEach((entry, home) -> { if (!entry.equals(home)) text.add(entry + ":" + home); });
        return text.toString();
    }

    static Map<String, String> insertAt(Map<String, String> previous, String from, String to, List<String> order)
    { return move(previous, from, to, order, true); }

    // A new section member is prepended to the order before it has a visible cell there.
    static Map<String, String> insertBefore(Map<String, String> previous, String from, String to, List<String> order)
    { return move(previous, from, to, order, true, true); }

    static Map<String, String> move(Map<String, String> previous, String from, String to, List<String> order, boolean insert)
    { return move(previous, from, to, order, insert, false); }

    private static Map<String, String> move(Map<String, String> previous, String from, String to, List<String> order, boolean insert, boolean before)
    {
        Map<String, String> result = new TreeMap<>(previous);
        if (!key(from) || !key(to) || from.equals(to)) return result;
        int a = order.indexOf(from), b = order.indexOf(to);
        if (a < 0 || b < 0) return result;
        Set<String> active = available(previous, new HashSet<>(order)).keySet();
        for (String entry : order.subList(Math.min(a, b), Math.max(a, b) + 1))
        {
            if (!result.containsKey(entry) || active.contains(entry)) continue;
            String cursor = entry;
            while (result.containsKey(cursor)) cursor = result.remove(cursor);
        }
        Map<String, String> base = new HashMap<>(result);
        if (!insert)
        {
            result.put(from, base.getOrDefault(to, to));
            result.put(to, base.getOrDefault(from, from));
        }
        else
        {
            List<String> moved = new ArrayList<>(order);
            // Existing members target the displayed cell even when moving right. Only a new
            // section member, prepended before it is drawn there, needs the before offset.
            moved.remove(a); moved.add(before && a < b ? b - 1 : b, from);
            for (int i = Math.min(a, b); i <= Math.max(a, b); i++)
                result.put(moved.get(i), base.getOrDefault(order.get(i), order.get(i)));
        }
        result.entrySet().removeIf(e -> e.getKey().equals(e.getValue()));
        return result;
    }

    static Map<String, String> available(Map<String, String> placements, Set<String> drawn)
    {
        Map<String, String> result = new HashMap<>();
        Set<String> visited = new HashSet<>();
        for (String start : placements.keySet())
        {
            if (visited.contains(start)) continue;
            Set<String> cycle = new HashSet<>();
            String cursor = start;
            while (cursor != null && cycle.add(cursor)) cursor = placements.get(cursor);
            visited.addAll(cycle);
            if (start.equals(cursor) && drawn.containsAll(cycle))
                for (String entry : cycle) result.put(entry, placements.get(entry));
        }
        return result;
    }

    static Map<String, String> without(Map<String, String> previous, String key)
    {
        Map<String, String> result = new TreeMap<>(previous);
        String cursor = key;
        while (result.containsKey(cursor)) cursor = result.remove(cursor);
        return result;
    }
}
