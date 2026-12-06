/*
 * Copyright (c) 2018, Adam <Adam@sigterm.info>
 * Copyright (c) 2018, Ron Young <https://github.com/raiyni>
 * Copyright (c) 2018, Tomas Slusny <slusnucky@gmail.com>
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
package com.betterbankorganising;

import com.google.common.primitives.Shorts;
import com.google.inject.Binder;
import com.google.inject.Module;
import com.google.inject.Provides;
import com.google.inject.util.Providers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Named;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.bank.BankSearch;
import com.betterbankorganising.tabs.Layout;
import com.betterbankorganising.tabs.LayoutManager;
import com.betterbankorganising.tabs.TabInterface;
import static com.betterbankorganising.tabs.TabInterface.FILTERED_CHARS;
import com.betterbankorganising.tabs.TabSpriteRegistry;
import net.runelite.client.util.Text;

@PluginDescriptor(
	name = "Bank Overhaul",
    internalName = "bank-overhaul",
	description = "Manage bank tabs, folders, layouts and potion storage.",
    conflicts = {"Bank Tags", "Bank Tag Layouts", "Bank Tag Folders", "Potion Storage", "Bank Screenshot"},
	tags = {"searching", "tagging"}
)
public class BetterBankOrganisingPlugin extends Plugin implements BankTagsService
{
    @Inject private TabSpriteRegistry tabSpriteRegistry;
    @Inject private BankInventoryActions bankInventoryActions;
    @Inject private PotionStorageButton potionStorageButton;
    @Inject private BankConflictWarning conflictWarning;
    @Inject private RuneLiteImportConfirmation runeLiteImportConfirmation;
    private boolean runeLiteConfirmationPending;
    @Inject private net.runelite.client.ui.overlay.OverlayManager overlayManager;
    @Inject private ReplacementTooltip replacementTooltip;
    @Inject private BankEditHistory bankEditHistory;
    @Inject private BankRecovery bankRecovery;
    @Inject private BankRecoveryControls recoveryControls;
    @Inject private WornTabMenus wornTabMenus;
    @Inject private BankTabSearch bankTabSearch;
    @Inject private BankLibraryStore libraryStore;
    @Inject private com.google.gson.Gson gson;
    @Inject private net.runelite.client.ui.ClientToolbar toolbar;
    private net.runelite.client.ui.NavigationButton navigation;
    private boolean navigationRegistered;
    private BankLibraryPanel libraryPanel;
    private volatile boolean running;
    private volatile long librarySession;
    private boolean resetting;
    private boolean runeLiteImportPending;
    private long libraryProfileId;
    private boolean screenshotPending;
    private String screenshotTag;
    private int screenshotNativeTab;
    private boolean screenshotKeepNativeTab;
    private int screenshotDelay, screenshotTimeout;

    private void startLibrary() throws Exception
    {
        running = true;
        librarySession++;
        potionSourceControl.migratePreference();
        configManager.setDefaultConfiguration(config, false);
        configManager.unsetConfiguration(CONFIG_GROUP, "removeTabSeparators");
        configManager.unsetConfiguration(CONFIG_GROUP, "preventTagTabDrags");
        configManager.setConfiguration(CONFIG_GROUP, "importFromFiles", false);
        libraryProfileId = currentProfileId();
        configManager.setConfiguration(CONFIG_GROUP, "importFromRuneLite", false);
        libraryStore.load();
        libraryPanel = new BankLibraryPanel(libraryStore.library, new TagCodec(gson), this::saveLibrary,
            this::openLibraryTab, this::refreshLibrary, this::importFromRuneLite, new BankLibraryPanel.FolderActions() {
                public void create(String moveTag) { createBankFolder(moveTag); }
                public void importInventorySetups() { importFromInventorySetups(); }
                public void importInventoryExport(String value) { importSharedTag(value); }
                public void rename(String name) { renameBankFolder(name); }
                public void remove(String name) { removeBankFolder(name); }
                public void chooseIcon(String name) { clientThread.invokeLater(() -> tabInterface.chooseFolderIcon(name)); }
                public void expanded(String name, boolean expanded) { setBankFolderExpanded(name, expanded); }
                public void move(String tag, String folder) { moveBankTab(tag, folder); }
                public javax.swing.Icon icon(int id) {
                    var image = itemManager.getImage(id);
                    if (image == null) return null;
                    image.onLoaded(() -> { if (libraryPanel != null) libraryPanel.repaint(); });
                    return new javax.swing.ImageIcon(image);
                }
            });
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        graphics.setColor(new java.awt.Color(218, 175, 83));
        graphics.fillRect(2, 6, 20, 15);
        graphics.fillRect(2, 3, 9, 4);
        graphics.dispose();
        navigation = net.runelite.client.ui.NavigationButton.builder().tooltip("Bank Overhaul").icon(image).priority(6).panel(libraryPanel).build();
        syncSidePanel();
        saveLibrary();
        bankEditHistory.start();
    }

    private void stopLibrary()
    {
        bankEditHistory.stop();
        screenshotPending = false;
        running = false;
        librarySession++;
        runeLiteImportPending = false;
        if (navigation != null && navigationRegistered) toolbar.removeNavigation(navigation);
        navigationRegistered = false;
        navigation = null;
        libraryPanel = null;
    }

    private void saveLibrary()
    {
        libraryStore.save();
        long session = librarySession;
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession) return;
            libraryStore.applyMissingTabs(tagManager, layoutManager);
            tabInterface.reloadTabs();
            javax.swing.SwingUtilities.invokeLater(this::refreshLibrary);
        });
    }

    private void refreshLibrary()
    {
        if (!running || libraryPanel == null) return;
        libraryStore.capture();
        libraryPanel.refresh();
    }

    public long bankLibraryRevision() { return librarySession; }

    public boolean rememberBankTab(String name,boolean storage)
    {
        if (!running) return false;
        try { bankRecovery.remember(name,!storage); return true; }
        catch (RuntimeException error) { recoveryMessage(error.getMessage()); return false; }
    }

    public void attachStoredTabs(net.runelite.api.Menu menu) { recoveryControls.fillStorageMenu(menu); }

    public void undoBankEdit(boolean redo)
    {
        if (!recoveryReady(librarySession,currentProfileId(),configManager.getRSProfileKey())) return;
        try
        {
            if (redo ? bankEditHistory.redo() : bankEditHistory.undo()) refreshRecoveredLibrary();
        }
        catch (RuntimeException error) { recoveryMessage("Could not restore this change. " + error.getMessage()); }
    }

    private boolean recoveryReady(long session,long profile,String account)
    {
        Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
        return running && session == librarySession && profile == currentProfileId()
            && java.util.Objects.equals(account,configManager.getRSProfileKey()) && bank != null && !bank.isHidden()
            && client.getGameState() == net.runelite.api.GameState.LOGGED_IN
            && client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB) != 15;
    }

    private void recoveryMessage(String text)
    { client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE,"",text == null ? "Saved tab data was retained." : text,null); }

    public void restoreBankTab(boolean trash,String id)
    {
        long session = librarySession, profile = currentProfileId(); String account = configManager.getRSProfileKey();
        if (!recoveryReady(session,profile,account)) return;
        try
        {
            BankRecovery.SavedTab saved = bankRecovery.find(trash,id);
            if (saved == null) { recoveryMessage("This saved tab is no longer available."); return; }
            if (bankRecovery.nameUsed(saved.tab.name)) requestRecoveryName(trash,id,saved.tab.name,session,profile,account);
            else finishTabRecovery(trash,id,saved.tab.name,session,profile,account);
        }
        catch (RuntimeException error) { recoveryMessage(error.getMessage()); }
    }

    private void requestRecoveryName(boolean trash,String id,String original,long session,long profile,String account)
    {
        if (!recoveryReady(session,profile,account)) return;
        chatboxPanelManager.openTextInput("Name already in use. Restore tab as:")
            .addCharValidator(c -> FILTERED_CHARS.test(c) && c != ',').value(original + " restored")
            .onDone((Consumer<String>) name -> clientThread.invoke(() -> {
                if (!recoveryReady(session,profile,account) || name == null || name.trim().isEmpty()) return;
                try
                {
                    String chosen = BankRecovery.validName(name);
                    if (bankRecovery.nameUsed(chosen)) { requestRecoveryName(trash,id,original,session,profile,account); return; }
                    finishTabRecovery(trash,id,chosen,session,profile,account);
                }
                catch (IllegalArgumentException error)
                { recoveryMessage(error.getMessage()); requestRecoveryName(trash,id,original,session,profile,account); }
            })).build();
    }

    private void finishTabRecovery(boolean trash,String id,String name,long session,long profile,String account)
    {
        if (!recoveryReady(session,profile,account)) return;
        bankEditHistory.checkpoint();
        bankRecovery.restore(trash,id,name,tagManager,layoutManager);
        bankEditHistory.checkpoint();
        refreshRecoveredLibrary();
        openBankTag(Text.standardize(name));
    }

    private void refreshRecoveredLibrary()
    {
        String previous = activeTag;
        librarySession++; runeLiteImportPending = false;
        libraryStore.load(); libraryStore.capture();
        tabInterface.closeTag(false); tabInterface.reloadTabs(); tabInterface.refreshFolderRows();
        if (previous != null && libraryStore.names().contains(previous)) openBankTag(previous); else bankSearch.layoutBank();
        long session = librarySession; BankLibrary restored = libraryStore.library;
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (running && session == librarySession && libraryPanel != null) libraryPanel.replaceLibrary(restored);
        });
    }

    /** Persist bank edits so the saved library cannot restore removed tabs or cleared items. */
    public void syncBankLibrary()
    {
        if (!running) return;
        libraryStore.capture();
        long session = librarySession;
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (running && session == librarySession && libraryPanel != null) libraryPanel.refresh();
        });
    }

    public void clearBankTabItems(String name)
    {
        String tag = Text.standardize(name);
        if (!running || !libraryStore.names().contains(tag)) return;
        tagManager.removeTag(tag);
        Layout empty = layoutManager.loadLayout(tag) == null ? null : new Layout(tag);
        if (empty != null) layoutManager.saveLayout(empty);
        if (tag.equals(activeTag)) openTag(tag, empty);
        syncBankLibrary();
        tabInterface.reloadTabs();
        bankSearch.layoutBank();
    }

    private void openLibraryTab(BankTab tab)
    {
        long session = librarySession;
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession) return;
            if (client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER) == null)
            {
                javax.swing.SwingUtilities.invokeLater(() -> javax.swing.JOptionPane.showMessageDialog(libraryPanel, "Open your bank first, then select Open in bank."));
                return;
            }
            if (!tab.folder.isEmpty()) libraryStore.setFolderExpanded(tab.folder, true);
            tabInterface.reloadTabs();
            openBankTag(Text.standardize(tab.name));
        });
    }

    public void showOrganiser()
    {
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || navigation == null || !navigationRegistered) return;
            refreshLibrary();
            toolbar.openPanel(navigation);
        });
    }

    private void syncSidePanel()
    {
        long session = librarySession;
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || session != librarySession || navigation == null) return;
            boolean enabled = config.sidePanel();
            if (enabled == navigationRegistered) return;
            if (enabled) { toolbar.addNavigation(navigation); navigationRegistered = true; toolbar.openPanel(navigation); }
            else { toolbar.removeNavigation(navigation); navigationRegistered = false; }
        });
    }

    public void chooseBankFolder()
    {
        createBankFolder(null);
    }

    private void selectBankFolder(String folder)
    {
        clientThread.invokeLater(() -> {
            libraryStore.selectFolder(folder);
            tabInterface.closeTag(true);
            tabInterface.reloadTabs();
        });
    }

    public boolean isTabVisible(String name) { return libraryStore.visible(name); }

    public java.util.List<com.betterbankorganising.tabs.TagTab> bankRows(java.util.List<com.betterbankorganising.tabs.TagTab> tabs)
    { return libraryStore.bankRows(tabs); }

    public java.util.List<com.betterbankorganising.tabs.TagTabOverview.Section> overviewSections(java.util.List<com.betterbankorganising.tabs.TagTab> tabs)
    { return libraryStore.overviewSections(tabs); }

    private void folderAction(Runnable action)
    {
        long session = librarySession;
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || session != librarySession) return;
            try
            {
                libraryStore.capture();
                action.run();
                libraryPanel.refresh();
                clientThread.invokeLater(() -> { if (running && session == librarySession) tabInterface.refreshFolderRows(); });
            }
            catch (IllegalArgumentException ex)
            {
                clientThread.invokeLater(() -> {
                    if (running && session == librarySession)
                        client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", ex.getMessage(), null);
                });
            }
        });
    }

    public void createBankFolder(String moveTag)
    {
        requestFolderName("Folder name:", "", name -> {
            if (moveTag != null && !libraryStore.names().contains(Text.standardize(moveTag)))
                throw new IllegalArgumentException("This tab no longer exists.");
            libraryStore.createFolder(name);
            if (moveTag != null) libraryStore.moveToFolder(moveTag, name.trim());
        });
    }

    public void createTabFromSetup()
    { createTabFromSetup(SetupFormat.EQUIPMENT); }

    public void createBankTabInFolder(String folder)
    {
        long session = librarySession, profile = currentProfileId();
        String account = configManager.getRSProfileKey();
        if (!recoveryReady(session,profile,account) || !libraryStore.folderNames().contains(folder)) return;
        chatboxPanelManager.openTextInput("Tab name").addCharValidator(FILTERED_CHARS)
            .onDone((Consumer<String>) name -> clientThread.invoke(() -> {
                if (!recoveryReady(session,profile,account)) return;
                if (!libraryStore.folderNames().contains(folder))
                { recoveryMessage("This folder no longer exists."); return; }
                String tag = name == null ? "" : Text.standardize(name);
                if (tag.isEmpty()) return;
                if (!tabInterface.saveSetupTab(new Layout(tag)))
                { recoveryMessage("That tab name is already in use. Choose a new name."); return; }
                libraryStore.capture();
                libraryStore.moveToFolder(tag,folder);
                tabInterface.refreshFolderRows();
                syncBankLibrary();
            })).build();
    }

    public void createTabFromSetup(SetupFormat format)
    {
        if (!running || client.getGameState() != net.runelite.api.GameState.LOGGED_IN
            || client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER) == null) return;
        SetupSnapshot setup = SetupSnapshot.capture(client, itemManager);
        if (setup.isEmpty())
        {
            client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", "Equip or carry some items before creating a setup tab.", null);
            return;
        }
        long session = librarySession, profile = currentProfileId();
        String account = configManager.getRSProfileKey();
        chatboxPanelManager.openTextInput("Setup tab name:")
            .addCharValidator(FILTERED_CHARS)
            .onDone((Consumer<String>) name -> clientThread.invoke(() -> {
                if (!running || session != librarySession || profile != currentProfileId()
                    || !java.util.Objects.equals(account, configManager.getRSProfileKey())
                    || client.getGameState() != net.runelite.api.GameState.LOGGED_IN) return;
                String tag = name == null ? "" : Text.standardize(name);
                if (tag.isEmpty()) return;
                if (!tabInterface.saveSetupTab(format == SetupFormat.AUTO
                    ? setup.autoLayout(new Layout(tag),config.autoLayoutStyle()) : setup.layout(tag, format)))
                {
                    client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", "That tab name is already in use. Choose a new name for this setup.", null);
                    return;
                }
                javax.swing.SwingUtilities.invokeLater(this::refreshLibrary);
            })).build();
    }

    public void addCurrentSetupToTab(String name)
    { addCurrentSetupToTab(name, SetupFormat.EQUIPMENT); }

    public Layout previewSetup(String name, SetupFormat format)
    {
        String tag = Text.standardize(name);
        if (!running || client.getGameState() != net.runelite.api.GameState.LOGGED_IN
            || "tagtabs".equals(tag) || !libraryStore.names().contains(tag)) return null;
        SetupSnapshot setup = SetupSnapshot.capture(client, itemManager);
        if (setup.isEmpty()) return null;
        Layout previous = layoutManager.loadLayout(tag);
        if (previous == null)
        {
            previous = new Layout(tag);
            for (int item : tagManager.getItemsForTag(tag)) previous.addItem(itemManager.canonicalize(Math.abs(item)));
        }
        return format == SetupFormat.AUTO ? setup.autoLayout(previous,config.autoLayoutStyle()) : setup.arrangeWithExtras(previous, format);
    }

    public Layout previewAutoLayout(Layout previous)
    { return SetupSnapshot.capture(client,itemManager).autoLayout(previous,config.autoLayoutStyle()); }

    public void autoLayoutBankTab(String name)
    {
        String tag=Text.standardize(name);
        long session=librarySession, profile=currentProfileId(); String account=configManager.getRSProfileKey();
        if (!recoveryReady(session,profile,account) || !tag.equals(getActiveTag())
            || (getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)==0) return;
        Layout old=layoutManager.loadLayout(tag), previous=old;
        if(previous==null)
        {
            previous=new Layout(tag);
            for(int item:tagManager.getItemsForTag(tag)) previous.addItem(itemManager.canonicalize(Math.abs(item)));
        }
        Layout arranged=previewAutoLayout(previous);
        boolean[] kept={false};
        openTag(tag,arranged);
        chatboxPanelManager.openTextMenuInput("Auto layout: " + config.autoLayoutStyle())
            .option("Keep", () -> {
                if(!recoveryReady(session,profile,account) || !tag.equals(getActiveTag())) return;
                bankEditHistory.checkpoint();
                for(int item:arranged.getLayout()) if(item>0) tagManager.addTag(item,tag,false);
                layoutManager.saveLayout(arranged); syncBankLibrary();
                kept[0]=true;
                bankEditHistory.checkpoint(); bankSearch.layoutBank();
            })
            .option("Cancel", () -> {
                if(recoveryReady(session,profile,account) && tag.equals(getActiveTag())) openTag(tag,old);
            })
            .onClose(() -> {
                if(!kept[0] && recoveryReady(session,profile,account) && tag.equals(getActiveTag())) openTag(tag,old);
                bankSearch.layoutBank();
            }).build();
    }

    public int previewItemCount(int item) { return layoutManager.previewItemCount(item); }

    public boolean hasBankTabs() { return !running || !libraryStore.names().isEmpty(); }

    public boolean isSetupTabEmpty(String name)
    {
        if (name == null || "tagtabs".equals(name)) return false;
        Layout layout = layoutManager.loadLayout(name);
        if (layout != null) for (int item : layout.getLayout()) if (item > 0) return false;
        return tagManager.getItemsForTag(name).isEmpty();
    }

    public void addCurrentSetupToTab(String name, SetupFormat format)
    {
        String tag = Text.standardize(name);
        if (!running || client.getGameState() != net.runelite.api.GameState.LOGGED_IN
            || "tagtabs".equals(tag) || !libraryStore.names().contains(tag)) return;
        Layout merged = previewSetup(tag, format);
        if (merged == null) return;
        for (int item : merged.getLayout()) if (item > 0) tagManager.addTag(item, tag, false);
        layoutManager.saveLayout(merged);
        openTag(tag, merged);
        javax.swing.SwingUtilities.invokeLater(this::refreshLibrary);
        client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", "Current gear, inventory and carried rune pouch contents added to " + tag + ".", null);
    }

    public void savePotionTagLayout(Layout layout)
    {
        if (!running || layout == null || !java.util.Objects.equals(getActiveTag(), layout.getTag())
            || (getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS) == 0) return;
        layoutManager.saveLayout(layout); openTag(layout.getTag(), layout);
    }

    public void saveShownReplacement(int slot,int saved,int shown)
    {
        String tag=getActiveTag(); Layout original=getActiveLayout();
        if(!recoveryReady(librarySession,currentProfileId(),configManager.getRSProfileKey()) || tag==null || "tagtabs".equals(tag)
            || (getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)==0 || saved<=0 || shown<=0 || saved==shown) return;
        ItemReplacementRules rules=new ItemReplacementRules(config);
        var bank=client.getItemContainer(net.runelite.api.gameval.InventoryID.BANK);
        if(!rules.enabled(saved) || !rules.candidates(saved).contains(shown) || bank==null || bank.count(shown)<=0) return;
        int requested=original==null ? tagManager.requestedItemFor(shown,tag) : original.getItemAtPos(slot);
        if(requested<=0 || itemManager.canonicalize(requested)!=saved) return;
        java.util.Map<Integer,int[]> edits=new java.util.LinkedHashMap<>();
        edits.put(slot,new int[]{saved,shown});
        applyShownReplacements(tag,original,edits);
    }

    public void removeShownItemTag(String tag,int slot,int shown)
    {
        if(tag==null || !tag.equals(getActiveTag()) || "tagtabs".equals(tag)
            || (getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)==0
            || !recoveryReady(librarySession,currentProfileId(),configManager.getRSProfileKey())) return;
        Widget parent=client.getWidget(InterfaceID.Bankmain.ITEMS);
        Widget cell=parent==null ? null : parent.getChild(slot);
        if(parent==null || parent.isHidden() || cell==null || cell.isHidden() || cell.getItemId()<=0 || shown<=0
            || itemManager.canonicalize(cell.getItemId())!=itemManager.canonicalize(shown)) return;
        shown=itemManager.canonicalize(shown);
        Layout original=getActiveLayout();
        int requested=original==null ? tagManager.requestedItemFor(shown,tag) : original.getItemAtPos(slot);
        int saved=requested>0 ? itemManager.canonicalize(requested) : shown;
        Set<Integer> removed=new java.util.HashSet<>(java.util.Arrays.asList(saved,shown));
        Set<Integer> variations=new java.util.HashSet<>();
        for(int id:removed) if(tagManager.getTags(id,true).contains(Text.standardize(tag)))
            variations.add(ItemVariationMapping.map(id));
        Layout updated=original==null ? null : new Layout(original);
        if(updated!=null)
            for(int i=0,length=updated.getLayout().length;i<length;i++)
            {
                int id=updated.getItemAtPos(i);
                if(id>0 && (removed.contains(itemManager.canonicalize(id)) || variations.contains(ItemVariationMapping.map(itemManager.canonicalize(id)))))
                    updated.setItemAtPos(-1,i);
            }
        bankEditHistory.checkpoint();
        for(int id:removed) tagManager.removeTag(id,tag);
        if(updated!=null) { layoutManager.saveLayout(updated); openTag(tag,updated); }
        else tabInterface.reloadActiveTab();
        syncBankLibrary(); bankEditHistory.checkpoint();
    }

    private java.util.Map<Integer,int[]> shownReplacements(String tag)
    {
        java.util.Map<Integer,int[]> edits=new java.util.LinkedHashMap<>();
        if(tag==null || !tag.equals(getActiveTag()) || "tagtabs".equals(tag)
            || (getOptions() & BankTagsService.OPTION_ALLOW_MODIFICATIONS)==0
            || !recoveryReady(librarySession,currentProfileId(),configManager.getRSProfileKey())) return edits;
        Widget parent=client.getWidget(InterfaceID.Bankmain.ITEMS);
        var bank=client.getItemContainer(InventoryID.BANK);
        if(parent==null || parent.isHidden() || parent.getChildren()==null || bank==null) return edits;
        Layout layout=getActiveLayout(); ItemReplacementRules rules=new ItemReplacementRules(config);
        for(Widget cell:parent.getChildren())
        {
            if(cell==null || cell.isHidden() || cell.getIndex()<0 || cell.getItemId()<=0) continue;
            int shown=itemManager.canonicalize(cell.getItemId());
            int requested=layout==null ? tagManager.requestedItemFor(shown,tag) : layout.getItemAtPos(cell.getIndex());
            if(requested<=0) continue;
            int saved=itemManager.canonicalize(requested);
            if(saved!=shown && rules.enabled(saved) && rules.candidates(saved).contains(shown) && bank.count(shown)>0)
                edits.put(cell.getIndex(),new int[]{saved,shown});
        }
        return edits;
    }

    public int shownReplacementCount(String tag) { return shownReplacements(tag).size(); }

    public void saveAllShownReplacements(String tag)
    {
        java.util.Map<Integer,int[]> edits=shownReplacements(tag);
        if(!edits.isEmpty()) applyShownReplacements(tag,getActiveLayout(),edits);
    }

    private void applyShownReplacements(String tag,Layout original,java.util.Map<Integer,int[]> edits)
    {
        Layout updated=original==null ? null : new Layout(original);
        if(updated!=null) edits.forEach((slot,ids)->updated.setItemAtPos(ids[1],slot));
        bankEditHistory.checkpoint();
        for(int[] ids:edits.values()) tagManager.addTag(ids[1],tag,false);
        // Other copies can still request the old item; only change the selected slot.
        Set<Integer> shown=new java.util.HashSet<>();
        for(int[] ids:edits.values()) shown.add(ids[1]);
        for(int saved:edits.values().stream().map(ids->ids[0]).collect(Collectors.toSet()))
            if(!shown.contains(saved) && (updated==null || java.util.Arrays.stream(updated.getLayout()).noneMatch(id->id>0 && itemManager.canonicalize(id)==saved)))
                tagManager.removeTag(saved,tag);
        if(updated!=null) { layoutManager.saveLayout(updated); openTag(tag,updated); }
        else tabInterface.reloadActiveTab();
        syncBankLibrary(); bankEditHistory.checkpoint();
    }

    public void renameBankFolder(String folder)
    {
        requestFolderName("New folder name:", folder, name -> libraryStore.renameFolder(folder, name));
    }

    public void removeBankFolder(String folder)
    {
        long session = librarySession;
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession) return;
            if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN)
            {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (running && session == librarySession) libraryPanel.setImportStatus("Log in to remove folders.");
                });
                return;
            }
            chatboxPanelManager.openTextMenuInput("Remove folder \"" + folder + "\"? Its tabs will be kept.")
                .option("Remove folder", () -> {
                    if (running && session == librarySession) folderAction(() -> libraryStore.removeFolder(folder));
                })
                .option("Cancel", () -> {}).build();
        });
    }

    private void requestFolderName(String prompt, String initial, Consumer<String> action)
    {
        long session = librarySession;
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession) return;
            if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN)
            {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (running && session == librarySession) libraryPanel.setImportStatus("Log in to name folders.");
                });
                return;
            }
            chatboxPanelManager.openTextInput(prompt).addCharValidator(c -> c != '<' && c != '>').value(initial)
                .onDone((Consumer<String>) name -> {
                    if (name == null || name.trim().isEmpty() || !running || session != librarySession) return;
                    folderAction(() -> action.accept(name));
                }).build();
        });
    }

    public void setBankFolderExpanded(String folder, boolean expanded)
    { folderAction(() -> libraryStore.setFolderExpanded(folder, expanded)); }

    public void setBankFolderIcon(String folder, int itemId)
    { folderAction(() -> libraryStore.setFolderIcon(folder, itemId)); }

    public void moveBankTab(String tag, String folder)
    { folderAction(() -> libraryStore.moveToFolder(tag, folder)); }

    public boolean reorderBankEntry(String source, String destination, boolean insert)
    {
        if (!libraryStore.canReorderRoot(source, destination)) return false;
        folderAction(() -> libraryStore.reorderRoot(source, destination, insert));
        return true;
    }

    public java.util.List<String> bankFolderNames()
    { return libraryStore.folderNames(); }

    public void takeTabScreenshot(String name) { requestBankScreenshot(Text.standardize(name)); }
    public void takeBankScreenshot() { requestBankScreenshot(null); }
    public void takeCurrentTabScreenshot() { requestBankScreenshot(activeTag, true); }

    private void requestBankScreenshot(String tag)
    { requestBankScreenshot(tag, false); }

    private void requestBankScreenshot(String tag, boolean currentView)
    {
        long session = librarySession;
        int requestedTab = client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB);
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession) return;
            Widget bank = client.getWidget(InterfaceID.Bankmain.ITEMS);
            if (bank == null || bank.isHidden())
            {
                client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", "Open your bank before taking a screenshot.", null);
                return;
            }
            if (currentView)
            {
                if (!java.util.Objects.equals(tag, activeTag)
                    || requestedTab != client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB)) return;
            }
            else if (tag == null)
            {
                closeBankTag();
                client.setVarbit(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB, 0);
                bankSearch.reset(true);
            }
            else openBankTag(tag);
            screenshotTag = tag; screenshotNativeTab = client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB);
            screenshotKeepNativeTab = currentView;
            screenshotDelay = 3; screenshotTimeout = 150; screenshotPending = true;
        });
    }

    @Subscribe
    public void onClientTick(net.runelite.api.events.ClientTick event)
    {
        if (!running || !screenshotPending) return;
        if (--screenshotTimeout <= 0)
        {
            screenshotPending = false;
            client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", "Screenshot could not finish. Please try again.", null);
            return;
        }
        if (client.isMenuOpen()) return;
        if (screenshotDelay-- > 0) return;
        if (!java.util.Objects.equals(screenshotTag, activeTag)
            || ((screenshotKeepNativeTab || screenshotTag == null)
                && client.getVarbitValue(net.runelite.api.gameval.VarbitID.BANK_CURRENTTAB) != screenshotNativeTab))
        { screenshotPending = false; return; }
        try
        {
            java.awt.image.BufferedImage image = BankScreenshotImage.render(client, spriteManager,
                screenshotTag == null ? (screenshotNativeTab == 0 ? "Bank" : "Bank tab " + screenshotNativeTab)
                    : "tagtabs".equals(screenshotTag) ? "All tabs" : "Tab: " + screenshotTag);
            screenshotPending = false;
            long session = librarySession;
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (!running || session != librarySession) return;
                String message;
                try {
                    java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(BankScreenshotImage.transferable(image), null);
                    message = "Bank screenshot copied to clipboard.";
                } catch (RuntimeException ex) { message = "Could not copy the screenshot. The clipboard may be busy; please try again."; }
                String result = message;
                clientThread.invokeLater(() -> {
                    if (running && session == librarySession) client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", result, null);
                });
            });
        }
        catch (BankScreenshotImage.SpritesPending ignored) { /* Retry after pending models have loaded. */ }
        catch (IllegalArgumentException ex)
        {
            screenshotPending = false;
            client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", ex.getMessage(), null);
        }
    }

    private long currentProfileId()
    {
        net.runelite.client.config.ConfigProfile profile = configManager.getProfile();
        return profile == null ? Long.MIN_VALUE : profile.getId();
    }

    public void importFromRuneLite()
    {
        long session = librarySession, profile = currentProfileId();
        String account = configManager.getRSProfileKey();
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || session != librarySession || runeLiteConfirmationPending || runeLiteImportPending) return;
            runeLiteConfirmationPending = true;
            boolean confirmed;
            try { confirmed = runeLiteImportConfirmation.confirm(); }
            finally { runeLiteConfirmationPending = false; }
            if (confirmed && running && session == librarySession && profile == currentProfileId()
                && java.util.Objects.equals(account, configManager.getRSProfileKey()))
                importFromRuneLiteConfirmed(session, profile, account);
        });
    }

    private void importFromRuneLiteConfirmed(long expectedSession, long expectedProfile, String expectedAccount)
    {
        long session = expectedSession;
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession || runeLiteImportPending || expectedProfile != currentProfileId()
                || !java.util.Objects.equals(expectedAccount, configManager.getRSProfileKey())) return;
            if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN)
            {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (running && session == librarySession) libraryPanel.setImportStatus("Log in, then import from RuneLite.");
                });
                return;
            }
            runeLiteImportPending = true;
            String result;
            boolean imported = false;
            try
            {
                long sourceProfile = currentProfileId();
                String sourceAccount = configManager.getRSProfileKey();
                if (sourceProfile == Long.MIN_VALUE || sourceAccount == null || sourceAccount.isBlank()
                    || sourceProfile != libraryProfileId) throw new IllegalStateException("Profile is changing.");
                CombinedRuneLiteImport prepared = CombinedRuneLiteImport.read(libraryStore,configManager,gson,itemManager,config.autoLayoutStyle());
                BankTabImport.Data data = prepared.data;
                if (!prepared.changes())
                {
                    result = prepared.kept==0 ? "No bank tabs or Inventory Setups found in your current RuneLite profile."
                        : "All " + prepared.kept + " RuneLite tabs/setups already exist. Nothing was changed.";
                }
                else
                {
                    if (session != librarySession || sourceProfile != currentProfileId()
                        || client.getGameState() != net.runelite.api.GameState.LOGGED_IN
                        || !java.util.Objects.equals(sourceAccount, configManager.getRSProfileKey())) return;
                    bankEditHistory.checkpoint();
                    libraryStore.importRuneLiteTabs(data, tagManager, layoutManager);
                    bankEditHistory.checkpoint();
                    try
                    {
                        if (client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER) != null)
                        {
                            tabInterface.reloadTabs();
                            bankSearch.layoutBank();
                        }
                    }
                    catch (RuntimeException ignored) { /* A closing bank does not invalidate a successful import. */ }
                    result = "Imported " + prepared.bankTabs + " bank tabs and " + prepared.inventoryTabs + " Inventory Setups tabs; "
                        + prepared.newFolders + " folders created. " + prepared.kept + " existing imports kept unchanged.";
                    imported = true;
                }
            }
            catch (IllegalArgumentException ex)
            {
                result = "Bank Tags or Inventory Setups contains invalid data. Nothing was imported; your existing tabs were kept.";
            }
            catch (RuntimeException ex)
            {
                result = "Could not import the current RuneLite profile. Your existing setups were kept. Try again after profile switching finishes.";
            }
            finally { runeLiteImportPending = false; }
            String message = result;
            boolean refresh = imported;
            client.addChatMessage(net.runelite.api.ChatMessageType.CONSOLE, "", message, null);
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (!running || session != librarySession) return;
                if (refresh) refreshLibrary();
                libraryPanel.setImportStatus(refresh ? "RuneLite import complete." : "No import completed. See game chat.");
            });
        });
    }

    public void importFromInventorySetups() { importInventorySetups(null); }

    private boolean inventoryImportReady(long session,long profile,String account)
    {
        return running && session==librarySession && profile!=Long.MIN_VALUE && profile==libraryProfileId
            && profile==currentProfileId() && account!=null && !account.isBlank()
            && java.util.Objects.equals(account,configManager.getRSProfileKey())
            && client.getGameState()==net.runelite.api.GameState.LOGGED_IN;
    }

    private void importInventorySetups(String clipboard)
    {
        long session=librarySession, profile=currentProfileId(); String account=configManager.getRSProfileKey();
        javax.swing.SwingUtilities.invokeLater(() -> {
            if(!running || session!=librarySession || runeLiteConfirmationPending || runeLiteImportPending) return;
            runeLiteConfirmationPending=true; boolean confirmed;
            try { confirmed=runeLiteImportConfirmation.confirmInventorySetups(); }
            finally { runeLiteConfirmationPending=false; }
            if(!confirmed) return;
            clientThread.invokeLater(() -> {
                if(!inventoryImportReady(session,profile,account) || runeLiteImportPending) return;
                runeLiteImportPending=true;
                try
                {
                    InventorySetupsImport reader=new InventorySetupsImport(gson,itemManager,config.autoLayoutStyle());
                    InventorySetupsImport.Source source=clipboard==null?reader.read(configManager):reader.clipboard(clipboard,configManager);
                    InventorySetupsImport.Result prepared=reader.plan(source,configManager,libraryStore.library);
                    if(!inventoryImportReady(session,profile,account)) return;
                    bankEditHistory.checkpoint();
                    libraryStore.importRuneLiteTabs(prepared.data,tagManager,layoutManager);
                    bankEditHistory.checkpoint();
                    refreshRecoveredLibrary();
                    recoveryMessage("Inventory Setups: imported "+prepared.data.tabs.size()+" tabs; "+prepared.skipped
                        +" previously imported tabs kept. "+prepared.renamed+" names adjusted to avoid conflicts.");
                }
                catch(RuntimeException error)
                { recoveryMessage("Inventory Setups import failed. Existing tabs and source data were retained. "+(error instanceof IllegalArgumentException?error.getMessage():"Try again after profile switching finishes.")); }
                finally { runeLiteImportPending=false; }
            });
        });
    }

    public void importSharedTag(String value)
    {
        if(value!=null && (value.stripLeading().startsWith("{") || value.stripLeading().startsWith("[")))
        { importInventorySetups(value); return; }
        long session = librarySession;
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || session != librarySession) return;
            try
            {
                BankTab tab = new TagCodec(gson).decode(value);
                libraryStore.capture();
                if (libraryStore.names().contains(Text.standardize(tab.name)))
                    throw new IllegalArgumentException("This tag already exists. Nothing was overwritten.");
                libraryStore.library.tabs.add(tab);
                if (!tab.folder.isEmpty() && !libraryStore.library.folders.contains(tab.folder))
                    libraryStore.library.folders.add(tab.folder);
                libraryStore.selectFolder("");
                saveLibrary();
                libraryPanel.refresh();
            }
            catch (IllegalArgumentException ex)
            {
                javax.swing.JOptionPane.showMessageDialog(libraryPanel, ex.getMessage(), "Import", javax.swing.JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    public void exportTagWithFolder(String name)
    {
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running) return;
            libraryStore.capture();
            libraryStore.library.tabs.stream().filter(t -> Text.standardize(t.name).equals(Text.standardize(name))).findFirst().ifPresent(tab -> {
                String value = new TagCodec(gson).encode(tab);
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(value), null);
                javax.swing.JOptionPane.showMessageDialog(libraryPanel, "Tag and folder copied to the clipboard.");
            });
        });
    }

    @Subscribe
    public void onProfileChanged(net.runelite.client.events.ProfileChanged event)
    {
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running) return;
            stopLibrary();
            clientThread.invokeLater(() -> { tabInterface.deinit(); reinitBank(); });
            try { startLibrary(); }
            catch (Exception ex) { throw new IllegalStateException("Could not load bank library for the selected profile", ex); }
        });
    }

	// banktags:item_<id>=tag,tag,tag,...
	// banktags:icon_<tag>=id
	// banktags:tagtabs=tab,tab,tab,...
	// banktags:layout_<tag>=item,item,item,...
	// banktags:hidden_<tag>=true
	public static final String CONFIG_GROUP = "betterbankorganising-engine";
	public static final String TAG_ICON_PREFIX = "icon_";
	public static final String TAG_TABS_CONFIG = "tagtabs";
	public static final String TAG_LAYOUT_PREFIX = "layout_";
	static final String ITEM_KEY_PREFIX = "item_";
	static final String TAG_HIDDEN_PREFIX = "hidden_";

	public static final String TAG_SEARCH = "tag:";
	private static final String EDIT_TAGS_MENU_OPTION = "Edit-tags";
	public static final String VAR_TAG_SUFFIX = "*";

	private static final int MAX_RESULT_COUNT = 250;

	private static final String SEARCH_BANK_INPUT_TEXT =
		"Show items whose names or tags contain the following text:<br>" +
			"(To show only tagged items, start your search with 'tag:')";
	private static final String SEARCH_BANK_INPUT_TEXT_FOUND =
		"Show items whose names or tags contain the following text: (%d found)<br>" +
			"(To show only tagged items, start your search with 'tag:')";

	public static final int BANK_ITEM_WIDTH = 36;
	public static final int BANK_ITEM_HEIGHT = 32;
	public static final int BANK_ITEM_X_PADDING = 12;
	public static final int BANK_ITEM_Y_PADDING = 4;
	public static final int BANK_ITEMS_PER_ROW = 8;
	public static final int BANK_ITEM_START_X = 51;
	public static final int BANK_ITEM_START_Y = 0;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	@Inject
	private TagManager tagManager;

	@Inject
	private TabInterface tabInterface;

	@Inject
	private LayoutManager layoutManager;

	@Inject
	private com.betterbankorganising.tabs.PotionBankView potionBankView;

    @Inject private SetupToolbar setupToolbar;
    @Inject private PotionSourceControl potionSourceControl;
    @Inject private com.betterbankorganising.tabs.BankScroll bankScroll;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private EventBus eventBus;

	@Inject
	private BankSearch bankSearch;

	@Inject
	private BankTagsConfig config;

	@Inject
	@Named("developerMode")
	boolean developerMode;

	@Getter
	private String activeTag;

	@Getter
	private BankTag activeBankTag;

	@Getter
	private Layout activeLayout;

	@Getter
	private int options;

	@Override
	public void configure(Binder binder)
	{
		// do not leak this to the global injector
		binder.bind(TagManager.class);
	}

	@Override
	protected Module getPublicModule()
	{
		return b ->
		{
			b.bind(BankTagsService.class).toProvider(Providers.of(this));
			b.bind(LayoutManager.class).toProvider(Providers.of(layoutManager));
			b.bind(TagManager.class).toProvider(Providers.of(tagManager));
		};
	}

	@Provides
	BankTagsConfig getConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BankTagsConfig.class);
	}

    @Override
    public void resetConfiguration()
    {
        long session = ++librarySession;
        long profile = currentProfileId();
        String account = configManager.getRSProfileKey();
        screenshotPending = false;
        runeLiteImportPending = false;
        resetting = true;
        try
        {
            bankEditHistory.stop();
            libraryStore.reset();
            configManager.setDefaultConfiguration(config, false);
            bankEditHistory.start();
        }
        finally { resetting = false; }
        replacementTooltip.reset();
        openTag(null, null);
        clientThread.invokeLater(() -> {
            if (!running || session != librarySession || profile != currentProfileId()
                || !java.util.Objects.equals(account, configManager.getRSProfileKey())) return;
            layoutManager.restorePotionOrganisation();
            potionBankView.restore();
            potionStorageButton.restore();
            setupToolbar.restore();
            potionSourceControl.restore();
            bankScroll.restore();
            recoveryControls.restore();
            bankTabSearch.restore();
            tabInterface.deinit();
            reinitBank();
            bankSearch.reset(true);
        });
        javax.swing.SwingUtilities.invokeLater(() -> {
            if (!running || session != librarySession || profile != currentProfileId()) return;
            syncSidePanel();
            if (libraryPanel != null) { libraryPanel.refresh(); libraryPanel.setImportStatus("Reset complete. All plugin tabs and tags were removed."); }
        });
    }
	@Override
	public void startUp() throws Exception
	{
		startLibrary();
		overlayManager.add(conflictWarning);
        replacementTooltip.reset();
        overlayManager.add(replacementTooltip);
        overlayManager.add(recoveryControls);
        eventBus.register(bankEditHistory);
        eventBus.register(recoveryControls);
        eventBus.register(wornTabMenus);
        eventBus.register(bankTabSearch);
		cleanConfig();
		tabSpriteRegistry.register();
		eventBus.register(tabInterface);
        eventBus.register(bankInventoryActions);
        eventBus.register(potionStorageButton);
		layoutManager.register();
		eventBus.register(potionBankView);
        eventBus.register(setupToolbar);
        eventBus.register(potionSourceControl);
        eventBus.register(bankScroll); bankScroll.register();
		clientThread.invokeLater(this::reinitBank);
	}

	@Override
	public void shutDown() throws Exception
	{
		overlayManager.remove(conflictWarning);
        overlayManager.remove(replacementTooltip);
        overlayManager.remove(recoveryControls);
        eventBus.unregister(bankEditHistory);
        eventBus.unregister(recoveryControls);
        eventBus.unregister(wornTabMenus);
        eventBus.unregister(bankTabSearch);
        replacementTooltip.reset();
		stopLibrary();
		eventBus.unregister(tabInterface);
        eventBus.unregister(bankInventoryActions);
        eventBus.unregister(potionStorageButton);
		layoutManager.unregister();
		eventBus.unregister(potionBankView);
        eventBus.unregister(setupToolbar);
        eventBus.unregister(potionSourceControl);
        eventBus.unregister(bankScroll); bankScroll.unregister();
		clientThread.invokeLater(() ->
		{
			// since the tab interface is unregistered from the eventbus, manually deinit it
			// and then reinit the bank.
			layoutManager.restorePotionOrganisation();
			potionBankView.restore();
            potionStorageButton.restore();
            recoveryControls.restore();
            bankTabSearch.restore();
            setupToolbar.restore();
            potionSourceControl.restore();
            bankScroll.restore();
			tabInterface.deinit();
			reinitBank();
		});
		tabSpriteRegistry.unregister();
	}

	private void reinitBank()
	{
		// call [clientscript,bankmain_init]
		Widget w = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		if (w != null)
		{
			client.createScriptEventBuilder(w.getOnLoadListener())
				.setSource(w)
				.build()
				.run();
		}
	}

	@Deprecated
	private void cleanConfig()
	{
		removeInvalidTags("tagtabs");

		List<String> tags = configManager.getConfigurationKeys(CONFIG_GROUP + ".item_");
		tags.forEach(s ->
		{
			String[] split = s.split("\\.", 2);
			removeInvalidTags(split[1]);
		});

		List<String> icons = configManager.getConfigurationKeys(CONFIG_GROUP + ".icon_");
		icons.forEach(s ->
		{
			String[] split = s.split("\\.", 2);
			String replaced = split[1].replaceAll("[<>/]", "");
			if (!split[1].equals(replaced))
			{
				String value = configManager.getConfiguration(CONFIG_GROUP, split[1]);
				configManager.unsetConfiguration(CONFIG_GROUP, split[1]);
				if (replaced.length() > "icon_".length())
				{
					configManager.setConfiguration(CONFIG_GROUP, replaced, value);
				}
			}
		});
	}

	@Deprecated
	private void removeInvalidTags(final String key)
	{
		final String value = configManager.getConfiguration(CONFIG_GROUP, key);
		if (value == null)
		{
			return;
		}

		String replaced = value.replaceAll("[<>:/]", "");
		if (!value.equals(replaced))
		{
			replaced = Text.toCSV(Text.fromCSV(replaced));
			if (replaced.isEmpty())
			{
				configManager.unsetConfiguration(CONFIG_GROUP, key);
			}
			else
			{
				configManager.setConfiguration(CONFIG_GROUP, key, replaced);
			}
		}
	}

	@Subscribe
	public void onGrandExchangeSearched(GrandExchangeSearched event)
	{
		final String input = client.getVarcStrValue(VarClientID.MESLAYERINPUT);
		if (!input.startsWith(TAG_SEARCH))
		{
			return;
		}

		event.consume();

		final String tag = input.substring(TAG_SEARCH.length()).trim();
		final Set<Integer> ids = tagManager.getItemsForTag(tag)
			.stream()
			.mapToInt(Math::abs)
			.mapToObj(ItemVariationMapping::getVariations)
			.flatMap(Collection::stream)
			.distinct()
			.filter(i -> itemManager.getItemComposition(i).isGeTradeable())
			.limit(MAX_RESULT_COUNT)
			.collect(Collectors.toCollection(TreeSet::new));

		client.setGeSearchResultIndex(0);
		client.setGeSearchResultCount(ids.size());
		client.setGeSearchResultIds(Shorts.toArray(ids));
	}

	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		String eventName = event.getEventName();

		int[] intStack = client.getIntStack();
		Object[] objectStack = client.getObjectStack();
		int intStackSize = client.getIntStackSize();
		int objectStackSize = client.getObjectStackSize();

		switch (eventName)
		{
			case "setSearchBankInputText":
				objectStack[objectStackSize - 1] = SEARCH_BANK_INPUT_TEXT;
				break;
			case "setSearchBankInputTextFound":
			{
				int matches = intStack[intStackSize - 1];
				objectStack[objectStackSize - 1] = String.format(SEARCH_BANK_INPUT_TEXT_FOUND, matches);
				break;
			}
			case "bankSearchFilter":
				final int itemId = intStack[intStackSize - 1];
				String searchfilter = (String) objectStack[objectStackSize - 1];

				BankTag tag = activeBankTag;
				boolean tagSearch = true;
				// Shared storage uses ~bankmain_filteritem too. Allow using tag searches in it but don't
				// apply the tag search from the active tab.
				final boolean bankOpen = client.getItemContainer(InventoryID.BANK) != null;
				if (tag == null || !bankOpen)
				{
					if (searchfilter.isEmpty())
					{
						return;
					}

					tagSearch = searchfilter.startsWith(TAG_SEARCH);
					if (tagSearch)
					{
						searchfilter = searchfilter.substring(TAG_SEARCH.length()).trim();
					}

					// Build a temporary BankTag using the search filter
					tag = buildSearchFilterBankTag(searchfilter);
				}

				if (itemId == -1 && activeLayout != null)
				{
					// item -1 always passes on a laid out tab so items can be dragged to it
					return;
				}

				if (itemId > -1 && tag.contains(itemId))
				{
					// return true
					intStack[intStackSize - 2] = 1;
				}
				else if (tagSearch)
				{
					// if the item isn't tagged we return false to prevent the item matching if the item name happens
					// to contain the tag name.
					intStack[intStackSize - 2] = 0;
				}
				break;
			case "getSearchingTagTab":
				intStack[intStackSize - 1] = activeBankTag != null ? 1 : 0;
				break;
			case "bankBuildTab":
				// Use the per-tab view when we want to hide the separators to avoid having to reposition items &
				// recomputing the scroll height.
				if (activeBankTag != null && (tabInterface.isTagTabActive() || activeLayout != null))
				{
					var stack = client.getIntStack();
					var sz = client.getIntStackSize();
					stack[sz - 1] = 1; // use single tab view mode
				}
				break;
		}
	}


	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
        if (replacementTooltip != null) replacementTooltip.onMenuEntryAdded(event);
		if (BankItemMenus.isTagAnchor(client, event))
		{
			Widget container = client.getWidget(event.getActionParam1());
			Widget item = container.getChild(event.getActionParam0());
			int itemId = item.getItemId();

			Collection<String> tags = tagManager.getTags(itemId, false);
			tags.addAll(tagManager.getTags(itemId, true));
			int tagCount = (int) tags.stream()
				.filter(tag -> developerMode || !tagManager.isHidden(tag))
				.count();

			String text = EDIT_TAGS_MENU_OPTION;
			if (tagCount > 0)
			{
				text += " (" + tagCount + ")";
			}

			int index = event.getOption().equals("Examine") ? -1 : -2;
			client.createMenuEntry(index)
				.setParam0(event.getActionParam0())
				.setParam1(event.getActionParam1())
				.setTarget(event.getTarget())
				.setOption(text)
				.setType(MenuAction.RUNELITE)
				.setIdentifier(event.getIdentifier())
				.setItemId(event.getItemId())
				.onClick(this::editTags);
		}
	}

	private void editTags(MenuEntry entry)
	{
		int itemId = entry.getItemId();
		ItemComposition itemComposition = itemManager.getItemComposition(itemId);
		String name = itemComposition.getName();

		// Get both tags and vartags and append * to end of vartags name
		List<String> tags = tagManager.getTags(itemId, false).stream()
			.filter(tag -> developerMode || !tagManager.isHidden(tag))
			.collect(Collectors.toList());

		tagManager.getTags(itemId, true).stream()
			.filter(tag -> developerMode || !tagManager.isHidden(tag))
			.map(tag -> tag + "*")
			.forEach(tags::add);

		String initialValue = Text.toCSV(tags);

		chatboxPanelManager.openTextInput(name + " tags:<br>(append " + VAR_TAG_SUFFIX + " for variation tag)")
			.addCharValidator(FILTERED_CHARS)
			.value(initialValue)
			.onDone((Consumer<String>) (newValue) ->
				clientThread.invoke(() ->
				{
					// Split inputted tags to vartags (ending with *) and regular tags
					final Collection<String> newTags = new ArrayList<>(Text.fromCSV(newValue.toLowerCase()));
					final Collection<String> newVarTags = new ArrayList<>(newTags).stream().filter(s -> s.endsWith(VAR_TAG_SUFFIX)).map(s ->
					{
						newTags.remove(s);
						return s.substring(0, s.length() - VAR_TAG_SUFFIX.length());
					}).collect(Collectors.toList());

					// And save them
					tagManager.setTagString(itemId, Text.toCSV(newTags), false);
					tagManager.setTagString(itemId, Text.toCSV(newVarTags), true);

					// If a tab if active, rebuild the bank to apply the changes
					tabInterface.reloadActiveTab();
				}))
			.build();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged configChanged)
	{
        if (resetting && CONFIG_GROUP.equals(configChanged.getGroup())) return;
        if (CONFIG_GROUP.equals(configChanged.getGroup()) && java.util.Arrays.asList("upgradePath", "cosmeticReplacements", "iDoHaveIt", "barrowsAndMoons").contains(configChanged.getKey()))
        {
            long session = librarySession;
            clientThread.invokeLater(() -> { if (running && session == librarySession) bankSearch.layoutBank(); });
        }
        if (CONFIG_GROUP.equals(configChanged.getGroup()) && "sidePanel".equals(configChanged.getKey())) syncSidePanel();
        if (configChanged.getGroup().equals(CONFIG_GROUP) && configChanged.getKey().equals("groupAllTagTabs"))
            clientThread.invokeLater(() -> { if (running) tabInterface.refreshFolderRows(); });
        if (configChanged.getGroup().equals(CONFIG_GROUP) && (configChanged.getKey().equals("importFromRuneLite") || configChanged.getKey().equals("importFromFiles"))
            && "true".equals(configChanged.getNewValue()))
        {
            configManager.setConfiguration(CONFIG_GROUP, configChanged.getKey(), false);
            importFromRuneLite();
        }
		if (configChanged.getGroup().equals(CONFIG_GROUP) && configChanged.getKey().equals("useTabs"))
		{
            long session = librarySession;
            clientThread.invokeLater(() -> { if (running && session == librarySession) reinitBank(); });
		}
	}

	public void openTag(String tag, Layout layout)
	{
		openTag(tag, layout, OPTION_ALLOW_MODIFICATIONS);
	}

	public void openTag(String tag, Layout layout, int options)
	{
		if (tag == null)
		{
			this.activeTag = null;
			this.activeBankTag = null;
			this.activeLayout = null;
			this.options = 0;
			return;
		}

		this.activeTag = tag;
		this.activeBankTag = buildSearchFilterBankTag(tag,true);
		this.activeLayout = layout;
		this.options = options;

		tabInterface.openTag(tag, layout, options, true);
	}

	private BankTag buildSearchFilterBankTag(String tag)
	{
        return buildSearchFilterBankTag(tag,false);
    }

    private BankTag buildSearchFilterBankTag(String tag,boolean exact)
    {
		// custom tags are combined with the tab
		final BankTag custom = tagManager.findTag(tag);
		return itemId -> (exact ? tagManager.findTagExact(itemId,tag) : tagManager.findTag(itemId, tag))
			|| (custom != null && custom.contains(itemId));
	}

	public void openBankTag(String name)
	{
		openBankTag(name, OPTION_ALLOW_MODIFICATIONS);
	}

	@Override
	public void openBankTag(String name, int options)
	{
		Layout layout = (options & OPTION_NO_LAYOUT) != 0 ? null : layoutManager.loadLayout(name);
		openTag(name, layout, options);
	}

	@Override
	public void closeBankTag()
	{
		tabInterface.closeTag(false);
		this.activeTag = null;
		this.activeBankTag = null;
		this.activeLayout = null;
		this.options = 0;
		bankSearch.layoutBank();
	}
}
