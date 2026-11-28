package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SetupSnapshotTest
{
    @Test public void rowsPutGearBeforeInventoryAndBothStylesRetainExtraItems()
    {
        ItemManager items = mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        ItemContainer worn = mock(ItemContainer.class), inventory = mock(ItemContainer.class);
        when(worn.getItems()).thenReturn(new Item[]{new Item(10, 1), new Item(20, 1)});
        when(inventory.getItems()).thenReturn(new Item[]{new Item(100, 1), new Item(100, 1), null, new Item(200, 1)});
        SetupSnapshot setup = SetupSnapshot.capture(worn, inventory, items);
        Layout previous = new Layout("test"); previous.setItemAtPos(999, 0);
        Layout rows = setup.arrangeWithExtras(previous, SetupFormat.ROWS);
        assertEquals(10, rows.getItemAtPos(0)); assertEquals(20, rows.getItemAtPos(8));
        assertEquals(100, rows.getItemAtPos(16)); assertEquals(100, rows.getItemAtPos(17)); assertEquals(200, rows.getItemAtPos(18));
        assertEquals(999, rows.getItemAtPos(24));
        Layout shaped = setup.arrangeWithExtras(previous, SetupFormat.EQUIPMENT);
        assertEquals(10, shaped.getItemAtPos(1)); assertEquals(20, shaped.getItemAtPos(8));
        assertEquals(100, shaped.getItemAtPos(4)); assertEquals(200, shaped.getItemAtPos(7));
        assertEquals(1, shaped.count(999)); assertEquals(2, shaped.count(100));
        assertArrayEquals(rows.getLayout(), setup.arrangeWithExtras(rows, SetupFormat.ROWS).getLayout());
        assertEquals(999, previous.getItemAtPos(0));
    }
    @Test public void rowsUseTheRequestedSixAndFiveOrderAndCompactMissingGearWithinEachRow()
    {
        ItemManager items = mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        ItemContainer equipment = mock(ItemContainer.class), inventory = mock(ItemContainer.class);
        Item[] worn = new Item[14]; for (int i = 0; i < worn.length; i++) worn[i] = new Item(100 + i, 1);
        when(equipment.getItems()).thenReturn(worn); when(inventory.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        Layout full = SetupSnapshot.capture(equipment, inventory, items).layout("full", SetupFormat.ROWS);
        int[] first = {100, 102, 104, 107, 110, 113}, second = {101, 103, 105, 109, 112};
        for (int i = 0; i < first.length; i++) assertEquals(first[i], full.getItemAtPos(i));
        for (int i = 0; i < second.length; i++) assertEquals(second[i], full.getItemAtPos(8 + i));
        assertEquals(-1, full.getItemAtPos(6)); assertEquals(-1, full.getItemAtPos(13)); assertEquals(385, full.getItemAtPos(16));
        worn[4] = null;
        Layout missing = SetupSnapshot.capture(equipment, inventory, items).layout("missing", SetupFormat.ROWS);
        int[] compact = {100, 102, 107, 110, 113};
        for (int i = 0; i < compact.length; i++) assertEquals(compact[i], missing.getItemAtPos(i));
        assertEquals(-1, missing.getItemAtPos(5)); assertEquals(101, missing.getItemAtPos(8)); assertEquals(385, missing.getItemAtPos(16));
    }
    @Test public void carriedPouchAddsOnlyNonemptyRunesAndNoPouchIgnoresStaleVarbits()
    {
        Client client = mock(Client.class);
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        ItemContainer inventory = mock(ItemContainer.class);
        when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
        EnumComposition runes = mock(EnumComposition.class);
        when(client.getEnum(EnumID.RUNEPOUCH_RUNE)).thenReturn(runes);
        when(runes.getIntValue(1)).thenReturn(556); when(runes.getIntValue(2)).thenReturn(555);
        when(runes.getIntValue(4)).thenReturn(565);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_1)).thenReturn(1);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_1)).thenReturn(100);
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_2)).thenReturn(2); // Stale empty slot.
        when(client.getVarbitValue(VarbitID.RUNE_POUCH_TYPE_4)).thenReturn(4);
        for (int pouch : new int[]{ItemID.BH_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER})
        {
            boolean divine = pouch == ItemID.DIVINE_RUNE_POUCH_TROUVER;
            when(client.getVarbitValue(VarbitID.RUNE_POUCH_QUANTITY_4)).thenReturn(divine ? 10 : 0);
            when(inventory.getItems()).thenReturn(new Item[]{new Item(pouch, 1)});
            Layout layout = SetupSnapshot.capture(client, items).layout("pouch");
            assertEquals(556, layout.getItemAtPos(40)); assertEquals(-1, layout.getItemAtPos(41));
            assertEquals(divine ? 565 : -1, layout.getItemAtPos(43));
            assertEquals(pouch, layout.getItemAtPos(4));
        }
        when(inventory.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        assertEquals(0, SetupSnapshot.capture(client, items).layout("none").count(556));
    }

    @Test public void addingToExistingSetupKeepsPositionsAndOnlyAddsMissingMultiplicity()
    {
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        ItemContainer inventory = mock(ItemContainer.class);
        when(inventory.getItems()).thenReturn(new Item[]{new Item(100, 1), new Item(100, 1), new Item(200, 1)});
        SetupSnapshot snapshot = SetupSnapshot.capture(null, inventory, items);
        Layout previous = new Layout("cox"); previous.setItemAtPos(900, 2); previous.setItemAtPos(100, 5);
        Layout merged = snapshot.mergeInto(previous);
        assertEquals(900, merged.getItemAtPos(2)); assertEquals(100, merged.getItemAtPos(5));
        assertEquals(2, merged.count(100)); assertEquals(1, merged.count(200));
        assertArrayEquals(merged.getLayout(), snapshot.mergeInto(merged).getLayout());
        assertEquals(1, previous.count(100)); assertEquals(0, previous.count(200));
        assertEquals(100, snapshot.mergeInto(new Layout("empty")).getItemAtPos(4));
    }

    @Test public void gearAndInventoryKeepSlotsDuplicatesAndCanonicalItems()
    {
        ItemContainer worn = mock(ItemContainer.class), inventory = mock(ItemContainer.class);
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> (int)i.getArgument(0) == 200 ? 100 : i.getArgument(0));
        Item[] equipment = new Item[14];
        equipment[0] = new Item(10, 1); equipment[3] = new Item(20, 1); equipment[13] = new Item(30, 100);
        when(worn.getItems()).thenReturn(equipment);
        Item[] held = new Item[28];
        held[0] = new Item(200, 50); held[1] = new Item(100, 1); held[4] = new Item(-1, 0);
        held[27] = new Item(40, 1);
        when(inventory.getItems()).thenReturn(held);
        SetupSnapshot snapshot = SetupSnapshot.capture(worn, inventory, items);
        // Capturing is a snapshot; later inventory changes cannot alter the new tab.
        held[0] = new Item(999, 1);
        Layout layout = snapshot.layout("raid");
        assertEquals(10, layout.getItemAtPos(1));
        assertEquals(20, layout.getItemAtPos(16)); assertEquals(30, layout.getItemAtPos(10));
        assertEquals(100, layout.getItemAtPos(4)); assertEquals(100, layout.getItemAtPos(5));
        assertEquals(-1, layout.getItemAtPos(12)); assertEquals(40, layout.getItemAtPos(55));
        assertEquals(2, layout.count(100));
        assertFalse(snapshot.isEmpty());
        assertTrue(SetupSnapshot.capture(null, null, items).isEmpty());
    }
}
