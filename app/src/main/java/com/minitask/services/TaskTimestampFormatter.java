package com.minitask.services;

import androidx.annotation.Nullable;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Formats stored UTC timestamps for display in the device's local timezone. */
public final class TaskTimestampFormatter {
    private TaskTimestampFormatter() { }

    @Nullable
    private static Date parse(@Nullable String value) {
        if (value == null) return null;
        SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        input.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return input.parse(value);
        } catch (ParseException e) {
            return null;
        }
    }

    @Nullable
    public static String completionDate(@Nullable String value) {
        Date date = parse(value);
        return date == null ? null : new SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(date);
    }

    @Nullable
    public static String dateTime(@Nullable String value) {
        Date date = parse(value);
        return date == null ? null : new SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(date);
    }
}
