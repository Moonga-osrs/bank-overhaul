package com.betterbankorganising.tabs;

import com.betterbankorganising.BankTagsConfig;
import com.betterbankorganising.DivinePotionOrder;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.api.widgets.JavaScriptCallback;
import org.mockito.ArgumentCaptor;
import net.runelite.client.game.ItemManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PotionStorageOrganiserTest
{
    private Widget widget(int x, int y)
    {
        Widget w = mock(Widget.class);
        String[] name = {""};
        when(w.getName()).thenAnswer(i -> name[0]);
        doAnswer(i -> {name[0] = i.getArgument(0); return w;}).when(w).setName(anyString());
        int[] pos = {x, y};
        when(w.getOriginalX()).thenAnswer(i -> pos[0]);
        when(w.getOriginalY()).thenAnswer(i -> pos[1]);
        doAnswer(i -> {pos[0] = i.getArgument(0); return w;}).when(w).setOriginalX(anyInt());
        doAnswer(i -> {pos[1] = i.getArgument(0); return w;}).when(w).setOriginalY(anyInt());
        doAnswer(i -> {pos[0] = i.getArgument(0); pos[1] = i.getArgument(1); return w;}).when(w).setPos(anyInt(), anyInt(), anyInt(), anyInt());
        when(w.getWidth()).thenReturn(36);
        when(w.getHeight()).thenReturn(32);
        return w;
    }

    @Test public void nativeCellsStayIntactAndRestoreWithoutHeadingAccumulation()
    {
        Client client = mock(Client.class);
        ItemManager items = mock(ItemManager.class);
        BankTagsConfig config = mock(BankTagsConfig.class);
        when(config.organisePotionStorage()).thenReturn(true);
        when(config.divinePotionOrder()).thenReturn(DivinePotionOrder.SEPARATED_FIRST);
        Widget parent = mock(Widget.class);
        List<Widget> children = new ArrayList<>();
        // Three potion cells, then native section decoration. Every component keeps its original index.
        for (int cell = 0; cell < 4; cell++)
            for (int part = 0; part < 5; part++) children.add(widget(8 + cell * 60 + part, 10 + part));
        for (int cell = 0; cell < 3; cell++)
        {
            Widget item = children.get(cell * 5 + 1);
            when(item.getItemId()).thenReturn(100 + cell);
            ItemComposition composition = mock(ItemComposition.class);
            when(composition.getName()).thenReturn(new String[]{"Stamina potion(4)", "Prayer potion(4)", "Guam potion (unf)"}[cell]);
            when(items.getItemComposition(100 + cell)).thenReturn(composition);
        }
        Widget[] nativeChildren = children.toArray(new Widget[0]);
        when(parent.getChildren()).thenAnswer(i -> children.toArray(new Widget[0]));
        doAnswer(i -> {children.clear(); java.util.Collections.addAll(children, (Widget[])i.getArgument(0)); return null;}).when(parent).setChildren(any(Widget[].class));
        when(parent.createChild(anyInt(), anyInt())).thenAnswer(i -> {Widget w = widget(0, 0); children.add(w); return w;});
        when(parent.getWidth()).thenReturn(411);
        when(parent.getHeight()).thenReturn(100);
        int[] height = {180};
        when(parent.getScrollHeight()).thenAnswer(i -> height[0]);
        doAnswer(i -> {height[0] = i.getArgument(0); return parent;}).when(parent).setScrollHeight(anyInt());
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS)).thenReturn(parent);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15);
        EnumComposition finished = mock(EnumComposition.class), unfinished = mock(EnumComposition.class);
        when(finished.size()).thenReturn(2);
        when(unfinished.size()).thenReturn(1);
        when(client.getEnum(EnumID.POTIONSTORE_POTIONS)).thenReturn(finished);
        when(client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS)).thenReturn(unfinished);
        PotionStorageOrganiser organiser = new PotionStorageOrganiser(client, items, config, mock(PotionDislikes.class), mock(PotionBankSettings.class), mock(net.runelite.client.input.MouseManager.class));
        organiser.request(); organiser.tick();
        assertEquals(29, children.size());
        for (int i = 0; i < 20; i++) assertSame(nativeChildren[i], children.get(i));
        assertTrue(children.get(5).getOriginalY() < children.get(0).getOriginalY()); // combat before utility
        assertEquals(1, children.get(6).getOriginalX() - children.get(5).getOriginalX());
        assertEquals(2, children.get(6).getOriginalY() - children.get(5).getOriginalY());
        verify(children.get(15)).setHidden(true); // Native section decoration is suppressed, not mistaken for a potion/vial cell.
        assertTrue(height[0] > 180);
        organiser.request(); organiser.tick();
        assertEquals(29, children.size());
        when(config.organisePotionStorage()).thenReturn(false);
        organiser.request(); organiser.tick();
        assertArrayEquals(nativeChildren, children.toArray(new Widget[0]));
        assertEquals(180, height[0]);
        for (int cell = 0; cell < 4; cell++) for (int part = 0; part < 5; part++)
        {
            assertEquals(8 + cell * 60 + part, children.get(cell * 5 + part).getOriginalX());
            assertEquals(10 + part, children.get(cell * 5 + part).getOriginalY());
        }
        for (Widget w : nativeChildren)
        {
            verify(w, never()).setItemId(anyInt());
            verify(w, never()).setAction(anyInt(), anyString());
        }
    }

    @Test public void realClientCellGeometryUsesTwoColumnsAndThirtySixPixelRows()
    {
        Client client = mock(Client.class);
        ItemManager items = mock(ItemManager.class);
        BankTagsConfig config = mock(BankTagsConfig.class);
        when(config.organisePotionStorage()).thenReturn(true);
        when(config.divinePotionOrder()).thenReturn(DivinePotionOrder.MERGED);
        when(config.smoothPotionScrolling()).thenReturn(true);
        Widget parent = mock(Widget.class);
        List<Widget> children = new ArrayList<>();
        // Geometry verified against cached native scripts 6360 and 6081.
        int[][] boxes = {{0,0,205,36}, {1,2,36,32}, {38,2,205,36}, {38,21,205,36}, {189,21,13,12}};
        for (int cell = 0; cell < 4; cell++)
        {
            for (int[] box : boxes)
            {
                Widget w = widget(box[0] + (cell % 2) * 206, box[1] + 36 * (cell / 2));
                when(w.getWidth()).thenReturn(box[2]); when(w.getHeight()).thenReturn(box[3]);
                when(w.getOriginalWidth()).thenReturn(box[2]); when(w.getOriginalHeight()).thenReturn(box[3]);
                children.add(w);
            }
            Widget item = children.get(cell * 5 + 1);
            when(item.getItemId()).thenReturn(100 + cell);
            ItemComposition composition = mock(ItemComposition.class);
            when(composition.getName()).thenReturn(new String[]{"Attack potion(4)", "Defence potion(4)", "Prayer potion(4)", "Ranging potion(4)"}[cell]);
            item.setName("<col=ff9040>" + new String[]{"Attack potion(4)", "Defence potion(4)", "Prayer potion(4)", "Ranging potion(4)"}[cell] + "</col>");
            when(items.getItemComposition(100 + cell)).thenReturn(composition);
        }
        Widget oldHeader = widget(0, 0), oldDivider = widget(205, 36), vials = widget(3, 18), otherVials = widget(3, 130);
        when(oldHeader.getText()).thenReturn("Potions");
        when(vials.getText()).thenReturn("Vials: <col=ffffff>5,163</col>");
        when(otherVials.getText()).thenReturn("Vials: <col=ffffff>5,163</col>");
        java.util.Collections.addAll(children, oldHeader, oldDivider, vials, otherVials);
        Widget[] nativeChildren = children.toArray(new Widget[0]);
        when(parent.getChildren()).thenAnswer(i -> children.toArray(new Widget[0]));
        doAnswer(i -> {children.clear(); java.util.Collections.addAll(children, (Widget[])i.getArgument(0)); return null;}).when(parent).setChildren(any(Widget[].class));
        List<Widget> buttons = new ArrayList<>(), bankButtons = new ArrayList<>();
        when(parent.createChild(anyInt(), anyInt())).thenAnswer(i -> {
            Widget w = widget(0, 0); int index = children.size(); when(w.getIndex()).thenReturn(index); children.add(w);
            if ((int)i.getArgument(1) == WidgetType.GRAPHIC) buttons.add(w);
            doAnswer(action -> {
                String label = action.getArgument(1);
                if (label.equals("Add to bank") || label.equals("Remove from bank")) bankButtons.add(w);
                return null;
            }).when(w).setAction(eq(0), anyString());
            return w;
        });
        when(parent.getChild(anyInt())).thenAnswer(i -> {int index = i.getArgument(0); return index >= 0 && index < children.size() ? children.get(index) : null;});
        when(parent.getWidth()).thenReturn(411); when(parent.getHeight()).thenReturn(80);
        int[] extent = {180}, scroll = {0};
        when(parent.getScrollHeight()).thenAnswer(i -> extent[0]);
        doAnswer(i -> {extent[0] = i.getArgument(0); return parent;}).when(parent).setScrollHeight(anyInt());
        when(parent.getScrollY()).thenAnswer(i -> scroll[0]);
        doAnswer(i -> {scroll[0] = i.getArgument(0); return parent;}).when(parent).setScrollY(anyInt());
        when(parent.getBounds()).thenReturn(new java.awt.Rectangle(0, 0, 411, 80));
        EnumComposition finished = mock(EnumComposition.class), unfinished = mock(EnumComposition.class);
        when(finished.size()).thenReturn(4);
        when(finished.getIntVals()).thenReturn(new int[]{1000, 1001, 1002, 1003});
        when(client.getEnum(EnumID.POTIONSTORE_POTIONS)).thenReturn(finished);
        when(client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS)).thenReturn(unfinished);
        PotionDislikes preferences = mock(PotionDislikes.class);
        PotionDislikes.Scope scope = new PotionDislikes.Scope(1, "synthetic-a");
        when(preferences.scope()).thenReturn(scope);
        when(preferences.toggle(1000, scope)).thenReturn(true);
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS)).thenReturn(parent);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15);
        PotionBankSettings bankSettings = mock(PotionBankSettings.class);
        when(bankSettings.scope()).thenReturn(scope);
        when(bankSettings.select(1000, true, scope)).thenReturn(true);
        PotionStorageOrganiser organiser = new PotionStorageOrganiser(client, items, config, preferences, bankSettings, mock(net.runelite.client.input.MouseManager.class));
        organiser.organise(parent);
        int arrangedHeight = extent[0], arrangedChildren = children.size();
        clearInvocations(parent);
        scroll[0] = 40;
        organiser.beginResize();
        extent[0] = 80; scroll[0] = 0; // Native resize temporarily resets the extent and clamps the position.
        organiser.endResize(); organiser.tick();
        assertEquals(arrangedHeight, extent[0]); assertEquals(40, scroll[0]);
        for (int frame = 0; frame < 40; frame++) organiser.tick();
        assertEquals(arrangedChildren, children.size());
        verify(parent, never()).createChild(anyInt(), anyInt());
        verify(parent, never()).setChildren(any(Widget[].class));
        assertEquals(4, buttons.size());
        assertEquals(4, bankButtons.size());
        verify(buttons.get(0)).setAction(0, "Dislike potion");
        assertEquals(children.get(4).getOriginalX() - 16, buttons.get(0).getOriginalX());
        assertTrue(controlClick(organiser, buttons.get(0), "Dislike potion").isConsumed());
        verify(preferences).toggle(1000, scope); // Enum identity, not the current dose item ID.
        net.runelite.client.eventbus.EventBus events = new net.runelite.client.eventbus.EventBus();
        events.register(new PotionStorage(client, mock(com.betterbankorganising.BetterBankOrganisingPlugin.class), items,
            mock(net.runelite.client.plugins.bank.BankSearch.class), organiser, config, mock(net.runelite.client.config.ConfigManager.class)));
        MenuOptionClicked add = controlEvent(bankButtons.get(0), "Add to bank");
        // Native target display text is not a reliable item identity.
        when(add.getMenuEntry().getTarget()).thenReturn("Different display text");
        events.post(new net.runelite.api.events.MenuEntryAdded(add.getMenuEntry()));
        int token = add.getId();
        assertTrue(token >= 10_000);
        MenuOptionClicked foreign = controlEvent(bankButtons.get(1), "Add to bank");
        foreign.getMenuEntry().setType(MenuAction.RUNELITE).setIdentifier(token);
        events.post(foreign); assertFalse(foreign.isConsumed());
        verify(bankSettings, never()).select(anyInt(), anyBoolean(), any());
        // A saved menu carries its token even if widget metadata later points elsewhere.
        when(add.getMenuEntry().getWidget()).thenReturn(bankButtons.get(1));
        int mismatchedIndex = bankButtons.get(1).getIndex();
        when(add.getMenuEntry().getParam0()).thenReturn(mismatchedIndex);
        events.post(add);
        assertTrue("Add to bank must never reach vanilla's vial handler", add.isConsumed());
        MenuEntry added = add.getMenuEntry();
        verify(bankSettings).select(1000, true, scope);
        verify(bankSettings, never()).select(eq(1001), anyBoolean(), any());
        verify(added, never()).onClick(any()); // Default left-click need not retain a consumer.
        verify(added).setType(MenuAction.RUNELITE);
        verify(added, never()).setParam0(anyInt());
        verify(added, never()).setParam1(anyInt());
        assertFalse("Native potion withdrawal stays native", controlClick(organiser, nativeChildren[0], "Withdraw-1").isConsumed());
        when(vials.getIndex()).thenReturn(22);
        assertFalse("The real vial button stays native", controlClick(organiser, vials, "Withdraw-1").isConsumed());
        organiser.register();
        java.awt.Canvas source = new java.awt.Canvas();
        java.awt.event.MouseWheelEvent inside = wheelEvent(source, 100, 30), outside = wheelEvent(source, 420, 30);
        organiser.onWheel(inside); organiser.onWheel(outside);
        assertTrue(inside.isConsumed()); assertFalse(outside.isConsumed());
        when(client.isMenuOpen()).thenReturn(true);
        java.awt.event.MouseWheelEvent menu = wheelEvent(source, 100, 30);
        organiser.onWheel(menu); assertFalse(menu.isConsumed());
        when(client.isMenuOpen()).thenReturn(false);
        organiser.unregister();
        java.awt.event.MouseWheelEvent stopped = wheelEvent(source, 100, 30);
        organiser.onWheel(stopped); assertFalse(stopped.isConsumed());
        assertEquals(0, children.get(0).getOriginalX());
        assertEquals(205, children.get(5).getOriginalX());
        assertEquals(children.get(0).getOriginalY(), children.get(5).getOriginalY());
        assertEquals(36, children.get(10).getOriginalY() - children.get(0).getOriginalY());
        verify(children.get(2)).setOriginalWidth(165);
        verify(children.get(3)).setOriginalHeight(14);
        verify(oldHeader).setHidden(true);
        verify(oldDivider).setHidden(true);
        verify(otherVials).setHidden(true);
        verify(vials).setHidden(false);
        assertTrue(vials.getOriginalY() > children.get(10).getOriginalY() + 36);
        for (int i = 0; i < nativeChildren.length; i++) assertSame(nativeChildren[i], children.get(i));
        organiser.restore();
        assertTrue("Stale local menu is still consumed", controlClick(organiser, buttons.get(0), "Dislike potion").isConsumed());
        assertTrue(controlClick(organiser, bankButtons.get(0), "Add to bank").isConsumed());
        events.post(new MenuOptionClicked(added));
        verify(bankSettings, times(1)).select(1000, true, scope);
        verify(preferences, times(1)).toggle(1000, scope); // Stale widget callback is inert.
        assertArrayEquals(nativeChildren, children.toArray(new Widget[0]));
        verify(children.get(2)).setOriginalWidth(205); // Oversized native text bounds restore exactly.
        verify(oldHeader).setHidden(false);
        verify(oldDivider).setHidden(false);
        assertEquals(3, vials.getOriginalX()); assertEquals(18, vials.getOriginalY());
        verify(vials, never()).setAction(anyInt(), anyString());
        buttons.clear();
        bankButtons.clear();
        when(preferences.read()).thenReturn(java.util.Collections.singleton(1000));
        when(bankSettings.read()).thenReturn(java.util.Collections.singletonMap(1000, 0));
        organiser.organise(parent);
        verify(buttons.get(buttons.size() - 1)).setAction(0, "Undo dislike");
        verify(bankButtons.get(bankButtons.size() - 1)).setAction(0, "Remove from bank");
        assertTrue(controlClick(organiser, bankButtons.get(bankButtons.size() - 1), "Remove from bank").isConsumed());
        verify(bankSettings).select(1000, false, scope);
        organiser.register();
        int beforeWheel = scroll[0];
        organiser.onWheel(wheelEvent(source, 100, 30));
        organiser.request(); organiser.tick(); // A queued wheel event survives a same-frame layout refresh.
        assertTrue(scroll[0] > beforeWheel);
        organiser.unregister();
        clearInvocations(parent);
        int beforeBuild = children.size();
        organiser.beginNativeBuild();
        assertEquals(beforeBuild, children.size()); // No intermediate restoration of the old native layout.
        verify(parent, never()).setChildren(any(Widget[].class));
        verify(parent, never()).setScrollHeight(anyInt());
        organiser.clear();
    }

    private java.awt.event.MouseWheelEvent wheelEvent(java.awt.Canvas source, int x, int y)
    {
        return new java.awt.event.MouseWheelEvent(source, java.awt.event.MouseEvent.MOUSE_WHEEL, 0, 0, x, y, 0, false,
            java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1);
    }

    private net.runelite.api.events.MenuOptionClicked controlClick(PotionStorageOrganiser organiser, Widget widget, String option)
    {
        net.runelite.api.events.MenuOptionClicked event = controlEvent(widget, option);
        organiser.onMenuEntryAdded(new net.runelite.api.events.MenuEntryAdded(event.getMenuEntry()));
        organiser.onMenuOptionClicked(event);
        return event;
    }

    private net.runelite.api.events.MenuOptionClicked controlEvent(Widget widget, String option)
    {
        net.runelite.api.MenuEntry entry = mock(net.runelite.api.MenuEntry.class, RETURNS_SELF);
        int index = widget.getIndex();
        when(entry.getWidget()).thenReturn(widget);
        when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        when(entry.getParam0()).thenReturn(index);
        int[] identifier = {1};
        when(entry.getIdentifier()).thenAnswer(i -> identifier[0]);
        doAnswer(i -> {identifier[0] = i.getArgument(0); return entry;}).when(entry).setIdentifier(anyInt());
        when(entry.getOption()).thenReturn(option);
        MenuAction[] type = {MenuAction.CC_OP};
        when(entry.getType()).thenAnswer(i -> type[0]);
        doAnswer(i -> {type[0] = i.getArgument(0); return entry;}).when(entry).setType(any(MenuAction.class));
        return new net.runelite.api.events.MenuOptionClicked(entry);
    }

    @Test public void unrelatedPreferenceNamesAreNotConsumedWithoutAnOwnedView()
    {
        Client client = mock(Client.class);
        PotionDislikes dislikes = mock(PotionDislikes.class);
        PotionBankSettings bankSettings = mock(PotionBankSettings.class);
        PotionStorageOrganiser organiser = new PotionStorageOrganiser(client, mock(ItemManager.class), mock(BankTagsConfig.class),
            dislikes, bankSettings, mock(net.runelite.client.input.MouseManager.class));
        for (String option : new String[]{"Add to bank", "Remove from bank", "Dislike potion", "Undo dislike"})
            assertFalse(controlClick(organiser, mock(Widget.class), option).isConsumed());
        verifyNoInteractions(dislikes, bankSettings);
        verify(client, never()).getItemContainer(anyInt());
    }
}
