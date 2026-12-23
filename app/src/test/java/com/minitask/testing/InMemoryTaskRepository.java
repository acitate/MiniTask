package com.minitask.testing;

import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.models.TaskStateChange;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** JVM-only TaskRepository with the same null-means-unchanged update semantics. */
public class InMemoryTaskRepository extends TaskRepository {
    private final Map<Integer, Task> tasks = new TreeMap<>();
    private final List<TaskStateChange> history = new ArrayList<>();
    private InMemoryDailyPlanRepository plans;
    private int nextId = 1;
    private String now;

    public InMemoryTaskRepository() {
        super(null);
    }

    /**
     * Sets the UTC timestamp used for later creates and updates, like the database's clock.
     * When unset, creates use 2024-01-01T10:00:00Z and updates 2024-01-01T11:00:00Z.
     */
    public void setNow(String utcTimestamp) {
        now = utcTimestamp;
    }

    /** Mirrors the ON DELETE CASCADE between tasks and daily plan items. */
    public void attachPlans(InMemoryDailyPlanRepository plans) {
        this.plans = plans;
    }

    @Override
    public Task createTask(String title, Integer parentId, String notes, String dueDate,
                           boolean isLongTerm, boolean isCompleted) {
        String now = this.now != null ? this.now : "2024-01-01T10:00:00Z";
        Task task = new Task(nextId++, parentId, title, notes, isLongTerm, dueDate, isCompleted,
                now, now, now, isCompleted ? now : null);
        tasks.put(task.getId(), task);
        history.add(new TaskStateChange(task.getId(), isCompleted, now));
        return task;
    }

    @Override public Task getTaskById(int taskId) { return tasks.get(taskId); }

    @Override public List<Task> getAllTasks() { return new ArrayList<>(tasks.values()); }

    @Override
    public List<Task> getLongTermTasks() {
        List<Task> result = new ArrayList<>();
        for (Task task : tasks.values()) if (task.isLongTerm()) result.add(task);
        return result;
    }

    @Override
    public List<Task> getChildTasks(int parentId) {
        List<Task> result = new ArrayList<>();
        for (Task task : tasks.values()) {
            if (task.getParentId() != null && task.getParentId() == parentId) result.add(task);
        }
        return result;
    }

    @Override
    public Task updateTask(int taskId, String title, String notes, Integer parentId,
                           String dueDate, Boolean isCompleted) {
        Task old = tasks.get(taskId);
        if (old == null) return null;
        boolean completed = isCompleted != null ? isCompleted : old.isCompleted();
        String now = this.now != null ? this.now : "2024-01-01T11:00:00Z";
        Task updated = new Task(old.getId(),
                parentId != null ? parentId : old.getParentId(),
                title != null ? title : old.getTitle(),
                notes != null ? notes : old.getNotes(),
                old.isLongTerm(),
                dueDate != null ? dueDate : old.getDueDate(),
                completed, old.getCreatedAt(), now, old.getAddedAt(),
                completed ? (old.isCompleted() && old.getCompletedAt() != null ? old.getCompletedAt() : now) : null);
        tasks.put(taskId, updated);
        if (completed != old.isCompleted()) history.add(new TaskStateChange(taskId, completed, now));
        return updated;
    }

    @Override
    public Task updateTaskDetails(int taskId, String title, String notes, String dueDate) {
        Task old = tasks.get(taskId);
        if (old == null) return null;
        Task updated = new Task(old.getId(), old.getParentId(), title,
                notes == null || notes.isEmpty() ? null : notes, old.isLongTerm(), dueDate,
                old.isCompleted(), old.getCreatedAt(), "2024-01-01T11:00:00Z", old.getAddedAt(),
                old.getCompletedAt());
        tasks.put(taskId, updated);
        return updated;
    }

    @Override
    public boolean deleteTask(int taskId) {
        if (tasks.remove(taskId) == null) return false;
        if (plans != null) plans.removeAllForTask(taskId);
        for (Task child : getChildTasks(taskId)) deleteTask(child.getId());
        return true;
    }

    @Override
    public Boolean getCompletionStateBefore(int taskId, String utcExclusive) {
        return null;
    }

    @Override
    public List<TaskStateChange> getStateHistory() {
        List<TaskStateChange> result = new ArrayList<>();
        for (TaskStateChange change : history) {
            if (tasks.containsKey(change.getTaskId())) result.add(change);
        }
        result.sort((a, b) -> a.getChangedAt().compareTo(b.getChangedAt()));
        return result;
    }
}
