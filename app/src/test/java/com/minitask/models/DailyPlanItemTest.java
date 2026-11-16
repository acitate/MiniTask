package com.minitask.models;

import static org.junit.Assert.*;

import org.junit.Test;

public class DailyPlanItemTest {

    @Test
    public void testDailyPlanItemCreation() {
        DailyPlanItem item = new DailyPlanItem(
                1,
                10,
                "2024-12-31",
                0
        );

        assertEquals(1, item.getId());
        assertEquals(10, item.getTaskId());
        assertEquals("2024-12-31", item.getPlanDate());
        assertEquals(0, item.getPosition());
    }

    @Test
    public void testDailyPlanItemEquality() {
        DailyPlanItem item1 = new DailyPlanItem(1, 10, "2024-12-31", 0);
        DailyPlanItem item2 = new DailyPlanItem(1, 10, "2024-12-31", 0);

        assertEquals(item1, item2);
        assertEquals(item1.hashCode(), item2.hashCode());
    }

    @Test
    public void testDailyPlanItemInequality() {
        DailyPlanItem item1 = new DailyPlanItem(1, 10, "2024-12-31", 0);
        DailyPlanItem item2 = new DailyPlanItem(2, 10, "2024-12-31", 0);

        assertNotEquals(item1, item2);
    }

    @Test
    public void testDailyPlanItemPositionOrdering() {
        DailyPlanItem item1 = new DailyPlanItem(1, 10, "2024-12-31", 0);
        DailyPlanItem item2 = new DailyPlanItem(2, 20, "2024-12-31", 1);

        // Items can have same date but different positions
        assertEquals(item1.getPlanDate(), item2.getPlanDate());
        assertNotEquals(item1.getPosition(), item2.getPosition());
        assertNotEquals(item1.getTaskId(), item2.getTaskId());
    }
}
