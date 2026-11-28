package com.betterbankorganising.tabs;

import com.betterbankorganising.BetterBankOrganisingPlugin;
import net.runelite.api.Client;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.mockito.Mockito.*;

public class PotionStorageEventsTest
{
    @Test public void ordinaryBankAndDoseUpdatesDoNotTearDownThePotionView()
    {
        PotionStorageOrganiser organiser = mock(PotionStorageOrganiser.class);
        PotionStorage storage = new PotionStorage(mock(Client.class), mock(BetterBankOrganisingPlugin.class), mock(ItemManager.class), mock(BankSearch.class), organiser, mock(com.betterbankorganising.BankTagsConfig.class), mock(net.runelite.client.config.ConfigManager.class));
        for (int id : new int[]{ScriptID.BANKMAIN_FINISHBUILDING, ScriptID.POTIONSTORE_DOSE_CHANGE})
        {
            ScriptPreFired pre = new ScriptPreFired(id);
            ScriptPostFired post = new ScriptPostFired(id);
            storage.onScriptPreFired(pre); storage.onScriptPostFired(post);
        }
        storage.onClientTick(new ClientTick());
        verifyNoInteractions(organiser);
        storage.onBeforeRender(new BeforeRender());
        verify(organiser).tick();
    }

    @Test public void actualBuildAndResizeHaveDistinctLifecycles()
    {
        PotionStorageOrganiser organiser = mock(PotionStorageOrganiser.class);
        PotionStorage storage = new PotionStorage(mock(Client.class), mock(BetterBankOrganisingPlugin.class), mock(ItemManager.class), mock(BankSearch.class), organiser, mock(com.betterbankorganising.BankTagsConfig.class), mock(net.runelite.client.config.ConfigManager.class));
        ScriptPreFired pre = new ScriptPreFired(ScriptID.POTIONSTORE_BUILD);
        ScriptPostFired post = new ScriptPostFired(ScriptID.POTIONSTORE_BUILD);
        storage.onScriptPreFired(pre); storage.onScriptPostFired(post);
        verify(organiser).beginNativeBuild(); verify(organiser).request();
        pre = new ScriptPreFired(6557); post = new ScriptPostFired(6557);
        storage.onScriptPreFired(pre); storage.onScriptPostFired(post);
        verify(organiser).beginResize(); verify(organiser).endResize();
        verify(organiser, never()).restore();
    }
}
