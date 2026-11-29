package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.util.*;
import net.runelite.api.*;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SetupAutoLayoutTest
{
    @Test public void zigzagUsesPairsOfRowsAndSeparatesGearInventoryAndRunes()
    {
        Map<Integer,Integer> gear=new LinkedHashMap<>(); gear.put(0,100); gear.put(1,101); gear.put(2,102);
        Layout old=new Layout("cox"); old.setItemAtPos(900,0); old.setItemAtPos(901,80);
        Layout result=SetupAutoLayout.generate(old,gear,Arrays.asList(200,-1,201,202),Arrays.asList(556,557),AutoLayoutStyle.ZIGZAG);
        assertEquals(100,result.getItemAtPos(0)); assertEquals(101,result.getItemAtPos(8)); assertEquals(102,result.getItemAtPos(1));
        assertEquals(200,result.getItemAtPos(16)); assertEquals(201,result.getItemAtPos(24)); assertEquals(202,result.getItemAtPos(17));
        assertEquals(556,result.getItemAtPos(32)); assertEquals(557,result.getItemAtPos(33));
        assertEquals(901,result.getItemAtPos(80)); assertEquals(1,result.count(900)); assertEquals(900,old.getItemAtPos(0));
    }
    @Test public void zigzagWrapsAfterSixteenAndMatchesFourDuplicateDefault()
    {
        List<Integer> held=new ArrayList<>(); for(int i=0;i<17;i++) held.add(200+i);
        Layout result=SetupAutoLayout.generate(new Layout("test"),Collections.emptyMap(),held,Collections.emptyList(),AutoLayoutStyle.ZIGZAG);
        assertEquals(214,result.getItemAtPos(7)); assertEquals(215,result.getItemAtPos(15)); assertEquals(216,result.getItemAtPos(16));
        held=Arrays.asList(385,385,385,385,385,200,385,385,385,385);
        result=SetupAutoLayout.generate(new Layout("test"),Collections.emptyMap(),held,Collections.emptyList(),AutoLayoutStyle.ZIGZAG);
        assertEquals(5,result.count(385)); assertEquals(200,result.getItemAtPos(8));
    }
    @Test public void presetsKeepsEquipmentShapeInventoryHolesAndSandboxExtras()
    {
        Map<Integer,Integer> gear=new LinkedHashMap<>(); gear.put(0,100); gear.put(3,103); gear.put(10,110);
        Layout old=new Layout("test"); old.setItemAtPos(900,0); old.setItemAtPos(901,49); old.setItemAtPos(902,60);
        Layout result=SetupAutoLayout.generate(old,gear,Arrays.asList(200,-1,201,-1,202),Arrays.asList(556),AutoLayoutStyle.PRESETS);
        assertEquals(100,result.getItemAtPos(1)); assertEquals(103,result.getItemAtPos(16)); assertEquals(110,result.getItemAtPos(33));
        assertEquals(200,result.getItemAtPos(4)); assertEquals(-1,result.getItemAtPos(5)); assertEquals(201,result.getItemAtPos(6)); assertEquals(202,result.getItemAtPos(12));
        assertEquals(556,result.getItemAtPos(40)); assertEquals(900,result.getItemAtPos(48)); assertEquals(901,result.getItemAtPos(49)); assertEquals(902,result.getItemAtPos(60));
    }
    @Test public void snapshotCanonicalisesGearAndKeepsOriginalInventorySlotsForPresets()
    {
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); when(items.canonicalize(100)).thenReturn(101);
        ItemContainer worn=mock(ItemContainer.class), held=mock(ItemContainer.class);
        when(worn.getItems()).thenReturn(new Item[]{new Item(100,1)}); when(held.getItems()).thenReturn(new Item[]{null,new Item(385,1),null,new Item(385,1)});
        SetupSnapshot setup=SetupSnapshot.capture(worn,held,items); Layout previous=new Layout("test");
        Layout presets=setup.autoLayout(previous,AutoLayoutStyle.PRESETS); assertEquals(101,presets.getItemAtPos(1)); assertEquals(-1,presets.getItemAtPos(4)); assertEquals(385,presets.getItemAtPos(5)); assertEquals(385,presets.getItemAtPos(7));
        Layout zigzag=setup.autoLayout(previous,AutoLayoutStyle.ZIGZAG); assertEquals(101,zigzag.getItemAtPos(0)); assertEquals(385,zigzag.getItemAtPos(16)); assertEquals(385,zigzag.getItemAtPos(24));
    }
}
