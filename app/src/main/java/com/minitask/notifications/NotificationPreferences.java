package com.minitask.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Persisted notification settings and de-duplication bookkeeping. */
public class NotificationPreferences {
    public static final String FILE = "minitask_notifications";

    static final String KEY_PERSISTENT = "persistent_enabled";
    static final String KEY_DEADLINE = "deadline_enabled";
    static final String KEY_PLAN = "plan_enabled";
    static final String KEY_DEADLINE_TIME = "deadline_time_minutes";
    static final String KEY_PLAN_TIME = "plan_time_minutes";
    static final String KEY_DEADLINE_LAST = "deadline_last_reminder_date";
    static final String KEY_PLAN_LAST = "plan_last_reminder_date";
    static final String KEY_PERSISTENT_DISMISSED = "persistent_dismissed_signature";
    static final String KEY_PERMISSION_ASKED = "permission_requested";

    public static final boolean DEFAULT_PERSISTENT = false;
    public static final boolean DEFAULT_DEADLINE = true;
    public static final boolean DEFAULT_PLAN = false;
    /** Minutes after local midnight. */
    public static final int DEFAULT_DEADLINE_TIME = 9 * 60;
    public static final int DEFAULT_PLAN_TIME = 20 * 60;

    private final SharedPreferences prefs;

    public NotificationPreferences(@NonNull SharedPreferences prefs) {
        this.prefs = prefs;
    }

    @NonNull
    public static NotificationPreferences from(@NonNull Context context) {
        return new NotificationPreferences(context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE));
    }

    public boolean isPersistentEnabled() { return prefs.getBoolean(KEY_PERSISTENT, DEFAULT_PERSISTENT); }
    public boolean isDeadlineEnabled() { return prefs.getBoolean(KEY_DEADLINE, DEFAULT_DEADLINE); }
    public boolean isPlanEnabled() { return prefs.getBoolean(KEY_PLAN, DEFAULT_PLAN); }
    public int getDeadlineTime() { return prefs.getInt(KEY_DEADLINE_TIME, DEFAULT_DEADLINE_TIME); }
    public int getPlanTime() { return prefs.getInt(KEY_PLAN_TIME, DEFAULT_PLAN_TIME); }

    public boolean anyEnabled() {
        return isPersistentEnabled() || isDeadlineEnabled() || isPlanEnabled();
    }

    public void setPersistentEnabled(boolean enabled) {
        // Re-enabling must show the summary again even if it was dismissed earlier.
        prefs.edit().putBoolean(KEY_PERSISTENT, enabled).remove(KEY_PERSISTENT_DISMISSED).apply();
    }

    public void setDeadlineEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_DEADLINE, enabled).apply(); }
    public void setPlanEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_PLAN, enabled).apply(); }

    public void setDeadlineTime(int minutesOfDay) {
        prefs.edit().putInt(KEY_DEADLINE_TIME, clampMinutes(minutesOfDay)).apply();
    }

    public void setPlanTime(int minutesOfDay) {
        prefs.edit().putInt(KEY_PLAN_TIME, clampMinutes(minutesOfDay)).apply();
    }

    /** Last reminder date (yyyy-MM-dd) whose deadline reminders were already delivered. */
    @NonNull public String getLastDeadlineReminderDate() { return prefs.getString(KEY_DEADLINE_LAST, ""); }
    public void setLastDeadlineReminderDate(@NonNull String date) { prefs.edit().putString(KEY_DEADLINE_LAST, date).apply(); }

    /** Last reminder date (yyyy-MM-dd) whose daily-plan reminder was already delivered. */
    @NonNull public String getLastPlanReminderDate() { return prefs.getString(KEY_PLAN_LAST, ""); }
    public void setLastPlanReminderDate(@NonNull String date) { prefs.edit().putString(KEY_PLAN_LAST, date).apply(); }

    /** Content signature of the persistent summary the user swiped away, if any. */
    @Nullable public String getDismissedPersistentSignature() { return prefs.getString(KEY_PERSISTENT_DISMISSED, null); }
    public void setDismissedPersistentSignature(@Nullable String signature) {
        prefs.edit().putString(KEY_PERSISTENT_DISMISSED, signature).apply();
    }

    public boolean wasPermissionRequested() { return prefs.getBoolean(KEY_PERMISSION_ASKED, false); }
    public void setPermissionRequested() { prefs.edit().putBoolean(KEY_PERMISSION_ASKED, true).apply(); }

    private static int clampMinutes(int minutes) {
        return Math.max(0, Math.min(24 * 60 - 1, minutes));
    }

    @NonNull
    public static String formatTime(int minutesOfDay) {
        return String.format(java.util.Locale.US, "%02d:%02d", minutesOfDay / 60, minutesOfDay % 60);
    }
}
