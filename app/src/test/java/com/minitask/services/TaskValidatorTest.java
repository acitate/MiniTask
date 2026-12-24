package com.minitask.services;

import static org.junit.Assert.*;

import com.minitask.models.Task;

import org.junit.Before;
import org.junit.Test;

public class TaskValidatorTest {

    private MockTaskService mockTaskService;

    @Before
    public void setUp() {
        mockTaskService = new MockTaskService();
    }

    @Test
    public void testValidateTitleWithValidTitle() {
        // Should not throw exception
        TaskValidator.validateTitle("Valid Title");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateTitleWithEmptyTitle() {
        TaskValidator.validateTitle("");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateTitleWithWhitespaceOnly() {
        TaskValidator.validateTitle("   ");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateTitleWithNull() {
        TaskValidator.validateTitle(null);
    }

    @Test
    public void testValidateDateWithNull() {
        // Should not throw exception
        TaskValidator.validateDate(null);
    }

    @Test
    public void testValidateDateWithValidFormat() {
        // Should not throw exception
        TaskValidator.validateDate("2024-12-31");
        TaskValidator.validateDate("2024-01-01");
        TaskValidator.validateDate("2024-06-15");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateDateWithInvalidFormat() {
        TaskValidator.validateDate("2024/12/31");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateDateWithInvalidDay() {
        TaskValidator.validateDate("2024-13-01");
    }

    @Test
    public void testValidateTaskData() {
        // Should not throw exception for valid data
        TaskValidator.validateTaskData("Valid Task", null, null, mockTaskService);
        Task parent = mockTaskService.createTask("Parent", null, null, null, false);
        TaskValidator.validateTaskData("Valid Task", parent.getId(), "2024-12-31", mockTaskService);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testValidateTaskDataWithEmptyTitle() {
        TaskValidator.validateTaskData("", null, null, mockTaskService);
    }

    @Test
    public void testValidateParentChildRelationshipWithNoParent() {
        // Should not throw exception
        TaskValidator.validateParentChildRelationship(1, null, mockTaskService);
    }

    // Mock implementation
    private static class MockTaskService extends com.minitask.services.TaskService {
        private final java.util.Map<Integer, Task> tasks = new java.util.HashMap<>();
        private int nextId = 1;

        public MockTaskService() {
            super(null);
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
    }
}
