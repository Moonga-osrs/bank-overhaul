package com.betterbankorganising;

import com.betterbankorganising.tabs.TabSprites;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionSourceControlTest
{
    @Test public void legacySourceMigratesOnceAndOnlyTheBooleanRemainsAuthoritative()
    {
        for (String legacy : new String[]{"BANK", "POTION_STORAGE"})
        {
            ConfigManager config = mock(ConfigManager.class);
            java.util.Map<String, String> values = new java.util.HashMap<>(); values.put("potionSource", legacy); values.put("potionSourceFallback", "true");
            when(config.getConfiguration(anyString(), anyString())).thenAnswer(i -> values.get(i.getArgument(1)));
            doAnswer(i -> {values.put(i.getArgument(1), i.getArgument(2).toString()); return null;}).when(config).setConfiguration(anyString(), anyString(), any(Object.class));
            doAnswer(i -> {values.remove(i.getArgument(1)); return null;}).when(config).unsetConfiguration(anyString(), anyString());
            PotionSourceControl control = new PotionSourceControl(mock(Client.class), mock(BankTagsConfig.class), config, mock(BankSearch.class));
            control.migratePreference(); assertEquals(Boolean.toString(legacy.equals("POTION_STORAGE")), values.get("takeFromStorage"));
            assertFalse(values.containsKey("potionSource")); assertFalse(values.containsKey("potionSourceFallback"));
            values.put("takeFromStorage", "true"); control.migratePreference(); assertEquals("true", values.get("takeFromStorage"));
        }
    }

    @Test public void localToggleChangesPreferenceWithoutOpeningStorageAndRejectsStaleInput()
    {
        Client client = mock(Client.class);
        BankTagsConfig preferences = mock(BankTagsConfig.class);
        ConfigManager config = mock(ConfigManager.class);
        BankSearch search = mock(BankSearch.class);
        PotionSourceControl control = new PotionSourceControl(client, preferences, config, search);
        Widget root = mock(Widget.class), button = mock(Widget.class), mark = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(mock(Widget.class));
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(button);
        when(root.createChild(anyInt(), anyInt())).thenReturn(mark);
        when(root.getChild(0)).thenReturn(mark);
        when(root.getCanvasLocation()).thenReturn(new Point(100, 50));
        when(button.getCanvasLocation()).thenReturn(new Point(120, 450)); when(button.getWidth()).thenReturn(36);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        boolean[] source = {false};
        when(preferences.takeFromStorage()).thenAnswer(i -> source[0]);
        doAnswer(i -> {source[0] = i.getArgument(2); return null;}).when(config)
            .setConfiguration(eq(BetterBankOrganisingPlugin.CONFIG_GROUP), eq("takeFromStorage"), any(Object.class));
        MenuEntry custom = mock(MenuEntry.class, RETURNS_SELF);
        int[] token = {0}; String[] option = {null};
        when(custom.getIdentifier()).thenAnswer(i -> token[0]); when(custom.getOption()).thenAnswer(i -> option[0]);
        when(custom.getType()).thenReturn(MenuAction.RUNELITE);
        when(custom.getParam1()).thenReturn(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        doAnswer(i -> {token[0] = i.getArgument(0); return custom;}).when(custom).setIdentifier(anyInt());
        doAnswer(i -> {option[0] = i.getArgument(0); return custom;}).when(custom).setOption(anyString());
        when(client.createMenuEntry(-2)).thenReturn(custom);
        MenuEntry nativeEntry = mock(MenuEntry.class);
        when(nativeEntry.getParam1()).thenReturn(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        when(nativeEntry.getIdentifier()).thenReturn(1); when(nativeEntry.getType()).thenReturn(MenuAction.CC_OP);
        EventBus events = new EventBus(); events.register(control);
        events.post(new BeforeRender()); verify(mark).setSpriteId(TabSprites.POTION_SOURCE_CLOSED.getSpriteId());
        MenuOptionClicked nativeClick = new MenuOptionClicked(nativeEntry); events.post(nativeClick);
        assertFalse(nativeClick.isConsumed());
        events.post(new MenuEntryAdded(nativeEntry)); assertEquals(PotionSourceControl.OPEN, option[0]);
        MenuEntry foreign = mock(MenuEntry.class);
        when(foreign.getParam1()).thenReturn(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        when(foreign.getIdentifier()).thenReturn(token[0]); when(foreign.getType()).thenReturn(MenuAction.RUNELITE);
        when(foreign.getOption()).thenReturn(option[0]);
        MenuOptionClicked unrelated = new MenuOptionClicked(foreign); events.post(unrelated);
        assertFalse(unrelated.isConsumed()); assertFalse(source[0]);
        MenuOptionClicked open = new MenuOptionClicked(custom); events.post(open);
        assertTrue(open.isConsumed()); assertTrue(source[0]);
        events.post(new ClientTick()); verify(search).layoutBank();
        events.post(new BeforeRender()); verify(mark).setSpriteId(TabSprites.POTION_SOURCE_OPEN.getSpriteId());
        events.post(new MenuEntryAdded(nativeEntry)); assertEquals(PotionSourceControl.CLOSE, option[0]);
        when(config.getRSProfileKey()).thenReturn("synthetic-b");
        events.post(new MenuOptionClicked(custom)); assertTrue(source[0]);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(mock(Widget.class));
        events.post(new MenuOptionClicked(custom)); assertTrue(source[0]);
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(button);
        events.post(new MenuOptionClicked(custom)); assertFalse(source[0]);
        // A settings-page edit uses the exact same key and is reflected back in the bank marker.
        config.setConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "takeFromStorage", true);
        net.runelite.client.events.ConfigChanged changed = mock(net.runelite.client.events.ConfigChanged.class);
        when(changed.getGroup()).thenReturn(BetterBankOrganisingPlugin.CONFIG_GROUP); when(changed.getKey()).thenReturn("takeFromStorage");
        events.post(changed); events.post(new ClientTick()); events.post(new BeforeRender());
        verify(mark, times(2)).setSpriteId(TabSprites.POTION_SOURCE_OPEN.getSpriteId());
        verify(search, times(2)).layoutBank();
        verify(config).setConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "takeFromStorage", false);
        control.restore(); verify(mark, atLeastOnce()).setHidden(true);
        events.unregister(control);
    }
}
