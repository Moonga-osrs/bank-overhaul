package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.awt.Rectangle;
import java.util.*;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import org.junit.Before;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SetupToolbarTest
{
    private final Client client = mock(Client.class);
    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final ConfigManager config = mock(ConfigManager.class);
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final SetupToolbar toolbar = new SetupToolbar(client, plugin, config, settings);
    private final List<Widget> children = new ArrayList<>();

    @Before public void existingTabsByDefault() { when(plugin.hasBankTabs()).thenReturn(true); }

    @Test public void emptyTabLibraryShowsImportWithHoverAndHidesImmediatelyWhenFirstTabExists() throws Exception
    {
        Widget root = widget(-1, 0, 0, 500, 500), content = widget(-1, 50, 90, 400, 360), scrollbar = widget(-1, 450, 90, 16, 320);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(client.getWidget(InterfaceID.Bankmain.SCROLLBAR)).thenReturn(scrollbar);
        Widget footer = widget(-1, 0, 410, 50, 40);
        when(client.getWidget(InterfaceID.Bankmain.SWAP_INSERT)).thenReturn(footer);
        when(root.getChild(anyInt())).thenAnswer(i -> {int n = i.getArgument(0); return n >= 0 && n < children.size() ? children.get(n) : null;});
        when(root.createChild(anyInt(), anyInt())).thenAnswer(i -> {Widget w = widget(children.size(), 0, 0, 0, 0); children.add(w); return w;});
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(plugin.hasBankTabs()).thenReturn(false);
        net.runelite.client.ui.overlay.tooltip.TooltipManager hints = new net.runelite.client.ui.overlay.tooltip.TooltipManager();
        java.lang.reflect.Field field = SetupToolbar.class.getDeclaredField("tooltips"); field.setAccessible(true); field.set(toolbar, hints);
        EventBus events = new EventBus(); events.register(toolbar); events.post(new BeforeRender());
        Widget button = children.get(1);
        assertFalse(button.isHidden()); verify(button).setText("Import bank tag tabs from RuneLite");
        assertEquals(280, content.getHeight());
        Rectangle bounds = button.getBounds();
        when(client.getMouseCanvasPosition()).thenReturn(new Point((int)bounds.getCenterX(), (int)bounds.getCenterY()));
        events.post(new BeforeRender()); verify(button).setTextColor(0xffdf86); assertEquals(1, hints.getTooltips().size());
        MenuOptionClicked click = menu(button, "Import bank tag tabs from RuneLite");
        events.post(new MenuEntryAdded(click.getMenuEntry()));
        MenuOptionClicked foreign = menu(button, "Import bank tag tabs from RuneLite");
        foreign.getMenuEntry().setType(MenuAction.RUNELITE).setIdentifier(click.getId());
        events.post(foreign); assertFalse(foreign.isConsumed()); verify(plugin, never()).importFromRuneLite();
        events.post(click);
        assertTrue(click.isConsumed()); verify(plugin).importFromRuneLite();
        MenuOptionClicked stale = menu(button, "Import bank tag tabs from RuneLite"); events.post(new MenuEntryAdded(stale.getMenuEntry()));
        when(plugin.hasBankTabs()).thenReturn(true);
        events.post(stale); verify(plugin, times(1)).importFromRuneLite();
        events.post(new BeforeRender()); assertTrue(button.isHidden()); assertEquals(360, content.getHeight());
        when(plugin.hasBankTabs()).thenReturn(false); events.post(new BeforeRender()); assertFalse(button.isHidden());
        when(config.getRSProfileKey()).thenReturn("synthetic-b"); events.post(click); verify(plugin, times(1)).importFromRuneLite();
        toolbar.restore(); assertTrue(button.isHidden()); assertEquals(360, content.getHeight()); events.unregister(toolbar);
    }

    private Widget widget(int index, int x, int y, int width, int height)
    {
        Widget w = mock(Widget.class);
        int[] geometry = {x, y, width, height, 0}; boolean[] hidden = {false};
        int[] yMode = {0}, scroll = {0, 0};
        when(w.getIndex()).thenReturn(index);
        when(w.getOriginalX()).thenAnswer(i -> geometry[0]); when(w.getOriginalY()).thenAnswer(i -> geometry[1]);
        when(w.getOriginalHeight()).thenAnswer(i -> geometry[3]); when(w.getHeight()).thenAnswer(i -> geometry[3]);
        when(w.getHeightMode()).thenAnswer(i -> geometry[4]); when(w.getWidth()).thenAnswer(i -> geometry[2]);
        when(w.getYPositionMode()).thenAnswer(i -> yMode[0]);
        when(w.getRelativeY()).thenAnswer(i -> geometry[1]);
        doAnswer(i -> {yMode[0] = i.getArgument(0); return w;}).when(w).setYPositionMode(anyInt());
        doAnswer(i -> {geometry[1] = i.getArgument(0); return w;}).when(w).setOriginalY(anyInt());
        doAnswer(i -> {geometry[0] = i.getArgument(0); geometry[1] = i.getArgument(1); yMode[0] = i.getArgument(3); return w;}).when(w).setPos(anyInt(), anyInt(), anyInt(), anyInt());
        doAnswer(i -> {geometry[2] = i.getArgument(0); return w;}).when(w).setOriginalWidth(anyInt());
        doAnswer(i -> {geometry[3] = i.getArgument(0); return w;}).when(w).setOriginalHeight(anyInt());
        doAnswer(i -> {geometry[4] = i.getArgument(0); return w;}).when(w).setHeightMode(anyInt());
        doAnswer(i -> {hidden[0] = i.getArgument(0); return w;}).when(w).setHidden(anyBoolean());
        when(w.isHidden()).thenAnswer(i -> hidden[0]);
        when(w.isSelfHidden()).thenAnswer(i -> hidden[0]);
        when(w.getScrollHeight()).thenAnswer(i -> scroll[0]); when(w.getScrollY()).thenAnswer(i -> scroll[1]);
        doAnswer(i -> {scroll[0] = i.getArgument(0); return w;}).when(w).setScrollHeight(anyInt());
        doAnswer(i -> {scroll[1] = i.getArgument(0); return w;}).when(w).setScrollY(anyInt());
        when(w.getBounds()).thenAnswer(i -> new Rectangle(100 + geometry[0], 50 + geometry[1], geometry[2], geometry[3]));
        when(w.getCanvasLocation()).thenAnswer(i -> new Point(100 + geometry[0], 50 + geometry[1]));
        return w;
    }

    @Test public void footerReservesOncePreviewsWithoutSavingAndConsumesOnlyItsOwnClicks()
    {
        Widget root = widget(-1, 0, 0, 500, 500), content = widget(-1, 50, 90, 400, 360), scrollbar = widget(-1, 450, 90, 16, 320);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(client.getWidget(InterfaceID.Bankmain.SCROLLBAR)).thenReturn(scrollbar);
        Widget storageButton = widget(-1, 1, 320, 39, 40);
        when(client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON)).thenReturn(storageButton);
        Widget nativeFooter = widget(-1, 0, 410, 50, 40);
        when(client.getWidget(InterfaceID.Bankmain.SWAP_INSERT)).thenReturn(nativeFooter);
        Widget nativeItem = widget(0, 51, 0, 36, 32);
        when(content.getChildren()).thenReturn(new Widget[]{nativeItem});
        when(content.getChild(0)).thenReturn(nativeItem);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(plugin.getActiveTag()).thenReturn("cox");
        when(plugin.isSetupTabEmpty("cox")).thenReturn(true);
        when(plugin.getOptions()).thenReturn(BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(root.getChild(anyInt())).thenAnswer(i -> {int n = i.getArgument(0); return n >= 0 && n < children.size() ? children.get(n) : null;});
        when(root.createChild(anyInt(), anyInt())).thenAnswer(i -> {Widget w = widget(children.size(), 0, 0, 0, 0); children.add(w); return w;});
        when(client.getMouseCanvasPosition()).thenReturn(new Point(0, 0));
        Layout rows = new Layout("cox"); rows.setItemAtPos(385, 0); rows.setItemAtPos(3024, 8);
        when(plugin.previewSetup("cox", SetupFormat.AUTO)).thenReturn(rows);
        EventBus events = new EventBus(); events.register(toolbar);
        events.post(new BeforeRender());
        assertEquals(280, content.getHeight()); assertEquals(280, scrollbar.getHeight());
        Widget first = children.get(1), second = children.get(3);
        verify(first).setText("Zigzag");
        when(settings.autoLayoutStyle()).thenReturn(AutoLayoutStyle.PRESETS);
        events.post(new BeforeRender()); verify(first).setText("Presets");
        when(settings.autoLayoutStyle()).thenReturn(AutoLayoutStyle.ZIGZAG);

        assertEquals(first.getOriginalY(), second.getOriginalY());
        assertTrue(first.getBounds().getMaxY() < nativeFooter.getBounds().getMinY());
        assertTrue(first.getBounds().getMaxX() < second.getBounds().getMinX());
        events.post(new BeforeRender()); assertEquals(280, content.getHeight()); assertEquals(6, children.size());
        Rectangle bounds = first.getBounds();
        when(client.getMouseCanvasPosition()).thenReturn(new Point((int)bounds.getCenterX(), (int)bounds.getCenterY()));
        events.post(new BeforeRender());
        verify(plugin).previewSetup("cox", SetupFormat.AUTO);
        assertEquals(8, children.size());
        assertTrue(nativeItem.isHidden());
        verify(children.get(6)).setItemId(385); verify(children.get(7)).setItemId(3024);
        verify(content, never()).createChild(anyInt(), anyInt());
        verify(plugin, never()).addCurrentSetupToTab(anyString(), any());
        verify(config, never()).setConfiguration(anyString(), anyString(), anyString());
        MenuOptionClicked apply = menu(first, "Apply auto layout");
        events.post(new MenuEntryAdded(apply.getMenuEntry())); events.post(apply);
        assertTrue(apply.isConsumed()); verify(plugin).addCurrentSetupToTab("cox", SetupFormat.AUTO);
        assertFalse(nativeItem.isHidden());
        when(plugin.isSetupTabEmpty("cox")).thenReturn(false);
        events.post(new ClientTick()); events.post(new BeforeRender());
        assertTrue(first.isHidden()); assertTrue(second.isHidden()); assertEquals(360, content.getHeight());
        Widget camera = children.get(4); assertFalse(camera.isHidden());
        assertTrue(camera.getBounds().getMaxX() < scrollbar.getBounds().getMinX());
        assertEquals(storageButton.getBounds().getX(), camera.getBounds().getX(), 0);
        assertEquals(39, camera.getWidth()); assertEquals(40, camera.getHeight());
        assertEquals(storageButton.getBounds().getMinY() - 6, camera.getBounds().getMaxY(), 0);
        assertTrue(camera.getBounds().contains(children.get(5).getBounds()));
        MenuOptionClicked picture = menu(camera, "Screenshot current tab");
        events.post(new MenuEntryAdded(picture.getMenuEntry())); events.post(picture);
        assertTrue(picture.isConsumed()); verify(plugin).takeCurrentTabScreenshot();
        MenuOptionClicked stale = menu(second, "Apply gear layout");
        events.post(new MenuEntryAdded(stale.getMenuEntry()));
        when(config.getRSProfileKey()).thenReturn("synthetic-b"); events.post(stale);
        assertTrue(stale.isConsumed()); verify(plugin, never()).addCurrentSetupToTab("cox", SetupFormat.EQUIPMENT);
        when(config.getRSProfileKey()).thenReturn("synthetic-a");
        when(plugin.getActiveTag()).thenReturn(null);
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB)).thenReturn(3);
        events.post(new BeforeRender()); assertFalse(camera.isHidden()); assertTrue(first.isHidden());
        MenuOptionClicked nativeTabPicture = menu(camera, "Screenshot current tab");
        events.post(new MenuEntryAdded(nativeTabPicture.getMenuEntry())); events.post(nativeTabPicture);
        assertTrue(nativeTabPicture.isConsumed()); verify(plugin, times(2)).takeCurrentTabScreenshot();
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.IN_BANK);
        events.post(new BeforeRender());
        assertFalse(camera.isHidden()); assertTrue(children.get(5).isHidden());
        assertEquals(20, camera.getWidth()); assertEquals(20, camera.getHeight());
        assertTrue(content.getBounds().contains(camera.getBounds()));
        assertEquals(5, content.getBounds().getMaxX() - camera.getBounds().getMaxX(), 0);
        MenuOptionClicked inBankPicture = menu(camera, "Screenshot current tab");
        events.post(new MenuEntryAdded(inBankPicture.getMenuEntry())); events.post(inBankPicture);
        assertTrue(inBankPicture.isConsumed()); verify(plugin, times(3)).takeCurrentTabScreenshot();
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.UNDER_TABS);
        events.post(new BeforeRender());
        assertEquals(39, camera.getWidth()); assertEquals(40, camera.getHeight());
        assertFalse(children.get(5).isHidden());
        assertEquals(storageButton.getBounds().getMinY() - 6, camera.getBounds().getMaxY(), 0);
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.OFF);
        events.post(new BeforeRender());
        assertTrue(camera.isHidden()); assertTrue(children.get(5).isHidden());
        events.post(inBankPicture); verify(plugin, times(3)).takeCurrentTabScreenshot();
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.UNDER_TABS);
        events.post(new BeforeRender()); assertFalse(camera.isHidden());
        verify(client, never()).setVarbit(anyInt(), anyInt());
        toolbar.restore(); assertEquals(360, content.getHeight()); assertEquals(320, scrollbar.getHeight());
        events.unregister(toolbar);
    }

    @Test public void bulkSaveButtonAppearsOnlyForReplacementsAndGuardsStaleClicks()
    {
        Widget root=widget(-1,0,0,600,500), content=widget(-1,50,90,500,360);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root); when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(root.getChild(anyInt())).thenAnswer(i->{int n=i.getArgument(0); return n>=0 && n<children.size()?children.get(n):null;});
        when(root.createChild(anyInt(),anyInt())).thenAnswer(i->{Widget w=widget(children.size(),0,0,0,0); children.add(w); return w;});
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(config.getRSProfileKey()).thenReturn("a");
        when(plugin.getActiveTag()).thenReturn("pvm"); when(plugin.getOptions()).thenReturn(BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        when(plugin.shownReplacementCount("pvm")).thenReturn(2);
        EventBus events=new EventBus(); events.register(toolbar); events.post(new BeforeRender());
        Widget button=children.get(1); assertFalse(button.isHidden()); assertTrue(children.get(3).isHidden());
        verify(button).setText("Save all shown replacements (2)"); assertEquals(320,content.getHeight());
        MenuOptionClicked click=menu(button,"Save all shown replacements"); events.post(new MenuEntryAdded(click.getMenuEntry()));
        events.post(click); assertTrue(click.isConsumed()); verify(plugin).saveAllShownReplacements("pvm");
        when(config.getRSProfileKey()).thenReturn("b"); events.post(click); verify(plugin,times(1)).saveAllShownReplacements(anyString());
        when(config.getRSProfileKey()).thenReturn("a"); when(plugin.shownReplacementCount("pvm")).thenReturn(0);
        events.post(new ClientTick()); events.post(new BeforeRender()); assertTrue(button.isHidden()); assertEquals(360,content.getHeight());
        events.post(click); verify(plugin,times(1)).saveAllShownReplacements(anyString()); toolbar.restore(); events.unregister(toolbar);
    }

    @Test public void cameraDefaultsInsideBank()
    {
        assertEquals(ScreenshotButtonPosition.IN_BANK, mock(BankTagsConfig.class, CALLS_REAL_METHODS).screenshotButtonPosition());
    }

    @Test public void titleCameraFollowsTutorialAndRetainsScreenshotAction()
    {
        Widget root=widget(-1,0,0,600,500), content=widget(-1,50,90,500,360);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(root.getChild(anyInt())).thenAnswer(i->{int n=i.getArgument(0); return n>=0 && n<children.size()?children.get(n):null;});
        when(root.createChild(anyInt(),anyInt())).thenAnswer(i->{Widget w=widget(children.size(),0,0,0,0); children.add(w); return w;});
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.TOP_BAR);
        EventBus events=new EventBus(); events.register(toolbar); events.post(new BeforeRender());
        Widget camera=children.get(4), icon=children.get(5);
        assertEquals(new Rectangle(232,58,21,21),camera.getBounds());
        assertFalse(camera.isHidden()); assertFalse(icon.isHidden()); assertTrue(camera.getBounds().contains(icon.getBounds()));
        MenuOptionClicked click=menu(camera,"Screenshot current tab");
        events.post(new MenuEntryAdded(click.getMenuEntry())); events.post(click);
        assertTrue(click.isConsumed()); verify(plugin).takeCurrentTabScreenshot();
        Widget tutorial=widget(-1,120,8,21,21);
        when(client.getWidget(InterfaceID.Bankmain.BANK_TUT)).thenReturn(tutorial);
        events.post(new BeforeRender()); assertEquals(297,camera.getBounds().x);
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_HIDEBANKTUT)).thenReturn(1);
        events.post(new BeforeRender()); assertEquals(232,camera.getBounds().x);
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.OFF);
        events.post(new BeforeRender()); assertTrue(camera.isHidden()); assertTrue(icon.isHidden());
        events.post(click); verify(plugin,times(1)).takeCurrentTabScreenshot();
        toolbar.restore(); events.unregister(toolbar);
    }

    private MenuOptionClicked menu(Widget widget, String option)
    {
        MenuEntry entry = mock(MenuEntry.class, RETURNS_SELF); int[] id = {1}; MenuAction[] type = {MenuAction.CC_OP};
        int child = widget.getIndex();
        when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.UNIVERSE); when(entry.getParam0()).thenReturn(child);
        when(entry.getOption()).thenReturn(option); when(entry.getType()).thenAnswer(i -> type[0]);
        doAnswer(i -> {type[0] = i.getArgument(0); return entry;}).when(entry).setType(any());
        when(entry.getIdentifier()).thenAnswer(i -> id[0]);
        doAnswer(i -> {id[0] = i.getArgument(0); return entry;}).when(entry).setIdentifier(anyInt());
        return new MenuOptionClicked(entry);
    }

    @Test public void subtractiveNativeHeightModeAndResizeRestoreWithoutOverwritingNewNativeGeometry()
    {
        Widget w = widget(0, 0, 7, 400, 50); w.setHeightMode(1); w.setYPositionMode(2);
        when(w.getRelativeY()).thenReturn(100);
        SetupToolbar.Reservation reservation = new SetupToolbar.Reservation(w, 280);
        reservation.apply(w); assertEquals(280, w.getOriginalHeight()); assertEquals(100, w.getOriginalY()); assertEquals(0, w.getYPositionMode());
        reservation.restore(w); assertEquals(50, w.getOriginalHeight()); assertEquals(1, w.getHeightMode()); assertEquals(7, w.getOriginalY()); assertEquals(2, w.getYPositionMode());
        reservation.apply(w); w.setOriginalHeight(70); // The game resized/reconfigured it after the reservation.
        reservation.restore(w); assertEquals(70, w.getOriginalHeight());
    }
}
