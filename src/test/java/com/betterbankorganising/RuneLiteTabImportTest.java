package com.betterbankorganising;

import java.util.*;
import java.util.stream.Collectors;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class RuneLiteTabImportTest
{
    private final Map<String, String> values = new LinkedHashMap<>();
    private final ConfigManager config = mock(ConfigManager.class);

    public RuneLiteTabImportTest()
    {
        when(config.getConfiguration(anyString(), anyString())).thenAnswer(i -> values.get(i.getArgument(0) + "." + i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i -> values.keySet().stream()
            .filter(key -> key.startsWith(i.getArgument(0))).collect(Collectors.toList()));
    }

    private RuneLiteTabImport.Result read() { return RuneLiteTabImport.read(config, Collections.emptySet()); }

    @Test public void listedOrderIsAuthoritativeAndStaleDataDoesNotResurrectTabs()
    {
        values.put("banktags.tagtabs", "tob,cox,tob");
        values.put("banktags.item_385", "cox,food");
        values.put("banktags.item_-3024", "tob,retired");
        values.put("banktags.icon_retired", "invalid"); values.put("banktags.layout_retired", "invalid");
        values.put("banktaglayouts.layout_retired", "invalid");
        values.put("banktags.item_broken", "retired");
        values.put("banktags.hidden_cox", "true"); values.put("banktags.useTabs", "false");
        values.put("banktags.someSetting", "junk"); values.put("other-profile.banktags.tagtabs", "other");
        RuneLiteTabImport.Result result = read();
        assertEquals(Arrays.asList("tob", "cox"), new ArrayList<>(result.data.tabs));
        assertEquals(result.data.tabs, result.data.tags.keySet());
        assertEquals(Collections.singletonList(385), result.data.tags.get("cox").tab.itemIds);
        assertEquals(Collections.singletonList(-3024), result.data.tags.get("tob").tab.itemIds);
        verify(config, never()).getConfiguration("banktags", "hidden_cox");
        verify(config, never()).getConfiguration("banktags", "icon_retired");
        verify(config, never()).getConfiguration("banktags", "layout_retired");
        verify(config, never()).getConfigurationKeys("banktags.");
        verify(config, never()).getConfigurationKeys("banktaglayouts.");
        verify(config, never()).setConfiguration(anyString(), anyString(), any());
    }

    @Test public void noTabListMeansNoImportEvenWithOrphanedItemsIconsAndLayouts()
    {
        values.put("banktags.item_385", "food"); values.put("banktags.icon_food", "385");
        values.put("banktaglayouts.layout_food", "385:0");
        assertTrue(read().data.tags.isEmpty());
        values.put("banktags.tagtabs", ""); assertEquals(0, read().activeTabs);
        verify(config, never()).getConfigurationKeys(anyString());
    }

    @Test public void coreLayoutWinsAndLegacyDisabledOrUnlistedLayoutsAreIgnored()
    {
        values.put("banktags.tagtabs", "cox,tob,food");
        values.put("banktags.layout_cox", "385,-1,385"); values.put("banktaglayouts.layout_cox", "invalid-old-layout");
        values.put("banktaglayouts.layout_tob", "3024:2,3024:5");
        values.put("banktaglayouts.layout_food", "DISABLED");
        BankTabImport.Data data = read().data;
        assertEquals(Integer.valueOf(385), data.tags.get("cox").tab.layout.get(2));
        assertFalse(data.tags.get("cox").tab.layout.containsKey(1));
        assertEquals(Integer.valueOf(3024), data.tags.get("tob").tab.layout.get(5));
        assertFalse(data.tags.get("food").layout);
        verify(config, never()).getConfiguration("banktaglayouts", "layout_cox");
    }

    @Test public void existingTabsAreSkippedBeforeReadingTheirOldSettings()
    {
        values.put("banktags.tagtabs", "cox,tob"); values.put("banktags.icon_cox", "invalid");
        values.put("banktags.layout_cox", "invalid"); values.put("banktags.item_bad", "cox");
        RuneLiteTabImport.Result result = RuneLiteTabImport.read(config, Collections.singleton("cox"));
        assertEquals(2, result.activeTabs); assertEquals(1, result.existingTabs);
        assertEquals(Collections.singleton("tob"), result.data.tabs);
        verify(config, never()).getConfiguration("banktags", "icon_cox");
        verify(config, never()).getConfiguration("banktags", "layout_cox");
    }

    @Test public void allExistingTabsIsNoOpWithoutEvenScanningMemberships()
    {
        values.put("banktags.tagtabs", "cox");
        RuneLiteTabImport.Result result = RuneLiteTabImport.read(config, Collections.singleton("cox"));
        assertEquals(1, result.existingTabs); assertTrue(result.data.tags.isEmpty());
        verify(config, never()).getConfigurationKeys(anyString());
    }

    @Test public void emptyCoreLayoutDoesNotReviveAnOldLegacyLayout()
    {
        values.put("banktags.tagtabs", "cox"); values.put("banktags.layout_cox", "");
        values.put("banktaglayouts.layout_cox", "385:20");
        BankTabImport.Entry entry = read().data.tags.get("cox");
        assertTrue(entry.layout); assertTrue(entry.tab.layout.isEmpty());
        values.put("banktags.layout_cox", "DISABLED");
        assertFalse(read().data.tags.get("cox").layout);
        verify(config, never()).getConfiguration("banktaglayouts", "layout_cox");
    }

    @Test public void rejectsMalformedDataForActiveTabsBeforeAnyWrites()
    {
        String[] bad = {"-3", "0", "385,broken", "385,"};
        for (String layout : bad)
        {
            values.put("banktags.tagtabs", "cox"); values.put("banktags.layout_cox", layout);
            try { read(); fail("Expected invalid layout rejection"); } catch (IllegalArgumentException expected) { }
        }
        verify(config, never()).setConfiguration(anyString(), anyString(), any());
    }

    @Test public void rejectsConflictingLegacySlotsAndOutOfBoundsPositions()
    {
        values.put("banktags.tagtabs", "cox");
        for (String layout : Arrays.asList("385:0,3024:0", "385:-1", "385:10001", "0:1"))
        {
            values.put("banktaglayouts.layout_cox", layout);
            try { read(); fail("Expected invalid legacy rejection"); } catch (IllegalArgumentException expected) { }
        }
    }

    @Test public void invalidOrReservedTabNamesCannotBecomeImportedWidgets()
    {
        for (String name : Arrays.asList("tagtabs", "<col=ff0000>cox</col>", "a/b", "a\nb\nc", "a:b"))
        {
            values.put("banktags.tagtabs", name);
            try { read(); fail("Expected invalid name rejection"); } catch (IllegalArgumentException expected) { }
        }
        verify(config, never()).setConfiguration(anyString(), anyString(), any());
    }
}
