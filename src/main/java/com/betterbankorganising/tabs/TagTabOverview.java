package com.betterbankorganising.tabs;

import java.util.*;

/** Pure layout for All tabs, independent of collapsed strip folders. */
public final class TagTabOverview
{
    public static final class Section
    {
        public final String folder;
        public final List<TagTab> tabs;
        public Section(String folder, List<TagTab> tabs) { this.folder = folder; this.tabs = tabs; }
    }

    public static final class Cell
    {
        public final TagTab tab;
        public final String heading;
        public final int column, y;
        Cell(TagTab tab, String heading, int column, int y) { this.tab = tab; this.heading = heading; this.column = column; this.y = y; }
        public boolean separator() { return tab == null; }
        public String text() { return heading == null ? "------------------------------------------------------------" : "---------- " + heading + " ----------"; }
    }

    public final List<Cell> cells = new ArrayList<>();
    public int height;
    private int column, y;
    private final int columns, rowHeight, separatorHeight;

    private TagTabOverview(int columns, int rowHeight, int separatorHeight)
    { this.columns = columns; this.rowHeight = rowHeight; this.separatorHeight = separatorHeight; }

    private void flushRow() { if (column != 0) { column = 0; y += rowHeight; } }
    private void separator(String name) { flushRow(); cells.add(new Cell(null, name, 0, y)); y += separatorHeight; }
    private void tab(TagTab tab)
    {
        cells.add(new Cell(tab, null, column++, y));
        if (column == columns) { column = 0; y += rowHeight; }
    }

    public static TagTabOverview layout(List<Section> sections, boolean grouped, int columns, int rowHeight, int separatorHeight)
    {
        TagTabOverview result = new TagTabOverview(columns, rowHeight, separatorHeight);
        boolean previousFolder = false;
        for (Section section : sections)
        {
            if (grouped && section.folder != null)
            {
                // A following folder title replaces the preceding group's closing line.
                result.separator(section.folder);
                for (TagTab tab : section.tabs) result.tab(tab);
                result.flushRow();
                previousFolder = true;
            }
            else
            {
                if (grouped && previousFolder) { result.separator(null); previousFolder = false; }
                for (TagTab tab : section.tabs) result.tab(tab);
            }
        }
        if (grouped && previousFolder) result.separator(null);
        result.flushRow();
        result.height = result.y;
        return result;
    }
}
