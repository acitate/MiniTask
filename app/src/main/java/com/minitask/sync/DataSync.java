package com.minitask.sync;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minitask.notifications.NotificationSystem;
import com.minitask.widget.TodayTasksWidgetProvider;

/**
 * Single entry point invoked after tasks, assignments, or completion states change,
 * and when the date or timezone changes. Keeps every derived surface in sync with
 * the shared database.
 */
public final class DataSync {
    private DataSync() { }

    public static void onDataChanged(@NonNull Context context) {
        Context app = context.getApplicationContext();
        TodayTasksWidgetProvider.refreshAll(app);
        NotificationSystem.scheduler(app).reconcile();
    }
}
