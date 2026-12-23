package com.minitask.ui;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Pair;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.minitask.R;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.models.Statistics;
import com.minitask.models.StatisticsRange;
import com.minitask.services.DailyPlanService;
import com.minitask.services.LocalDates;
import com.minitask.services.StatisticsService;
import com.minitask.services.TaskService;
import com.minitask.theme.ThemeManager;
import com.minitask.ui.statistics.BarChartView;
import com.minitask.ui.statistics.HeatmapView;

import java.text.DateFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Read-only statistics about the user's tasks and plans. Opened from the navigation drawer. */
public class StatisticsActivity extends AppCompatActivity {
    private static final String STATE_RANGE = "range";
    private static final String STATE_CUSTOM_START = "custom_start";
    private static final String STATE_CUSTOM_END = "custom_end";
    private static final String TAG_RANGE_PICKER = "statistics_range_picker";
    /** Range value meaning the user picked dates rather than a preset. */
    private static final String RANGE_CUSTOM = "CUSTOM";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private StatisticsService statisticsService;
    private MaterialButtonToggleGroup rangeGroup;

    private String range = StatisticsRange.WEEK.name();
    @Nullable private String customStart;
    @Nullable private String customEnd;
    /** Incremented per load so a slower, older result never overwrites a newer one. */
    private int loadGeneration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        new ThemeManager(this).apply();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        DatabaseHelper db = new DatabaseHelper(getApplicationContext());
        TaskService tasks = new TaskService(new TaskRepository(db));
        statisticsService = new StatisticsService(tasks,
                new DailyPlanService(new DailyPlanRepository(db), tasks));

        if (savedInstanceState != null) {
            range = savedInstanceState.getString(STATE_RANGE, range);
            customStart = savedInstanceState.getString(STATE_CUSTOM_START);
            customEnd = savedInstanceState.getString(STATE_CUSTOM_END);
            if (RANGE_CUSTOM.equals(range) && (customStart == null || customEnd == null)) {
                range = StatisticsRange.WEEK.name();
            }
        }
        setupLabels();
        setupRangeSelector();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_RANGE, range);
        outState.putString(STATE_CUSTOM_START, customStart);
        outState.putString(STATE_CUSTOM_END, customEnd);
    }

    // Range selection

    private void setupRangeSelector() {
        rangeGroup = findViewById(R.id.range_group);
        rangeGroup.check(buttonFor(range));
        rangeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked || checkedId == R.id.range_custom) return;
            range = presetFor(checkedId).name();
            load();
        });
        // A click listener (not the checked listener) so tapping Custom again reopens the picker.
        findViewById(R.id.range_custom).setOnClickListener(v -> showRangePicker());

        // Reattach callbacks to a picker restored after a configuration change.
        Object restored = getSupportFragmentManager().findFragmentByTag(TAG_RANGE_PICKER);
        if (restored instanceof MaterialDatePicker) {
            //noinspection unchecked
            attachPickerCallbacks((MaterialDatePicker<Pair<Long, Long>>) restored);
        }
    }

    private int buttonFor(@NonNull String range) {
        if (RANGE_CUSTOM.equals(range)) return R.id.range_custom;
        switch (StatisticsRange.valueOf(range)) {
            case MONTH: return R.id.range_month;
            case QUARTER: return R.id.range_quarter;
            case ALL: return R.id.range_all;
            default: return R.id.range_week;
        }
    }

    @NonNull
    private static StatisticsRange presetFor(int buttonId) {
        if (buttonId == R.id.range_month) return StatisticsRange.MONTH;
        if (buttonId == R.id.range_quarter) return StatisticsRange.QUARTER;
        if (buttonId == R.id.range_all) return StatisticsRange.ALL;
        return StatisticsRange.WEEK;
    }

    private void showRangePicker() {
        if (getSupportFragmentManager().findFragmentByTag(TAG_RANGE_PICKER) != null) return;
        long today = LocalDates.toUtcMillis(statisticsService.getTodayDate());
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setEnd(today)
                .setOpenAt(today)
                .setValidator(DateValidatorPointBackward.before(today))
                .build();
        MaterialDatePicker.Builder<Pair<Long, Long>> builder =
                MaterialDatePicker.Builder.dateRangePicker()
                        .setTitleText(R.string.statistics_range_picker_title)
                        .setCalendarConstraints(constraints);
        if (customStart != null && customEnd != null) {
            builder.setSelection(new Pair<>(LocalDates.toUtcMillis(customStart),
                    LocalDates.toUtcMillis(customEnd)));
        }
        MaterialDatePicker<Pair<Long, Long>> picker = builder.build();
        attachPickerCallbacks(picker);
        picker.show(getSupportFragmentManager(), TAG_RANGE_PICKER);
    }

    private void attachPickerCallbacks(@NonNull MaterialDatePicker<Pair<Long, Long>> picker) {
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null || selection.first == null || selection.second == null) return;
            // The picker reports UTC midnights, which map directly to calendar dates.
            customStart = LocalDates.fromUtcMillis(selection.first);
            customEnd = LocalDates.fromUtcMillis(selection.second);
            range = RANGE_CUSTOM;
            load();
        });
        // Dismissal follows the positive callback, so a cancelled picker restores the old choice.
        picker.addOnDismissListener(dialog -> rangeGroup.check(buttonFor(range)));
    }

    // Loading

    private void load() {
        // A picker dismissed during teardown can still call back here.
        if (executor.isShutdown() || isFinishing()) return;
        final int generation = ++loadGeneration;
        final String selectedRange = range;
        final String start = customStart;
        final String end = customEnd;
        executor.execute(() -> {
            String[] bounds = RANGE_CUSTOM.equals(selectedRange)
                    ? new String[]{start, end}
                    : statisticsService.presetRange(StatisticsRange.valueOf(selectedRange));
            Statistics statistics = statisticsService.compute(bounds[0], bounds[1]);
            runOnUiThread(() -> {
                if (generation != loadGeneration || isFinishing() || isDestroyed()) return;
                bind(statistics);
            });
        });
    }

    // Rendering

    private void setupLabels() {
        label(R.id.row_daily, R.string.statistics_overview_daily);
        label(R.id.row_long_term, R.string.statistics_overview_long_term);
        label(R.id.row_subtasks, R.string.statistics_overview_subtasks);
        label(R.id.tile_current_streak, R.string.statistics_current_streak);
        label(R.id.tile_longest_streak, R.string.statistics_longest_streak);
        label(R.id.tile_active_days, R.string.statistics_active_days);
        label(R.id.tile_plan_rate, R.string.statistics_plan_rate);
        label(R.id.tile_perfect_days, R.string.statistics_perfect_days);
        label(R.id.row_plan_finished, R.string.statistics_plan_finished);
        label(R.id.row_avg_planned, R.string.statistics_avg_planned);
        label(R.id.row_avg_finished, R.string.statistics_avg_finished);
        label(R.id.row_median_daily, R.string.statistics_median_daily);
        label(R.id.row_median_long_term, R.string.statistics_median_long_term);
    }

    private void label(int containerId, int textRes) {
        ((TextView) findViewById(containerId).findViewById(R.id.stat_label)).setText(textRes);
    }

    private void value(int containerId, @NonNull CharSequence text) {
        ((TextView) findViewById(containerId).findViewById(R.id.stat_value)).setText(text);
    }

    private void bind(@NonNull Statistics statistics) {
        TextView rangeLabel = findViewById(R.id.range_label);
        rangeLabel.setText(formatRange(statistics.startDate, statistics.endDate));
        bindOverview(statistics.overview);
        bindConsistency(statistics.consistency, statistics.trends.firstDayOfWeek);
        bindPlanAdherence(statistics.planAdherence);
        bindTrends(statistics.trends);
    }

    private void bindOverview(@NonNull Statistics.Overview overview) {
        CircularProgressIndicator progress = findViewById(R.id.overview_progress);
        progress.setProgress(overview.completionRate == null ? 0
                : (int) Math.round(overview.completionRate * 100));
        ((TextView) findViewById(R.id.overview_percent)).setText(percent(overview.completionRate));
        ((TextView) findViewById(R.id.overview_total)).setText(getResources().getQuantityString(
                R.plurals.statistics_tasks_created, overview.total, overview.total));
        ((TextView) findViewById(R.id.overview_breakdown)).setText(getString(
                R.string.statistics_overview_breakdown,
                overview.completed, overview.open, overview.expired));
        value(R.id.row_daily, String.valueOf(overview.daily));
        value(R.id.row_long_term, String.valueOf(overview.longTerm));
        value(R.id.row_subtasks, String.valueOf(overview.subtasks));
    }

    private void bindConsistency(@NonNull Statistics.Consistency consistency, int firstDayOfWeek) {
        value(R.id.tile_current_streak, days(consistency.currentStreak));
        value(R.id.tile_longest_streak, days(consistency.longestStreak));
        value(R.id.tile_active_days, getString(R.string.statistics_fraction,
                consistency.activeDays, consistency.totalDays));
        HeatmapView heatmap = findViewById(R.id.heatmap);
        heatmap.setData(consistency, firstDayOfWeek);
        heatmap.setContentDescription(getString(R.string.cd_statistics_heatmap,
                consistency.activeDays, consistency.totalDays));
    }

    private void bindPlanAdherence(@NonNull Statistics.PlanAdherence plan) {
        boolean empty = plan.plannedItems == 0;
        findViewById(R.id.plan_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.plan_content).setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) return;

        value(R.id.tile_plan_rate, percent(plan.completionRate));
        value(R.id.tile_perfect_days, getString(R.string.statistics_fraction,
                plan.perfectDays, plan.plannedDays));
        value(R.id.row_plan_finished, getString(R.string.statistics_fraction,
                plan.finishedItems, plan.plannedItems));
        value(R.id.row_avg_planned, decimal(plan.averagePlanned));
        value(R.id.row_avg_finished, decimal(plan.averageFinished));

        LinearLayout list = findViewById(R.id.postponed_list);
        list.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        if (plan.mostPostponed.isEmpty()) {
            View row = inflater.inflate(R.layout.view_stat_row, list, false);
            ((TextView) row.findViewById(R.id.stat_label)).setText(R.string.statistics_no_postponed);
            list.addView(row);
            return;
        }
        for (Statistics.PostponedTask task : plan.mostPostponed) {
            View row = inflater.inflate(R.layout.view_stat_row, list, false);
            TextView title = row.findViewById(R.id.stat_label);
            title.setText(task.title);
            title.setTextColor(getColor(R.color.primary_text));
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ((TextView) row.findViewById(R.id.stat_value)).setText(getResources().getQuantityString(
                    R.plurals.statistics_times_planned, task.timesPlanned, task.timesPlanned));
            list.addView(row);
        }
    }

    private void bindTrends(@NonNull Statistics.Trends trends) {
        List<Statistics.Bucket> buckets = trends.buckets;
        int size = buckets.size();
        String[] labels = new String[size];
        int[] created = new int[size];
        int[] completed = new int[size];
        int totalCreated = 0, totalCompleted = 0;
        boolean multipleYears = size > 0 && !buckets.get(0).startDate.substring(0, 4)
                .equals(buckets.get(size - 1).startDate.substring(0, 4));
        for (int i = 0; i < size; i++) {
            Statistics.Bucket bucket = buckets.get(i);
            labels[i] = bucketLabel(bucket.startDate, trends.bucketSize, size, multipleYears);
            created[i] = bucket.created;
            completed[i] = bucket.completed;
            totalCreated += bucket.created;
            totalCompleted += bucket.completed;
        }

        boolean empty = totalCreated == 0 && totalCompleted == 0;
        findViewById(R.id.trends_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.trends_content).setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) return;

        BarChartView createdVsCompleted = findViewById(R.id.chart_created_completed);
        createdVsCompleted.setData(labels, completed, created, -1);
        createdVsCompleted.setContentDescription(getString(
                R.string.cd_statistics_created_vs_completed, totalCreated, totalCompleted));

        value(R.id.row_median_daily, medianDays(trends.medianDaysDaily));
        value(R.id.row_median_long_term, medianDays(trends.medianDaysLongTerm));

        String[] weekdayNames = DateFormatSymbols.getInstance().getShortWeekdays();
        String[] weekdayLabels = new String[7];
        int[] weekdayCounts = new int[7];
        int best = -1;
        for (int i = 0; i < 7; i++) {
            int day = (trends.firstDayOfWeek - 1 + i) % 7 + 1;
            weekdayLabels[i] = weekdayNames[day];
            weekdayCounts[i] = trends.completionsOnWeekday(day);
            if (weekdayCounts[i] > 0 && (best < 0 || weekdayCounts[i] > weekdayCounts[best])) best = i;
        }
        BarChartView weekdays = findViewById(R.id.chart_weekdays);
        weekdays.setData(weekdayLabels, weekdayCounts, null, best);
        weekdays.setContentDescription(best < 0 ? null
                : getString(R.string.cd_statistics_by_weekday, weekdayLabels[best]));
    }

    // Formatting

    @NonNull
    private String percent(@Nullable Double rate) {
        return rate == null ? getString(R.string.statistics_no_value)
                : NumberFormat.getPercentInstance().format(rate);
    }

    @NonNull
    private static String decimal(double value) {
        NumberFormat format = NumberFormat.getNumberInstance();
        format.setMaximumFractionDigits(1);
        return format.format(value);
    }

    @NonNull
    private String days(int count) {
        return getResources().getQuantityString(R.plurals.statistics_days, count,
                String.valueOf(count));
    }

    @NonNull
    private String medianDays(@Nullable Double value) {
        if (value == null) return getString(R.string.statistics_no_value);
        // Whole numbers pick their own plural form; fractions such as 1.5 read as plural.
        int quantity = value == Math.floor(value) ? value.intValue() : 2;
        return getResources().getQuantityString(R.plurals.statistics_days, quantity, decimal(value));
    }

    @NonNull
    private String formatRange(@NonNull String start, @NonNull String end) {
        int flags = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR
                | DateUtils.FORMAT_ABBREV_MONTH | DateUtils.FORMAT_UTC;
        // Noon keeps both ends on their own calendar day for the formatter.
        long halfDay = 12L * 60 * 60 * 1000;
        return DateUtils.formatDateRange(this, LocalDates.toUtcMillis(start) + halfDay,
                LocalDates.toUtcMillis(end) + halfDay, flags);
    }

    @NonNull
    private static String bucketLabel(@NonNull String date, @NonNull Statistics.BucketSize size,
                                      int bucketCount, boolean multipleYears) {
        String pattern;
        switch (size) {
            case WEEK:
                pattern = "MMM d";
                break;
            case MONTH:
                pattern = multipleYears ? "MMM yy" : "MMM";
                break;
            default:
                pattern = bucketCount <= 7 ? "EEE" : "d";
        }
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.getDefault());
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new java.util.Date(LocalDates.toUtcMillis(date)));
    }
}
