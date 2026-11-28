package com.betterbankorganising.tabs;

import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionScrollTest
{
    @Test public void wheelEasesAccumulatesAndStopsAtTheContentBoundary()
    {
        Client client = mock(Client.class);
        Widget content = mock(Widget.class);
        int[] scroll = {0};
        when(content.getScrollY()).thenAnswer(i -> scroll[0]);
        doAnswer(i -> {scroll[0] = i.getArgument(0); return content;}).when(content).setScrollY(anyInt());
        when(content.getHeight()).thenReturn(100);
        when(content.getScrollHeight()).thenReturn(400);
        java.util.concurrent.atomic.AtomicLong time = new java.util.concurrent.atomic.AtomicLong();
        PotionScroll animation = new PotionScroll(() -> time.addAndGet(20_000_000L));
        animation.attach(content);
        animation.wheel(content, 1);
        animation.tick(client);
        assertTrue(scroll[0] > 0 && scroll[0] < 36);
        animation.wheel(content, 2);
        for (int i = 0; i < 30; i++) animation.tick(client);
        assertEquals(108, scroll[0]);
        animation.wheel(content, 100);
        for (int i = 0; i < 30; i++) animation.tick(client);
        assertEquals(300, scroll[0]);
        animation.wheel(content, -100);
        for (int i = 0; i < 30; i++) animation.tick(client);
        assertEquals(0, scroll[0]);
        animation.clear();
        animation.wheel(content, 3);
        animation.tick(client);
        assertEquals(0, scroll[0]);
    }

    @Test public void scrollbarDraggingCancelsTheAnimationAndHiddenContentDoesNotMove()
    {
        Widget content = mock(Widget.class);
        Client client = mock(Client.class);
        when(content.getScrollHeight()).thenReturn(1000);
        when(content.getHeight()).thenReturn(100);
        java.util.concurrent.atomic.AtomicLong time = new java.util.concurrent.atomic.AtomicLong();
        PotionScroll animation = new PotionScroll(() -> time.addAndGet(20_000_000L));
        animation.attach(content);
        animation.wheel(content, 4);
        when(content.getScrollY()).thenReturn(450); // Native scrollbar drag wins.
        animation.tick(client);
        verify(content, never()).setScrollY(anyInt());
        animation.attach(content);
        animation.wheel(content, 2);
        when(content.isHidden()).thenReturn(true);
        animation.tick(client);
        verify(content, never()).setScrollY(anyInt());
    }

    @Test public void easingUsesElapsedTimeInsteadOfFrameCount()
    {
        int lowFps = scrollForDuration(20, 5);
        int highFps = scrollForDuration(5, 20);
        assertTrue(lowFps > 250 && highFps > 250);
        assertTrue("Comparable motion over the same 100ms", Math.abs(lowFps - highFps) < 10);
    }

    private int scrollForDuration(int milliseconds, int frames)
    {
        Widget content = mock(Widget.class);
        int[] scroll = {0};
        when(content.getScrollY()).thenAnswer(i -> scroll[0]);
        when(content.getScrollHeight()).thenReturn(1000); when(content.getHeight()).thenReturn(100);
        doAnswer(i -> {scroll[0] = i.getArgument(0); return content;}).when(content).setScrollY(anyInt());
        java.util.concurrent.atomic.AtomicLong time = new java.util.concurrent.atomic.AtomicLong();
        PotionScroll animation = new PotionScroll(time::get);
        animation.attach(content); animation.wheel(content, 10);
        Client client = mock(Client.class);
        for (int frame = 0; frame < frames; frame++)
        {
            time.addAndGet(milliseconds * 1_000_000L);
            animation.tick(client);
        }
        return scroll[0];
    }
}
