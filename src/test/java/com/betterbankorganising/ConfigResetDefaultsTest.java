package com.betterbankorganising;

import com.google.gson.Gson;
import java.lang.reflect.Type;
import java.util.*;
import java.util.stream.Collectors;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ConfigResetDefaultsTest
{
    private final Map<String, String> values = new LinkedHashMap<>();
    private final ConfigManager manager = mock(ConfigManager.class, CALLS_REAL_METHODS);
    private final BankTagsConfig settings = new BankTagsConfig() {
        public void position(int value) { }
        public void tab(String value) { }
    };

    public ConfigResetDefaultsTest()
    {
        doAnswer(i -> values.get(i.getArgument(0) + "." + i.getArgument(1)))
            .when(manager).getConfiguration(anyString(), anyString());
        doAnswer(i -> values.keySet().stream().filter(key -> key.startsWith(i.getArgument(0))).collect(Collectors.toList()))
            .when(manager).getConfigurationKeys(anyString());
        doAnswer(i -> { values.remove(i.getArgument(0) + "." + i.getArgument(1)); return null; })
            .when(manager).unsetConfiguration(anyString(), anyString());
        doAnswer(i -> { values.put(i.getArgument(0) + "." + i.getArgument(1), i.getArgument(2)); return null; })
            .when(manager).setConfiguration(anyString(), anyString(), anyString());
        doAnswer(i -> {
            String raw = values.get(i.getArgument(0) + "." + i.getArgument(1));
            if (raw == null) return null;
            Class<?> type = (Class<?>)i.getArgument(2);
            try {
                if (type.isEnum()) return Enum.valueOf((Class)type, raw);
                if (type == boolean.class) return Boolean.valueOf(raw);
                if (type == int.class) return Integer.valueOf(raw);
                return raw;
            } catch (IllegalArgumentException invalid) { return null; }
        }).when(manager).getConfiguration(anyString(), anyString(), any(Type.class));
        // Exercise RuneLite's actual default-setting implementation, not a replacement implementation.
        doCallRealMethod().when(manager).setDefaultConfiguration(any(BankTagsConfig.class), anyBoolean());
    }

    @Test public void resetKeepsAllTabsDeletedButRestoresValuesNeededByNativeEnumWidgets()
    {
        manager.setDefaultConfiguration(settings, false);
        values.put(BankLibraryStore.ENGINE + ".tagtabs", "cox");
        values.put(BankLibraryStore.ENGINE + ".item_385", "cox");
        values.put("banktags.tagtabs", "cox");
        BankLibraryStore store = new BankLibraryStore(manager, new Gson()); store.capture();
        store.reset(); manager.setDefaultConfiguration(settings, false);
        // Native ConfigPanel calls Enum.valueOf with the raw stored value; it cannot use proxy defaults.
        assertEquals(ScreenshotButtonPosition.IN_BANK, Enum.valueOf(ScreenshotButtonPosition.class,
            manager.getConfiguration(BankLibraryStore.ENGINE, "screenshotButtonPosition")));
        assertEquals(DivinePotionOrder.SEPARATED_FIRST, Enum.valueOf(DivinePotionOrder.class,
            manager.getConfiguration(BankLibraryStore.ENGINE, "divinePotionOrder")));
        assertEquals(PotionStorageButtonPosition.SHOW, Enum.valueOf(PotionStorageButtonPosition.class,
            manager.getConfiguration(BankLibraryStore.ENGINE, "potionStorageButtonPosition")));
        assertTrue(store.names().isEmpty()); assertTrue(store.library.tabs.isEmpty());
        assertEquals("cox", values.get("banktags.tagtabs"));
    }

    @Test public void startupRepairFillsMissingOrInvalidSelectorsAndPreservesValidPreferences()
    {
        values.put(BankLibraryStore.ENGINE + ".screenshotButtonPosition", "INVALID_OLD_VALUE");
        values.put(BankLibraryStore.ENGINE + ".potionStorageButtonPosition", "LAST_IN_TABS");
        values.put(BankLibraryStore.ENGINE + ".smoothBankScrolling", "false");
        manager.setDefaultConfiguration(settings, false);
        assertEquals("IN_BANK", manager.getConfiguration(BankLibraryStore.ENGINE, "screenshotButtonPosition"));
        assertEquals("SHOW", manager.getConfiguration(BankLibraryStore.ENGINE, "potionStorageButtonPosition"));
        assertEquals("SEPARATED_FIRST", manager.getConfiguration(BankLibraryStore.ENGINE, "divinePotionOrder"));
        assertEquals("false", manager.getConfiguration(BankLibraryStore.ENGINE, "smoothBankScrolling"));
    }
}
