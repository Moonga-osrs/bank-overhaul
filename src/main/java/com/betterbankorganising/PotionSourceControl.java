package com.betterbankorganising;

import com.betterbankorganising.tabs.TabSprites;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.bank.BankSearch;

/** A local withdrawal preference, independent of whether the native storage interface is visible. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
public final class PotionSourceControl
{
    static final String OPEN = "Take from storage: On", CLOSE = "Take from storage: Off";
    private final Client client;
    private final BankTagsConfig preferences;
    private final ConfigManager config;
    private final BankSearch search;
    private Widget root, mark;
    private int nextToken = 3_000_000;
    private volatile boolean refresh;
    private final Map<Integer, Selection> actions = new LinkedHashMap<>();

    private static final class Selection
    {
        final boolean enabled;
        final long profile;
        final String account;
        final Widget button;
        final MenuEntry entry;
        Selection(boolean enabled, long profile, String account, Widget button, MenuEntry entry) { this.enabled = enabled; this.profile = profile; this.account = account; this.button = button; this.entry = entry; }
    }

    private long profile() { return config.getProfile() == null ? Long.MIN_VALUE : config.getProfile().getId(); }

    public void migratePreference()
    {
        String legacy = config.getConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "potionSource");
        if (legacy != null)
        {
            config.setConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "takeFromStorage", "POTION_STORAGE".equals(legacy));
            config.unsetConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "potionSource");
        }
        config.unsetConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "potionSourceFallback");
    }

    @Subscribe(priority = -18)
    public void onBeforeRender(BeforeRender event)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE), button = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        button = displayedButton(button);
        if (bank == null || bank.isHidden() || button == null || client.getGameState() != GameState.LOGGED_IN)
        { if (mark != null) mark.setHidden(true); return; }
        if (root != bank || mark == null || root.getChild(mark.getIndex()) != mark)
        {
            if (mark != null) mark.setHidden(true);
            root = bank; mark = bank.createChild(-1, WidgetType.GRAPHIC);
            mark.setClickMask(0); mark.setHasListener(false); mark.setNoClickThrough(false);
        }
        Point origin = root.getCanvasLocation(), position = button.getCanvasLocation();
        if (origin == null || position == null) { mark.setHidden(true); return; }
        mark.setPos(position.getX() - origin.getX() + button.getWidth() - 13, position.getY() - origin.getY() - 3, 0, 0);
        mark.setOriginalWidth(12); mark.setOriginalHeight(12); mark.setWidthMode(0); mark.setHeightMode(0);
        mark.setSpriteId(preferences.takeFromStorage()
            ? TabSprites.POTION_SOURCE_OPEN.getSpriteId() : TabSprites.POTION_SOURCE_CLOSED.getSpriteId());
        mark.setHidden(false); mark.revalidate();
    }

    @Subscribe
    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        if (event.getActionParam1() != InterfaceID.Bankmain.POTIONSTORE_BUTTON || event.getIdentifier() != 1
            || event.getMenuEntry().getType() != MenuAction.CC_OP) return;
        Widget button = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        if (button == null || displayedButton(button) == null) return;
        if (!client.isMenuOpen() && actions.size() > 64) actions.clear();
        boolean target = !preferences.takeFromStorage();
        int token = nextToken++;
        // Insert below the native Open action so an ordinary left click still opens the interface.
        MenuEntry entry = client.createMenuEntry(-2).setOption(target ? OPEN : CLOSE)
            .setTarget("Potion Storage").setType(MenuAction.RUNELITE).setIdentifier(token)
            .setParam1(InterfaceID.Bankmain.POTIONSTORE_BUTTON).setParam0(-1);
        actions.put(token, new Selection(target, profile(), config.getRSProfileKey(), button, entry));
    }

    @Subscribe(priority = 150)
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (event.getParam1() != InterfaceID.Bankmain.POTIONSTORE_BUTTON || event.getMenuAction() != MenuAction.RUNELITE
            || (!OPEN.equals(event.getMenuOption()) && !CLOSE.equals(event.getMenuOption()))) return;
        Selection selected = actions.get(event.getId());
        if (selected == null || selected.entry != event.getMenuEntry()
            || !Objects.equals(event.getMenuOption(), selected.enabled ? OPEN : CLOSE)) return;
        event.consume();
        Widget button = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_BUTTON);
        if (selected == null || selected.profile != profile() || !Objects.equals(selected.account, config.getRSProfileKey())
            || client.getGameState() != GameState.LOGGED_IN || button == null || button != selected.button || displayedButton(button) == null
            || !Objects.equals(event.getMenuOption(), selected.enabled ? OPEN : CLOSE)) return;
        config.setConfiguration(BetterBankOrganisingPlugin.CONFIG_GROUP, "takeFromStorage", selected.enabled);
        refresh = true;
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (BetterBankOrganisingPlugin.CONFIG_GROUP.equals(event.getGroup())
            && "takeFromStorage".equals(event.getKey())) refresh = true;
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (!refresh) return;
        refresh = false;
        if (client.getGameState() == GameState.LOGGED_IN && client.getWidget(InterfaceID.Bankmain.ITEMS) != null) search.layoutBank();
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event) { if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload()) restore(); }

    public void restore() { if (mark != null) mark.setHidden(true); root = mark = null; actions.clear(); refresh = false; }

    private Widget displayedButton(Widget button)
    { return button == null || button.isHidden() ? null : button; }
}
