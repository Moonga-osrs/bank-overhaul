package com.betterbankorganising;

public enum AutoLayoutStyle
{
    ZIGZAG("Zigzag"), PRESETS("Presets");
    private final String label;
    AutoLayoutStyle(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
