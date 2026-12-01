package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.database.DailyPlanRepository;
import com.minitask.models.DailyPlanItem;
import com.minitask.models.Task;
import com.minitask.models.TaskState;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Business logic service for daily planning operations.
 * Handles manual curation of daily task assignments with no automatic rollover.
 */
public class DailyPlanService {
    
    private final DailyPlanRepository dailyPlanRepository;
    private final TaskService taskService;
    private final SimpleDateFormat dateFormat;

    public DailyPlanService(DailyPlanRepository dailyPlanRepository, TaskService taskService) {
        this.dailyPlanRepository = dailyPlanRepository;
        this.taskService = taskService;
        this.dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        this.dateFormat.setTimeZone(TimeZone.getDefault());
    }

    /**
     * Gets today's date in ISO 8601 format (YYYY-MM-DD).
     * 
     * @return Today's date string
     */
    @NonNull
    public String getTodayDate() {
        return taskService.getTodayDate();
    }

    /**
     * Gets tomorrow's date in ISO 8601 format (YYYY-MM-DD).
     * 
     * @return Tomorrow's date string
     */
    @NonNull
    public String getTomorrowDate() {
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.add(Calendar.DAY_OF_YEAR, 1);
        dateFormat.setTimeZone(TimeZone.getDefault());
        return dateFormat.format(cal.getTime());
    }

    /** Resolves an assignment independently from the underlying task's other plans. */
    public TaskState getAssignmentState(Task task, String planDate) {
        TaskState taskState = taskService.getTaskState(task);
        if (taskState != TaskState.OPEN) return taskState;
        return planDate.compareTo(taskService.getTodayDate()) < 0
                ? TaskState.EXPIRED : TaskState.OPEN;
    }

    /** Resolves a manual assignment's status as it stood on the selected calendar date. */
    public TaskState getAssignmentStateOn(Task task, String planDate, String selectedDate) {
        TaskState taskState = taskService.getTaskStateOn(task, selectedDate);
        if (taskState != TaskState.OPEN) return taskState;
        return planDate.compareTo(selectedDate) < 0 ? TaskState.EXPIRED : TaskState.OPEN;
    }

    /**
     * Creates a new task and assigns it to a specific date.
     * This is for daily-only tasks (isLongTerm = false).
     * 
     * @param title Task title
     * @param planDate Date to assign the task to
     * @param notes Task notes (optional)
     * @param dueDate Due date (optional)
     * @return The created task
     * @throws IllegalArgumentException if title is empty or date format is invalid
     */
    @NonNull
    public Task createTaskForDate(@NonNull String title, @NonNull String planDate,
                                  @Nullable String notes, @Nullable String dueDate) {
        if (title.trim().isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be empty");
        }
        if (!isValidDateFormat(planDate)) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }

        Task[] created = new Task[1];
        dailyPlanRepository.runInTransaction(() -> {
            Task task = taskService.createTask(title, null, notes, dueDate, false);
            dailyPlanRepository.createDailyPlanItem(task.getId(), planDate);
            created[0] = task;
        });
        return created[0];
    }

    /**
     * Assigns an existing task to a specific date.
     * 
     * @param taskId Task ID to assign
     * @param planDate Date to assign the task to
     * @return true if assigned successfully, false if already assigned or task not found
     */
    public boolean addExistingTask(int taskId, @NonNull String planDate) {
        if (!isValidDateFormat(planDate)) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }

        // Check if task exists
        Task task = taskService.getTaskById(taskId);
        if (task == null) {
            return false;
        }

        // Check if already assigned
        if (dailyPlanRepository.isTaskAssignedToDate(taskId, planDate)) {
            return false;
        }

        dailyPlanRepository.createDailyPlanItem(taskId, planDate);
        return true;
    }

    /**
     * Removes a task from a specific daily plan.
     * The task itself is not deleted, only the assignment is removed.
     * 
     * @param taskId Task ID to remove from the plan
     * @param planDate Date from which to remove the task
     * @return true if removed successfully, false otherwise
     */
    public boolean removeTaskFromDate(int taskId, @NonNull String planDate) {
        if (!isValidDateFormat(planDate)) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }
        return dailyPlanRepository.removeTaskFromDate(taskId, planDate);
    }

    /**
     * Retrieves all tasks assigned to a specific date.
     * Tasks are returned in their manual ordering.
     * 
     * @param planDate Date to get tasks for
     * @return List of tasks in the plan for that date
     */
    @NonNull
    public List<Task> getTasksForDate(@NonNull String planDate) {
        if (!isValidDateFormat(planDate)) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }

        List<DailyPlanItem> items = dailyPlanRepository.getDailyPlanItemsForDate(planDate);
        List<Task> tasks = new ArrayList<>();

        for (DailyPlanItem item : items) {
            Task task = taskService.getTaskById(item.getTaskId());
            if (task != null) {
                tasks.add(task);
            }
        }

        return tasks;
    }

    /**
     * Retrieves all tasks assigned to today.
     * 
     * @return List of tasks for today
     */
    @NonNull
    public List<Task> getTodayTasks() {
        return getTasksForDate(getTodayDate());
    }

    /**
     * Retrieves all tasks assigned to tomorrow.
     * 
     * @return List of tasks for tomorrow
     */
    @NonNull
    public List<Task> getTomorrowTasks() {
        return getTasksForDate(getTomorrowDate());
    }

    /**
     * Reorders tasks in a daily plan.
     * 
     * @param planDate Date whose plan to reorder
     * @param taskIds Ordered list of task IDs (must contain all tasks in the plan)
     * @return true if reordered successfully, false otherwise
     */
    public boolean reorderTasksInDate(@NonNull String planDate, @NonNull List<Integer> taskIds) {
        if (!isValidDateFormat(planDate)) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format");
        }
        return dailyPlanRepository.reorderDailyPlan(planDate, taskIds);
    }

    /**
     * Checks if a task is assigned to a specific date.
     * 
     * @param taskId Task ID
     * @param planDate Date to check
     * @return true if assigned, false otherwise
     */
    public boolean isTaskAssignedToDate(int taskId, @NonNull String planDate) {
        return dailyPlanRepository.isTaskAssignedToDate(taskId, planDate);
    }

    /**
     * Gets all dates that have daily plans.
     * 
     * @return List of plan dates
     */
    @NonNull
    public List<String> getAllPlanDates() {
        return dailyPlanRepository.getAllPlanDates();
    }

    /**
     * Validates that a date string is in the correct ISO 8601 format (YYYY-MM-DD).
     * 
     * @param dateString Date string to validate
     * @return true if valid format, false otherwise
     */
    private boolean isValidDateFormat(@NonNull String dateString) {
        try {
            dateFormat.setTimeZone(TimeZone.getDefault());
            Date date = dateFormat.parse(dateString);
            return dateString.equals(dateFormat.format(date));
        } catch (ParseException e) {
            return false;
        }
    }
}
