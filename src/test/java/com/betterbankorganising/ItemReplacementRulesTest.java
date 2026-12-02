package com.betterbankorganising;

import java.util.Arrays;
import net.runelite.api.ItemID;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ItemReplacementRulesTest
{
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final ItemReplacementRules rules = new ItemReplacementRules(settings);

    @Test public void switchesAreIndependentAndDisabledMeansExactOnly()
    {
        assertEquals(Arrays.asList(ItemID.DHAROKS_PLATELEGS_100), rules.candidates(ItemID.DHAROKS_PLATELEGS_100));
        assertEquals(Arrays.asList(ItemID.AMULET_OF_FURY), rules.candidates(ItemID.AMULET_OF_FURY));
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertTrue(rules.candidates(ItemID.AMULET_OF_FURY).contains(ItemID.AMULET_OF_FURY_OR));
        assertFalse(rules.candidates(ItemID.DHAROKS_PLATELEGS_100).contains(ItemID.DHAROKS_PLATELEGS_75));
        when(settings.cosmeticReplacements()).thenReturn(false);
        when(settings.barrowsAndMoons()).thenReturn(true);
        assertEquals(Arrays.asList(ItemID.AMULET_OF_FURY), rules.candidates(ItemID.AMULET_OF_FURY));
    }

    @Test public void barrowsUsesTheRequestedFallbackOrderAndBrokenIsLast()
    {
        when(settings.barrowsAndMoons()).thenReturn(true);
        assertEquals(Arrays.asList(4898, 4899, 4900, 4901, 4722, 4902), rules.candidates(ItemID.DHAROKS_PLATELEGS_100));
        assertEquals(Arrays.asList(4899, 4900, 4901, 4722, 4898, 4902), rules.candidates(ItemID.DHAROKS_PLATELEGS_0));
        assertTrue(rules.preferUsable(ItemID.DHAROKS_PLATELEGS_0));
        assertFalse(rules.candidates(ItemID.DHAROKS_PLATELEGS_100).contains(ItemID.TORAGS_PLATELEGS));
    }

    @Test public void moonStatesAreExplicitAndExcludeSameNameMinigameItems()
    {
        when(settings.barrowsAndMoons()).thenReturn(true);
        assertEquals(Arrays.asList(29043, 29022, 29067), rules.candidates(29043));
        assertEquals(Arrays.asList(29043, 29022, 29067), rules.candidates(29067));
        assertFalse(rules.candidates(29022).contains(29846));
    }

    @Test public void cosmeticsKeepChargeAndFunctionalUpgradesSeparate()
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertTrue(rules.candidates(ItemID.TORVA_FULL_HELM).contains(ItemID.SANGUINE_TORVA_FULL_HELM));
        assertFalse(rules.candidates(ItemID.TORVA_FULL_HELM).contains(ItemID.TORVA_FULL_HELM_DAMAGED));
        assertFalse(rules.candidates(ItemID.ELIDINIS_WARD).contains(ItemID.ELIDINIS_WARD_OR));
        assertTrue(rules.candidates(ItemID.ELIDINIS_WARD_F).contains(ItemID.ELIDINIS_WARD_OR));
        assertFalse(rules.candidates(ItemID.SCYTHE_OF_VITUR).contains(ItemID.HOLY_SCYTHE_OF_VITUR_UNCHARGED));
        assertFalse(rules.candidates(ItemID.CRYSTAL_HELM).contains(ItemID.CRYSTAL_HELM_INACTIVE));
        assertFalse(rules.candidates(ItemID.AMULET_OF_FURY).contains(ItemID.AMULET_OF_FURY_23640));
    }

    @Test public void echoAhrimCombinesOnlyTheEnabledCategories()
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertEquals(Arrays.asList(ItemID.AHRIMS_HOOD_100, ItemID.ECHO_AHRIMS_HOOD_100), rules.candidates(ItemID.AHRIMS_HOOD_100));
        when(settings.barrowsAndMoons()).thenReturn(true);
        assertTrue(rules.candidates(ItemID.AHRIMS_HOOD_100).contains(ItemID.ECHO_AHRIMS_HOOD_75));
        assertEquals(Integer.valueOf(ItemID.ECHO_AHRIMS_HOOD_0), rules.candidates(ItemID.AHRIMS_HOOD_100).get(11));
    }

    @Test public void suppliedUpgradePathsWorkForwardAndBackwardWithExactRequestFirst()
    {
        when(settings.upgradePath()).thenReturn(true);
        assertEquals(Arrays.asList(19544, 23444, 31106), rules.candidates(19544));
        assertEquals(Arrays.asList(23444, 31106, 19544), rules.candidates(23444));
        assertEquals(Arrays.asList(31106, 23444, 19544), rules.candidates(31106));
        assertEquals(Arrays.asList(19547, 22249, 33639), rules.candidates(19547));
        assertEquals(Arrays.asList(33639, 22249, 19547), rules.candidates(33639));
        assertEquals(Arrays.asList(19553, 20366, 29801, 29804), rules.candidates(19553));
        assertEquals(Arrays.asList(29804, 29801, 20366, 19553), rules.candidates(29804));
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertEquals(Arrays.asList(23444, 31106, 19544), rules.candidates(23444));
        assertEquals(Arrays.asList(20366, 29801, 29804, 19553), rules.candidates(20366));
    }

    @Test public void upgradedItemFallsBackAndOriginalReturnsWhenBankAvailabilityChanges()
    {
        when(settings.upgradePath()).thenReturn(true);
        java.util.Map<Integer, Integer> owned = new java.util.HashMap<>();
        owned.put(31106, 1);
        assertEquals(31106, rules.firstOwned(19544, id -> owned.getOrDefault(id, 0)));
        owned.put(23444, 1);
        assertEquals(23444, rules.firstOwned(19544, id -> owned.getOrDefault(id, 0)));
        owned.put(19544, 1);
        assertEquals(19544, rules.firstOwned(19544, id -> owned.getOrDefault(id, 0)));
        owned.clear(); owned.put(19544, 1);
        assertEquals(19544, rules.firstOwned(31106, id -> owned.getOrDefault(id, 0)));
        owned.clear(); assertEquals(31106, rules.firstOwned(31106, id -> owned.getOrDefault(id, 0)));
    }

    @Test public void damnedVariantsRequireTheirOwnSettingAndKeepTheRequestedStateFirst()
    {
        when(settings.cosmeticReplacements()).thenReturn(true); when(settings.barrowsAndMoons()).thenReturn(true); when(settings.upgradePath()).thenReturn(true);
        assertFalse(rules.enabled(12853)); assertEquals(Arrays.asList(12853), rules.candidates(12853));
        when(settings.iDoHaveIt()).thenReturn(true);
        assertTrue(rules.enabled(12853)); assertTrue(rules.enabled(12851));
        assertEquals(Arrays.asList(12853, 12851), rules.candidates(12853));
        assertEquals(Arrays.asList(12851, 12853), rules.candidates(12851));
    }

    @Test public void imbuedRingsMatchAllThreeOriginsWithoutPlainOrMinigameCopies()
    {
        assertFalse(rules.enabled(11773));
        when(settings.iDoHaveIt()).thenReturn(true);
        int[][] rings = {{11773,25264,26770},{11771,25260,26768},{11770,25258,26767},{11772,25262,26769},
            {13202,25252,26764},{12691,25254,26765},{12692,25256,26766},{19710,25246,26761},{20657,25248,26762},{21752,25193,26685}};
        for (int[] family : rings)
            for (int requested : family)
            {
                assertEquals(Integer.valueOf(requested), rules.candidates(requested).get(0));
                assertEquals(3, rules.candidates(requested).size());
                for (int other : family) assertTrue(rules.candidates(requested).contains(other));
            }
        assertFalse(rules.candidates(11773).contains(6737)); assertFalse(rules.candidates(11773).contains(23595));
        assertFalse(rules.candidates(19710).contains(20657));
    }

    @Test public void imbuedArmourAndSalveKeepChargesColoursAndEnchantmentSeparate()
    {
        when(settings.iDoHaveIt()).thenReturn(true);
        assertEquals(Arrays.asList(11774,25266,26771), rules.candidates(11774));
        assertEquals(Arrays.asList(11784,25276,26781), rules.candidates(11784));
        assertFalse(rules.candidates(11774).contains(11784)); assertFalse(rules.candidates(11784).contains(8921));
        assertEquals(Arrays.asList(11865,25177,26674), rules.candidates(11865));
        assertFalse(rules.candidates(11865).contains(19641)); assertFalse(rules.candidates(11865).contains(11864));
        assertEquals(Arrays.asList(33445,33447,33449), rules.candidates(33445));
        assertEquals(Arrays.asList(12017,25250,26763), rules.candidates(12017));
        assertEquals(Arrays.asList(12018,25278,26782), rules.candidates(12018));
        assertFalse(rules.candidates(12017).contains(12018));
    }

    @Test public void lockedEquipmentWorksBothWaysWithTheVariantSettingOnly()
    {
        int[][] pairs={{12791,24416},{27281,27509},{28902,28906},{21295,24224},{21284,24133},{27624,27626},
            {28951,28953},{28947,28949},{28955,28957},{28260,28473},{28262,28474},{28264,28475},{28266,28476},
            {11665,24185},{26477,27007},{11663,24183},{26473,27005},{11664,24184},{26475,27006},
            {8839,24177},{26463,27000},{13072,24178},{26469,27003},{8840,24179},{26465,27001},
            {13073,24180},{26471,27004},{8842,24182},{26467,27002},{10551,24175},{28067,28069}};
        for(int[] pair:pairs) assertEquals(Arrays.asList(pair[0]),rules.candidates(pair[0]));
        when(settings.iDoHaveIt()).thenReturn(true);
        for(int[] pair:pairs)
        {
            assertEquals(Arrays.asList(pair[0],pair[1]),rules.candidates(pair[0]));
            assertEquals(Arrays.asList(pair[1],pair[0]),rules.candidates(pair[1]));
            assertEquals(pair[1],rules.firstOwned(pair[0],id->id==pair[1]?1:0));
            assertEquals(pair[0],rules.firstOwned(pair[1],id->id==pair[0]?1:0));
            assertEquals(pair[0],rules.firstOwned(pair[0],id->1));
            assertEquals(pair[0],rules.firstOwned(pair[0],id->0));
        }
        assertFalse(rules.candidates(28951).contains(28947));
        assertFalse(rules.candidates(12791).contains(27281));
        assertFalse(rules.candidates(8839).contains(13072));
        assertFalse(rules.candidates(28260).contains(25489));
        assertFalse(rules.candidates(28260).contains(33504));
        assertFalse(rules.candidates(28260).contains(33506));
    }

    @Test public void lockedOrnamentsComposeWithCosmeticsWithoutMixingFunctionalItems()
    {
        int[][] families={{11665,24185,26477,27007},{11663,24183,26473,27005},{11664,24184,26475,27006},
            {8839,24177,26463,27000},{13072,24178,26469,27003},{8840,24179,26465,27001},
            {13073,24180,26471,27004},{8842,24182,26467,27002},{10551,24175,28067,28069}};
        when(settings.cosmeticReplacements()).thenReturn(true);
        for(int[] family:families)
            assertEquals(Arrays.asList(family[1],family[3]),rules.candidates(family[1]));
        when(settings.iDoHaveIt()).thenReturn(true);
        for(int[] family:families)
            for(int requested:family)
            {
                assertEquals(4,rules.candidates(requested).size());
                assertEquals(Integer.valueOf(requested),rules.candidates(requested).get(0));
                for(int owned:family) assertEquals(owned,rules.firstOwned(requested,id->id==owned?1:0));
            }
        assertFalse(rules.candidates(24185).contains(24183));
        assertFalse(rules.candidates(24177).contains(27003));
        assertFalse(rules.candidates(28069).contains(33520));
    }

    @Test public void avernicTreadsKeepTheRequestFirstThenUseBaseThroughMaxOrder()
    {
        java.util.List<Integer> family=Arrays.asList(31088,31091,31092,31093,31094,31095,31096,31097);
        when(settings.upgradePath()).thenReturn(true); when(settings.cosmeticReplacements()).thenReturn(true);
        assertEquals(Arrays.asList(31088),rules.candidates(31088));
        when(settings.iDoHaveIt()).thenReturn(true);
        for(int requested:family)
        {
            java.util.List<Integer> expected=new java.util.ArrayList<>(); expected.add(requested);
            for(int id:family) if(id!=requested) expected.add(id);
            assertEquals(expected,rules.candidates(requested));
            assertEquals(requested,rules.firstOwned(requested,id->1));
            for(int other:family) assertEquals(other,rules.firstOwned(requested,id->id==other?1:0));
        }
        java.util.Set<Integer> owned=new java.util.LinkedHashSet<>(family); owned.remove(31088);
        for(int expected:family.subList(1,family.size()))
        {
            assertEquals(expected,rules.firstOwned(31088,id->owned.contains(id)?1:0)); owned.remove(expected);
        }
        assertEquals(31088,rules.firstOwned(31088,id->0));
        assertFalse(rules.candidates(31088).contains(33172));
        assertFalse(rules.candidates(31088).contains(13239));
    }

    @Test public void eachCapeMapsToItsOwnMaxCapeBothWaysWithoutAMaxCapeHub()
    {
        when(settings.upgradePath()).thenReturn(true);
        int[][] pairs = {{6570,13329},{21295,21284},{2413,13335},{2412,13331},{2414,13333},{21793,21784},
            {21791,21776},{21795,21780},{34633,34625},{13124,20760},{21913,24855},{10499,13337},{22109,21898},{27374,27363}};
        for (int[] pair : pairs)
        {
            assertEquals(pair[1], rules.firstOwned(pair[0], id -> id == pair[1] ? 1 : 0));
            assertEquals(pair[0], rules.firstOwned(pair[1], id -> id == pair[0] ? 1 : 0));
            assertFalse(rules.candidates(pair[0]).contains(13280));
        }
        assertFalse(rules.candidates(6570).contains(21284)); assertFalse(rules.candidates(6570).contains(20447));
        assertFalse(rules.candidates(2413).contains(21784));
        assertTrue(rules.candidates(6570).contains(24134));
    }

    @Test public void dizanaUsesBlessedBeforeMaxAndSkipsBrokenMangledAndUnchargedStates()
    {
        when(settings.upgradePath()).thenReturn(true);
        assertEquals(Arrays.asList(28951,28953,28955,28957,28902,28906), rules.candidates(28951));
        java.util.Map<Integer,Integer> owned = new java.util.HashMap<>(); owned.put(28955,1); owned.put(28902,1);
        assertEquals(28955, rules.firstOwned(28951, id -> owned.getOrDefault(id,0)));
        owned.remove(28955); assertEquals(28902, rules.firstOwned(28951, id -> owned.getOrDefault(id,0)));
        owned.clear(); owned.put(28957,1); assertEquals(28957, rules.firstOwned(28951, id -> owned.getOrDefault(id,0)));
        owned.clear(); owned.put(28951,1); assertEquals(28951, rules.firstOwned(28902, id -> owned.getOrDefault(id,0)));
        assertFalse(rules.candidates(28951).contains(28947)); assertFalse(rules.candidates(28951).contains(28830));
        assertFalse(rules.candidates(28951).contains(33533));
    }
}
