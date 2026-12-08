package com.minitask.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.DailyPlanService.AssignmentResult;
import com.minitask.testing.TestData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Manual planning of arbitrary dates through the calendar. */
public class CalendarAssignmentTest {
    private static final String TODAY = "2025-06-10";
    private TestData data;

    @Before
    public void setUp() {
        data = new TestData(TODAY);
    }

    @Test
    public void assignsExistingTaskToArbitraryFutureDate() {
        Task task = data.tasks.createTask("Read paper", null, null, null, true);

        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(task.getId(), "2025-07-04"));

        List<Task> planned = data.plans.getTasksForDate("2025-07-04");
        assertEquals(1, planned.size());
        assertEquals(task.getId(), planned.get(0).getId());
    }

    @Test
    public void creatingTaskFromCalendarCreatesTaskAndAssignment() {
        Task created = data.plans.createTaskOnPlan("  Call bank  ", "2025-06-20");

        assertEquals("Call bank", created.getTitle());
        assertEquals(1, data.tasks.getAllTasks().size());
        assertEquals(1, data.planRepository.assignmentCount());
        assertTrue(data.plans.isTaskAssignedToDate(created.getId(), "2025-06-20"));
        assertNull(created.getDueDate());
    }

    @Test(expected = IllegalArgumentException.class)
    public void creatingTaskOnPastDateIsRejected() {
        data.plans.createTaskOnPlan("Too late", "2025-06-09");
    }

    @Test
    public void preventsDuplicateAssignmentToSameDate() {
        Task task = data.tasks.createTask("Once", null, null, null, false);
        data.plans.assignToDate(task.getId(), "2025-06-12");

        assertEquals(AssignmentResult.ALREADY_ASSIGNED, data.plans.assignToDate(task.getId(), "2025-06-12"));
        assertEquals(1, data.planRepository.assignmentCount());
        assertFalse(idsOf(data.plans.getAssignableTasks("2025-06-12")).contains(task.getId()));
    }

    @Test
    public void sameTaskCanBePlannedOnSeveralDatesWithoutCopies() {
        Task task = data.tasks.createTask("Practice", null, null, null, true);

        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(task.getId(), TODAY));
        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(task.getId(), "2025-06-11"));
        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(task.getId(), "2025-06-15"));

        assertEquals(1, data.tasks.getAllTasks().size());
        assertEquals(3, data.planRepository.assignmentCount());
        for (String date : new String[]{TODAY, "2025-06-11", "2025-06-15"}) {
            assertEquals(task.getId(), data.plans.getTasksForDate(date).get(0).getId());
        }
    }

    @Test
    public void removingAssignmentKeepsTask() {
        Task task = data.tasks.createTask("Keep me", null, null, "2025-06-30", true);
        data.plans.assignToDate(task.getId(), "2025-06-12");
        data.plans.assignToDate(task.getId(), "2025-06-13");

        assertTrue(data.plans.removeTaskFromDate(task.getId(), "2025-06-12"));

        assertEquals(task, data.tasks.getTaskById(task.getId()));
        assertTrue(data.plans.getTasksForDate("2025-06-12").isEmpty());
        assertTrue(data.plans.isTaskAssignedToDate(task.getId(), "2025-06-13"));
    }

    @Test
    public void assignmentDoesNotModifyDeadlineLongTermFlagOrHierarchy() {
        Task parent = data.tasks.createTask("Project", null, null, "2025-06-30", true);
        Task child = data.tasks.createSubtask(parent.getId(), "Step", null, "2025-06-25");

        data.plans.assignToDate(child.getId(), "2025-06-12");
        data.plans.assignToDate(parent.getId(), "2025-06-12");

        assertEquals(child, data.tasks.getTaskById(child.getId()));
        assertEquals(parent, data.tasks.getTaskById(parent.getId()));
        assertEquals("2025-06-25", data.tasks.getTaskById(child.getId()).getDueDate());
        assertEquals(Integer.valueOf(parent.getId()), data.tasks.getTaskById(child.getId()).getParentId());
        assertTrue(data.tasks.getTaskById(child.getId()).isLongTerm());
    }

    @Test
    public void deadlinesNeverCreateAssignments() {
        data.tasks.createTask("Due later", null, null, "2025-06-20", true);

        assertTrue(data.plans.getTasksForDate("2025-06-20").isEmpty());
        assertEquals(0, data.planRepository.assignmentCount());
    }

    @Test
    public void rejectsInappropriateAssignments() {
        Task done = data.tasks.createTask("Done", null, null, null, false);
        data.tasks.setTaskCompleted(done.getId(), true);
        Task expired = data.tasks.createTask("Expired", null, null, "2025-06-01", false);
        Task dueSoon = data.tasks.createTask("Due soon", null, null, "2025-06-12", false);

        assertEquals(AssignmentResult.DATE_IN_PAST, data.plans.assignToDate(dueSoon.getId(), "2025-06-09"));
        assertEquals(AssignmentResult.TASK_NOT_OPEN, data.plans.assignToDate(done.getId(), "2025-06-11"));
        assertEquals(AssignmentResult.TASK_NOT_OPEN, data.plans.assignToDate(expired.getId(), "2025-06-11"));
        assertEquals(AssignmentResult.AFTER_DEADLINE, data.plans.assignToDate(dueSoon.getId(), "2025-06-13"));
        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(dueSoon.getId(), "2025-06-12"));
        assertEquals(AssignmentResult.TASK_NOT_FOUND, data.plans.assignToDate(999, "2025-06-12"));
        assertEquals(1, data.planRepository.assignmentCount());
    }

    @Test
    public void pickerOffersOnlyOpenUnplannedTasksIncludingSubtasks() {
        Task parent = data.tasks.createTask("Parent", null, null, null, true);
        Task child = data.tasks.createSubtask(parent.getId(), "Child", null, null);
        Task done = data.tasks.createTask("Done", null, null, null, false);
        data.tasks.setTaskCompleted(done.getId(), true);
        data.plans.assignToDate(parent.getId(), "2025-06-12");

        List<Integer> offered = idsOf(data.plans.getAssignableTasks("2025-06-12"));

        assertEquals(1, offered.size());
        assertEquals(Integer.valueOf(child.getId()), offered.get(0));
        assertTrue(data.plans.getAssignableTasks("2025-06-01").isEmpty());
    }

    @Test
    public void incompleteAssignmentExpiresAfterItsDateWithoutExpiringTask() {
        Task task = data.tasks.createTask("Laundry", null, null, null, true);
        data.plans.assignToDate(task.getId(), TODAY);
        assertEquals(TaskState.OPEN, data.plans.getAssignmentState(task, TODAY));

        data.setToday("2025-06-11");

        assertEquals(TaskState.EXPIRED, data.plans.getAssignmentState(task, TODAY));
        assertEquals(TaskState.OPEN, data.tasks.getTaskState(task));
        // History remains visible and the task can be planned again.
        assertEquals(1, data.plans.getTasksForDate(TODAY).size());
        assertFalse(data.plans.isPlanEditable(TODAY));
        assertEquals(AssignmentResult.ASSIGNED, data.plans.assignToDate(task.getId(), "2025-06-11"));
    }

    @Test
    public void completedAssignmentKeepsCompletedState() {
        Task task = data.tasks.createTask("Ship", null, null, null, false);
        data.plans.assignToDate(task.getId(), TODAY);
        data.tasks.setTaskCompleted(task.getId(), true);
        data.setToday("2025-06-12");

        Task stored = data.tasks.getTaskById(task.getId());
        assertEquals(TaskState.COMPLETED, data.plans.getAssignmentState(stored, TODAY));
    }

    private static List<Integer> idsOf(List<Task> tasks) {
        List<Integer> ids = new ArrayList<>();
        for (Task t : tasks) ids.add(t.getId());
        return ids;
    }
}
