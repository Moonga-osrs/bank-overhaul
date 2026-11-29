package com.betterbankorganising;

import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;

/** Promote the existing native bank extra operation; one user click remains one action. */
@Singleton
public final class BankInventoryActions
{
    private final Client client;
    private final BankTagsConfig settings;

    @Inject public BankInventoryActions(Client client, BankTagsConfig settings)
    { this.client = client; this.settings = settings; }

    @Subscribe(priority = -10)
    public void onPostMenuSort(PostMenuSort event)
    {
        if (!settings.shiftBankInventoryActions() || !client.isKeyPressed(KeyCode.KC_SHIFT)
            || client.isMenuOpen() || client.getGameState() != GameState.LOGGED_IN) return;
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        if (bank == null || bank.isHidden()) return;
        MenuEntry[] entries = client.getMenuEntries();
        if (entries.length == 0) return;
        MenuEntry top = entries[entries.length - 1];
        if (!nativeInventoryEntry(top)) return;
        for (int i = entries.length - 1; i >= 0; i--)
        {
            MenuEntry entry = entries[i];
            if (!nativeInventoryEntry(entry) || entry.getIdentifier() != 9
                || entry.getParam0() != top.getParam0() || entry.getItemId() != top.getItemId()) continue;
            if (i == entries.length - 1 && entry.getType() == MenuAction.CC_OP) return;
            entry.setType(MenuAction.CC_OP);
            MenuEntry[] sorted = entries.clone();
            sorted[i] = top; sorted[sorted.length - 1] = entry;
            client.setMenuEntries(sorted);
            return;
        }
    }

    private boolean nativeInventoryEntry(MenuEntry entry)
    {
        return entry.getParam1() == InterfaceID.Bankside.ITEMS
            && (entry.getType() == MenuAction.CC_OP || entry.getType() == MenuAction.CC_OP_LOW_PRIORITY);
    }
}
