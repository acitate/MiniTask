package com.minitask.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A single persistent task, optionally nested under another task.
 * This is an immutable domain model representing task data.
 */
public class Task {
    private final int id;
    private final Integer parentId;
    private final String title;
    private final String notes;
    private final boolean isLongTerm;
    private final String dueDate;
    private final boolean isCompleted;
    private final String createdAt;
    private final String updatedAt;
    private final String addedAt;
    private final String completedAt;

    public Task(int id, Integer parentId, String title, String notes, 
                boolean isLongTerm, String dueDate, boolean isCompleted,
                String createdAt, String updatedAt) {
        this(id, parentId, title, notes, isLongTerm, dueDate, isCompleted,
                createdAt, updatedAt, createdAt, null);
    }

    public Task(int id, Integer parentId, String title, String notes,
                boolean isLongTerm, String dueDate, boolean isCompleted,
                String createdAt, String updatedAt, String addedAt, String completedAt) {
        this.id = id;
        this.parentId = parentId;
        this.title = title;
        this.notes = notes;
        this.isLongTerm = isLongTerm;
        this.dueDate = dueDate;
        this.isCompleted = isCompleted;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.addedAt = addedAt;
        this.completedAt = completedAt;
    }

    public int getId() { return id; }
    public Integer getParentId() { return parentId; }
    public String getTitle() { return title; }
    public String getNotes() { return notes; }
    public boolean isLongTerm() { return isLongTerm; }
    public String getDueDate() { return dueDate; }
    public boolean isCompleted() { return isCompleted; }
    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public String getAddedAt() { return addedAt; }
    public String getCompletedAt() { return completedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Task task = (Task) o;
        return id == task.id &&
                isLongTerm == task.isLongTerm &&
                isCompleted == task.isCompleted &&
                Objects.equals(parentId, task.parentId) &&
                Objects.equals(title, task.title) &&
                Objects.equals(notes, task.notes) &&
                Objects.equals(dueDate, task.dueDate) &&
                Objects.equals(createdAt, task.createdAt) &&
                Objects.equals(updatedAt, task.updatedAt) &&
                Objects.equals(addedAt, task.addedAt) &&
                Objects.equals(completedAt, task.completedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, parentId, title, notes, isLongTerm, dueDate, 
                          isCompleted, createdAt, updatedAt, addedAt, completedAt);
    }

    @NonNull
    @Override
    public String toString() {
        return "Task{" +
                "id=" + id +
                ", parentId=" + parentId +
                ", title='" + title + '\'' +
                ", notes='" + notes + '\'' +
                ", isLongTerm=" + isLongTerm +
                ", dueDate='" + dueDate + '\'' +
                ", isCompleted=" + isCompleted +
                ", createdAt='" + createdAt + '\'' +
                ", updatedAt='" + updatedAt + '\'' +
                ", addedAt='" + addedAt + '\'' +
                ", completedAt='" + completedAt + '\'' +
                '}';
    }
}
