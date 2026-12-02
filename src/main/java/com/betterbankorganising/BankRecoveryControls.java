package com.betterbankorganising;

import com.betterbankorganising.tabs.TabSprites;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.SpriteID;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.util.Text;

/** Owned title buttons and read-only saved-tab thumbnails beside native submenus. */
@Singleton
public class BankRecoveryControls extends Overlay
{
    private static final String[] ACTIONS = {"Undo", "Redo", "Trash"};
    private final Client client;
    private final BetterBankOrganisingPlugin plugin;
    private final BankEditHistory history;
    private final BankRecovery recovery;
    private final ConfigManager config;
    private final ItemManager items;
    private final TooltipManager tooltips;
    private final BankTagsConfig settings;
    private Widget root;
    private Widget trashIcon;
    private final Widget[] arrows = new Widget[2];
    private final Widget[] backgrounds = new Widget[3], buttons = new Widget[3];
    private final Map<MenuEntry, SavedAction> previews = new WeakHashMap<>();
    private int token = 6_000_000;
    private TitleSpace title;
    private String previewId;
    private volatile BufferedImage preview;

    private final class Context
    {
        final long revision = plugin.bankLibraryRevision(), profile = profile();
        final String account = config.getRSProfileKey();
        final Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        boolean valid()
        {
            return revision == plugin.bankLibraryRevision() && profile == profile() && Objects.equals(account,config.getRSProfileKey())
                && bank != null && bank == client.getWidget(InterfaceID.Bankmain.UNIVERSE) && !bank.isHidden()
                && client.getGameState() == GameState.LOGGED_IN && client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != 15;
        }
    }

    private final class SavedAction
    {
        final BankRecovery.SavedTab saved;
        final boolean trash;
        final int identifier;
        final Context context = new Context();
        SavedAction(BankRecovery.SavedTab saved,boolean trash,int identifier)
        { this.saved = saved; this.trash = trash; this.identifier = identifier; }
    }

    @Inject public BankRecoveryControls(Client client,BetterBankOrganisingPlugin plugin,BankEditHistory history,
        BankRecovery recovery,ConfigManager config,ItemManager items,TooltipManager tooltips,BankTagsConfig settings)
    {
        this.client = client; this.plugin = plugin; this.history = history; this.recovery = recovery;
        this.config = config; this.items = items; this.tooltips = tooltips;
        this.settings = settings;
        setPosition(OverlayPosition.DYNAMIC); setLayer(OverlayLayer.ALWAYS_ON_TOP);
    }

    private long profile() { var p = config.getProfile(); return p == null ? Long.MIN_VALUE : p.getId(); }

    @Subscribe(priority = -95) public void onBeforeRender(BeforeRender event)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        if (bank == null || bank.isHidden() || client.getGameState() != GameState.LOGGED_IN
            || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == 15) { restore(); return; }
        if (root != bank || !widgetsCurrent())
        { restore(); root = bank; build(); }
        net.runelite.api.Point origin = root.getCanvasLocation(); if (origin == null) return;
        Rectangle first = titleButtonBounds(client,root,0);
        int x = first.x, y = first.y;
        Rectangle close = closeBounds();
        int right = close == null ? root.getWidth()-56 : close.x-origin.getX()-26;
        int trashY = close == null ? y : close.y-origin.getY()+Math.max(0,(close.height-21)/2);
        boolean hasTrash;
        try { hasTrash = !recovery.entries(true).isEmpty(); }
        catch (RuntimeException error) { hasTrash = true; }
        boolean[] enabled = {history.canUndo(),history.canRedo(),hasTrash};
        net.runelite.api.Point mouse = client.getMouseCanvasPosition();
        for (int i = 0; i < 3; i++)
        {
            int bx = i == 2 ? right : x+i*26, by = i == 2 ? trashY : y;
            box(backgrounds[i],bx,by,21,21); box(buttons[i],bx,by,21,21);
            Rectangle bounds = backgrounds[i].getBounds();
            boolean over = mouse != null && bounds != null && bounds.contains(mouse.getX(),mouse.getY()) && !client.isMenuOpen();
            backgrounds[i].setSpriteId((over && enabled[i] ? TabSprites.TITLE_BUTTON_HOVER : TabSprites.TITLE_BUTTON).getSpriteId());
            if (i < 2)
            {
                box(arrows[i],bx+3,by+5,15,10);
                arrows[i].setOpacity(enabled[i] ? 0 : 80);
            }
            else
            {
                box(trashIcon,bx+3,by+3,15,15);
                trashIcon.setOpacity(enabled[i] ? 0 : 100);
            }
            buttons[i].setName(i == 2 ? "Last 10 deleted tabs" : "Bank layout history");
            if (over) tooltips.add(new Tooltip(i == 2 ? "Trash: last 10 deleted tabs (click to restore)"
                : enabled[i] ? ACTIONS[i] + " bank organisation change" : "Nothing to " + ACTIONS[i].toLowerCase()));
        }
        Widget heading = client.getWidget(InterfaceID.Bankmain.TITLE);
        if (heading != null && right > x+60)
        {
            if (title == null || title.widget != heading || !title.applied())
            { if (title != null) title.restore(); title = new TitleSpace(heading); }
            title.apply(x+(settings.screenshotButtonPosition()==ScreenshotButtonPosition.TOP_BAR ? 80 : 54),right-5);
        }
    }

    /** Shared title geometry keeps the camera aligned with history and the native tutorial. */
    static Rectangle titleButtonBounds(Client client,Widget bank,int index)
    {
        net.runelite.api.Point origin = bank.getCanvasLocation();
        Widget menu = client.getWidget(InterfaceID.Bankmain.MENU_BUTTON);
        Rectangle bounds = menu == null || menu.isHidden() ? null : menu.getBounds();
        int x = bounds == null ? 80 : bounds.x+bounds.width-origin.getX()+4;
        int y = bounds == null ? 8 : bounds.y-origin.getY()+Math.max(0,(bounds.height-21)/2);
        Widget tutorial = client.getWidget(InterfaceID.Bankmain.BANK_TUT);
        Rectangle tutorialBounds = tutorial == null || tutorial.isHidden()
            || client.getVarbitValue(VarbitID.BANK_HIDEBANKTUT)!=0 ? null : tutorial.getBounds();
        if(tutorialBounds!=null && tutorialBounds.width>0 && tutorialBounds.height>0)
            x = Math.max(x,tutorialBounds.x+tutorialBounds.width-origin.getX()+4);
        return new Rectangle(x+index*26,y,21,21);
    }

    private boolean widgetsCurrent()
    {
        for(Widget widget:backgrounds) if(widget==null || root.getChild(widget.getIndex())!=widget) return false;
        for(Widget widget:buttons) if(widget==null || root.getChild(widget.getIndex())!=widget) return false;
        for(Widget widget:arrows) if(widget==null || root.getChild(widget.getIndex())!=widget) return false;
        return trashIcon!=null && root.getChild(trashIcon.getIndex())==trashIcon;
    }

    private Rectangle closeBounds()
    {
        Widget frame = client.getWidget(InterfaceID.Bankmain.FRAME);
        Widget[] children = frame == null ? null : frame.getChildren();
        if (children != null) for (Widget child : children)
            if (child != null && !child.isHidden() && child.getActions() != null
                && Arrays.stream(child.getActions()).anyMatch("Close"::equals)) return child.getBounds();
        return null;
    }

    private void build()
    {
        for (int i = 0; i < 3; i++)
        {
            backgrounds[i] = root.createChild(-1,WidgetType.GRAPHIC);
            backgrounds[i].setClickMask(0); backgrounds[i].setNoClickThrough(false);
            buttons[i] = root.createChild(-1,WidgetType.TEXT);
            buttons[i].setText("");
            buttons[i].setAction(0,ACTIONS[i]); buttons[i].setClickMask(2); buttons[i].setHasListener(true);
            buttons[i].setNoClickThrough(true); buttons[i].setOnOpListener((JavaScriptCallback) e -> {});
        }
        trashIcon=root.createChild(-1,WidgetType.GRAPHIC);
        trashIcon.setSpriteId(SpriteID.BANK_RAID_SEND_TO_TRASH);
        trashIcon.setClickMask(0); trashIcon.setHasListener(false); trashIcon.setNoClickThrough(false);
        for(int i=0;i<2;i++)
        {
            arrows[i]=root.createChild(-1,WidgetType.GRAPHIC);
            arrows[i].setSpriteId((i==0?TabSprites.UNDO_ARROW:TabSprites.REDO_ARROW).getSpriteId());
            arrows[i].setClickMask(0); arrows[i].setHasListener(false); arrows[i].setNoClickThrough(false);
        }
    }

    private static void box(Widget widget,int x,int y,int width,int height)
    {
        widget.setPos(x,y,0,0); widget.setOriginalWidth(width); widget.setOriginalHeight(height);
        widget.setWidthMode(0); widget.setHeightMode(0); widget.setHidden(false); widget.revalidate();
    }

    @Subscribe(priority = 160) public void onMenuEntryAdded(MenuEntryAdded event)
    {
        previews.remove(event.getMenuEntry());
        if (root == null || event.getActionParam1() != InterfaceID.Bankmain.UNIVERSE) return;
        MenuEntry entry = event.getMenuEntry();
        if (entry.getType() != MenuAction.CC_OP && entry.getType() != MenuAction.CC_OP_LOW_PRIORITY) return;
        for (int i = 0; i < 3; i++)
        {
            Widget button = buttons[i];
            if (button == null || button.isHidden() || root.getChild(event.getActionParam0()) != button || !ACTIONS[i].equals(entry.getOption())) continue;
            Context context = new Context(); int action = i;
            entry.setType(MenuAction.RUNELITE).onClick(clicked -> {
                if (clicked != entry || !context.valid() || root != context.bank || root.getChild(button.getIndex()) != button || button.isHidden()
                    || entry.getType() != MenuAction.RUNELITE || !ACTIONS[action].equals(entry.getOption())
                    || entry.getParam1() != InterfaceID.Bankmain.UNIVERSE || entry.getParam0() != button.getIndex()) return;
                if (action < 2) plugin.undoBankEdit(action == 1);
            });
            if (i == 2) fill(entry.createSubMenu(),true);
            return;
        }
    }

    @Subscribe public void onMenuShouldLeftClick(MenuShouldLeftClick event)
    {
        MenuEntry[] entries = client.getMenuEntries(); if (root == null || entries == null || entries.length == 0) return;
        MenuEntry entry = entries[entries.length-1];
        if (entry.getType() == MenuAction.RUNELITE && buttons[2] != null && !buttons[2].isHidden() && entry.getParam1() == InterfaceID.Bankmain.UNIVERSE
            && entry.getParam0() == buttons[2].getIndex() && root.getChild(entry.getParam0()) == buttons[2] && "Trash".equals(entry.getOption())) event.setForceRightClick(true);
    }

    public void fillStorageMenu(Menu menu) { fill(menu,false); }

    private void fill(Menu menu,boolean trash)
    {
        if (menu == null) return;
        menu.setMenuEntries(new MenuEntry[0]);
        List<BankRecovery.SavedTab> saved;
        try { saved = recovery.entries(trash); }
        catch (RuntimeException error) { menu.createMenuEntry(0).setOption("Could not load saved tabs; data retained").setType(MenuAction.RUNELITE); return; }
        if (saved.isEmpty()) { menu.createMenuEntry(0).setOption(trash ? "Trash is empty" : "Storage is empty").setType(MenuAction.RUNELITE); return; }
        if (saved.size() <= 20) addEntries(menu,saved,trash);
        else for (int i = 0; i < saved.size(); i += 20)
        {
            Menu page = menu.createMenuEntry(0).setOption("Tabs " + (i+1) + "-" + Math.min(i+20,saved.size())).setType(MenuAction.RUNELITE).createSubMenu();
            addEntries(page,saved.subList(i,Math.min(i+20,saved.size())),trash);
        }
    }

    private void addEntries(Menu menu,List<BankRecovery.SavedTab> tabs,boolean trash)
    {
        for (BankRecovery.SavedTab saved : tabs)
        {
            int id = token++;
            MenuEntry entry = menu.createMenuEntry(0).setOption("Restore").setTarget("<col=ff981f>" + Text.removeTags(saved.tab.name) + "</col>")
                .setType(MenuAction.RUNELITE).setIdentifier(id).setParam1(InterfaceID.Bankmain.UNIVERSE).setParam0(-1);
            SavedAction action = new SavedAction(saved,trash,id); previews.put(entry,action);
            entry.onClick(clicked -> { if (clicked == entry && entry.getIdentifier() == id && entry.getType() == MenuAction.RUNELITE
                && "Restore".equals(entry.getOption()) && action.context.valid()) plugin.restoreBankTab(trash,saved.id); });
        }
    }

    private SavedAction hovered(Menu menu,net.runelite.api.Point mouse,int depth)
    {
        if (menu == null || depth > 6) return null;
        MenuEntry[] entries = menu.getMenuEntries(); if (entries == null) return null;
        for (MenuEntry entry : entries)
        { SavedAction child = hovered(entry.getSubMenu(),mouse,depth+1); if (child != null) return child; }
        for (int i = 0; i < entries.length; i++)
        {
            Rectangle row = new Rectangle(menu.getMenuX()+2,menu.getMenuY()+18+(entries.length-1-i)*15,Math.max(0,menu.getMenuWidth()-4),16);
            SavedAction action = previews.get(entries[i]);
            if (menu.getMenuWidth() > 0 && menu.getMenuHeight() > 0 && action != null && row.contains(mouse.getX(),mouse.getY())
                && action.context.valid() && entries[i].getType() == MenuAction.RUNELITE && entries[i].getIdentifier() == action.identifier) return action;
        }
        return null;
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        net.runelite.api.Point mouse = client.getMouseCanvasPosition();
        if (!client.isMenuOpen() || mouse == null) return null;
        SavedAction action = hovered(client.getMenu(),mouse,0); if (action == null) return null;
        if (!action.saved.id.equals(previewId) || preview == null) { previewId = action.saved.id; preview = thumbnail(action.saved); }
        BufferedImage image = preview; if (image == null) return null;
        int width = image.getWidth()+12, height = image.getHeight()+39;
        int x = mouse.getX()+24; if (x+width > client.getCanvasWidth()) x = Math.max(0,mouse.getX()-width-16);
        int y = Math.max(0,Math.min(mouse.getY()-14,client.getCanvasHeight()-height));
        graphics.setColor(new Color(30,24,18,245)); graphics.fillRect(x,y,width,height);
        graphics.setColor(new Color(164,139,88)); graphics.drawRect(x,y,width-1,height-1);
        graphics.setFont(FontManager.getRunescapeSmallFont()); graphics.setColor(new Color(255,215,129));
        String name = action.saved.tab.name; if (name.length() > 34) name = name.substring(0,31)+"...";
        graphics.drawString(name,x+6,y+13); graphics.setColor(new Color(190,180,158));
        graphics.drawString(action.trash ? "Deleted tab" : "Stored tab",x+6,y+26);
        graphics.drawImage(image,x+6,y+32,null); return null;
    }

    private BufferedImage thumbnail(BankRecovery.SavedTab saved)
    {
        Map<Integer,Integer> layout = new TreeMap<>(saved.tab.layout);
        if (saved.layout == null) { int slot = 0; for (int id : saved.tab.itemIds) layout.put(slot++,Math.abs(id)); }
        int last = layout.isEmpty() ? 0 : Math.min(1409,Collections.max(layout.keySet()));
        int height = Math.max(36,((last+8)/8)*36); BufferedImage original = new BufferedImage(384,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D draw = original.createGraphics(); draw.setColor(new Color(75,67,51)); draw.fillRect(0,0,384,height);
        layout.forEach((slot,id) -> {
            if (slot < 0 || slot > 1409 || id <= 0) return;
            var icon = items.getImage(id); if (icon == null) return;
            String key = saved.id; icon.onLoaded(() -> { if (key.equals(previewId)) preview = null; });
            draw.drawImage(icon,(slot%8)*48+6,(slot/8)*36+2,null);
        });
        draw.dispose(); double scale = Math.min(0.75,300d/height);
        BufferedImage result = new BufferedImage(Math.max(1,(int)(384*scale)),Math.max(1,(int)(height*scale)),BufferedImage.TYPE_INT_ARGB);
        Graphics2D small = result.createGraphics(); small.drawImage(original,0,0,result.getWidth(),result.getHeight(),null); small.dispose(); return result;
    }

    @Subscribe public void onWidgetClosed(WidgetClosed event) { if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload()) restore(); }

    public void restore()
    {
        if (title != null) title.restore(); title = null;
        for (Widget widget : backgrounds) if (widget != null) widget.setHidden(true);
        for (Widget widget : buttons) if (widget != null) widget.setHidden(true);
        if (trashIcon != null) trashIcon.setHidden(true);
        trashIcon=null;
        for(Widget arrow:arrows) if(arrow!=null) arrow.setHidden(true);
        Arrays.fill(arrows,null);
        Arrays.fill(backgrounds,null); Arrays.fill(buttons,null); root = null; previews.clear(); preview = null; previewId = null;
    }

    private static final class TitleSpace
    {
        final Widget widget; final int x,width,xMode,widthMode; int appliedX,appliedWidth;
        TitleSpace(Widget widget) { this.widget = widget; x = widget.getOriginalX(); width = widget.getOriginalWidth(); xMode = widget.getXPositionMode(); widthMode = widget.getWidthMode(); }
        boolean applied() { return widget.getOriginalX() == appliedX && widget.getOriginalWidth() == appliedWidth && widget.getXPositionMode() == 0 && widget.getWidthMode() == 0; }
        void apply(int left,int right)
        { appliedX = left; appliedWidth = Math.max(1,right-left); widget.setOriginalX(left); widget.setOriginalWidth(appliedWidth); widget.setXPositionMode(0); widget.setWidthMode(0); widget.revalidate(); }
        void restore() { if (applied()) { widget.setOriginalX(x); widget.setOriginalWidth(width); widget.setXPositionMode(xMode); widget.setWidthMode(widthMode); widget.revalidate(); } }
    }
}
