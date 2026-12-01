package com.minitask.ui.screens;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class CalendarMonthGridTest {
    @Test
    public void leapFebruaryIncludesLeapDayAndMarchBoundary() {
        List<String> dates = CalendarMonthGrid.datesFor(2024, 1, 1);
        assertEquals(42, dates.size());
        assertTrue(dates.contains("2024-02-29"));
        int leapDay = dates.indexOf("2024-02-29");
        assertEquals("2024-03-01", dates.get(leapDay + 1));
    }

    @Test
    public void januaryGridStartsInPriorYearWithConfiguredWeekStart() {
        List<String> mondayFirst = CalendarMonthGrid.datesFor(2025, 0, 2);
        assertEquals("2024-12-30", mondayFirst.get(0));
        assertTrue(mondayFirst.contains("2025-01-31"));
        assertTrue(mondayFirst.contains("2025-02-01"));
    }

    @Test
    public void sundayFirstGridUsesSundayColumn() {
        List<String> dates = CalendarMonthGrid.datesFor(2025, 5, 1);
        assertEquals("2025-06-01", dates.get(0));
    }
}
