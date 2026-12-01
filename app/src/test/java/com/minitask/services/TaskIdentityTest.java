package com.minitask.services;

import static org.junit.Assert.*;

import com.minitask.models.Task;
import com.minitask.models.DailyPlanItem;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.TaskRepository;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/**
 * Integration tests to verify task identity preservation across views.
 */
public class TaskIdentityTest {

    private MockDatabase mockDatabase;
    private TaskService taskService;
    private DailyPlanService dailyPlanService;

    @Before
    public void setUp() {
        mockDatabase = new MockDatabase();
        taskService = new TaskService(mockDatabase.taskRepository);
        dailyPlanService = new DailyPlanService(mockDatabase.dailyPlanRepository, taskService);
    }

    @Test
    public void testTaskIdentityPreservation() {
        // Create a long-term task
        Task longTermTask = taskService.createTask("Long-term Task", null, null, null, true);
        int taskId = longTermTask.getId();
        
        // Assign it to Today
        String today = dailyPlanService.getTodayDate();
        dailyPlanService.addExistingTask(taskId, today);
        
        // Verify it appears in today's view with same ID
        List<Task> todayTasks = dailyPlanService.getTodayTasks();
        assertEquals(1, todayTasks.size());
        assertEquals(taskId, todayTasks.get(0).getId());
        assertEquals(longTermTask, todayTasks.get(0));
        
        // Complete it in Today
        Task completedTask = taskService.setTaskCompleted(taskId, true);
        assertTrue(completedTask.isCompleted());
        
        // Verify completion is reflected in all views
        Task fromService = taskService.getTaskById(taskId);
        assertTrue(fromService.isCompleted());
        
        // Remove from today
        dailyPlanService.removeTaskFromDate(taskId, today);
        
        // Task should still exist with same ID and completion status
        Task stillExists = taskService.getTaskById(taskId);
        assertNotNull(stillExists);
        assertEquals(taskId, stillExists.getId());
        assertTrue(stillExists.isCompleted());
        assertEquals("Long-term Task", stillExists.getTitle());
    }

    @Test
    public void testSubtaskInMultipleViews() {
        // Create a long-term parent task
        Task parent = taskService.createTask("Finish compiler project", null, null, null, true);
        Task subtask = taskService.createSubtask(parent.getId(), "Implement lexer", null, null);
        
        // Assign subtask to tomorrow
        String tomorrow = dailyPlanService.getTomorrowDate();
        dailyPlanService.addExistingTask(subtask.getId(), tomorrow);
        
        // Verify subtask appears in tomorrow
        List<Task> tomorrowTasks = dailyPlanService.getTomorrowTasks();
        assertEquals(1, tomorrowTasks.size());
        assertEquals(subtask.getId(), tomorrowTasks.get(0).getId());
        
        // Complete it in tomorrow
        taskService.setTaskCompleted(subtask.getId(), true);
        
        // Verify it's still in long-term view with same completion
        List<Task> longTermTasks = taskService.getLongTermTasks();
        boolean foundCompleted = false;
        for (Task task : longTermTasks) {
            if (task.getId() == subtask.getId()) {
                foundCompleted = true;
                assertTrue(task.isCompleted());
            }
        }
        assertTrue(foundCompleted);
    }

    @Test
    public void testTaskCompletionSynchronization() {
        // Create a task
        Task task = taskService.createTask("Sync Test", null, null, null, true);
        
        // Assign to both today and tomorrow
        String today = dailyPlanService.getTodayDate();
        String tomorrow = dailyPlanService.getTomorrowDate();
        dailyPlanService.addExistingTask(task.getId(), today);
        dailyPlanService.addExistingTask(task.getId(), tomorrow);
        
        // Complete it in today
        taskService.setTaskCompleted(task.getId(), true);
        
        // Verify it's completed in tomorrow view too
        List<Task> tomorrowTasks = dailyPlanService.getTomorrowTasks();
        Task taskInTomorrow = tomorrowTasks.get(0);
        assertTrue(taskInTomorrow.isCompleted());
        
        // Reopen it in tomorrow
        taskService.setTaskCompleted(task.getId(), false);
        
        // Verify it's reopened in today view
        List<Task> todayTasks = dailyPlanService.getTodayTasks();
        Task taskInToday = todayTasks.get(0);
        assertFalse(taskInToday.isCompleted());
    }

    // Simple mock database implementation for integration testing
    private static class MockDatabase {
        public final TaskRepository taskRepository;
        public final DailyPlanRepository dailyPlanRepository;
        private final java.util.Map<Integer, Task> tasks = new java.util.HashMap<>();
        private final java.util.Map<String, java.util.List<DailyPlanItem>> planItems = new java.util.HashMap<>();
        private int taskIdCounter = 1;
        private int itemIdCounter = 1;

        public MockDatabase() {
            this.taskRepository = new TaskRepository(null) {
                @Override
                public Task createTask(String title, Integer parentId, String notes,
                                      String dueDate, boolean isLongTerm, boolean isCompleted) {
                    Task task = new Task(taskIdCounter++, parentId, title, notes, isLongTerm,
                                       dueDate, isCompleted, "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z");
                    tasks.put(task.getId(), task);
                    return task;
                }

                @Override
                public Task getTaskById(int taskId) {
                    return tasks.get(taskId);
                }

                @Override
                public Task updateTask(int taskId, String title, String notes,
                                      Integer parentId, String dueDate, Boolean isCompleted) {
                    Task task = tasks.get(taskId);
                    if (task == null) return null;
                    
                    Task updated = new Task(
                        task.getId(),
                        parentId != null ? parentId : task.getParentId(),
                        title != null ? title : task.getTitle(),
                        notes != null ? notes : task.getNotes(),
                        task.isLongTerm(),
                        dueDate != null ? dueDate : task.getDueDate(),
                        isCompleted != null ? isCompleted : task.isCompleted(),
                        task.getCreatedAt(),
                        "2024-01-01T11:00:00Z"
                    );
                    tasks.put(taskId, updated);
                    return updated;
                }

                @Override
                public Task setTaskCompleted(int taskId, boolean completed) {
                    return updateTask(taskId, null, null, null, null, completed);
                }

                @Override
                public java.util.List<Task> getLongTermTasks() {
                    java.util.List<Task> result = new java.util.ArrayList<>();
                    for (Task task : tasks.values()) {
                        if (task.isLongTerm()) {
                            result.add(task);
                        }
                    }
                    result.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
                    return result;
                }

                @Override
                public java.util.List<Task> getChildTasks(int parentId) {
                    java.util.List<Task> result = new java.util.ArrayList<>();
                    for (Task task : tasks.values()) {
                        if (task.getParentId() != null && task.getParentId() == parentId) {
                            result.add(task);
                        }
                    }
                    return result;
                }

                @Override
                public boolean deleteTask(int taskId) {
                    return tasks.remove(taskId) != null;
                }
            };

            this.dailyPlanRepository = new DailyPlanRepository(null) {
                @Override
                public void runInTransaction(Runnable operation) { operation.run(); }

                @Override
                public DailyPlanItem createDailyPlanItem(int taskId, String planDate) {
                    java.util.List<DailyPlanItem> items = planItems.computeIfAbsent(planDate, k -> new java.util.ArrayList<>());
                    int position = items.size();
                    DailyPlanItem item = new DailyPlanItem(itemIdCounter++, taskId, planDate, position);
                    items.add(item);
                    return item;
                }

                @Override
                public java.util.List<DailyPlanItem> getDailyPlanItemsForDate(String planDate) {
                    java.util.List<DailyPlanItem> items = planItems.get(planDate);
                    return items != null ? new java.util.ArrayList<>(items) : new java.util.ArrayList<>();
                }

                @Override
                public boolean removeTaskFromDate(int taskId, String planDate) {
                    java.util.List<DailyPlanItem> items = planItems.get(planDate);
                    if (items == null) return false;
                    return items.removeIf(item -> item.getTaskId() == taskId);
                }

                @Override
                public boolean isTaskAssignedToDate(int taskId, String planDate) {
                    java.util.List<DailyPlanItem> items = planItems.get(planDate);
                    if (items == null) return false;
                    return items.stream().anyMatch(item -> item.getTaskId() == taskId);
                }

                @Override
                public java.util.List<String> getAllPlanDates() {
                    return new java.util.ArrayList<>(planItems.keySet());
                }

                @Override
                public boolean reorderDailyPlan(String planDate, java.util.List<Integer> taskIds) {
                    java.util.List<DailyPlanItem> items = planItems.get(planDate);
                    if (items == null || items.size() != taskIds.size()) return false;
                    
                    java.util.List<DailyPlanItem> newItems = new java.util.ArrayList<>();
                    for (int i = 0; i < taskIds.size(); i++) {
                        newItems.add(new DailyPlanItem(itemIdCounter++, taskIds.get(i), planDate, i));
                    }
                    planItems.put(planDate, newItems);
                    return true;
                }
            };
        }
    }
}
