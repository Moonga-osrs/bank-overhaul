package com.betterbankorganising.tabs;

import java.util.*;
import net.runelite.api.Client;
import net.runelite.api.SpritePixels;
import net.runelite.client.callback.ClientThread;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class TabSpriteRegistryTest
{
    private final Client client = mock(Client.class);
    private final ClientThread thread = mock(ClientThread.class);
    private final Map<Integer, SpritePixels> overrides = new HashMap<>();
    private final List<Runnable> queued = new ArrayList<>();
    private final TabSpriteRegistry registry = new TabSpriteRegistry(client, thread);

    @Before public void setup()
    {
        when(client.getSpriteOverrides()).thenReturn(overrides);
        when(client.createSpritePixels(any(int[].class), anyInt(), anyInt())).thenAnswer(i -> mock(SpritePixels.class));
        doAnswer(i -> { queued.add(i.getArgument(0)); return null; }).when(thread).invokeLater(any(Runnable.class));
    }

    private void drain() { while (!queued.isEmpty()) queued.remove(0).run(); }

    @After public void cleanup()
    {
        registry.unregister(); drain();
        for (TabSprites sprite : TabSprites.values()) sprite.useSpriteId(sprite.preferredSpriteId());
    }

    @Test public void skipsOccupiedKeysAndLeavesAllForeignImagesUntouched()
    {
        for (TabSprites sprite : TabSprites.values()) overrides.put(sprite.preferredSpriteId(), mock(SpritePixels.class));
        for (int id = -201; id >= -205; id--) overrides.put(id, mock(SpritePixels.class));
        Map<Integer, SpritePixels> foreign = new HashMap<>(overrides);
        registry.register(); drain();
        Set<Integer> actual = new HashSet<>();
        for (TabSprites sprite : TabSprites.values())
        {
            assertTrue(actual.add(sprite.getSpriteId()));
            assertFalse(foreign.containsKey(sprite.getSpriteId()));
            assertNotNull(overrides.get(sprite.getSpriteId()));
        }
        foreign.forEach((id, image) -> assertSame(image, overrides.get(id)));
        registry.unregister(); drain(); assertEquals(foreign, overrides);
    }

    @Test public void cleanupDoesNotRemoveAnImageAnotherPluginReplaced()
    {
        registry.register(); drain();
        int id = TabSprites.NEW_TAB.getSpriteId();
        SpritePixels foreign = mock(SpritePixels.class); overrides.put(id, foreign);
        registry.unregister(); drain();
        assertEquals(Collections.singletonMap(id, foreign), overrides);
    }

    @Test public void stopBeforeQueuedRegistrationCannotInstallAnythingLater()
    {
        registry.register(); registry.unregister(); drain();
        assertTrue(overrides.isEmpty());
        verify(client, never()).createSpritePixels(any(int[].class), anyInt(), anyInt());
    }

    @Test public void oldCleanupCannotDeleteAReplacementRegistrationEvenWhenExecutedLast()
    {
        registry.register(); drain();
        registry.unregister(); registry.register();
        queued.remove(queued.size() - 1).run();
        Map<Integer, SpritePixels> current = new HashMap<>();
        for (TabSprites sprite : TabSprites.values()) current.put(sprite.getSpriteId(), overrides.get(sprite.getSpriteId()));
        drain(); assertEquals(current, overrides);
        registry.unregister(); drain(); assertTrue(overrides.isEmpty());
    }

    @Test public void failedImageLoadingDoesNotPartiallyReplaceTheGlobalRegistry()
    {
        SpritePixels foreign = mock(SpritePixels.class); overrides.put(-205, foreign);
        int[] count = {0};
        when(client.createSpritePixels(any(int[].class), anyInt(), anyInt())).thenAnswer(i -> {
            if (++count[0] == 3) throw new IllegalStateException("Synthetic conversion failure");
            return mock(SpritePixels.class);
        });
        registry.register();
        try { drain(); fail("Expected failed conversion"); } catch (IllegalStateException expected) { }
        assertEquals(Collections.singletonMap(-205, foreign), overrides);
    }
}
