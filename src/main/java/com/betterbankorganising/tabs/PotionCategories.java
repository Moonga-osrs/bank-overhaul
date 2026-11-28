package com.betterbankorganising.tabs;

import com.betterbankorganising.DivinePotionOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Presentation order only; native potion widget indices remain unchanged. */
final class PotionCategories
{
    enum Category
    {
        COMBAT("Combat pots"), UTILITY("Utility"), ANTIFIRE("Antifire"),
        ANTIDOTES("Antipoison & antivenom"), SKILLING("Skilling boosts"),
        MIXES("Mixes"), OTHER("Other"), DISLIKED("Disliked"), UNFINISHED("Unfinished pots");
        final String title;
        Category(String title) { this.title = title; }
    }

    static final class Entry
    {
        final int index;
        final String name;
        final boolean unfinished;
        final boolean disliked;
        Entry(int index, String name, boolean unfinished)
        {
            this(index, name, unfinished, false);
        }
        Entry(int index, String name, boolean unfinished, boolean disliked)
        {
            this.index = index;
            this.name = name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("<[^>]*>", "");
            this.unfinished = unfinished;
            this.disliked = disliked;
        }
        boolean divine() { return name.startsWith("divine "); }
        String family() { return name.replaceFirst("^divine ", "").replaceAll("\\(\\d+\\)", "").replace("potion", "").replace("mix", "").trim(); }
    }

    static final class Section
    {
        final String title;
        final List<Entry> entries;
        Section(String title, List<Entry> entries) { this.title = title; this.entries = entries; }
    }

    static Category category(Entry entry, boolean mergeMixes)
    {
        String n = entry.name;
        if (entry.disliked) return Category.DISLIKED;
        if (entry.unfinished || n.contains("(unf)")) return Category.UNFINISHED;
        if (!mergeMixes && n.contains("mix")) return Category.MIXES;
        if (contains(n, "antifire", "anti-fire", "dragonfire")) return Category.ANTIFIRE;
        if (contains(n, "antipoison", "anti-poison", "antidote", "antivenom", "anti-venom")) return Category.ANTIDOTES;
        if (contains(n, "stamina", "goading", "surge", "energy", "endurance")) return Category.UTILITY;
        if (contains(n, "attack", "strength", "defence", "defense", "combat", "ranging", "magic", "bastion", "battlemage",
            "prayer", "restore", "sanfew", "saradomin", "zamorak", "guthix", "brew", "ancient", "forgotten")) return Category.COMBAT;
        if (contains(n, "agility", "fishing", "hunter", "hunting", "mining", "smithing", "herblore", "crafting", "fletching", "runecraft",
            "woodcutting", "cooking", "farming", "thieving", "construction", "slayer", "gatherer", "artisan", "bottled dragonbreath")) return Category.SKILLING;
        return Category.OTHER;
    }

    private static boolean contains(String name, String... parts)
    {
        for (String part : parts) if (name.contains(part)) return true;
        return false;
    }

    static List<Section> sections(List<Entry> entries, boolean mergeMixes, DivinePotionOrder order)
    {
        List<Section> result = new ArrayList<>();
        for (Category category : Category.values())
        {
            List<Entry> normal = new ArrayList<>(), divine = new ArrayList<>();
            for (Entry entry : entries)
            {
                if (category(entry, mergeMixes) == category) (entry.divine() ? divine : normal).add(entry);
            }
            Comparator<Entry> comparator = Comparator.comparing(Entry::family).thenComparing(Entry::divine).thenComparingInt(e -> e.index);
            normal.sort(comparator);
            divine.sort(comparator);
            if (order == DivinePotionOrder.MERGED || category == Category.DISLIKED)
            {
                normal.addAll(divine);
                normal.sort(comparator);
                add(result, category.title, normal);
            }
            else
            {
                if (order == DivinePotionOrder.SEPARATED_FIRST) add(result, category.title + " - Divine", divine);
                add(result, category.title, normal);
                if (order == DivinePotionOrder.SEPARATED_AFTER) add(result, category.title + " - Divine", divine);
            }
        }
        return result;
    }

    private static void add(List<Section> sections, String title, List<Entry> entries)
    {
        if (!entries.isEmpty()) sections.add(new Section(title, entries));
    }
}
