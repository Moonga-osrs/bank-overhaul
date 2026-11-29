package com.betterbankorganising;

import java.util.Arrays;
import net.runelite.api.Client;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;

/** Choose one anchor for item-tag actions, including Storage-backed bank placeholders. */
public final class BankItemMenus
{
    private BankItemMenus() { }

    public static boolean isTagAnchor(Client client, MenuEntryAdded event)
    {
        int parent = event.getActionParam1();
        if (parent != InterfaceID.Bankmain.ITEMS && parent != InterfaceID.SharedBank.ITEMS) return false;
        if ("Examine".equals(event.getOption())) return true;
        if (parent != InterfaceID.Bankmain.ITEMS || !"Withdraw-All-but-1".equals(event.getOption())) return false;
        Widget container = client.getWidget(parent), item = container == null ? null : container.getChild(event.getActionParam0());
        if (item == null) return false;
        String[] actions = item.getActions();
        if (actions != null && Arrays.stream(actions).anyMatch("Examine"::equals)) return false;
        var bank = client.getItemContainer(InventoryID.BANK);
        // A zero-count bank entry can still be present as a placeholder while Storage supplies it.
        return bank != null && bank.count(event.getItemId()) <= 0;
    }
}
