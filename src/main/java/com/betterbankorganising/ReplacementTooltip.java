package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Color;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuEntry;
import net.runelite.api.MenuAction;
import net.runelite.api.events.MenuEntryAdded;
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

/** Marks temporary counterparts and explains them; saving requires an explicit menu action. */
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
        if (graphics != null && ready(bank,parent,tag)) drawMarkers(graphics,parent,tag,plugin.getActiveLayout());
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
                + "<br>Shown: " + Text.removeTags(items.getItemComposition(shown).getName())
                + "<br>Temporary replacement. Right-click: Save shown item."));
        return null;
    }

    private boolean ready(Widget bank,Widget parent,String tag)
    {
        return client.getGameState()==GameState.LOGGED_IN && bank!=null && !bank.isHidden()
            && parent!=null && !parent.isHidden() && tag!=null && !"tagtabs".equals(tag)
            && client.getVarbitValue(VarbitID.BANK_CURRENTTAB)!=15;
    }

    private int savedFor(Widget cell,int slot,String tag,Layout layout)
    {
        if(cell==null || cell.isHidden() || cell.getItemId()<=0) return -1;
        int shown=items.canonicalize(cell.getItemId());
        int saved=layout==null ? tags.requestedItemFor(shown,tag) : layout.getItemAtPos(slot);
        if(saved<=0) return -1;
        saved=items.canonicalize(saved);
        return saved!=shown && rules.enabled(saved) && rules.candidates(saved).contains(shown) ? saved : -1;
    }

    private void drawMarkers(Graphics2D graphics,Widget parent,String tag,Layout layout)
    {
        Widget[] cells=parent.getChildren(); Rectangle viewport=parent.getBounds();
        if(cells==null || viewport==null || client.getDraggedWidget()!=null) return;
        Graphics2D g=(Graphics2D)graphics.create();
        try
        {
            g.clip(viewport); g.setColor(new Color(80,210,230));
            for(Widget cell:cells)
            {
                if(cell==null || cell.isHidden()) continue;
                Rectangle bounds=cell.getBounds();
                if(bounds==null || !viewport.intersects(bounds) || savedFor(cell,cell.getIndex(),tag,layout)<=0) continue;
                int x=bounds.x+bounds.width-7,y=bounds.y+2;
                g.fillPolygon(new int[]{x,x+5,x+5},new int[]{y,y,y+5},3);
            }
        }
        finally { g.dispose(); }
    }

    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        if(event.getActionParam1()!=InterfaceID.Bankmain.ITEMS || !BankItemMenus.isTagAnchor(client,event)) return;
        Widget bank=client.getWidget(InterfaceID.Bankmain.UNIVERSE), parent=client.getWidget(InterfaceID.Bankmain.ITEMS);
        String tag=plugin.getActiveTag(); Layout layout=plugin.getActiveLayout();
        if(!ready(bank,parent,tag) || (plugin.getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)==0) return;
        int slot=event.getActionParam0(); Widget cell=parent.getChild(slot);
        int saved=savedFor(cell,slot,tag,layout);
        if(saved<=0) return;
        int shown=items.canonicalize(cell.getItemId());
        long session=plugin.bankLibraryRevision();
        var currentProfile=profiles.getProfile(); long profileId=currentProfile==null?Long.MIN_VALUE:currentProfile.getId();
        String accountKey=profiles.getRSProfileKey();
        client.createMenuEntry(-1).setOption("Save shown item").setTarget(event.getTarget())
            .setType(MenuAction.RUNELITE).setParam0(slot).setParam1(InterfaceID.Bankmain.ITEMS).setItemId(shown)
            .onClick(clicked->{
                var nowProfile=profiles.getProfile();
                if(session!=plugin.bankLibraryRevision() || profileId!=(nowProfile==null?Long.MIN_VALUE:nowProfile.getId())
                    || !Objects.equals(accountKey,profiles.getRSProfileKey()) || !Objects.equals(tag,plugin.getActiveTag())
                    || layout!=plugin.getActiveLayout() || bank!=client.getWidget(InterfaceID.Bankmain.UNIVERSE)
                    || parent!=client.getWidget(InterfaceID.Bankmain.ITEMS) || !ready(bank,parent,tag)
                    || parent.getChild(slot)!=cell || cell.isHidden() || items.canonicalize(cell.getItemId())!=shown
                    || savedFor(cell,slot,tag,layout)!=saved) return;
                plugin.saveShownReplacement(slot,saved,shown);
            });
    }

    private static boolean contains(Rectangle bounds, Point mouse)
    { return bounds != null && bounds.contains(mouse.getX(), mouse.getY()); }

    public void reset()
    { hovered = bankRoot = null; hoveredLayout = null; hoveredTag = account = null; since = 0; }
}
