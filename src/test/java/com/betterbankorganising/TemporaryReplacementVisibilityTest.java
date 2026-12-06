package com.betterbankorganising;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class TemporaryReplacementVisibilityTest
{
    private final ConfigManager config = mock(ConfigManager.class);
    private final ItemManager items = mock(ItemManager.class);
    private final Client client = mock(Client.class);
    private final ItemContainer bank = mock(ItemContainer.class);
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final Map<Integer, String> memberships = new HashMap<>();
    private final Map<Integer, Integer> owned = new HashMap<>();
    private final TagManager tags;

    public TemporaryReplacementVisibilityTest() throws Exception
    {
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(bank.count(anyInt())).thenAnswer(i -> owned.getOrDefault(i.getArgument(0), 0));
        when(config.getConfiguration(eq(BetterBankOrganisingPlugin.CONFIG_GROUP), anyString())).thenAnswer(i -> {
            String key = i.getArgument(1);
            if (!key.startsWith(BetterBankOrganisingPlugin.ITEM_KEY_PREFIX)) return null;
            return memberships.get(Integer.valueOf(key.substring(BetterBankOrganisingPlugin.ITEM_KEY_PREFIX.length())));
        });
        Constructor<TagManager> constructor = TagManager.class.getDeclaredConstructor(ItemManager.class, ConfigManager.class);
        constructor.setAccessible(true); tags = constructor.newInstance(items, config);
        Field rules = TagManager.class.getDeclaredField("replacements"); rules.setAccessible(true);
        rules.set(tags, new ItemReplacementRules(settings));
        Field clientField = TagManager.class.getDeclaredField("client"); clientField.setAccessible(true); clientField.set(tags, client);
    }

    private void assertNoWrites()
    {
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
        verify(config, never()).unsetConfiguration(anyString(), anyString());
    }

    @Test public void removingExactTagCannotKeepAnItemVisibleThroughAnotherTabWithTheSamePrefix() throws Exception
    {
        memberships.put(385,"tfa,tfa old");
        // Use the real plugin filter rather than just the tag storage helper.
        BetterBankOrganisingPlugin plugin=new BetterBankOrganisingPlugin();
        Field f=BetterBankOrganisingPlugin.class.getDeclaredField("tagManager"); f.setAccessible(true); f.set(plugin,tags);
        f=BetterBankOrganisingPlugin.class.getDeclaredField("tabInterface"); f.setAccessible(true); f.set(plugin,mock(com.betterbankorganising.tabs.TabInterface.class));
        plugin.openTag("tfa",null); assertTrue(plugin.getActiveBankTag().contains(385));
        // This fixture is deliberately read-only; simulate the result of removing TFA.
        memberships.put(385,"tfa old");
        assertFalse(plugin.getActiveBankTag().contains(385));
        assertTrue(tags.findTag(385,"tfa")); // Free-text prefix search remains available.
    }

    @Test public void replacementRequestIgnoresDirectMembershipOfAnotherPrefixTab()
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        memberships.put(21021,"tfa"); memberships.put(24666,"tfa old"); owned.put(24666,1);
        assertEquals(21021,tags.requestedItemFor(24666,"tfa"));
        assertTrue(tags.findTagExact(24666,"tfa"));
        memberships.put(21021,"other");
        assertFalse(tags.findTagExact(24666,"tfa")); assertTrue(tags.findTagExact(24666,"tfa old"));
        assertNoWrites();
    }

    @Test public void normalAndTwistedResolveIntoTheSameRequestWithoutExtraVariants()
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        memberships.put(21021, "cox"); owned.put(24666, 1);
        assertTrue(tags.findTag(24666, "cox")); assertFalse(tags.findTag(21021, "cox"));
        assertEquals(21021, tags.requestedItemFor(24666, "cox"));
        owned.put(21021, 1);
        assertTrue(tags.findTag(21021, "cox")); assertFalse(tags.findTag(24666, "cox"));
        memberships.clear(); memberships.put(24666, "cox"); owned.remove(24666);
        assertTrue(tags.findTag(21021, "cox")); assertFalse(tags.findTag(24666, "cox"));
        assertEquals(24666, tags.requestedItemFor(21021, "cox"));
        assertNoWrites();
    }

    @Test public void upgradePathShowsOneOwnedStepAndSupportsHighestToLowestFallback()
    {
        when(settings.upgradePath()).thenReturn(true);
        memberships.put(19553, "cox"); owned.put(20366, 1); owned.put(29801, 1); owned.put(29804, 1);
        assertTrue(tags.findTag(20366, "cox")); assertFalse(tags.findTag(29801, "cox")); assertFalse(tags.findTag(29804, "cox"));
        assertEquals(19553, tags.requestedItemFor(20366, "cox"));
        memberships.clear(); memberships.put(29804, "cox"); owned.clear(); owned.put(19553, 1);
        assertTrue(tags.findTag(19553, "cox")); assertEquals(29804, tags.requestedItemFor(19553, "cox"));
        assertNoWrites();
    }

    @Test public void missingItemsKeepOriginalPlaceholderAndTurningOffRemovesTemporaryVisibility()
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        memberships.put(24666, "cox");
        assertTrue(tags.findTag(24666, "cox")); assertFalse(tags.findTag(21021, "cox"));
        owned.put(21021, 1); assertTrue(tags.findTag(21021, "cox"));
        when(settings.cosmeticReplacements()).thenReturn(false);
        assertFalse(tags.findTag(21021, "cox")); assertTrue(tags.findTag(24666, "cox"));
        assertEquals("cox", memberships.get(24666)); assertNoWrites();
    }

    @Test public void damnedFullIsTemporaryAndTheNormalAmuletReturnsWhenOwnedAgain()
    {
        memberships.put(12853, "cox"); owned.put(12851, 1);
        assertFalse(tags.findTag(12851, "cox"));
        when(settings.iDoHaveIt()).thenReturn(true);
        assertTrue(tags.findTag(12851, "cox")); assertFalse(tags.findTag(12853, "cox"));
        assertEquals(12853, tags.requestedItemFor(12851, "cox"));
        owned.put(12853, 1);
        assertTrue(tags.findTag(12853, "cox")); assertFalse(tags.findTag(12851, "cox"));
        memberships.clear(); memberships.put(12851, "cox"); owned.remove(12851);
        assertTrue(tags.findTag(12853, "cox")); assertEquals(12851, tags.requestedItemFor(12853, "cox"));
        when(settings.iDoHaveIt()).thenReturn(false);
        assertFalse(tags.findTag(12853, "cox")); assertTrue(tags.findTag(12851, "cox"));
        assertNoWrites();
    }

    @Test public void imbueOriginUsesOneTemporaryItemAndRestoresItsOriginalMembership()
    {
        memberships.put(11773, "cox"); owned.put(25264,1); owned.put(26770,1);
        assertFalse(tags.findTag(25264, "cox"));
        when(settings.iDoHaveIt()).thenReturn(true);
        assertTrue(tags.findTag(25264, "cox")); assertFalse(tags.findTag(26770, "cox"));
        assertFalse(tags.findTag(11773, "cox")); assertEquals(11773, tags.requestedItemFor(25264, "cox"));
        owned.put(11773,1); assertTrue(tags.findTag(11773, "cox")); assertFalse(tags.findTag(25264, "cox"));
        memberships.clear(); memberships.put(25264, "cox"); owned.clear(); owned.put(11773,1);
        assertTrue(tags.findTag(11773, "cox")); assertEquals(25264, tags.requestedItemFor(11773, "cox"));
        assertNoWrites();
    }
}
