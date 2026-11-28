package com.betterbankorganising.tabs;

import com.betterbankorganising.BetterBankOrganisingPlugin;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import static org.mockito.Mockito.*;

public class EventRegistrationTest
{
    @Test public void realRuneLiteEventBusAcceptsPluginAndBankSubscribers()
    {
        EventBus events = new EventBus();
        Object[] subscribers = {new BetterBankOrganisingPlugin(), mock(TabInterface.class), mock(LayoutManager.class), mock(PotionStorage.class), mock(PotionBankView.class),
            new BankScroll(mock(net.runelite.api.Client.class), mock(com.betterbankorganising.BankTagsConfig.class), mock(BetterBankOrganisingPlugin.class), mock(net.runelite.client.input.MouseManager.class)),
            new com.betterbankorganising.SetupToolbar(mock(net.runelite.api.Client.class), mock(BetterBankOrganisingPlugin.class), mock(net.runelite.client.config.ConfigManager.class), mock(com.betterbankorganising.BankTagsConfig.class)),
            new com.betterbankorganising.PotionSourceControl(mock(net.runelite.api.Client.class), mock(com.betterbankorganising.BankTagsConfig.class),
                mock(net.runelite.client.config.ConfigManager.class), mock(net.runelite.client.plugins.bank.BankSearch.class))};
        for (Object subscriber : subscribers) events.register(subscriber);
        for (Object subscriber : subscribers) events.unregister(subscriber);
    }
}
