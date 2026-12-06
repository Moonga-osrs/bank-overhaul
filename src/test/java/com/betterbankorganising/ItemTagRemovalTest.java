package com.betterbankorganising;

import com.betterbankorganising.tabs.*;
import com.google.gson.Gson;
import java.util.*;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ItemTagRemovalTest
{
    final Map<String,String> values=new HashMap<>();
    final ConfigManager config=mock(ConfigManager.class);
    final ItemManager items=mock(ItemManager.class);
    final Client client=mock(Client.class);
    final Widget bank=mock(Widget.class), parent=mock(Widget.class), cell=mock(Widget.class);
    final LayoutManager layouts=mock(LayoutManager.class);
    final TabInterface tabs=mock(TabInterface.class);
    final BankEditHistory history=mock(BankEditHistory.class);
    final BetterBankOrganisingPlugin plugin=spy(new BetterBankOrganisingPlugin());
    final BankTagsConfig settings=new BankTagsConfig(){public void position(int i){} public void tab(String s){}};
    TagManager tags;
    BankLibraryStore store;
    void field(String name,Object value) throws Exception
    { var f=BetterBankOrganisingPlugin.class.getDeclaredField(name); f.setAccessible(true); f.set(plugin,value); }
    String key(String suffix) { return BankLibraryStore.ENGINE+"."+suffix; }
    @Before public void setup() throws Exception
    {
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i->values.get(i.getArgument(0)+"."+i.getArgument(1)));
        when(config.getConfigurationKeys(anyString())).thenAnswer(i->values.keySet().stream().filter(k->k.startsWith(i.getArgument(0))).collect(java.util.stream.Collectors.toList()));
        doAnswer(i->{values.put(i.getArgument(0)+"."+i.getArgument(1),String.valueOf((Object)i.getArgument(2)));return null;}).when(config).setConfiguration(anyString(),anyString(),any());
        doAnswer(i->{values.remove(i.getArgument(0)+"."+i.getArgument(1));return null;}).when(config).unsetConfiguration(anyString(),anyString());
        when(items.canonicalize(anyInt())).thenAnswer(i->i.getArgument(0));
        var ctor=TagManager.class.getDeclaredConstructor(ItemManager.class,ConfigManager.class); ctor.setAccessible(true); tags=ctor.newInstance(items,config);
        var f=TagManager.class.getDeclaredField("replacements"); f.setAccessible(true); f.set(tags,new ItemReplacementRules(settings));
        f=TagManager.class.getDeclaredField("client"); f.setAccessible(true); f.set(tags,client);
        store=new BankLibraryStore(config,new Gson()); values.put(key("tagtabs"),"tfa,other");
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(bank);
        when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(parent); when(parent.getChild(2)).thenReturn(cell);
        field("running",true); field("client",client); field("configManager",config); field("itemManager",items);
        field("tagManager",tags); field("layoutManager",layouts); field("libraryStore",store); field("tabInterface",tabs);
        field("bankEditHistory",history); field("config",settings); field("activeTag","tfa"); field("options",BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        doAnswer(i->{Layout l=i.getArgument(0); values.put(key("layout_"+l.getTag()),Arrays.stream(l.getLayout()).mapToObj(String::valueOf).collect(java.util.stream.Collectors.joining(",")));return null;}).when(layouts).saveLayout(any());
        doAnswer(i->{field("activeLayout",i.getArgument(1));return null;}).when(plugin).openTag(anyString(),nullable(Layout.class));
    }
    @Test public void removingDisplayedCosmeticDeletesSavedMembershipAndAllCopiesAndPersistsLibrary() throws Exception
    {
        Layout original=new Layout("tfa",new int[]{21021,-1,21021,385}); field("activeLayout",original);
        values.put(key("item_21021"),"tfa,tfa old,other"); values.put(key("item_385"),"tfa"); values.put(key("layout_other"),"21021");
        when(cell.getItemId()).thenReturn(24666);
        ItemContainer stock=mock(ItemContainer.class); when(client.getItemContainer(InventoryID.BANK)).thenReturn(stock); when(stock.count(24666)).thenReturn(1);
        assertTrue(tags.findTag(24666,"tfa"));
        plugin.openTag("tfa",original,BankTagsService.OPTION_ALLOW_MODIFICATIONS);
        plugin.removeShownItemTag("tfa",2,24666);
        assertFalse(tags.findTagExact(24666,"tfa")); assertFalse(plugin.getActiveBankTag().contains(24666));
        assertEquals("tfa old,other",values.get(key("item_21021")));
        assertEquals("-1,-1,-1,385",values.get(key("layout_tfa"))); assertEquals("21021",values.get(key("layout_other")));
        assertEquals("tfa",values.get(key("item_385"))); assertArrayEquals(new int[]{21021,-1,21021,385},original.getLayout());
        store.load(); BankTab saved=store.library.tabs.stream().filter(t->t.name.equals("tfa")).findFirst().get();
        assertFalse(saved.itemIds.contains(21021)); assertFalse(saved.layout.containsValue(21021)); assertEquals(Integer.valueOf(385),saved.layout.get(3));
        verify(history,times(2)).checkpoint();
    }
    @Test public void normalStorageOnlyAndPlaceholderRequestsCanBeRemovedWithoutPositiveBankStock() throws Exception
    {
        Layout original=new Layout("tfa",new int[]{385,-1,3024}); field("activeLayout",original);
        values.put(key("item_3024"),"tfa,other"); when(cell.getItemId()).thenReturn(3025); when(items.canonicalize(3025)).thenReturn(3024);
        plugin.removeShownItemTag("tfa",2,3025);
        assertEquals("other",values.get(key("item_3024"))); assertEquals("385,-1,-1",values.get(key("layout_tfa")));
        field("activeLayout",new Layout("tfa",new int[]{385,-1,4151})); values.put(key("item_4151"),"tfa,other"); when(cell.getItemId()).thenReturn(4151);
        plugin.removeShownItemTag("tfa",2,4151); assertEquals("other",values.get(key("item_4151")));
    }
    @Test public void nonLayoutAlternativeRemovesOriginalTagAndRetainsOtherTabs()
    {
        values.put(key("item_19544"),"tfa,other"); when(cell.getItemId()).thenReturn(31106);
        plugin.removeShownItemTag("tfa",2,31106);
        assertEquals("other",values.get(key("item_19544"))); verify(tabs).reloadActiveTab(); verify(layouts,never()).saveLayout(any());
    }
    @Test public void staleItemWrongTabAndReadOnlyContextsLeaveSavedDataUntouched() throws Exception
    {
        values.put(key("item_4151"),"tfa"); when(cell.getItemId()).thenReturn(385);
        plugin.removeShownItemTag("tfa",2,4151); plugin.removeShownItemTag("other",2,385);
        when(cell.getItemId()).thenReturn(4151); field("options",0); plugin.removeShownItemTag("tfa",2,4151);
        assertEquals("tfa",values.get(key("item_4151"))); verifyNoInteractions(history,layouts);
    }
}
