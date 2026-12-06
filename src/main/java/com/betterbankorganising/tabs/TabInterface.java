/*
 * Copyright (c) 2018, Tomas Slusny <slusnucky@gmail.com>
 * Copyright (c) 2018, Ron Young <https://github.com/raiyni>
 * Copyright (c) 2023, Adam <Adam@sigterm.info>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.betterbankorganising.tabs;

import com.google.common.base.Strings;
import com.google.common.util.concurrent.Runnables;
import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetDrag;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.SoundEffectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetConfig;
import net.runelite.api.widgets.WidgetType;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxItemSearch;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.bank.BankSearch;
import com.betterbankorganising.BankTagsConfig;
import com.betterbankorganising.BetterBankOrganisingPlugin;
import static com.betterbankorganising.BetterBankOrganisingPlugin.TAG_SEARCH;
import static com.betterbankorganising.BetterBankOrganisingPlugin.VAR_TAG_SUFFIX;
import com.betterbankorganising.BankTagsService;
import com.betterbankorganising.TagManager;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

@Singleton
@Slf4j
public class TabInterface
{
	public static final IntPredicate FILTERED_CHARS = c -> "</>:".indexOf(c) == -1;

	private static final Color HILIGHT_COLOR = JagexColors.MENU_TARGET;
	private static final String SCROLL_UP = "Scroll up";
	private static final String SCROLL_DOWN = "Scroll down";
	private static final String NEW_TAB = "New tab";
	private static final String REMOVE_TAB = "Delete tab";
	private static final String EXPORT_TAB = "Export tab";
	private static final String IMPORT_TAB = "Import tab";
	private static final String VIEW_TAB = "Open";
	private static final String RENAME_TAB = "Rename tab";
	private static final String CHANGE_ICON = "Change icon";
	private static final String REMOVE_TAG = "Remove-tag";
	private static final String TAG_GEAR = "Tag-equipment";
	private static final String TAG_INVENTORY = "Tag-inventory";
	private static final String TAGTABS = "tagtabs";
	private static final String OPEN_TAB_MENU = "All tabs";
	static final String ENABLE_LAYOUT = "Enable layout";
	static final String DISABLE_LAYOUT = "Disable layout";
	static final String REMOVE_LAYOUT = "Remove-layout";
	static final String DUPLICATE_ITEM = "Duplicate-item";
	private static final int TAB_HEIGHT = 40;
	private static final int TAB_WIDTH = 39;
	private static final int BUTTON_HEIGHT = 20;
	private static final int MARGIN = 1;
	private static final int SCROLL_TICK = 500;
	private static final int BANK_BOTTOM_OFFSET = 39; // offset from bottom of BANK_CONTENT_CONTAINER
	private static final int BANK_ITEM_WIDTH = BetterBankOrganisingPlugin.BANK_ITEM_WIDTH;
	private static final int BANK_ITEM_HEIGHT = BetterBankOrganisingPlugin.BANK_ITEM_HEIGHT;
	private static final int BANK_ITEM_X_PADDING = BetterBankOrganisingPlugin.BANK_ITEM_X_PADDING;
	private static final int BANK_ITEM_Y_PADDING = BetterBankOrganisingPlugin.BANK_ITEM_Y_PADDING;
	private static final int BANK_ITEMS_PER_ROW = BetterBankOrganisingPlugin.BANK_ITEMS_PER_ROW;
	private static final int BANK_ITEM_START_X = BetterBankOrganisingPlugin.BANK_ITEM_START_X;
	private static final int BANK_ITEM_START_Y = BetterBankOrganisingPlugin.BANK_ITEM_START_Y;
	private static final int TAB_OP_OPEN_TAG = 1;
	private static final int TAB_OP_CHANGE_ICON = 2;
	private static final int TAB_OP_LAYOUT = 3;
	private static final int TAB_OP_EXPORT_TAB = 4;
	private static final int TAB_OP_RENAME_TAB = 5;
	private static final int TAB_OP_DELETE_TAB = 6;
	private static final int NEWTAB_OP_NEW_TAB = 3;
	private static final int NEWTAB_OP_IMPORT_TAB = 4;
	private static final int NEWTAB_OP_OPEN_TAB_MENU = 1;
	private static final int TAGTAB_CHILD_OFFSET = 4;

	private final Client client;
	private final ClientThread clientThread;
	private final BetterBankOrganisingPlugin plugin;
	private final ItemManager itemManager;
	private final TagManager tagManager;
	private final TabManager tabManager;
	private final LayoutManager layoutManager;
	private final ChatboxPanelManager chatboxPanelManager;
	private final BankTagsConfig config;
	private final BankSearch bankSearch;
	private final ChatboxItemSearch searchProvider;
	private final ChatMessageManager chatMessageManager;

	private boolean enabled;
	@Getter
	private String activeTag;
	private Layout activeLayout;
	private int activeOptions;
	@Getter
	private boolean tagTabActive;
	private int tagTabFirstChildIdx = -1;
	private int tabScrollOffset;
	private Instant startScroll = Instant.now();
	private int tabCount;
	private int tabPitch = TAB_HEIGHT + MARGIN;
    private long menuSession;

	private Widget parent;
	private Widget scrollComponent;
	private Widget upButton;
	private Widget downButton;
	private Widget newTab;
    private java.util.List<TagTab> stripRows()
    { return plugin.bankRows(tabManager.getTabs()); }

	@Inject
	TabInterface(
		final Client client,
		final ClientThread clientThread,
		final BetterBankOrganisingPlugin plugin,
		final ItemManager itemManager,
		final TagManager tagManager,
		final TabManager tabManager,
		final LayoutManager layoutManager,
		final ChatboxPanelManager chatboxPanelManager,
		final BankTagsConfig config,
		final BankSearch bankSearch,
		final ChatboxItemSearch searchProvider,
		final ChatMessageManager chatMessageManager
		)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.plugin = plugin;
		this.itemManager = itemManager;
		this.tagManager = tagManager;
		this.tabManager = tabManager;
		this.layoutManager = layoutManager;
		this.chatboxPanelManager = chatboxPanelManager;
		this.config = config;
		this.bankSearch = bankSearch;
		this.searchProvider = searchProvider;
		this.chatMessageManager = chatMessageManager;
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() == ScriptID.BANKMAIN_INIT)
		{
			boolean tabs = config.tabs();
			if (enabled != tabs)
			{
				enabled = tabs;
				if (tabs)
				{
					init();
				}
				else
				{
					// this is probably the "Use Tabs" option being toggled off when the bank is open
					deinit();
				}
			}
		}
		else if (event.getScriptId() == ScriptID.BANKMAIN_SIZE_CHECK && enabled)
		{
			// from [proc,bankmain_size_check] - resize tab layer when the bank is resized
			final int[] intStack = client.getIntStack();
			final int intStackSize = client.getIntStackSize();
			Widget w = client.getWidget(intStack[intStackSize - 5]);
			int width = intStack[intStackSize - 4];
			int height = intStack[intStackSize - 3];
			if (w.getWidth() != width || w.getHeight() != height)
			{
				log.debug("Bank resize!");
				// This is right before the bank is resized, so wait until after so the computed tab layer size is right
				clientThread.invokeLater(() ->
				{
					repositionButtons();
					layoutTabs();
				});
			}
		}
		else if (event.getScriptId() == ScriptID.BANKMAIN_SEARCH_TOGGLE)
		{
			if (activeTag != null || tagTabActive)
			{
				// close the active tab when search is pressed
				closeTag(false);
			}
		}
		else if (event.getScriptId() == ScriptID.BANKMAIN_FINISHBUILDING && enabled)
		{
			if (tagTabActive)
			{
				hideBank();
			}

			repositionButtons();
			rebuildTabs();
			int tagTabHeight = rebuildTagTabTab();

			// Apply our own title
			if (tagTabActive)
			{
				// Tab tab has its own title since it isn't a real tag
				Widget bankTitle = client.getWidget(InterfaceID.Bankmain.TITLE);
				bankTitle.setText("All tabs");
			}
			else if (activeTag != null)
			{
				Widget bankTitle = client.getWidget(InterfaceID.Bankmain.TITLE);
				bankTitle.setText("Tab <col=ff0000>" + activeTag + "</col>");
			}

			// Recompute scroll size. Only required for tab tab since it doesn't show real items.
			if (tagTabActive)
			{
				// This is prior to bankmain_finishbuilding running, so the arguments are still on the stack. Overwrite
				// argument int13 (9 from the end) which is the height passed to if_setscrollsize
				final int[] intStack = client.getIntStack();
				final int intStackSize = client.getIntStackSize();
				intStack[intStackSize - 9] = tagTabHeight;
			}
		}
	}

	@Subscribe
	private void onScriptPostFired(ScriptPostFired ev)
	{
		if (ev.getScriptId() == ScriptID.BANKMAIN_POPUP_TAB_DRAW)
		{
			repositionButtons();
			layoutTabs();
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload())
		{
			enabled = false;
			upButton = downButton = newTab = scrollComponent = parent = null;
			activeTag = null;
			activeLayout = null;
			activeOptions = 0;
			plugin.openTag(null, null);
			tagTabActive = false;
			tagTabFirstChildIdx = -1;
		}
	}

	private void init()
	{
		assert parent == null; // avoid double init
		parent = client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER);

		scrollComponent = parent.createChild(-1, WidgetType.TEXT); // not really text, but just to capture scroll
		scrollComponent.setHasListener(true);
		scrollComponent.setNoScrollThrough(true);
		scrollComponent.setOnScrollWheelListener((JavaScriptCallback) (event) -> scrollTab(event.getMouseY()));

		upButton = createGraphic(parent, "", TabSprites.UP_ARROW.getSpriteId(), -1, TAB_WIDTH, BUTTON_HEIGHT, MARGIN, 0);
		upButton.setAction(1, SCROLL_UP);
		int clickmask = upButton.getClickMask();
		clickmask |= WidgetConfig.DRAG_ON;
		upButton.setClickMask(clickmask);
		upButton.setHasListener(true);
		upButton.setOnOpListener((JavaScriptCallback) (event) -> scrollTab(-1));

		downButton = createGraphic(parent, "", TabSprites.DOWN_ARROW.getSpriteId(), -1, TAB_WIDTH, BUTTON_HEIGHT, MARGIN, 0);
		downButton.setAction(1, SCROLL_DOWN);
		clickmask = downButton.getClickMask();
		clickmask |= WidgetConfig.DRAG_ON;
		downButton.setClickMask(clickmask);
		downButton.setHasListener(true);
		downButton.setOnOpListener((JavaScriptCallback) (event) -> scrollTab(1));

		newTab = createGraphic(parent, "", TabSprites.NEW_TAB.getSpriteId(), -1, TAB_WIDTH, 39, MARGIN, 0);
        configureNewTabActions(newTab);

		tabManager.clear();
		tabManager.loadAllTabNames().forEach(this::loadTab);

		tabScrollOffset = config.position();
		scrollTab(0);

		if (config.rememberTab() && !Strings.isNullOrEmpty(config.tab()))
		{
			// the server will resync the last opened vanilla tab when the bank is opened
			client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
			var tab = config.tab();
			var layout = layoutManager.loadLayout(tab);
			plugin.openTag(tab, layout);
		}
	}

	public void deinit()
	{
        menuSession++;
		enabled = false;
		activeTag = null;
		activeLayout = null;
		activeOptions = 0;
		plugin.openTag(null, null);

		upButton = downButton = newTab = scrollComponent = null;

		if (parent != null)
		{
			parent.deleteAllChildren();
			parent = null;
		}

		tabManager.clear();
	}

	private void handleDeposit(MenuOptionClicked event, boolean inventory)
	{
		ItemContainer container = client.getItemContainer(inventory ? InventoryID.INV : InventoryID.WORN);

		if (container == null)
		{
			return;
		}

		List<Integer> items = Arrays.stream(container.getItems())
			.filter(Objects::nonNull)
			.map(Item::getId)
			.filter(id -> id != -1)
			.collect(Collectors.toList());

		if (!Strings.isNullOrEmpty(event.getMenuTarget()))
		{
			if (activeTag != null && Text.removeTags(event.getMenuTarget()).equals(activeTag))
			{
				for (Integer item : items)
				{
					tagManager.addTag(item, activeTag, false);
				}

				reloadActiveTab();
			}

			return;
		}

		chatboxPanelManager.openTextInput((inventory ? "Inventory" : "Equipment") + " tags:")
			.addCharValidator(FILTERED_CHARS)
			.onDone((Consumer<String>) (newTags) ->
				clientThread.invoke(() ->
				{
					final List<String> tags = Text.fromCSV(newTags.toLowerCase());

					for (Integer item : items)
					{
						tagManager.addTags(item, tags, false);
					}

					reloadActiveTab();
				}))
			.build();
	}

	private void handleNewTab(ScriptEvent event)
	{
		performNewTabAction(event.getOp() - 1);
	}

    void configureNewTabActions(Widget button)
    {
        button.setHasListener(true);
        button.clearActions();
        button.setAction(NEWTAB_OP_OPEN_TAB_MENU, OPEN_TAB_MENU);
        button.setAction(2, "Screenshot bank");
        button.setAction(NEWTAB_OP_IMPORT_TAB, IMPORT_TAB);
        button.setAction(NEWTAB_OP_NEW_TAB, NEW_TAB);
        button.setAction(5, "Create folder");
        button.setOnOpListener((JavaScriptCallback) this::handleNewTab);
    }

	void performNewTabAction(int action)
	{
		switch (action)
		{
			case 2:
                plugin.takeBankScreenshot();
                break;
			case 5:
				plugin.chooseBankFolder();
				break;
			case NEWTAB_OP_NEW_TAB:
				chatboxPanelManager.openTextInput("Tab name")
					.addCharValidator(FILTERED_CHARS)
					.onDone((Consumer<String>) (tagName) -> clientThread.invoke(() ->
					{
						if (!Strings.isNullOrEmpty(tagName))
						{
							loadTab(tagName);
							tabManager.save();

							repositionButtons();
							rebuildTabs();
							rebuildTagTabTab();
						}
					}))
					.build();
				break;
			case NEWTAB_OP_IMPORT_TAB:
				try
				{
					final String dataString = Toolkit
						.getDefaultToolkit()
						.getSystemClipboard()
						.getData(DataFlavor.stringFlavor)
						.toString()
						.trim();

					plugin.importSharedTag(dataString);
				}
				catch (UnsupportedFlavorException | NoSuchElementException | IOException | NumberFormatException ex)
				{
					log.debug("failed to import tab", ex);
					sendChatMessage("Failed to import tab from clipboard, invalid format.");
				}
				break;
			case NEWTAB_OP_OPEN_TAB_MENU:
				client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
				plugin.openTag(TAGTABS, null, 0);
				break;
		}
	}

	private void opTagTab(ScriptEvent event)
	{
		if (event.getOp() - 1 == TAB_OP_OPEN_TAG)
			handleTabAction(TAB_OP_OPEN_TAG, event.getOpbase(), event.getSource());
	}
	void handleTabAction(int action, String name, Widget source)
	{
		switch (action)
		{
			case TAB_OP_OPEN_TAG:
			{
				if (client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == PotionStorage.BANKTAB_POTIONSTORE)
				{
					sendChatMessage("Close Potion Storage before opening a tab.");
					return;
				}
				client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);

				Widget clicked = source;

				String tag = Text.removeTags(clicked.getName());

				if (tag.equals(activeTag))
				{
					closeTag(true);
				}
				else
				{
					Layout layout = layoutManager.loadLayout(tag);
					plugin.openTag(tag, layout);
				}

				client.playSoundEffect(SoundEffectID.INTERFACE_SELECT1);
				break;
			}
			case TAB_OP_CHANGE_ICON:
			{
				final String tag = Text.removeTags(name);
				searchProvider
					.tooltipText(CHANGE_ICON + " (" + tag + ")")
					.onItemSelected((itemId) ->
					{
						TagTab tab = tabManager.find(tag);
						if (tab != null)
						{
							tab.setIconItemId(itemId);
							tabManager.save();
							clientThread.invokeLater(() ->
							{
								rebuildTabs();
								rebuildTagTabTab();
							});
						}
					})
					.build();
				break;
			}
			case TAB_OP_LAYOUT:
			{
				String tag = Text.removeTags(source.getName());
				Layout layout = layoutManager.loadLayout(tag);

				if (layout == null)
				{
					layout = new Layout(tag);
					layoutManager.saveLayout(layout);
					sendChatMessage("Tab '" + tag + "' is now in layout mode. You may reorder the items without changing their order in the bank.");
				}
				else
				{
					layoutManager.removeLayout(tag);
					layout = null;
					sendChatMessage("Tab '" + tag + "' is no longer in layout mode");
				}

				if (tag.equals(activeTag))
				{
					plugin.openTag(tag, layout);
				}

				bankSearch.layoutBank();
				break;
			}
			case TAB_OP_DELETE_TAB:
				String target = Text.standardize(name);
				chatboxPanelManager.openTextMenuInput("Remove " + target)
					.option("1. Tab and tag from all items", removalChoice(() ->
						{
                            if (!plugin.rememberBankTab(target,false)) return;
							tagManager.removeTag(target);
							deleteTab(target);
						}))
					.option("2. Tab only", removalChoice(() -> { if (plugin.rememberBankTab(target,false)) deleteTab(target); }))
					.option("3. Tags only", removalChoice(() -> plugin.clearBankTabItems(target)))
                    .option("4. Store tab and tags", removalChoice(() -> {
                        if (!plugin.rememberBankTab(target,true)) return;
                        tagManager.removeTag(target); deleteTab(target);
                    }))
					.option("5. Cancel", Runnables.doNothing())
					.build();
				break;
			case TAB_OP_EXPORT_TAB:
				final List<String> data = new ArrayList<>();
				final String tag = Text.removeTags(name);
				final TagTab tagTab = tabManager.find(tag);
				final Layout layout = layoutManager.loadLayout(tag);
					data.add("banktags");
				data.add("1");
				data.add(tagTab.getTag());
				data.add(String.valueOf(tagTab.getIconItemId()));

				for (Integer item : tagManager.getItemsForTag(tagTab.getTag()))
				{
					if (layout == null || layout.count(item) == 0)
					{
						data.add(String.valueOf(item));
					}
				}

				if (layout != null)
				{
					data.add("layout");
					int[] l = layout.getLayout();
					for (int idx = 0; idx < l.length; ++idx)
					{
						if (l[idx] != -1)
						{
							data.add(String.valueOf(idx));
							data.add(String.valueOf(l[idx]));
						}
					}
				}

				final StringSelection stringSelection = new StringSelection(Text.toCSV(data));
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(stringSelection, null);
				sendChatMessage("Tab '" + tagTab.getTag() + "' has been copied to your clipboard!");
				break;
			case TAB_OP_RENAME_TAB:
				String renameTarget = Text.standardize(name);
				renameTab(renameTarget);
				break;
			case 7:
				plugin.exportTagWithFolder(Text.removeTags(name));
				break;
		}
	}

	@Subscribe
	private void onMenuEntryAdded(MenuEntryAdded event)
	{
        MenuEntry added = event.getMenuEntry();
        Widget menuWidget = added.getWidget();
        if (menuWidget != null && menuWidget == newTab && event.getOption().equals(IMPORT_TAB))
        {
            attachImportMenu(added);
        }
        else if (menuWidget != null && menuWidget == newTab && event.getOption().equals(NEW_TAB))
        {
            attachNewTabMenu(added);
        }
        else if (isOwnMenuWidget(menuWidget)) attachHoverMenu(added, menuWidget);
		if ((activeOptions & BankTagsService.OPTION_ALLOW_MODIFICATIONS) != 0
			&& event.getActionParam1() == InterfaceID.Bankmain.ITEMS
			&& com.betterbankorganising.BankItemMenus.isTagAnchor(client, event))
		{
			int index = event.getOption().equals("Examine") ? -1 : -2;
			if (activeLayout != null)
			{
				client.createMenuEntry(index)
					.setParam0(event.getActionParam0())
					.setParam1(event.getActionParam1())
					.setTarget(event.getTarget())
					.setOption(DUPLICATE_ITEM)
					.setType(MenuAction.RUNELITE)
					.setIdentifier(event.getIdentifier())
					.setItemId(event.getItemId())
					.onClick(this::opDuplicateItem);
			}

			if (activeLayout != null && activeLayout.getItemAtPos(event.getActionParam0()) > 0
                && activeLayout.count(activeLayout.getItemAtPos(event.getActionParam0())) > 1)
			{
				client.createMenuEntry(index)
					.setParam0(event.getActionParam0())
					.setParam1(event.getActionParam1())
					.setTarget(event.getTarget())
					.setOption(REMOVE_LAYOUT)
					.setType(MenuAction.RUNELITE)
					.setIdentifier(event.getIdentifier())
					.onClick(this::opRemoveLayout);
			}
			else
			{
				boolean hidden = tagManager.isHidden(activeTag);
                String removalTag=activeTag;
                int[] removalLayout=activeLayout==null ? null : activeLayout.getLayout();
                long removalSession=menuSession;
                long removalRevision=plugin.bankLibraryRevision();
                int removalSlot=event.getActionParam0();
                Widget removalParent=client.getWidget(InterfaceID.Bankmain.ITEMS);
                Widget removalCell=removalParent==null ? null : removalParent.getChild(removalSlot);
				int removalItem=removalCell==null ? -1 : removalCell.getItemId();
				client.createMenuEntry(-1)
					.setParam0(event.getActionParam0())
					.setParam1(event.getActionParam1())
					.setTarget(event.getTarget())
					.setOption(!hidden && (activeOptions & BankTagsService.OPTION_HIDE_TAG_NAME) == 0 ? REMOVE_TAG + " (" + activeTag + ")" : REMOVE_TAG)
					.setType(MenuAction.RUNELITE)
					.setIdentifier(event.getIdentifier())
					.setItemId(event.getItemId())
					.onClick(e ->
					{
                        Widget current=removalParent==null ? null : removalParent.getChild(removalSlot);
                        if(removalSession==menuSession && removalRevision==plugin.bankLibraryRevision() && java.util.Objects.equals(removalTag,activeTag)
                            && java.util.Arrays.equals(removalLayout,activeLayout==null ? null : activeLayout.getLayout())
                            && removalParent==client.getWidget(InterfaceID.Bankmain.ITEMS)
                            && current!=null && removalItem==current.getItemId())
                            plugin.removeShownItemTag(removalTag,removalSlot,removalItem);
					});
			}
		}
		// Duplicate/Remove on layout placeholders
		else if (activeTag != null
			&& event.getActionParam1() == InterfaceID.Bankmain.ITEMS
			&& event.getOption().equals(DUPLICATE_ITEM))
		{
			// use RUNELITE_LOW_PRIORITY to avoid sending the op to the server, but also keep it right-click only
			event.getMenuEntry().setType(MenuAction.RUNELITE_LOW_PRIORITY);
			event.getMenuEntry().onClick(this::opDuplicateItem);
		}
		if (activeTag != null
			&& event.getActionParam1() == InterfaceID.Bankmain.ITEMS
			&& event.getOption().equals(REMOVE_LAYOUT))
		{
			event.getMenuEntry().setType(MenuAction.RUNELITE_LOW_PRIORITY);
			event.getMenuEntry().onClick(this::opRemoveLayout);
		}
		else if (event.getActionParam1() == InterfaceID.Bankmain.DEPOSITINV
			&& event.getOption().equals("Deposit inventory"))
		{
			createMenuEntry(event, TAG_INVENTORY, event.getTarget());

			if (activeTag != null && !tagManager.isHidden(activeTag)
				&& (activeOptions & (BankTagsService.OPTION_ALLOW_MODIFICATIONS | BankTagsService.OPTION_HIDE_TAG_NAME)) == BankTagsService.OPTION_ALLOW_MODIFICATIONS)
			{
				createMenuEntry(event, TAG_INVENTORY, ColorUtil.wrapWithColorTag(activeTag, HILIGHT_COLOR));
			}
		}
		else if (event.getActionParam1() == InterfaceID.Bankmain.DEPOSITWORN
			&& event.getOption().equals("Deposit worn items"))
		{
			createMenuEntry(event, TAG_GEAR, event.getTarget());

			if (activeTag != null && !tagManager.isHidden(activeTag)
				&& (activeOptions & (BankTagsService.OPTION_ALLOW_MODIFICATIONS | BankTagsService.OPTION_HIDE_TAG_NAME)) == BankTagsService.OPTION_ALLOW_MODIFICATIONS)
			{
				createMenuEntry(event, TAG_GEAR, ColorUtil.wrapWithColorTag(activeTag, HILIGHT_COLOR));
			}
		}

		layoutManager.onMenuEntryAdded(event, this);
	}

	private void opDuplicateItem(MenuEntry e)
	{
        if (activeLayout == null || (activeOptions & BankTagsService.OPTION_ALLOW_MODIFICATIONS) == 0) return;
        int id = activeLayout.getItemAtPos(e.getParam0());
        if (id <= 0) return;
		log.debug("Duplicate item {} at {}", itemManager.getItemComposition(id).getName(), e.getParam0());
		activeLayout.addItemAfter(id, e.getParam0());
		layoutManager.saveLayout(activeLayout);
		bankSearch.layoutBank();
	}

	private void opRemoveLayout(MenuEntry e)
	{
		activeLayout.removeItemAtPos(e.getParam0());
		layoutManager.saveLayout(activeLayout);
		bankSearch.layoutBank();
	}

	@Subscribe(priority = -1)
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		// Close the chatbox input when clicking on things in the bank, to mimic how actions like withdrawing
		// items or changing tabs close the withdraw-x input or the bank search input.
		if (chatboxPanelManager.getCurrentInput() != null
			&& event.getWidget() != null
			&& !event.getMenuOption().equals(SCROLL_UP)
			&& !event.getMenuOption().equals(SCROLL_DOWN))
		{
			int interfaceId = WidgetUtil.componentToInterface(event.getWidget().getId());
			if (interfaceId == InterfaceID.BANKMAIN || interfaceId == InterfaceID.BANKSIDE
				|| interfaceId == InterfaceID.SHARED_BANK || interfaceId == InterfaceID.SHARED_BANK_SIDE)
			{
				chatboxPanelManager.close();
			}
		}

		MenuEntry menuEntry = event.getMenuEntry();
		if (event.getMenuOption().startsWith("View tab") || event.getMenuOption().equals("View all items")
			|| (menuEntry.getType() == MenuAction.CC_OP && menuEntry.getParam1() == InterfaceID.Bankmain.POTIONSTORE_BUTTON))
		{
			closeTag(false);
		}
		else if (event.getMenuAction() == MenuAction.RUNELITE
			&& ((event.getParam1() == InterfaceID.Bankmain.DEPOSITINV && event.getMenuOption().equals(TAG_INVENTORY))
			|| (event.getParam1() == InterfaceID.Bankmain.DEPOSITWORN && event.getMenuOption().equals(TAG_GEAR))))
		{
			handleDeposit(event, event.getParam1() == InterfaceID.Bankmain.DEPOSITINV);
		}

		layoutManager.onMenuOptionClicked(event);
	}

	@Subscribe
	public void onWidgetDrag(WidgetDrag event)
	{
		if (!enabled)
		{
			return;
		}

		Widget draggedOn = client.getDraggedOnWidget();
		Widget draggedWidget = client.getDraggedWidget();
		if (draggedWidget == null) return;
        if (isFolderWidget(draggedWidget))
        {
            if (client.getMouseCurrentButton() == 0)
            {
                if (isOwnMenuWidget(draggedOn))
                    reorderRowDrop(draggedWidget, draggedOn);
                client.setDraggedOnWidget(null);
            }
            else if (draggedOn == upButton) scrollTick(-1);
            else if (draggedOn == downButton) scrollTick(1);
            return;
        }
        if (draggedOn != null && client.getMouseCurrentButton() == 0
            && isOwnMenuWidget(draggedWidget) && isOwnMenuWidget(draggedOn)
            && reorderRowDrop(draggedWidget, draggedOn))
        {
            client.setDraggedOnWidget(null);
            return;
        }
		if (draggedOn != null && isFolderWidget(draggedOn))
		{
			client.setDraggedOnWidget(null);
			return;
		}

		// Returning early or nulling the drag release listener has no effect. Hence, we need to
		// null the draggedOnWidget instead.
		if (draggedWidget.getId() == InterfaceID.Bankmain.ITEMS && activeTag != null && !isOwnMenuWidget(draggedOn)
			&& (activeOptions & BankTagsService.OPTION_ALLOW_MODIFICATIONS) == 0)
		{
			client.setDraggedOnWidget(null);
		}

		final boolean shiftDown = client.isKeyPressed(KeyCode.KC_SHIFT);
		if (draggedOn == null)
		{
			return;
		}

		// is dragging widget and mouse button released
		if (client.getMouseCurrentButton() == 0)
		{
			if (!tagTabActive
				&& draggedWidget.getId() == InterfaceID.Bankmain.ITEMS
				&& draggedWidget.getItemId() != -1
				&& draggedOn.getParent() == parent
				&& draggedOn.getIndex() >= TAGTAB_CHILD_OFFSET) // skip buttons
			{
				// Tag an item dragged on a tab
				log.debug("Dragged {} to tab {}", draggedWidget.getItemId(), Text.removeTags(draggedOn.getName()));
				tagManager.addTag(draggedWidget.getItemId(), draggedOn.getName(), shiftDown);
				reloadActiveTab();
			}
			else if ((tagTabActive && draggedWidget.getId() == InterfaceID.Bankmain.ITEMS && draggedOn.getId() == InterfaceID.Bankmain.ITEMS)
				|| (draggedWidget.getParent() == parent && draggedOn.getParent() == parent && draggedWidget.getIndex() >= TAGTAB_CHILD_OFFSET && draggedOn.getIndex() >= TAGTAB_CHILD_OFFSET))
			{
				// Reorder tabs
				log.debug("Reorder tab {} <-> {}", draggedWidget, draggedOn);
				moveTagTab(draggedWidget, draggedOn);
			}
			else
			{
				// Rebuild to avoid the dragged tab being left over due to it being excluded from being hidden when layouted
				rebuildTabs();
			}
		}
		else if (draggedWidget.getItemId() != -1)
		{
			MenuEntry[] entries = client.getMenuEntries();

			if (entries.length > 0)
			{
				MenuEntry entry = entries[entries.length - 1];

				if (draggedWidget.getItemId() > 0 && entry.getOption().equals(VIEW_TAB) && draggedOn.getId() != draggedWidget.getId())
				{
					entry.setOption(TAG_SEARCH + Text.removeTags(entry.getTarget()) + (shiftDown ? VAR_TAG_SUFFIX : ""));
					entry.setTarget(draggedWidget.getName());
				}

				if (entry.getOption().equals(SCROLL_UP))
				{
					scrollTick(-1);
				}
				else if (entry.getOption().equals(SCROLL_DOWN))
				{
					scrollTick(1);
				}
			}
		}
	}

    boolean reorderRowDrop(Widget source, Widget destination)
    {
        if (config.shiftDragIntoFolders() && client.isKeyPressed(KeyCode.KC_SHIFT)
            && !isFolderWidget(source) && isFolderWidget(destination))
        {
            String folder = Text.removeTags(destination.getName()).substring(FolderTab.TARGET_PREFIX.length());
            String tag = Text.removeTags(source.getName());
            if (!TAGTABS.equals(tag) && plugin.bankFolderNames().contains(folder))
            {
                plugin.moveBankTab(tag, folder);
                return true;
            }
        }
        return plugin.reorderBankEntry(Text.removeTags(source.getName()), Text.removeTags(destination.getName()),
            client.getVarbitValue(VarbitID.BANK_INSERTMODE) != 0);
    }

	private void moveTagTab(final Widget source, final Widget dest)
	{
		if (Strings.isNullOrEmpty(dest.getName()))
		{
			return;
		}

		if (client.getVarbitValue(VarbitID.BANK_INSERTMODE) == 0)
		{
			tabManager.swap(source.getName(), dest.getName());
		}
		else
		{
			tabManager.insert(source.getName(), dest.getName());
		}

		tabManager.save();
		rebuildTabs();
		rebuildTagTabTab();
	}

	void addTabActions(TagTab tab, Widget w)
	{
		w.setAction(TAB_OP_OPEN_TAG, VIEW_TAB);
        w.setAction(2, "Manage tab");
        if (!TAGTABS.equals(tab.getTag())) w.setAction(3, "Move to folder");
        w.setAction(4, "Export");
		w.setHasListener(true);
		w.setOnOpListener((JavaScriptCallback) this::opTagTab);
	}

	private void addTabOptions(Widget w)
	{
		int clickmask = w.getClickMask();
		clickmask |= WidgetConfig.DRAG;
		clickmask |= WidgetConfig.DRAG_ON;
		w.setClickMask(clickmask);
		w.setDragDeadTime(5);
		w.setDragDeadZone(5);
		w.setItemQuantity(10000);
		w.setItemQuantityMode(ItemQuantityMode.NEVER);
	}

	private void loadTab(String tag)
	{
		TagTab tagTab = tabManager.load(tag);
		tabManager.add(tagTab);
	}

    public boolean saveSetupTab(Layout layout)
    {
        String tag = layout.getTag();
        if (TAGTABS.equals(tag) || tabManager.find(tag) != null || tabManager.loadAllTabNames().contains(tag)) return false;
        TagTab tab = tabManager.load(tag);
        int icon = -1;
        for (int item : layout.getLayout()) if (item > 0)
        {
            tagManager.addTag(item, tag, false);
            if (icon < 0) icon = item;
        }
        if (icon > 0) tab.setIconItemId(icon);
        tabManager.add(tab);
        tabManager.save();
        layoutManager.saveLayout(layout);
        repositionButtons();
        rebuildTabs();
        plugin.openTag(tag, layout);
        return true;
    }

    private Runnable removalChoice(Runnable action)
    {
        long session = menuSession, revision = plugin.bankLibraryRevision();
        return () -> clientThread.invoke(() -> {
            if (session == menuSession && revision == plugin.bankLibraryRevision()) action.run();
        });
    }

	private void deleteTab(String tag)
	{
		if (tag.equals(activeTag))
		{
			closeTag(true);
		}

		tabManager.remove(tag);
		tabManager.save();

		layoutManager.removeLayout(tag);

        tagManager.forgetImportOrigin(tag);

        plugin.syncBankLibrary();

		repositionButtons();
		rebuildTabs();
		rebuildTagTabTab();
		scrollTab(0);
	}

	private void renameTab(String oldTag)
	{
		chatboxPanelManager.openTextInput("Enter new tag name for tag \"" + oldTag + "\":")
			.addCharValidator(FILTERED_CHARS)
			.onDone((Consumer<String>) (newTag) -> clientThread.invoke(() ->
			{
				if (!Strings.isNullOrEmpty(newTag) && !newTag.equalsIgnoreCase(oldTag))
				{
					if (tabManager.find(newTag) == null)
					{
						TagTab tagTab = tabManager.find(oldTag);
						Layout layout = layoutManager.loadLayout(oldTag);

						tabManager.remove(oldTag); // remove the icon
						layoutManager.removeLayout(oldTag); // remove the layout

						tagTab.setTag(newTag);

						tabManager.add(tagTab);
						tabManager.save();

						if (activeTag.equals(oldTag))
						{
							activeTag = newTag;
						}

						if (layout != null)
						{
							Layout newLayout = new Layout(newTag, layout.getLayout());
							layoutManager.saveLayout(newLayout);
						}

						tagManager.renameTag(oldTag, newTag); // rename tag on items

						rebuildTabs();
						rebuildTagTabTab();

						reloadActiveTab();
					}
					else
					{
						chatboxPanelManager.openTextMenuInput("The specified bank tag already exists.")
							.option("1. Merge into existing tag \"" + newTag + "\".", () ->
								clientThread.invoke(() ->
								{
									tagManager.renameTag(oldTag, newTag);
									deleteTab(oldTag);

									if (oldTag.equals(activeTag))
									{
										plugin.openBankTag(newTag);
									}
									else
									{
										reloadActiveTab();
									}
								})
							)
							.option("2. Choose a different name.", () ->
								clientThread.invoke(() ->
									renameTab(oldTag))
							)
							.build();
					}
				}
			}))
			.build();
	}

	private void scrollTick(int direction)
	{
		// This ensures that dragging on scroll buttons does not scroll too fast
		if (startScroll.until(Instant.now(), ChronoUnit.MILLIS) >= SCROLL_TICK)
		{
			startScroll = Instant.now();
			scrollTab(direction);
		}
	}

	private void scrollTab(int d)
	{
		tabScrollOffset += d;

		int maxScroll = stripRows().size() - tabCount;
		if (tabScrollOffset > maxScroll)
		{
			tabScrollOffset = maxScroll;
		}

		if (tabScrollOffset < 0)
		{
			tabScrollOffset = 0;
		}

		config.position(tabScrollOffset);

		layoutTabs();
	}

	public void openTag(String tag, Layout layout, int options, boolean relayout)
	{
		activeTag = tag;
		activeLayout = layout;
		activeOptions = options;
		tagTabActive = TAGTABS.equals(tag);
		config.tab(tag);

		if (relayout)
		{
			bankSearch.reset(true);
		}
	}

	public void closeTag(boolean relayout)
	{
		activeTag = null;
		activeLayout = null;
		activeOptions = 0;
		tagTabActive = false;
		plugin.openTag(null, null);
		config.tab("");

		if (relayout)
		{
			bankSearch.reset(true);
		}
	}

	public void reloadActiveTab()
	{
		if (activeTag != null)
		{
			plugin.openBankTag(activeTag);
		}
	}

    private int stripHeight = Integer.MIN_VALUE;

    @Subscribe(priority = -15)
    public void onBeforeRender(net.runelite.api.events.BeforeRender event)
    {
        if (!enabled || parent == null || parent.isHidden() || scrollComponent == null) return;
        if (availableTabHeight() != stripHeight)
        {
            repositionButtons();
            scrollTab(0);
        }
    }

    private int availableTabHeight()
    {
        int height = parent.getHeight() - BANK_BOTTOM_OFFSET;
        net.runelite.api.Point origin = parent.getCanvasLocation();
        for (int id : new int[]{InterfaceID.Bankmain.INCINERATOR_TARGET, InterfaceID.Bankmain.POPUP_BUTTON_OUT,
            InterfaceID.Bankmain.GIM_STORAGE, InterfaceID.Bankmain.POTIONSTORE_BUTTON})
        {
            if (id == InterfaceID.Bankmain.POTIONSTORE_BUTTON && config.potionStorageButtonPosition() != null
                && config.potionStorageButtonPosition() != com.betterbankorganising.PotionStorageButtonPosition.SHOW
                && client.getVarbitValue(VarbitID.BANK_CURRENTTAB) != 15) continue;
            Widget control = client.getWidget(id);
            if (control == null || control.isHidden()) continue;
            net.runelite.api.Point position = control.getCanvasLocation();
            int top;
            if (origin != null && position != null) top = position.getY() - origin.getY();
            else
            {
                top = control.getRelativeY();
                if (id == InterfaceID.Bankmain.GIM_STORAGE || id == InterfaceID.Bankmain.POTIONSTORE_BUTTON)
                {
                    Widget popup = client.getWidget(InterfaceID.Bankmain.STORAGE_POPUP_TAB);
                    if (popup == null || popup.isHidden()) continue;
                    top += popup.getRelativeY();
                }
            }
            height = Math.min(height, top);
        }
        if (config.screenshotButtonPosition() == null || config.screenshotButtonPosition() == com.betterbankorganising.ScreenshotButtonPosition.UNDER_TABS)
            height -= com.betterbankorganising.SetupToolbar.CAMERA_STRIP_SPACE + MARGIN;
        return height;
    }

    private void repositionButtons()
    {
        int height = availableTabHeight();
        stripHeight = height;
		scrollComponent.setOriginalY(41 + BUTTON_HEIGHT);
		scrollComponent.setOriginalWidth(TAB_WIDTH + MARGIN * 2);

		// Keep the tab layer height a multiple of the tab heights
		int tabLayerHeight = height
			- scrollComponent.getOriginalY()
			- BUTTON_HEIGHT; // the bottom button
		tabLayerHeight = Math.max(0, tabLayerHeight);
		int fullSizeCount = tabLayerHeight / (TAB_HEIGHT + MARGIN);
		// Recover one row where a small reduction in padding fits it above the camera.
		// Keep item sprites at native size and leave at least 35px for each row.
		tabCount = Math.min(fullSizeCount + 1, tabLayerHeight / 36);
		tabPitch = tabCount == 0 ? TAB_HEIGHT + MARGIN
			: Math.min(TAB_HEIGHT + MARGIN, tabLayerHeight / tabCount);
		scrollComponent.setOriginalHeight(tabCount * tabPitch);

		scrollComponent.revalidate();

		upButton.setOriginalY(41);
		upButton.revalidate();

		downButton.setOriginalY(41 + BUTTON_HEIGHT + tabCount * tabPitch + MARGIN);
		downButton.revalidate();
	}

	/** Refresh tabs after sidebar imports without reopening the bank. Client thread only. */
	public void reloadTabs()
	{
		if (!enabled || parent == null) return;
		tabManager.clear();
		tabManager.loadAllTabNames().forEach(this::loadTab);
		tabScrollOffset = 0;
		rebuildTabs();
		if (tagTabActive) rebuildTagTabTab();
	}

	public void refreshFolderRows()
	{
		if (!enabled || parent == null) return;
		rebuildTabs();
		scrollTab(0);
		if (tagTabActive) bankSearch.layoutBank();
	}

	public void chooseFolderIcon(String folder)
	{
		searchProvider.tooltipText("Folder icon (" + folder + ")")
			.onItemSelected(itemId -> plugin.setBankFolderIcon(folder, itemId)).build();
	}

	private boolean isFolderWidget(Widget widget)
	{
		return widget != null && Text.removeTags(widget.getName()).startsWith(FolderTab.TARGET_PREFIX);
	}

	void addFolderActions(FolderTab folder, Widget widget)
	{
		widget.setName(FolderTab.TARGET_PREFIX + folder.folder);
		widget.setAction(1, folder.expanded ? "Close" : "Open");
		widget.setAction(2, "Manage folder");
		widget.setAction(3, "New tab in this folder");
		widget.setHasListener(true);
		widget.setOnOpListener((JavaScriptCallback) event -> {
			switch (event.getOp() - 1)
			{
				case 1: plugin.setBankFolderExpanded(folder.folder, !folder.expanded); break;
			}
		});
	}

    boolean isOwnMenuWidget(Widget widget)
    {
        if (!enabled || widget == null || parent == null) return false;
        if (widget.getParent() == parent && widget.getIndex() >= TAGTAB_CHILD_OFFSET) return true;
        return tagTabActive && widget.getId() == InterfaceID.Bankmain.ITEMS
            && tagTabFirstChildIdx >= 0 && widget.getIndex() >= tagTabFirstChildIdx;
    }

    @Subscribe
    public void onMenuOpened(MenuOpened event)
    {
        orderNewTabMenu(event.getMenuEntries());
        // Reused menu entries can outlive folder edits. Resolve current widgets and
        // replace destinations when the menu actually opens, rather than appending.
        for (MenuEntry entry : event.getMenuEntries())
        {
            if (!"Move to folder".equals(entry.getOption())) continue;
            Widget widget = entry.getWidget();
            if (!isOwnMenuWidget(widget) && entry.getParam0() >= 0)
            {
                Widget source = client.getWidget(entry.getParam1());
                widget = source == null ? null : source.getChild(entry.getParam0());
            }
            if (isOwnMenuWidget(widget) && !isFolderWidget(widget)) attachHoverMenu(entry, widget);
        }
    }

    private void orderNewTabMenu(MenuEntry[] entries)
    {
        if (newTab == null) return;
        List<String> order = Arrays.asList(OPEN_TAB_MENU, "Screenshot bank", NEW_TAB, "Import", "Create folder");
        List<Integer> indices = new ArrayList<>(); List<MenuEntry> own = new ArrayList<>();
        for (int i = 0; i < entries.length; i++)
            if (entries[i].getWidget() == newTab && order.contains(entries[i].getOption()))
            { indices.add(i); own.add(entries[i]); }
        if (own.size() < 2) return;
        // Menu arrays run from bottom to top; native opcode sorting must not split this menu.
        own.sort(java.util.Comparator.comparingInt((MenuEntry entry) -> order.indexOf(entry.getOption())).reversed());
        MenuEntry[] sorted = entries.clone();
        for (int i = 0; i < own.size(); i++) sorted[indices.get(i)] = own.get(i);
        client.setMenuEntries(sorted);
    }

    private void menuAction(net.runelite.api.Menu menu, String option, Runnable action)
    {
        long session = menuSession;
        menu.createMenuEntry(0).setOption(option).setTarget("").setType(MenuAction.RUNELITE)
            .onClick(entry -> { if (session == menuSession) action.run(); });
    }

    void attachImportMenu(MenuEntry entry)
    {
        long session = menuSession;
        entry.setOption("Import").setType(MenuAction.RUNELITE).onClick(clicked -> {
            if (session == menuSession) performNewTabAction(NEWTAB_OP_IMPORT_TAB);
        });
        net.runelite.api.Menu menu = entry.createSubMenu();
        menuAction(menu, "From clipboard", () -> performNewTabAction(NEWTAB_OP_IMPORT_TAB));
        menuAction(menu, "From RuneLite", plugin::importFromRuneLite);
        menuAction(menu,"From Inventory Setups",plugin::importFromInventorySetups);
        net.runelite.api.MenuEntry storage = menu.createMenuEntry(0).setOption("From storage").setTarget("").setType(MenuAction.RUNELITE);
        plugin.attachStoredTabs(storage.createSubMenu());
    }

    void attachNewTabMenu(MenuEntry entry)
    {
        long session = menuSession;
        entry.setType(MenuAction.RUNELITE).onClick(clicked -> {
            if (session == menuSession) performNewTabAction(NEWTAB_OP_NEW_TAB);
        });
    }

    void attachHoverMenu(MenuEntry entry, Widget widget)
    {
        String target = Text.removeTags(widget.getName());
        boolean folder = target.startsWith(FolderTab.TARGET_PREFIX);
        String option = entry.getOption();
        if (folder && option.equals("New tab in this folder"))
        {
            long session = menuSession;
            String name = target.substring(FolderTab.TARGET_PREFIX.length());
            entry.setType(MenuAction.RUNELITE).onClick(clicked -> {
                if (session == menuSession) plugin.createBankTabInFolder(name);
            });
        }
        else if (folder && option.equals("Manage folder"))
        {
            String name = target.substring(FolderTab.TARGET_PREFIX.length());
            net.runelite.api.Menu menu = entry.setOption("Manage").setType(MenuAction.RUNELITE).createSubMenu();
            menuAction(menu, "Rename", () -> plugin.renameBankFolder(name));
            menuAction(menu, "Change icon", () -> chooseFolderIcon(name));
            menuAction(menu, "Remove folder...", () -> plugin.removeBankFolder(name));
        }
        else if (!folder && option.equals("Move to folder"))
        {
            net.runelite.api.Menu menu = entry.setType(MenuAction.RUNELITE).createSubMenu();
            menu.setMenuEntries(new MenuEntry[0]);
            menuAction(menu, "No folder", () -> plugin.moveBankTab(target, ""));
            for (String destination : plugin.bankFolderNames())
                menuAction(menu, destination, () -> plugin.moveBankTab(target, destination));
            menuAction(menu, "New folder...", () -> plugin.createBankFolder(target));
        }
        else if (!folder && option.equals("Manage tab"))
        {
            net.runelite.api.Menu menu = entry.setOption("Manage").setType(MenuAction.RUNELITE).createSubMenu();
            menuAction(menu, "Rename", () -> handleTabAction(TAB_OP_RENAME_TAB, target, widget));
            menuAction(menu, "Change icon", () -> handleTabAction(TAB_OP_CHANGE_ICON, target, widget));
            if (!TAGTABS.equals(target))
                menuAction(menu, layoutManager.loadLayout(target) == null ? ENABLE_LAYOUT : DISABLE_LAYOUT,
                    () -> handleTabAction(TAB_OP_LAYOUT, target, widget));
            if (!TAGTABS.equals(target)) menuAction(menu, "Auto layout", () -> plugin.autoLayoutBankTab(target));
            if(plugin.shownReplacementCount(target)>0)
                menuAction(menu,"Save all shown replacements",()->plugin.saveAllShownReplacements(target));
            menuAction(menu, "Remove...", () -> handleTabAction(TAB_OP_DELETE_TAB, target, widget));
        }
        else if (!folder && option.equals("Export"))
        {
            net.runelite.api.Menu menu = entry.setType(MenuAction.RUNELITE).createSubMenu();
            menuAction(menu, "With folder", () -> plugin.exportTagWithFolder(target));
            menuAction(menu, "RuneLite compatible", () -> handleTabAction(TAB_OP_EXPORT_TAB, target, widget));
            menuAction(menu, "Screenshot", () -> plugin.takeTabScreenshot(target));
        }
    }

	private void rebuildTabs()
	{
		// remove the tabs but keep the buttons and scroll component
		parent.setChildren(Arrays.copyOf(parent.getChildren(), TAGTAB_CHILD_OFFSET));

		var tabs = stripRows();
		for (TagTab tab : tabs)
		{
			FolderTab folder = tab instanceof FolderTab ? (FolderTab) tab : null;
			int backgroundSprite = (tab.getTag().equals(activeTag) || folder != null && folder.expanded
                ? TabSprites.TAB_BACKGROUND_ACTIVE : TabSprites.TAB_BACKGROUND).getSpriteId();

			Widget background = createGraphic(parent, ColorUtil.wrapWithColorTag(tab.getTag(), HILIGHT_COLOR),
				backgroundSprite,
				-1, TAB_WIDTH, TAB_HEIGHT, MARGIN, -1);

			Widget icon = createGraphic(
				parent,
				ColorUtil.wrapWithColorTag(tab.getTag(), HILIGHT_COLOR),
				folder != null && folder.getIconItemId() == -1 ? (folder.expanded ? TabSprites.FOLDER_OPEN : TabSprites.FOLDER_CLOSED).getSpriteId() : -1,
				tab.getIconItemId(),
				folder != null ? 24 : Constants.ITEM_SPRITE_WIDTH, folder != null ? 24 : Constants.ITEM_SPRITE_HEIGHT,
				MARGIN + (folder != null ? 7 : 3), -1);
			Widget label = parent.createChild(-1, WidgetType.TEXT);
			label.setOriginalX(MARGIN);
			label.setOriginalWidth(TAB_WIDTH);
			label.setOriginalHeight(12);
			label.setFontId(net.runelite.api.FontID.PLAIN_11);
			label.setTextColor(0xffd981);
			label.setTextShadowed(true);
			label.setXTextAlignment(1);
			if (folder != null)
			{
				String name = folder.folder.length() > 5 ? folder.folder.substring(0, 5) + "~" : folder.folder;
				label.setText((folder.expanded ? "-" : "+") + name);
			}
            bindStripRowActions(tab, background, icon, label);
		}

		layoutTabs();
	}

    /** Only the full-row background contributes menu entries; decorative children remain transparent. */
    void bindStripRowActions(TagTab tab, Widget background, Widget icon, Widget label)
    {
        if (tab instanceof FolderTab) addFolderActions((FolderTab) tab, background);
        else addTabActions(tab, background);
        background.setClickMask(background.getClickMask() | WidgetConfig.DRAG_ON);
        addTabOptions(icon);
    }

	// layout the tabs for their position due to scroll or window resize
	private void layoutTabs()
	{
		Widget[] children = parent.getChildren();
		Widget draggedWidget = client.getDraggedWidget();
		for (int i = TAGTAB_CHILD_OFFSET; i < children.length; ++i)
		{
			Widget child = children[i];
			// avoid hiding dragged widget if scrolling from drag
			if (draggedWidget != child)
			{
				child.setHidden(true);
			}
		}

		int y = scrollComponent.getOriginalY();
		y += MARGIN;

		for (int i = tabScrollOffset;
			i < tabScrollOffset + tabCount && i * 3 + 2 < children.length - TAGTAB_CHILD_OFFSET && children[TAGTAB_CHILD_OFFSET + i * 3] != null;
			++i)
		{
			Widget background = children[TAGTAB_CHILD_OFFSET + i * 3];
			background.setOriginalY(y);
			background.setOriginalHeight(tabPitch - MARGIN);
			background.setHidden(false);
			background.revalidate();

			Widget icon = children[TAGTAB_CHILD_OFFSET + i * 3 + 1];
			icon.setOriginalY(y + Math.max(1, (tabPitch - MARGIN - Constants.ITEM_SPRITE_HEIGHT) / 2));
			icon.setHidden(false);
			icon.revalidate();
			Widget label = children[TAGTAB_CHILD_OFFSET + i * 3 + 2];
			label.setOriginalY(y + Math.min(27, tabPitch - MARGIN - 12));
			label.setHidden(false);
			label.revalidate();

			y += tabPitch;
		}
	}


	private int rebuildTagTabTab()
	{
		Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS);
		if (tagTabFirstChildIdx == -1) tagTabFirstChildIdx = container.getChildren().length;
		int idx = tagTabFirstChildIdx;
		Widget old;
		while ((old = container.getChild(idx++)) != null) old.setHidden(true);
		if (!tagTabActive) return 0;
		TagTabOverview plan = TagTabOverview.layout(plugin.overviewSections(tabManager.getTabs()), !config.groupAllTagTabs(),
			BANK_ITEMS_PER_ROW, BANK_ITEM_HEIGHT + BANK_ITEM_Y_PADDING, 20);
		idx = tagTabFirstChildIdx;
		for (TagTabOverview.Cell cell : plan.cells)
		{
			Widget widget = container.getChild(idx++);
			if (widget == null) widget = container.createChild(-1, cell.separator() ? WidgetType.TEXT : WidgetType.GRAPHIC);
			configureOverviewCell(widget, cell);
		}
		return plan.height;
	}

	void configureOverviewCell(Widget widget, TagTabOverview.Cell cell)
	{
		widget.setHidden(false);
		widget.setOriginalX(BANK_ITEM_START_X + cell.column * (BANK_ITEM_WIDTH + BANK_ITEM_X_PADDING));
		widget.setOriginalY(BANK_ITEM_START_Y + cell.y);
		for (int action = 0; action < 10; action++) widget.setAction(action, null);
		widget.setClickMask(0);
		widget.setHasListener(false);
		widget.setName("");
		widget.setItemId(-1);
		widget.setSpriteId(-1);
		widget.setText("");
		widget.setNoClickThrough(false);
		if (cell.separator())
		{
			widget.setType(WidgetType.TEXT);
			widget.setOriginalWidth(BANK_ITEMS_PER_ROW * (BANK_ITEM_WIDTH + BANK_ITEM_X_PADDING) - BANK_ITEM_X_PADDING);
			widget.setOriginalHeight(20);
			widget.setFontId(net.runelite.api.FontID.PLAIN_11);
			widget.setXTextAlignment(1);
			widget.setTextColor(0xffd981);
			widget.setTextShadowed(true);
			widget.setText(cell.text());
		}
		else
		{
			widget.setType(WidgetType.GRAPHIC);
			widget.setOriginalWidth(BANK_ITEM_WIDTH);
			widget.setOriginalHeight(BANK_ITEM_HEIGHT);
			widget.setName(ColorUtil.wrapWithColorTag(cell.tab.getTag(), HILIGHT_COLOR));
			widget.setItemId(cell.tab.getIconItemId());
			widget.setItemQuantity(-1);
			widget.setBorderType(1);
			addTabActions(cell.tab, widget);
			addTabOptions(widget);
		}
		widget.revalidate();
	}

	private void hideBank()
	{
		// hide the items & the separators
		Widget parent = client.getWidget(InterfaceID.Bankmain.ITEMS);
		for (Widget w : parent.getChildren())
		{
			w.setHidden(true);
		}
	}

	private Widget createGraphic(Widget container, String name, int spriteId, int itemId, int width, int height, int x, int y)
	{
		Widget widget = container.createChild(-1, WidgetType.GRAPHIC);
		widget.setOriginalWidth(width);
		widget.setOriginalHeight(height);
		widget.setOriginalX(x);
		widget.setOriginalY(y);

		widget.setSpriteId(spriteId);

		if (itemId > -1)
		{
			widget.setItemId(itemId);
			widget.setItemQuantity(-1);
			widget.setBorderType(1);
		}

		widget.setName(name);
		widget.revalidate();

		return widget;
	}

	private void createMenuEntry(MenuEntryAdded event, String option, String target)
	{
		client.createMenuEntry(-1)
			.setParam0(event.getActionParam0())
			.setParam1(event.getActionParam1())
			.setTarget(target)
			.setOption(option)
			.setType(MenuAction.RUNELITE)
			.setIdentifier(event.getIdentifier());
	}

	private void sendChatMessage(final String message)
	{
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(message)
			.build());
	}
}
