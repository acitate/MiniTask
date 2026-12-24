package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.Task;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Utility class for validating task data and constraints.
 */
public class TaskValidator {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    
    static {
        DATE_FORMAT.setTimeZone(TimeZone.getTimeZone("UTC"));
        DATE_FORMAT.setLenient(false);
    }

    /**
     * Validates that a task title is not empty.
     * 
     * @param title Title to validate
     * @throws IllegalArgumentException if title is empty or null
     */
    public static void validateTitle(@Nullable String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be empty");
        }
    }

    /**
     * Validates that a date string is in ISO 8601 format (YYYY-MM-DD).
     * 
     * @param date Date string to validate
     * @throws IllegalArgumentException if date format is invalid
     */
    public static void validateDate(@Nullable String date) {
        if (date == null) {
            return; // Null is valid (optional field)
        }

        if (!date.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }

        try {
            // Try to parse the date to ensure it's valid
            DATE_FORMAT.parse(date);
        } catch (ParseException e) {
            throw new IllegalArgumentException("Invalid date format");
        }
    }

    /**
     * Validates that a parent-child relationship is valid.
     * 
     * @param taskId Task ID
     * @param parentId Parent task ID
     * @param taskRepository Repository to check existing tasks
     * @throws IllegalArgumentException if relationship is invalid
     */
    public static void validateParentChildRelationship(int taskId, @Nullable Integer parentId, 
                                                      TaskService taskService) {
        if (parentId == null) {
            return; // No parent is valid
        }

        // Task cannot be its own parent
        if (taskId == parentId) {
            throw new IllegalArgumentException("A task cannot be its own parent");
        }

        // Parent must exist
        if (taskService.getTaskById(parentId) == null) {
            throw new IllegalArgumentException("Parent task not found");
        }

        // Check for circular reference
        if (isCircularReference(taskId, parentId, taskService)) {
            throw new IllegalArgumentException("Cannot create circular task hierarchy");
        }
    }

    /**
     * Checks if setting a parent would create a circular reference.
     * 
     * @param taskId Task ID
     * @param parentId Proposed parent ID
     * @param taskService Service to check hierarchy
     * @return true if circular reference would be created
     */
    private static boolean isCircularReference(int taskId, int parentId, TaskService taskService) {
        Integer currentId = parentId;
        java.util.Set<Integer> visited = new java.util.HashSet<>();

        while (currentId != null) {
            if (currentId == taskId) {
                return true;
            }
            if (visited.contains(currentId)) {
                return true; // Already detected a cycle
            }
            visited.add(currentId);
            
            Task parent = taskService.getTaskById(currentId);
            currentId = parent != null ? parent.getParentId() : null;
        }

        return false;
    }

    /**
     * Validates task data for creation or update.
     * 
     * @param title Task title
     * @param parentId Parent task ID
     * @param dueDate Due date
     * @param taskService Service for hierarchy validation
     * @throws IllegalArgumentException if any validation fails
     */
    public static void validateTaskData(@Nullable String title, @Nullable Integer parentId,
                                       @Nullable String dueDate, TaskService taskService) {
        validateTitle(title);
        validateDate(dueDate);
        
        if (parentId != null && taskService != null) {
            validateParentChildRelationship(-1, parentId, taskService); // -1 for new tasks
        }
    }
}
