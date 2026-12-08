package com.minitask.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.minitask.sync.DataSync;

/** Receives MiniTask's own alarms and notification callbacks (not exported). */
public class NotificationReceiver extends BroadcastReceiver {
    static final String ACTION_ALARM_PREFIX = "com.minitask.notifications.ALARM_";
    static final String ACTION_SUMMARY_DISMISSED = "com.minitask.notifications.SUMMARY_DISMISSED";
    static final String EXTRA_REMINDER_DATE = "reminder_date";
    static final String EXTRA_SIGNATURE = "signature";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null) return;
        if (ACTION_SUMMARY_DISMISSED.equals(action)) {
            String signature = intent.getStringExtra(EXTRA_SIGNATURE);
            if (signature != null) NotificationSystem.scheduler(context).onPersistentDismissed(signature);
            return;
        }
        if (!action.startsWith(ACTION_ALARM_PREFIX)) return;
        String kind = action.substring(ACTION_ALARM_PREFIX.length());
        String date = intent.getStringExtra(EXTRA_REMINDER_DATE);
        if (AlarmScheduler.Kind.DEADLINE.name().equals(kind) && date != null) {
            NotificationSystem.scheduler(context).onDeadlineAlarm(date);
        } else if (AlarmScheduler.Kind.DAILY_PLAN.name().equals(kind) && date != null) {
            NotificationSystem.scheduler(context).onPlanAlarm(date);
        } else if (AlarmScheduler.Kind.DAY_CHANGE.name().equals(kind)) {
            DataSync.onDataChanged(context);
        }
    }
}
