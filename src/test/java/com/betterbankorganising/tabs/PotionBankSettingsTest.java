package com.betterbankorganising.tabs;

import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class PotionBankSettingsTest
{
    @Test public void tabContentsCarryAssignmentsAndOrdersThroughSwapAndDeletion()
    {
        ConfigManager config = mock(ConfigManager.class); PotionDislikes scopes = mock(PotionDislikes.class);
        PotionDislikes.Scope scope = new PotionDislikes.Scope(1, "a"); when(scopes.scope()).thenReturn(scope);
        when(config.getRSProfileKey()).thenReturn("a"); java.util.Map<String, String> values = new java.util.HashMap<>();
        when(config.getRSProfileConfiguration(anyString(), anyString())).thenAnswer(i -> values.get(i.getArgument(1)));
        doAnswer(i -> {values.put(i.getArgument(1), i.getArgument(2)); return null;}).when(config).setRSProfileConfiguration(anyString(), anyString(), anyString());
        values.put("bankPotions", "500:1,501:2"); values.put("potionPlacementTab1", "p500:b100,b100:p500");
        values.put("potionPlacementTab2", "p501:b200,b200:p501");
        PotionBankSettings settings = new PotionBankSettings(config, scopes);
        settings.reconcileTabs(PotionTabIdentity.parse("0:;1:100;2:200"), scope);
        settings.reconcileTabs(PotionTabIdentity.parse("0:;1:200;2:100"), scope);
        assertEquals(Integer.valueOf(2), settings.read().get(500)); assertEquals(Integer.valueOf(1), settings.read().get(501));
        assertEquals("b100", settings.placements(2).get("p500")); assertEquals("b200", settings.placements(1).get("p501"));
        settings.reconcileTabs(PotionTabIdentity.parse("0:;1:100"), scope);
        assertEquals(Integer.valueOf(1), settings.read().get(500)); assertEquals(Integer.valueOf(0), settings.read().get(501));
        assertEquals("b100", settings.placements(1).get("p500")); assertTrue(settings.placements(2).isEmpty());
        settings.assign(500, 0, scope); assertTrue(settings.placements(1).isEmpty());
        java.util.Map<Integer, Integer> saved = settings.read(); when(scopes.scope()).thenReturn(new PotionDislikes.Scope(1, "b"));
        settings.reconcileTabs(PotionTabIdentity.parse("0:;1:999"), scope); assertEquals(saved, settings.read());
    }

    @Test public void tabAssignmentsAndOrdersPersistWithoutLeakingAcrossTabsOrAccounts()
    {
        ConfigManager config = mock(ConfigManager.class); PotionDislikes scopes = mock(PotionDislikes.class);
        PotionDislikes.Scope scope = new PotionDislikes.Scope(1, "a");
        when(scopes.scope()).thenReturn(scope); when(config.getRSProfileKey()).thenReturn("a");
        java.util.Map<String, String> values = new java.util.HashMap<>();
        when(config.getRSProfileConfiguration(anyString(), anyString())).thenAnswer(i -> values.get(i.getArgument(1)));
        doAnswer(i -> {values.put(i.getArgument(1), i.getArgument(2)); return null;}).when(config).setRSProfileConfiguration(anyString(), anyString(), anyString());
        PotionBankSettings settings = new PotionBankSettings(config, scopes);
        assertTrue(settings.assign(500, 2, scope)); assertEquals(Integer.valueOf(2), settings.read().get(500));
        assertTrue(settings.select(500, true, scope)); assertEquals(Integer.valueOf(2), settings.read().get(500));
        assertTrue(settings.move("p500", "b385", java.util.Arrays.asList("p500", "b385"), true, 2, scope));
        assertTrue(settings.placements().isEmpty()); assertEquals("b385", settings.placements(2).get("p500"));
        assertEquals(Integer.valueOf(2), new PotionBankSettings(config, scopes).read().get(500));
        when(scopes.scope()).thenReturn(new PotionDislikes.Scope(1, "b"));
        assertFalse(settings.assign(500, 1, scope)); assertEquals(Integer.valueOf(2), settings.read().get(500));
        assertFalse(settings.assign(500, 10, scope));
    }

    @Test public void placementPersistenceIsAccountScopedAndRejectsStaleProfileDrags()
    {
        ConfigManager config = mock(ConfigManager.class); PotionDislikes scopes = mock(PotionDislikes.class);
        PotionDislikes.Scope a = new PotionDislikes.Scope(1, "a"), b = new PotionDislikes.Scope(1, "b");
        when(scopes.scope()).thenReturn(a); when(config.getRSProfileKey()).thenReturn("a");
        java.util.Map<String, String> saved = new java.util.HashMap<>();
        when(config.getRSProfileConfiguration(anyString(), eq("potionPlacement"))).thenAnswer(i -> saved.get(config.getRSProfileKey()));
        doAnswer(i -> {saved.put(config.getRSProfileKey(), i.getArgument(2)); return null;})
            .when(config).setRSProfileConfiguration(anyString(), eq("potionPlacement"), anyString());
        PotionBankSettings settings = new PotionBankSettings(config, scopes);
        assertTrue(settings.move("p500", "b385", java.util.Arrays.asList("p500", "b385"), false, a));
        assertEquals("b385", new PotionBankSettings(config, scopes).placements().get("p500"));
        when(scopes.scope()).thenReturn(b); when(config.getRSProfileKey()).thenReturn("b");
        assertTrue(settings.placements().isEmpty());
        assertFalse(settings.move("p500", "b385", java.util.Arrays.asList("p500", "b385"), false, a));
        assertFalse(saved.containsKey("b"));
        when(scopes.scope()).thenReturn(new PotionDislikes.Scope(2, "a")); when(config.getRSProfileKey()).thenReturn("a");
        assertFalse(settings.move("p500", "b385", java.util.Arrays.asList("p500", "b385"), false, a));
        assertEquals("b385", settings.placements().get("p500"));
    }
    @Test public void selectionsPersistPerAccountInTheMainTab()
    {
        ConfigManager config = mock(ConfigManager.class);
        PotionDislikes scopes = mock(PotionDislikes.class);
        PotionDislikes.Scope a = new PotionDislikes.Scope(1, "synthetic-a"), b = new PotionDislikes.Scope(1, "synthetic-b");
        when(scopes.scope()).thenReturn(a);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        String[] raw = {""};
        when(config.getRSProfileConfiguration(anyString(), eq(PotionBankSettings.KEY))).thenAnswer(i -> raw[0]);
        doAnswer(i -> {raw[0] = i.getArgument(2); return null;}).when(config).setRSProfileConfiguration(anyString(), eq(PotionBankSettings.KEY), anyString());
        PotionBankSettings settings = new PotionBankSettings(config, scopes);
        assertTrue(settings.select(1000, true, a));
        assertEquals(Integer.valueOf(0), settings.read().get(1000));
        assertEquals(1000, settings.pendingReveal());
        assertEquals(settings.read(), new PotionBankSettings(config, scopes).read());
        when(scopes.scope()).thenReturn(b);
        assertEquals(-1, settings.pendingReveal());
        assertFalse(settings.select(2000, true, a));
        assertFalse(settings.isCurrent(a));
        when(scopes.scope()).thenReturn(a);
        assertTrue(settings.select(1000, false, a));
        assertTrue(settings.read().isEmpty());
        assertEquals(-1, settings.pendingReveal());
        when(config.getRSProfileKey()).thenReturn(null);
        assertTrue(settings.read().isEmpty());
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
    }
}
