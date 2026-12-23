package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Arithmetic on local calendar dates ({@code yyyy-MM-dd}). Dates are handled as UTC midnights
 * internally so day counts are exact regardless of daylight-saving changes.
 */
public final class LocalDates {
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private LocalDates() { }

    @NonNull
    private static SimpleDateFormat dateFormat(@NonNull TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        format.setTimeZone(zone);
        return format;
    }

    @NonNull
    private static Calendar calendarOf(@NonNull String date) {
        try {
            Date parsed = dateFormat(UTC).parse(date);
            if (parsed == null) throw new IllegalArgumentException("Invalid date: " + date);
            Calendar calendar = Calendar.getInstance(UTC, Locale.US);
            calendar.setTime(parsed);
            return calendar;
        } catch (ParseException e) {
            throw new IllegalArgumentException("Invalid date: " + date, e);
        }
    }

    @NonNull
    private static String format(@NonNull Calendar calendar) {
        return dateFormat(UTC).format(calendar.getTime());
    }

    /** The date {@code days} after {@code date}; negative values go back. */
    @NonNull
    public static String addDays(@NonNull String date, int days) {
        Calendar calendar = calendarOf(date);
        calendar.add(Calendar.DAY_OF_MONTH, days);
        return format(calendar);
    }

    /** Whole days from {@code from} to {@code to}; negative when {@code to} is earlier. */
    public static int daysBetween(@NonNull String from, @NonNull String to) {
        long diff = calendarOf(to).getTimeInMillis() - calendarOf(from).getTimeInMillis();
        return (int) Math.round(diff / (double) DAY_MILLIS);
    }

    /** {@link Calendar#SUNDAY} through {@link Calendar#SATURDAY}. */
    public static int dayOfWeek(@NonNull String date) {
        return calendarOf(date).get(Calendar.DAY_OF_WEEK);
    }

    /** The latest date on or before {@code date} that falls on {@code firstDayOfWeek}. */
    @NonNull
    public static String startOfWeek(@NonNull String date, int firstDayOfWeek) {
        int back = (dayOfWeek(date) - firstDayOfWeek + 7) % 7;
        return addDays(date, -back);
    }

    /** The first day of {@code date}'s month. */
    @NonNull
    public static String startOfMonth(@NonNull String date) {
        return date.substring(0, 8) + "01";
    }

    /** The first day of the month after {@code date}'s month. */
    @NonNull
    public static String startOfNextMonth(@NonNull String date) {
        Calendar calendar = calendarOf(startOfMonth(date));
        calendar.add(Calendar.MONTH, 1);
        return format(calendar);
    }

    /** UTC midnight of {@code date} in epoch millis, as used by Material date pickers. */
    public static long toUtcMillis(@NonNull String date) {
        return calendarOf(date).getTimeInMillis();
    }

    /** The calendar date of a UTC-midnight epoch value, as returned by Material date pickers. */
    @NonNull
    public static String fromUtcMillis(long millis) {
        return dateFormat(UTC).format(new Date(millis));
    }

    /** Converts a stored UTC timestamp to the local date in {@code zone}, or null if unparseable. */
    @Nullable
    public static String localDateOf(@Nullable String utcTimestamp, @NonNull TimeZone zone) {
        if (utcTimestamp == null) return null;
        SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        input.setTimeZone(UTC);
        try {
            Date parsed = input.parse(utcTimestamp);
            return parsed == null ? null : dateFormat(zone).format(parsed);
        } catch (ParseException e) {
            return null;
        }
    }

    @NonNull
    public static String min(@NonNull String a, @NonNull String b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    @NonNull
    public static String max(@NonNull String a, @NonNull String b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
