package com.betterbankorganising.tabs;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PotionPlacementTest
{
    @Test public void virtualItemReachesExactTargetInEitherDirectionIncludingAdjacentAndRowBoundaries()
    {
        List<String> homes = Arrays.asList("p500", "b100", "b200", "b300");
        Map<String, String> placed = PotionPlacement.insertAt(Collections.emptyMap(), "p500", "b300", homes);
        assertEquals("b300", placed.get("p500")); assertEquals("b200", placed.get("b300"));
        assertEquals(placed, PotionPlacement.parse(PotionPlacement.encode(placed)));
        Map<String, String> returned = PotionPlacement.insertAt(placed, "p500", "b100", Arrays.asList("b100", "b200", "b300", "p500"));
        assertTrue(returned.isEmpty());
        assertEquals("b100", PotionPlacement.insertAt(Collections.emptyMap(), "p500", "b100", homes).get("p500"));
        List<String> rows = new ArrayList<>(); rows.add("p500"); for (int i = 1; i <= 10; i++) rows.add("b" + i);
        Map<String, String> across = PotionPlacement.insertAt(Collections.emptyMap(), "p500", "b8", rows);
        assertEquals("b8", across.get("p500")); assertEquals("b7", across.get("b8"));
    }

    @Test public void everyDestinationIsReachableAndReversibleAcrossRowsAndSavedPermutations()
    {
        List<String> homes = new ArrayList<>(); homes.add("p500");
        for (int i = 1; i <= 17; i++) homes.add("b" + i);
        Map<String, String> saved = Collections.emptyMap();
        List<String> order = new ArrayList<>(homes);
        List<Integer> destinations = new ArrayList<>();
        for (int i = 0; i < homes.size(); i++) destinations.add(i);
        for (int i = homes.size() - 1; i >= 0; i--) destinations.add(i);
        for (int destination : destinations)
        {
            String target = order.get(destination);
            saved = PotionPlacement.parse(PotionPlacement.encode(PotionPlacement.insertAt(saved, "p500", target, order)));
            Map<String, String> active = PotionPlacement.available(saved, new HashSet<>(homes));
            order.sort(Comparator.comparingInt(key -> homes.indexOf(active.getOrDefault(key, key))));
            assertEquals("p500", order.get(destination));
            assertEquals(new HashSet<>(homes), new HashSet<>(order));
        }
        assertEquals(homes, order); assertTrue(saved.isEmpty());
    }

    @Test public void swapsPersistAndReverseWithoutTurningPotionKeysIntoBankItems()
    {
        List<String> order = Arrays.asList("p500", "b100", "b200");
        Map<String, String> swapped = PotionPlacement.move(Collections.emptyMap(), "p500", "b200", order, false);
        assertEquals("b200", swapped.get("p500")); assertEquals("p500", swapped.get("b200"));
        assertEquals(swapped, PotionPlacement.parse(PotionPlacement.encode(swapped)));
        assertTrue(PotionPlacement.move(swapped, "p500", "b200", Arrays.asList("b200", "b100", "p500"), false).isEmpty());
        assertTrue(PotionPlacement.available(swapped, new HashSet<>(Arrays.asList("p500", "b100"))).isEmpty());
        Map<String, String> next = PotionPlacement.move(swapped, "p500", "b100", Arrays.asList("p500", "b100"), false);
        assertEquals("b100", next.get("p500")); assertEquals("p500", next.get("b100"));
        assertFalse(next.containsKey("b200"));
    }

    @Test public void insertionShiftsInterveningHomesAndMalformedMapsCannotOverlapItems()
    {
        Map<String, String> inserted = PotionPlacement.move(Collections.emptyMap(), "p500", "b200", Arrays.asList("p500", "b100", "b200"), true);
        assertEquals("b200", inserted.get("p500")); assertEquals("p500", inserted.get("b100")); assertEquals("b100", inserted.get("b200"));
        assertEquals(inserted, PotionPlacement.parse(PotionPlacement.encode(inserted)));
        for (String raw : Arrays.asList("p500:b100", "p500:b100,b100:b100", "invalid:p500", "p500:b100,p500:b200"))
            assertTrue(PotionPlacement.parse(raw).isEmpty());
    }
}
