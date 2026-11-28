package com.betterbankorganising.tabs;

import com.betterbankorganising.BetterBankOrganisingPlugin;
import java.util.*;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionBankViewTest
{
    private final Client client = mock(Client.class);
    private final ItemManager items = mock(ItemManager.class);
    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final PotionStorage storage = mock(PotionStorage.class);
    private final PotionBankSettings settings = mock(PotionBankSettings.class);
    private final PotionBankView view = new PotionBankView(client, items, plugin, storage, settings);
    private final Widget parent = mock(Widget.class);
    private final ItemContainer bank = mock(ItemContainer.class);
    private final List<Widget> children = new ArrayList<>();
    private final Potion potion = new Potion();
    private final PotionDislikes.Scope scope = new PotionDislikes.Scope(1, "synthetic");

    @Before public void setup()
    {
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(client.getItemContainer(InventoryID.BANK)).thenReturn(bank);
        when(bank.find(anyInt())).thenReturn(-1);
        when(bank.getItems()).thenReturn(new Item[0]);
        when(parent.getChildren()).thenAnswer(i -> children.toArray(new Widget[0]));
        when(parent.getChild(anyInt())).thenAnswer(i -> {int n = i.getArgument(0); return n >= 0 && n < children.size() ? children.get(n) : null;});
        children.add(spare(0));
        when(parent.getHeight()).thenReturn(100);
        int[] scroll = {0};
        when(parent.getScrollY()).thenAnswer(i -> scroll[0]);
        doAnswer(i -> {scroll[0] = i.getArgument(0); return parent;}).when(parent).setScrollY(anyInt());
        int[] height = {100};
        when(parent.getScrollHeight()).thenAnswer(i -> height[0]);
        doAnswer(i -> {height[0] = i.getArgument(0); return parent;}).when(parent).setScrollHeight(anyInt());
        potion.idx = 2; potion.enumId = 500; potion.itemId = 1004; potion.doses = 20; potion.withdrawDoses = 4;
        potion.potionEnum = mock(EnumComposition.class);
        for (int dose = 1; dose <= 4; dose++) when(potion.potionEnum.getIntValue(dose)).thenReturn(1000 + dose);
        ItemComposition def = mock(ItemComposition.class);
        when(def.getName()).thenReturn("Prayer potion(4)");
        when(def.getPlaceholderId()).thenReturn(2004);
        when(def.getPlaceholderTemplateId()).thenReturn(-1);
        when(items.getItemComposition(anyInt())).thenReturn(def);
        when(storage.availablePotions()).thenAnswer(i -> Collections.singletonList(potion));
        when(storage.findPotion(1004)).thenReturn(potion);
        when(settings.read()).thenReturn(Collections.singletonMap(500, 0));
        when(settings.scope()).thenReturn(scope); when(settings.isCurrent(scope)).thenReturn(true);
        Widget nativeContent = mock(Widget.class);
        when(nativeContent.getChild(anyInt())).thenReturn(mock(Widget.class));
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS)).thenReturn(nativeContent);
    }

    private Widget spare(int index)
    {
        Widget w = mock(Widget.class);
        when(w.getIndex()).thenReturn(index);
        when(w.getId()).thenReturn(InterfaceID.Bankmain.ITEMS);
        int[] id = {-1}, position = {0, 0}, quantity = {0}; boolean[] hidden = {true};
        when(w.getItemId()).thenAnswer(a -> id[0]);
        doAnswer(a -> {id[0] = a.getArgument(0); return w;}).when(w).setItemId(anyInt());
        when(w.getItemQuantity()).thenAnswer(a -> quantity[0]);
        doAnswer(a -> {quantity[0] = a.getArgument(0); return w;}).when(w).setItemQuantity(anyInt());
        when(w.getOriginalY()).thenAnswer(a -> position[1]);
        when(w.getOriginalX()).thenAnswer(a -> position[0]);
        doAnswer(a -> {position[0] = a.getArgument(0); return w;}).when(w).setOriginalX(anyInt());
        doAnswer(a -> {position[1] = a.getArgument(0); return w;}).when(w).setOriginalY(anyInt());
        doAnswer(a -> {position[0] = a.getArgument(0); position[1] = a.getArgument(1); return w;}).when(w).setPos(anyInt(), anyInt(), anyInt(), anyInt());
        when(w.isSelfHidden()).thenAnswer(a -> hidden[0]);
        doAnswer(a -> {hidden[0] = a.getArgument(0); return w;}).when(w).setHidden(anyBoolean());
        return w;
    }

    @Test public void nativePotionIsReplacedInPlaceAndBankFallbackRestoresItsOwnQuantity()
    {
        Widget real = spare(0); real.setItemId(1004); real.setItemQuantity(42); real.setHidden(false);
        real.setPos(51, 0, 0, 0); when(real.getOriginalHeight()).thenReturn(32);
        children.set(0, real); when(bank.getItems()).thenReturn(new Item[]{new Item(1004, 42)});
        when(bank.getItem(0)).thenReturn(new Item(1004, 42)); when(bank.find(1004)).thenReturn(0);
        when(settings.read()).thenReturn(Collections.emptyMap());
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(storage.forItem(1004)).thenReturn(potion);
        view.onBeforeRender(new BeforeRender());
        assertEquals(5, real.getItemQuantity()); assertEquals(1, children.size());
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 42, PotionWithdrawalPolicy.Source.BANK));
        view.onBeforeRender(new BeforeRender());
        assertEquals(42, real.getItemQuantity()); assertFalse(click("Withdraw-1", 1).isConsumed());
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 40, PotionWithdrawalPolicy.Source.BANK));
        when(bank.getItems()).thenReturn(new Item[]{new Item(1004, 40)}); when(bank.getItem(0)).thenReturn(new Item(1004, 40));
        view.onBeforeRender(new BeforeRender()); assertEquals(40, real.getItemQuantity());
        view.restore(); assertEquals(40, real.getItemQuantity());
    }

    @Test public void savedShortcutCanShowBankStockAfterStorageRunsOut()
    {
        potion.doses = 0;
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 42, PotionWithdrawalPolicy.Source.BANK));
        when(storage.routeWithdrawal(any(), eq(1004))).thenAnswer(i -> {
            MenuOptionClicked e = i.getArgument(0); e.getMenuEntry().setParam1(InterfaceID.Bankmain.ITEMS); e.getMenuEntry().setParam0(7); return true;
        });
        view.onBeforeRender(new BeforeRender()); assertEquals(42, children.get(0).getItemQuantity());
        MenuOptionClicked e = click("Withdraw-1", 1); verify(e.getMenuEntry()).setParam0(7);
        assertFalse(e.isConsumed());
    }

    @Test public void fakeAndRealCanTradePlacesLocallyAndKeepTheirOwnWithdrawals()
    {
        Widget real = spare(0); real.setItemId(385); real.setPos(51, 0, 0, 0); real.setHidden(false);
        when(real.getOriginalHeight()).thenReturn(32);
        children.set(0, real); Widget fake = spare(1); children.add(fake);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 42)});
        Map<String, String>[] placement = new Map[]{Collections.emptyMap()};
        when(settings.placements()).thenAnswer(i -> placement[0]);
        when(settings.move(anyString(), anyString(), anyList(), anyBoolean(), eq(scope))).thenAnswer(i -> {
            placement[0] = PotionPlacement.move(placement[0], i.getArgument(0), i.getArgument(1), i.getArgument(2), i.getArgument(3)); return true;
        });
        when(settings.insertAt(anyString(), anyString(), anyList(), eq(0), eq(scope))).thenAnswer(i -> {
            placement[0] = PotionPlacement.insertAt(placement[0], i.getArgument(0), i.getArgument(1), i.getArgument(2)); return true;
        });
        view.onBeforeRender(new BeforeRender());
        assertEquals(0, real.getOriginalY()); assertEquals(99, real.getOriginalX()); assertEquals(51, fake.getOriginalX());
        when(client.getDraggedWidget()).thenReturn(real); when(client.getDraggedOnWidget()).thenReturn(fake);
        when(client.isDraggingWidget()).thenReturn(true); when(client.getMouseCurrentButton()).thenReturn(1);
        view.onWidgetDrag(new WidgetDrag());
        when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
        verify(client).setDraggedOnWidget(null);
        verify(settings).move(eq("b385"), eq("p500"), anyList(), eq(false), eq(scope));
        view.onWidgetDrag(new WidgetDrag());
        verify(settings, times(1)).move(anyString(), anyString(), anyList(), anyBoolean(), any());
        view.onBeforeRender(new BeforeRender());
        assertEquals(51, real.getOriginalX()); assertEquals(99, fake.getOriginalX());
        MenuOptionClicked withdrawal = click("Withdraw-1", 1, 1);
        verify(withdrawal.getMenuEntry()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        MenuOptionClicked ordinary = click("Withdraw-1", 1, 0);
        verify(ordinary.getMenuEntry(), never()).setParam1(anyInt());
        when(client.getDraggedWidget()).thenReturn(fake); when(client.getDraggedOnWidget()).thenReturn(real);
        when(client.getMouseCurrentButton()).thenReturn(1); view.onWidgetDrag(new WidgetDrag());
        when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
        assertTrue(placement[0].isEmpty());
        view.onBeforeRender(new BeforeRender());
        assertEquals(99, real.getOriginalX()); assertEquals(51, fake.getOriginalX());
        // A profile change while held blocks the release without saving a placement.
        when(client.getMouseCurrentButton()).thenReturn(1); view.onWidgetDrag(new WidgetDrag());
        when(settings.isCurrent(scope)).thenReturn(false);
        when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
        verify(settings, times(1)).move(anyString(), anyString(), anyList(), anyBoolean(), any());
        verify(settings, times(1)).insertAt(anyString(), anyString(), anyList(), eq(0), any());
        view.restore(); assertEquals(0, real.getOriginalY()); assertTrue(fake.isSelfHidden());
    }

    private MenuOptionClicked click(String option, int identifier)
    { return click(option, identifier, 0); }

    private MenuOptionClicked click(String option, int identifier, int child)
    { return click(option, identifier, child, 1004); }

    private MenuOptionClicked click(String option, int identifier, int child, int item)
    {
        MenuEntry menu = mock(MenuEntry.class, RETURNS_SELF);
        when(menu.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
        when(menu.getParam0()).thenReturn(child);
        when(menu.getType()).thenReturn(MenuAction.CC_OP);
        when(menu.getItemId()).thenReturn(item);
        when(menu.getIdentifier()).thenReturn(identifier);
        when(menu.getOption()).thenReturn(option);
        MenuOptionClicked event = new MenuOptionClicked(menu);
        view.onMenuOptionClicked(event);
        return event;
    }

    @Test public void emptyShortcutKeepsItsPositionAndCanBeRemovedWithoutMovingNeighbours()
    {
        Widget real = spare(0); real.setItemId(385); real.setPos(51, 0, 0, 0); real.setHidden(false);
        children.set(0, real); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        when(settings.placements()).thenReturn(PotionPlacement.parse("p500:b385,b385:p500"));
        view.onBeforeRender(new BeforeRender()); assertEquals(99, shortcut.getOriginalX()); assertEquals(51, real.getOriginalX());
        potion.doses = 0; when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 0, PotionWithdrawalPolicy.Source.NONE));
        view.onBeforeRender(new BeforeRender());
        assertFalse(shortcut.isSelfHidden()); assertEquals(99, shortcut.getOriginalX()); assertEquals(51, real.getOriginalX());
        verify(shortcut).setOpacity(120); verify(shortcut, atLeastOnce()).setAction(8, "Remove from bank");
        assertTrue(click("Withdraw-1", 1, 1).isConsumed());
        assertTrue(click("Remove from bank", 9, 1).isConsumed()); verify(settings).select(500, false, scope);
    }

    @Test public void nativePlaceholderKeepsActionsWhenEmptyAndReleaseStillTargetsBankWhenStorageHasStock()
    {
        Widget real = spare(0); real.setItemId(2004); real.setHidden(false); children.set(0, real);
        ItemComposition placeholder = mock(ItemComposition.class);
        when(placeholder.getPlaceholderTemplateId()).thenReturn(14401); when(placeholder.getPlaceholderId()).thenReturn(1004);
        when(items.getItemComposition(2004)).thenReturn(placeholder);
        when(bank.getItems()).thenReturn(new Item[]{new Item(2004, 0)}); when(bank.getItem(0)).thenReturn(new Item(2004, 0));
        when(bank.find(2004)).thenReturn(0); when(settings.read()).thenReturn(Collections.emptyMap());
        when(storage.choice(2004)).thenReturn(new PotionStorage.Choice(1004, 0, PotionWithdrawalPolicy.Source.NONE));
        view.onBeforeRender(new BeforeRender()); verify(real, never()).clearActions();
        assertEquals(2004, real.getItemId()); assertFalse(click("Release", 8, 0, 2004).isConsumed());
        when(storage.choice(2004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(storage.forItem(1004)).thenReturn(potion);
        view.onBeforeRender(new BeforeRender()); verify(real).setAction(8, "Release"); verify(real).setAction(9, "Examine");
        MenuOptionClicked release = click("Release", 9, 0);
        assertFalse(release.isConsumed()); verify(release.getMenuEntry()).setItemId(2004); verify(release.getMenuEntry()).setIdentifier(8);
        MenuOptionClicked examine = click("Examine", 10, 0);
        verify(examine.getMenuEntry()).setItemId(2004); verify(examine.getMenuEntry()).setIdentifier(10);
        verify(storage, never()).routeWithdrawal(any(), anyInt());
    }

    @Test public void selectedPotionDrawsQuantityAndRedirectsEveryWithdrawalAndDoseChoice()
    {
        view.onBeforeRender(new BeforeRender());
        assertEquals(1, children.size());
        verify(children.get(0)).setItemQuantity(5);
        verify(children.get(0)).setAction(8, "Remove from bank");
        for (int op = 1; op <= 8; op++)
        {
            MenuOptionClicked event = click("Withdraw-1", op);
            assertFalse(event.isConsumed());
            verify(event.getMenuEntry()).setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
            verify(event.getMenuEntry()).setParam0(10);
        }
        MenuOptionClicked doses = click("1 Dose", (7 << 16) | 11);
        verify(doses.getMenuEntry()).setParam0(11);
        verify(doses.getMenuEntry()).setIdentifier(6);
        view.onBeforeRender(new BeforeRender()); assertEquals(1, children.size());
        verify(parent, never()).createChild(anyInt(), anyInt());
    }

    @Test public void placedPotionKeepsItsHomeWhenItsRealNeighbourBecomesAPlaceholder()
    {
        Widget real = spare(0); real.setItemId(385); real.setPos(51, 0, 0, 0); real.setHidden(false);
        when(real.getOriginalHeight()).thenReturn(32);
        children.set(0, real); Widget fake = spare(1); children.add(fake);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 42)});
        when(settings.placements()).thenReturn(PotionPlacement.parse("p500:b385,b385:p500"));
        view.onBeforeRender(new BeforeRender()); assertEquals(99, fake.getOriginalX());
        ItemComposition placeholder = mock(ItemComposition.class);
        when(placeholder.getPlaceholderTemplateId()).thenReturn(14401); when(placeholder.getPlaceholderId()).thenReturn(385);
        when(items.getItemComposition(2385)).thenReturn(placeholder);
        real.setItemId(2385); when(bank.getItems()).thenReturn(new Item[]{new Item(2385, 0)});
        view.onBeforeRender(new BeforeRender());
        assertEquals(99, fake.getOriginalX()); assertEquals(51, real.getOriginalX());
        view.restore(); assertEquals(2385, real.getItemId()); assertEquals(51, real.getOriginalX());
    }

    @Test public void explicitShortcutWorksWithAnyBankDoseAndPlaceholder()
    {
        when(bank.find(1001)).thenReturn(4);
        assertFalse(view.presentInBank(potion, bank));
        view.onBeforeRender(new BeforeRender()); assertEquals(1, children.size());
        when(bank.find(1004)).thenReturn(7);
        assertTrue(view.presentInBank(potion, bank));
        view.onBeforeRender(new BeforeRender()); assertFalse(children.get(0).isSelfHidden());
        when(bank.find(1004)).thenReturn(-1); when(bank.find(2004)).thenReturn(9);
        assertTrue(view.presentInBank(potion, bank));
        view.onBeforeRender(new BeforeRender()); assertFalse(children.get(0).isSelfHidden());
    }

    @Test public void mainStorageStackPrecedesRealItemsWithoutMovingThemAgainEachFrame()
    {
        Widget existing = spare(0);
        existing.setItemId(385); existing.setPos(51, 1000, 0, 0); existing.setHidden(false);
        when(existing.getOriginalHeight()).thenReturn(32);
        children.set(0, existing); children.add(spare(1));
        Item[] padded = new Item[1410];
        Arrays.fill(padded, new Item(-1, 0)); padded[0] = new Item(385, 1);
        when(bank.getItems()).thenReturn(padded);
        parent.setScrollHeight(1100);
        parent.setScrollY(900);
        when(settings.pendingReveal()).thenReturn(500, -1);
        view.onBeforeRender(new BeforeRender());
        assertEquals(2, children.size());
        assertEquals(0, parent.getScrollY());
        assertEquals(0, existing.getOriginalY()); assertEquals(99, existing.getOriginalX());
        view.onBeforeRender(new BeforeRender());
        assertEquals(0, existing.getOriginalY()); assertEquals(99, existing.getOriginalX());
        view.restore(); assertEquals(1000, existing.getOriginalY());
        verify(parent, never()).createChild(anyInt(), anyInt());
        verify(existing).setItemId(385); // Only fixture setup; native item identity is untouched.
        verify(settings).revealed(500);
    }

    @Test public void nativeSpareIsRestoredWhenSelectionIsRemovedOrPluginStops()
    {
        Widget spare = children.get(0);
        view.onBeforeRender(new BeforeRender());
        assertEquals(1004, spare.getItemId()); assertFalse(spare.isSelfHidden());
        view.restore();
        assertEquals(-1, spare.getItemId()); assertTrue(spare.isSelfHidden());
        view.onBeforeRender(new BeforeRender());
        assertEquals(1004, spare.getItemId());
        when(settings.read()).thenReturn(Collections.emptyMap());
        view.onBeforeRender(new BeforeRender());
        assertEquals(-1, spare.getItemId()); assertTrue(spare.isSelfHidden());
        assertEquals(1, children.size());
        verify(parent, never()).createChild(anyInt(), anyInt());
    }

    @Test public void automaticSourceReplacementKeepsItsNumberedTabAndThirdRowWithoutMainDuplicate()
    {
        when(settings.read()).thenReturn(Collections.emptyMap());
        Widget existing = spare(0); existing.setItemId(1004); existing.setItemQuantity(42);
        existing.setPos(51, 72, 0, 0); existing.setHidden(false);
        children.set(0, existing); children.add(spare(1));
        when(bank.getItems()).thenReturn(new Item[]{new Item(1004, 42)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(storage.forItem(1004)).thenReturn(potion);
        when(bank.find(1004)).thenReturn(0);
        view.onBeforeRender(new BeforeRender());
        assertEquals(51, existing.getOriginalX()); assertEquals(72, existing.getOriginalY());
        assertEquals(5, existing.getItemQuantity()); assertTrue(children.get(1).isSelfHidden());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1);
        view.onBeforeRender(new BeforeRender());
        assertEquals(51, existing.getOriginalX()); assertEquals(72, existing.getOriginalY());
        assertEquals(5, existing.getItemQuantity()); assertTrue(children.get(1).isSelfHidden());
        view.restore(); assertEquals(42, existing.getItemQuantity()); assertEquals(72, existing.getOriginalY());
        verify(settings, never()).revealed(anyInt());
    }

    @Test public void explicitlyAddedSameDoseShortcutDoesNotTakeNumberedStacksHome()
    {
        Widget existing = spare(0); existing.setItemId(1004); existing.setItemQuantity(42);
        existing.setPos(51, 72, 0, 0); existing.setHidden(false);
        children.set(0, existing); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(1004, 42)});
        when(bank.find(1004)).thenReturn(0); when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        when(storage.choice(1004)).thenReturn(new PotionStorage.Choice(1004, 5, PotionWithdrawalPolicy.Source.POTION_STORAGE));
        when(storage.forItem(1004)).thenReturn(potion);
        // A previously saved cross-tab permutation must still be ignored, even for this same dose.
        when(settings.placements()).thenReturn(PotionPlacement.parse("p500:b1004,b1004:p500"));
        view.onBeforeRender(new BeforeRender());
        assertFalse(shortcut.isSelfHidden()); assertEquals(1004, shortcut.getItemId()); assertEquals(5, shortcut.getItemQuantity());
        assertEquals(51, shortcut.getOriginalX()); assertEquals(0, shortcut.getOriginalY());
        assertEquals(51, existing.getOriginalX()); assertEquals(108, existing.getOriginalY());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1);
        view.onBeforeRender(new BeforeRender());
        assertTrue(shortcut.isSelfHidden()); assertEquals(51, existing.getOriginalX()); assertEquals(72, existing.getOriginalY());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(0);
        when(settings.read()).thenReturn(Collections.emptyMap());
        view.onBeforeRender(new BeforeRender());
        assertTrue(shortcut.isSelfHidden()); assertEquals(72, existing.getOriginalY());
        view.restore(); assertEquals(42, existing.getItemQuantity()); assertEquals(72, existing.getOriginalY());
    }

    @Test public void oldCrossTabPlacementCannotMoveNumberedItemIntoMainOrCaptureItsDrag()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setPos(51, 300, 0, 0); numbered.setHidden(false);
        Widget main = spare(1); main.setItemId(560); main.setPos(51, 0, 0, 0); main.setHidden(false);
        children.set(0, numbered); children.add(main); Widget fake = spare(2); children.add(fake);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1), new Item(560, 5)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        when(settings.placements()).thenReturn(PotionPlacement.parse("p500:b385,b385:p500"));
        view.onBeforeRender(new BeforeRender());
        assertEquals(300, numbered.getOriginalY()); assertEquals(51, numbered.getOriginalX());
        assertEquals(0, fake.getOriginalY()); assertEquals(51, fake.getOriginalX());
        assertEquals(99, main.getOriginalX());
        when(client.getDraggedWidget()).thenReturn(numbered); when(client.getDraggedOnWidget()).thenReturn(main);
        when(client.isDraggingWidget()).thenReturn(true); when(client.getMouseCurrentButton()).thenReturn(1);
        view.onWidgetDrag(new WidgetDrag()); when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
        verify(settings, never()).move(anyString(), anyString(), anyList(), anyBoolean(), any());
        verify(client, never()).setDraggedOnWidget(null);
        view.onBeforeRender(new BeforeRender()); assertEquals(300, numbered.getOriginalY());
        view.restore(); assertEquals(300, numbered.getOriginalY()); assertEquals(51, main.getOriginalX());
    }

    @Test public void insertAcrossMainItemsKeepsOtherTabsInTheirNativeSection()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setPos(51, 300, 0, 0); numbered.setHidden(false);
        children.set(0, numbered);
        for (int i = 1; i <= 3; i++) { Widget w = spare(i); w.setItemId(560 + i); w.setPos(51 + (i-1)*48, 0, 0, 0); w.setHidden(false); children.add(w); }
        Widget fake = spare(4); children.add(fake);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1), new Item(561, 1), new Item(562, 1), new Item(563, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        Map<String, String>[] placements = new Map[]{Collections.emptyMap()};
        when(settings.placements()).thenAnswer(i -> placements[0]);
        when(settings.insertAt(anyString(), anyString(), anyList(), eq(0), eq(scope))).thenAnswer(i -> {
            List<String> order = i.getArgument(2); assertFalse(order.contains("b385"));
            placements[0] = PotionPlacement.insertAt(placements[0], i.getArgument(0), i.getArgument(1), order); return true;
        });
        view.onBeforeRender(new BeforeRender());
        when(client.getDraggedWidget()).thenReturn(fake); when(client.getDraggedOnWidget()).thenReturn(children.get(3));
        when(client.isDraggingWidget()).thenReturn(true); when(client.getVarbitValue(VarbitID.BANK_INSERTMODE)).thenReturn(1);
        when(client.getMouseCurrentButton()).thenReturn(1); view.onWidgetDrag(new WidgetDrag());
        when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
        view.onBeforeRender(new BeforeRender());
        assertEquals(51, children.get(1).getOriginalX()); assertEquals(99, children.get(2).getOriginalX());
        assertEquals(147, children.get(3).getOriginalX()); assertEquals(195, fake.getOriginalX());
        assertEquals(300, numbered.getOriginalY()); assertEquals(51, numbered.getOriginalX());
    }

    @Test public void extraMainRowMovesNumberedSectionAsAWholeWithoutChangingItsItemOrder()
    {
        Item[] held = new Item[10];
        for (int i = 0; i < held.length; i++)
        {
            Widget w = spare(i); w.setItemId(600 + i); w.setHidden(false);
            w.setPos(51 + (i < 2 ? i : i-2)*48, i < 2 ? 100 : 0, 0, 0);
            if (i == 0) children.set(0, w); else children.add(w);
            held[i] = new Item(600 + i, 1);
        }
        children.add(spare(10));
        when(bank.getItems()).thenReturn(held);
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(2);
        view.onBeforeRender(new BeforeRender());
        assertEquals(136, children.get(0).getOriginalY()); assertEquals(136, children.get(1).getOriginalY());
        assertEquals(51, children.get(0).getOriginalX()); assertEquals(99, children.get(1).getOriginalX());
        assertEquals(36, children.get(9).getOriginalY()); assertEquals(51, children.get(9).getOriginalX());
        view.onBeforeRender(new BeforeRender()); assertEquals(136, children.get(0).getOriginalY());
        view.restore(); assertEquals(100, children.get(0).getOriginalY()); assertEquals(0, children.get(9).getOriginalY());
    }

    private void drag(Widget from, Widget to)
    {
        when(client.getDraggedWidget()).thenReturn(from); when(client.getDraggedOnWidget()).thenReturn(to);
        when(client.isDraggingWidget()).thenReturn(true); when(client.getMouseCurrentButton()).thenReturn(1);
        view.onWidgetDrag(new WidgetDrag()); when(client.getMouseCurrentButton()).thenReturn(0); view.onWidgetDrag(new WidgetDrag());
    }

    @Test public void numberedTabPotionCanMoveRightOntoAdjacentLastPlaceholderAndBackLeft()
    {
        Widget boots = spare(0); boots.setItemId(21840); boots.setPos(51, 0, 0, 0); boots.setHidden(false);
        children.set(0, boots); Widget shortcut = spare(1); children.add(shortcut);
        ItemComposition placeholder = mock(ItemComposition.class);
        when(placeholder.getPlaceholderTemplateId()).thenReturn(14401);
        when(placeholder.getPlaceholderId()).thenReturn(11840);
        when(items.getItemComposition(21840)).thenReturn(placeholder);
        when(bank.getItems()).thenReturn(new Item[]{new Item(21840, 0)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1);
        when(settings.read()).thenReturn(Collections.singletonMap(500, 1));
        String[] saved = {""};
        when(settings.placements(1)).thenAnswer(i -> PotionPlacement.parse(saved[0]));
        when(settings.insertAt(anyString(), anyString(), anyList(), eq(1), eq(scope))).thenAnswer(i -> {
            saved[0] = PotionPlacement.encode(PotionPlacement.insertAt(PotionPlacement.parse(saved[0]),
                i.getArgument(0), i.getArgument(1), i.getArgument(2))); return true;
        });
        for (int insertMode : new int[]{0, 1})
        {
            when(client.getVarbitValue(VarbitID.BANK_INSERTMODE)).thenReturn(insertMode);
            view.onBeforeRender(new BeforeRender());
            assertEquals(51, shortcut.getOriginalX()); assertEquals(99, boots.getOriginalX());
            drag(shortcut, boots);
            view.onBeforeRender(new BeforeRender());
            assertEquals("Right drop must reach the last item's displayed position", 99, shortcut.getOriginalX());
            assertEquals(51, boots.getOriginalX());
            view.restore(); view.onBeforeRender(new BeforeRender());
            assertEquals("Saved placement must survive reopening", 99, shortcut.getOriginalX());
            drag(shortcut, boots); view.onBeforeRender(new BeforeRender());
            assertEquals(51, shortcut.getOriginalX()); assertEquals(99, boots.getOriginalX());
            assertEquals("", saved[0]);
        }
        verify(settings, never()).assign(anyInt(), anyInt(), any());
    }

    @Test public void emptyEndStripActuallyInsertsAfterLastItem()
    {
        Widget real = spare(0); real.setItemId(385); real.setPos(51, 0, 0, 0); real.setHidden(false);
        children.set(0, real); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        when(settings.assign(500, 0, scope)).thenReturn(true);
        Map<String, String>[] placement = new Map[]{Collections.emptyMap()}; when(settings.placements()).thenAnswer(i -> placement[0]);
        when(settings.move(anyString(), anyString(), anyList(), anyBoolean(), eq(scope))).thenAnswer(i -> {
            placement[0] = PotionPlacement.move(placement[0], i.getArgument(0), i.getArgument(1), i.getArgument(2), i.getArgument(3)); return true;
        });
        view.onBeforeRender(new BeforeRender()); assertEquals(51, shortcut.getOriginalX());
        Widget end = mock(Widget.class); when(end.getId()).thenReturn(InterfaceID.Bankmain.ITEMS); when(end.getIndex()).thenReturn(1428);
        drag(shortcut, end); verify(settings).move(eq("p500"), eq("b385"), anyList(), eq(true), eq(scope));
        view.onBeforeRender(new BeforeRender()); assertEquals(99, shortcut.getOriginalX()); assertEquals(51, real.getOriginalX());
    }

    @Test public void tabIdentityLearningWaitsForAStableCompleteSnapshotAndRunsOnce()
    {
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        view.onClientTick(new ClientTick()); verify(settings, never()).reconcileTabs(anyMap(), any());
        view.onClientTick(new ClientTick()); verify(settings).reconcileTabs(eq(PotionTabIdentity.parse("0:;1:385")), eq(scope));
        view.onClientTick(new ClientTick()); verify(settings, times(1)).reconcileTabs(anyMap(), any());
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(2); // Partial server update, sizes not matching items.
        view.onClientTick(new ClientTick()); view.onClientTick(new ClientTick()); verify(settings, times(1)).reconcileTabs(anyMap(), any());
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(0);
        view.onClientTick(new ClientTick()); view.onClientTick(new ClientTick());
        verify(settings).reconcileTabs(eq(PotionTabIdentity.parse("0:385")), eq(scope));
    }

    @Test public void topTabDropFindsTheEndEvenWhenDestinationItemsAreHidden()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setHidden(false); numbered.setPos(51, 0, 0, 0);
        Widget hidden = spare(1); hidden.setItemId(560); hidden.setHidden(true);
        children.set(0, numbered); children.add(hidden); Widget shortcut = spare(2); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1), new Item(560, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1); when(client.getVarbitValue(VarbitID.BANK_TAB_2)).thenReturn(1);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1); when(settings.read()).thenReturn(Collections.singletonMap(500, 1));
        when(settings.assign(500, 2, scope)).thenReturn(true);
        view.onBeforeRender(new BeforeRender());
        Widget tab = mock(Widget.class); when(tab.getId()).thenReturn(InterfaceID.Bankmain.TABS); when(tab.getIndex()).thenReturn(12);
        drag(shortcut, tab);
        verify(settings).move(eq("p500"), eq("b560"), eq(Arrays.asList("p500", "b560")), eq(true), eq(2), eq(scope));
    }

    @Test public void endOfTabDropStripDoesNotCoverBootsAfterVirtualItemShiftsLastRow()
    {
        Item[] held = new Item[13];
        for (int i = 0; i < held.length; i++)
        {
            Widget w = spare(i); w.setItemId(i == 12 ? 11840 : 800 + i); w.setHidden(false);
            w.setPos(51 + (i % 8)*48, (i / 8)*36, 0, 0);
            if (i == 0) children.set(0, w); else children.add(w);
            held[i] = new Item(w.getItemId(), 1);
        }
        Widget shortcut = spare(13); children.add(shortcut);
        while (children.size() <= 1428) children.add(null);
        Widget strip = spare(1428); strip.setPos(291, 40, 0, 0); strip.setHidden(false);
        when(strip.getOriginalWidth()).thenReturn(132); when(strip.getOriginalHeight()).thenReturn(32);
        children.set(1428, strip); when(bank.getItems()).thenReturn(held);
        view.onBeforeRender(new BeforeRender());
        Widget boots = children.get(12);
        assertEquals(291, boots.getOriginalX()); assertEquals(36, boots.getOriginalY());
        assertTrue("The transparent end strip must start after the shifted boots", strip.getOriginalX() >= boots.getOriginalX() + 36);
        assertEquals(339, strip.getOriginalX()); assertEquals(40, strip.getOriginalY());
        verify(strip).setOriginalWidth(84);
        drag(shortcut, boots);
        verify(settings).insertAt(eq("p500"), eq("b11840"), anyList(), eq(0), eq(scope));
        verify(settings, never()).assign(anyInt(), anyInt(), any());
        view.onBeforeRender(new BeforeRender()); assertEquals(339, strip.getOriginalX());
        view.restore(); assertEquals(291, strip.getOriginalX()); assertEquals(40, strip.getOriginalY());
        verify(strip, atLeastOnce()).setOriginalWidth(132);
    }

    @Test public void fullNumberedRowHidesEndStripAndRestoresItWhenShortcutLeaves()
    {
        Item[] held = new Item[7];
        for (int i = 0; i < 7; i++)
        {
            Widget w = spare(i); w.setItemId(800+i); w.setPos(51+i*48, 0, 0, 0); w.setHidden(false);
            if (i == 0) children.set(0, w); else children.add(w); held[i] = new Item(800+i, 1);
        }
        children.add(spare(7)); while (children.size() <= 1429) children.add(null);
        Widget strip = spare(1429); strip.setPos(387, 4, 0, 0); strip.setHidden(false);
        when(strip.getOriginalWidth()).thenReturn(36); when(strip.getOriginalHeight()).thenReturn(32); children.set(1429, strip);
        when(bank.getItems()).thenReturn(held); when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(7);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1);
        when(settings.read()).thenReturn(Collections.singletonMap(500, 1));
        view.onBeforeRender(new BeforeRender()); assertTrue(strip.isSelfHidden());
        view.onBeforeRender(new BeforeRender()); assertTrue(strip.isSelfHidden());
        when(settings.read()).thenReturn(Collections.emptyMap()); view.onBeforeRender(new BeforeRender());
        assertFalse(strip.isSelfHidden()); assertEquals(387, strip.getOriginalX()); assertEquals(4, strip.getOriginalY());
    }

    @Test public void shortcutCanMoveToTopTabButtonAndBackToMainWithAccountGuard()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setPos(51, 100, 0, 0); numbered.setHidden(false);
        children.set(0, numbered); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        Map<Integer, Integer> selected = new HashMap<>(); selected.put(500, 0);
        when(settings.read()).thenReturn(selected);
        when(settings.assign(anyInt(), anyInt(), eq(scope))).thenAnswer(i -> { selected.put(i.getArgument(0), i.getArgument(1)); return true; });
        view.onBeforeRender(new BeforeRender());
        Widget tab = mock(Widget.class); when(tab.getId()).thenReturn(InterfaceID.Bankmain.TABS); when(tab.getIndex()).thenReturn(11);
        drag(shortcut, tab); verify(settings).assign(500, 1, scope);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(1); numbered.setOriginalY(0);
        view.onBeforeRender(new BeforeRender());
        assertFalse(shortcut.isSelfHidden()); assertEquals(0, shortcut.getOriginalY()); assertEquals(51, shortcut.getOriginalX());
        assertEquals(99, numbered.getOriginalX());
        when(tab.getIndex()).thenReturn(10); drag(shortcut, tab); verify(settings).assign(500, 0, scope);
        view.onBeforeRender(new BeforeRender()); assertTrue(shortcut.isSelfHidden());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(0); view.onBeforeRender(new BeforeRender());
        when(settings.isCurrent(scope)).thenReturn(false); when(tab.getIndex()).thenReturn(11); drag(shortcut, tab);
        verify(settings, times(1)).assign(500, 1, scope);
    }

    @Test public void crossTabInsertSavesOnlyDestinationOrderAndPreservesNativeTabMembership()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setPos(51, 100, 0, 0); numbered.setHidden(false);
        children.set(0, numbered); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        Map<Integer, Integer> selected = new HashMap<>(); selected.put(500, 0); when(settings.read()).thenReturn(selected);
        when(settings.assign(anyInt(), anyInt(), eq(scope))).thenAnswer(i -> {selected.put(i.getArgument(0), i.getArgument(1)); return true;});
        Map<String, String>[] order = new Map[]{Collections.emptyMap()}; when(settings.placements(1)).thenAnswer(i -> order[0]);
        when(settings.insertBefore(anyString(), anyString(), anyList(), eq(1), eq(scope))).thenAnswer(i -> {
            order[0] = PotionPlacement.insertBefore(order[0], i.getArgument(0), i.getArgument(1), i.getArgument(2)); return true;
        });
        view.onBeforeRender(new BeforeRender()); drag(shortcut, numbered);
        verify(settings).assign(500, 1, scope); verify(settings).insertBefore(eq("p500"), eq("b385"), anyList(), eq(1), eq(scope));
        view.onBeforeRender(new BeforeRender());
        assertEquals(99, numbered.getOriginalX()); assertEquals(51, shortcut.getOriginalX());
        assertEquals(numbered.getOriginalY(), shortcut.getOriginalY());
        assertEquals(385, bank.getItems()[0].getId());
    }

    @Test public void realItemDroppedOnShortcutInAnotherTabUsesNativeTabMove()
    {
        Widget numbered = spare(0); numbered.setItemId(385); numbered.setPos(51, 100, 0, 0); numbered.setHidden(false);
        Widget main = spare(1); main.setItemId(560); main.setPos(51, 0, 0, 0); main.setHidden(false);
        children.set(0, numbered); children.add(main); Widget shortcut = spare(2); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1), new Item(560, 1)});
        when(client.getVarbitValue(VarbitID.BANK_TAB_1)).thenReturn(1);
        when(settings.read()).thenReturn(Collections.singletonMap(500, 1));
        Widget tabs = mock(Widget.class), button = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.TABS)).thenReturn(tabs); when(tabs.getChild(11)).thenReturn(button);
        view.onBeforeRender(new BeforeRender()); drag(main, shortcut);
        verify(client).setDraggedOnWidget(button);
        verify(settings).move(eq("b560"), eq("p500"), anyList(), eq(true), eq(1), eq(scope));
        verify(settings, never()).assign(anyInt(), anyInt(), any());
    }

    @Test public void unlaidOutTagPotionDropCreatesLayoutWhileExistingLayoutsKeepTheirCallback()
    {
        when(settings.read()).thenReturn(Collections.emptyMap()); when(plugin.getActiveTag()).thenReturn("pvm");
        when(plugin.getActiveBankTag()).thenReturn(id -> id == 1004 || id == 385);
        Widget real = spare(0); real.setItemId(385); real.setPos(51, 0, 0, 0); real.setHidden(false);
        when(real.getOriginalHeight()).thenReturn(32); children.set(0, real); Widget shortcut = spare(1); children.add(shortcut);
        when(bank.getItems()).thenReturn(new Item[]{new Item(385, 1)});
        view.onBeforeRender(new BeforeRender()); drag(shortcut, real);
        org.mockito.ArgumentCaptor<Layout> layout = org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(plugin).savePotionTagLayout(layout.capture()); assertEquals(1004, layout.getValue().getItemAtPos(0));
        assertEquals(385, layout.getValue().getItemAtPos(1));
        when(plugin.getActiveLayout()).thenReturn(layout.getValue());
        clearInvocations(client, plugin); drag(shortcut, real);
        verify(client, never()).setDraggedOnWidget(null); verify(plugin, never()).savePotionTagLayout(any());
    }

    @Test public void unlaidOutTagsIncludeMissingStoredPotionsWithoutAnAddSelection()
    {
        when(settings.read()).thenReturn(Collections.emptyMap());
        when(plugin.getActiveTag()).thenReturn("pvm");
        when(plugin.getActiveBankTag()).thenReturn(id -> id == 1001);
        view.onBeforeRender(new BeforeRender()); assertEquals(1, children.size());
        verify(children.get(0), never()).setAction(8, "Remove from bank");
        when(plugin.getActiveLayout()).thenReturn(new Layout("pvm"));
        view.onBeforeRender(new BeforeRender());
        assertFalse("Laid-out tabs delegate to LayoutManager", click("Withdraw-1", 1).isConsumed());
    }

    @Test public void numberedTabsAccountChangesAndStaleSelectionsAreGuarded()
    {
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(3);
        view.onBeforeRender(new BeforeRender()); assertTrue(children.get(0).isSelfHidden());
        when(settings.read()).thenReturn(Collections.singletonMap(500, 3));
        view.onBeforeRender(new BeforeRender()); assertTrue(children.get(0).isSelfHidden());
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(0);
        view.onBeforeRender(new BeforeRender()); assertEquals(1, children.size());
        when(settings.isCurrent(scope)).thenReturn(false);
        assertTrue(click("Withdraw-1", 1).isConsumed());
        when(settings.isCurrent(scope)).thenReturn(true);
        assertTrue(click("Remove from bank", 9).isConsumed());
        verify(settings).select(500, false, scope);
        when(settings.read()).thenReturn(Collections.emptyMap());
        view.onBeforeRender(new BeforeRender());
        assertTrue(click("Withdraw-1", 1).isConsumed());
    }

    @Test public void thirdPartyActionsOnVirtualItemsAreNeverConsumedOrRetargeted()
    {
        view.onBeforeRender(new BeforeRender());
        for (MenuAction type : new MenuAction[]{MenuAction.RUNELITE, MenuAction.RUNELITE_HIGH_PRIORITY, MenuAction.RUNELITE_LOW_PRIORITY})
        {
            MenuEntry entry = mock(MenuEntry.class);
            when(entry.getType()).thenReturn(type); when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
            when(entry.getParam0()).thenReturn(0); when(entry.getIdentifier()).thenReturn(10_000);
            when(entry.getOption()).thenReturn("Other plugin action");
            MenuOptionClicked event = new MenuOptionClicked(entry); view.onMenuOptionClicked(event);
            assertFalse(event.isConsumed()); verify(entry, never()).setParam0(anyInt()); verify(entry, never()).setParam1(anyInt());
        }
    }

    @Test public void quantityAndDoseChangesRefreshTheSameVirtualWidgetAndEmptyStorageHidesIt()
    {
        view.onBeforeRender(new BeforeRender());
        Widget widget = children.get(0);
        potion.doses = 8;
        view.onBeforeRender(new BeforeRender()); verify(widget).setItemQuantity(2);
        potion.itemId = 1002; potion.withdrawDoses = 2;
        view.onBeforeRender(new BeforeRender()); verify(widget).setItemQuantity(4);
        verify(widget).setItemId(1002);
        assertEquals(1, children.size());
        potion.doses = 0;
        view.onBeforeRender(new BeforeRender());
        assertTrue(click("Withdraw-1", 1).isConsumed());
        potion.doses = 20;
        view.onBeforeRender(new BeforeRender()); verify(widget).setItemQuantity(10);
        assertEquals(1, children.size());
    }
}
