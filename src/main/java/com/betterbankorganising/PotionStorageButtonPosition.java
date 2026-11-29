package com.betterbankorganising;

public enum PotionStorageButtonPosition
{
    SHOW("Show"), HIDE("Hide");

    private final String label;
    PotionStorageButtonPosition(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
