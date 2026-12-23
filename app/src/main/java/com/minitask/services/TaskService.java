package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.models.TaskStateChange;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.List;

/**
 * Business logic service for task management.
 * Handles task creation, editing, completion, and hierarchy operations.
 */
public class TaskService {
    
    private final TaskRepository taskRepository;
    private final DateProvider dateProvider;

    public interface DateProvider { String today(); }

    public TaskService(TaskRepository taskRepository) {
        this(taskRepository, () -> {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            format.setTimeZone(TimeZone.getDefault());
            return format.format(new Date());
        });
    }

    public TaskService(TaskRepository taskRepository, DateProvider dateProvider) {
        this.taskRepository = taskRepository;
        this.dateProvider = dateProvider;
    }

    /** Deadline dates are inclusive; completed status always takes precedence. */
    public TaskState getTaskState(Task task) {
        if (task.isCompleted()) return TaskState.COMPLETED;
        String today = dateProvider.today();
        return task.getDueDate() != null && task.getDueDate().compareTo(today) < 0
                ? TaskState.EXPIRED : TaskState.OPEN;
    }

    /** Resolves task status as of a local calendar date for historical calendar entries. */
    public TaskState getTaskStateOn(Task task, String date) {
        Boolean completionHistory = taskRepository == null ? null
                : taskRepository.getCompletionStateBefore(task.getId(), endOfLocalDateUtc(date));
        if (Boolean.TRUE.equals(completionHistory)) return TaskState.COMPLETED;
        String completedDate = completionLocalDate(task);
        if (completionHistory == null && task.isCompleted() && (completedDate != null
                ? completedDate.compareTo(date) <= 0 : date.compareTo(getTodayDate()) >= 0)) {
            return TaskState.COMPLETED;
        }
        return task.getDueDate() != null && task.getDueDate().compareTo(date) < 0
                ? TaskState.EXPIRED : TaskState.OPEN;
    }

    private String endOfLocalDateUtc(String date) {
        try {
            SimpleDateFormat localDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            localDate.setLenient(false);
            localDate.setTimeZone(TimeZone.getDefault());
            Date parsed = localDate.parse(date);
            if (parsed == null) return date + "T23:59:59Z";
            java.util.Calendar boundary = java.util.Calendar.getInstance(TimeZone.getDefault());
            boundary.setTime(parsed);
            boundary.add(java.util.Calendar.DAY_OF_MONTH, 1);
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            utc.setTimeZone(TimeZone.getTimeZone("UTC"));
            return utc.format(boundary.getTime());
        } catch (java.text.ParseException ignored) {
            return date + "T23:59:59Z";
        }
    }

    private String completionLocalDate(Task task) {
        if (task.getCompletedAt() == null) return null;
        try {
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            utc.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date completedAt = utc.parse(task.getCompletedAt());
            SimpleDateFormat local = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            local.setTimeZone(TimeZone.getDefault());
            return completedAt == null ? null : local.format(completedAt);
        } catch (java.text.ParseException ignored) {
            return null;
        }
    }

    public String getTodayDate() { return dateProvider.today(); }

    /**
     * Creates a new task.
     * 
     * @param title Task title (required)
     * @param parentId Parent task ID (optional)
     * @param notes Task notes (optional)
     * @param dueDate Due date in ISO 8601 format (optional)
     * @param isLongTerm Whether this is a long-term task
     * @return The created task
     * @throws IllegalArgumentException if title is empty or hierarchy is invalid
     */
    @NonNull
    public Task createTask(@NonNull String title, @Nullable Integer parentId,
                          @Nullable String notes, @Nullable String dueDate,
                          boolean isLongTerm) {
        if (title.trim().isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be empty");
        }

        // Validate hierarchy if parent is specified
        if (parentId != null) {
            Task parent = getTaskById(parentId);
            if (parent == null) {
                throw new IllegalArgumentException("Parent task not found");
            }
            // Subtasks must belong to the same collection as their parent
            isLongTerm = parent.isLongTerm();
        }

        return taskRepository.createTask(title.trim(), parentId, notes, dueDate, isLongTerm, false);
    }

    /**
     * Creates a subtask under an existing parent task.
     * 
     * @param parentId Parent task ID
     * @param title Subtask title
     * @param notes Subtask notes (optional)
     * @param dueDate Due date (optional)
     * @return The created subtask
     */
    @NonNull
    public Task createSubtask(int parentId, @NonNull String title, @Nullable String notes,
                             @Nullable String dueDate) {
        return createTask(title, parentId, notes, dueDate, false);
    }

    /**
     * Retrieves a task by its ID.
     * 
     * @param taskId Task ID
     * @return Task or null if not found
     */
    @Nullable
    public Task getTaskById(int taskId) {
        return taskRepository.getTaskById(taskId);
    }

    /**
     * Updates a task's properties.
     * 
     * @param taskId Task ID to update
     * @param title New title (null to keep unchanged)
     * @param notes New notes (null to keep unchanged)
     * @param dueDate New due date (null to keep unchanged)
     * @param parentId New parent ID (null to keep unchanged)
     * @return Updated task or null if not found
     * @throws IllegalArgumentException if hierarchy is invalid
     */
    @Nullable
    public Task updateTask(int taskId, @Nullable String title, @Nullable String notes,
                          @Nullable String dueDate, @Nullable Integer parentId) {
        // Validate hierarchy if reparenting
        if (parentId != null) {
            Task task = getTaskById(taskId);
            if (task == null) {
                return null;
            }
            if (taskId == parentId) {
                throw new IllegalArgumentException("A task cannot be its own parent");
            }
            
            Task newParent = getTaskById(parentId);
            if (newParent == null) {
                throw new IllegalArgumentException("Parent task not found");
            }
            if (task.isLongTerm() != newParent.isLongTerm()) {
                throw new IllegalArgumentException("Task and parent must belong to the same collection");
            }
            
            // Check for cycles
            if (isDescendant(taskId, parentId)) {
                throw new IllegalArgumentException("Cannot move task under its descendant");
            }
        }

        return taskRepository.updateTask(taskId, title, notes, parentId, dueDate, null);
    }

    /** Saves the task detail form; null or empty optional fields are cleared. */
    @Nullable
    public Task updateTaskDetails(int taskId, @NonNull String title,
                                  @Nullable String notes, @Nullable String dueDate) {
        if (title.trim().isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be empty");
        }
        return taskRepository.updateTaskDetails(taskId, title.trim(), notes, dueDate);
    }

    /**
     * Sets the completion status of a task.
     * Completion is task-scoped and does not affect subtasks or parents.
     * 
     * @param taskId Task ID
     * @param completed New completion status
     * @return Updated task or null if not found
     */
    @Nullable
    public Task setTaskCompleted(int taskId, boolean completed) {
        return taskRepository.setTaskCompleted(taskId, completed);
    }

    /**
     * Deletes a task and its associated daily plan items.
     * Also deletes all descendants (subtasks).
     * 
     * @param taskId Task ID to delete
     * @return true if deleted successfully, false otherwise
     */
    public boolean deleteTask(int taskId) {
        return taskRepository.deleteTask(taskId);
    }

    /**
     * Retrieves all tasks.
     * 
     * @return List of all tasks
     */
    public List<Task> getAllTasks() {
        return taskRepository.getAllTasks();
    }

    /** Every recorded completion change, oldest first. */
    @NonNull
    public List<TaskStateChange> getStateHistory() {
        return taskRepository.getStateHistory();
    }

    /**
     * Retrieves all long-term tasks.
     * 
     * @return List of long-term tasks
     */
    public List<Task> getLongTermTasks() {
        return taskRepository.getLongTermTasks();
    }

    /**
     * Retrieves child tasks of a given parent.
     * 
     * @param parentId Parent task ID
     * @return List of child tasks
     */
    public List<Task> getChildTasks(int parentId) {
        return taskRepository.getChildTasks(parentId);
    }

    /**
     * Checks if a task is a descendant of another task.
     * 
     * @param ancestorId Potential ancestor task ID
     * @param descendantId Potential descendant task ID
     * @return true if descendantId is a descendant of ancestorId
     */
    private boolean isDescendant(int ancestorId, int descendantId) {
        List<Task> children = getChildTasks(ancestorId);
        for (Task child : children) {
            if (child.getId() == descendantId) {
                return true;
            }
            if (isDescendant(child.getId(), descendantId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets all descendant task IDs of a given task.
     * 
     * @param taskId Task ID
     * @return List of descendant task IDs
     */
    public List<Integer> getDescendantTaskIds(int taskId) {
        List<Integer> descendants = new java.util.ArrayList<>();
        collectDescendants(taskId, descendants);
        return descendants;
    }

    private void collectDescendants(int taskId, List<Integer> descendants) {
        List<Task> children = getChildTasks(taskId);
        for (Task child : children) {
            descendants.add(child.getId());
            collectDescendants(child.getId(), descendants);
        }
    }
}
