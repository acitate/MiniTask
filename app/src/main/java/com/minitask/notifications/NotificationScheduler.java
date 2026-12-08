package com.minitask.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskOverviewService;
import com.minitask.services.TaskService;

import java.util.ArrayList;
import java.util.List;

/**
 * Reconciles notifications and pending alarms against the database. This is the only place
 * that decides what to schedule; Android components just call {@link #reconcile()} or forward
 * alarm deliveries.
 *
 * <p>Deadline and daily-plan reminders are independent: deadline reminders read task due
 * dates only, and daily-plan reminders read manual assignments only.
 */
public class NotificationScheduler {

    /** A computed future alarm. */
    public static final class Plan {
        public final long triggerAt;
        public final String reminderDate;

        Plan(long triggerAt, String reminderDate) {
            this.triggerAt = triggerAt;
            this.reminderDate = reminderDate;
        }
    }

    private final TaskService taskService;
    private final DailyPlanService planService;
    private final TaskOverviewService overview;
    private final NotificationPreferences prefs;
    private final AlarmScheduler alarms;
    private final Notifier notifier;
    private final ReminderClock clock;

    public NotificationScheduler(@NonNull TaskService taskService, @NonNull DailyPlanService planService,
                                 @NonNull NotificationPreferences prefs, @NonNull AlarmScheduler alarms,
                                 @NonNull Notifier notifier, @NonNull ReminderClock clock) {
        this.taskService = taskService;
        this.planService = planService;
        this.overview = new TaskOverviewService(taskService, planService);
        this.prefs = prefs;
        this.alarms = alarms;
        this.notifier = notifier;
        this.clock = clock;
    }

    /** Brings every notification category in line with current data and preferences. */
    public void reconcile() {
        reconcilePersistent();
        reconcileDeadlines();
        reconcilePlanReminders();
        alarms.schedule(AlarmScheduler.Kind.DAY_CHANGE, clock.nextMidnight(), null);
    }

    // ---- Persistent summary -------------------------------------------------------------

    private void reconcilePersistent() {
        if (!prefs.isPersistentEnabled()) {
            notifier.cancelTodaySummary();
            return;
        }
        String today = clock.today();
        List<Task> open = overview.getOpenTasksForDate(today);
        String signature = todaySignature(today, open);
        // Respect a swipe-away of this exact content; new content updates the notification.
        if (signature.equals(prefs.getDismissedPersistentSignature())) return;
        notifier.showTodaySummary(open, signature);
    }

    @NonNull
    static String todaySignature(@NonNull String date, @NonNull List<Task> open) {
        StringBuilder sb = new StringBuilder(date);
        for (Task task : open) sb.append('|').append(task.getId()).append(':').append(task.getTitle());
        return sb.toString();
    }

    /** Called when the user swipes away the summary (possible on Android 14+). */
    public void onPersistentDismissed(@NonNull String signature) {
        prefs.setDismissedPersistentSignature(signature);
    }

    // ---- Deadline reminders -------------------------------------------------------------

    private void reconcileDeadlines() {
        if (!prefs.isDeadlineEnabled()) {
            alarms.cancel(AlarmScheduler.Kind.DEADLINE);
            for (int id : notifier.activeDeadlineReminders()) notifier.cancelDeadlineReminder(id);
            return;
        }
        String today = clock.today();
        String tomorrow = clock.addDays(today, 1);
        for (int id : notifier.activeDeadlineReminders()) {
            Task task = taskService.getTaskById(id);
            boolean stillDue = task != null && isRemindable(task)
                    && task.getDueDate().compareTo(today) >= 0
                    && task.getDueDate().compareTo(tomorrow) <= 0;
            if (!stillDue) notifier.cancelDeadlineReminder(id);
        }
        Plan next = nextDeadlineReminder();
        if (next == null) alarms.cancel(AlarmScheduler.Kind.DEADLINE);
        else alarms.schedule(AlarmScheduler.Kind.DEADLINE, next.triggerAt, next.reminderDate);
    }

    /**
     * Earliest future reminder: the day before an open task's deadline at the configured
     * time. Reminder times that already passed are skipped rather than sent late.
     */
    @Nullable
    public Plan nextDeadlineReminder() {
        long now = clock.now();
        String delivered = prefs.getLastDeadlineReminderDate();
        int time = prefs.getDeadlineTime();
        Plan best = null;
        for (Task task : taskService.getAllTasks()) {
            if (!isRemindable(task)) continue;
            String reminderDate = shiftOrNull(task.getDueDate(), -1);
            if (reminderDate == null) continue;
            if (reminderDate.compareTo(delivered) <= 0) continue;
            long at = clock.at(reminderDate, time);
            if (at <= now) continue;
            if (best == null || at < best.triggerAt) best = new Plan(at, reminderDate);
        }
        return best;
    }

    /** Delivers reminders for deadlines on the day after {@code reminderDate}. */
    @NonNull
    public List<Task> onDeadlineAlarm(@NonNull String reminderDate) {
        List<Task> reminded = new ArrayList<>();
        if (prefs.isDeadlineEnabled()
                && reminderDate.compareTo(prefs.getLastDeadlineReminderDate()) > 0
                && reminderDate.equals(clock.today())) {
            prefs.setLastDeadlineReminderDate(reminderDate);
            String due = clock.addDays(reminderDate, 1);
            for (Task task : taskService.getAllTasks()) {
                if (isRemindable(task) && due.equals(task.getDueDate())) {
                    notifier.showDeadlineReminder(task);
                    reminded.add(task);
                }
            }
        }
        reconcile();
        return reminded;
    }

    /** Shifts a stored yyyy-MM-dd date, or returns null for an unparseable value. */
    @Nullable
    private String shiftOrNull(@Nullable String date, int days) {
        if (date == null || date.isEmpty()) return null;
        try {
            return clock.addDays(date, days);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isRemindable(Task task) {
        return task.getDueDate() != null && !task.isCompleted()
                && taskService.getTaskState(task) == TaskState.OPEN;
    }

    // ---- Daily-plan reminders -----------------------------------------------------------

    private void reconcilePlanReminders() {
        if (!prefs.isPlanEnabled()) {
            alarms.cancel(AlarmScheduler.Kind.DAILY_PLAN);
            notifier.cancelPlanReminder();
            return;
        }
        refreshShownPlanReminder();
        Plan next = nextPlanReminder();
        if (next == null) alarms.cancel(AlarmScheduler.Kind.DAILY_PLAN);
        else alarms.schedule(AlarmScheduler.Kind.DAILY_PLAN, next.triggerAt, next.reminderDate);
    }

    /**
     * Keeps an already-shown plan reminder truthful: tasks removed from the plan or
     * completed since it was posted disappear, and it is withdrawn once its day has passed.
     */
    private void refreshShownPlanReminder() {
        if (!notifier.isPlanReminderShowing()) return;
        String shownDate = shiftOrNull(prefs.getLastPlanReminderDate(), 1);
        if (shownDate == null || shownDate.compareTo(clock.today()) < 0) {
            notifier.cancelPlanReminder();
            return;
        }
        List<Task> open = overview.getOpenTasksForDate(shownDate);
        if (open.isEmpty()) notifier.cancelPlanReminder();
        else notifier.updatePlanReminder(shownDate, open);
    }

    /** Earliest future evening-before reminder for a date that has open planned tasks. */
    @Nullable
    public Plan nextPlanReminder() {
        long now = clock.now();
        String today = clock.today();
        String delivered = prefs.getLastPlanReminderDate();
        int time = prefs.getPlanTime();
        Plan best = null;
        for (String planDate : planService.getAllPlanDates()) {
            if (planDate.compareTo(today) <= 0) continue;
            String reminderDate = shiftOrNull(planDate, -1);
            if (reminderDate == null) continue;
            if (reminderDate.compareTo(delivered) <= 0) continue;
            long at = clock.at(reminderDate, time);
            if (at <= now || (best != null && at >= best.triggerAt)) continue;
            if (overview.getOpenTasksForDate(planDate).isEmpty()) continue;
            best = new Plan(at, reminderDate);
        }
        return best;
    }

    /** Delivers the reminder for tasks planned on the day after {@code reminderDate}. */
    @NonNull
    public List<Task> onPlanAlarm(@NonNull String reminderDate) {
        List<Task> tasks = new ArrayList<>();
        if (prefs.isPlanEnabled()
                && reminderDate.compareTo(prefs.getLastPlanReminderDate()) > 0
                && reminderDate.equals(clock.today())) {
            prefs.setLastPlanReminderDate(reminderDate);
            String planDate = clock.addDays(reminderDate, 1);
            tasks.addAll(overview.getOpenTasksForDate(planDate));
            if (!tasks.isEmpty()) notifier.showPlanReminder(planDate, tasks);
        }
        reconcile();
        return tasks;
    }
}
