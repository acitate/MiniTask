package com.minitask.models;

import static org.junit.Assert.*;

import org.junit.Test;

public class TaskTest {

    @Test
    public void testTaskCreation() {
        Task task = new Task(
                1,
                null,
                "Test Task",
                "Test Notes",
                true,
                "2024-12-31",
                false,
                "2024-01-01T10:00:00Z",
                "2024-01-01T10:00:00Z"
        );

        assertEquals(1, task.getId());
        assertNull(task.getParentId());
        assertEquals("Test Task", task.getTitle());
        assertEquals("Test Notes", task.getNotes());
        assertTrue(task.isLongTerm());
        assertEquals("2024-12-31", task.getDueDate());
        assertFalse(task.isCompleted());
        assertEquals("2024-01-01T10:00:00Z", task.getCreatedAt());
        assertEquals("2024-01-01T10:00:00Z", task.getUpdatedAt());
    }

    @Test
    public void testTaskWithParent() {
        Task task = new Task(
                2,
                1,
                "Subtask",
                null,
                false,
                null,
                false,
                "2024-01-01T10:00:00Z",
                "2024-01-01T10:00:00Z"
        );

        assertEquals(2, task.getId());
        assertEquals(Integer.valueOf(1), task.getParentId());
        assertEquals("Subtask", task.getTitle());
        assertNull(task.getNotes());
        assertFalse(task.isLongTerm());
        assertNull(task.getDueDate());
        assertFalse(task.isCompleted());
    }

    @Test
    public void testTaskEquality() {
        Task task1 = new Task(
                1, null, "Test", null, true, null, false,
                "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z"
        );

        Task task2 = new Task(
                1, null, "Test", null, true, null, false,
                "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z"
        );

        assertEquals(task1, task2);
        assertEquals(task1.hashCode(), task2.hashCode());
    }

    @Test
    public void testTaskInequality() {
        Task task1 = new Task(
                1, null, "Test1", null, true, null, false,
                "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z"
        );

        Task task2 = new Task(
                2, null, "Test2", null, true, null, false,
                "2024-01-01T10:00:00Z", "2024-01-01T10:00:00Z"
        );

        assertNotEquals(task1, task2);
    }
}
