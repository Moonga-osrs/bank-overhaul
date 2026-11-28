package com.betterbankorganising.tabs;

import java.util.Arrays;
import java.util.TreeSet;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.ConfigProfile;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionDislikesTest
{
    @Test public void preferencesPersistToggleAndIgnoreMalformedEntries()
    {
        ConfigManager config = mock(ConfigManager.class);
        String[] raw = {"20,bad,-1,10,20"};
        when(config.getConfiguration(PotionDislikes.GROUP, PotionDislikes.KEY)).thenAnswer(i -> raw[0]);
        doAnswer(i -> {raw[0] = i.getArgument(2); return null;}).when(config).setConfiguration(eq(PotionDislikes.GROUP), eq(PotionDislikes.KEY), anyString());
        PotionDislikes preferences = new PotionDislikes(config);
        assertEquals(new TreeSet<>(Arrays.asList(10, 20)), preferences.read());
        assertTrue(preferences.toggle(30, preferences.scope()));
        assertEquals("10,20,30", raw[0]);
        assertTrue(new PotionDislikes(config).read().contains(30));
        assertTrue(preferences.toggle(20, preferences.scope()));
        assertEquals("10,30", raw[0]);
        assertFalse(preferences.toggle(-1, preferences.scope()));
    }

    @Test public void queuedToggleCannotWriteIntoAnotherProfileOrAccount()
    {
        ConfigManager config = mock(ConfigManager.class);
        ConfigProfile profile = mock(ConfigProfile.class);
        when(config.getProfile()).thenReturn(profile);
        when(profile.getId()).thenReturn(1L);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        PotionDislikes preferences = new PotionDislikes(config);
        PotionDislikes.Scope first = preferences.scope();
        when(profile.getId()).thenReturn(2L);
        assertFalse(preferences.toggle(30, first));
        when(profile.getId()).thenReturn(1L);
        when(config.getRSProfileKey()).thenReturn("synthetic-b");
        assertFalse(preferences.toggle(30, first));
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
    }
}
