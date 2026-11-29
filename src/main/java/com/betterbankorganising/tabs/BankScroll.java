package com.betterbankorganising.tabs;

import com.betterbankorganising.BankTagsConfig;
import com.betterbankorganising.BetterBankOrganisingPlugin;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptID;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.MouseManager;
import net.runelite.client.input.MouseWheelListener;

/** Smooth only the bank item viewport; native tab strips and Potion Storage keep their own scrolling. */
@Singleton
public class BankScroll
{
    private final Client client;
    private final BankTagsConfig config;
    private final BetterBankOrganisingPlugin plugin;
    private final MouseManager mouse;
    private final PotionScroll animation;
    private final AtomicInteger wheel = new AtomicInteger();
    private final MouseWheelListener listener = this::onWheel;
    private volatile Rectangle bounds;
    private volatile boolean registered, reset;
    private Widget content;
    private String tag;
    private int tab = -1;
    private boolean viewKnown;
    private String viewTag;
    private int viewTab;

    @Inject public BankScroll(Client client, BankTagsConfig config, BetterBankOrganisingPlugin plugin, MouseManager mouse)
    { this(client, config, plugin, mouse, new PotionScroll(InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS)); }

    BankScroll(Client client, BankTagsConfig config, BetterBankOrganisingPlugin plugin, MouseManager mouse, PotionScroll animation)
    { this.client = client; this.config = config; this.plugin = plugin; this.mouse = mouse; this.animation = animation; }

    public void register()
    {
        if (registered) return;
        registered = true; mouse.registerMouseWheelListener(listener);
    }

    public void unregister()
    {
        if (registered) mouse.unregisterMouseWheelListener(listener);
        registered = false; bounds = null; wheel.set(0); reset = true; viewKnown = false;
    }

    public void restore() { clear(); viewKnown = false; }

    MouseWheelEvent onWheel(MouseWheelEvent event)
    {
        Rectangle area = bounds;
        if (!registered || event.isConsumed() || area == null || !area.contains(event.getPoint())
            || client.isMenuOpen() || event.getWheelRotation() == 0) return event;
        event.consume();
        wheel.accumulateAndGet(event.getWheelRotation(), (a, b) -> (int)Math.max(-10000L, Math.min(10000L, (long)a + b)));
        return event;
    }

    @Subscribe(priority = -30)
    public void onBeforeRender(BeforeRender event)
    {
        if (reset) { clear(); reset = false; }
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE), items = client.getWidget(InterfaceID.Bankmain.ITEMS);
        int currentTab = client.getVarbitValue(VarbitID.BANK_CURRENTTAB);
        if (!registered || client.getGameState() != GameState.LOGGED_IN || bank == null || bank.isHidden())
        { clear(); viewKnown = false; return; }
        String currentTag = plugin.getActiveTag();
        if (items == null || items.isHidden() || currentTab == PotionStorage.BANKTAB_POTIONSTORE)
        {
            clear();
            if (currentTab == PotionStorage.BANKTAB_POTIONSTORE) { viewKnown = true; viewTab = currentTab; viewTag = currentTag; }
            return;
        }
        if (viewKnown && (viewTab != currentTab || !Objects.equals(viewTag,currentTag)))
        {
            clear();
            items.setScrollY(0);
            client.setVarcIntValue(VarClientID.BANK_SCROLLPOS,0);
            if (client.getWidget(InterfaceID.Bankmain.SCROLLBAR) != null)
                client.runScript(ScriptID.UPDATE_SCROLLBAR,InterfaceID.Bankmain.SCROLLBAR,InterfaceID.Bankmain.ITEMS,0);
        }
        viewKnown = true; viewTab = currentTab; viewTag = currentTag;
        if (!config.smoothBankScrolling())
        { clear(); return; }
        if (content != items || tab != currentTab || !Objects.equals(tag, currentTag))
        { clear(); content = items; tab = currentTab; tag = currentTag; animation.attach(items); }
        if (client.isMenuOpen() || client.getMouseCurrentButton() != 0 || client.isDraggingWidget())
        { bounds = null; wheel.set(0); animation.attach(items); return; }
        Rectangle area = items.getBounds();
        if (area != null)
        {
            area = new Rectangle(area);
            if (config.tabs()) { area.x += 51; area.width -= 51; }
            Widget scrollbar = client.getWidget(InterfaceID.Bankmain.SCROLLBAR);
            Rectangle bar = scrollbar == null ? null : scrollbar.getBounds();
            if (bar != null && bar.height > 0)
            {
                int top = Math.max(area.y, bar.y), bottom = Math.min(area.y + area.height, bar.y + bar.height);
                area.width = Math.min(area.x + area.width, bar.x) - area.x; area.y = top; area.height = bottom - top;
            }
        }
        bounds = area != null && area.width > 0 && area.height > 0 && items.getScrollHeight() > items.getHeight() ? area : null;
        int rotations = wheel.getAndSet(0);
        if (bounds != null) animation.wheel(items, rotations);
        int before = items.getScrollY(); animation.tick(client);
        if (items.getScrollY() != before) client.setVarcIntValue(VarClientID.BANK_SCROLLPOS, items.getScrollY());
    }

    @Subscribe public void onConfigChanged(ConfigChanged event)
    {
        if (BetterBankOrganisingPlugin.CONFIG_GROUP.equals(event.getGroup()) && "smoothBankScrolling".equals(event.getKey()))
        { bounds = null; wheel.set(0); reset = true; }
    }

    @Subscribe public void onWidgetClosed(WidgetClosed event)
    { if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload()) { clear(); viewKnown = false; } }

    @Subscribe public void onScriptPreFired(ScriptPreFired event)
    { if (event.getScriptId() == ScriptID.BANKMAIN_BUILD || event.getScriptId() == ScriptID.BANKMAIN_FINISHBUILDING) clear(); }

    private void clear() { bounds = null; wheel.set(0); animation.clear(); content = null; tag = null; tab = -1; }
}
