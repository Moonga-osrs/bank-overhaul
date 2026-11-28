package com.betterbankorganising.tabs;

import org.junit.Test;
import static org.junit.Assert.*;

public class PotionWithdrawalPolicyTest
{
    @Test public void bothPreferencesAndFallbackModesRespectAvailabilityWithoutCombiningStocks()
    {
        for (boolean enabled : new boolean[]{false, true})
            for (int bank : new int[]{0, 42}) for (int storage : new int[]{0, 5})
            {
                PotionWithdrawalPolicy.Source chosen = PotionWithdrawalPolicy.choose(enabled, bank, storage);
                if (enabled && storage > 0) assertEquals(PotionWithdrawalPolicy.Source.POTION_STORAGE, chosen);
                else if (bank > 0) assertEquals(PotionWithdrawalPolicy.Source.BANK, chosen);
                else assertEquals(PotionWithdrawalPolicy.Source.NONE, chosen);
            }
    }
}
