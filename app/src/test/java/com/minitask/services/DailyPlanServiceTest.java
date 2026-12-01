package com.minitask.services;

import static org.junit.Assert.*;

import com.minitask.models.DailyPlanItem;
import com.minitask.models.Task;
import com.minitask.models.TaskState;

import org.junit.Before;
import org.junit.Test;

import java.util.*;

public class DailyPlanServiceTest {

    private MockDailyPlanRepository mockDailyPlanRepository;
    private MockTaskService mockTaskService;
    private DailyPlanService dailyPlanService;

    @Before
    public void setUp() {
        mockDailyPlanRepository = new MockDailyPlanRepository();
        mockTaskService = new MockTaskService();
        dailyPlanService = new DailyPlanService(mockDailyPlanRepository, mockTaskService);
    }

    @Test
    public void testCreateTaskForDate() {
        String today = dailyPlanService.getTodayDate();
        Task task = dailyPlanService.createTaskForDate("Today Task", today, null, null);
        
        assertNotNull(task);
        assertEquals("Today Task", task.getTitle());
        assertTrue(mockDailyPlanRepository.isTaskAssignedToDate(task.getId(), today));
    }

    @Test
    public void testAddExistingTask() {
        // Create a task first
        Task existingTask = mockTaskService.createTask("Existing", null, null, null, true);
        String tomorrow = dailyPlanService.getTomorrowDate();
        
        boolean result = dailyPlanService.addExistingTask(existingTask.getId(), tomorrow);
        
        assertTrue(result);
        assertTrue(mockDailyPlanRepository.isTaskAssignedToDate(existingTask.getId(), tomorrow));
    }

    @Test
    public void testAddExistingTaskAlreadyAssigned() {
        Task existingTask = mockTaskService.createTask("Existing", null, null, null, true);
        String today = dailyPlanService.getTodayDate();
        
        // First assignment should succeed
        assertTrue(dailyPlanService.addExistingTask(existingTask.getId(), today));
        
        // Second assignment to same date should fail
        assertFalse(dailyPlanService.addExistingTask(existingTask.getId(), today));
    }

    @Test
    public void testRemoveTaskFromDate() {
        String today = dailyPlanService.getTodayDate();
        Task task = dailyPlanService.createTaskForDate("Task", today, null, null);
        
        boolean result = dailyPlanService.removeTaskFromDate(task.getId(), today);
        
        assertTrue(result);
        assertFalse(mockDailyPlanRepository.isTaskAssignedToDate(task.getId(), today));
    }

    @Test
    public void testGetTasksForDate() {
        String today = dailyPlanService.getTodayDate();
        Task task1 = dailyPlanService.createTaskForDate("Task 1", today, null, null);
        Task task2 = dailyPlanService.createTaskForDate("Task 2", today, null, null);
        
        List<Task> tasks = dailyPlanService.getTasksForDate(today);
        
        assertEquals(2, tasks.size());
        assertTrue(tasks.contains(task1));
        assertTrue(tasks.contains(task2));
    }

    @Test
    public void testReorderTasksInDate() {
        String today = dailyPlanService.getTodayDate();
        Task task1 = dailyPlanService.createTaskForDate("Task 1", today, null, null);
        Task task2 = dailyPlanService.createTaskForDate("Task 2", today, null, null);
        
        List<Integer> reversedOrder = Arrays.asList(task2.getId(), task1.getId());
        boolean result = dailyPlanService.reorderTasksInDate(today, reversedOrder);
        
        assertTrue(result);
        
        List<Task> reorderedTasks = dailyPlanService.getTasksForDate(today);
        assertEquals(task2.getId(), reorderedTasks.get(0).getId());
        assertEquals(task1.getId(), reorderedTasks.get(1).getId());
    }

    @Test
    public void testGetAllPlanDates() {
        String today = dailyPlanService.getTodayDate();
        String tomorrow = dailyPlanService.getTomorrowDate();
        
        dailyPlanService.createTaskForDate("Task 1", today, null, null);
        dailyPlanService.createTaskForDate("Task 2", tomorrow, null, null);
        
        List<String> dates = dailyPlanService.getAllPlanDates();
        
        assertEquals(2, dates.size());
        assertTrue(dates.contains(today));
        assertTrue(dates.contains(tomorrow));
    }

    @Test
    public void testDateValidation() {
        String today = dailyPlanService.getTodayDate();
        assertNotNull(today);
        assertTrue(today.matches("\\d{4}-\\d{2}-\\d{2}"));
        
        String tomorrow = dailyPlanService.getTomorrowDate();
        assertNotNull(tomorrow);
        assertTrue(tomorrow.matches("\\d{4}-\\d{2}-\\d{2}"));
        assertFalse(today.equals(tomorrow));
    }

    @Test
    public void expiredAssignmentDoesNotExpireTaskAndOtherAssignmentIsIndependent() {
        mockTaskService.setToday("2024-11-18");
        Task task = mockTaskService.createTask("Planned", null, null, null, true);
        dailyPlanService.addExistingTask(task.getId(), "2024-11-17");
        dailyPlanService.addExistingTask(task.getId(), "2024-11-19");
        assertEquals(TaskState.EXPIRED, dailyPlanService.getAssignmentState(task, "2024-11-17"));
        assertEquals(TaskState.OPEN, dailyPlanService.getAssignmentState(task, "2024-11-19"));
        assertEquals(TaskState.OPEN, mockTaskService.getTaskState(task));
    }

    @Test
    public void tomorrowAssignmentExpiresOnlyAfterItsDateEnds() {
        mockTaskService.setToday("2024-11-18");
        Task task = mockTaskService.createTask("Tomorrow", null, null, null, true);
        assertEquals(TaskState.OPEN, dailyPlanService.getAssignmentState(task, "2024-11-19"));
        mockTaskService.setToday("2024-11-20");
        assertEquals(TaskState.EXPIRED, dailyPlanService.getAssignmentState(task, "2024-11-19"));
        assertEquals(TaskState.OPEN, mockTaskService.getTaskState(task));
    }

    @Test
    public void completedTaskAssignmentNeverExpires() {
        mockTaskService.setToday("2024-11-20");
        Task task = mockTaskService.createTask("Completed", null, null, null, true);
        Task completed = mockTaskService.setTaskCompleted(task.getId(), true);
        assertEquals(TaskState.COMPLETED,
                dailyPlanService.getAssignmentState(completed, "2024-11-17"));
    }

    @Test
    public void historicalAssignmentStatusIsResolvedOnSelectedDate() {
        mockTaskService.setToday("2024-11-20");
        Task task = mockTaskService.createTask("Historical", null, null, null, true);
        dailyPlanService.addExistingTask(task.getId(), "2024-11-17");
        assertEquals(TaskState.OPEN, dailyPlanService.getAssignmentStateOn(
                task, "2024-11-17", "2024-11-17"));
        assertEquals(TaskState.EXPIRED, dailyPlanService.getAssignmentStateOn(
                task, "2024-11-17", "2024-11-18"));
        Task completed = mockTaskService.setTaskCompleted(task.getId(), true);
        assertEquals(TaskState.COMPLETED, dailyPlanService.getAssignmentStateOn(
                completed, "2024-11-17", "2024-11-20"));
        assertEquals(TaskState.EXPIRED, dailyPlanService.getAssignmentStateOn(
                completed, "2024-11-17", "2024-11-18"));
    }

    // Mock implementations
    private static class MockDailyPlanRepository extends com.minitask.database.DailyPlanRepository {
        private final Map<String, List<DailyPlanItem>> planItemsByDate = new HashMap<>();
        private int nextItemId = 1;

        public MockDailyPlanRepository() {
            super(null);
        }

        @Override
        public void runInTransaction(Runnable operation) { operation.run(); }

        @Override
        public DailyPlanItem createDailyPlanItem(int taskId, String planDate) {
            List<DailyPlanItem> items = planItemsByDate.computeIfAbsent(planDate, k -> new ArrayList<>());
            int position = items.size();
            DailyPlanItem item = new DailyPlanItem(nextItemId++, taskId, planDate, position);
            items.add(item);
            return item;
        }

        @Override
        public List<DailyPlanItem> getDailyPlanItemsForDate(String planDate) {
            List<DailyPlanItem> items = planItemsByDate.get(planDate);
            if (items == null) {
                return new ArrayList<>();
            }
            return new ArrayList<>(items);
        }

        @Override
        public boolean removeTaskFromDate(int taskId, String planDate) {
            List<DailyPlanItem> items = planItemsByDate.get(planDate);
            if (items == null) {
                return false;
            }
            return items.removeIf(item -> item.getTaskId() == taskId);
        }

        @Override
        public boolean reorderDailyPlan(String planDate, List<Integer> taskIds) {
            List<DailyPlanItem> items = planItemsByDate.get(planDate);
            if (items == null || items.size() != taskIds.size()) {
                return false;
            }
            
            // Create new items with new positions
            List<DailyPlanItem> newItems = new ArrayList<>();
            for (int i = 0; i < taskIds.size(); i++) {
                newItems.add(new DailyPlanItem(nextItemId++, taskIds.get(i), planDate, i));
            }
            planItemsByDate.put(planDate, newItems);
            return true;
        }

        @Override
        public boolean isTaskAssignedToDate(int taskId, String planDate) {
            List<DailyPlanItem> items = planItemsByDate.get(planDate);
            if (items == null) {
                return false;
            }
            return items.stream().anyMatch(item -> item.getTaskId() == taskId);
        }

        @Override
        public List<String> getAllPlanDates() {
            return new ArrayList<>(planItemsByDate.keySet());
        }
    }

    private static class MockTaskService extends com.minitask.services.TaskService {
        private final Map<Integer, Task> tasks = new HashMap<>();
        private final String[] currentDate = {"2024-01-01"};
        private int nextId = 1;

        public MockTaskService() {
            super(null, () -> "2024-01-01");
        }

        public void setToday(String date) { currentDate[0] = date; }

        @Override public String getTodayDate() { return currentDate[0]; }

        @Override public TaskState getTaskState(Task task) {
            if (task.isCompleted()) return TaskState.COMPLETED;
            return task.getDueDate() != null && task.getDueDate().compareTo(currentDate[0]) < 0
                    ? TaskState.EXPIRED : TaskState.OPEN;
        }

        @Override
        public Task createTask(String title, Integer parentId, String notes,
                              String dueDate, boolean isLongTerm) {
            Task task = new Task(
                nextId++,
                parentId,
                title,
                notes,
                isLongTerm,
                dueDate,
                false,
                "2024-01-01T10:00:00Z",
                "2024-01-01T10:00:00Z"
            );
            tasks.put(task.getId(), task);
            return task;
        }

        @Override
        public Task getTaskById(int taskId) {
            return tasks.get(taskId);
        }

        @Override
        public Task createSubtask(int parentId, String title, String notes, String dueDate) {
            return createTask(title, parentId, notes, dueDate, false);
        }

        @Override public Task setTaskCompleted(int taskId, boolean completed) {
            Task old = tasks.get(taskId);
            if (old == null) return null;
            Task updated = new Task(old.getId(), old.getParentId(), old.getTitle(), old.getNotes(),
                    old.isLongTerm(), old.getDueDate(), completed, old.getCreatedAt(), old.getUpdatedAt());
            tasks.put(taskId, updated);
            return updated;
        }
    }
}
