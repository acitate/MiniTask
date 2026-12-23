package com.minitask.ui.statistics;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;

public class HeatmapLayoutTest {

    @Test
    public void placesDaysByWeekdayStartingOnTheFirstDayOfWeek() {
        // 2025-03-12 is a Wednesday.
        HeatmapLayout layout = new HeatmapLayout("2025-03-12", 7, Calendar.SUNDAY, 53);

        assertEquals(2, layout.columnCount());
        assertEquals(3, layout.rowOf(0));
        assertEquals(0, layout.columnOf(0));
        assertEquals(0, layout.rowOf(4)); // Sunday 2025-03-16
        assertEquals(1, layout.columnOf(4));
        assertEquals(0, layout.firstVisibleDay());
    }

    @Test
    public void mondayFirstWeeksShiftRows() {
        HeatmapLayout layout = new HeatmapLayout("2025-03-12", 7, Calendar.MONDAY, 53);

        assertEquals(2, layout.rowOf(0));
        assertEquals(6, layout.rowOf(4));
        assertEquals(0, layout.columnOf(4));
        assertEquals(1, layout.columnOf(5));
    }

    @Test
    public void keepsOnlyTheMostRecentWeeks() {
        // 2024-01-01 is a Monday: one leading cell, 58 weeks in total.
        HeatmapLayout layout = new HeatmapLayout("2024-01-01", 400, Calendar.SUNDAY, 53);

        assertEquals(53, layout.columnCount());
        assertEquals(34, layout.firstVisibleDay());
        assertEquals(-1, layout.columnOf(33));
        assertEquals(0, layout.columnOf(34));
        assertEquals(0, layout.rowOf(34));
        assertEquals(52, layout.columnOf(399));
    }

    @Test
    public void emptyRangeHasNoColumns() {
        HeatmapLayout layout = new HeatmapLayout("2025-03-12", 0, Calendar.SUNDAY, 53);

        assertEquals(0, layout.columnCount());
        assertEquals(0, layout.firstVisibleDay());
    }
}
