package com.betterbankorganising.tabs;

import com.betterbankorganising.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ArmourReplacementLayoutTest
{
    private final Client client = mock(Client.class);
    private final ItemManager items = mock(ItemManager.class);
    private final ConfigManager config = mock(ConfigManager.class);
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final ItemContainer bank = mock(ItemContainer.class);
    private final LayoutManager manager = new LayoutManager(client, items, mock(BetterBankOrganisingPlugin.class), mock(ChatboxPanelManager.class),
        mock(BankSearch.class), mock(ChatMessageManager.class), mock(PotionStorage.class), mock(EventBus.class), config);

    public ArmourReplacementLayoutTest() throws Exception
    {
        when(settings.barrowsAndMoons()).thenReturn(true);
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        Field field = LayoutManager.class.getDeclaredField("replacements"); field.setAccessible(true);
        field.set(manager, new ItemReplacementRules(settings));
    }

    @Test public void replacementPrefers75Then50Then25ThenNewThenBroken() throws Exception
    {
        LinkedHashSet<Integer> available = new LinkedHashSet<>(Arrays.asList(4902, 4722, 4901, 4900, 4899));
        for (int id : available) when(bank.count(id)).thenReturn(1);
        for (int expected : new int[]{4899, 4900, 4901, 4722, 4902})
        {
            assertEquals(expected, manager.matchReplacement(available, 4898));
            available.remove(expected);
        }
        assertEquals(-1, manager.matchReplacement(available, 4898));
        when(bank.count(4899)).thenReturn(0);
        assertEquals(-1, manager.matchReplacement(new LinkedHashSet<>(Arrays.asList(4899)), 4898));
    }

    @Test public void fullLayoutUsesOneSlotKeepsSavedRequestAndDoesNotAppendOtherStates() throws Exception
    {
        int[] present = {4899, 4900, 4722};
        Widget parent = mock(Widget.class);
        Widget[] children = {mock(Widget.class), mock(Widget.class), mock(Widget.class)};
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(bank.size()).thenReturn(3);
        ItemComposition definition = mock(ItemComposition.class);
        when(definition.getName()).thenReturn("Dharok's platelegs");
        when(definition.getPlaceholderId()).thenReturn(-1); when(definition.getPlaceholderTemplateId()).thenReturn(-1);
        when(items.getItemComposition(anyInt())).thenReturn(definition);
        when(client.getItemDefinition(anyInt())).thenReturn(definition);
        for (int i = 0; i < present.length; i++)
        {
            when(parent.getChild(i)).thenReturn(children[i]);
            when(children[i].getItemId()).thenReturn(present[i]);
            when(children[i].getOriginalHeight()).thenReturn(32);
            when(bank.count(present[i])).thenReturn(1);
        }
        Layout layout = new Layout("cox", new int[]{4898});
        Method apply = LayoutManager.class.getDeclaredMethod("layout", Layout.class); apply.setAccessible(true);
        apply.invoke(manager, layout);
        verify(children[0]).setItemId(4899);
        verify(children[1]).setItemId(-1); verify(children[2]).setItemId(-1);
        assertArrayEquals(new int[]{4898}, layout.getLayout());
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
    }

    @Test public void emptyOriginalPlaceholderDoesNotBlockOrAppendBesideTheOwned75State() throws Exception
    {
        Widget parent = mock(Widget.class), first = mock(Widget.class), second = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(parent.getChild(0)).thenReturn(first); when(parent.getChild(1)).thenReturn(second);
        when(first.getItemId()).thenReturn(14898); when(second.getItemId()).thenReturn(4899);
        when(first.getOriginalHeight()).thenReturn(32); when(second.getOriginalHeight()).thenReturn(32);
        when(items.canonicalize(14898)).thenReturn(4898);
        when(bank.size()).thenReturn(2); when(bank.count(4899)).thenReturn(1);
        ItemComposition original = mock(ItemComposition.class), actual = mock(ItemComposition.class);
        when(original.getPlaceholderId()).thenReturn(14898); when(original.getPlaceholderTemplateId()).thenReturn(-1);
        when(actual.getPlaceholderId()).thenReturn(-1); when(actual.getPlaceholderTemplateId()).thenReturn(-1);
        when(actual.getName()).thenReturn("Dharok's platelegs 75");
        when(items.getItemComposition(anyInt())).thenReturn(original);
        when(client.getItemDefinition(anyInt())).thenReturn(actual);
        Layout layout = new Layout("cox", new int[]{4898});
        Method apply = LayoutManager.class.getDeclaredMethod("layout", Layout.class); apply.setAccessible(true);
        apply.invoke(manager, layout);
        verify(first).setItemId(4899); verify(second).setItemId(-1);
        assertArrayEquals(new int[]{4898}, layout.getLayout());
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
    }

    @Test public void ancestralAppearanceUsesExactSameSlotInEitherDirectionWithoutSavingChanges() throws Exception
    {
        when(settings.cosmeticReplacements()).thenReturn(true);
        assertTemporarySlot(21021, 24666);
        assertTemporarySlot(24666, 21021);
        assertTemporarySlot(24666, 24666);
    }

    @Test public void upgradeStepsUseSameSlotAndActualWithdrawalItemInEitherDirection() throws Exception
    {
        when(settings.cosmeticReplacements()).thenReturn(true); when(settings.upgradePath()).thenReturn(true);
        assertTemporarySlot(23444, 31106);
        assertTemporarySlot(31106, 19544);
        assertTemporarySlot(19547, 33639);
        assertTemporarySlot(29804, 19553);
    }

    @Test public void damnedFullAndUsedKeepTheSavedSlotAndWithdrawTheDisplayedItem() throws Exception
    {
        when(settings.iDoHaveIt()).thenReturn(true);
        assertTemporarySlot(12853, 12851);
        assertTemporarySlot(12851, 12853);
    }

    @Test public void imbuedOriginsAndMaxCapePathsKeepTheSavedSlotAndWithdrawActualItems() throws Exception
    {
        when(settings.iDoHaveIt()).thenReturn(true); when(settings.upgradePath()).thenReturn(true);
        assertTemporarySlot(11773,25264); assertTemporarySlot(26770,11773);
        assertTemporarySlot(6570,13329); assertTemporarySlot(13329,6570);
        assertTemporarySlot(28951,28955); assertTemporarySlot(28955,28902); assertTemporarySlot(28902,28951);
    }

    private void assertTemporarySlot(int requested, int present) throws Exception
    {
        Widget parent = mock(Widget.class); Widget[] cells = {mock(Widget.class), mock(Widget.class), mock(Widget.class), mock(Widget.class)};
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(bank.size()).thenReturn(1); when(bank.count(present)).thenReturn(1);
        ItemComposition def = mock(ItemComposition.class);
        when(def.getName()).thenReturn("Equipment"); when(def.getPlaceholderId()).thenReturn(-1); when(def.getPlaceholderTemplateId()).thenReturn(-1);
        when(items.getItemComposition(anyInt())).thenReturn(def); when(client.getItemDefinition(anyInt())).thenReturn(def);
        for (int i = 0; i < cells.length; i++) { when(parent.getChild(i)).thenReturn(cells[i]); when(cells[i].getOriginalHeight()).thenReturn(32); }
        when(cells[0].getItemId()).thenReturn(present);
        Layout layout = new Layout("cox", new int[]{-1, 385, -1, requested});
        Method apply = LayoutManager.class.getDeclaredMethod("layout", Layout.class); apply.setAccessible(true); apply.invoke(manager, layout);
        verify(cells[3]).setItemId(present); verify(cells[0]).setItemId(-1);
        assertArrayEquals(new int[]{-1, 385, -1, requested}, layout.getLayout());
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());

        Field pluginField = LayoutManager.class.getDeclaredField("plugin"); pluginField.setAccessible(true);
        BetterBankOrganisingPlugin plugin = (BetterBankOrganisingPlugin) pluginField.get(manager);
        when(plugin.getActiveLayout()).thenReturn(layout); when(cells[3].getItemId()).thenReturn(present);
        when(bank.find(present)).thenReturn(37);
        MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF);
        when(entry.getType()).thenReturn(MenuAction.CC_OP); when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
        when(entry.getParam0()).thenReturn(3); when(entry.getWidget()).thenReturn(cells[3]); when(entry.getItemId()).thenReturn(present);
        manager.onMenuOptionClicked(new net.runelite.api.events.MenuOptionClicked(entry));
        verify(entry).setParam0(37);
    }
}
