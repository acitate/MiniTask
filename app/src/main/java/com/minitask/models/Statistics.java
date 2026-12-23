package com.minitask.models;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable snapshot of the Statistics screen for one inclusive date range.
 * Rates are fractions in {@code [0, 1]} and are null when there is nothing to measure.
 */
public final class Statistics {

    /** Tasks created within the range, counted by their current state. */
    public static final class Overview {
        public final int total;
        public final int open;
        public final int completed;
        public final int expired;
        public final int longTerm;
        public final int daily;
        public final int subtasks;
        @Nullable public final Double completionRate;

        public Overview(int total, int open, int completed, int expired,
                        int longTerm, int daily, int subtasks) {
            this.total = total;
            this.open = open;
            this.completed = completed;
            this.expired = expired;
            this.longTerm = longTerm;
            this.daily = daily;
            this.subtasks = subtasks;
            this.completionRate = total == 0 ? null : completed / (double) total;
        }
    }

    /** Completion activity per day. A streak day has at least one completion. */
    public static final class Consistency {
        /** Ends today, or yesterday while today has no completions yet; ignores the range. */
        public final int currentStreak;
        public final int longestStreak;
        public final int activeDays;
        public final int totalDays;
        /** Date of {@code dailyCounts[0]}; the array covers the whole range. */
        @NonNull public final String startDate;
        private final int[] dailyCounts;

        public Consistency(int currentStreak, int longestStreak, @NonNull String startDate,
                           @NonNull int[] dailyCounts) {
            this.currentStreak = currentStreak;
            this.longestStreak = longestStreak;
            this.startDate = startDate;
            this.dailyCounts = dailyCounts.clone();
            int active = 0;
            for (int count : dailyCounts) if (count > 0) active++;
            this.activeDays = active;
            this.totalDays = dailyCounts.length;
        }

        /** Completions on the day {@code index} days after {@link #startDate}. */
        public int completionsOnDay(int index) {
            return dailyCounts[index];
        }
    }

    /** A task that was planned on several different days within the range. */
    public static final class PostponedTask {
        public final int taskId;
        @NonNull public final String title;
        public final int timesPlanned;

        public PostponedTask(int taskId, @NonNull String title, int timesPlanned) {
            this.taskId = taskId;
            this.title = title;
            this.timesPlanned = timesPlanned;
        }
    }

    /** How well daily plans were followed on past days in the range (today is excluded). */
    public static final class PlanAdherence {
        public final int plannedItems;
        public final int finishedItems;
        public final int plannedDays;
        public final int perfectDays;
        @Nullable public final Double completionRate;
        public final double averagePlanned;
        public final double averageFinished;
        @NonNull public final List<PostponedTask> mostPostponed;

        public PlanAdherence(int plannedItems, int finishedItems, int plannedDays, int perfectDays,
                             @NonNull List<PostponedTask> mostPostponed) {
            this.plannedItems = plannedItems;
            this.finishedItems = finishedItems;
            this.plannedDays = plannedDays;
            this.perfectDays = perfectDays;
            this.completionRate = plannedItems == 0 ? null : finishedItems / (double) plannedItems;
            this.averagePlanned = plannedDays == 0 ? 0 : plannedItems / (double) plannedDays;
            this.averageFinished = plannedDays == 0 ? 0 : finishedItems / (double) plannedDays;
            this.mostPostponed = Collections.unmodifiableList(new ArrayList<>(mostPostponed));
        }
    }

    public enum BucketSize { DAY, WEEK, MONTH }

    /** Activity within one trend bucket; the first and last buckets may be clipped by the range. */
    public static final class Bucket {
        @NonNull public final String startDate;
        public final int created;
        public final int completed;

        public Bucket(@NonNull String startDate, int created, int completed) {
            this.startDate = startDate;
            this.created = created;
            this.completed = completed;
        }
    }

    public static final class Trends {
        @NonNull public final BucketSize bucketSize;
        @NonNull public final List<Bucket> buckets;
        /** Median days from creation to completion, over tasks completed in the range. */
        @Nullable public final Double medianDaysDaily;
        @Nullable public final Double medianDaysLongTerm;
        /** {@link java.util.Calendar#DAY_OF_WEEK} that weeks and weekday charts start on. */
        public final int firstDayOfWeek;
        private final int[] weekdayCounts;

        public Trends(@NonNull BucketSize bucketSize, @NonNull List<Bucket> buckets,
                      @Nullable Double medianDaysDaily, @Nullable Double medianDaysLongTerm,
                      int firstDayOfWeek, @NonNull int[] weekdayCounts) {
            this.bucketSize = bucketSize;
            this.buckets = Collections.unmodifiableList(new ArrayList<>(buckets));
            this.medianDaysDaily = medianDaysDaily;
            this.medianDaysLongTerm = medianDaysLongTerm;
            this.firstDayOfWeek = firstDayOfWeek;
            this.weekdayCounts = weekdayCounts.clone();
        }

        /** Completions in the range on {@code dayOfWeek} ({@link java.util.Calendar#SUNDAY}...). */
        public int completionsOnWeekday(int dayOfWeek) {
            return weekdayCounts[dayOfWeek - 1];
        }
    }

    @NonNull public final String startDate;
    @NonNull public final String endDate;
    @NonNull public final Overview overview;
    @NonNull public final Consistency consistency;
    @NonNull public final PlanAdherence planAdherence;
    @NonNull public final Trends trends;

    public Statistics(@NonNull String startDate, @NonNull String endDate,
                      @NonNull Overview overview, @NonNull Consistency consistency,
                      @NonNull PlanAdherence planAdherence, @NonNull Trends trends) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.overview = overview;
        this.consistency = consistency;
        this.planAdherence = planAdherence;
        this.trends = trends;
    }
}
