package com.betterbankorganising.tabs;

final class PotionWithdrawalPolicy
{
    enum Source { NONE, BANK, POTION_STORAGE }

    static Source choose(boolean storageEnabled, int bank, int storage)
    {
        if (storageEnabled && storage > 0) return Source.POTION_STORAGE;
        if (bank > 0) return Source.BANK;
        return Source.NONE;
    }
}
