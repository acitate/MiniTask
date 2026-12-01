package com.minitask.ui.screens;

import androidx.annotation.NonNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Date rows for a conventional six-week monthly calendar grid. */
public final class CalendarMonthGrid {
    private CalendarMonthGrid() { }

    @NonNull
    public static List<String> datesFor(int year, int zeroBasedMonth, int firstDayOfWeek) {
        Calendar first = Calendar.getInstance();
        first.clear();
        first.set(year, zeroBasedMonth, 1);
        int offset = (first.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7;
        first.add(Calendar.DAY_OF_MONTH, -offset);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        List<String> dates = new ArrayList<>(42);
        for (int i = 0; i < 42; i++) {
            dates.add(format.format(first.getTime()));
            first.add(Calendar.DAY_OF_MONTH, 1);
        }
        return dates;
    }
}
