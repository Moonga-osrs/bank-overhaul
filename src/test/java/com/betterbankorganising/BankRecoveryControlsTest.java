package com.betterbankorganising;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankRecoveryControlsTest
{
    Client client=mock(Client.class); BetterBankOrganisingPlugin plugin=mock(BetterBankOrganisingPlugin.class);
    BankEditHistory history=mock(BankEditHistory.class); BankRecovery recovery=mock(BankRecovery.class);
    ConfigManager config=mock(ConfigManager.class); ItemManager items=mock(ItemManager.class);
    BankTagsConfig settings=mock(BankTagsConfig.class);
    BankRecoveryControls controls=new BankRecoveryControls(client,plugin,history,recovery,config,items,mock(TooltipManager.class),settings);
    Widget root=mock(Widget.class), title=widget(-1,150,350);
    List<Widget> children=new ArrayList<>();
    Widget widget(int index,int x,int width)
    {
        Widget w=mock(Widget.class); int[] geometry={x,width,0,0}; boolean[] hidden={false};
        when(w.getIndex()).thenReturn(index); when(w.getOriginalX()).thenAnswer(i->geometry[0]); when(w.getOriginalWidth()).thenAnswer(i->geometry[1]);
        when(w.getXPositionMode()).thenAnswer(i->geometry[2]); when(w.getWidthMode()).thenAnswer(i->geometry[3]);
        doAnswer(i->{geometry[0]=i.getArgument(0); return w;}).when(w).setOriginalX(anyInt());
        doAnswer(i->{geometry[1]=i.getArgument(0); return w;}).when(w).setOriginalWidth(anyInt());
        doAnswer(i->{geometry[2]=i.getArgument(0); return w;}).when(w).setXPositionMode(anyInt());
        doAnswer(i->{geometry[3]=i.getArgument(0); return w;}).when(w).setWidthMode(anyInt());
        doAnswer(i->{geometry[0]=i.getArgument(0); geometry[2]=i.getArgument(2); return w;}).when(w).setPos(anyInt(),anyInt(),anyInt(),anyInt());
        doAnswer(i->{hidden[0]=i.getArgument(0); return w;}).when(w).setHidden(anyBoolean()); when(w.isHidden()).thenAnswer(i->hidden[0]);
        return w;
    }
    @Before public void setup()
    {
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root); when(client.getWidget(InterfaceID.Bankmain.TITLE)).thenReturn(title);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(config.getRSProfileKey()).thenReturn("a");
        when(root.getCanvasLocation()).thenReturn(new Point(0,0)); when(root.getWidth()).thenReturn(600);
        when(root.createChild(anyInt(),anyInt())).thenAnswer(i->{Widget w=widget(children.size(),0,22); children.add(w); return w;});
        when(root.getChild(anyInt())).thenAnswer(i->{int n=i.getArgument(0); return n<0 || n>=children.size()?null:children.get(n);});
        when(recovery.entries(anyBoolean())).thenReturn(Collections.emptyList());
    }
    MenuEntry entry(String label,int index)
    {
        MenuEntry e=mock(MenuEntry.class,RETURNS_SELF); MenuAction[] type={MenuAction.CC_OP};
        when(e.getOption()).thenReturn(label); when(e.getParam0()).thenReturn(index); when(e.getParam1()).thenReturn(InterfaceID.Bankmain.UNIVERSE);
        when(e.getType()).thenAnswer(i->type[0]); doAnswer(i->{type[0]=i.getArgument(0); return e;}).when(e).setType(any()); return e;
    }
    void added(MenuEntry entry)
    {
        MenuEntryAdded event=mock(MenuEntryAdded.class); when(event.getMenuEntry()).thenReturn(entry);
        int param0=entry.getParam0(), param1=entry.getParam1();
        when(event.getActionParam0()).thenReturn(param0); when(event.getActionParam1()).thenReturn(param1); controls.onMenuEntryAdded(event);
    }
    @Test public void titleSpaceIsReservedAndRestoredButForeignGeometryIsPreserved()
    {
        controls.onBeforeRender(new BeforeRender()); assertEquals(134,title.getOriginalX()); assertTrue(title.getOriginalWidth()>0);
        controls.restore(); assertEquals(150,title.getOriginalX()); assertEquals(350,title.getOriginalWidth());
        controls.onBeforeRender(new BeforeRender()); title.setOriginalWidth(111); controls.restore(); assertEquals(111,title.getOriginalWidth());
        for(Widget w:children) assertTrue(w.isHidden());
    }
    @Test public void visibleTutorialMovesHistoryButtonsAndTitleWithoutChangingNativeControls()
    {
        Widget settings=mock(Widget.class), tutorial=mock(Widget.class);
        when(settings.getBounds()).thenReturn(new Rectangle(40,8,21,21));
        when(client.getWidget(InterfaceID.Bankmain.MENU_BUTTON)).thenReturn(settings);
        controls.onBeforeRender(new BeforeRender()); int normal=children.get(0).getOriginalX();
        when(tutorial.getBounds()).thenReturn(new Rectangle(80,8,21,21));
        when(client.getWidget(InterfaceID.Bankmain.BANK_TUT)).thenReturn(tutorial);
        controls.onBeforeRender(new BeforeRender());
        assertTrue(children.get(0).getOriginalX()>=101); assertTrue(children.get(0).getOriginalX()>normal);
        assertTrue(title.getOriginalX()>children.get(3).getOriginalX()+children.get(3).getOriginalWidth());
        when(tutorial.isHidden()).thenReturn(true); controls.onBeforeRender(new BeforeRender()); assertEquals(normal,children.get(0).getOriginalX());
        when(tutorial.isHidden()).thenReturn(false); when(tutorial.getBounds()).thenReturn(new Rectangle(120,8,21,21)); controls.onBeforeRender(new BeforeRender());
        assertTrue(children.get(0).getOriginalX()>=141); assertEquals(9,children.size());
        when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_HIDEBANKTUT)).thenReturn(1);
        controls.onBeforeRender(new BeforeRender()); assertEquals(normal,children.get(0).getOriginalX());
        verify(settings,never()).setOriginalX(anyInt()); verify(tutorial,never()).setOriginalX(anyInt());
    }

    @Test public void titleReservesCameraSpaceOnlyForTitlePosition()
    {
        controls.onBeforeRender(new BeforeRender()); assertEquals(134,title.getOriginalX());
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.TOP_BAR);
        controls.onBeforeRender(new BeforeRender()); assertEquals(160,title.getOriginalX());
        assertTrue(title.getOriginalX()>BankRecoveryControls.titleButtonBounds(client,root,2).getMaxX());
        when(settings.screenshotButtonPosition()).thenReturn(ScreenshotButtonPosition.IN_BANK);
        controls.onBeforeRender(new BeforeRender()); assertEquals(134,title.getOriginalX());
        controls.restore(); assertEquals(150,title.getOriginalX());
    }
    @Test public void arrowsAreVisibleNonInteractiveSpritesAndRebuildIfTheirWidgetsAreReplaced()
    {
        controls.onBeforeRender(new BeforeRender());
        for(int index:new int[]{7,8})
        {
            assertFalse(children.get(index).isHidden());
            verify(children.get(index)).setNoClickThrough(false); verify(children.get(index)).setClickMask(0);
            verify(children.get(index),never()).setAction(anyInt(),anyString());
        }
        verify(children.get(7)).setSpriteId(com.betterbankorganising.tabs.TabSprites.UNDO_ARROW.getSpriteId());
        verify(children.get(8)).setSpriteId(com.betterbankorganising.tabs.TabSprites.REDO_ARROW.getSpriteId());
        when(root.getChild(7)).thenReturn(mock(Widget.class)); controls.onBeforeRender(new BeforeRender());
        assertTrue(children.get(7).isHidden()); assertEquals(18,children.size());
        controls.restore(); for(Widget widget:children) assertTrue(widget.isHidden());
    }
    @Test public void onlyOwnedButtonsReceiveCallbacksAndStaleAccountCannotUndo()
    {
        controls.onBeforeRender(new BeforeRender()); MenuEntry foreign=entry("Undo",99); added(foreign); verify(foreign,never()).onClick(any());
        MenuEntry own=entry("Undo",1); added(own);
        org.mockito.ArgumentCaptor<Consumer<MenuEntry>> callback=org.mockito.ArgumentCaptor.forClass(Consumer.class); verify(own).onClick(callback.capture());
        callback.getValue().accept(own); verify(plugin).undoBankEdit(false);
        own.setType(MenuAction.CC_OP); callback.getValue().accept(own); verify(plugin,times(1)).undoBankEdit(false); own.setType(MenuAction.RUNELITE);
        when(config.getRSProfileKey()).thenReturn("b"); callback.getValue().accept(own); verify(plugin,times(1)).undoBankEdit(false);
        controls.restore(); callback.getValue().accept(own); verify(plugin,times(1)).undoBankEdit(false);
    }
    @Test public void trashOpensMenuAndForeignOpcodeDoesNot()
    {
        controls.onBeforeRender(new BeforeRender()); MenuEntry trash=entry("Trash",5); trash.setType(MenuAction.RUNELITE);
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{trash}); MenuShouldLeftClick event=new MenuShouldLeftClick(); controls.onMenuShouldLeftClick(event); assertTrue(event.isForceRightClick());
        trash.setType(MenuAction.CC_OP); event=new MenuShouldLeftClick(); controls.onMenuShouldLeftClick(event); assertFalse(event.isForceRightClick());
    }
    @Test public void storagePreviewRendersLayoutWithoutWritingAndStaleRevisionCannotRestore()
    {
        BankRecovery.SavedTab saved=new BankRecovery.SavedTab(); saved.id="snapshot"; saved.tab=new BankTab(); saved.tab.name="cox"; saved.layout="385,-1,4151"; saved.tab.layout.put(0,385); saved.tab.layout.put(2,4151);
        when(recovery.entries(false)).thenReturn(Collections.singletonList(saved));
        Menu menu=mock(Menu.class); MenuEntry e=mock(MenuEntry.class,RETURNS_SELF); int[] identifier={0};
        when(menu.createMenuEntry(0)).thenReturn(e); doAnswer(i->{identifier[0]=i.getArgument(0); return e;}).when(e).setIdentifier(anyInt());
        when(e.getIdentifier()).thenAnswer(i->identifier[0]); when(e.getOption()).thenReturn("Restore"); when(e.getType()).thenReturn(MenuAction.RUNELITE);
        controls.fillStorageMenu(menu); when(client.getMenu()).thenReturn(menu); when(client.isMenuOpen()).thenReturn(true); when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{e});
        when(menu.getMenuWidth()).thenReturn(150); when(menu.getMenuHeight()).thenReturn(40); when(client.getMouseCanvasPosition()).thenReturn(new Point(50,25)); when(client.getCanvasWidth()).thenReturn(800); when(client.getCanvasHeight()).thenReturn(600);
        BufferedImage canvas=new BufferedImage(800,600,BufferedImage.TYPE_INT_ARGB); var graphics=canvas.createGraphics(); controls.render(graphics); graphics.dispose(); assertNotEquals(0,canvas.getRGB(80,35));
        verify(items).getImage(385); verify(items).getImage(4151); verifyNoInteractions(history); verify(config,never()).setConfiguration(anyString(),anyString(),any());
        org.mockito.ArgumentCaptor<Consumer<MenuEntry>> callback=org.mockito.ArgumentCaptor.forClass(Consumer.class); verify(e).onClick(callback.capture());
        callback.getValue().accept(e); verify(plugin).restoreBankTab(false,"snapshot"); when(plugin.bankLibraryRevision()).thenReturn(1L); callback.getValue().accept(e); verify(plugin,times(1)).restoreBankTab(false,"snapshot");
    }
}
