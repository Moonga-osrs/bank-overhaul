package com.betterbankorganising;

public enum DivinePotionOrder
{
    SEPARATED_FIRST("Separated first"), MERGED("Merged"), SEPARATED_AFTER("Separated after");

    private final String label;
    DivinePotionOrder(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
