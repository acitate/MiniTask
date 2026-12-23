package com.minitask.services;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.minitask.models.Statistics;
import com.minitask.models.StatisticsRange;
import com.minitask.models.Task;
import com.minitask.testing.TestData;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Covers the numbers shown on the Statistics screen. Today is Wednesday 2025-03-12. */
public class StatisticsServiceTest {
    private static final String TODAY = "2025-03-12";
    private static final double EPSILON = 1e-9;

    private TestData data;

    @Before
    public void setUp() {
        data = new TestData(TODAY);
    }

    // Timestamps are at noon UTC so they land on the same local date in any test JVM zone.
    private static String noon(String date) {
        return date + "T12:00:00Z";
    }

    private Task create(String title, String date, boolean longTerm) {
        data.taskRepository.setNow(noon(date));
        return data.tasks.createTask(title, null, null, null, longTerm);
    }

    private void complete(Task task, String date) {
        setCompleted(task, date, true);
    }

    private void setCompleted(Task task, String date, boolean completed) {
        data.taskRepository.setNow(noon(date));
        data.tasks.setTaskCompleted(task.getId(), completed);
    }

    private Task planned(String title, String createdOn, String... planDates) {
        Task task = create(title, createdOn, false);
        for (String date : planDates) data.plans.addExistingTask(task.getId(), date);
        return task;
    }

    private Statistics compute(String start) {
        return data.statistics.compute(start, TODAY);
    }

    private int completionsOn(Statistics stats, String date) {
        return stats.consistency.completionsOnDay(LocalDates.daysBetween(stats.startDate, date));
    }

    // Overview

    @Test
    public void overviewCountsOnlyTasksCreatedInRangeByCurrentState() {
        create("Old", "2025-03-01", false);
        Task done = create("Done", "2025-03-10", false);
        complete(done, "2025-03-11");
        data.taskRepository.setNow(noon("2025-03-10"));
        data.tasks.createTask("Missed deadline", null, null, "2025-03-11", false);
        Task parent = create("Project", "2025-03-11", true);
        data.taskRepository.setNow(noon("2025-03-11"));
        data.tasks.createTask("Step", parent.getId(), null, null, true);

        Statistics.Overview overview = compute("2025-03-06").overview;

        assertEquals(4, overview.total);
        assertEquals(1, overview.completed);
        assertEquals(1, overview.expired);
        assertEquals(2, overview.open);
        assertEquals(2, overview.longTerm);
        assertEquals(2, overview.daily);
        assertEquals(1, overview.subtasks);
        assertEquals(0.25, overview.completionRate, EPSILON);
    }

    @Test
    public void overviewWithoutTasksHasNoCompletionRate() {
        create("Old", "2025-01-01", false);

        Statistics.Overview overview = compute("2025-03-06").overview;

        assertEquals(0, overview.total);
        assertNull(overview.completionRate);
    }

    // Completion days

    @Test
    public void completionCountsOnceOnItsLatestCompletionDay() {
        Task redone = create("Redone", "2025-03-01", false);
        complete(redone, "2025-03-05");
        setCompleted(redone, "2025-03-06", false);
        complete(redone, "2025-03-08");
        Task reopened = create("Reopened", "2025-03-01", false);
        complete(reopened, "2025-03-07");
        setCompleted(reopened, "2025-03-09", false);

        Statistics stats = compute("2025-03-01");

        assertEquals(0, completionsOn(stats, "2025-03-05"));
        assertEquals(0, completionsOn(stats, "2025-03-07"));
        assertEquals(1, completionsOn(stats, "2025-03-08"));
        assertEquals(1, stats.consistency.activeDays);
    }

    @Test
    public void completionDayUsesTheConfiguredTimeZone() {
        data.taskRepository.setNow("2025-03-01T12:00:00Z");
        Task task = data.tasks.createTask("Late night", null, null, null, false);
        data.taskRepository.setNow("2025-03-10T20:00:00Z"); // 05:00 on the 11th in Tokyo
        data.tasks.setTaskCompleted(task.getId(), true);
        StatisticsService tokyo = new StatisticsService(data.tasks, data.plans,
                TimeZone.getTimeZone("Asia/Tokyo"), Locale.US);

        Statistics stats = tokyo.compute("2025-03-01", TODAY);

        assertEquals(0, completionsOn(stats, "2025-03-10"));
        assertEquals(1, completionsOn(stats, "2025-03-11"));
    }

    // Consistency

    @Test
    public void currentStreakSurvivesTodayWithoutCompletions() {
        for (String day : new String[]{"2025-03-05", "2025-03-06", "2025-03-07",
                "2025-03-09", "2025-03-10", "2025-03-11"}) {
            complete(create("Task " + day, "2025-03-01", false), day);
        }

        Statistics.Consistency consistency = compute("2025-03-01").consistency;

        assertEquals(3, consistency.currentStreak);
        assertEquals(3, consistency.longestStreak);
        assertEquals(6, consistency.activeDays);
        assertEquals(12, consistency.totalDays);

        complete(create("Today", "2025-03-01", false), TODAY);
        assertEquals(4, compute("2025-03-01").consistency.currentStreak);
    }

    @Test
    public void currentStreakIsZeroAfterAMissedDay() {
        complete(create("Old", "2025-03-01", false), "2025-03-10");

        Statistics.Consistency consistency = compute("2025-03-01").consistency;

        assertEquals(0, consistency.currentStreak);
        assertEquals(1, consistency.longestStreak);
    }

    @Test
    public void longestStreakOnlyCountsDaysInRange() {
        for (String day : new String[]{"2025-03-03", "2025-03-04", "2025-03-05", "2025-03-06"}) {
            complete(create("Task " + day, "2025-03-01", false), day);
        }

        assertEquals(4, compute("2025-03-01").consistency.longestStreak);
        assertEquals(2, compute("2025-03-05").consistency.longestStreak);
    }

    // Plan adherence

    @Test
    public void planAdherenceCountsFinishedPastDaysOnly() {
        Task a = planned("A", "2025-03-09", "2025-03-10");
        Task b = planned("B", "2025-03-09", "2025-03-10");
        complete(a, "2025-03-10");
        complete(b, "2025-03-10");
        Task c = planned("C", "2025-03-09", "2025-03-11");
        Task late = planned("Late", "2025-03-09", "2025-03-11", TODAY);
        complete(c, "2025-03-11");
        complete(late, TODAY);
        planned("Today only", "2025-03-09", TODAY);

        Statistics.PlanAdherence adherence = compute("2025-03-06").planAdherence;

        assertEquals(4, adherence.plannedItems);
        assertEquals(3, adherence.finishedItems);
        assertEquals(2, adherence.plannedDays);
        assertEquals(1, adherence.perfectDays);
        assertEquals(0.75, adherence.completionRate, EPSILON);
        assertEquals(2.0, adherence.averagePlanned, EPSILON);
        assertEquals(1.5, adherence.averageFinished, EPSILON);
        assertEquals(1, adherence.mostPostponed.size());
        assertEquals(late.getId(), adherence.mostPostponed.get(0).taskId);
        assertEquals(2, adherence.mostPostponed.get(0).timesPlanned);
    }

    @Test
    public void planAdherenceIsEmptyWithoutPastPlans() {
        planned("Today only", "2025-03-09", TODAY);

        Statistics.PlanAdherence adherence = compute("2025-03-06").planAdherence;

        assertEquals(0, adherence.plannedItems);
        assertEquals(0, adherence.plannedDays);
        assertNull(adherence.completionRate);
        assertEquals(0.0, adherence.averagePlanned, EPSILON);
    }

    @Test
    public void mostPostponedKeepsTopThreeByCountThenId() {
        Task y = planned("Y", "2025-03-01", "2025-03-07", "2025-03-08");
        Task x = planned("X", "2025-03-01", "2025-03-07", "2025-03-08", "2025-03-09");
        Task z = planned("Z", "2025-03-01", "2025-03-07", "2025-03-08");
        planned("W", "2025-03-01", "2025-03-07", "2025-03-08");
        planned("Once", "2025-03-01", "2025-03-07");

        List<Statistics.PostponedTask> postponed = compute("2025-03-01").planAdherence.mostPostponed;

        List<Integer> ids = new ArrayList<>();
        for (Statistics.PostponedTask task : postponed) ids.add(task.taskId);
        assertEquals(java.util.Arrays.asList(x.getId(), y.getId(), z.getId()), ids);
    }

    // Trends

    @Test
    public void bucketSizeDependsOnRangeLength() {
        assertEquals(Statistics.BucketSize.DAY, StatisticsService.bucketSizeFor(14));
        assertEquals(Statistics.BucketSize.WEEK, StatisticsService.bucketSizeFor(15));
        assertEquals(Statistics.BucketSize.WEEK, StatisticsService.bucketSizeFor(120));
        assertEquals(Statistics.BucketSize.MONTH, StatisticsService.bucketSizeFor(121));
    }

    @Test
    public void dailyBucketsCoverEachDay() {
        Statistics.Trends trends = compute("2025-03-06").trends;

        assertEquals(Statistics.BucketSize.DAY, trends.bucketSize);
        assertEquals(7, trends.buckets.size());
        assertEquals("2025-03-06", trends.buckets.get(0).startDate);
        assertEquals(TODAY, trends.buckets.get(6).startDate);
    }

    @Test
    public void weeklyBucketsStartOnTheFirstDayOfWeekAndCountCreatedAndCompleted() {
        Task task = create("Task", "2025-03-03", false);
        complete(task, "2025-03-10");
        create("Other", "2025-03-11", false);

        Statistics.Trends trends = compute("2025-02-12").trends;

        assertEquals(Statistics.BucketSize.WEEK, trends.bucketSize);
        List<String> starts = new ArrayList<>();
        for (Statistics.Bucket bucket : trends.buckets) starts.add(bucket.startDate);
        assertEquals(java.util.Arrays.asList("2025-02-09", "2025-02-16", "2025-02-23",
                "2025-03-02", "2025-03-09"), starts);
        assertEquals(1, trends.buckets.get(3).created);
        assertEquals(0, trends.buckets.get(3).completed);
        assertEquals(1, trends.buckets.get(4).created);
        assertEquals(1, trends.buckets.get(4).completed);
    }

    @Test
    public void monthlyBucketsStartOnTheFirstOfEachMonth() {
        create("Task", "2025-01-20", false);

        Statistics.Trends trends = compute("2024-10-20").trends;

        assertEquals(Statistics.BucketSize.MONTH, trends.bucketSize);
        assertEquals(6, trends.buckets.size());
        assertEquals("2024-10-01", trends.buckets.get(0).startDate);
        assertEquals("2025-03-01", trends.buckets.get(5).startDate);
        assertEquals(1, trends.buckets.get(3).created);
    }

    @Test
    public void mediansAndWeekdaysUseTasksCompletedInRange() {
        complete(create("D1", "2025-03-01", false), "2025-03-03"); // Monday, 2 days
        complete(create("D2", "2025-03-01", false), "2025-03-05"); // Wednesday, 4 days
        complete(create("D3", "2025-03-01", false), "2025-03-10"); // Monday, 9 days
        complete(create("L1", "2025-03-01", true), "2025-03-02");  // Sunday, 1 day
        complete(create("L2", "2025-03-01", true), "2025-03-04");  // Tuesday, 3 days
        complete(create("Before", "2025-02-01", false), "2025-02-20");

        Statistics.Trends trends = compute("2025-03-01").trends;

        assertEquals(4.0, trends.medianDaysDaily, EPSILON);
        assertEquals(2.0, trends.medianDaysLongTerm, EPSILON);
        assertEquals(Calendar.SUNDAY, trends.firstDayOfWeek);
        assertEquals(2, trends.completionsOnWeekday(Calendar.MONDAY));
        assertEquals(1, trends.completionsOnWeekday(Calendar.SUNDAY));
        assertEquals(0, trends.completionsOnWeekday(Calendar.THURSDAY));
    }

    @Test
    public void mediansAreNullWithoutCompletions() {
        Statistics.Trends trends = compute("2025-03-01").trends;

        assertNull(trends.medianDaysDaily);
        assertNull(trends.medianDaysLongTerm);
    }

    // Ranges

    @Test
    public void presetsEndToday() {
        assertArrayEquals(new String[]{"2025-03-06", TODAY},
                data.statistics.presetRange(StatisticsRange.WEEK));
        assertArrayEquals(new String[]{"2025-02-11", TODAY},
                data.statistics.presetRange(StatisticsRange.MONTH));
    }

    @Test
    public void allTimeStartsAtTheEarliestTask() {
        assertArrayEquals(new String[]{TODAY, TODAY},
                data.statistics.presetRange(StatisticsRange.ALL));

        create("Later", "2025-02-01", false);
        create("First", "2024-12-24", false);

        assertArrayEquals(new String[]{"2024-12-24", TODAY},
                data.statistics.presetRange(StatisticsRange.ALL));
    }

    @Test
    public void endAfterTodayIsClampedToToday() {
        Statistics stats = data.statistics.compute("2025-03-10", "2025-03-20");

        assertEquals(TODAY, stats.endDate);
        assertEquals(3, stats.consistency.totalDays);
    }

    @Test(expected = IllegalArgumentException.class)
    public void startAfterEndIsRejected() {
        data.statistics.compute("2025-03-11", "2025-03-10");
    }
}
