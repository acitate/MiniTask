package com.minitask.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

import com.minitask.R;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;
import com.minitask.theme.ThemePreferences;
import com.minitask.ui.MainActivity;

import java.util.List;

/** Native home-screen widget showing open tasks assigned to the current local date. */
public class TodayTasksWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_COMPLETE_TASK = "com.minitask.widget.COMPLETE_TASK";
    public static final String EXTRA_TASK_ID = "widget_task_id";
    public static final String EXTRA_COMPLETED = "widget_task_completed";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateWidget(context, manager, id);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)) {
            refreshAll(context);
        }
    }

    public static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayTasksWidgetProvider.class));
        for (int id : ids) updateWidget(context, manager, id);
    }

    private static void updateWidget(Context context, AppWidgetManager manager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today_tasks);
        views.removeAllViews(R.id.widget_task_list);
        views.setOnClickPendingIntent(R.id.widget_task_list, appIntent(context));
        boolean dark = isDarkTheme(context);
        views.setInt(R.id.widget_task_list, "setBackgroundColor", context.getColor(dark
                ? R.color.card_background_dark : R.color.card_background_light));

        DatabaseHelper db = new DatabaseHelper(context);
        TaskService tasks = new TaskService(new TaskRepository(db));
        DailyPlanService plans = new DailyPlanService(new DailyPlanRepository(db), tasks);
        List<Task> today = plans.getTodayTasks();
        int maxRows = rowCapacity(manager.getAppWidgetOptions(widgetId));
        int added = 0;
        for (Task task : today) {
            TaskState state = plans.getAssignmentState(task, plans.getTodayDate());
            if (state == TaskState.EXPIRED) continue;
            if (added >= maxRows) break;

            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_today_task_row);
            row.setTextViewText(R.id.widget_task_title, task.getTitle());
            row.setImageViewResource(R.id.widget_task_checkbox, task.isCompleted()
                    ? R.drawable.widget_checkbox_checked : R.drawable.widget_checkbox_open);
            row.setTextColor(R.id.widget_task_title, context.getColor(dark
                    ? R.color.primary_text_dark : R.color.primary_text_light));
            row.setOnClickPendingIntent(R.id.widget_task_title, appIntent(context));
            row.setOnClickPendingIntent(R.id.widget_task_row, appIntent(context));
            row.setOnClickPendingIntent(R.id.widget_task_checkbox,
                    completionIntent(context, task.getId(), !task.isCompleted()));
            views.addView(R.id.widget_task_list, row);
            added++;
        }
        manager.updateAppWidget(widgetId, views);
    }

    private static boolean isDarkTheme(Context context) {
        String mode = context.getSharedPreferences("minitask_theme", Context.MODE_PRIVATE)
                .getString("theme_mode", ThemePreferences.MODE_SYSTEM);
        if (ThemePreferences.MODE_DARK.equals(mode)) return true;
        if (ThemePreferences.MODE_LIGHT.equals(mode)) return false;
        return (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static int rowCapacity(Bundle options) {
        if (options == null) return 1;
        int height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 48));
        return Math.max(1, (height - 8) / 44);
    }

    private static PendingIntent appIntent(Context context) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent completionIntent(Context context, int taskId, boolean completed) {
        Intent intent = new Intent(context, TodayTasksWidgetActionReceiver.class);
        intent.setAction(ACTION_COMPLETE_TASK);
        intent.putExtra(EXTRA_TASK_ID, taskId);
        intent.putExtra(EXTRA_COMPLETED, completed);
        return PendingIntent.getBroadcast(context, taskId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
