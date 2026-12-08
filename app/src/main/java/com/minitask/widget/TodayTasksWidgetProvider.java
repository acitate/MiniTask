package com.minitask.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;

import com.minitask.R;
import com.minitask.services.TaskOverviewService;
import com.minitask.theme.ThemePreferences;
import com.minitask.ui.MainActivity;

/**
 * Home-screen widget split into two independently scrolling sections:
 * today's manual plan on the left and open long-term tasks on the right.
 */
public class TodayTasksWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_WIDGET_ITEM = "com.minitask.widget.ITEM_ACTION";
    public static final String EXTRA_ITEM_ACTION = "widget_item_action";
    public static final String ITEM_ACTION_COMPLETE = "complete";
    public static final String ITEM_ACTION_OPEN = "open";
    public static final String EXTRA_TASK_ID = "widget_task_id";
    public static final String EXTRA_COMPLETED = "widget_task_completed";

    static final String SECTION_TODAY = "today";
    static final String SECTION_LONG_TERM = "long_term";
    static final String EXTRA_SECTION = "widget_section";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateWidget(context, manager, id);
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_today_list);
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_long_term_list);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)) {
            com.minitask.sync.DataSync.onDataChanged(context);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id,
                                          Bundle newOptions) {
        updateWidget(context, manager, id);
    }

    /** Rebuilds every placed widget from the current database state. */
    public static void refreshAll(@NonNull Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodayTasksWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        for (int id : ids) updateWidget(context, manager, id);
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_today_list);
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_long_term_list);
    }

    private static void updateWidget(Context context, AppWidgetManager manager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today_tasks);
        boolean dark = isDarkTheme(context);
        int background = context.getColor(dark ? R.color.card_background_dark : R.color.card_background_light);
        int primary = context.getColor(dark ? R.color.primary_text_dark : R.color.primary_text_light);
        int secondary = context.getColor(dark ? R.color.secondary_text_dark : R.color.secondary_text_light);
        int separator = context.getColor(dark ? R.color.separator_dark : R.color.separator_light);
        views.setInt(R.id.widget_root, "setBackgroundColor", background);
        views.setInt(R.id.widget_header_separator, "setBackgroundColor", separator);
        views.setInt(R.id.widget_section_divider, "setBackgroundColor", separator);
        views.setTextColor(R.id.widget_app_header, primary);
        for (int id : new int[]{R.id.widget_today_header, R.id.widget_long_term_header,
                R.id.widget_today_count, R.id.widget_long_term_count,
                R.id.widget_today_empty, R.id.widget_long_term_empty}) {
            views.setTextColor(id, secondary);
        }

        views.setOnClickPendingIntent(R.id.widget_app_header, appIntent(context, null, 0));
        views.setOnClickPendingIntent(R.id.widget_today_header,
                appIntent(context, MainActivity.DESTINATION_TODAY, 1));
        views.setOnClickPendingIntent(R.id.widget_long_term_header,
                appIntent(context, MainActivity.DESTINATION_LONG_TERM, 2));

        bindSection(context, views, widgetId, SECTION_TODAY, R.id.widget_today_list,
                R.id.widget_today_empty);
        bindSection(context, views, widgetId, SECTION_LONG_TERM, R.id.widget_long_term_list,
                R.id.widget_long_term_empty);

        TaskOverviewService overview = WidgetData.overview(context);
        int todayRemaining = overview.countOpen(overview.getTodayPlan());
        int longTermRemaining = overview.getOpenLongTermTasks().size();
        views.setTextViewText(R.id.widget_today_count, remaining(context, todayRemaining));
        views.setTextViewText(R.id.widget_long_term_count, remaining(context, longTermRemaining));
        views.setViewVisibility(R.id.widget_today_count, View.VISIBLE);
        views.setViewVisibility(R.id.widget_long_term_count, View.VISIBLE);

        manager.updateAppWidget(widgetId, views);
    }

    @SuppressWarnings("deprecation") // RemoteCollectionItems requires API 31; minSdk is 24.
    private static void bindSection(Context context, RemoteViews views, int widgetId, String section,
                                    int listId, int emptyId) {
        Intent adapter = new Intent(context, TaskWidgetService.class);
        adapter.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        adapter.putExtra(EXTRA_SECTION, section);
        // A distinct data URI keeps one factory per widget and section.
        adapter.setData(Uri.parse("minitask://widget/" + widgetId + "/" + section));
        views.setRemoteAdapter(listId, adapter);
        views.setEmptyView(listId, emptyId);
        views.setPendingIntentTemplate(listId, itemTemplate(context, section));
    }

    static String remaining(Context context, int count) {
        return context.getResources().getQuantityString(R.plurals.tasks_remaining, count, count);
    }

    static boolean isDarkTheme(Context context) {
        String mode = context.getSharedPreferences("minitask_theme", Context.MODE_PRIVATE)
                .getString("theme_mode", ThemePreferences.MODE_SYSTEM);
        if (ThemePreferences.MODE_DARK.equals(mode)) return true;
        if (ThemePreferences.MODE_LIGHT.equals(mode)) return false;
        return (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static PendingIntent appIntent(Context context, String destination, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (destination != null) intent.putExtra(MainActivity.EXTRA_DESTINATION, destination);
        return PendingIntent.getActivity(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Collection rows fill in the task id and action; the template must therefore be mutable. */
    private static PendingIntent itemTemplate(Context context, String section) {
        Intent intent = new Intent(context, TodayTasksWidgetActionReceiver.class);
        intent.setAction(ACTION_WIDGET_ITEM);
        int mutable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
        return PendingIntent.getBroadcast(context, SECTION_TODAY.equals(section) ? 10 : 11, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | mutable);
    }
}
