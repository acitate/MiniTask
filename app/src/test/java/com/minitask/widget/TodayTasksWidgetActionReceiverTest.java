package com.minitask.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.minitask.models.Task;
import com.minitask.testing.TestData;

import org.junit.Test;

/** Widget checkbox actions must change the one shared task record. */
public class TodayTasksWidgetActionReceiverTest {

    @Test
    public void completingFromWidgetUpdatesUnderlyingTaskEverywhere() {
        TestData data = new TestData("2025-03-10");
        Task task = data.plans.createTaskForDate("Write report", "2025-03-10", null, null);
        data.plans.addExistingTask(task.getId(), "2025-03-12");

        assertTrue(TodayTasksWidgetActionReceiver.applyCompletion(data.tasks, task.getId(), true));

        assertTrue(data.tasks.getTaskById(task.getId()).isCompleted());
        assertTrue(data.plans.getTasksForDate("2025-03-12").get(0).isCompleted());
        assertEquals(0, data.overview.countOpen(data.overview.getTodayPlan()));
        assertEquals(1, data.tasks.getAllTasks().size());
    }

    @Test
    public void repeatedCompletionBroadcastDoesNotToggleBack() {
        TestData data = new TestData("2025-03-10");
        Task task = data.tasks.createTask("Long", null, null, null, true);

        assertTrue(TodayTasksWidgetActionReceiver.applyCompletion(data.tasks, task.getId(), true));
        assertFalse(TodayTasksWidgetActionReceiver.applyCompletion(data.tasks, task.getId(), true));
        assertTrue(data.tasks.getTaskById(task.getId()).isCompleted());
        assertTrue(data.overview.getOpenLongTermTasks().isEmpty());
    }

    @Test
    public void unknownTaskIsIgnored() {
        TestData data = new TestData("2025-03-10");
        assertFalse(TodayTasksWidgetActionReceiver.applyCompletion(data.tasks, 99, true));
    }
}
