package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.util.*;
import java.util.function.IntUnaryOperator;
import net.runelite.api.Client;
import net.runelite.api.ScriptID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.*;

/** Temporary native item widgets inside the bank grid; no tag/layout or bank-container writes. */
final class BankSetupPreview
{
    private final Client client;
    private final IntUnaryOperator quantity;
    private Widget parent;
    private Widget viewport;
    private final List<Widget> pool = new ArrayList<>();
    private final Map<Widget, Boolean> visibility = new IdentityHashMap<>();
    private boolean active;
    private int scrollHeight, scroll;

    BankSetupPreview(Client client, IntUnaryOperator quantity) { this.client = client; this.quantity = quantity; }

    void show(Widget content, Layout layout)
    {
        if (layout == null) { restore(); return; }
        Widget root = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        if (root == null || root.getCanvasLocation() == null || content.getCanvasLocation() == null) { restore(); return; }
        boolean replaced = parent != root || pool.stream().anyMatch(w -> parent.getChild(w.getIndex()) != w);
        if (replaced || viewport != content)
        { restore(); if (replaced) pool.clear(); parent = root; viewport = content; }
        if (!active)
        {
            scrollHeight = content.getScrollHeight(); scroll = content.getScrollY();
            Widget[] children = content.getChildren();
            if (children != null) for (int i = 0; i < Math.min(children.length, 1438); i++)
                if (children[i] != null && !pool.contains(children[i])) visibility.put(children[i], children[i].isSelfHidden());
            active = true;
        }
        visibility.keySet().forEach(w -> w.setHidden(true));
        pool.forEach(w -> w.setHidden(true));
        int[] items = layout.getLayout();
        int count = 0;
        for (int pos = 0; pos < Math.min(items.length, 1410); pos++) if (items[pos] > 0)
        {
            Widget item;
            if (count < pool.size()) item = pool.get(count);
            else { item = root.createChild(-1, WidgetType.GRAPHIC); pool.add(item); }
            count++;
            int available = Math.max(0, quantity.applyAsInt(items[pos]));
            item.setItemId(items[pos]); item.setItemQuantity(available > 0 ? available : 1);
            item.setItemQuantityMode(available > 0 ? ItemQuantityMode.STACKABLE : ItemQuantityMode.NEVER);
            item.setOpacity(available > 0 ? 0 : 120);
            int top = (pos / 8) * 36;
            item.setPos(content.getCanvasLocation().getX() - root.getCanvasLocation().getX() + 51 + (pos % 8) * 48,
                content.getCanvasLocation().getY() - root.getCanvasLocation().getY() + top, 0, 0);
            item.setOriginalWidth(36); item.setOriginalHeight(32); item.setWidthMode(0); item.setHeightMode(0);
            item.clearActions(); item.setClickMask(0); item.setHasListener(false); item.setNoClickThrough(true);
            item.setName(""); item.setHidden(top + 32 > content.getHeight()); item.revalidate();
        }
        int height = Math.max(content.getHeight(), ((Math.min(items.length, 1410) + 7) / 8) * 36);
        if (content.getScrollHeight() != height || content.getScrollY() != 0)
        {
            content.setScrollHeight(height); content.setScrollY(0);
            client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, 0);
        }
    }

    boolean owns(int component, int child)
    {
        return component == InterfaceID.Bankmain.UNIVERSE && parent != null
            && pool.stream().anyMatch(w -> w.getIndex() == child && parent.getChild(child) == w);
    }

    void restore()
    {
        pool.forEach(w -> w.setHidden(true));
        if (!active) return;
        visibility.forEach((widget, hidden) -> {
            if (viewport.getChild(widget.getIndex()) == widget) widget.setHidden(hidden);
        });
        visibility.clear(); active = false;
        if (viewport == client.getWidget(InterfaceID.Bankmain.ITEMS))
        {
            viewport.setScrollHeight(scrollHeight);
            viewport.setScrollY(Math.max(0, Math.min(scroll, scrollHeight - viewport.getHeight())));
            client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, viewport.getScrollY());
        }
    }
}
