package com.minitask.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.services.TaskService;
import com.minitask.sync.DataSync;
import com.minitask.ui.TaskDetailsActivity;

/** Handles completion and open actions from widget rows. */
public class TodayTasksWidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TodayTasksWidgetProvider.ACTION_WIDGET_ITEM.equals(intent.getAction())) return;
        int taskId = intent.getIntExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID, -1);
        if (taskId < 0) return;
        String action = intent.getStringExtra(TodayTasksWidgetProvider.EXTRA_ITEM_ACTION);

        if (TodayTasksWidgetProvider.ITEM_ACTION_OPEN.equals(action)) {
            Intent details = new Intent(context, TaskDetailsActivity.class);
            details.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, taskId);
            details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(details);
            return;
        }
        if (!TodayTasksWidgetProvider.ITEM_ACTION_COMPLETE.equals(action)) return;

        boolean completed = intent.getBooleanExtra(TodayTasksWidgetProvider.EXTRA_COMPLETED, true);
        TaskService service = new TaskService(new TaskRepository(new DatabaseHelper(context)));
        if (applyCompletion(service, taskId, completed)) DataSync.onDataChanged(context);
        else TodayTasksWidgetProvider.refreshAll(context);
    }

    /**
     * Sets an explicit target state so duplicate broadcasts cannot toggle it twice.
     * @return true when the stored task changed.
     */
    public static boolean applyCompletion(TaskService service, int taskId, boolean completed) {
        Task task = service.getTaskById(taskId);
        if (task == null || task.isCompleted() == completed) return false;
        return service.setTaskCompleted(taskId, completed) != null;
    }
}
