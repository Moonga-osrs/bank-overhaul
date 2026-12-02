package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import com.betterbankorganising.tabs.TabSprites;
import java.awt.Rectangle;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;

/** Fixed tag footer. Preview widgets never participate in banking or persist a layout. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
public final class SetupToolbar
{
    static final int FOOTER = 40;
    public static final int CAMERA_STRIP_SPACE = 46;
    private static final String[] LABELS = {"Auto layout", "Gear layout"};
    private static final String[] OPTIONS = {"Apply auto layout", "Apply gear layout", "Screenshot current tab", "Import bank tag tabs from RuneLite", "Save all shown replacements"};
    @Inject private net.runelite.client.ui.overlay.tooltip.TooltipManager tooltips;
    private final Client client;
    private final BetterBankOrganisingPlugin plugin;
    private final ConfigManager config;
    private final BankTagsConfig settings;
    private Widget root;
    private Widget cameraIcon;
    private final Widget[] buttons = new Widget[3], backgrounds = new Widget[2];
    private BankSetupPreview bankPreview;
    private final List<Widget> owned = new ArrayList<>();
    private final Map<Widget, Reservation> reservations = new IdentityHashMap<>();
    private final Map<Integer, Click> clicks = new LinkedHashMap<>();
    private int nextToken = 2_000_000, hover = -1;
    private String tag, account;
    private long profile;
    private Layout preview;
    private boolean setupEmpty;
    private int replacementCount;

    private static final class Click
    {
        final int button;
        final Widget widget;
        final String tag, account;
        final long profile;
        final int nativeTab;
        final MenuEntry entry;
        Click(int button, Widget widget, String tag, String account, long profile, int nativeTab, MenuEntry entry)
        { this.button = button; this.widget = widget; this.tag = tag; this.account = account; this.profile = profile; this.nativeTab = nativeTab; this.entry = entry; }
    }

    private long profile() { return config.getProfile() == null ? Long.MIN_VALUE : config.getProfile().getId(); }

    @Subscribe(priority = -20)
    public void onBeforeRender(BeforeRender event)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        Widget content = client.getWidget(InterfaceID.Bankmain.ITEMS);
        String active = plugin.getActiveTag();
        if (bank == null || bank.isHidden() || content == null || content.isHidden()
            || client.getGameState() != GameState.LOGGED_IN || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == 15)
        { hide(); return; }
        if (root != bank || buttons[0] == null || root.getChild(buttons[0].getIndex()) != buttons[0])
        { hide(); owned.clear(); Arrays.fill(buttons, null); root = bank; build(); }
        String currentAccount = config.getRSProfileKey(); long currentProfile = profile();
        if (!Objects.equals(tag, active) || !Objects.equals(account, currentAccount) || profile != currentProfile)
        {
            hover = -1; preview = null; clicks.clear();
            if (bankPreview != null) bankPreview.restore();
            setupEmpty = active != null && plugin.isSetupTabEmpty(active);
            replacementCount = plugin.shownReplacementCount(active);
        }
        tag = active; account = currentAccount; profile = currentProfile;
        net.runelite.api.Point origin = root.getCanvasLocation(), location = content.getCanvasLocation();
        if (origin == null || location == null) { hide(); return; }
        Reservation old = reservations.get(content);
        int bottom = nativeControlsTop(location.getY() + (old != null && old.applied(content) ? old.fullHeight : content.getHeight()));
        int left = location.getX() - origin.getX();
        Widget camera = buttons[2];
        Widget scrollbar = client.getWidget(InterfaceID.Bankmain.SCROLLBAR);
        Widget anchor = cameraAnchor();
        net.runelite.api.Point anchorPosition = anchor == null ? null : anchor.getCanvasLocation();
        int cameraX = anchorPosition == null ? left + 1 : anchorPosition.getX() - origin.getX() + (anchor.getWidth() - 39) / 2;
        int cameraY = (anchorPosition == null ? bottom : anchorPosition.getY()) - origin.getY() - CAMERA_STRIP_SPACE;
        boolean titleCamera = settings.screenshotButtonPosition() == ScreenshotButtonPosition.TOP_BAR;
        boolean underTabs = settings.screenshotButtonPosition() == null || settings.screenshotButtonPosition() == ScreenshotButtonPosition.UNDER_TABS;
        boolean cameraEnabled = settings.screenshotButtonPosition() != ScreenshotButtonPosition.OFF;
        if (titleCamera)
        {
            Rectangle bounds = BankRecoveryControls.titleButtonBounds(client,root,2);
            box(camera,bounds.x,bounds.y,21,21);
            box(cameraIcon,bounds.x+3,bounds.y+3,15,15);
        }
        else if (underTabs)
        {
            box(camera, cameraX, cameraY, 39, 40);
            box(cameraIcon, cameraX + 9, cameraY + 10, 20, 20);
        }
        else box(camera, left + content.getWidth() - 25, bottom - origin.getY() - 25, 20, 20);
        cameraIcon.setHidden(!cameraEnabled || !(underTabs || titleCamera));
        camera.setName(active == null ? "Bank" : "<col=ff981f>" + active + "</col>"); camera.setHidden(!cameraEnabled);
        net.runelite.api.Point mouse = client.getMouseCanvasPosition();
        Rectangle cameraBounds = camera.getBounds();
        boolean cameraHover = mouse != null && cameraBounds != null && cameraBounds.contains(mouse.getX(), mouse.getY());
        camera.setSpriteId(titleCamera
            ? (cameraHover ? TabSprites.TITLE_BUTTON_HOVER : TabSprites.TITLE_BUTTON).getSpriteId()
            : underTabs
            ? (cameraHover ? TabSprites.TAB_BACKGROUND_ACTIVE : TabSprites.TAB_BACKGROUND).getSpriteId()
            : (cameraHover ? TabSprites.CAMERA_HOVER : TabSprites.CAMERA).getSpriteId());
        cameraIcon.setSpriteId(cameraHover ? TabSprites.CAMERA_HOVER.getSpriteId() : TabSprites.CAMERA.getSpriteId());
        if (!plugin.hasBankTabs())
        {
            hover = -1; preview = null;
            if (bankPreview != null) bankPreview.restore();
            buttons[1].setHidden(true); backgrounds[1].setHidden(true);
            int footerTop = bottom - FOOTER;
            boolean resized = reserve(content, Math.max(1, footerTop - location.getY()));
            if (scrollbar != null && scrollbar.getCanvasLocation() != null)
                resized |= reserve(scrollbar, Math.max(1, footerTop - scrollbar.getCanvasLocation().getY()));
            if (resized) client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, content.getScrollY());
            int width = Math.min(300, Math.max(1, content.getWidth() - 64));
            int x = left + (content.getWidth() - width) / 2;
            int y = footerTop - origin.getY() + 6;
            box(backgrounds[0], x, y, width, 28); box(buttons[0], x + 1, y + 1, width - 2, 26);
            backgrounds[0].setHidden(false); buttons[0].setHidden(false);
            buttons[0].setText(OPTIONS[3]); buttons[0].setAction(0, OPTIONS[3]); buttons[0].setName("Current RuneLite profile");
            Rectangle bounds = buttons[0].getBounds();
            boolean over = mouse != null && bounds != null && bounds.contains(mouse.getX(), mouse.getY()) && !client.isMenuOpen();
            backgrounds[0].setTextColor(over ? 0x756347 : 0x564b3b);
            buttons[0].setTextColor(over ? 0xffdf86 : 0xffb84d);
            if (over && tooltips != null) tooltips.add(new net.runelite.client.ui.overlay.tooltip.Tooltip(
                "Import Bank Tags and Inventory Setups from your current RuneLite profile.<br>You will be asked to confirm first."));
            return;
        }
        if(replacementCount>0 && active!=null && !"tagtabs".equals(active)
            && (plugin.getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)!=0)
        {
            hover=-1; preview=null; if(bankPreview!=null) bankPreview.restore();
            buttons[1].setHidden(true); backgrounds[1].setHidden(true);
            int footerTop=bottom-FOOTER;
            boolean resized=reserve(content,Math.max(1,footerTop-location.getY()));
            if(scrollbar!=null && scrollbar.getCanvasLocation()!=null)
                resized|=reserve(scrollbar,Math.max(1,footerTop-scrollbar.getCanvasLocation().getY()));
            if(resized) client.runScript(ScriptID.UPDATE_SCROLLBAR,InterfaceID.Bankmain.SCROLLBAR,InterfaceID.Bankmain.ITEMS,content.getScrollY());
            int width=Math.min(300,Math.max(1,content.getWidth()-32));
            int x=left+(content.getWidth()-width)/2,y=footerTop-origin.getY()+6;
            box(backgrounds[0],x,y,width,28); box(buttons[0],x+1,y+1,width-2,26);
            backgrounds[0].setHidden(false); buttons[0].setHidden(false);
            buttons[0].setText(OPTIONS[4]+" ("+replacementCount+")"); buttons[0].setAction(0,OPTIONS[4]); buttons[0].setName(active);
            Rectangle bounds=buttons[0].getBounds();
            boolean over=mouse!=null && bounds!=null && bounds.contains(mouse.getX(),mouse.getY()) && !client.isMenuOpen();
            backgrounds[0].setTextColor(over?0x756347:0x564b3b); buttons[0].setTextColor(over?0xffdf86:0xffb84d);
            if(over && tooltips!=null) tooltips.add(new net.runelite.client.ui.overlay.tooltip.Tooltip(
                "Save every shown replacement in this tab, including items outside the viewport.<br>You can undo this change."));
            return;
        }
        buttons[0].setText(settings.autoLayoutStyle() == AutoLayoutStyle.PRESETS ? "Presets" : "Zigzag"); buttons[0].setAction(0, OPTIONS[0]);
        if (!setupEmpty || active == null || "tagtabs".equals(active)
            || (plugin.getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS) == 0)
        { hideSetup(); return; }
        int footerTop = bottom - FOOTER;
        boolean resized = reserve(content, Math.max(1, footerTop - location.getY()));
        if (scrollbar != null && scrollbar.getCanvasLocation() != null)
            resized |= reserve(scrollbar, Math.max(1, footerTop - scrollbar.getCanvasLocation().getY()));
        if (resized) client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, content.getScrollY());
        int y = footerTop - origin.getY();
        int width = Math.max(60, Math.min(104, (content.getWidth() - 30) / 2));
        int x = left + (content.getWidth() - (2 * width + 12)) / 2;
        int nextHover = -1;
        for (int i = 0; i < 2; i++)
        {
            box(backgrounds[i], x + i * (width + 12), y + 6, width, 28);
            box(buttons[i], x + i * (width + 12) + 1, y + 7, width - 2, 26);
            backgrounds[i].setHidden(false); buttons[i].setHidden(false);
            buttons[i].setName("<col=ff981f>" + tag + "</col>");
            Rectangle bounds = buttons[i].getBounds();
            boolean over = mouse != null && bounds != null && bounds.contains(mouse.getX(), mouse.getY()) && !client.isMenuOpen();
            backgrounds[i].setTextColor(over ? 0x756347 : 0x564b3b);
            buttons[i].setTextColor(over ? 0xffdf86 : 0xffb84d);
            if (over && i < 2) nextHover = i;
        }
        if (hover != nextHover)
        {
            hover = nextHover;
            preview = hover < 0 ? null : plugin.previewSetup(tag, hover == 0 ? SetupFormat.AUTO : SetupFormat.EQUIPMENT);
        }
        if (bankPreview == null) bankPreview = new BankSetupPreview(client, plugin::previewItemCount);
        if (hover >= 0) bankPreview.show(content, preview); else bankPreview.restore();
    }

    private Widget cameraAnchor()
    {
        Widget top = null;
        for (int id : new int[]{InterfaceID.Bankmain.POTIONSTORE_BUTTON, InterfaceID.Bankmain.INCINERATOR_TARGET,
            InterfaceID.Bankmain.POPUP_BUTTON_OUT, InterfaceID.Bankmain.GIM_STORAGE})
        {
            if (id == InterfaceID.Bankmain.POTIONSTORE_BUTTON && settings.potionStorageButtonPosition() != null
                && settings.potionStorageButtonPosition() != PotionStorageButtonPosition.SHOW
                && client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != 15) continue;
            Widget candidate = client.getWidget(id);
            if (candidate == null || candidate.isHidden() || candidate.getCanvasLocation() == null) continue;
            if (top == null || candidate.getCanvasLocation().getY() < top.getCanvasLocation().getY()) top = candidate;
        }
        return top;
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        setupEmpty = tag != null && plugin.isSetupTabEmpty(tag);
        replacementCount = plugin.shownReplacementCount(tag);
        if (hover >= 0 && tag != null && Objects.equals(account, config.getRSProfileKey()) && profile == profile())
            preview = plugin.previewSetup(tag, hover == 0 ? SetupFormat.AUTO : SetupFormat.EQUIPMENT);
    }

    private void build()
    {
        for (int i = 0; i < 2; i++)
        {
            backgrounds[i] = create(WidgetType.RECTANGLE); backgrounds[i].setFilled(true);
            buttons[i] = create(WidgetType.TEXT);
            buttons[i].setFontId(FontID.BOLD_12); buttons[i].setText(LABELS[i]);
            buttons[i].setXTextAlignment(1); buttons[i].setYTextAlignment(1); buttons[i].setTextShadowed(true);
            buttons[i].setAction(0, OPTIONS[i]); buttons[i].setClickMask(2); buttons[i].setHasListener(true);
            buttons[i].setNoClickThrough(true);
            buttons[i].setOnOpListener((JavaScriptCallback) event -> {});
        }
        buttons[2] = create(WidgetType.GRAPHIC);
        buttons[2].setSpriteId(TabSprites.TAB_BACKGROUND.getSpriteId());
        buttons[2].setAction(0, OPTIONS[2]); buttons[2].setClickMask(2); buttons[2].setHasListener(true);
        buttons[2].setNoClickThrough(true); buttons[2].setOnOpListener((JavaScriptCallback) event -> {});
        cameraIcon = create(WidgetType.GRAPHIC); cameraIcon.setSpriteId(TabSprites.CAMERA.getSpriteId());
        cameraIcon.setClickMask(0); cameraIcon.setHasListener(false); cameraIcon.setNoClickThrough(false);
    }

    private Widget create(int type)
    {
        Widget widget = root.createChild(-1, type); owned.add(widget); widget.setHidden(true); return widget;
    }

    private static void box(Widget widget, int x, int y, int width, int height)
    {
        widget.setPos(x, y, 0, 0); widget.setOriginalWidth(Math.max(1, width)); widget.setOriginalHeight(Math.max(1, height));
        widget.setWidthMode(0); widget.setHeightMode(0); widget.revalidate();
    }

    @Subscribe(priority = 150)
    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        if (event.getActionParam1() != InterfaceID.Bankmain.UNIVERSE || root == null) return;
        MenuEntry entry = event.getMenuEntry();
        if (entry.getType() != MenuAction.CC_OP && entry.getType() != MenuAction.CC_OP_LOW_PRIORITY) return;
        Widget widget = root.getChild(entry.getParam0());
        for (int i = 0; i < 3; i++)
        {
            int action = i == 0 && OPTIONS[4].equals(entry.getOption()) ? 4 : i == 0 && OPTIONS[3].equals(entry.getOption()) ? 3 : i;
            if (widget == null || widget != buttons[i] || !OPTIONS[action].equals(entry.getOption())) continue;
            if (!client.isMenuOpen() && clicks.size() > 128) clicks.clear();
            int token = nextToken++;
            clicks.put(token, new Click(action, widget, tag, account, profile, client.getVarbitValue(VarbitID.BANK_CURRENTTAB), entry));
            entry.setType(MenuAction.RUNELITE).setIdentifier(token); return;
        }
    }

    @Subscribe(priority = 150)
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (bankPreview != null && bankPreview.owns(event.getParam1(), event.getParam0())
            && (event.getMenuAction() == MenuAction.CC_OP || event.getMenuAction() == MenuAction.CC_OP_LOW_PRIORITY)) { event.consume(); return; }
        if (event.getParam1() != InterfaceID.Bankmain.UNIVERSE) return;
        Click click = clicks.get(event.getId());
        if (click == null || click.entry != event.getMenuEntry() || event.getMenuAction() != MenuAction.RUNELITE
            || !OPTIONS[click.button].equals(event.getMenuOption())) return;
        event.consume();
        if (event.getParam0() != click.widget.getIndex()
            || event.getMenuEntry().getWidget() != null && event.getMenuEntry().getWidget() != click.widget
            || root != client.getWidget(InterfaceID.Bankmain.UNIVERSE) || root.isHidden() || click.widget.isHidden()
            || client.getGameState() != GameState.LOGGED_IN || click.nativeTab != client.getVarbitValue(VarbitID.BANK_CURRENTTAB)
            || root.getChild(click.widget.getIndex()) != click.widget || !Objects.equals(click.tag, plugin.getActiveTag())
            || !Objects.equals(click.account, config.getRSProfileKey()) || click.profile != profile()) return;
        hover = -1; preview = null; if (bankPreview != null) bankPreview.restore();
        if (click.button == 2) plugin.takeCurrentTabScreenshot();
        else if(click.button==4) { plugin.saveAllShownReplacements(click.tag); replacementCount=plugin.shownReplacementCount(click.tag); }
        else if (click.button == 3) { if (!plugin.hasBankTabs()) plugin.importFromRuneLite(); }
        else if (plugin.isSetupTabEmpty(click.tag) && (plugin.getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS) != 0)
        {
            plugin.addCurrentSetupToTab(click.tag, click.button == 0 ? SetupFormat.AUTO : SetupFormat.EQUIPMENT);
            setupEmpty = false;
        }
    }

    private int nativeControlsTop(int fallback)
    {
        for (int id : new int[]{InterfaceID.Bankmain.SWAP_INSERT, InterfaceID.Bankmain.QUANTITY1, InterfaceID.Bankmain.SEARCH})
        {
            Widget control = client.getWidget(id);
            if (control != null && control.getCanvasLocation() != null) return control.getCanvasLocation().getY();
        }
        return fallback;
    }

    private boolean reserve(Widget widget, int pixels)
    {
        Reservation current = reservations.get(widget);
        if (current != null && current.applied(widget) && current.appliedHeight == pixels) return false;
        if (current != null) current.restore(widget);
        Reservation reservation = new Reservation(widget, pixels); reservations.put(widget, reservation); reservation.apply(widget);
        return true;
    }

    static final class Reservation
    {
        final int height, mode, appliedHeight, appliedMode = 0, y, yMode, top, fullHeight;
        Reservation(Widget widget) { this(widget, Math.max(1, widget.getHeight() - FOOTER)); }
        Reservation(Widget widget, int pixels)
        {
            height = widget.getOriginalHeight(); mode = widget.getHeightMode();
            fullHeight = widget.getHeight();
            appliedHeight = Math.max(1, pixels);
            y = widget.getOriginalY(); yMode = widget.getYPositionMode();
            top = yMode == 0 ? y : widget.getRelativeY();
        }
        boolean applied(Widget widget)
        {
            return widget.getOriginalHeight() == appliedHeight && widget.getHeightMode() == 0
                && widget.getOriginalY() == top && widget.getYPositionMode() == 0;
        }
        void apply(Widget widget)
        {
            widget.setOriginalHeight(appliedHeight); widget.setHeightMode(0);
            widget.setOriginalY(top); widget.setYPositionMode(0); widget.revalidate();
        }
        void restore(Widget widget)
        {
            if (widget.getOriginalHeight() == appliedHeight && widget.getHeightMode() == 0)
            { widget.setOriginalHeight(height); widget.setHeightMode(mode); }
            if (widget.getOriginalY() == top && widget.getYPositionMode() == 0)
            { widget.setOriginalY(y); widget.setYPositionMode(yMode); }
            widget.revalidate();
        }
    }

    private void hide()
    {
        owned.forEach(w -> w.setHidden(true)); hover = -1; preview = null; clicks.clear();
        if (bankPreview != null) bankPreview.restore();
        boolean resized = !reservations.isEmpty();
        reservations.forEach((widget, reservation) -> reservation.restore(widget)); reservations.clear();
        Widget content = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (resized && content != null)
            client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, content.getScrollY());
    }

    private void hideSetup()
    {
        for (int i = 0; i < 2; i++) { buttons[i].setHidden(true); backgrounds[i].setHidden(true); }
        hover = -1; preview = null;
        if (bankPreview != null) bankPreview.restore();
        boolean resized = !reservations.isEmpty();
        reservations.forEach((widget, reservation) -> reservation.restore(widget)); reservations.clear();
        Widget content = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (resized && content != null)
            client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, content.getScrollY());
    }

    @Subscribe(priority = 200)
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (event.getScriptId() == ScriptID.BANKMAIN_BUILD || event.getScriptId() == ScriptID.BANKMAIN_FINISHBUILDING)
        { if (bankPreview != null) bankPreview.restore(); reservations.forEach((widget, reservation) -> reservation.restore(widget)); reservations.clear(); }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event) { if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload()) restore(); }

    public void restore() { hide(); tag = account = null; root = null; Arrays.fill(buttons, null); owned.clear(); }
}
