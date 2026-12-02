package com.betterbankorganising;

public enum ScreenshotButtonPosition
{
    IN_BANK("In bank"), UNDER_TABS("Under tabs"), TOP_BAR("Next to Undo/Redo"), OFF("Off");

    private final String label;
    ScreenshotButtonPosition(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
