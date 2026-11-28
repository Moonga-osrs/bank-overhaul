package com.betterbankorganising;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.*;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BankConflictWarningTest
{
    @PluginDescriptor(name = "Bank Tag Folders") static class Folders extends Plugin {}
    @PluginDescriptor(name = "Bank Tag Layouts") static class Layouts extends Plugin {}
    @PluginDescriptor(name = "Bank Tags") static class Tags extends Plugin {}
    @PluginDescriptor(name = "Potion Storage") static class Storage extends Plugin {}
    @PluginDescriptor(name = "Bank Screenshot") static class Screenshot extends Plugin {}
    @PluginDescriptor(name = "Unrelated bank plugin") static class Unrelated extends Plugin {}
    static class EnhancedTags extends Tags { @Override public String getName() { return "Bank Tags"; } }
    private final Client client = mock(Client.class);
    private final PluginManager manager = mock(PluginManager.class);
    private final TooltipManager tooltips = new TooltipManager();
    private final BankConflictWarning warning = new BankConflictWarning(client, manager, tooltips);

    @Test public void detectsOnlyEnabledOrRunningRequestedPluginsIncludingEnhancedClasses()
    {
        java.util.List<Plugin> plugins = Arrays.asList(new Folders(), new Layouts(), new EnhancedTags(), new Storage(), new Screenshot(), new Unrelated());
        when(manager.getPlugins()).thenReturn(plugins);
        for (Plugin plugin : plugins) when(manager.isPluginEnabled(plugin)).thenReturn(true);
        assertEquals(BankConflictWarning.CONFLICTS, warning.enabledConflicts());
        when(manager.isPluginEnabled(plugins.get(0))).thenReturn(false);
        assertFalse(warning.enabledConflicts().contains("Bank Tag Folders"));
        when(manager.isPluginActive(plugins.get(0))).thenReturn(true);
        assertTrue(warning.enabledConflicts().contains("Bank Tag Folders"));
        for (Plugin plugin : plugins) {when(manager.isPluginEnabled(plugin)).thenReturn(false); when(manager.isPluginActive(plugin)).thenReturn(false);}
        assertTrue(warning.enabledConflicts().isEmpty());
        verify(manager, never()).setPluginEnabled(any(), anyBoolean());
    }

    @Test public void warningIsAboveNativeTabsAndDisappearsWhenDisabledOrBankHidden()
    {
        Plugin plugin = new Storage(); when(manager.getPlugins()).thenReturn(Collections.singleton(plugin));
        when(manager.isPluginEnabled(plugin)).thenReturn(true);
        Widget bank = mock(Widget.class), tabs = mock(Widget.class);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bank);
        when(client.getWidget(InterfaceID.Bankmain.TABS)).thenReturn(tabs);
        when(bank.getCanvasLocation()).thenReturn(new net.runelite.api.Point(20, 40)); when(bank.getWidth()).thenReturn(500);
        when(tabs.getCanvasLocation()).thenReturn(new net.runelite.api.Point(70, 85));
        when(client.getMouseCanvasPosition()).thenReturn(new net.runelite.api.Point(80, 80));
        BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB); Graphics2D graphics = image.createGraphics();
        warning.render(graphics);
        assertEquals(1, tooltips.getTooltips().size());
        assertNotEquals(0, image.getRGB(75, 80)); assertEquals(0, image.getRGB(75, 85));
        tooltips.clear(); when(manager.isPluginEnabled(plugin)).thenReturn(false);
        warning.render(graphics); assertTrue(tooltips.getTooltips().isEmpty());
        when(manager.isPluginEnabled(plugin)).thenReturn(true); when(bank.isHidden()).thenReturn(true);
        warning.render(graphics); assertTrue(tooltips.getTooltips().isEmpty()); graphics.dispose();
    }
}
