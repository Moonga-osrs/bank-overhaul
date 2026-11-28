package com.betterbankorganising.tabs;

import org.junit.Test;
import static org.junit.Assert.*;

public class PotionInsertionLayoutTest
{
    @Test public void potionTakesExactTargetCellAndPushesTargetRightFromEitherDirection()
    {
        Layout forward = new Layout("pvm", new int[]{1004, 385, 11840});
        forward.insertBefore(0, 2);
        assertArrayEquals(new int[]{-1, 385, 1004, 11840}, forward.getLayout());
        Layout backward = new Layout("pvm", new int[]{385, 11840, 560, 1004});
        backward.insertBefore(3, 1);
        assertArrayEquals(new int[]{385, 1004, 11840, 560}, backward.getLayout());
    }

    @Test public void manualLayoutHolesArePreservedAndOnlyTheOccupiedRunShifts()
    {
        Layout layout = new Layout("pvm", new int[]{1004, -1, 385, 11840, -1, 560});
        layout.insertBefore(0, 2);
        assertArrayEquals(new int[]{-1, -1, 1004, 385, 11840, 560}, layout.getLayout());
        assertEquals(1, layout.count(1004)); assertEquals(1, layout.count(11840));
    }
}
