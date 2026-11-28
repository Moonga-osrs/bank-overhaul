package com.betterbankorganising.tabs;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PotionTabIdentityTest
{
    @Test public void wholeTabsFollowReorderingAndDeletedTabReturnsToMain()
    {
        Map<Integer, Set<Integer>> before = PotionTabIdentity.parse("0:900;1:100.101;2:200.201;3:300");
        Map<Integer, Integer> swap = PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:900;1:200.201;2:100.101;3:300"));
        assertEquals(Integer.valueOf(2), swap.get(1)); assertEquals(Integer.valueOf(1), swap.get(2));
        Map<Integer, Integer> deleted = PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:900;1:200.201;2:300"));
        assertEquals(Integer.valueOf(0), deleted.get(1)); assertEquals(Integer.valueOf(1), deleted.get(2)); assertEquals(Integer.valueOf(2), deleted.get(3));
    }

    @Test public void individualItemMovesDoNotStealAnotherTabsIdentityAndReusedNumberIsNotItsOldTab()
    {
        Map<Integer, Set<Integer>> before = PotionTabIdentity.parse("0:;1:100.101;2:200.201");
        Map<Integer, Integer> partial = PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:;1:101;2:100.200.201"));
        assertEquals(Integer.valueOf(1), partial.get(1)); assertEquals(Integer.valueOf(2), partial.get(2));
        Map<Integer, Integer> reused = PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:;1:999;2:200.201"));
        assertEquals(Integer.valueOf(0), reused.get(1)); assertEquals(Integer.valueOf(2), reused.get(2));
        Map<Integer, Integer> merged = PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:;2:100.101.200.201"));
        assertEquals(Integer.valueOf(0), merged.get(1)); assertEquals(Integer.valueOf(2), merged.get(2));
    }

    @Test public void anchorRoundTripAndAmbiguousSplitCannotAssignTheWrongTab()
    {
        Map<Integer, Set<Integer>> before = PotionTabIdentity.parse("0:;1:100.101");
        assertEquals(before, PotionTabIdentity.parse(PotionTabIdentity.encode(before)));
        assertEquals(Integer.valueOf(0), PotionTabIdentity.follow(before, PotionTabIdentity.parse("0:;2:100;3:101")).get(1));
        assertTrue(PotionTabIdentity.parse("1:10;1:20").isEmpty()); assertTrue(PotionTabIdentity.parse("10:1").isEmpty());
    }
}
