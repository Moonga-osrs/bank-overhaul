package com.betterbankorganising.tabs;

import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.*;

public class TagTabOverviewTest
{
    private TagTabOverview.Section section(String folder, String... tags)
    {
        List<TagTab> tabs = new ArrayList<>();
        for (String tag : tags) tabs.add(new TagTab(385, tag));
        return new TagTabOverview.Section(folder, tabs);
    }
    private TagTabOverview plan(boolean grouped, TagTabOverview.Section... sections)
    { return TagTabOverview.layout(Arrays.asList(sections), grouped, 8, 36, 20); }

    @Test public void flatOverviewShowsOnlyAllTagsAndFlowsAcrossFolderBoundaries()
    {
        TagTabOverview result = plan(false, section(null, "food"), section("Raids", "cox", "tob"), section("Empty"), section(null, "runes"));
        assertEquals(Arrays.asList("food", "cox", "tob", "runes"), result.cells.stream().map(cell -> cell.tab.getTag()).collect(Collectors.toList()));
        assertEquals(36, result.height);
        assertEquals(3, result.cells.get(3).column);
    }

    @Test public void consecutiveFolderHeadingReplacesClosingLine()
    {
        TagTabOverview result = plan(true, section("Raids", "cox"), section("Bosses", "zulrah"));
        List<String> separators = result.cells.stream().filter(TagTabOverview.Cell::separator).map(cell -> cell.heading).collect(Collectors.toList());
        assertEquals(Arrays.asList("Raids", "Bosses", null), separators);
        assertEquals(132, result.height);
    }

    @Test public void folderFollowedByUnfiledTabGetsOneClosingLine()
    {
        TagTabOverview result = plan(true, section("Raids", "cox"), section(null, "food"), section("Skills", "runes"));
        assertEquals(Arrays.asList("Raids", null, "Skills", null), result.cells.stream().filter(TagTabOverview.Cell::separator).map(cell -> cell.heading).collect(Collectors.toList()));
        assertEquals(76, result.cells.stream().filter(cell -> cell.tab != null && cell.tab.getTag().equals("food")).findFirst().get().y);
    }

    @Test public void rowWrapAndEmptyFolderDoNotLoseOrOverlapTags()
    {
        TagTabOverview result = plan(true, section("Empty"), section("Raids", "a","b","c","d","e","f","g","h","i"));
        assertEquals(9, result.cells.stream().filter(cell -> !cell.separator()).count());
        assertEquals(76, result.cells.stream().filter(cell -> cell.tab != null && cell.tab.getTag().equals("i")).findFirst().get().y);
        assertEquals(132, result.height);
    }

    @Test public void emptyFlatOverviewHasNoFolderIconsOrSeparators()
    {
        TagTabOverview result = plan(false, section("Empty"));
        assertTrue(result.cells.isEmpty()); assertEquals(0, result.height);
    }
}
