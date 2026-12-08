package com.minitask.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Abstraction over AlarmManager: at most one pending alarm exists per kind. */
public interface AlarmScheduler {

    enum Kind {
        /** Fires on the day before deadlines, at the configured deadline reminder time. */
        DEADLINE,
        /** Fires on the evening before planned days, at the configured plan reminder time. */
        DAILY_PLAN,
        /** Fires at local midnight to roll Today over in the widget and persistent summary. */
        DAY_CHANGE
    }

    /** Replaces any pending alarm of this kind. {@code reminderDate} is the local date it covers. */
    void schedule(@NonNull Kind kind, long triggerAtMillis, @Nullable String reminderDate);

    void cancel(@NonNull Kind kind);
}
