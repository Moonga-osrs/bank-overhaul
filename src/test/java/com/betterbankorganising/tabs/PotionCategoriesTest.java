package com.betterbankorganising.tabs;

import com.betterbankorganising.DivinePotionOrder;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.betterbankorganising.tabs.PotionCategories.Category.*;

public class PotionCategoriesTest
{
    private PotionCategories.Entry entry(String name) { return new PotionCategories.Entry(0, name, false); }

    @Test public void requestedFamiliesHaveTheirCategories()
    {
        for (String name : new String[]{"Prayer potion(4)", "Prayer regeneration potion(4)", "Super restore(4)", "Sanfew serum(4)", "Sanfew serum(1)", "Divine super combat potion(4)", "Saradomin brew(4)"})
            assertEquals(name, COMBAT, PotionCategories.category(entry(name), false));
        for (String name : new String[]{"Stamina potion(4)", "Goading potion(4)", "Surge potion(4)", "Super energy(4)"})
            assertEquals(name, UTILITY, PotionCategories.category(entry(name), false));
        assertEquals(ANTIFIRE, PotionCategories.category(entry("Extended super antifire(4)"), false));
        assertEquals(ANTIDOTES, PotionCategories.category(entry("Anti-venom+(4)"), false));
        assertEquals(ANTIDOTES, PotionCategories.category(entry("Antidote++(4)"), false));
        assertEquals(SKILLING, PotionCategories.category(entry("Hunter potion(4)"), false));
        assertEquals(OTHER, PotionCategories.category(entry("Weapon poison++"), false));
        assertEquals(OTHER, PotionCategories.category(entry("An unknown future potion"), false));
        assertEquals(UNFINISHED, PotionCategories.category(new PotionCategories.Entry(1, "Guam potion", true), false));
    }

    @Test public void mixesCanJoinTheirNormalFamilies()
    {
        for (String name : new String[]{"Attack mix(2)", "Energy mix(2)", "Antifire mix(2)", "Anti-poison mix(2)", "Fishing mix(2)"})
            assertEquals(MIXES, PotionCategories.category(entry(name), false));
        assertEquals(COMBAT, PotionCategories.category(entry("Attack mix(2)"), true));
        assertEquals(UTILITY, PotionCategories.category(entry("Energy mix(2)"), true));
        assertEquals(ANTIFIRE, PotionCategories.category(entry("Antifire mix(2)"), true));
        assertEquals(ANTIDOTES, PotionCategories.category(entry("Anti-poison mix(2)"), true));
        assertEquals(SKILLING, PotionCategories.category(entry("Fishing mix(2)"), true));
    }

    private List<PotionCategories.Entry> sample()
    {
        return Arrays.asList(new PotionCategories.Entry(0, "Divine ranging potion(4)", false),
            new PotionCategories.Entry(1, "Prayer potion(4)", false),
            new PotionCategories.Entry(2, "Ranging potion(4)", false));
    }

    @Test public void divineFirstAndAfterAreSeparateSections()
    {
        List<PotionCategories.Section> first = PotionCategories.sections(sample(), false, DivinePotionOrder.SEPARATED_FIRST);
        assertEquals(2, first.size());
        assertEquals("Combat pots - Divine", first.get(0).title);
        assertEquals(0, first.get(0).entries.get(0).index);
        List<PotionCategories.Section> after = PotionCategories.sections(sample(), false, DivinePotionOrder.SEPARATED_AFTER);
        assertEquals("Combat pots - Divine", after.get(1).title);
    }

    @Test public void mergedDivineIsAdjacentToItsNormalPotion()
    {
        List<PotionCategories.Section> sections = PotionCategories.sections(sample(), false, DivinePotionOrder.MERGED);
        assertEquals(1, sections.size());
        assertEquals(1, sections.get(0).entries.get(0).index);
        assertEquals(2, sections.get(0).entries.get(1).index);
        assertEquals(0, sections.get(0).entries.get(2).index);
    }

    @Test public void allCategoriesFollowRequestedOrderAndEmptySectionsAreOmitted()
    {
        List<PotionCategories.Entry> input = Arrays.asList(entry("Weapon poison"), entry("Guam potion (unf)"), entry("Fishing potion(4)"),
            entry("Prayer potion(4)"), entry("Stamina potion(4)"), entry("Antifire potion(4)"), entry("Antipoison(4)"), entry("Attack mix(2)"));
        List<PotionCategories.Section> sections = PotionCategories.sections(input, false, DivinePotionOrder.MERGED);
        assertEquals(8, sections.size());
        String[] expected = {"Combat pots", "Utility", "Antifire", "Antipoison & antivenom", "Skilling boosts", "Mixes", "Other", "Unfinished pots"};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], sections.get(i).title);
        assertTrue(PotionCategories.sections(Arrays.asList(), false, DivinePotionOrder.MERGED).isEmpty());
    }

    @Test public void dislikedPotionsFormOneGroupAfterOtherInEveryDivineAndMixMode()
    {
        List<PotionCategories.Entry> input = Arrays.asList(entry("Weapon poison"), entry("Guam potion (unf)"),
            new PotionCategories.Entry(10, "Divine ranging potion(4)", false, true),
            new PotionCategories.Entry(11, "Prayer potion(4)", false, true),
            new PotionCategories.Entry(12, "Fishing mix(2)", false, true),
            new PotionCategories.Entry(13, "Guam potion (unf)", true, true));
        for (DivinePotionOrder order : DivinePotionOrder.values()) for (boolean merge : new boolean[]{false, true})
        {
            List<PotionCategories.Section> sections = PotionCategories.sections(input, merge, order);
            assertEquals(3, sections.size());
            assertEquals("Other", sections.get(0).title);
            assertEquals("Disliked", sections.get(1).title);
            assertEquals(4, sections.get(1).entries.size());
            assertEquals("Unfinished pots", sections.get(2).title);
        }
        assertEquals(COMBAT, PotionCategories.category(new PotionCategories.Entry(11, "Prayer potion(4)", false, false), false));
    }
}
