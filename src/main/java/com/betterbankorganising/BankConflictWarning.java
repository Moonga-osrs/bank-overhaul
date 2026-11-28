package com.betterbankorganising;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.util.Text;

/** A non-interactive warning in the gap immediately above the native bank tabs. */
@Singleton
public class BankConflictWarning extends Overlay
{
    static final List<String> CONFLICTS = Arrays.asList("Bank Tag Folders", "Bank Tag Layouts", "Bank Tags", "Potion Storage", "Bank Screenshot");
    private final Client client;
    private final PluginManager plugins;
    private final TooltipManager tooltips;

    @Inject public BankConflictWarning(Client client, PluginManager plugins, TooltipManager tooltips)
    {
        this.client = client; this.plugins = plugins; this.tooltips = tooltips;
        setPosition(OverlayPosition.DYNAMIC); setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    List<String> enabledConflicts()
    {
        Set<String> found = new HashSet<>();
        for (Plugin plugin : plugins.getPlugins())
        {
                String name = Text.removeTags(plugin.getName()).trim();
                for (String conflict : CONFLICTS)
                    if (conflict.equalsIgnoreCase(name) && (plugins.isPluginEnabled(plugin) || plugins.isPluginActive(plugin))) found.add(conflict);
        }
        List<String> result = new ArrayList<>();
        for (String name : CONFLICTS) if (found.contains(name)) result.add(name);
        return result;
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        Widget tabs = client.getWidget(InterfaceID.Bankmain.TABS);
        if (bank == null || bank.isHidden() || tabs == null || tabs.isHidden()
            || bank.getCanvasLocation() == null || tabs.getCanvasLocation() == null) return null;
        List<String> active = enabledConflicts();
        if (active.isEmpty()) return null;
        graphics.setFont(FontManager.getRunescapeSmallFont());
        FontMetrics metrics = graphics.getFontMetrics();
        int width = Math.max(1, bank.getWidth() - 100);
        String text = "Disable: " + String.join(", ", active);
        if (metrics.stringWidth(text) > width - 8) text = "Disable " + active.size() + " conflicting plugins (hover)";
        int x = bank.getCanvasLocation().getX() + 50;
        int bottom = tabs.getCanvasLocation().getY() - 1;
        Rectangle bounds = new Rectangle(x, Math.max(0, bottom - metrics.getHeight() - 2), width, metrics.getHeight() + 2);
        graphics.setColor(new Color(30, 20, 15, 235)); graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        graphics.setColor(new Color(255, 150, 90));
        graphics.drawString(text, x + 4, bounds.y + metrics.getAscent() + 1);
        net.runelite.api.Point mouse = client.getMouseCanvasPosition();
        if (!client.isMenuOpen() && mouse != null && bounds.contains(mouse.getX(), mouse.getY()))
            tooltips.add(new Tooltip("Disable these plugins:<br>" + String.join("<br>", active)
                + "<br>Better banking may behave incorrectly while they are enabled."));
        return null;
    }
}
