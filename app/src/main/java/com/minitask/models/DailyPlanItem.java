package com.minitask.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A reference to a task in one calendar day's manually ordered plan.
 * This represents the assignment of a task to a specific date.
 */
public class DailyPlanItem {
    private final int id;
    private final int taskId;
    private final String planDate;
    private final int position;

    public DailyPlanItem(int id, int taskId, String planDate, int position) {
        this.id = id;
        this.taskId = taskId;
        this.planDate = planDate;
        this.position = position;
    }

    public int getId() { return id; }
    public int getTaskId() { return taskId; }
    public String getPlanDate() { return planDate; }
    public int getPosition() { return position; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DailyPlanItem that = (DailyPlanItem) o;
        return id == that.id &&
                taskId == that.taskId &&
                position == that.position &&
                Objects.equals(planDate, that.planDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, taskId, planDate, position);
    }

    @NonNull
    @Override
    public String toString() {
        return "DailyPlanItem{" +
                "id=" + id +
                ", taskId=" + taskId +
                ", planDate='" + planDate + '\'' +
                ", position=" + position +
                '}';
    }
}
