package com.minitask.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/** One recorded completion change of a task, as stored in {@code task_state_history}. */
public class TaskStateChange {
    private final int taskId;
    private final boolean completed;
    private final String changedAt;

    public TaskStateChange(int taskId, boolean completed, @NonNull String changedAt) {
        this.taskId = taskId;
        this.completed = completed;
        this.changedAt = changedAt;
    }

    public int getTaskId() { return taskId; }
    public boolean isCompleted() { return completed; }
    /** UTC timestamp in {@code yyyy-MM-dd'T'HH:mm:ss'Z'} form. */
    @NonNull
    public String getChangedAt() { return changedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskStateChange that = (TaskStateChange) o;
        return taskId == that.taskId && completed == that.completed
                && changedAt.equals(that.changedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, completed, changedAt);
    }

    @NonNull
    @Override
    public String toString() {
        return "TaskStateChange{taskId=" + taskId + ", completed=" + completed
                + ", changedAt='" + changedAt + "'}";
    }
}
