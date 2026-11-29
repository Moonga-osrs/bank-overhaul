package com.betterbankorganising;

import com.google.gson.Gson;
import com.betterbankorganising.tabs.*;
import java.util.*;
import java.util.function.Consumer;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.*;
import net.runelite.client.plugins.bank.BankSearch;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankRecoveryFlowTest
{
    BetterBankOrganisingPlugin plugin=spy(new BetterBankOrganisingPlugin());
    Client client=mock(Client.class); ConfigManager config=mock(ConfigManager.class);
    BankRecovery recovery=mock(BankRecovery.class); BankEditHistory history=mock(BankEditHistory.class);
    LayoutManager layouts=mock(LayoutManager.class); TagManager tags=mock(TagManager.class);
    ChatboxPanelManager chatbox=mock(ChatboxPanelManager.class);
    ChatboxTextInput input=mock(ChatboxTextInput.class,RETURNS_SELF);
    ChatboxTextMenuInput menu=mock(ChatboxTextMenuInput.class,RETURNS_SELF);
    Map<String,Runnable> choices=new LinkedHashMap<>();
    Consumer<String> submission; Runnable close;
    BankLibraryStore store;
    void field(String name,Object value) throws Exception { var f=BetterBankOrganisingPlugin.class.getDeclaredField(name); f.setAccessible(true); f.set(plugin,value); }
    @Before public void setup() throws Exception
    {
        store=new BankLibraryStore(config,new Gson());
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN); when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(mock(Widget.class)); when(config.getRSProfileKey()).thenReturn("a");
        when(chatbox.openTextInput(anyString())).thenReturn(input); when(chatbox.openTextMenuInput(anyString())).thenReturn(menu);
        doAnswer(i->{submission=i.getArgument(0); return input;}).when(input).onDone(any(Consumer.class));
        doAnswer(i->{choices.put(i.getArgument(0),i.getArgument(1)); return menu;}).when(menu).option(anyString(),any(Runnable.class));
        doAnswer(i->{close=i.getArgument(0); return menu;}).when(menu).onClose(any(Runnable.class));
        ClientThread thread=mock(ClientThread.class); doAnswer(i->{((Runnable)i.getArgument(0)).run(); return null;}).when(thread).invoke(any(Runnable.class));
        field("running",true); field("client",client); field("configManager",config); field("clientThread",thread); field("chatboxPanelManager",chatbox);
        field("bankRecovery",recovery); field("bankEditHistory",history); field("libraryStore",store); field("tagManager",tags); field("layoutManager",layouts);
        field("tabInterface",mock(TabInterface.class)); field("bankSearch",mock(BankSearch.class)); field("itemManager",mock(ItemManager.class));
        field("config",new BankTagsConfig(){public void position(int i){} public void tab(String s){}});
        doNothing().when(plugin).openTag(anyString(),nullable(Layout.class)); doNothing().when(plugin).openBankTag(anyString()); doNothing().when(plugin).syncBankLibrary();
    }
    @Test public void occupiedNamePromptsAndCancelDoesNotRestoreButFreshNameDoes()
    {
        BankRecovery.SavedTab saved=new BankRecovery.SavedTab(); saved.tab=new BankTab(); saved.tab.name="cox";
        when(recovery.find(true,"id")).thenReturn(saved); when(recovery.nameUsed("cox")).thenReturn(true);
        plugin.restoreBankTab(true,"id"); verify(chatbox).openTextInput("Name already in use. Restore tab as:");
        submission.accept(""); verify(recovery,never()).restore(anyBoolean(),anyString(),anyString(),any(),any());
        submission.accept("CoX restored"); verify(recovery).restore(true,"id","cox restored",tags,layouts);
        verify(plugin).openBankTag("cox restored");
    }
    @Test public void namePromptCannotRestoreIntoChangedAccount()
    {
        BankRecovery.SavedTab saved=new BankRecovery.SavedTab(); saved.tab=new BankTab(); saved.tab.name="cox";
        when(recovery.find(false,"id")).thenReturn(saved); when(recovery.nameUsed("cox")).thenReturn(true);
        plugin.restoreBankTab(false,"id"); when(config.getRSProfileKey()).thenReturn("b"); submission.accept("new name");
        verify(recovery,never()).restore(anyBoolean(),anyString(),anyString(),any(),any());
    }
    @Test public void autoLayoutCancelAndDismissDoNotPersistWhileKeepAddsTagsAndCanBeUndone() throws Exception
    {
        field("activeTag","cox"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        Layout previous=new Layout("cox"); previous.setItemAtPos(385,6); when(layouts.loadLayout("cox")).thenReturn(previous);
        Layout arranged=new Layout("cox"); arranged.setItemAtPos(4151,0); doReturn(arranged).when(plugin).previewAutoLayout(any());
        plugin.autoLayoutBankTab("cox"); choices.get("Cancel").run(); close.run(); verify(layouts,never()).saveLayout(any()); verifyNoInteractions(tags);
        plugin.autoLayoutBankTab("cox"); close.run(); verify(layouts,never()).saveLayout(any());
        plugin.autoLayoutBankTab("cox"); choices.get("Keep").run(); close.run(); verify(layouts).saveLayout(arranged); verify(tags).addTag(4151,"cox",false);
        verify(history,times(2)).checkpoint();
    }
    @Test public void footerAutoFormatUsesConfiguredStyleForBothPreviewAndSavedItems() throws Exception
    {
        when(config.getConfiguration(BankLibraryStore.ENGINE,"tagtabs")).thenReturn("cox");
        ItemContainer held=mock(ItemContainer.class);
        when(held.getItems()).thenReturn(new Item[]{new Item(385,1),new Item(3024,1)});
        when(client.getItemContainer(net.runelite.api.gameval.InventoryID.INV)).thenReturn(held);
        ItemManager items=mock(ItemManager.class); when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0)); field("itemManager",items);
        BankTagsConfig settings=mock(BankTagsConfig.class,CALLS_REAL_METHODS); field("config",settings);
        Layout zigzag=plugin.previewSetup("cox",SetupFormat.AUTO);
        assertEquals(385,zigzag.getItemAtPos(0)); assertEquals(3024,zigzag.getItemAtPos(8));
        plugin.addCurrentSetupToTab("cox",SetupFormat.AUTO);
        org.mockito.ArgumentCaptor<Layout> saved=org.mockito.ArgumentCaptor.forClass(Layout.class);
        verify(layouts).saveLayout(saved.capture()); assertArrayEquals(zigzag.getLayout(),saved.getValue().getLayout());
        when(settings.autoLayoutStyle()).thenReturn(AutoLayoutStyle.PRESETS);
        Layout presets=plugin.previewSetup("cox",SetupFormat.AUTO);
        assertEquals(385,presets.getItemAtPos(4)); assertEquals(3024,presets.getItemAtPos(5));
        assertArrayEquals(presets.getLayout(),plugin.previewSetup("cox",SetupFormat.EQUIPMENT).getLayout());
    }

    @Test public void autoLayoutOldPromptCannotSaveAfterAccountSwitch() throws Exception
    {
        field("activeTag","cox"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        Layout previous=new Layout("cox"); when(layouts.loadLayout("cox")).thenReturn(previous); doReturn(previous).when(plugin).previewAutoLayout(any());
        plugin.autoLayoutBankTab("cox"); when(config.getRSProfileKey()).thenReturn("b"); choices.get("Keep").run(); verify(layouts,never()).saveLayout(any());
    }
}
