package com.betterbankorganising;

import com.betterbankorganising.tabs.TabSprites;
import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.vars.InputType;
import net.runelite.api.widgets.*;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.util.Text;

/** Matching tabs precede native item search results. Native item IDs, filters and actions are unchanged. */
@Singleton
public class BankTabSearch
{
    private final Client client;
    private final ConfigManager config;
    private final BetterBankOrganisingPlugin plugin;
    private final BankLibraryStore store;
    private Widget root,viewport,line;
    private final List<Widget[]> pool=new ArrayList<>();
    private final Map<Widget,String> targets=new IdentityHashMap<>();
    private final Map<Widget,Shift> shifted=new IdentityHashMap<>();
    private String query;
    private int baseHeight,appliedHeight;
    @Inject public BankTabSearch(Client client,ConfigManager config,BetterBankOrganisingPlugin plugin,BankLibraryStore store)
    { this.client=client; this.config=config; this.plugin=plugin; this.store=store; }
    private String search()
    {
        if(client.getVarcIntValue(VarClientID.MESLAYERMODE)!=InputType.SEARCH.getType() || plugin.getActiveTag()!=null) return "";
        String text=client.getVarcStrValue(VarClientID.MESLAYERINPUT);
        return text==null?"":Text.standardize(text.trim());
    }
    static List<String> matching(List<String> names,String query)
    { List<String> result=new ArrayList<>(); if(!query.isBlank()) for(String name:names) if(Text.standardize(name).contains(query)) result.add(name); return result; }
    private boolean ready()
    {
        Widget bank=client.getWidget(InterfaceID.Bankmain.UNIVERSE), items=client.getWidget(InterfaceID.Bankmain.ITEMS);
        return bank!=null && !bank.isHidden() && items!=null && !items.isHidden() && client.getGameState()==GameState.LOGGED_IN
            && client.getVarbitValue(VarbitID.BANK_CURRENTTAB)!=15;
    }
    private long profile() { var value=config.getProfile(); return value==null?Long.MIN_VALUE:value.getId(); }

    @Subscribe(priority=-40) public void onBeforeRender(BeforeRender event)
    {
        String text=search(); if(!ready() || text.isBlank()) { restore(); return; }
        List<String> matches=matching(store.names(),text);
        if(matches.isEmpty()) { restore(); return; }
        Widget bank=client.getWidget(InterfaceID.Bankmain.UNIVERSE), items=client.getWidget(InterfaceID.Bankmain.ITEMS);
        if(root!=bank || viewport!=items || !Objects.equals(query,text))
        { restore(); root=bank; viewport=items; query=text; }
        Point origin=root.getCanvasLocation(), location=items.getCanvasLocation(); if(origin==null || location==null) return;
        int offset=((matches.size()+7)/8)*54+22;
        Widget[] children=items.getChildren();
        if(children!=null) for(Widget child:children) if(child!=null && !child.isSelfHidden())
        {
            Shift previous=shifted.get(child);
            if(previous!=null && previous.matches() && previous.offset==offset) continue;
            if(previous!=null) previous.restore();
            Shift next=new Shift(child,offset); shifted.put(child,next); next.apply();
        }
        if(items.getScrollHeight()!=appliedHeight || appliedHeight==0)
            baseHeight=items.getScrollHeight();
        boolean resized=appliedHeight!=baseHeight+offset || items.getScrollHeight()!=baseHeight+offset;
        appliedHeight=baseHeight+offset; items.setScrollHeight(appliedHeight);
        if(resized) client.runScript(ScriptID.UPDATE_SCROLLBAR,InterfaceID.Bankmain.SCROLLBAR,InterfaceID.Bankmain.ITEMS,items.getScrollY());
        targets.clear(); for(Widget[] widgets:pool) for(Widget widget:widgets) widget.setHidden(true);
        int scroll=items.getScrollY(), first=Math.max(0,scroll/54)*8, last=Math.min(matches.size(),((scroll+items.getHeight())/54+1)*8), used=0;
        for(int index=first;index<last;index++)
        {
            Widget[] widgets;
            if(used<pool.size() && root.getChild(pool.get(used)[0].getIndex())==pool.get(used)[0]) widgets=pool.get(used);
            else
            {
                widgets=new Widget[]{root.createChild(-1,WidgetType.GRAPHIC),root.createChild(-1,WidgetType.GRAPHIC),root.createChild(-1,WidgetType.TEXT)};
                if(used<pool.size()) pool.set(used,widgets); else pool.add(widgets);
                widgets[0].setSpriteId(TabSprites.TAB_BACKGROUND.getSpriteId()); widgets[2].setFontId(FontID.PLAIN_11);
                widgets[2].setXTextAlignment(1); widgets[2].setTextColor(0xffd781); widgets[2].setTextShadowed(true);
                for(Widget widget:widgets)
                { widget.setAction(0,"Open tab"); widget.setClickMask(2); widget.setHasListener(true); widget.setNoClickThrough(true); widget.setOnOpListener((JavaScriptCallback)e->{}); }
            }
            used++; String name=matches.get(index); int x=location.getX()-origin.getX()+51+(index%8)*48, y=location.getY()-origin.getY()+(index/8)*54-scroll;
            String icon=config.getConfiguration(BankLibraryStore.ENGINE,"icon_"+name); int id=net.runelite.api.gameval.ItemID.SPADE;
            try { if(icon!=null) id=Integer.parseInt(icon); } catch(NumberFormatException ignored) { }
            widgets[1].setItemId(id); widgets[1].setItemQuantity(1); widgets[1].setItemQuantityMode(ItemQuantityMode.NEVER);
            widgets[2].setText(name.length()>8?name.substring(0,7)+"...":name);
            int top=(index/8)*54-scroll;
            place(widgets[0],x,y,44,50,top>=0 && top+50<=items.getHeight());
            place(widgets[1],x+4,y+1,36,32,top>=0 && top+33<=items.getHeight());
            place(widgets[2],x,y+34,44,14,top+34>=0 && top+48<=items.getHeight());
            for(Widget widget:widgets) { widget.setName("<col=ff981f>"+name+"</col>"); targets.put(widget,name); }
        }
        if(line==null || root.getChild(line.getIndex())!=line)
        { line=root.createChild(-1,WidgetType.TEXT); line.setFontId(FontID.PLAIN_11); line.setTextColor(0xaa9b80); line.setXTextAlignment(1); line.setText("---------------- Items ----------------"); line.setClickMask(0); }
        int top=offset-22-scroll;
        place(line,location.getX()-origin.getX()+51,location.getY()-origin.getY()+top,384,18,top>=0 && top+18<=items.getHeight());
    }
    private static void place(Widget widget,int x,int y,int width,int height,boolean visible)
    { widget.setPos(x,y,0,0); widget.setOriginalWidth(width); widget.setOriginalHeight(height); widget.setWidthMode(0); widget.setHeightMode(0); widget.setHidden(!visible); widget.revalidate(); }

    @Subscribe(priority=155) public void onMenuEntryAdded(MenuEntryAdded event)
    {
        MenuEntry entry=event.getMenuEntry(); if(root==null || entry==null || event.getActionParam1()!=InterfaceID.Bankmain.UNIVERSE) return;
        Widget widget=root.getChild(event.getActionParam0()); String name=targets.get(widget);
        if(name==null || widget.isHidden() || !"Open tab".equals(entry.getOption())
            || (entry.getType()!=MenuAction.CC_OP && entry.getType()!=MenuAction.CC_OP_LOW_PRIORITY)) return;
        String text=query, account=config.getRSProfileKey(); long profile=profile(), revision=plugin.bankLibraryRevision(); Widget bank=root;
        entry.setType(MenuAction.RUNELITE).onClick(clicked -> {
            if(clicked!=entry || entry.getType()!=MenuAction.RUNELITE || !"Open tab".equals(entry.getOption())
                || entry.getParam1()!=InterfaceID.Bankmain.UNIVERSE || entry.getParam0()!=widget.getIndex()
                || !ready() || root!=bank || root!=client.getWidget(InterfaceID.Bankmain.UNIVERSE)
                || root.getChild(widget.getIndex())!=widget || widget.isHidden() || !name.equals(targets.get(widget))
                || !Objects.equals(text,search()) || !Objects.equals(account,config.getRSProfileKey()) || profile!=profile()
                || revision!=plugin.bankLibraryRevision() || !store.names().contains(name)) return;
            restore(); plugin.openBankTag(name);
        });
    }
    @Subscribe(priority=200) public void onScriptPreFired(ScriptPreFired event)
    { if(event.getScriptId()==ScriptID.BANKMAIN_BUILD || event.getScriptId()==ScriptID.BANKMAIN_FINISHBUILDING) restore(); }
    @Subscribe public void onWidgetClosed(WidgetClosed event) { if(event.getGroupId()==InterfaceID.BANKMAIN && event.isUnload()) restore(); }
    public void restore()
    {
        shifted.values().forEach(Shift::restore); shifted.clear(); targets.clear();
        for(Widget[] widgets:pool) for(Widget widget:widgets) widget.setHidden(true);
        if(line!=null) line.setHidden(true);
        if(viewport!=null && viewport==client.getWidget(InterfaceID.Bankmain.ITEMS) && appliedHeight!=0 && viewport.getScrollHeight()==appliedHeight)
        { viewport.setScrollHeight(baseHeight); viewport.setScrollY(Math.max(0,Math.min(viewport.getScrollY(),baseHeight-viewport.getHeight()))); }
        root=null; viewport=null; query=null; appliedHeight=0;
    }
    private static final class Shift
    {
        final Widget widget; final int y,mode,offset;
        Shift(Widget widget,int offset) { this.widget=widget; y=widget.getOriginalY(); mode=widget.getYPositionMode(); this.offset=offset; }
        boolean matches() { return widget.getOriginalY()==y+offset && widget.getYPositionMode()==0; }
        void apply() { widget.setOriginalY(y+offset); widget.setYPositionMode(0); widget.revalidate(); }
        void restore() { if(matches()) { widget.setOriginalY(y); widget.setYPositionMode(mode); widget.revalidate(); } }
    }
}
