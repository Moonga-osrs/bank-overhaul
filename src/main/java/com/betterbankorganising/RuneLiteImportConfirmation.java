package com.betterbankorganising;

import javax.inject.Singleton;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import net.runelite.api.Client;

@Singleton
public class RuneLiteImportConfirmation
{
    private final Client client;
    @Inject public RuneLiteImportConfirmation(Client client) { this.client = client; }
    public boolean confirm()
    {
        return JOptionPane.showOptionDialog(client.getCanvas(),
            "Import bank tag tabs and Inventory Setups from your current RuneLite profile?\nInventory Setups folders will be created when needed.\nExisting tabs will stay unchanged.",
            "Are you sure?", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE,
            null, new String[]{"Yes", "No"}, "No") == JOptionPane.YES_OPTION;
    }
    public boolean confirmInventorySetups()
    {
        return JOptionPane.showOptionDialog(client.getCanvas(),
            "Copy Inventory Setups into Bank Overhaul tabs and folders?\nExisting tabs and Inventory Setups data stay unchanged.\nConflicting names receive a unique suffix.",
            "Are you sure?",JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE,
            null,new String[]{"Yes","No"},"No")==JOptionPane.YES_OPTION;
    }
}
