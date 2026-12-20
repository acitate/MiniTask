package com.minitask.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.minitask.models.Task;
import com.minitask.services.TaskGroupingService.Kind;
import com.minitask.services.TaskGroupingService.TaskGroup;
import com.minitask.testing.TestData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Covers how the "All" screen groups tasks by collection, plan date, and state. */
public class TaskGroupingServiceTest {
    private TestData data;
    private TaskGroupingService grouping;

    @Before
    public void setUp() {
        data = new TestData("2025-03-10");
        grouping = new TaskGroupingService(data.tasks, data.plans);
    }

    @Test
    public void noTasksProducesNoGroups() {
        assertTrue(grouping.groupAllTasks().isEmpty());
    }

    @Test
    public void groupsLongTermThenDatesLatestFirstThenUnplanned() {
        data.tasks.createTask("Thesis", null, null, null, true);
        data.plans.createTaskForDate("Past", "2025-03-08", null, null);
        data.plans.createTaskForDate("Future", "2025-03-12", null, null);
        data.plans.createTaskForDate("Today", "2025-03-10", null, null);
        data.tasks.createTask("Loose", null, null, null, false);

        List<TaskGroup> groups = grouping.groupAllTasks();

        assertEquals(Arrays.asList("LONG_TERM", "date:2025-03-12", "date:2025-03-10",
                "date:2025-03-08", "UNPLANNED"), keysOf(groups));
        assertEquals(Kind.LONG_TERM, groups.get(0).getKind());
        assertNull(groups.get(0).getDate());
        assertEquals("2025-03-12", groups.get(1).getDate());
        assertEquals(Kind.UNPLANNED, groups.get(4).getKind());
    }

    @Test
    public void splitsEachDateByAssignmentState() {
        Task open = data.plans.createTaskForDate("Open", "2025-03-10", null, null);
        Task done = data.plans.createTaskForDate("Done", "2025-03-10", null, null);
        Task late = data.plans.createTaskForDate("Late", "2025-03-10", null, "2025-03-10");
        data.tasks.setTaskCompleted(done.getId(), true);
        data.setToday("2025-03-11");
        Task tomorrow = data.plans.createTaskForDate("Next", "2025-03-12", null, null);

        List<TaskGroup> groups = grouping.groupAllTasks();

        assertEquals(Arrays.asList("date:2025-03-12", "date:2025-03-10"), keysOf(groups));
        assertEquals(ids(tomorrow.getId()), idsOf(groups.get(0).getOpen()));
        TaskGroup past = groups.get(1);
        assertTrue(past.getOpen().isEmpty());
        assertEquals(ids(done.getId()), idsOf(past.getCompleted()));
        // An unfinished assignment on a past date is expired, whatever its deadline.
        assertEquals(ids(open.getId(), late.getId()), idsOf(past.getExpired()));
    }

    @Test
    public void taskPlannedOnSeveralDatesAppearsUnderEachWithThatAssignmentsState() {
        Task task = data.plans.createTaskForDate("Repeat", "2025-03-10", null, null);
        data.plans.addExistingTask(task.getId(), "2025-03-11");
        data.setToday("2025-03-11");

        List<TaskGroup> groups = grouping.groupAllTasks();

        assertEquals(Arrays.asList("date:2025-03-11", "date:2025-03-10"), keysOf(groups));
        assertEquals(ids(task.getId()), idsOf(groups.get(0).getOpen()));
        assertEquals(ids(task.getId()), idsOf(groups.get(1).getExpired()));
    }

    @Test
    public void keepsPlanOrderWithinADate() {
        Task first = data.plans.createTaskForDate("First", "2025-03-10", null, null);
        Task second = data.plans.createTaskForDate("Second", "2025-03-10", null, null);
        data.plans.reorderTasksInDate("2025-03-10", ids(second.getId(), first.getId()));

        assertEquals(ids(second.getId(), first.getId()),
                idsOf(grouping.groupAllTasks().get(0).getOpen()));
    }

    @Test
    public void longTermTasksStayInTheirOwnGroupEvenWhenPlanned() {
        Task longTerm = data.tasks.createTask("Thesis", null, null, null, true);
        data.plans.addExistingTask(longTerm.getId(), "2025-03-10");
        Task done = data.tasks.createTask("Done", null, null, null, true);
        data.tasks.setTaskCompleted(done.getId(), true);

        List<TaskGroup> groups = grouping.groupAllTasks();

        assertEquals(Arrays.asList("LONG_TERM"), keysOf(groups));
        assertEquals(ids(longTerm.getId()), idsOf(groups.get(0).getOpen()));
        assertEquals(ids(done.getId()), idsOf(groups.get(0).getCompleted()));
    }

    @Test
    public void dailyTaskRemovedFromEveryPlanIsUnplanned() {
        Task task = data.plans.createTaskForDate("Dropped", "2025-03-10", null, "2025-03-09");
        data.plans.removeTaskFromDate(task.getId(), "2025-03-10");

        List<TaskGroup> groups = grouping.groupAllTasks();

        assertEquals(Arrays.asList("UNPLANNED"), keysOf(groups));
        assertEquals(ids(task.getId()), idsOf(groups.get(0).getExpired()));
    }

    private static List<String> keysOf(List<TaskGroup> groups) {
        List<String> keys = new ArrayList<>();
        for (TaskGroup group : groups) keys.add(group.getKey());
        return keys;
    }

    private static List<Integer> idsOf(List<Task> tasks) {
        List<Integer> ids = new ArrayList<>();
        for (Task task : tasks) ids.add(task.getId());
        return ids;
    }

    private static List<Integer> ids(Integer... ids) {
        return Arrays.asList(ids);
    }
}
