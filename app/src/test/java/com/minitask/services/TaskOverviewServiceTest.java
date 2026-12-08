package com.minitask.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.minitask.models.Task;
import com.minitask.testing.TestData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Covers the data shown by the widget's Today and Long-term sections. */
public class TaskOverviewServiceTest {
    private TestData data;

    @Before
    public void setUp() {
        data = new TestData("2025-03-10");
    }

    @Test
    public void todayShowsOnlyTodaysAssignmentsWithOpenBeforeCompleted() {
        Task done = data.plans.createTaskForDate("Done", "2025-03-10", null, null);
        Task open = data.plans.createTaskForDate("Open", "2025-03-10", null, null);
        data.plans.createTaskForDate("Tomorrow", "2025-03-11", null, null);
        Task longTerm = data.tasks.createTask("Unplanned", null, null, null, true);
        data.tasks.setTaskCompleted(done.getId(), true);

        List<Task> today = data.overview.getTodayPlan();

        assertEquals(ids(open.getId(), done.getId()), idsOf(today));
        assertEquals(1, data.overview.countOpen(today));
        assertTrue(!idsOf(today).contains(longTerm.getId()));
    }

    @Test
    public void todayOmitsTasksWhoseDeadlinePassed() {
        Task expired = data.plans.createTaskForDate("Late", "2025-03-10", null, "2025-03-09");
        data.plans.createTaskForDate("Fine", "2025-03-10", null, null);

        assertTrue(!idsOf(data.overview.getTodayPlan()).contains(expired.getId()));
        assertEquals(1, data.overview.getOpenTasksForDate("2025-03-10").size());
    }

    @Test
    public void longTermListsOpenTasksWithSubtasksInHierarchyOrder() {
        Task parent = data.tasks.createTask("Thesis", null, null, null, true);
        Task other = data.tasks.createTask("Garden", null, null, null, true);
        Task child = data.tasks.createSubtask(parent.getId(), "Chapter 1", null, null);
        Task grandchild = data.tasks.createSubtask(child.getId(), "Outline", null, null);
        Task completed = data.tasks.createTask("Old", null, null, null, true);
        Task expired = data.tasks.createTask("Missed", null, null, "2025-01-01", true);
        data.tasks.createTask("Daily only", null, null, null, false);
        data.tasks.setTaskCompleted(completed.getId(), true);

        List<TaskOverviewService.Entry> entries = data.overview.getOpenLongTermTasks();

        List<Integer> order = new ArrayList<>();
        List<Integer> depths = new ArrayList<>();
        for (TaskOverviewService.Entry e : entries) {
            order.add(e.task.getId());
            depths.add(e.depth);
        }
        assertEquals(ids(parent.getId(), child.getId(), grandchild.getId(), other.getId()), order);
        assertEquals(ids(0, 1, 2, 0), depths);
        assertTrue(!order.contains(expired.getId()));
    }

    @Test
    public void openSubtaskOfCompletedParentStaysVisibleAtTopLevel() {
        Task parent = data.tasks.createTask("Parent", null, null, null, true);
        Task child = data.tasks.createSubtask(parent.getId(), "Child", null, null);
        data.tasks.setTaskCompleted(parent.getId(), true);

        List<TaskOverviewService.Entry> entries = data.overview.getOpenLongTermTasks();

        assertEquals(1, entries.size());
        assertEquals(child.getId(), entries.get(0).task.getId());
        assertEquals(0, entries.get(0).depth);
    }

    @Test
    public void emptySectionsProduceEmptyListsAndZeroCounts() {
        assertTrue(data.overview.getTodayPlan().isEmpty());
        assertTrue(data.overview.getOpenLongTermTasks().isEmpty());
        assertEquals(0, data.overview.countOpen(data.overview.getTodayPlan()));
    }

    @Test
    public void dateChangeMovesTodayToTheNewDatesPlan() {
        Task monday = data.plans.createTaskForDate("Monday", "2025-03-10", null, null);
        Task tuesday = data.plans.createTaskForDate("Tuesday", "2025-03-11", null, null);
        assertEquals(ids(monday.getId()), idsOf(data.overview.getTodayPlan()));

        data.setToday("2025-03-11");

        assertEquals(ids(tuesday.getId()), idsOf(data.overview.getTodayPlan()));
    }

    private static List<Integer> ids(int... values) {
        List<Integer> list = new ArrayList<>();
        for (int v : values) list.add(v);
        return list;
    }

    private static List<Integer> idsOf(List<Task> tasks) {
        List<Integer> list = new ArrayList<>();
        for (Task t : tasks) list.add(t.getId());
        return list;
    }
}
