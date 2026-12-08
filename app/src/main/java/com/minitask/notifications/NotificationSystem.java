package com.minitask.notifications;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minitask.database.DailyPlanRepository;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;

/** Wires the testable scheduler to the shared database and platform services. */
public final class NotificationSystem {
    private NotificationSystem() { }

    @NonNull
    public static NotificationScheduler scheduler(@NonNull Context context) {
        Context app = context.getApplicationContext();
        DatabaseHelper db = new DatabaseHelper(app);
        TaskService tasks = new TaskService(new TaskRepository(db));
        DailyPlanService plans = new DailyPlanService(new DailyPlanRepository(db), tasks);
        return new NotificationScheduler(tasks, plans, NotificationPreferences.from(app),
                new AndroidAlarmScheduler(app), new SystemNotifier(app), ReminderClock.SYSTEM);
    }

    /** Whether notifications can currently be shown (permission granted and not blocked). */
    public static boolean canPost(@NonNull Context context) {
        return SystemNotifier.canPost(context.getApplicationContext());
    }
}
