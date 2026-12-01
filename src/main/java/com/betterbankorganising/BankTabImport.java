package com.betterbankorganising;

import java.util.*;

/** Validated tab content only; never a whole profile or a plugin configuration snapshot. */
final class BankTabImport
{
    static final class Entry
    {
        final BankTab tab = new BankTab();
        boolean icon, layout;
    }

    static final class Data
    {
        final Map<String, Entry> tags = new LinkedHashMap<>();
        final Set<String> tabs = new LinkedHashSet<>();
        final Map<String,BankFolder> folders = new LinkedHashMap<>();
        Entry tag(String name)
        {
            return tags.computeIfAbsent(name, key -> {
                Entry entry = new Entry(); entry.tab.name = key; return entry;
            });
        }
    }
}
