package com.betterbankorganising;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Item membership and layout are separate: repeated items may occupy multiple slots. */
public final class BankTab
{
    public String name;
    public String folder = "";
    public int iconItemId;
    public List<Integer> itemIds = new ArrayList<>();
    public Map<Integer, Integer> layout = new LinkedHashMap<>(); // slot -> item ID
    public String originalExport;
    public String origin; // Import identity, independent of a user-renamed tab.

    @Override
    public String toString() { return name; }
}
