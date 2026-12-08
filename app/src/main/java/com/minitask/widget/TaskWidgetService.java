package com.minitask.widget;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.services.TaskOverviewService;

import java.util.ArrayList;
import java.util.List;

/** Supplies scrollable rows for the widget's Today and Long-term sections. */
public class TaskWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        String section = intent.getStringExtra(TodayTasksWidgetProvider.EXTRA_SECTION);
        return new SectionFactory(getApplicationContext(),
                TodayTasksWidgetProvider.SECTION_LONG_TERM.equals(section));
    }

    private static final class SectionFactory implements RemoteViewsFactory {
        private final Context context;
        private final boolean longTerm;
        private final List<TaskOverviewService.Entry> rows = new ArrayList<>();

        SectionFactory(Context context, boolean longTerm) {
            this.context = context;
            this.longTerm = longTerm;
        }

        @Override public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            rows.clear();
            TaskOverviewService overview = WidgetData.overview(context);
            if (longTerm) {
                rows.addAll(overview.getOpenLongTermTasks());
            } else {
                for (Task task : overview.getTodayPlan()) rows.add(new TaskOverviewService.Entry(task, 0));
            }
        }

        @Override public void onDestroy() { rows.clear(); }

        @Override public int getCount() { return rows.size(); }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_today_task_row);
            if (position < 0 || position >= rows.size()) return row;
            TaskOverviewService.Entry entry = rows.get(position);
            Task task = entry.task;
            boolean dark = TodayTasksWidgetProvider.isDarkTheme(context);
            int indent = Math.min(entry.depth, 3) * (int) (12 * context.getResources().getDisplayMetrics().density);
            row.setViewPadding(R.id.widget_task_row, indent, 0, 0, 0);
            row.setTextViewText(R.id.widget_task_title, task.getTitle());
            row.setTextColor(R.id.widget_task_title, context.getColor(task.isCompleted()
                    ? (dark ? R.color.secondary_text_dark : R.color.secondary_text_light)
                    : (dark ? R.color.primary_text_dark : R.color.primary_text_light)));
            row.setImageViewResource(R.id.widget_task_checkbox, task.isCompleted()
                    ? R.drawable.widget_checkbox_checked : R.drawable.widget_checkbox_open);

            Intent complete = new Intent();
            complete.putExtra(TodayTasksWidgetProvider.EXTRA_ITEM_ACTION, TodayTasksWidgetProvider.ITEM_ACTION_COMPLETE);
            complete.putExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID, task.getId());
            complete.putExtra(TodayTasksWidgetProvider.EXTRA_COMPLETED, !task.isCompleted());
            row.setOnClickFillInIntent(R.id.widget_task_checkbox, complete);

            Intent open = new Intent();
            open.putExtra(TodayTasksWidgetProvider.EXTRA_ITEM_ACTION, TodayTasksWidgetProvider.ITEM_ACTION_OPEN);
            open.putExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID, task.getId());
            row.setOnClickFillInIntent(R.id.widget_task_title, open);
            return row;
        }

        @Override public RemoteViews getLoadingView() { return null; }

        @Override public int getViewTypeCount() { return 1; }

        @Override
        public long getItemId(int position) {
            return position < rows.size() ? rows.get(position).task.getId() : position;
        }

        @Override public boolean hasStableIds() { return true; }
    }
}
