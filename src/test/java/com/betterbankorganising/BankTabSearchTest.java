package com.betterbankorganising;

import com.google.gson.Gson;
import java.util.*;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.vars.InputType;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

public class BankTabSearchTest
{
    Client client=mock(Client.class); ConfigManager config=mock(ConfigManager.class); BetterBankOrganisingPlugin plugin=mock(BetterBankOrganisingPlugin.class);
    List<Widget> children=new ArrayList<>(); Map<String,String> values=new HashMap<>(); Widget root=widget(-1,0), content=widget(-1,0), item=widget(0,36);
    BankTabSearch search; int[] scrollHeight={900};
    Widget widget(int index,int initialY)
    {
        Widget widget=mock(Widget.class); int[] y={initialY},mode={0}; boolean[] hidden={false};
        when(widget.getIndex()).thenReturn(index); when(widget.getOriginalY()).thenAnswer(i->y[0]); when(widget.getYPositionMode()).thenAnswer(i->mode[0]);
        doAnswer(i->{y[0]=i.getArgument(0);return widget;}).when(widget).setOriginalY(anyInt()); doAnswer(i->{mode[0]=i.getArgument(0);return widget;}).when(widget).setYPositionMode(anyInt());
        doAnswer(i->{hidden[0]=i.getArgument(0);return widget;}).when(widget).setHidden(anyBoolean()); when(widget.isHidden()).thenAnswer(i->hidden[0]); when(widget.isSelfHidden()).thenAnswer(i->hidden[0]);
        when(widget.getCanvasLocation()).thenReturn(new Point(100,50)); when(widget.getHeight()).thenReturn(240); return widget;
    }
    @Before public void setup()
    {
        when(config.getConfiguration(anyString(),anyString())).thenAnswer(i->values.get(i.getArgument(0)+"."+i.getArgument(1)));
        values.put(BankLibraryStore.ENGINE+".tagtabs","cox,cox speed,tob"); values.put(BankLibraryStore.ENGINE+".icon_cox","4151");
        when(config.getRSProfileKey()).thenReturn("a"); when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(InputType.SEARCH.getType()); when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("cox");
        when(client.getWidget(InterfaceID.Bankmain.UNIVERSE)).thenReturn(root); when(client.getWidget(InterfaceID.Bankmain.ITEMS)).thenReturn(content);
        when(content.getChildren()).thenReturn(new Widget[]{item}); when(content.getChild(0)).thenReturn(item);
        when(content.getScrollHeight()).thenAnswer(i->scrollHeight[0]); doAnswer(i->{scrollHeight[0]=i.getArgument(0);return content;}).when(content).setScrollHeight(anyInt());
        when(root.createChild(anyInt(),anyInt())).thenAnswer(i->{Widget widget=widget(children.size(),0);children.add(widget);return widget;});
        when(root.getChild(anyInt())).thenAnswer(i->{int n=i.getArgument(0);return n<0||n>=children.size()?null:children.get(n);});
        search=new BankTabSearch(client,config,plugin,new BankLibraryStore(config,new Gson()));
    }
    @Test public void tabMatchesPrecedeUnchangedNativeItemsWithSeparatorAndNoAccumulatedOffset()
    {
        assertEquals(Arrays.asList("cox","cox speed"),BankTabSearch.matching(Arrays.asList("cox","cox speed","tob"),"cox"));
        search.onBeforeRender(new BeforeRender()); assertEquals(112,item.getOriginalY()); assertEquals(976,scrollHeight[0]);
        search.onBeforeRender(new BeforeRender()); assertEquals(112,item.getOriginalY()); assertEquals(7,children.size());
        verify(children.get(1),atLeastOnce()).setItemId(4151); verify(children.get(6)).setText("---------------- Items ----------------");
        verify(item,never()).setItemId(anyInt()); verify(item,never()).setAction(anyInt(),anyString()); verify(item,never()).setHidden(anyBoolean());
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("no match"); search.onBeforeRender(new BeforeRender());
        assertEquals(36,item.getOriginalY()); assertEquals(900,scrollHeight[0]); for(Widget widget:children) assertTrue(widget.isHidden());
    }
    @Test public void ownedResultOpensTabAndOldQueryCannotTriggerReusedMenu()
    {
        search.onBeforeRender(new BeforeRender()); WornTabMenusTest.Entry binding=new WornTabMenusTest.Entry(); binding.entry.setOption("Open tab"); binding.entry.setType(MenuAction.CC_OP);
        when(binding.entry.getParam1()).thenReturn(InterfaceID.Bankmain.UNIVERSE); when(binding.entry.getParam0()).thenReturn(1);
        search.onMenuEntryAdded(new MenuEntryAdded(binding.entry)); assertEquals(MenuAction.RUNELITE,binding.type);
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("tob"); binding.click(); verify(plugin,never()).openBankTag(anyString());
        when(client.getVarcStrValue(VarClientID.MESLAYERINPUT)).thenReturn("cox"); binding.click(); verify(plugin).openBankTag("cox"); assertEquals(36,item.getOriginalY());
    }
    @Test public void nativeRebuildAndDisableRestoreOnlyOwnedGeometry()
    {
        search.onBeforeRender(new BeforeRender()); search.onScriptPreFired(new ScriptPreFired(ScriptID.BANKMAIN_FINISHBUILDING)); assertEquals(36,item.getOriginalY());
        search.onBeforeRender(new BeforeRender()); item.setOriginalY(200); search.restore(); assertEquals(200,item.getOriginalY());
        when(plugin.getActiveTag()).thenReturn("cox"); search.onBeforeRender(new BeforeRender()); assertEquals(200,item.getOriginalY());
    }
    @Test public void largeResultListsOnlyAllocateVisibleWidgets()
    {
        List<String> names=new ArrayList<>(); for(int i=0;i<1000;i++) names.add("cox"+i); values.put(BankLibraryStore.ENGINE+".tagtabs",String.join(",",names));
        search.onBeforeRender(new BeforeRender()); assertTrue(children.size()<150); assertTrue(scrollHeight[0]>6000);
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(InputType.NONE.getType()); search.onBeforeRender(new BeforeRender()); assertEquals(900,scrollHeight[0]);
    }
}
