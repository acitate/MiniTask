package com.minitask.notifications;

import androidx.annotation.NonNull;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Injectable wall clock plus local-calendar arithmetic. All reminder times are computed in
 * the zone reported by {@link #zone()}, so timezone changes take effect on the next reconcile.
 */
public class ReminderClock {

    /** The device clock in the current default timezone. */
    public static final ReminderClock SYSTEM = new ReminderClock();

    public long now() { return System.currentTimeMillis(); }

    @NonNull public TimeZone zone() { return TimeZone.getDefault(); }

    /** Local calendar date (yyyy-MM-dd) of an instant. */
    @NonNull
    public final String dateOf(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(zone());
        return format.format(new Date(millis));
    }

    @NonNull public final String today() { return dateOf(now()); }

    /** Instant of a local wall-clock time on a date. Handles DST via Calendar. */
    public final long at(@NonNull String date, int minutesOfDay) {
        Calendar cal = startOf(date);
        cal.set(Calendar.HOUR_OF_DAY, minutesOfDay / 60);
        cal.set(Calendar.MINUTE, minutesOfDay % 60);
        return cal.getTimeInMillis();
    }

    @NonNull
    public final String addDays(@NonNull String date, int days) {
        Calendar cal = startOf(date);
        cal.add(Calendar.DAY_OF_MONTH, days);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(zone());
        return format.format(cal.getTime());
    }

    /** Start of the next local day after now. */
    public final long nextMidnight() {
        return startOf(addDays(today(), 1)).getTimeInMillis();
    }

    private Calendar startOf(String date) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        format.setTimeZone(zone());
        try {
            Date parsed = format.parse(date);
            Calendar cal = Calendar.getInstance(zone(), Locale.US);
            cal.setTime(parsed);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal;
        } catch (ParseException e) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format: " + date, e);
        }
    }
}
