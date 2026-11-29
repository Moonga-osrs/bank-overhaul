package com.betterbankorganising.tabs;

import com.betterbankorganising.*;
import java.awt.Canvas;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;
import java.util.concurrent.atomic.AtomicLong;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.MouseManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BankScrollTest
{
    private final Client client = mock(Client.class);
    private final BankTagsConfig config = mock(BankTagsConfig.class);
    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final MouseManager mouse = mock(MouseManager.class);
    private final Widget content = mock(Widget.class);
    private final AtomicLong time = new AtomicLong();
    private final int[] y = {0};
    private final BankScroll scroll = new BankScroll(client, config, plugin, mouse,
        new PotionScroll(InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, time::get));

    @Before public void setup()
    {
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(mock(Widget.class));
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(content.getBounds()).thenReturn(new Rectangle(100, 100, 400, 240));
        when(content.getHeight()).thenReturn(200); when(content.getScrollHeight()).thenReturn(900);
        when(content.getScrollY()).thenAnswer(i -> y[0]); doAnswer(i -> {y[0] = i.getArgument(0); return content;}).when(content).setScrollY(anyInt());
        Widget bar = mock(Widget.class); when(bar.getBounds()).thenReturn(new Rectangle(500, 100, 16, 200));
        when(client.getWidget(InterfaceID.Bankmain.SCROLLBAR)).thenReturn(bar);
        when(config.tabs()).thenReturn(true); scroll.register();
    }

    private void frame() { time.addAndGet(20_000_000L); scroll.onBeforeRender(new BeforeRender()); }
    private MouseWheelEvent wheel(int x, int y, int rotations)
    {
        MouseWheelEvent event = new MouseWheelEvent(new Canvas(), MouseWheelEvent.MOUSE_WHEEL, 0, 0, x, y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, rotations);
        return scroll.onWheel(event);
    }

    @Test public void disabledPassesNativeInputAndEnabledBankScrollEasesUsingBankScrollbar()
    {
        assertTrue(new BankTagsConfig() { public void position(int n) {} public void tab(String value) {} }.smoothBankScrolling());
        frame(); assertFalse(wheel(200, 150, 1).isConsumed()); frame(); assertEquals(0, y[0]);
        when(config.smoothBankScrolling()).thenReturn(true); frame();
        assertTrue(wheel(200, 150, 1).isConsumed()); frame(); assertTrue(y[0] > 0 && y[0] < 36);
        for (int i = 0; i < 30; i++) frame(); assertEquals(36, y[0]);
        verify(client, atLeastOnce()).runScript(eq(ScriptID.UPDATE_SCROLLBAR), eq(InterfaceID.Bankmain.SCROLLBAR), eq(InterfaceID.Bankmain.ITEMS), anyInt());
        verify(client, atLeastOnce()).setVarcIntValue(eq(VarClientID.BANK_SCROLLPOS), anyInt());
        verify(client, never()).runScript(eq(ScriptID.UPDATE_SCROLLBAR), eq(InterfaceID.Bankmain.POTIONSTORE_SCROLLBAR), anyInt(), anyInt());
    }

    @Test public void tabStripScrollbarFooterAndPotionStorageKeepNativeWheelInput()
    {
        when(config.smoothBankScrolling()).thenReturn(true); frame();
        assertFalse(wheel(120, 150, 1).isConsumed()); assertFalse(wheel(505, 150, 1).isConsumed());
        assertFalse(wheel(200, 320, 1).isConsumed());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15); frame();
        assertFalse(wheel(200, 150, 1).isConsumed()); assertEquals(0, y[0]);
    }

    @Test public void nativeDragViewChangeAndDisableCancelMotionRatherThanJumpBack()
    {
        when(config.smoothBankScrolling()).thenReturn(true); frame(); wheel(200, 150, 10); frame();
        y[0] = 150; frame(); assertEquals(150, y[0]); // External/native scrollbar change wins.
        wheel(200, 150, 10); when(client.getMouseCurrentButton()).thenReturn(1); frame();
        assertFalse(wheel(200, 150, 1).isConsumed()); assertEquals(150, y[0]);
        when(client.getMouseCurrentButton()).thenReturn(0); frame(); wheel(200, 150, 10);
        when(plugin.getActiveTag()).thenReturn("cox"); y[0] = 0; frame(); assertEquals(0, y[0]);
        wheel(200, 150, 10); when(config.smoothBankScrolling()).thenReturn(false);
        ConfigChanged change = mock(ConfigChanged.class); when(change.getGroup()).thenReturn(BetterBankOrganisingPlugin.CONFIG_GROUP);
        when(change.getKey()).thenReturn("smoothBankScrolling"); scroll.onConfigChanged(change);
        assertFalse(wheel(200, 150, 1).isConsumed()); frame(); assertEquals(0, y[0]);
    }

    @Test public void changingPluginOrNativeTabsResetsScrollEvenWithSmoothingOff()
    {
        y[0]=180; frame(); assertEquals(180,y[0]);
        when(plugin.getActiveTag()).thenReturn("cox"); frame(); assertEquals(0,y[0]);
        y[0]=120; frame(); assertEquals(120,y[0]);
        scroll.onScriptPreFired(new ScriptPreFired(ScriptID.BANKMAIN_FINISHBUILDING)); frame(); assertEquals(120,y[0]);
        when(plugin.getActiveTag()).thenReturn("tob"); frame(); assertEquals(0,y[0]);
        y[0]=150; when(plugin.getActiveTag()).thenReturn(null); when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1); frame(); assertEquals(0,y[0]);
        y[0]=80; when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(2); frame(); assertEquals(0,y[0]);
        verify(client,atLeastOnce()).setVarcIntValue(VarClientID.BANK_SCROLLPOS,0);
    }

    @Test public void tabSwitchCancelsQueuedMotionAndDoesNotChangeStorageScrolling()
    {
        when(config.smoothBankScrolling()).thenReturn(true); frame(); wheel(200,150,10); frame(); assertTrue(y[0]>0);
        when(plugin.getActiveTag()).thenReturn("cox"); frame(); assertEquals(0,y[0]);
        for(int i=0;i<20;i++) frame(); assertEquals(0,y[0]);
        y[0]=140; when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15); frame(); assertEquals(140,y[0]);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(0); frame(); assertEquals(0,y[0]);
    }

    @Test public void rebuildAndUnregisterClearQueuedWheelInputAndListenerIsRegisteredOnce()
    {
        scroll.register(); verify(mouse, times(1)).registerMouseWheelListener(any());
        when(config.smoothBankScrolling()).thenReturn(true); frame(); wheel(200, 150, 10);
        scroll.onScriptPreFired(new ScriptPreFired(ScriptID.BANKMAIN_FINISHBUILDING)); frame(); assertEquals(0, y[0]);
        wheel(200, 150, 10); scroll.unregister(); scroll.unregister(); scroll.restore();
        verify(mouse, times(1)).unregisterMouseWheelListener(any()); frame(); assertFalse(wheel(200, 150, 1).isConsumed()); assertEquals(0, y[0]);
    }
}
