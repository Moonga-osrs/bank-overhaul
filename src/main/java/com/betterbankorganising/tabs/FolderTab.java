package com.betterbankorganising.tabs;

/** Presentation only: never inserted into TabManager or persisted as an item tag. */
public final class FolderTab extends TagTab
{
    public static final String TARGET_PREFIX = "Folder: ";
    public final String folder;
    public final boolean expanded;

    public FolderTab(String folder, int icon, boolean expanded)
    {
        super(icon, TARGET_PREFIX + folder);
        this.folder = folder;
        this.expanded = expanded;
    }
}
