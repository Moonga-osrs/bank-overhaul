package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuEntry;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.util.Text;

/** Delayed explanation of a temporary counterpart; no actions or data changes. */
@Singleton
public class ReplacementTooltip extends Overlay
{
    private final Client client;
    private final BetterBankOrganisingPlugin plugin;
    private final ItemManager items;
    private final TagManager tags;
    private final ItemReplacementRules rules;
    private final BankTagsConfig settings;
    private final ConfigManager profiles;
    private final TooltipManager tooltips;
    private final LongSupplier clock;
    private Widget hovered, bankRoot;
    private Layout hoveredLayout;
    private String hoveredTag, account;
    private long profile, since;
    private int savedItem, shownItem, delay;

    @Inject public ReplacementTooltip(Client client, BetterBankOrganisingPlugin plugin, ItemManager items, TagManager tags,
        ItemReplacementRules rules, BankTagsConfig settings, ConfigManager profiles, TooltipManager tooltips)
    { this(client, plugin, items, tags, rules, settings, profiles, tooltips, System::nanoTime); }

    ReplacementTooltip(Client client, BetterBankOrganisingPlugin plugin, ItemManager items, TagManager tags,
        ItemReplacementRules rules, BankTagsConfig settings, ConfigManager profiles, TooltipManager tooltips, LongSupplier clock)
    {
        this.client = client; this.plugin = plugin; this.items = items; this.tags = tags; this.rules = rules;
        this.settings = settings; this.profiles = profiles; this.tooltips = tooltips; this.clock = clock;
        setPosition(OverlayPosition.DYNAMIC); setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE), parent = client.getWidget(InterfaceID.Bankmain.ITEMS);
        String tag = plugin.getActiveTag();
        MenuEntry[] menu = client.getMenuEntries();
        if (client.getGameState() != GameState.LOGGED_IN || bank == null || bank.isHidden() || parent == null || parent.isHidden()
            || tag == null || client.isMenuOpen() || client.getDraggedWidget() != null
            || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == 15 || menu == null || menu.length == 0)
        { reset(); return null; }
        MenuEntry entry = menu[menu.length - 1];
        if (entry.getParam1() != InterfaceID.Bankmain.ITEMS || entry.getParam0() < 0) { reset(); return null; }
        Widget cell = parent.getChild(entry.getParam0());
        Point mouse = client.getMouseCanvasPosition();
        if (cell == null || cell.isHidden() || cell.getItemId() <= 0 || mouse == null
            || !contains(parent.getBounds(), mouse) || !contains(cell.getBounds(), mouse)) { reset(); return null; }
        Layout layout = plugin.getActiveLayout();
        int shown = items.canonicalize(cell.getItemId());
        int saved = layout == null ? tags.requestedItemFor(shown, tag) : layout.getItemAtPos(entry.getParam0());
        if (saved <= 0) { reset(); return null; }
        saved = items.canonicalize(saved);
        if (saved == shown || !rules.enabled(saved) || !rules.candidates(saved).contains(shown)) { reset(); return null; }
        var activeProfile = profiles.getProfile();
        long now = clock.getAsLong(), currentProfile = activeProfile == null ? Long.MIN_VALUE : activeProfile.getId();
        String currentAccount = profiles.getRSProfileKey();
        int seconds = Math.max(0, Math.min(30, settings.replacementTooltipDelay()));
        if (hovered != cell || bankRoot != bank || hoveredLayout != layout || !Objects.equals(hoveredTag, tag)
            || !Objects.equals(account, currentAccount) || profile != currentProfile || savedItem != saved || shownItem != shown || delay != seconds)
        {
            hovered = cell; bankRoot = bank; hoveredLayout = layout; hoveredTag = tag; account = currentAccount;
            profile = currentProfile; savedItem = saved; shownItem = shown; delay = seconds; since = now;
        }
        if (now - since >= TimeUnit.SECONDS.toNanos(seconds))
            tooltips.add(new Tooltip("Saved: " + Text.removeTags(items.getItemComposition(saved).getName())
                + "<br>Shown: " + Text.removeTags(items.getItemComposition(shown).getName())));
        return null;
    }

    private static boolean contains(Rectangle bounds, Point mouse)
    { return bounds != null && bounds.contains(mouse.getX(), mouse.getY()); }

    public void reset()
    { hovered = bankRoot = null; hoveredLayout = null; hoveredTag = account = null; since = 0; }
}
