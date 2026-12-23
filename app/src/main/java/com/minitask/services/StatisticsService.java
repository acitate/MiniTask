package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.DailyPlanItem;
import com.minitask.models.Statistics;
import com.minitask.models.StatisticsRange;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.models.TaskStateChange;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Read-only statistics for the Statistics screen. All data comes through
 * {@link TaskService} and {@link DailyPlanService} so state rules stay in one place.
 *
 * <p>A task's <em>completion day</em> is the local date of its most recent transition to
 * completed, counted only while the task is still completed. Each task therefore counts
 * at most once, which keeps per-day numbers consistent with the completed totals.
 */
public class StatisticsService {
    static final int DAILY_BUCKET_MAX_DAYS = 14;
    static final int WEEKLY_BUCKET_MAX_DAYS = 120;
    static final int MAX_POSTPONED = 3;

    private final TaskService taskService;
    private final DailyPlanService dailyPlanService;
    private final TimeZone zone;
    private final int firstDayOfWeek;

    public StatisticsService(@NonNull TaskService taskService,
                             @NonNull DailyPlanService dailyPlanService) {
        this(taskService, dailyPlanService, TimeZone.getDefault(), Locale.getDefault());
    }

    /** {@code zone} converts stored UTC timestamps to local dates; {@code locale} picks the week start. */
    public StatisticsService(@NonNull TaskService taskService,
                             @NonNull DailyPlanService dailyPlanService,
                             @NonNull TimeZone zone, @NonNull Locale locale) {
        this.taskService = taskService;
        this.dailyPlanService = dailyPlanService;
        this.zone = zone;
        this.firstDayOfWeek = Calendar.getInstance(zone, locale).getFirstDayOfWeek();
    }

    /** Today's local date, the latest date any range may cover. */
    @NonNull
    public String getTodayDate() {
        return taskService.getTodayDate();
    }

    /** Returns {@code {start, end}} for a preset; every preset ends today. */
    @NonNull
    public String[] presetRange(@NonNull StatisticsRange range) {
        String today = taskService.getTodayDate();
        String start;
        if (range == StatisticsRange.ALL) {
            start = today;
            for (Task task : taskService.getAllTasks()) {
                String created = LocalDates.localDateOf(task.getCreatedAt(), zone);
                if (created != null) start = LocalDates.min(start, created);
            }
        } else {
            start = LocalDates.addDays(today, -(range.days - 1));
        }
        return new String[]{start, today};
    }

    /**
     * Computes statistics for the inclusive range {@code [start, end]}. An end date after
     * today is clamped to today.
     */
    @NonNull
    public Statistics compute(@NonNull String start, @NonNull String end) {
        String today = taskService.getTodayDate();
        end = LocalDates.min(end, today);
        if (start.compareTo(end) > 0) {
            throw new IllegalArgumentException("Range start " + start + " is after " + end);
        }

        List<Task> tasks = taskService.getAllTasks();
        Map<Integer, Task> tasksById = new HashMap<>();
        for (Task task : tasks) tasksById.put(task.getId(), task);
        Map<Integer, String> completionDays = completionDays(tasks);

        return new Statistics(start, end,
                overview(tasks, start, end),
                consistency(completionDays, start, end, today),
                planAdherence(tasksById, start, end, today),
                trends(tasks, completionDays, start, end));
    }

    /** Task id to local completion day, for currently completed tasks only. */
    @NonNull
    private Map<Integer, String> completionDays(@NonNull List<Task> tasks) {
        Map<Integer, String> lastCompletedAt = new HashMap<>();
        for (TaskStateChange change : taskService.getStateHistory()) {
            if (change.isCompleted()) lastCompletedAt.put(change.getTaskId(), change.getChangedAt());
        }
        Map<Integer, String> days = new HashMap<>();
        for (Task task : tasks) {
            if (!task.isCompleted()) continue;
            String timestamp = lastCompletedAt.get(task.getId());
            if (timestamp == null) timestamp = task.getCompletedAt();
            String day = LocalDates.localDateOf(timestamp, zone);
            if (day != null) days.put(task.getId(), day);
        }
        return days;
    }

    private boolean inRange(@Nullable String date, @NonNull String start, @NonNull String end) {
        return date != null && date.compareTo(start) >= 0 && date.compareTo(end) <= 0;
    }

    @NonNull
    private Statistics.Overview overview(@NonNull List<Task> tasks, @NonNull String start,
                                         @NonNull String end) {
        int total = 0, open = 0, completed = 0, expired = 0, longTerm = 0, subtasks = 0;
        for (Task task : tasks) {
            if (!inRange(LocalDates.localDateOf(task.getCreatedAt(), zone), start, end)) continue;
            total++;
            TaskState state = taskService.getTaskState(task);
            if (state == TaskState.COMPLETED) completed++;
            else if (state == TaskState.EXPIRED) expired++;
            else open++;
            if (task.isLongTerm()) longTerm++;
            if (task.getParentId() != null) subtasks++;
        }
        return new Statistics.Overview(total, open, completed, expired, longTerm,
                total - longTerm, subtasks);
    }

    @NonNull
    private Statistics.Consistency consistency(@NonNull Map<Integer, String> completionDays,
                                               @NonNull String start, @NonNull String end,
                                               @NonNull String today) {
        Set<String> activeDays = new HashSet<>(completionDays.values());
        int[] daily = new int[LocalDates.daysBetween(start, end) + 1];
        for (String day : completionDays.values()) {
            if (inRange(day, start, end)) daily[LocalDates.daysBetween(start, day)]++;
        }

        int longest = 0, run = 0;
        for (int count : daily) {
            run = count > 0 ? run + 1 : 0;
            longest = Math.max(longest, run);
        }

        int current = 0;
        String day = activeDays.contains(today) ? today : LocalDates.addDays(today, -1);
        while (activeDays.contains(day)) {
            current++;
            day = LocalDates.addDays(day, -1);
        }
        return new Statistics.Consistency(current, longest, start, daily);
    }

    @NonNull
    private Statistics.PlanAdherence planAdherence(@NonNull Map<Integer, Task> tasksById,
                                                   @NonNull String start, @NonNull String end,
                                                   @NonNull String today) {
        // Today's plan is still in progress, so only finished days count toward adherence.
        String lastFinishedDay = LocalDates.addDays(today, -1);
        Map<String, int[]> perDay = new LinkedHashMap<>(); // date -> {planned, finished}
        Map<Integer, Integer> timesPlanned = new HashMap<>();
        for (DailyPlanItem item : dailyPlanService.getPlanItemsBetween(start, end)) {
            Task task = tasksById.get(item.getTaskId());
            if (task == null) continue;
            Integer count = timesPlanned.get(task.getId());
            timesPlanned.put(task.getId(), count == null ? 1 : count + 1);

            String date = item.getPlanDate();
            if (date.compareTo(lastFinishedDay) > 0) continue;
            int[] counts = perDay.get(date);
            if (counts == null) {
                counts = new int[2];
                perDay.put(date, counts);
            }
            counts[0]++;
            if (dailyPlanService.getAssignmentStateOn(task, date, date) == TaskState.COMPLETED) {
                counts[1]++;
            }
        }

        int planned = 0, finished = 0, perfect = 0;
        for (int[] counts : perDay.values()) {
            planned += counts[0];
            finished += counts[1];
            if (counts[0] == counts[1]) perfect++;
        }

        List<Statistics.PostponedTask> postponed = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : timesPlanned.entrySet()) {
            if (entry.getValue() < 2) continue;
            Task task = tasksById.get(entry.getKey());
            postponed.add(new Statistics.PostponedTask(task.getId(), task.getTitle(), entry.getValue()));
        }
        Collections.sort(postponed, (a, b) -> a.timesPlanned != b.timesPlanned
                ? Integer.compare(b.timesPlanned, a.timesPlanned)
                : Integer.compare(a.taskId, b.taskId));
        if (postponed.size() > MAX_POSTPONED) postponed = postponed.subList(0, MAX_POSTPONED);

        return new Statistics.PlanAdherence(planned, finished, perDay.size(), perfect, postponed);
    }

    @NonNull
    static Statistics.BucketSize bucketSizeFor(int days) {
        if (days <= DAILY_BUCKET_MAX_DAYS) return Statistics.BucketSize.DAY;
        if (days <= WEEKLY_BUCKET_MAX_DAYS) return Statistics.BucketSize.WEEK;
        return Statistics.BucketSize.MONTH;
    }

    @NonNull
    private String bucketStart(@NonNull String date, @NonNull Statistics.BucketSize size) {
        switch (size) {
            case WEEK: return LocalDates.startOfWeek(date, firstDayOfWeek);
            case MONTH: return LocalDates.startOfMonth(date);
            default: return date;
        }
    }

    @NonNull
    private String nextBucketStart(@NonNull String bucketStart, @NonNull Statistics.BucketSize size) {
        switch (size) {
            case WEEK: return LocalDates.addDays(bucketStart, 7);
            case MONTH: return LocalDates.startOfNextMonth(bucketStart);
            default: return LocalDates.addDays(bucketStart, 1);
        }
    }

    @NonNull
    private Statistics.Trends trends(@NonNull List<Task> tasks,
                                     @NonNull Map<Integer, String> completionDays,
                                     @NonNull String start, @NonNull String end) {
        Statistics.BucketSize size = bucketSizeFor(LocalDates.daysBetween(start, end) + 1);
        Map<String, int[]> buckets = new LinkedHashMap<>(); // bucket start -> {created, completed}
        for (String b = bucketStart(start, size); b.compareTo(end) <= 0; b = nextBucketStart(b, size)) {
            buckets.put(b, new int[2]);
        }

        int[] weekdays = new int[7];
        List<Integer> dailyDurations = new ArrayList<>();
        List<Integer> longTermDurations = new ArrayList<>();
        for (Task task : tasks) {
            String created = LocalDates.localDateOf(task.getCreatedAt(), zone);
            if (inRange(created, start, end)) buckets.get(bucketStart(created, size))[0]++;

            String completed = completionDays.get(task.getId());
            if (!inRange(completed, start, end)) continue;
            buckets.get(bucketStart(completed, size))[1]++;
            weekdays[LocalDates.dayOfWeek(completed) - 1]++;
            if (created != null) {
                int days = Math.max(0, LocalDates.daysBetween(created, completed));
                (task.isLongTerm() ? longTermDurations : dailyDurations).add(days);
            }
        }

        List<Statistics.Bucket> bucketList = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : buckets.entrySet()) {
            bucketList.add(new Statistics.Bucket(entry.getKey(), entry.getValue()[0], entry.getValue()[1]));
        }
        return new Statistics.Trends(size, bucketList, median(dailyDurations),
                median(longTermDurations), firstDayOfWeek, weekdays);
    }

    @Nullable
    static Double median(@NonNull List<Integer> values) {
        if (values.isEmpty()) return null;
        List<Integer> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int mid = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(mid)
                : (sorted.get(mid - 1) + sorted.get(mid)) / 2.0;
    }
}
