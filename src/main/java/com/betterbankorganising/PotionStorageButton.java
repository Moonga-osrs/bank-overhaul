package com.betterbankorganising;

import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;

/** Hides only the native closed-state button and restores its original visibility. */
@Singleton
public final class PotionStorageButton
{
    private final Client client;
    private final BankTagsConfig settings;
    private Widget nativeButton;
    private boolean hiddenByUs, previousHidden;

    @Inject public PotionStorageButton(Client client, BankTagsConfig settings)
    { this.client = client; this.settings = settings; }

    @Subscribe(priority = 250)
    public void onBeforeRender(BeforeRender event)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        Widget current = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        boolean bankOpen = bank != null && !bank.isHidden() && client.getGameState() == GameState.LOGGED_IN;
        // Keep the native Close operation available inside Storage.
        boolean hide = bankOpen && client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != 15
            && settings.potionStorageButtonPosition() == PotionStorageButtonPosition.HIDE;
        if (nativeButton != current || !hide) restoreNative();
        nativeButton = current;
        if (!bankOpen || current == null || hiddenByUs && current.isSelfHidden()) return;
        if (hide && !current.isHidden())
        {
            previousHidden = current.isSelfHidden(); hiddenByUs = true;
            current.setHidden(true);
        }
    }

    @Subscribe(priority = 250)
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (event.getScriptId() == ScriptID.BANKMAIN_INIT || event.getScriptId() == ScriptID.BANKMAIN_BUILD
            || event.getScriptId() == ScriptID.BANKMAIN_POPUP_TAB_DRAW) restoreNative();
    }

    private void restoreNative()
    {
        if (hiddenByUs && nativeButton != null && nativeButton == client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)
            && nativeButton.isSelfHidden()) nativeButton.setHidden(previousHidden);
        hiddenByUs = false;
    }

    @Subscribe public void onWidgetClosed(WidgetClosed event)
    { if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload()) restore(); }

    public void restore() { restoreNative(); nativeButton = null; }
}
