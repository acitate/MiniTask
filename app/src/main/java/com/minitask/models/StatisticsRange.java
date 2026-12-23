package com.minitask.models;

/** Preset ranges offered on the Statistics screen; each ends today. */
public enum StatisticsRange {
    WEEK(7),
    MONTH(30),
    QUARTER(90),
    /** From the earliest task's creation date. */
    ALL(0);

    /** Number of days covered, including today; 0 for {@link #ALL}. */
    public final int days;

    StatisticsRange(int days) {
        this.days = days;
    }
}
