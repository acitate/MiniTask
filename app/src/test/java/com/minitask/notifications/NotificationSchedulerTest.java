package com.minitask.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.minitask.models.Task;
import com.minitask.notifications.AlarmScheduler.Kind;
import com.minitask.testing.FakeAlarmScheduler;
import com.minitask.testing.FakeNotifier;
import com.minitask.testing.FakeSharedPreferences;
import com.minitask.testing.FixedClock;
import com.minitask.testing.TestData;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

public class NotificationSchedulerTest {
    private static final String ZONE = "Europe/Berlin";

    private FixedClock clock;
    private TestData data;
    private FakeSharedPreferences store;
    private NotificationPreferences prefs;
    private FakeAlarmScheduler alarms;
    private FakeNotifier notifier;
    private NotificationScheduler scheduler;

    @Before
    public void setUp() {
        clock = new FixedClock(ZONE, 2025, 5, 12, 8, 0); // Monday 08:00 local
        data = new TestData(clock::today);
        store = new FakeSharedPreferences();
        prefs = new NotificationPreferences(store);
        alarms = new FakeAlarmScheduler();
        notifier = new FakeNotifier();
        scheduler = new NotificationScheduler(data.tasks, data.plans, prefs, alarms, notifier, clock);
    }

    // ---- Deadline reminders -------------------------------------------------------------

    @Test
    public void deadlineReminderIsScheduledDayBeforeAtDefaultNineLocal() {
        data.tasks.createTask("Compiler project", null, null, "2025-05-15", true);

        scheduler.reconcile();

        FakeAlarmScheduler.Alarm alarm = alarms.get(Kind.DEADLINE);
        assertNotNull(alarm);
        assertEquals("2025-05-14", alarm.reminderDate);
        assertEquals(clock.at("2025-05-14", 9 * 60), alarm.at);
    }

    @Test
    public void earliestUpcomingDeadlineWinsAndConfiguredTimeIsUsed() {
        prefs.setDeadlineTime(7 * 60 + 30);
        data.tasks.createTask("Later", null, null, "2025-05-20", true);
        data.tasks.createTask("Sooner", null, null, "2025-05-14", false);

        scheduler.reconcile();

        assertEquals(clock.at("2025-05-13", 7 * 60 + 30), alarms.get(Kind.DEADLINE).at);
    }

    @Test
    public void completedTasksGetNoReminder() {
        Task task = data.tasks.createTask("Done", null, null, "2025-05-15", true);
        data.tasks.setTaskCompleted(task.getId(), true);

        scheduler.reconcile();

        assertNull(alarms.get(Kind.DEADLINE));
    }

    @Test
    public void expiredTasksGetNoReminder() {
        data.tasks.createTask("Missed", null, null, "2025-05-10", true);

        scheduler.reconcile();

        assertNull(alarms.get(Kind.DEADLINE));
        assertTrue(scheduler.onDeadlineAlarm("2025-05-09").isEmpty());
    }

    @Test
    public void completingTaskCancelsPendingAndShownReminder() {
        Task task = data.tasks.createTask("Report", null, null, "2025-05-13", true);
        scheduler.reconcile();
        assertNotNull(alarms.get(Kind.DEADLINE));

        clock.set(2025, 5, 12, 9, 5);
        assertEquals(1, scheduler.onDeadlineAlarm("2025-05-12").size());
        assertTrue(notifier.deadlineReminders.containsKey(task.getId()));

        data.tasks.setTaskCompleted(task.getId(), true);
        scheduler.reconcile();

        assertFalse(notifier.deadlineReminders.containsKey(task.getId()));
        assertNull(alarms.get(Kind.DEADLINE));
    }

    @Test
    public void changingDeadlineReschedulesReminder() {
        Task task = data.tasks.createTask("Essay", null, null, "2025-05-15", true);
        scheduler.reconcile();
        assertEquals("2025-05-14", alarms.get(Kind.DEADLINE).reminderDate);

        data.tasks.updateTaskDetails(task.getId(), "Essay", null, "2025-05-22");
        scheduler.reconcile();

        assertEquals("2025-05-21", alarms.get(Kind.DEADLINE).reminderDate);
        assertEquals(clock.at("2025-05-21", 9 * 60), alarms.get(Kind.DEADLINE).at);
    }

    @Test
    public void removingDeadlineCancelsReminder() {
        Task task = data.tasks.createTask("Essay", null, null, "2025-05-13", true);
        scheduler.reconcile();
        clock.set(2025, 5, 12, 9, 1);
        scheduler.onDeadlineAlarm("2025-05-12");
        data.tasks.createTask("Other", null, null, "2025-05-20", true);

        data.tasks.updateTaskDetails(task.getId(), "Essay", null, null);
        scheduler.reconcile();

        assertFalse(notifier.deadlineReminders.containsKey(task.getId()));
        assertEquals("2025-05-19", alarms.get(Kind.DEADLINE).reminderDate);
    }

    @Test
    public void reminderTimeAlreadyPassedIsSkippedNotSentLate() {
        clock.set(2025, 5, 12, 10, 0); // after 09:00
        data.tasks.createTask("Due tomorrow", null, null, "2025-05-13", true);

        scheduler.reconcile();

        assertNull(alarms.get(Kind.DEADLINE));
        assertEquals(0, notifier.deadlinePosts);
    }

    @Test
    public void lateAlarmDeliveryOnLaterDayIsDropped() {
        data.tasks.createTask("Due", null, null, "2025-05-13", true);
        clock.set(2025, 5, 13, 0, 30); // delivered after the reminder day ended

        assertTrue(scheduler.onDeadlineAlarm("2025-05-12").isEmpty());
        assertEquals(0, notifier.deadlinePosts);
    }

    @Test
    public void duplicateAlarmDeliveryDoesNotRepeatReminder() {
        data.tasks.createTask("Due", null, null, "2025-05-13", true);
        clock.set(2025, 5, 12, 9, 0);

        assertEquals(1, scheduler.onDeadlineAlarm("2025-05-12").size());
        assertTrue(scheduler.onDeadlineAlarm("2025-05-12").isEmpty());
        assertEquals(1, notifier.deadlinePosts);
        // The delivered date is not rescheduled either.
        assertNull(alarms.get(Kind.DEADLINE));
    }

    @Test
    public void disablingDeadlineRemindersCancelsPendingAndShown() {
        data.tasks.createTask("Due", null, null, "2025-05-13", true);
        data.tasks.createTask("Later", null, null, "2025-05-30", true);
        clock.set(2025, 5, 12, 9, 0);
        scheduler.onDeadlineAlarm("2025-05-12");
        assertNotNull(alarms.get(Kind.DEADLINE));

        prefs.setDeadlineEnabled(false);
        scheduler.reconcile();

        assertNull(alarms.get(Kind.DEADLINE));
        assertTrue(notifier.deadlineReminders.isEmpty());

        prefs.setDeadlineEnabled(true);
        scheduler.reconcile();
        assertEquals("2025-05-29", alarms.get(Kind.DEADLINE).reminderDate);
    }

    @Test
    public void deadlineRemindersIgnoreDailyAssignments() {
        Task planned = data.tasks.createTask("Planned only", null, null, null, true);
        data.plans.assignToDate(planned.getId(), "2025-05-13");

        scheduler.reconcile();

        assertNull(alarms.get(Kind.DEADLINE));
    }

    // ---- Daily-plan reminders -----------------------------------------------------------

    @Test
    public void planRemindersAreOffByDefault() {
        Task task = data.tasks.createTask("Gym", null, null, null, true);
        data.plans.assignToDate(task.getId(), "2025-05-13");

        scheduler.reconcile();

        assertNull(alarms.get(Kind.DAILY_PLAN));
    }

    @Test
    public void planRemindersUseAssignmentsNotDeadlines() {
        prefs.setPlanEnabled(true);
        data.tasks.createTask("Deadline only", null, null, "2025-05-13", true);
        scheduler.reconcile();
        assertNull(alarms.get(Kind.DAILY_PLAN));

        Task planned = data.tasks.createTask("Planned", null, null, null, true);
        data.plans.assignToDate(planned.getId(), "2025-05-14");
        scheduler.reconcile();

        assertEquals("2025-05-13", alarms.get(Kind.DAILY_PLAN).reminderDate);
        assertEquals(clock.at("2025-05-13", 20 * 60), alarms.get(Kind.DAILY_PLAN).at);
    }

    @Test
    public void planReminderListsOnlyIncompleteStillPlannedTasks() {
        prefs.setPlanEnabled(true);
        Task keep = data.tasks.createTask("Keep", null, null, null, true);
        Task done = data.tasks.createTask("Done", null, null, null, true);
        Task removed = data.tasks.createTask("Removed", null, null, null, true);
        for (Task t : new Task[]{keep, done, removed}) data.plans.assignToDate(t.getId(), "2025-05-13");
        data.tasks.setTaskCompleted(done.getId(), true);
        data.plans.removeTaskFromDate(removed.getId(), "2025-05-13");

        clock.set(2025, 5, 12, 20, 0);
        List<Task> reminded = scheduler.onPlanAlarm("2025-05-12");

        assertEquals(1, reminded.size());
        assertEquals(keep.getId(), reminded.get(0).getId());
        assertEquals("2025-05-13", notifier.planReminderDate);
        // No duplicate when the same alarm is delivered again.
        assertTrue(scheduler.onPlanAlarm("2025-05-12").isEmpty());
        assertEquals(1, notifier.planPosts);
    }

    @Test
    public void disablingPlanRemindersCancelsPendingAndShown() {
        prefs.setPlanEnabled(true);
        Task task = data.tasks.createTask("Gym", null, null, null, true);
        data.plans.assignToDate(task.getId(), "2025-05-13");
        data.plans.assignToDate(task.getId(), "2025-05-15");
        clock.set(2025, 5, 12, 20, 0);
        scheduler.onPlanAlarm("2025-05-12");
        assertNotNull(alarms.get(Kind.DAILY_PLAN));
        assertNotNull(notifier.planReminderTasks);

        prefs.setPlanEnabled(false);
        scheduler.reconcile();

        assertNull(alarms.get(Kind.DAILY_PLAN));
        assertNull(notifier.planReminderTasks);
    }

    @Test
    public void shownPlanReminderFollowsLaterPlanChangesAndExpires() {
        prefs.setPlanEnabled(true);
        Task a = data.tasks.createTask("A", null, null, null, true);
        Task b = data.tasks.createTask("B", null, null, null, true);
        data.plans.assignToDate(a.getId(), "2025-05-13");
        data.plans.assignToDate(b.getId(), "2025-05-13");
        clock.set(2025, 5, 12, 20, 0);
        scheduler.onPlanAlarm("2025-05-12");
        assertEquals(2, notifier.planReminderTasks.size());

        data.plans.removeTaskFromDate(a.getId(), "2025-05-13");
        scheduler.reconcile();
        assertEquals(1, notifier.planReminderTasks.size());
        assertEquals(1, notifier.planPosts); // refreshed in place, not re-alerted

        clock.set(2025, 5, 14, 7, 0);
        scheduler.reconcile();
        assertNull(notifier.planReminderTasks);
    }

    @Test
    public void unparseableStoredDateDoesNotBreakScheduling() {
        data.tasks.createTask("Bad date", null, null, "2025-02-30", true);
        data.tasks.createTask("Good", null, null, "2025-05-20", true);

        scheduler.reconcile();

        assertEquals("2025-05-19", alarms.get(Kind.DEADLINE).reminderDate);
    }

    // ---- Persistent summary -------------------------------------------------------------

    @Test
    public void persistentSummaryIsOffByDefault() {
        data.plans.createTaskOnPlan("Today", "2025-05-12");
        scheduler.reconcile();
        assertNull(notifier.todaySummary);
    }

    @Test
    public void persistentSummaryTracksTaskChanges() {
        prefs.setPersistentEnabled(true);
        Task a = data.plans.createTaskOnPlan("Study compiler design", "2025-05-12");
        data.plans.createTaskOnPlan("Finish assignment", "2025-05-12");
        data.plans.createTaskOnPlan("Tomorrow", "2025-05-13");

        scheduler.reconcile();
        assertEquals(2, notifier.todaySummary.size());

        data.tasks.setTaskCompleted(a.getId(), true);
        scheduler.reconcile();
        assertEquals(1, notifier.todaySummary.size());
        assertEquals("Finish assignment", notifier.todaySummary.get(0).getTitle());

        data.plans.removeTaskFromDate(notifier.todaySummary.get(0).getId(), "2025-05-12");
        scheduler.reconcile();
        assertTrue(notifier.todaySummary.isEmpty());

        prefs.setPersistentEnabled(false);
        scheduler.reconcile();
        assertNull(notifier.todaySummary);
    }

    @Test
    public void dismissedSummaryIsNotRepostedUntilContentChanges() {
        prefs.setPersistentEnabled(true);
        data.plans.createTaskOnPlan("One", "2025-05-12");
        scheduler.reconcile();
        scheduler.onPersistentDismissed(notifier.todaySignature);
        int posts = notifier.todayPosts;

        scheduler.reconcile();
        assertEquals(posts, notifier.todayPosts);

        data.plans.createTaskOnPlan("Two", "2025-05-12");
        scheduler.reconcile();
        assertEquals(posts + 1, notifier.todayPosts);
    }

    // ---- Date, timezone, and persistence ------------------------------------------------

    @Test
    public void dateChangeRollsSummaryAndSchedulesNextMidnight() {
        prefs.setPersistentEnabled(true);
        data.plans.createTaskOnPlan("Monday", "2025-05-12");
        data.plans.createTaskOnPlan("Tuesday", "2025-05-13");
        scheduler.reconcile();
        assertEquals(clock.at("2025-05-13", 0), alarms.get(Kind.DAY_CHANGE).at);
        assertEquals("Monday", notifier.todaySummary.get(0).getTitle());

        clock.set(2025, 5, 13, 0, 1);
        scheduler.reconcile();

        assertEquals("Tuesday", notifier.todaySummary.get(0).getTitle());
        assertEquals(clock.at("2025-05-14", 0), alarms.get(Kind.DAY_CHANGE).at);
    }

    @Test
    public void timezoneChangeKeepsLocalReminderTime() {
        data.tasks.createTask("Due", null, null, "2025-05-20", true);
        scheduler.reconcile();
        long berlin = alarms.get(Kind.DEADLINE).at;

        long now = clock.now();
        clock.setZone("America/New_York");
        clock.set(2025, 5, 12, 2, 0); // same instant region, new local zone
        assertTrue(Math.abs(clock.now() - now) < 24 * 3600_000L);
        scheduler.reconcile();

        long newYork = alarms.get(Kind.DEADLINE).at;
        assertEquals(clock.at("2025-05-19", 9 * 60), newYork);
        assertEquals(6 * 3600_000L, newYork - berlin);
    }

    @Test
    public void reminderTimeHandlesDaylightSavingTransition() {
        clock.set(2025, 3, 28, 12, 0);
        data.tasks.createTask("After DST", null, null, "2025-03-31", true);

        scheduler.reconcile();

        // 2025-03-30 is the spring-forward day in Berlin; 09:00 is still 09:00 local (UTC+2).
        assertEquals("2025-03-30", alarms.get(Kind.DEADLINE).reminderDate);
        java.util.Calendar cal = java.util.Calendar.getInstance(clock.zone());
        cal.setTimeInMillis(alarms.get(Kind.DEADLINE).at);
        assertEquals(9, cal.get(java.util.Calendar.HOUR_OF_DAY));
    }

    @Test
    public void preferencesUseDefaultsAndPersistAcrossRestart() {
        assertFalse(prefs.isPersistentEnabled());
        assertTrue(prefs.isDeadlineEnabled());
        assertFalse(prefs.isPlanEnabled());
        assertEquals(9 * 60, prefs.getDeadlineTime());
        assertEquals(20 * 60, prefs.getPlanTime());

        prefs.setPersistentEnabled(true);
        prefs.setDeadlineEnabled(false);
        prefs.setPlanEnabled(true);
        prefs.setDeadlineTime(8 * 60 + 15);
        prefs.setPlanTime(21 * 60 + 45);

        NotificationPreferences restarted = new NotificationPreferences(store);
        assertTrue(restarted.isPersistentEnabled());
        assertFalse(restarted.isDeadlineEnabled());
        assertTrue(restarted.isPlanEnabled());
        assertEquals("08:15", NotificationPreferences.formatTime(restarted.getDeadlineTime()));
        assertEquals("21:45", NotificationPreferences.formatTime(restarted.getPlanTime()));
    }

    @Test
    public void reconcileIsIdempotent() {
        data.tasks.createTask("Due", null, null, "2025-05-15", true);
        scheduler.reconcile();
        scheduler.reconcile();
        scheduler.reconcile();

        assertEquals(2, alarms.pending.size()); // DEADLINE + DAY_CHANGE, one each
        assertEquals(0, notifier.deadlinePosts);
    }
}
