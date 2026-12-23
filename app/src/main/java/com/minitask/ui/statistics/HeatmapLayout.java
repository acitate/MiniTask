package com.minitask.ui.statistics;

import androidx.annotation.NonNull;

import com.minitask.services.LocalDates;

/**
 * Places consecutive days in a week-column grid: one column per week, one row per weekday
 * starting at {@code firstDayOfWeek}. When the days span more than {@code maxWeeks} columns,
 * only the most recent weeks are visible.
 */
public final class HeatmapLayout {
    public static final int DEFAULT_MAX_WEEKS = 53;

    private final int leadingCells;
    private final int dayCount;
    private final int hiddenColumns;
    private final int visibleColumns;

    public HeatmapLayout(@NonNull String startDate, int dayCount, int firstDayOfWeek, int maxWeeks) {
        this.leadingCells = (LocalDates.dayOfWeek(startDate) - firstDayOfWeek + 7) % 7;
        this.dayCount = dayCount;
        int totalColumns = dayCount == 0 ? 0 : (leadingCells + dayCount + 6) / 7;
        this.visibleColumns = Math.min(totalColumns, maxWeeks);
        this.hiddenColumns = totalColumns - visibleColumns;
    }

    public int columnCount() {
        return visibleColumns;
    }

    /** Weekday row of the day {@code dayIndex} days after the start, 0 = first day of week. */
    public int rowOf(int dayIndex) {
        return (leadingCells + dayIndex) % 7;
    }

    /** Visible column of the day, or -1 when its week is scrolled off the grid. */
    public int columnOf(int dayIndex) {
        int column = (leadingCells + dayIndex) / 7 - hiddenColumns;
        return column < 0 ? -1 : column;
    }

    /** Index of the first day that has a visible cell. */
    public int firstVisibleDay() {
        return Math.min(dayCount, Math.max(0, hiddenColumns * 7 - leadingCells));
    }
}
