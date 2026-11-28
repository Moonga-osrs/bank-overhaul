package com.betterbankorganising;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class BetterBankOrganisingLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(BetterBankOrganisingPlugin.class);
        RuneLite.main(args);
    }
}
