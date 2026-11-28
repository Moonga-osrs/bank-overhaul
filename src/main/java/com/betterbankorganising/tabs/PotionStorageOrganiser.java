package com.betterbankorganising.tabs;

import com.betterbankorganising.BankTagsConfig;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.api.Client;
import net.runelite.api.EnumID;
import net.runelite.api.FontID;
import net.runelite.api.ScriptID;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.input.MouseWheelListener;

/** Fits native five-component potion cells to category rows without changing actions or IDs. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
class PotionStorageOrganiser
{
    private final Client client;
    private final ItemManager items;
    private final BankTagsConfig config;
    private final PotionDislikes dislikes;
    private final PotionBankSettings bankSettings;
    private final MouseManager mouseManager;
    private final Map<Widget, NativeState> positions = new IdentityHashMap<>();
    private Widget parent;
    private Widget[] nativeChildren;
    private int nativeHeight;
    private int retainedScroll = -1;
    private volatile boolean pending;
    private volatile long generation;
    private final PotionScroll scrolling = new PotionScroll();
    private volatile Rectangle wheelBounds;
    private volatile boolean wheelRegistered;
    private final MouseWheelListener wheelListener = this::onWheel;
    private final AtomicInteger wheelInput = new AtomicInteger();
    private int layoutWidth, layoutHeight, organisedHeight;
    private boolean metricsDirty;
    private final Map<Widget, LocalControl> widgetControls = new IdentityHashMap<>();
    private final Map<MenuEntry, LocalControl> controlEntries = new IdentityHashMap<>();
    private final Map<Widget, String> retiredControls = new java.util.WeakHashMap<>();
    private int nextToken = 10_000;

    private static final class LocalControl
    {
        final Widget widget;
        final String option;
        final Runnable action;
        final int token;
        LocalControl(Widget widget, String option, Runnable action, int token)
        { this.widget = widget; this.option = option; this.action = action; this.token = token; }
    }

    private void control(Widget widget, String option, Runnable action)
    {
        widget.setAction(0, option);
        widget.setClickMask(2);
        widget.setHasListener(true);
        widget.setOnOpListener((JavaScriptCallback) event -> {});
        LocalControl local = new LocalControl(widget, option, action, nextToken++);
        widgetControls.put(widget, local);
    }

    private LocalControl nativeControl(MenuEntry entry)
    {
        // Resolve while the native menu is built, before converting its opcode.
        // The target is display text and is never used as a potion identity.
        LocalControl local = widgetControls.get(entry.getWidget());
        if (local != null && local.option.equals(entry.getOption())) return local;
        if (entry.getWidget() != null) return null;
        if (parent != null && entry.getParam0() >= 0)
        {
            local = widgetControls.get(parent.getChild(entry.getParam0()));
            if (local != null && local.option.equals(entry.getOption())) return local;
        }
        return null;
    }

    void onMenuEntryAdded(MenuEntryAdded event)
    {
        if (event.getActionParam1() != InterfaceID.Bankmain.POTIONSTORE_ITEMS) return;
        MenuEntry entry = event.getMenuEntry();
        if (entry.getType() != MenuAction.CC_OP && entry.getType() != MenuAction.CC_OP_LOW_PRIORITY) return;
        LocalControl local = nativeControl(entry);
        if (local != null)
        {
            entry.setType(MenuAction.RUNELITE).setIdentifier(local.token);
            controlEntries.put(entry, local);
        }
    }

    void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (event.getParam1() != InterfaceID.Bankmain.POTIONSTORE_ITEMS) return;
        LocalControl local = event.getMenuAction() == MenuAction.RUNELITE ? controlEntries.get(event.getMenuEntry()) : null;
        if (local == null || local.token != event.getId() || !local.option.equals(event.getMenuOption()))
        {
            String retiredOption = retiredControls.get(event.getMenuEntry().getWidget());
            if ((event.getMenuAction() == MenuAction.CC_OP || event.getMenuAction() == MenuAction.CC_OP_LOW_PRIORITY)
                && (nativeControl(event.getMenuEntry()) != null
                    || retiredOption != null && retiredOption.equals(event.getMenuOption()))) event.consume();
            return;
        }
        // Consume before doing anything. No local control is a server-side vial op.
        event.consume();
        if (local == null || !local.option.equals(event.getMenuOption()) || parent == null
            || parent != client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS)
            || widgetControls.get(local.widget) != local || local.widget.isSelfHidden()) return;
        Widget[] children = parent.getChildren();
        if (children == null || Arrays.stream(children).noneMatch(w -> w == local.widget)) return;
        local.action.run();
    }

    void register()
    {
        wheelRegistered = true;
        mouseManager.registerMouseWheelListener(wheelListener);
    }

    void unregister()
    {
        wheelRegistered = false;
        wheelBounds = null;
        wheelInput.set(0);
        mouseManager.unregisterMouseWheelListener(wheelListener);
    }

    MouseWheelEvent onWheel(MouseWheelEvent event)
    {
        Rectangle bounds = wheelBounds;
        if (!wheelRegistered || event.isConsumed() || bounds == null || !bounds.contains(event.getPoint()) || client.isMenuOpen()) return event;
        event.consume();
        wheelInput.addAndGet(event.getWheelRotation());
        return event;
    }

    void request() { pending = true; }

    void beginNativeBuild()
    {
        // The native builder deletes/recreates its children. Restoring them first exposes
        // the old layout for a frame and can clamp the organised scroll position.
        int scroll = parent == null ? retainedScroll : parent.getScrollY();
        reset(false);
        retainedScroll = scroll;
    }

    void beginResize()
    {
        if (parent != null) retainedScroll = parent.getScrollY();
    }

    void endResize()
    {
        if (parent == null) return;
        nativeHeight = parent.getScrollHeight();
        if (parent.getWidth() != layoutWidth || parent.getHeight() != layoutHeight) request();
        else metricsDirty = true;
    }

    void tick()
    {
        Widget content = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        if (content == null || content.isHidden()
            || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != PotionStorage.BANKTAB_POTIONSTORE)
        {
            scrolling.clear();
            wheelInput.set(0);
            wheelBounds = null;
            return;
        }
        if (parent != null && parent != content) { beginNativeBuild(); request(); }
        if (parent != null && (parent.getWidth() != layoutWidth || parent.getHeight() != layoutHeight)) pending = true;
        if (pending)
        {
            pending = false;
            restore();
            if (config.organisePotionStorage()) organise(content);
            else
            {
                client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.POTIONSTORE_SCROLLBAR,
                    InterfaceID.Bankmain.POTIONSTORE_ITEMS, content.getScrollY());
                wheelInput.set(0);
            }
            retainedScroll = -1;
        }
        else if (metricsDirty && parent == content)
        {
            // A native resize can reset only the extent. Repair it without replacing cells,
            // buttons or animation state when the viewport itself has not changed.
            content.setScrollHeight(organisedHeight);
            content.setScrollY(Math.max(0, Math.min(retainedScroll >= 0 ? retainedScroll : content.getScrollY(), organisedHeight - content.getHeight())));
            client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.POTIONSTORE_SCROLLBAR,
                InterfaceID.Bankmain.POTIONSTORE_ITEMS, content.getScrollY());
            metricsDirty = false;
            retainedScroll = -1;
        }
        int rotations = wheelInput.getAndSet(0);
        wheelBounds = parent == content && config.smoothPotionScrolling() ? content.getBounds() : null;
        if (parent == content && wheelRegistered && config.smoothPotionScrolling()) scrolling.wheel(content, rotations);
        scrolling.tick(client);
    }

    void restore()
    {
        if (parent == null) return;
        int scroll = retainedScroll >= 0 ? retainedScroll : parent.getScrollY();
        positions.forEach((widget, state) -> state.restore(widget));
        // Only remove our appended headings when these are still the same native widgets.
        Widget[] current = parent.getChildren();
        boolean same = current != null && current.length >= nativeChildren.length;
        for (int i = 0; same && i < nativeChildren.length; i++) same = current[i] == nativeChildren[i];
        if (same)
        {
            parent.setChildren(nativeChildren);
            parent.setScrollHeight(nativeHeight);
            parent.setScrollY(Math.min(parent.getScrollY(), Math.max(0, nativeHeight - parent.getHeight())));
            parent.revalidateScroll();
        }
        reset(false);
        retainedScroll = scroll;
    }

    void clear()
    {
        reset(true);
    }

    private void reset(boolean discardInput)
    {
        generation++;
        positions.clear();
        widgetControls.forEach((widget, local) -> retiredControls.put(widget, local.option));
        widgetControls.clear();
        controlEntries.clear();
        parent = null;
        nativeChildren = null;
        pending = false;
        retainedScroll = -1;
        scrolling.clear();
        wheelBounds = null;
        layoutWidth = layoutHeight = organisedHeight = 0;
        metricsDirty = false;
        if (discardInput) wheelInput.set(0);
    }

    void organise(Widget content)
    {
        Widget[] children = content.getChildren();
        if (children == null) return;
        var finished = client.getEnum(EnumID.POTIONSTORE_POTIONS);
        var unfinished = client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS);
        if (finished == null || unfinished == null) return;
        int count = finished.size() + unfinished.size();
        if (children.length < count * PotionStorage.COMPONENTS_PER_POTION) return;
        List<PotionCategories.Entry> entries = new ArrayList<>();
        int[] finishedIds = finished.getIntVals(), unfinishedIds = unfinished.getIntVals();
        Set<Integer> disliked = dislikes.read();
        Set<Integer> bankPotions = bankSettings.read().keySet();
        int[] potionIds = new int[count];
        for (int i = 0; i < count; i++)
        {
            int[] ids = i < finished.size() ? finishedIds : unfinishedIds;
            int index = i < finished.size() ? i : i - finished.size();
            potionIds[i] = ids != null && index < ids.length ? ids[index] : -1;
            int start = i * PotionStorage.COMPONENTS_PER_POTION;
            Widget item = children[start + 1];
            if (item == null || item.isSelfHidden() || item.getItemId() <= 0) continue;
            entries.add(new PotionCategories.Entry(i, items.getItemComposition(item.getItemId()).getName(), i >= finished.size(), disliked.contains(potionIds[i])));
        }
        if (entries.isEmpty()) return;
        parent = content;
        nativeChildren = children.clone();
        nativeHeight = content.getScrollHeight();
        int width = Math.max(1, content.getWidth());
        // Native script 6360 uses half the container width and a 36px row.
        // Its text widgets extend outside that row; their bounds are not cell dimensions.
        int columns = width >= 380 ? 2 : 1;
        int cellWidth = width / columns;
        Widget vials = null;
        // Native script 6081 appends headings, partial-row backgrounds and full-height
        // dividers after the potion cells. They are not another five-component potion.
        for (int i = count * PotionStorage.COMPONENTS_PER_POTION; i < children.length; i++)
        {
            Widget widget = children[i];
            if (widget == null) continue;
            remember(widget);
            if (vials == null && !widget.isSelfHidden() && widget.getText() != null && widget.getText().contains("Vials:")) vials = widget;
            widget.setHidden(true);
        }
        int y = 4;
        for (PotionCategories.Section section : PotionCategories.sections(entries, config.mergePotionMixes(), config.divinePotionOrder()))
        {
            Widget header = content.createChild(-1, WidgetType.TEXT);
            header.setText(section.title);
            header.setFontId(FontID.BOLD_12);
            header.setTextColor(0xff981f);
            header.setXTextAlignment(0);
            header.setYTextAlignment(1);
            header.setOriginalX(4);
            header.setOriginalY(y);
            header.setOriginalWidth(Math.max(1, width - 8));
            header.setOriginalHeight(20);
            header.revalidate();
            line(content, 0, y + 21, width, 1);
            y += 24;
            for (int i = 0; i < section.entries.size(); i++)
            {
                int start = section.entries.get(i).index * PotionStorage.COMPONENTS_PER_POTION;
                placeCell(children, start, (i % columns) * cellWidth, y + (i / columns) * 36,
                    i % columns == columns - 1 ? width - (columns - 1) * cellWidth : cellWidth, (i / columns) % 2 == 0);
                PotionCategories.Entry entry = section.entries.get(i);
                if (potionIds[entry.index] > 0)
                {
                    dislikeButton(content, children[start + 4], children[start + 1], potionIds[entry.index], entry.disliked);
                    bankButton(content, children[start + 4], children[start + 1], potionIds[entry.index], bankPotions.contains(potionIds[entry.index]));
                }
            }
            int rows = (section.entries.size() + columns - 1) / columns;
            if (columns == 2) line(content, cellWidth, y, 1, rows * 36);
            y += rows * 36 + 8;
        }
        // Keep one original, actionable vial count; native sections can contain duplicates.
        if (vials != null)
        {
            line(content, 0, y, width, 1);
            vials.setHidden(false);
            setBox(vials, 4, y + 4, Math.max(1, width - 8), 20);
            y += 28;
        }
        content.setScrollHeight(Math.max(content.getHeight(), y));
        layoutWidth = content.getWidth();
        layoutHeight = content.getHeight();
        organisedHeight = content.getScrollHeight();
        content.setScrollY(Math.min(retainedScroll >= 0 ? retainedScroll : content.getScrollY(), Math.max(0, content.getScrollHeight() - content.getHeight())));
        content.revalidateScroll();
        if (config.smoothPotionScrolling())
        {
            scrolling.attach(content);
            wheelBounds = content.getBounds();
        }
        client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.POTIONSTORE_SCROLLBAR,
            InterfaceID.Bankmain.POTIONSTORE_ITEMS, content.getScrollY());
    }

    private void line(Widget content, int x, int y, int width, int height)
    {
        Widget line = content.createChild(-1, WidgetType.RECTANGLE);
        line.setTextColor(0x726451);
        line.setFilled(true);
        setBox(line, x, y, width, height);
    }

    private void remember(Widget widget) { positions.computeIfAbsent(widget, NativeState::new); }

    private void dislikeButton(Widget content, Widget favourite, Widget item, int potionId, boolean disliked)
    {
        if (favourite == null || item == null) return;
        Widget button = content.createChild(-1, WidgetType.GRAPHIC);
        button.setSpriteId(disliked ? SpriteID.Thumbs.DOWN_HOVERED : SpriteID.Thumbs.DOWN);
        button.setName(item.getName());
        button.setHasListener(true);
        button.setNoClickThrough(true);
        setBox(button, favourite.getOriginalX() - 16, favourite.getOriginalY(), 13, 12);
        long view = generation;
        PotionDislikes.Scope scope = dislikes.scope();
        control(button, disliked ? "Undo dislike" : "Dislike potion", () -> {
            if (generation != view || parent != content || client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS) != content
                || content.isHidden() || !config.organisePotionStorage()
                || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != PotionStorage.BANKTAB_POTIONSTORE) return;
            if (dislikes.toggle(potionId, scope)) request();
        });
        button.setOnMouseOverListener((JavaScriptCallback) event -> button.setSpriteId(SpriteID.Thumbs.DOWN_HOVERED));
        button.setOnMouseLeaveListener((JavaScriptCallback) event -> button.setSpriteId(disliked ? SpriteID.Thumbs.DOWN_HOVERED : SpriteID.Thumbs.DOWN));
    }

    private void bankButton(Widget content, Widget favourite, Widget item, int potionId, boolean selected)
    {
        if (favourite == null || item == null) return;
        Widget button = content.createChild(-1, WidgetType.TEXT);
        button.setFontId(FontID.BOLD_12);
        button.setText(selected ? "-" : "+");
        button.setTextColor(selected ? 0xff9040 : 0x80e070);
        button.setXTextAlignment(1);
        button.setYTextAlignment(1);
        button.setTextShadowed(true);
        button.setName(item.getName());
        button.setHasListener(true);
        button.setNoClickThrough(true);
        setBox(button, favourite.getOriginalX() - 32, favourite.getOriginalY() - 1, 13, 14);
        long view = generation;
        PotionDislikes.Scope scope = bankSettings.scope();
        control(button, selected ? "Remove from bank" : "Add to bank", () -> {
            if (view != generation || parent != content || content.isHidden() || !config.organisePotionStorage()
                || client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS) != content
                || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != PotionStorage.BANKTAB_POTIONSTORE) return;
            if (bankSettings.select(potionId, !selected, scope))
            {
                request();
                String name = net.runelite.client.util.Text.removeTags(item.getName() == null ? "Potion" : item.getName());
                client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "",
                    selected ? name + " removed from the bank view."
                        : name + " added as an extra shortcut in Main. Existing bank stacks stay in their own tabs. This shortcut follows Take from storage.", null);
            }

        });
    }

    private void placeCell(Widget[] children, int start, int x, int y, int width, boolean alternate)
    {
        int[][] boxes = {{x, y, width, 36}, {x + 1, y + 2, 36, 32},
            {x + 38, y + 2, Math.max(1, width - 40), 16},
            {x + 38, y + 21, Math.max(1, width - 88), 14},
            {x + width - 16, y + 21, 13, 12}};
        for (int part = 0; part < PotionStorage.COMPONENTS_PER_POTION; part++)
        {
            Widget w = children[start + part];
            if (w == null) continue;
            remember(w);
            int[] box = boxes[part];
            setBox(w, box[0], box[1], box[2], box[3]);
            if (part == 0) w.setSpriteId(alternate ? 897 : 297);
        }
    }

    private static void setBox(Widget widget, int x, int y, int width, int height)
    {
        widget.setPos(x, y, 0, 0);
        widget.setOriginalWidth(width);
        widget.setOriginalHeight(height);
        widget.setWidthMode(0);
        widget.setHeightMode(0);
        widget.revalidate();
    }

    private static final class NativeState
    {
        final int x, y, width, height, xMode, yMode, widthMode, heightMode, sprite;
        final boolean hidden;
        NativeState(Widget w)
        {
            x = w.getOriginalX(); y = w.getOriginalY(); width = w.getOriginalWidth(); height = w.getOriginalHeight();
            xMode = w.getXPositionMode(); yMode = w.getYPositionMode(); widthMode = w.getWidthMode(); heightMode = w.getHeightMode();
            sprite = w.getSpriteId(); hidden = w.isSelfHidden();
        }
        void restore(Widget w)
        {
            w.setPos(x, y, xMode, yMode);
            w.setOriginalWidth(width); w.setOriginalHeight(height);
            w.setWidthMode(widthMode); w.setHeightMode(heightMode);
            w.setSpriteId(sprite); w.setHidden(hidden); w.revalidate();
        }
    }
}
