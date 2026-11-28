package com.betterbankorganising.tabs;

import net.runelite.api.Client;
import net.runelite.api.ScriptID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import java.util.function.LongSupplier;

/** Ease wheel input over client frames while leaving native scrollbar dragging in control. */
final class PotionScroll
{
    private Widget content;
    private int target, last;
    private boolean moving;
    private final LongSupplier clock;
    private long lastNanos;
    private final int scrollbarId, contentId;

    PotionScroll() { this(System::nanoTime); }
    PotionScroll(LongSupplier clock) { this(InterfaceID.Bankmain.POTIONSTORE_SCROLLBAR, InterfaceID.Bankmain.POTIONSTORE_ITEMS, clock); }
    PotionScroll(int scrollbarId, int contentId) { this(scrollbarId, contentId, System::nanoTime); }
    PotionScroll(int scrollbarId, int contentId, LongSupplier clock)
    { this.clock = clock; this.scrollbarId = scrollbarId; this.contentId = contentId; }

    void attach(Widget widget)
    {
        content = widget;
        target = last = widget.getScrollY();
        moving = false;
    }

    void clear() { content = null; moving = false; }

    void wheel(Widget widget, int rotations)
    {
        if (content != widget || rotations == 0) return;
        if (!moving || widget.getScrollY() != last)
        {
            target = widget.getScrollY();
            lastNanos = clock.getAsLong();
        }
        int max = Math.max(0, widget.getScrollHeight() - widget.getHeight());
        target = (int)Math.max(0L, Math.min(max, (long)target + rotations * 36L));
        last = widget.getScrollY();
        moving = true;
    }

    void tick(Client client)
    {
        if (!moving || content == null) return;
        int current = content.getScrollY();
        if (content.isHidden() || current != last) { moving = false; return; }
        target = Math.max(0, Math.min(target, Math.max(0, content.getScrollHeight() - content.getHeight())));
        int delta = target - current;
        if (delta == 0) { moving = false; return; }
        long now = clock.getAsLong();
        double elapsed = Math.max(1_000_000L, Math.min(50_000_000L, now - lastNanos));
        lastNanos = now;
        int step = Math.max(1, (int)Math.ceil(Math.abs(delta) * (1 - Math.exp(-elapsed / 45_000_000.0))));
        last = current + Integer.signum(delta) * Math.min(step, Math.abs(delta));
        content.setScrollY(last);
        client.runScript(ScriptID.UPDATE_SCROLLBAR, scrollbarId, contentId, last);
        moving = last != target;
    }
}
