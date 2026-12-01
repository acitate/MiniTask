package com.minitask.services;

import static org.junit.Assert.*;

import com.minitask.models.Task;
import com.minitask.models.TaskState;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

public class TaskServiceTest {

    private MockTaskRepository mockTaskRepository;
    private TaskService taskService;

    @Before
    public void setUp() {
        mockTaskRepository = new MockTaskRepository();
        taskService = new TaskService(mockTaskRepository);
    }

    @Test
    public void testCreateTaskWithValidTitle() {
        Task task = taskService.createTask("Test Task", null, null, null, true);
        assertNotNull(task);
        assertEquals("Test Task", task.getTitle());
        assertNotNull(task.getAddedAt());
        assertEquals(task.getCreatedAt(), task.getAddedAt());
        assertTrue(task.isLongTerm());
        assertFalse(task.isCompleted());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testCreateTaskWithEmptyTitle() {
        taskService.createTask("", null, null, null, true);
    }

    @Test
    public void testCreateSubtask() {
        // First create a parent task
        Task parent = taskService.createTask("Parent", null, null, null, true);
        
        // Create a subtask
        Task subtask = taskService.createSubtask(parent.getId(), "Subtask", "Notes", "2024-12-31");
        
        assertNotNull(subtask);
        assertEquals("Subtask", subtask.getTitle());
        assertEquals(parent.getId(), subtask.getParentId().intValue());
        assertTrue(subtask.isLongTerm()); // Inherits from parent
        assertEquals("Notes", subtask.getNotes());
        assertEquals("2024-12-31", subtask.getDueDate());
    }

    @Test
    public void testSetTaskCompleted() {
        Task task = taskService.createTask("Test", null, null, null, true);
        assertFalse(task.isCompleted());
        assertNull(task.getCompletedAt());
        
        Task updatedTask = taskService.setTaskCompleted(task.getId(), true);
        assertTrue(updatedTask.isCompleted());
        assertNotNull(updatedTask.getCompletedAt());
        String firstCompletion = updatedTask.getCompletedAt();
        Task reopened = taskService.setTaskCompleted(task.getId(), false);
        assertNull(reopened.getCompletedAt());
        Task completedAgain = taskService.setTaskCompleted(task.getId(), true);
        assertNotNull(completedAgain.getCompletedAt());
        assertNotEquals(firstCompletion, completedAgain.getCompletedAt());
    }

    @Test
    public void testUpdateTask() {
        Task task = taskService.createTask("Original", null, null, null, true);
        
        Task updatedTask = taskService.updateTask(
            task.getId(),
            "Updated",
            "New Notes",
            "2024-12-31",
            null
        );
        
        assertNotNull(updatedTask);
        assertEquals("Updated", updatedTask.getTitle());
        assertEquals("New Notes", updatedTask.getNotes());
        assertEquals("2024-12-31", updatedTask.getDueDate());
    }

    @Test
    public void testUpdateTaskDetailsCanClearNotesAndDeadline() {
        Task task = taskService.createTask("Original", null, "Notes", "2024-12-31", true);
        Task updated = taskService.updateTaskDetails(task.getId(), "Updated", "", null);
        assertEquals("Updated", updated.getTitle());
        assertNull(updated.getNotes());
        assertNull(updated.getDueDate());
    }

    @Test
    public void deadlineIsInclusiveAndCompletedTakesPrecedence() {
        String[] today = {"2024-11-25"};
        TaskService service = new TaskService(mockTaskRepository, () -> today[0]);
        Task task = service.createTask("Deadline", null, null, "2024-11-25", true);
        assertEquals(TaskState.OPEN, service.getTaskState(task));
        today[0] = "2024-11-26";
        assertEquals(TaskState.EXPIRED, service.getTaskState(task));
        Task completed = service.setTaskCompleted(task.getId(), true);
        assertEquals(TaskState.COMPLETED, service.getTaskState(completed));
    }

    @Test
    public void taskWithoutDeadlineNeverExpires() {
        String[] today = {"2024-11-25"};
        TaskService service = new TaskService(mockTaskRepository, () -> today[0]);
        Task task = service.createTask("No deadline", null, null, null, true);
        today[0] = "2030-01-01";
        assertEquals(TaskState.OPEN, service.getTaskState(task));
    }

    @Test
    public void historicalTaskStateUsesCompletionDateAndInclusiveDeadline() {
        TaskService service = new TaskService(mockTaskRepository, () -> "2024-11-30");
        Task completed = new Task(90, null, "Historical", null, true, "2024-11-20", true,
                "2024-11-01T00:00:00Z", "2024-11-25T12:00:00Z", "2024-11-01T00:00:00Z",
                "2024-11-25T12:00:00Z");

        assertEquals(TaskState.EXPIRED, service.getTaskStateOn(completed, "2024-11-24"));
        assertEquals(TaskState.COMPLETED, service.getTaskStateOn(completed, "2024-11-25"));
        assertEquals(TaskState.COMPLETED, service.getTaskStateOn(completed, "2024-11-26"));
    }

    @Test
    public void historicalTaskStateUsesCompletionHistoryAfterReopen() {
        Task openNow = new Task(91, null, "Reopened", null, true, null, false,
                "2024-11-01T00:00:00Z", "2024-11-27T12:00:00Z", "2024-11-01T00:00:00Z", null);
        mockTaskRepository.historicalCompletion = true;
        assertEquals(TaskState.COMPLETED, taskService.getTaskStateOn(openNow, "2024-11-25"));
        mockTaskRepository.historicalCompletion = false;
        assertEquals(TaskState.OPEN, taskService.getTaskStateOn(openNow, "2024-11-25"));
    }

    @Test
    public void parentAndSubtaskExpirationAreIndependent() {
        String[] today = {"2024-11-26"};
        TaskService service = new TaskService(mockTaskRepository, () -> today[0]);
        Task parent = service.createTask("Parent", null, null, "2024-11-25", true);
        Task child = service.createSubtask(parent.getId(), "Child", null, null);
        assertEquals(TaskState.EXPIRED, service.getTaskState(parent));
        assertEquals(TaskState.OPEN, service.getTaskState(child));
    }

    @Test
    public void testGetChildTasks() {
        Task parent = taskService.createTask("Parent", null, null, null, true);
        Task child1 = taskService.createSubtask(parent.getId(), "Child1", null, null);
        Task child2 = taskService.createSubtask(parent.getId(), "Child2", null, null);
        
        List<Task> children = taskService.getChildTasks(parent.getId());
        assertEquals(2, children.size());
        assertTrue(children.contains(child1));
        assertTrue(children.contains(child2));
    }

    @Test
    public void testGetDescendantTaskIds() {
        Task root = taskService.createTask("Root", null, null, null, true);
        Task child = taskService.createSubtask(root.getId(), "Child", null, null);
        Task grandchild = taskService.createSubtask(child.getId(), "Grandchild", null, null);
        
        List<Integer> descendants = taskService.getDescendantTaskIds(root.getId());
        assertEquals(2, descendants.size());
        assertTrue(descendants.contains(child.getId()));
        assertTrue(descendants.contains(grandchild.getId()));
    }

    // Mock implementation for testing
    private static class MockTaskRepository extends com.minitask.database.TaskRepository {
        private final java.util.Map<Integer, Task> tasks = new java.util.HashMap<>();
        private Boolean historicalCompletion;
        private int nextId = 1;
        private int updateSecond = 1;

        public MockTaskRepository() {
            super(null); // Not used in tests
        }

        @Override
        public Boolean getCompletionStateBefore(int taskId, String utcExclusive) {
            return historicalCompletion;
        }

        @Override
        public Task createTask(String title, Integer parentId, String notes,
                              String dueDate, boolean isLongTerm, boolean isCompleted) {
            Task task = new Task(
                nextId++,
                parentId,
                title,
                notes,
                isLongTerm,
                dueDate,
                isCompleted,
                "2024-01-01T10:00:00Z",
                "2024-01-01T10:00:00Z",
                "2024-01-01T10:00:00Z",
                isCompleted ? "2024-01-01T10:00:00Z" : null
            );
            tasks.put(task.getId(), task);
            return task;
        }

        @Override
        public Task getTaskById(int taskId) {
            return tasks.get(taskId);
        }

        @Override
        public List<Task> getChildTasks(int parentId) {
            List<Task> children = new java.util.ArrayList<>();
            for (Task task : tasks.values()) {
                if (task.getParentId() != null && task.getParentId() == parentId) {
                    children.add(task);
                }
            }
            return children;
        }

        @Override
        public Task updateTask(int taskId, String title, String notes,
                              Integer parentId, String dueDate, Boolean isCompleted) {
            Task oldTask = tasks.get(taskId);
            if (oldTask == null) {
                return null;
            }
            Task updatedTask = new Task(
                oldTask.getId(),
                parentId != null ? parentId : oldTask.getParentId(),
                title != null ? title : oldTask.getTitle(),
                notes != null ? notes : oldTask.getNotes(),
                oldTask.isLongTerm(),
                dueDate != null ? dueDate : oldTask.getDueDate(),
                isCompleted != null ? isCompleted : oldTask.isCompleted(),
                oldTask.getCreatedAt(),
                "2024-01-01T11:00:00Z",
                oldTask.getAddedAt(),
                isCompleted == null ? oldTask.getCompletedAt()
                        : (isCompleted ? (oldTask.isCompleted() ? oldTask.getCompletedAt()
                        : String.format(java.util.Locale.US, "2024-01-01T11:00:%02dZ", updateSecond++)) : null)
            );
            tasks.put(taskId, updatedTask);
            return updatedTask;
        }

        @Override
        public Task updateTaskDetails(int taskId, String title, String notes, String dueDate) {
            Task oldTask = tasks.get(taskId);
            if (oldTask == null) return null;
            Task updated = new Task(oldTask.getId(), oldTask.getParentId(), title,
                    notes == null || notes.isEmpty() ? null : notes, oldTask.isLongTerm(),
                    dueDate, oldTask.isCompleted(), oldTask.getCreatedAt(),
                    "2024-01-01T11:00:00Z", oldTask.getAddedAt(), oldTask.getCompletedAt());
            tasks.put(taskId, updated);
            return updated;
        }

        @Override
        public Task setTaskCompleted(int taskId, boolean completed) {
            return updateTask(taskId, null, null, null, null, completed);
        }

        @Override
        public boolean deleteTask(int taskId) {
            return tasks.remove(taskId) != null;
        }
    }
}
