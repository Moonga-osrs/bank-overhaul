package com.betterbankorganising;

import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionStorageButtonTest
{
    private final Client client = mock(Client.class);
    private final BankTagsConfig config = mock(BankTagsConfig.class);
    private final PotionStorageButton controller = new PotionStorageButton(client, config);
    private final Widget bank = mock(Widget.class), nativeButton = mock(Widget.class);
    private final boolean[] hidden = {false};

    @Before public void setup()
    {
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bank);
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(nativeButton);
        when(nativeButton.isSelfHidden()).thenAnswer(i -> hidden[0]);
        when(nativeButton.isHidden()).thenAnswer(i -> hidden[0]);
        doAnswer(i -> { hidden[0] = i.getArgument(0); return nativeButton; }).when(nativeButton).setHidden(anyBoolean());
        when(config.potionStorageButtonPosition()).thenReturn(PotionStorageButtonPosition.SHOW);
    }

    @Test public void showHideAndLiveRevertPreserveTheNativeVisibility()
    {
        controller.onBeforeRender(new BeforeRender()); assertFalse(hidden[0]);
        when(config.potionStorageButtonPosition()).thenReturn(PotionStorageButtonPosition.HIDE);
        controller.onBeforeRender(new BeforeRender()); assertTrue(hidden[0]);
        clearInvocations(nativeButton); controller.onBeforeRender(new BeforeRender());
        verify(nativeButton, never()).setHidden(anyBoolean());
        when(config.potionStorageButtonPosition()).thenReturn(PotionStorageButtonPosition.SHOW);
        controller.onBeforeRender(new BeforeRender()); assertFalse(hidden[0]);
        hidden[0] = true; controller.onBeforeRender(new BeforeRender()); controller.restore();
        assertTrue("Originally unavailable native button stays hidden", hidden[0]);
    }

    @Test public void hideNeverRemovesTheOnlyCloseButtonInsideStorage()
    {
        when(config.potionStorageButtonPosition()).thenReturn(PotionStorageButtonPosition.HIDE);
        controller.onBeforeRender(new BeforeRender()); assertTrue(hidden[0]);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15);
        controller.onBeforeRender(new BeforeRender()); assertFalse(hidden[0]);
    }

    @Test public void serverRebuildRestoresBeforeTheNativeScriptChangesVisibility()
    {
        when(config.potionStorageButtonPosition()).thenReturn(PotionStorageButtonPosition.HIDE);
        controller.onBeforeRender(new BeforeRender()); assertTrue(hidden[0]);
        ScriptPreFired script = new ScriptPreFired(ScriptID.BANKMAIN_BUILD);
        controller.onScriptPreFired(script); assertFalse(hidden[0]);
        hidden[0] = true; controller.onBeforeRender(new BeforeRender()); controller.restore(); assertTrue(hidden[0]);
    }

}
