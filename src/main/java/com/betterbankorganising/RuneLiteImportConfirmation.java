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
            "Import active bank tag tabs from your current RuneLite profile?\nExisting tabs will stay unchanged.",
            "Are you sure?", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE,
            null, new String[]{"Yes", "No"}, "No") == JOptionPane.YES_OPTION;
    }
}
