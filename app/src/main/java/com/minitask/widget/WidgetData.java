package com.minitask.widget;

import android.content.Context;

import androidx.annotation.NonNull;

import com.minitask.database.DailyPlanRepository;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskOverviewService;
import com.minitask.services.TaskService;

/** Wires the shared application database into the read-only overview used by the widget. */
final class WidgetData {
    private WidgetData() { }

    @NonNull
    static TaskOverviewService overview(@NonNull Context context) {
        DatabaseHelper db = new DatabaseHelper(context.getApplicationContext());
        TaskService tasks = new TaskService(new TaskRepository(db));
        return new TaskOverviewService(tasks, new DailyPlanService(new DailyPlanRepository(db), tasks));
    }
}
