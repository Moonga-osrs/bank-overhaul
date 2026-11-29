package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;

/** Equipment on the left, four inventory columns on the right; empty slots stay empty. */
final class SetupSnapshot
{
    private static final int[] EQUIPMENT_POSITIONS = {1, 8, 9, 16, 17, 18, -1, 25, -1, 32, 33, -1, 34, 10};
    private final Map<Integer, Integer> slots = new LinkedHashMap<>();
    private final Map<Integer, Integer> gear = new LinkedHashMap<>();
    private final java.util.List<Integer> inventory = new java.util.ArrayList<>();
    private final java.util.List<Integer> pouch = new java.util.ArrayList<>();

    static SetupSnapshot capture(Client client, ItemManager items)
    {
        ItemContainer inventory = client.getItemContainer(InventoryID.INV);
        SetupSnapshot result = capture(client.getItemContainer(InventoryID.WORN), inventory, items);
        Item[] held = inventory == null ? null : inventory.getItems();
        boolean pouch = held != null && java.util.Arrays.stream(held).filter(java.util.Objects::nonNull)
            .anyMatch(item -> ItemVariationMapping.getVariations(ItemID.BH_RUNE_POUCH).contains(item.getId())
                || ItemVariationMapping.getVariations(ItemID.DIVINE_RUNE_POUCH).contains(item.getId()));
        if (!pouch) return result;
        EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
        if (runes == null) return result;
        int[] types = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_TYPE_4};
        int[] amounts = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3, VarbitID.RUNE_POUCH_QUANTITY_4};
        for (int i = 0; i < types.length; i++)
        {
            int type = client.getVarbitValue(types[i]);
            if (type > 0 && client.getVarbitValue(amounts[i]) > 0)
            {
                int id = result.add(new Item(runes.getIntValue(type), 1), 40 + i, items);
                if (id > 0) result.pouch.add(id);
            }
        }
        return result;
    }

    static SetupSnapshot capture(ItemContainer equipment, ItemContainer inventory, ItemManager items)
    {
        SetupSnapshot result = new SetupSnapshot();
        Item[] worn = equipment == null ? null : equipment.getItems();
        if (worn != null) for (int i = 0; i < Math.min(worn.length, EQUIPMENT_POSITIONS.length); i++)
            if (EQUIPMENT_POSITIONS[i] >= 0)
            {
                int id = result.add(worn[i], EQUIPMENT_POSITIONS[i], items);
                if (id > 0) result.gear.put(i, id);
            }
        Item[] held = inventory == null ? null : inventory.getItems();
        if (held != null) for (int i = 0; i < Math.min(held.length, 28); i++)
        {
            int id = result.add(held[i], (i / 4) * 8 + 4 + i % 4, items);
            if (id > 0) result.inventory.add(id);
        }
        return result;
    }

    private int add(Item item, int position, ItemManager items)
    {
        if (item == null || item.getId() <= 0 || item.getQuantity() <= 0) return -1;
        int id = items.canonicalize(item.getId());
        if (id > 0) slots.put(position, id);
        return id;
    }

    boolean isEmpty() { return slots.isEmpty(); }
    Layout layout(String name)
    { return layout(name, SetupFormat.EQUIPMENT); }

    Layout layout(String name, SetupFormat format)
    {
        Layout layout = new Layout(name);
        if (format == SetupFormat.EQUIPMENT) slots.forEach((position, item) -> layout.setItemAtPos(item, position));
        else
        {
            int pos = 0;
            for (int slot : new int[]{0, 2, 4, 7, 10, 13})
                if (gear.containsKey(slot)) layout.setItemAtPos(gear.get(slot), pos++);
            pos = 8;
            for (int slot : new int[]{1, 3, 5, 9, 12})
                if (gear.containsKey(slot)) layout.setItemAtPos(gear.get(slot), pos++);
            pos = 16;
            for (int item : inventory) layout.setItemAtPos(item, pos++);
            pos = ((pos + 7) / 8) * 8;
            for (int item : pouch) layout.setItemAtPos(item, pos++);
        }
        return layout;
    }

    Layout autoLayout(Layout previous, AutoLayoutStyle style)
    {
        java.util.List<Integer> held = new java.util.ArrayList<>();
        for (int slot=0; slot<28; slot++) held.add(slots.getOrDefault((slot/4)*8+4+slot%4,-1));
        return SetupAutoLayout.generate(previous,gear,held,pouch,style);
    }

    Layout mergeInto(Layout previous)
    {
        if (previous.getLayout().length == 0) return layout(previous.getTag());
        Layout result = new Layout(previous);
        Map<Integer, Integer> needed = new LinkedHashMap<>();
        int next = ((previous.getLayout().length + 7) / 8) * 8;
        for (int item : slots.values())
        {
            int count = needed.merge(item, 1, Integer::sum);
            if (result.count(item) < count) result.addItemAfter(item, next++);
        }
        return result;
    }

    Layout arrangeWithExtras(Layout previous, SetupFormat format)
    {
        Layout result = layout(previous.getTag(), format);
        Map<Integer, Integer> seen = new LinkedHashMap<>();
        int next = ((result.getLayout().length + 7) / 8) * 8;
        for (int item : previous.getLayout()) if (item > 0)
        {
            int count = seen.merge(item, 1, Integer::sum);
            if (result.count(item) < count) result.addItemAfter(item, next++);
        }
        return result;
    }
}
