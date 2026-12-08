package com.minitask.testing;

import com.minitask.models.Task;
import com.minitask.notifications.Notifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Mirrors what would currently be visible in the notification shade. */
public class FakeNotifier implements Notifier {
    public List<Task> todaySummary;
    public String todaySignature;
    public int todayPosts;
    public final Map<Integer, Task> deadlineReminders = new LinkedHashMap<>();
    public int deadlinePosts;
    public String planReminderDate;
    public List<Task> planReminderTasks;
    public int planPosts;

    @Override public void showTodaySummary(List<Task> open, String signature) {
        todaySummary = new ArrayList<>(open);
        todaySignature = signature;
        todayPosts++;
    }
    @Override public void cancelTodaySummary() { todaySummary = null; todaySignature = null; }
    @Override public void showDeadlineReminder(Task task) { deadlineReminders.put(task.getId(), task); deadlinePosts++; }
    @Override public void cancelDeadlineReminder(int taskId) { deadlineReminders.remove(taskId); }
    @Override public Set<Integer> activeDeadlineReminders() { return new TreeSet<>(deadlineReminders.keySet()); }
    @Override public void showPlanReminder(String date, List<Task> tasks) {
        planReminderDate = date;
        planReminderTasks = new ArrayList<>(tasks);
        planPosts++;
    }
    @Override public void updatePlanReminder(String date, List<Task> tasks) {
        planReminderDate = date;
        planReminderTasks = new ArrayList<>(tasks);
    }
    @Override public boolean isPlanReminderShowing() { return planReminderTasks != null; }
    @Override public void cancelPlanReminder() { planReminderDate = null; planReminderTasks = null; }
}
