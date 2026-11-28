package com.betterbankorganising.tabs;

import com.betterbankorganising.BetterBankOrganisingPlugin;
import com.betterbankorganising.BankTag;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.RequiredArgsConstructor;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.WidgetConfig;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;

/** Client-only potion widgets whose withdrawal target follows the configured source. */
@Singleton
@RequiredArgsConstructor(onConstructor = @__(@Inject))
public class PotionBankView
{
    private final Client client;
    private final ItemManager items;
    private final BetterBankOrganisingPlugin plugin;
    private final PotionStorage storage;
    private final PotionBankSettings settings;
    private Widget parent;
    private final List<Widget> pool = new ArrayList<>();
    private final Map<Widget, SpareState> originals = new IdentityHashMap<>();
    private final Map<Widget, SpareState> dropStrips = new IdentityHashMap<>();
    private final Map<Widget, java.awt.Point> mainPositions = new IdentityHashMap<>();
    private final Map<Widget, java.awt.Point> movedPositions = new IdentityHashMap<>();
    private final Map<Integer, String> frameKeys = new HashMap<>();
    private final Map<String, Widget> frameWidgets = new HashMap<>();
    private final Map<String, Integer> frameSections = new HashMap<>();
    private final Set<Widget> virtualHistory = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean pressing, releaseSeen;
    private String pressedEntry;
    private int pressedItem = -1;
    private PotionDislikes.Scope pressedScope;
    // Native bank item children precede separators, labels and drop strips.
    private static final int ITEM_CHILDREN = 1410;
    private final Map<Integer, Potion> shown = new HashMap<>();
    private PotionDislikes.Scope scope;
    private int nativeHeight, extendedHeight;
    private Map<Integer, Set<Integer>> pendingTabs;
    private PotionDislikes.Scope pendingTabScope;
    private boolean tabsLearned;

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        if (bank == null || client.getGameState() != GameState.LOGGED_IN || client.getWidget(InterfaceID.Bankmain.ITEMS) == null)
        { pendingTabs = null; pendingTabScope = null; tabsLearned = false; return; }
        Item[] held = bank.getItems();
        if (held == null) return;
        int numbered = 0, count = 0;
        for (int tab = 1; tab <= 9; tab++) numbered += tabSize(tab);
        for (Item item : held) if (item != null && item.getId() > 0) count++;
        if (numbered > count) { pendingTabs = null; tabsLearned = false; return; }
        Map<Integer, Set<Integer>> snapshot = new TreeMap<>(); snapshot.put(0, new TreeSet<>());
        for (int i = 0; i < Math.min(held.length, ITEM_CHILDREN); i++)
        {
            if (held[i] == null || held[i].getId() <= 0) continue;
            int id = held[i].getId(); ItemComposition definition = items.getItemComposition(id);
            if (definition != null && definition.getPlaceholderTemplateId() >= 0 && definition.getPlaceholderId() > 0
                && bank.find(definition.getPlaceholderId()) < 0) id = definition.getPlaceholderId();
            snapshot.computeIfAbsent(slotSection(i), n -> new TreeSet<>()).add(id);
        }
        if (snapshot.equals(pendingTabs) && settings.isCurrent(pendingTabScope))
        {
            if (!tabsLearned) { settings.reconcileTabs(snapshot, pendingTabScope); tabsLearned = true; }
        }
        else { pendingTabs = snapshot; pendingTabScope = settings.scope(); tabsLearned = false; }
    }

    @Subscribe(priority = -5)
    public void onBeforeRender(BeforeRender event)
    {
        restoreMovedPositions();
        frameKeys.clear(); frameWidgets.clear(); frameSections.clear();
        Widget content = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (content == null || content.isHidden()) { hide(); restoreMainPositions(); return; }
        if (parent != content || pool.stream().anyMatch(w -> parent.getChild(w.getIndex()) != w))
        {
            hide(); restoreMainPositions(); pool.clear(); virtualHistory.clear(); parent = content; extendedHeight = 0;
        }
        if (extendedHeight == 0 || content.getScrollHeight() != extendedHeight) nativeHeight = content.getScrollHeight();
        extendedHeight = 0;
        hide();
        int tab = client.getVarbitValue(VarbitID.BANK_CURRENTTAB);
        if (tab == PotionStorage.BANKTAB_POTIONSTORE || "tagtabs".equals(plugin.getActiveTag()) || plugin.getActiveLayout() != null)
        { restoreMainPositions(); extent(nativeHeight); return; }
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        if (bank == null || client.getGameState() != GameState.LOGGED_IN) { restoreMainPositions(); extent(nativeHeight); return; }
        BankTag tag = plugin.getActiveBankTag();
        if (tag != null) restoreMainPositions();
        pool.clear();
        scope = settings.scope();
        Set<Integer> represented = replaceNativePotions(content);
        Map<Integer, Integer> selected = settings.read();
        Widget title = client.getWidget(InterfaceID.Bankmain.TITLE);
        boolean search = title != null && title.getText() != null && title.getText().startsWith("Showing items:");
        String query = search ? client.getVarcStrValue(VarClientID.MESLAYERINPUT) : "";
        boolean main = tag == null && !search;
        if (!main) restoreMainPositions();
        List<Potion> visible = new ArrayList<>();
        List<Potion> available = storage.availablePotions();
        for (Potion potion : available)
        {
            PotionStorage.Choice decision = storage.choice(potion.itemId);
            boolean empty = decision != null ? decision.quantity <= 0 : potion.doses < potion.withdrawDoses;
            if (potion.withdrawDoses <= 0 || empty && !selected.containsKey(potion.enumId)) continue;
            if (tag != null)
            {
                if (represented.contains(potion.itemId) || presentInBank(potion, bank) || !tagMatches(tag, potion)) continue;
            }
            // An explicit Add to bank selection is an extra Main shortcut, even when a physical
            // stack has its own bank home. Automatic source replacement never adds a shortcut.
            else if (!selected.containsKey(potion.enumId) || (!search && tab != 0 && sectionFor(potion.enumId, selected) != tab)) continue;
            if (search && query != null && !query.isEmpty() && !items.getItemComposition(potion.itemId).getName().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) continue;
            visible.add(potion);
        }
        if (visible.isEmpty())
        {
            restoreMainPositions();
            extent(nativeHeight);
            if (tag == null && !search) revealPending(available, bank);
            return;
        }
        int lastY = -1, lastX = -1;
        Widget[] children = content.getChildren();
        if (children != null) for (Widget child : children)
        {
            if (child != null && !child.isSelfHidden() && child.getItemId() > 0 && child.getOriginalHeight() == 32)
            {
                if (child.getOriginalY() > lastY || (child.getOriginalY() == lastY && child.getOriginalX() > lastX))
                { lastY = child.getOriginalY(); lastX = child.getOriginalX(); }
            }
        }
        int column = lastY < 0 ? 0 : Math.max(0, (lastX - 51) / 48 + 1);
        int y = Math.max(0, lastY);
        List<Widget> spares = spareWidgets(content, bank);
        int drawn = Math.min(visible.size(), spares.size());
        int mainRows = (drawn + 7) / 8;
        int mainGrowth = 0;
        if (main) { column = 0; y = 0; }
        for (int i = 0; i < drawn; i++)
        {
            Widget widget = spares.get(i);
            originals.put(widget, new SpareState(widget));
            pool.add(widget);
            virtualHistory.add(widget);
            Potion potion = visible.get(i);
            draw(widget, potion, 51 + ((column + i) % 8) * 48, y + ((column + i) / 8) * 36, tag == null);
            shown.put(widget.getIndex(), potion);
        }
        if (main) { mainGrowth = arrangeSections(bank, selected, tab); applyPlacements(bank); }
        else if (tag == null) indexFrame(bank);
        extendedHeight = main ? Math.max(mainRows * 36, nativeHeight + mainGrowth)
            : drawn == 0 ? nativeHeight : Math.max(nativeHeight, y + ((column + drawn + 7) / 8) * 36);
        extent(extendedHeight);
        if (tag == null && !search) revealPending(available, bank);
    }

    /** Preserve native positions while changing only the displayed withdrawal source. */
    private Set<Integer> replaceNativePotions(Widget content)
    {
        Set<Integer> represented = new HashSet<>();
        Widget[] children = content.getChildren();
        if (children == null) return represented;
        for (int i = 0; i < Math.min(children.length, ITEM_CHILDREN); i++)
        {
            Widget widget = children[i];
            if (widget == null || widget.isSelfHidden() || widget.getItemId() <= 0) continue;
            PotionStorage.Choice decision = storage.choice(widget.getItemId());
            if (decision == null) continue;
            represented.add(decision.itemId);
            if (decision.source == PotionWithdrawalPolicy.Source.BANK)
            {
                if (widget.getItemId() == decision.itemId) widget.setItemQuantity(decision.quantity);
                continue;
            }
            ItemComposition nativeDefinition = items.getItemComposition(widget.getItemId());
            boolean placeholder = nativeDefinition != null && nativeDefinition.getPlaceholderTemplateId() >= 0;
            // A real bank placeholder keeps all native actions when neither source has stock.
            if (placeholder && decision.source == PotionWithdrawalPolicy.Source.NONE) continue;
            Potion potion = storage.forItem(decision.itemId);
            if (potion == null) continue;
            originals.put(widget, new SpareState(widget)); pool.add(widget); virtualHistory.add(widget);
            draw(widget, potion, widget.getOriginalX(), widget.getOriginalY(), false);
            if (placeholder) { widget.setAction(8, "Release"); widget.setAction(9, "Examine"); }
            shown.put(widget.getIndex(), potion);
        }
        return represented;
    }

    private void applyPlacements(ItemContainer bank)
    {
        indexFrame(bank);
        Map<String, java.awt.Point> homes = new HashMap<>();
        frameWidgets.forEach((key, widget) -> homes.put(key, new java.awt.Point(widget.getOriginalX(), widget.getOriginalY())));
        for (int section = 0; section <= 9; section++)
        {
            Set<String> members = new HashSet<>();
            for (String key : homes.keySet()) if (frameSections.get(key) == section) members.add(key);
            PotionPlacement.available(section == 0 ? settings.placements() : settings.placements(section), members).forEach((key, home) -> {
                Widget widget = frameWidgets.get(key); movedPositions.put(widget, homes.get(key));
                java.awt.Point location = homes.get(home);
                widget.setOriginalX(location.x); widget.setOriginalY(location.y); widget.revalidate();
            });
        }
    }

    private void indexFrame(ItemContainer bank)
    {
        Item[] held = bank.getItems();
        if (held != null) for (int i = 0; i < Math.min(held.length, ITEM_CHILDREN); i++)
        {
            Widget widget = parent.getChild(i);
            if (held[i] == null || held[i].getId() <= 0 || widget == null || widget.isSelfHidden()) continue;
            int id = held[i].getId();
            ItemComposition definition = items.getItemComposition(id);
            if (definition != null && definition.getPlaceholderTemplateId() >= 0 && definition.getPlaceholderId() > 0
                && bank.find(definition.getPlaceholderId()) < 0) id = definition.getPlaceholderId();
            String key = "b" + id;
            if (frameWidgets.putIfAbsent(key, widget) == null) { frameKeys.put(i, key); frameSections.put(key, slotSection(i)); }
        }
        shown.forEach((index, potion) -> {
            if (held != null && index < held.length && held[index] != null && held[index].getId() > 0) return;
            frameKeys.put(index, "p" + potion.enumId);
            frameWidgets.put("p" + potion.enumId, parent.getChild(index));
            frameSections.put("p" + potion.enumId, sectionFor(potion.enumId, settings.read()));
        });
    }

    private void restoreMovedPositions()
    {
        movedPositions.forEach((widget, location) -> {
            widget.setOriginalX(location.x); widget.setOriginalY(location.y); widget.revalidate();
        });
        movedPositions.clear();
    }

    /** Runs after tag-drop handling and before the game's drag-complete script. */
    @Subscribe(priority = -100)
    public void onWidgetDrag(WidgetDrag event)
    {
        onTagItemDrag(event);
        Widget source = client.getDraggedWidget();
        if (client.getMouseCurrentButton() != 0)
        {
            releaseSeen = false;
            if (!pressing) { pressedEntry = null; pressedScope = null; pressedItem = -1; pressing = true; }
            if (pressedEntry == null && source != null && source.getId() == InterfaceID.Bankmain.ITEMS)
            {
                pressedEntry = frameKeys.get(source.getIndex()); pressedScope = settings.scope(); pressedItem = source.getItemId();
                if (pressedEntry == null && plugin.getActiveTag() != null)
                {
                    Potion potion = storage.forItem(source.getItemId());
                    if (potion != null) pressedEntry = "p" + potion.enumId;
                }
            }
            return;
        }
        pressing = false;
        if (releaseSeen) return;
        releaseSeen = true;
        String from = pressedEntry != null ? pressedEntry : source == null ? null : frameKeys.get(source.getIndex());
        PotionDislikes.Scope dragScope = pressedScope != null ? pressedScope : scope;
        pressedEntry = null; pressedScope = null;
        if (source == null || source.getId() != InterfaceID.Bankmain.ITEMS || !client.isDraggingWidget()) return;
        Widget target = client.getDraggedOnWidget();
        // Layout widgets already own their drag-complete callback and save their exact cells.
        if (plugin.getActiveLayout() != null && target != null && target.getId() == InterfaceID.Bankmain.ITEMS) return;
        if (pressedItem > 0 && pressedItem != source.getItemId()) { client.setDraggedOnWidget(null); return; }
        String to = target != null && target.getId() == InterfaceID.Bankmain.ITEMS ? frameKeys.get(target.getIndex()) : null;
        boolean stored = from != null && from.startsWith("p");
        int destination = target != null && target.getId() == InterfaceID.Bankmain.TABS ? target.getIndex() - 10
            : target != null && target.getId() == InterfaceID.Bankmain.ITEMS && target.getIndex() >= 1428 && target.getIndex() < 1438 ? target.getIndex() - 1428 : -1;
        if (stored && destination >= 0 && destination <= 9)
        {
            client.setDraggedOnWidget(null);
            if (!settings.isCurrent(dragScope) || client.getGameState() != GameState.LOGGED_IN) return;
            if (destination > 0 && tabSize(destination) == 0)
            {
                client.addChatMessage(ChatMessageType.CONSOLE, "", "Put a bank item in this tab first, then add your Potion Storage shortcut.", null); return;
            }
            moveToSectionEnd(from, destination, dragScope); return;
        }
        int sourceSection = frameSections.getOrDefault(from, 0), targetSection = frameSections.getOrDefault(to, sourceSection);
        Set<String> sourceMembers = new HashSet<>();
        for (String key : frameKeys.values()) if (frameSections.getOrDefault(key, 0) == sourceSection) sourceMembers.add(key);
        Map<String, String> placements = PotionPlacement.available(sourceSection == 0 ? settings.placements() : settings.placements(sourceSection), sourceMembers);
        boolean local = stored || to != null && to.startsWith("p") || from != null && placements.containsKey(from)
            || to != null && placements.containsKey(to) || staleVirtual(source) || staleVirtual(target);
        if (!local) return;
        client.setDraggedOnWidget(null);
        if (from == null || to == null || from.equals(to) || parent == null || parent != client.getWidget(InterfaceID.Bankmain.ITEMS)
            || parent.isHidden() || client.getGameState() != GameState.LOGGED_IN || plugin.getActiveBankTag() != null
            || plugin.getActiveLayout() != null || !settings.isCurrent(dragScope)) return;
        List<String> order = new ArrayList<>();
        for (String key : frameWidgets.keySet()) if (frameSections.getOrDefault(key, 0) == targetSection) order.add(key);
        order.sort(Comparator.comparingInt((String key) -> frameWidgets.get(key).getOriginalY())
            .thenComparingInt(key -> frameWidgets.get(key).getOriginalX()));
        boolean cross = sourceSection != targetSection;
        if (cross)
        {
            order.add(0, from);
            if (stored) settings.assign(Integer.parseInt(from.substring(1)), targetSection, dragScope);
            else
            {
                Widget tabs = client.getWidget(InterfaceID.Bankmain.TABS);
                Widget button = tabs == null ? null : tabs.getChild(10 + targetSection);
                if (button == null) return;
                client.setDraggedOnWidget(button);
            }
        }
        boolean insert = cross || client.getVarbitValue(VarbitID.BANK_INSERTMODE) == 1;
        // Compact native tabs use the exact displayed destination; end strips append separately.
        if (stored)
        {
            if (cross) settings.insertBefore(from, to, order, targetSection, dragScope);
            else settings.insertAt(from, to, order, targetSection, dragScope);
            return;
        }
        if (targetSection == 0) settings.move(from, to, order, insert, dragScope);
        else settings.move(from, to, order, insert, targetSection, dragScope);
    }

    private List<String> sectionOrder(int section)
    {
        List<String> order = new ArrayList<>();
        Map<Integer, Integer> selected = settings.read();
        for (Potion potion : storage.availablePotions())
            if (selected.containsKey(potion.enumId) && sectionFor(potion.enumId, selected) == section) order.add("p" + potion.enumId);
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        Item[] held = bank == null ? null : bank.getItems();
        if (held != null) for (int i = 0; i < Math.min(held.length, ITEM_CHILDREN); i++)
        {
            if (slotSection(i) != section || held[i] == null || held[i].getId() <= 0) continue;
            int id = held[i].getId(); ItemComposition definition = items.getItemComposition(id);
            if (definition != null && definition.getPlaceholderTemplateId() >= 0 && definition.getPlaceholderId() > 0
                && bank.find(definition.getPlaceholderId()) < 0) id = definition.getPlaceholderId();
            String key = "b" + id; if (!order.contains(key)) order.add(key);
        }
        Map<String, Integer> homes = new HashMap<>(); for (int i = 0; i < order.size(); i++) homes.put(order.get(i), i);
        Map<String, String> placement = PotionPlacement.available(section == 0 ? settings.placements() : settings.placements(section), homes.keySet());
        order.sort(Comparator.comparingInt(key -> homes.get(placement.getOrDefault(key, key))));
        return order;
    }

    private void moveToSectionEnd(String from, int section, PotionDislikes.Scope expected)
    {
        List<String> order = sectionOrder(section);
        if (!order.contains(from)) order.add(0, from);
        if (!settings.assign(Integer.parseInt(from.substring(1)), section, expected)) return;
        String end = order.get(order.size() - 1);
        if (from.equals(end)) return;
        if (section == 0) settings.move(from, end, order, true, expected);
        else settings.move(from, end, order, true, section, expected);
    }

    private void onTagItemDrag(WidgetDrag event)
    {
        if (client.getMouseCurrentButton() != 0 || !client.isDraggingWidget() || plugin.getActiveTag() == null
            || plugin.getActiveLayout() != null || !settings.isCurrent(scope)) return;
        Widget source = client.getDraggedWidget(), target = client.getDraggedOnWidget();
        if (source == null || target == null || source == target || source.getId() != InterfaceID.Bankmain.ITEMS
            || target.getId() != InterfaceID.Bankmain.ITEMS || !shown.containsKey(source.getIndex())) return;
        Layout layout = new Layout(plugin.getActiveTag());
        Widget[] children = parent == null ? null : parent.getChildren();
        if (children == null) return;
        for (Widget w : children) if (w != null && !w.isSelfHidden() && w.getItemId() > 0)
        {
            int cell = cell(w); if (cell >= 0 && cell < ITEM_CHILDREN) layout.setItemAtPos(w.getItemId(), cell);
        }
        int from = cell(source), to = cell(target);
        if (from < 0 || to < 0 || from >= ITEM_CHILDREN || to >= ITEM_CHILDREN) return;
        layout.resize(Math.max(layout.size(), Math.max(from, to) + 1));
        layout.insertBefore(from, to);
        client.setDraggedOnWidget(null); plugin.savePotionTagLayout(layout);
    }

    private int cell(Widget widget) { return (widget.getOriginalY() / 36) * 8 + Math.round((widget.getOriginalX() - 51) / 48f); }

    private boolean staleVirtual(Widget widget)
    {
        if (widget == null || !virtualHistory.contains(widget)) return false;
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        Item item = bank == null ? null : bank.getItem(widget.getIndex());
        if (item == null || item.getId() <= 0) return true;
        if (item.getId() == widget.getItemId()) return false;
        ItemComposition definition = items.getItemComposition(item.getId());
        return definition == null || definition.getPlaceholderTemplateId() < 0 || definition.getPlaceholderId() != widget.getItemId();
    }

    private int tabSize(int tab)
    {
        int[] vars = {VarbitID.BANK_TAB_1, VarbitID.BANK_TAB_2, VarbitID.BANK_TAB_3,
            VarbitID.BANK_TAB_4, VarbitID.BANK_TAB_5, VarbitID.BANK_TAB_6,
            VarbitID.BANK_TAB_7, VarbitID.BANK_TAB_8, VarbitID.BANK_TAB_9};
        return tab > 0 && tab <= 9 ? Math.max(0, client.getVarbitValue(vars[tab - 1])) : 0;
    }

    private int slotSection(int slot)
    {
        int end = 0;
        for (int tab = 1; tab <= 9; tab++) { end += tabSize(tab); if (slot < end) return tab; }
        return 0;
    }

    private int sectionFor(int potion, Map<Integer, Integer> selected)
    {
        int tab = selected.getOrDefault(potion, 0);
        return tab > 0 && tab <= 9 && tabSize(tab) > 0 ? tab : 0;
    }

    /** Insert virtual stacks inside their section; only added rows shift following sections. */
    private int arrangeSections(ItemContainer bank, Map<Integer, Integer> selected, int currentTab)
    {
        Map<Integer, List<Widget>> real = new TreeMap<>(), virtual = new TreeMap<>();
        Item[] held = bank.getItems();
        if (held != null) for (int i = 0; i < Math.min(held.length, ITEM_CHILDREN); i++)
        {
            Widget w = parent.getChild(i);
            if (held[i] != null && held[i].getId() > 0 && w != null && !w.isSelfHidden())
                real.computeIfAbsent(slotSection(i), n -> new ArrayList<>()).add(w);
        }
        shown.forEach((index, potion) -> {
            if (held != null && index < held.length && held[index] != null && held[index].getId() > 0) return;
            virtual.computeIfAbsent(sectionFor(potion.enumId, selected), n -> new ArrayList<>()).add(parent.getChild(index));
        });
        int growth = 0;
        for (int section = 0; section <= 9; section++)
        {
            if (currentTab != 0 && currentTab != section) continue;
            List<Widget> reals = real.getOrDefault(section, Collections.emptyList());
            List<Widget> extras = virtual.getOrDefault(section, Collections.emptyList());
            extras.sort(Comparator.comparingInt(Widget::getIndex));
            reals.sort(Comparator.comparingInt((Widget w) -> originalMainPosition(w).y).thenComparingInt(w -> originalMainPosition(w).x));
            int oldTop = section == 0 || currentTab != 0 ? 0 : reals.stream().mapToInt(w -> originalMainPosition(w).y).min().orElse(nativeHeight);
            int top = oldTop + growth;
            for (int i = 0; i < extras.size(); i++) placeReal(extras.get(i), 51 + (i % 8) * 48, top + (i / 8) * 36);
            for (int i = 0; i < reals.size(); i++)
            {
                Widget w = reals.get(i); java.awt.Point original = originalMainPosition(w);
                if (extras.isEmpty()) placeReal(w, original.x, original.y + growth);
                else { int cell = i + extras.size(); placeReal(w, 51 + (cell % 8) * 48, top + (cell / 8) * 36); }
            }
            // Section separators and headings shift together with the items below them.
            for (int idx : new int[]{1410 + section - 1, 1419 + section - 1})
            {
                if (section == 0 && idx < 1428) continue;
                Widget decoration = parent.getChild(idx);
                if (decoration != null && !decoration.isSelfHidden())
                {
                    java.awt.Point original = originalMainPosition(decoration);
                    placeReal(decoration, original.x, original.y + growth);
                }
            }
            layoutEndStrip(section, reals.size() + extras.size(), top);
            growth += (((reals.size() + extras.size() + 7) / 8) - ((reals.size() + 7) / 8)) * 36;
        }
        return growth;
    }

    /** The native end strip must cover only empty cells, never the items shifted into them. */
    private void layoutEndStrip(int section, int count, int top)
    {
        Widget strip = parent.getChild(1428 + section);
        if (strip == null) return;
        dropStrips.put(strip, new SpareState(strip));
        int remainder = count % 8;
        if (count == 0 || remainder == 0) { strip.setHidden(true); return; }
        strip.setOriginalX(51 + remainder * 48);
        strip.setOriginalY(top + ((count + 7) / 8 - 1) * 36 + 4);
        strip.setOriginalWidth((8 - remainder) * 48 - 12); strip.setOriginalHeight(32);
        strip.setHidden(false); strip.revalidate();
    }

    private java.awt.Point originalMainPosition(Widget widget)
    {
        return mainPositions.computeIfAbsent(widget, w -> new java.awt.Point(w.getOriginalX(), w.getOriginalY()));
    }

    private void placeReal(Widget widget, int x, int y)
    {
        originalMainPosition(widget);
        if (widget.getOriginalX() != x || widget.getOriginalY() != y)
        { widget.setOriginalX(x); widget.setOriginalY(y); widget.revalidate(); }
    }

    private void restoreMainPositions()
    {
        mainPositions.forEach((widget, point) -> {
            if (widget.getOriginalX() != point.x || widget.getOriginalY() != point.y)
            { widget.setOriginalX(point.x); widget.setOriginalY(point.y); widget.revalidate(); }
        });
        mainPositions.clear();
    }

    /** Use spare native slots, including when the server pads its bank container. */
    private List<Widget> spareWidgets(Widget content, ItemContainer bank)
    {
        Item[] held = bank.getItems();
        int first = 0;
        if (held != null) for (int i = held.length - 1; i >= 0; i--)
            if (held[i] != null && held[i].getId() >= 0) { first = i + 1; break; }
        List<Widget> result = new ArrayList<>();
        for (int i = first; i < ITEM_CHILDREN; i++)
        {
            Widget widget = content.getChild(i);
            if (widget != null) result.add(widget);
        }
        return result;
    }

    private void revealPending(List<Potion> potions, ItemContainer bank)
    {
        int wanted = settings.pendingReveal();
        if (wanted <= 0 || parent == null) return;
        Potion potion = potions.stream().filter(p -> p.enumId == wanted).findFirst().orElse(null);
        if (potion == null) return;
        Widget[] children = parent.getChildren();
        if (children == null) return;
        for (Widget widget : children)
        {
            if (widget == null || widget.isSelfHidden()) continue;
            Potion virtual = shown.get(widget.getIndex());
            if (virtual != null && virtual.enumId == wanted)
            {
                int top = widget.getOriginalY(), bottom = top + 32;
                int scroll = parent.getScrollY();
                if (top < scroll) scroll = top;
                else if (bottom > scroll + parent.getHeight()) scroll = bottom - parent.getHeight();
                scroll = Math.max(0, Math.min(scroll, parent.getScrollHeight() - parent.getHeight()));
                if (scroll != parent.getScrollY())
                {
                    parent.setScrollY(scroll);
                    client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, scroll);
                }
                settings.revealed(wanted);
                return;
            }
        }
    }

    private void extent(int height)
    {
        if (parent == null || parent.getScrollHeight() == height) return;
        parent.setScrollHeight(height);
        parent.setScrollY(Math.max(0, Math.min(parent.getScrollY(), height - parent.getHeight())));
        client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS, parent.getScrollY());
    }

    boolean presentInBank(Potion potion, ItemContainer bank)
    { return bankPriorityItem(potion, bank) > 0; }

    private int bankPriorityItem(Potion potion, ItemContainer bank)
    {
        int id = potion.itemId;
        if (id <= 0) return -1;
        if (bank.find(id) >= 0) return id;
        ItemComposition definition = items.getItemComposition(id);
        int placeholder = definition == null ? -1 : definition.getPlaceholderId();
        if (placeholder > 0 && bank.find(placeholder) >= 0) return placeholder;
        return -1;
    }

    private boolean tagMatches(BankTag tag, Potion potion)
    {
        for (int dose = 1; dose <= 4; dose++)
        {
            int id = potion.potionEnum.getIntValue(dose);
            if (id > 0 && tag.contains(id)) return true;
        }
        return false;
    }

    private void draw(Widget w, Potion p, int x, int y, boolean removable)
    {
        PotionStorage.Choice decision = storage.choice(p.itemId);
        boolean fromStorage = decision == null || decision.source == PotionWithdrawalPolicy.Source.POTION_STORAGE;
        int quantity = decision == null ? p.doses / p.withdrawDoses : decision.quantity;
        w.setPos(x, y, 0, 0); w.setOriginalWidth(36); w.setOriginalHeight(32);
        w.setWidthMode(0); w.setHeightMode(0);
        w.setItemId(p.itemId); w.setItemQuantity(quantity);
        w.setItemQuantityMode(ItemQuantityMode.STACKABLE); w.setOpacity(0);
        w.setName("<col=ff9040>" + items.getItemComposition(p.itemId).getName() + "</col> <col=80e070>(" + (quantity <= 0 ? "Empty" : fromStorage ? "Potion Storage" : "Bank") + ")</col>");
        w.setClickMask(((1 << 12) - 2) | WidgetConfig.DRAG | WidgetConfig.DRAG_ON); w.setHasListener(true);
        w.setDragDeadTime(5); w.setDragDeadZone(5);
        w.clearActions();
        if (removable) w.setAction(8, "Remove from bank");
        if (quantity <= 0)
        {
            w.setOpacity(120); w.setItemQuantity(1); w.setItemQuantityMode(ItemQuantityMode.NEVER);
            w.setHidden(false); w.revalidate(); return;
        }
        int mode = client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE);
        int requested = client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY);
        String requestedQuantity = mode == 1 ? "5" : mode == 2 ? "10" : mode == 3 ? Integer.toString(Math.max(1, requested)) : mode == 4 ? "All" : "1";
        w.setAction(0, "Withdraw-" + requestedQuantity);
        if (mode != 0) w.setAction(1, "Withdraw-1");
        w.setAction(2, "Withdraw-5"); w.setAction(3, "Withdraw-10");
        if (requested > 0) w.setAction(4, "Withdraw-" + requested);
        w.setAction(5, "Withdraw-X"); w.setAction(6, "Withdraw-All"); w.setAction(7, "Withdraw-All-but-1");
        if (fromStorage)
        {
            w.setAction(10, "Doses");
            for (int dose = 1; dose <= 4; dose++) if (p.potionEnum.getIntValue(dose) > 0) w.setSubOp(10, dose + 5, dose + (dose == 1 ? " Dose" : " Doses"));
        }
        w.setHidden(false); w.revalidate();
    }

    @Subscribe(priority = 5)
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (event.getParam1() != InterfaceID.Bankmain.ITEMS) return;
        if (plugin.getActiveLayout() != null) return;
        Potion potion = shown.get(event.getParam0());
        boolean owned = parent != null && pool.stream().anyMatch(w -> w.getIndex() == event.getParam0() && parent.getChild(w.getIndex()) == w);
        if (!owned)
        {
            Widget widget = parent == null ? null : parent.getChild(event.getParam0());
            if (staleVirtual(widget)) event.consume();
            return;
        }
        if (potion == null) { event.consume(); return; }
        MenuEntry menu = event.getMenuEntry();
        if (event.getMenuAction() == MenuAction.RUNELITE || event.getMenuAction() == MenuAction.RUNELITE_HIGH_PRIORITY) return;
        if (event.getMenuAction() != MenuAction.CC_OP && event.getMenuAction() != MenuAction.CC_OP_LOW_PRIORITY) { event.consume(); return; }
        if (parent == null || parent.isHidden() || parent != client.getWidget(InterfaceID.Bankmain.ITEMS)
            || !settings.isCurrent(scope) || client.getGameState() != GameState.LOGGED_IN
            || client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == PotionStorage.BANKTAB_POTIONSTORE
            || (menu.getItemId() >= 0 && menu.getItemId() != potion.itemId)) { event.consume(); return; }
        if ("Remove from bank".equals(event.getMenuOption()))
        {
            event.consume(); settings.select(potion.enumId, false, scope); return;
        }
        if ("Release".equals(event.getMenuOption()) || "Examine".equals(event.getMenuOption()))
        {
            Widget widget = parent.getChild(event.getParam0());
            SpareState original = originals.get(widget);
            ItemComposition definition = original == null ? null : items.getItemComposition(original.item);
            if (definition != null && definition.getPlaceholderTemplateId() >= 0)
            {
                ItemContainer bank = client.getItemContainer(InventoryID.BANK);
                int slot = bank == null ? -1 : bank.find(original.item);
                if (slot < 0) { event.consume(); return; }
                menu.setParam0(slot); menu.setItemId(original.item);
                menu.setIdentifier("Release".equals(event.getMenuOption()) ? 8 : 10); return;
            }
        }
        if (storage.routeWithdrawal(event, potion.itemId)) return;
        int id = event.getId();
        boolean doseChoice = (id & 0xffff) == 11 && (id >> 16) >= 7 && (id >> 16) <= 10
            && potion.potionEnum.getIntValue((id >> 16) - 6) > 0;
        boolean withdrawal = id >= 1 && id <= 8 && event.getMenuOption() != null && event.getMenuOption().startsWith("Withdraw-");
        if (!withdrawal && !doseChoice) { event.consume(); return; }
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        if (bank == null) { event.consume(); return; }
        Potion current = storage.findPotion(potion.itemId);
        if (current == null || current.doses < current.withdrawDoses) { event.consume(); return; }
        storage.prepareWidgets();
        Widget nativeContent = client.getWidget(InterfaceID.Bankmain.POTIONSTORE_ITEMS);
        int child = doseChoice ? current.dosesChildId() : current.withdrawChildId();
        if (nativeContent == null || nativeContent.getChild(child) == null) { event.consume(); return; }
        menu.setParam1(InterfaceID.Bankmain.POTIONSTORE_ITEMS); menu.setParam0(child); menu.setItemId(-1);
        if (doseChoice) menu.setIdentifier((id >> 16) - 1);
    }

    @Subscribe(priority = 20)
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (event.getScriptId() == ScriptID.BANKMAIN_BUILD || event.getScriptId() == ScriptID.BANKMAIN_FINISHBUILDING)
        { restore(); pool.clear(); }
    }

    private void hide()
    {
        dropStrips.forEach((widget, state) -> state.restore(widget));
        dropStrips.clear();
        originals.forEach((widget, state) -> state.restore(widget));
        originals.clear();
        shown.clear();
    }

    public void restore()
    {
        pendingTabs = null; pendingTabScope = null; tabsLearned = false;
        frameKeys.clear(); frameWidgets.clear(); frameSections.clear();
        restoreMovedPositions();
        hide();
        restoreMainPositions();
        if (parent != null && extendedHeight != 0 && parent.getScrollHeight() == extendedHeight) parent.setScrollHeight(nativeHeight);
        extendedHeight = 0;
    }

    private static final class SpareState
    {
        final int x, y, width, height, xMode, yMode, widthMode, heightMode, item, quantity, opacity, mask, dragTime, dragZone;
        final boolean hidden, listener;
        final String name;
        final String[] actions;
        final int quantityMode;
        SpareState(Widget w)
        {
            x = w.getOriginalX(); y = w.getOriginalY(); width = w.getOriginalWidth(); height = w.getOriginalHeight();
            xMode = w.getXPositionMode(); yMode = w.getYPositionMode(); widthMode = w.getWidthMode(); heightMode = w.getHeightMode();
            item = w.getItemId(); quantity = w.getItemQuantity(); opacity = w.getOpacity(); mask = w.getClickMask();
            dragTime = w.getDragDeadTime(); dragZone = w.getDragDeadZone();
            hidden = w.isSelfHidden(); listener = w.hasListener(); name = w.getName();
            actions = w.getActions() == null ? null : w.getActions().clone(); quantityMode = w.getItemQuantityMode();
        }
        void restore(Widget w)
        {
            w.setPos(x, y, xMode, yMode); w.setOriginalWidth(width); w.setOriginalHeight(height);
            w.setWidthMode(widthMode); w.setHeightMode(heightMode); w.setItemId(item); w.setItemQuantity(quantity);
            w.setItemQuantityMode(quantityMode);
            w.setOpacity(opacity); w.setClickMask(mask); w.setHasListener(listener); w.setName(name);
            w.setDragDeadTime(dragTime); w.setDragDeadZone(dragZone);
            w.clearActions();
            if (actions != null) for (int i = 0; i < actions.length; i++) if (actions[i] != null) w.setAction(i, actions[i]);
            w.setHidden(hidden); w.revalidate();
        }
    }
}
