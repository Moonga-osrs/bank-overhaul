package com.betterbankorganising;

import java.util.*;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.*;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.util.Text;

/** Additional menu tree on the native worn-items button; the original operation is untouched. */
@Singleton
public class WornTabMenus
{
    private final Client client;
    private final ConfigManager config;
    private final BetterBankOrganisingPlugin plugin;
    private final BankLibraryStore store;
    private int token=7_000_000;
    @Inject public WornTabMenus(Client client,ConfigManager config,BetterBankOrganisingPlugin plugin,BankLibraryStore store)
    { this.client=client; this.config=config; this.plugin=plugin; this.store=store; }
    private long profile() { var value=config.getProfile(); return value==null?Long.MIN_VALUE:value.getId(); }
    private boolean ready(Widget root,Widget button,long revision,long profile,String account)
    {
        return root!=null && root==client.getWidget(InterfaceID.Bankmain.UNIVERSE) && !root.isHidden()
            && button!=null && button==client.getWidget(InterfaceID.Bankmain.WORNITEMS_BUTTON) && !button.isHidden()
            && revision==plugin.bankLibraryRevision() && profile==profile() && Objects.equals(account,config.getRSProfileKey())
            && client.getGameState()==GameState.LOGGED_IN && client.getVarbitValue(VarbitID.BANK_CURRENTTAB)!=15;
    }
    @Subscribe public void onMenuEntryAdded(MenuEntryAdded event)
    {
        MenuEntry nativeEntry=event.getMenuEntry(); Widget button=client.getWidget(InterfaceID.Bankmain.WORNITEMS_BUTTON);
        Widget root=client.getWidget(InterfaceID.Bankmain.UNIVERSE); long revision=plugin.bankLibraryRevision(), profile=profile(); String account=config.getRSProfileKey();
        if(nativeEntry==null || !"Show worn items".equals(nativeEntry.getOption()) || nativeEntry.getWidget()!=button
            || (nativeEntry.getType()!=MenuAction.CC_OP && nativeEntry.getType()!=MenuAction.CC_OP_LOW_PRIORITY)
            || !ready(root,button,revision,profile,account)) return;
        List<String> names=store.names(); if(names.isEmpty() && store.library.folders.isEmpty()) return;
        Menu menu=client.getMenu().createMenuEntry(0).setOption("Bank Overhaul").setTarget("").setType(MenuAction.RUNELITE).createSubMenu();
        Map<String,List<String>> groups=new LinkedHashMap<>();
        for(String key:store.library.rootOrder) if(key.startsWith("folder:") && store.library.folders.contains(key.substring(7))) groups.put(key.substring(7),new ArrayList<>());
        for(String folder:store.library.folders) groups.putIfAbsent(folder,new ArrayList<>());
        for(String name:names)
        {
            String folder=config.getConfiguration(BankLibraryStore.ENGINE,"folder_"+name);
            groups.computeIfAbsent(folder==null?"":folder,k->new ArrayList<>()).add(name);
        }
        folders(menu,new ArrayList<>(groups.entrySet()),root,button,revision,profile,account);
    }
    private void folders(Menu menu,List<Map.Entry<String,List<String>>> groups,Widget root,Widget button,long revision,long profile,String account)
    {
        if(groups.size()>25)
        {
            for(int start=0;start<groups.size();start+=25)
            {
                Menu page=menu.createMenuEntry(0).setOption("Folders "+(start+1)+"-"+Math.min(start+25,groups.size())).setType(MenuAction.RUNELITE).createSubMenu();
                folders(page,groups.subList(start,Math.min(start+25,groups.size())),root,button,revision,profile,account);
            }
            return;
        }
        for(Map.Entry<String,List<String>> group:groups)
        {
            Menu tabs=menu.createMenuEntry(0).setOption(group.getKey().isEmpty()?"No folder":Text.removeTags(group.getKey())).setTarget("").setType(MenuAction.RUNELITE).createSubMenu();
            fill(tabs,group.getValue(),root,button,revision,profile,account);
        }
    }
    private void fill(Menu menu,List<String> names,Widget root,Widget button,long revision,long profile,String account)
    {
        if(names.isEmpty()) { menu.createMenuEntry(0).setOption("Folder is empty").setType(MenuAction.RUNELITE); return; }
        if(names.size()>25)
        {
            for(int start=0;start<names.size();start+=25)
            {
                Menu page=menu.createMenuEntry(0).setOption("Tabs "+(start+1)+"-"+Math.min(start+25,names.size())).setType(MenuAction.RUNELITE).createSubMenu();
                fill(page,names.subList(start,Math.min(start+25,names.size())),root,button,revision,profile,account);
            }
            return;
        }
        for(String name:names)
        {
            int identifier=token++; String target="<col=ff981f>"+Text.removeTags(name)+"</col>";
            MenuEntry entry=menu.createMenuEntry(0).setOption("Open").setTarget(target).setType(MenuAction.RUNELITE).setIdentifier(identifier);
            entry.onClick(clicked -> {
                if(clicked!=entry || entry.getType()!=MenuAction.RUNELITE || entry.getIdentifier()!=identifier
                    || !"Open".equals(entry.getOption()) || !target.equals(entry.getTarget())
                    || !ready(root,button,revision,profile,account) || !store.names().contains(name)) return;
                plugin.openBankTag(name);
            });
        }
    }
}
