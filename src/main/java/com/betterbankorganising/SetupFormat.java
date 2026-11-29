package com.betterbankorganising;

public enum SetupFormat
{
    ROWS("Rows"), EQUIPMENT("Gear layout"), AUTO("Auto layout");

    public final String label;
    SetupFormat(String label) { this.label = label; }
}
