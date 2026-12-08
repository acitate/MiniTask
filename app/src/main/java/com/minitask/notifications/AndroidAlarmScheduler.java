package com.minitask.notifications;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * AlarmManager-backed scheduler. Uses windowed (inexact) alarms so no exact-alarm permission
 * is required; one PendingIntent per kind guarantees a single pending alarm per category.
 */
class AndroidAlarmScheduler implements AlarmScheduler {
    /** Reminders may arrive up to this long after the configured time. */
    static final long WINDOW_MILLIS = 15 * 60 * 1000L;

    private final Context context;

    AndroidAlarmScheduler(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void schedule(@NonNull Kind kind, long triggerAtMillis, @Nullable String reminderDate) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        PendingIntent operation = PendingIntent.getBroadcast(context, kind.ordinal(),
                intent(kind, reminderDate), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, WINDOW_MILLIS, operation);
    }

    @Override
    public void cancel(@NonNull Kind kind) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent existing = PendingIntent.getBroadcast(context, kind.ordinal(),
                intent(kind, null), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (existing == null) return;
        if (manager != null) manager.cancel(existing);
        existing.cancel();
    }

    private Intent intent(Kind kind, String reminderDate) {
        Intent intent = new Intent(context, NotificationReceiver.class);
        intent.setAction(NotificationReceiver.ACTION_ALARM_PREFIX + kind.name());
        if (reminderDate != null) intent.putExtra(NotificationReceiver.EXTRA_REMINDER_DATE, reminderDate);
        return intent;
    }
}
