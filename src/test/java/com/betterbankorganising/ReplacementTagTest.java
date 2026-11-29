package com.betterbankorganising;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ReplacementTagTest
{
    @Test public void alternativePassesTabFilterWithoutCopyingOrChangingAnyTags() throws Exception
    {
        ConfigManager config = mock(ConfigManager.class);
        ItemManager items = mock(ItemManager.class);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        Constructor<TagManager> constructor = TagManager.class.getDeclaredConstructor(ItemManager.class, ConfigManager.class);
        constructor.setAccessible(true);
        TagManager tags = constructor.newInstance(items, config);
        BankTagsConfig settings = mock(BankTagsConfig.class);
        Field field = TagManager.class.getDeclaredField("replacements"); field.setAccessible(true);
        field.set(tags, new ItemReplacementRules(settings));
        net.runelite.api.Client client = mock(net.runelite.api.Client.class);
        net.runelite.api.ItemContainer bank = mock(net.runelite.api.ItemContainer.class);
        when(client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK)).thenReturn(bank);
        when(bank.count(4899)).thenReturn(1); when(bank.count(4902)).thenReturn(1); when(bank.count(12436)).thenReturn(1);
        Field clientField = TagManager.class.getDeclaredField("client"); clientField.setAccessible(true); clientField.set(tags, client);
        when(config.getConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, BetterBankOrganisingPlugin.ITEM_KEY_PREFIX + 4898)).thenReturn("cox");
        when(config.getConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, BetterBankOrganisingPlugin.ITEM_KEY_PREFIX + 6585)).thenReturn("cox");
        assertFalse(tags.findTag(4899, "cox"));
        assertFalse(tags.findTag(12436, "cox"));
        when(settings.barrowsAndMoons()).thenReturn(true);
        assertTrue(tags.findTag(4899, "cox"));
        assertFalse(tags.findTag(4902, "cox"));
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertTrue(tags.findTag(12436, "cox"));
        assertFalse(tags.findTag(23640, "cox"));
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
        verify(config, never()).unsetConfiguration(anyString(), anyString());
    }
}
