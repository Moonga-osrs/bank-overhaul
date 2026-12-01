package com.betterbankorganising;

import com.google.gson.Gson;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;

/** Prepare both sources before a single destination transaction. */
final class CombinedRuneLiteImport
{
    final BankTabImport.Data data;
    final int bankTabs, inventoryTabs, kept, newFolders;
    private CombinedRuneLiteImport(BankTabImport.Data data,int bankTabs,int inventoryTabs,int kept,int newFolders)
    { this.data=data; this.bankTabs=bankTabs; this.inventoryTabs=inventoryTabs; this.kept=kept; this.newFolders=newFolders; }
    boolean changes() { return !data.tabs.isEmpty() || newFolders>0; }
    static CombinedRuneLiteImport read(BankLibraryStore store,ConfigManager config,Gson gson,ItemManager items,AutoLayoutStyle style)
    {
        RuneLiteTabImport.Result bank=store.prepareRuneLiteImport();
        int bankTabs=bank.data.tabs.size();
        BankLibrary reserved=new BankLibrary();
        reserved.folders.addAll(store.library.folders); reserved.tabs.addAll(store.library.tabs);
        // Incoming Bank Tags names must also be protected from the Inventory Setups name allocator.
        bank.data.tags.values().forEach(entry -> reserved.tabs.add(entry.tab));
        InventorySetupsImport reader=new InventorySetupsImport(gson,items,style);
        InventorySetupsImport.Result inventory=reader.plan(reader.read(config),config,reserved);
        int folders=(int)inventory.data.folders.keySet().stream().filter(name -> !store.library.folders.contains(name)).count();
        bank.data.tabs.addAll(inventory.data.tabs); bank.data.tags.putAll(inventory.data.tags); bank.data.folders.putAll(inventory.data.folders);
        return new CombinedRuneLiteImport(bank.data,bankTabs,inventory.data.tabs.size(),bank.existingTabs+inventory.skipped,folders);
    }
}
