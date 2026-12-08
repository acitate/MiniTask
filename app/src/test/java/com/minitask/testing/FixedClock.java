package com.minitask.testing;

import com.minitask.notifications.ReminderClock;

import java.util.Calendar;
import java.util.TimeZone;

/** Controllable clock for scheduling tests. */
public class FixedClock extends ReminderClock {
    private long now;
    private TimeZone zone;

    public FixedClock(String zoneId, int year, int month, int day, int hour, int minute) {
        this.zone = TimeZone.getTimeZone(zoneId);
        set(year, month, day, hour, minute);
    }

    /** Sets local wall-clock time in the current zone. {@code month} is 1-based. */
    public void set(int year, int month, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(zone);
        cal.clear();
        cal.set(year, month - 1, day, hour, minute, 0);
        now = cal.getTimeInMillis();
    }

    public void setZone(String zoneId) { zone = TimeZone.getTimeZone(zoneId); }

    @Override public long now() { return now; }
    @Override public TimeZone zone() { return zone; }
}
