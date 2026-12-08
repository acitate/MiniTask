package com.minitask.notifications;

import androidx.annotation.NonNull;

import com.minitask.models.Task;

import java.util.List;
import java.util.Set;

/** Abstraction over the system notification APIs so scheduling logic stays testable. */
public interface Notifier {

    /** Posts or updates the ongoing summary of today's open tasks. */
    void showTodaySummary(@NonNull List<Task> openTasks, @NonNull String signature);

    void cancelTodaySummary();

    void showDeadlineReminder(@NonNull Task task);

    void cancelDeadlineReminder(int taskId);

    /** Task ids whose deadline reminder notification is currently showing. */
    @NonNull Set<Integer> activeDeadlineReminders();

    void showPlanReminder(@NonNull String planDate, @NonNull List<Task> tasks);

    /** Silently refreshes a plan reminder that is already showing. */
    void updatePlanReminder(@NonNull String planDate, @NonNull List<Task> tasks);

    boolean isPlanReminderShowing();

    void cancelPlanReminder();
}
