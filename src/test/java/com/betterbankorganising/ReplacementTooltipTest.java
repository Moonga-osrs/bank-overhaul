package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.awt.Rectangle;
import java.util.concurrent.TimeUnit;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ReplacementTooltipTest
{
    private final Client client = mock(Client.class);
    private final BetterBankOrganisingPlugin plugin = mock(BetterBankOrganisingPlugin.class);
    private final ItemManager items = mock(ItemManager.class);
    private final TagManager tags = mock(TagManager.class);
    private final BankTagsConfig settings = mock(BankTagsConfig.class);
    private final ConfigManager profiles = mock(ConfigManager.class);
    private final TooltipManager tooltips = mock(TooltipManager.class);
    private final Widget bank = mock(Widget.class), parent = mock(Widget.class), cell = mock(Widget.class), second = mock(Widget.class);
    private final MenuEntry entry = mock(MenuEntry.class);
    private final Layout layout = new Layout("pvm", new int[]{21021,21021});
    private final long[] nanos = {0};
    private final ReplacementTooltip overlay = new ReplacementTooltip(client, plugin, items, tags,
        new ItemReplacementRules(settings), settings, profiles, tooltips, () -> nanos[0]);

    @Before public void setup()
    {
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bank);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent);
        when(parent.getChild(0)).thenReturn(cell); when(parent.getChild(1)).thenReturn(second);
        when(parent.getBounds()).thenReturn(new Rectangle(50,50,300,250));
        when(cell.getBounds()).thenReturn(new Rectangle(90,110,40,36)); when(second.getBounds()).thenReturn(new Rectangle(140,110,40,36));
        when(cell.getItemId()).thenReturn(24666); when(second.getItemId()).thenReturn(24666);
        when(client.getMouseCanvasPosition()).thenReturn(new Point(100,120));
        when(client.getMenuEntries()).thenReturn(new MenuEntry[]{entry});
        when(entry.getParam1()).thenReturn(InterfaceID.Bankmain.ITEMS);
        when(plugin.getActiveTag()).thenReturn("pvm"); when(plugin.getActiveLayout()).thenReturn(layout);
        when(profiles.getRSProfileKey()).thenReturn("synthetic-a");
        when(items.canonicalize(anyInt())).thenAnswer(i -> i.getArgument(0));
        when(settings.cosmeticReplacements()).thenReturn(true); when(settings.replacementTooltipDelay()).thenReturn(3);
        ItemComposition saved = mock(ItemComposition.class), shown = mock(ItemComposition.class);
        when(saved.getName()).thenReturn("Ancestral robe top"); when(shown.getName()).thenReturn("Twisted ancestral robe top");
        when(items.getItemComposition(21021)).thenReturn(saved); when(items.getItemComposition(24666)).thenReturn(shown);
    }

    private void at(long millis) { nanos[0] = TimeUnit.MILLISECONDS.toNanos(millis); overlay.render(null); }

    @Test public void waitsExactlyThreeSecondsThenExplainsTheSavedAndShownItem()
    {
        at(0); at(2999); verifyNoInteractions(tooltips);
        at(3000);
        ArgumentCaptor<Tooltip> text = ArgumentCaptor.forClass(Tooltip.class); verify(tooltips).add(text.capture());
        assertEquals("Saved: Ancestral robe top<br>Shown: Twisted ancestral robe top<br>Temporary replacement. Right-click: Save shown item.", text.getValue().getText());
        verify(profiles, never()).setConfiguration(anyString(), anyString(), anyString());
    }

    @Test public void movingToAnotherCopyOrLeavingTheItemStartsANewWait()
    {
        at(0); at(2000);
        when(entry.getParam0()).thenReturn(1); when(client.getMouseCanvasPosition()).thenReturn(new Point(150,120));
        at(2500); at(5499); verifyNoInteractions(tooltips); at(5500); verify(tooltips).add(any());
        clearInvocations(tooltips); when(client.getMouseCanvasPosition()).thenReturn(new Point(250,120)); at(6000);
        when(client.getMouseCanvasPosition()).thenReturn(new Point(150,120)); at(7000); at(9999); verifyNoInteractions(tooltips);
        at(10000); verify(tooltips).add(any());
    }

    @Test public void menusDraggingAndBankClosureResetTheTimer()
    {
        at(0); when(client.isMenuOpen()).thenReturn(true); at(4000); verifyNoInteractions(tooltips);
        when(client.isMenuOpen()).thenReturn(false); at(5000); at(7999); verifyNoInteractions(tooltips);
        when(client.getDraggedWidget()).thenReturn(cell); at(8000);
        when(client.getDraggedWidget()).thenReturn(null); at(9000); at(11999); verifyNoInteractions(tooltips);
        when(bank.isHidden()).thenReturn(true); at(12000);
        when(bank.isHidden()).thenReturn(false); at(13000); at(15999); verifyNoInteractions(tooltips);
        at(16000); verify(tooltips).add(any());
    }

    @Test public void accountAndTabChangesDoNotReuseAnOldHover()
    {
        at(0); when(profiles.getRSProfileKey()).thenReturn("synthetic-b"); at(3000); at(5999); verifyNoInteractions(tooltips);
        when(plugin.getActiveLayout()).thenReturn(new Layout("pvm", new int[]{21021,21021}));
        at(6000); at(8999); verifyNoInteractions(tooltips); at(9000); verify(tooltips).add(any());
        clearInvocations(tooltips); overlay.reset(); at(10000); at(12999); verifyNoInteractions(tooltips);
    }

    @Test public void configuredDelayChangesRestartTheWaitAndZeroIsImmediate()
    {
        at(0); when(settings.replacementTooltipDelay()).thenReturn(1); at(2000); at(2999); verifyNoInteractions(tooltips);
        at(3000); verify(tooltips).add(any());
        clearInvocations(tooltips); overlay.reset(); when(settings.replacementTooltipDelay()).thenReturn(0); at(4000); verify(tooltips).add(any());
    }

    @Test public void normalItemsDisabledRulesStorageAndOtherWidgetsNeverGetTheExplanation()
    {
        when(cell.getItemId()).thenReturn(21021); at(0); at(4000); verifyNoInteractions(tooltips);
        when(cell.getItemId()).thenReturn(24666); when(settings.cosmeticReplacements()).thenReturn(false); at(5000); at(9000); verifyNoInteractions(tooltips);
        when(settings.cosmeticReplacements()).thenReturn(true); when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(15); at(10000); at(14000); verifyNoInteractions(tooltips);
        when(client.getVarbitValue(VarbitID.BANK_CURRENTTAB)).thenReturn(0); when(entry.getParam1()).thenReturn(InterfaceID.Bankside.ITEMS); at(15000); at(19000); verifyNoInteractions(tooltips);
    }

    @Test public void nonLayoutTabUsesOriginalMembershipAndViewportClipping()
    {
        when(plugin.getActiveLayout()).thenReturn(null); when(tags.requestedItemFor(24666,"pvm")).thenReturn(21021);
        when(parent.getBounds()).thenReturn(new Rectangle(50,50,40,40)); at(0); at(4000); verifyNoInteractions(tooltips);
        when(parent.getBounds()).thenReturn(new Rectangle(50,50,300,250)); at(5000); at(7999); verifyNoInteractions(tooltips);
        at(8000); verify(tooltips).add(any());
    }

    @Test public void markersHighlightOnlyVisibleTemporaryCounterpartsWithoutWaitingOrSaving()
    {
        when(parent.getChildren()).thenReturn(new Widget[]{cell,second}); when(second.getIndex()).thenReturn(1);
        when(second.getItemId()).thenReturn(21021);
        java.awt.image.BufferedImage picture=new java.awt.image.BufferedImage(400,350,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics=picture.createGraphics();
        overlay.render(graphics); graphics.dispose();
        assertNotEquals(0,picture.getRGB(127,112)); assertEquals(0,picture.getRGB(177,112));
        verifyNoInteractions(tooltips); verify(plugin,never()).saveShownReplacement(anyInt(),anyInt(),anyInt());
        when(settings.cosmeticReplacements()).thenReturn(false);
        picture=new java.awt.image.BufferedImage(400,350,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        graphics=picture.createGraphics(); overlay.render(graphics); graphics.dispose();
        assertEquals(0,picture.getRGB(127,112));
    }

    @Test public void saveMenuIsExplicitAndRejectsChangedLayoutsAccountsItemsAndDisabledRules()
    {
        when(plugin.getOptions()).thenReturn(BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        MenuEntry action=mock(MenuEntry.class,RETURNS_SELF);
        when(client.createMenuEntry(-1)).thenReturn(action);
        net.runelite.api.events.MenuEntryAdded event=mock(net.runelite.api.events.MenuEntryAdded.class);
        when(event.getActionParam1()).thenReturn(InterfaceID.Bankmain.ITEMS); when(event.getOption()).thenReturn("Examine");
        when(event.getTarget()).thenReturn("Twisted ancestral robe top");
        overlay.onMenuEntryAdded(event); verify(action).setOption("Save shown item");
        ArgumentCaptor<java.util.function.Consumer<MenuEntry>> callback=ArgumentCaptor.forClass(java.util.function.Consumer.class);
        verify(action).onClick(callback.capture());
        verify(plugin,never()).saveShownReplacement(anyInt(),anyInt(),anyInt());
        callback.getValue().accept(action); verify(plugin).saveShownReplacement(0,21021,24666);
        when(profiles.getRSProfileKey()).thenReturn("changed"); callback.getValue().accept(action);
        when(profiles.getRSProfileKey()).thenReturn("synthetic-a");
        layout.setItemAtPos(21024,0); callback.getValue().accept(action); layout.setItemAtPos(21021,0);
        when(cell.getItemId()).thenReturn(21021); callback.getValue().accept(action); when(cell.getItemId()).thenReturn(24666);
        when(settings.cosmeticReplacements()).thenReturn(false); callback.getValue().accept(action);
        verify(plugin,times(1)).saveShownReplacement(anyInt(),anyInt(),anyInt());
        clearInvocations(client); overlay.onMenuEntryAdded(event); verify(client,never()).createMenuEntry(anyInt());
    }
}
