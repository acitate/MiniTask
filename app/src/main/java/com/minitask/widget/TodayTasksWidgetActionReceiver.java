package com.minitask.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.services.TaskService;

/** Handles one-way completion actions from widget rows. */
public class TodayTasksWidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TodayTasksWidgetProvider.ACTION_COMPLETE_TASK.equals(intent.getAction())) return;
        int taskId = intent.getIntExtra(TodayTasksWidgetProvider.EXTRA_TASK_ID, -1);
        if (taskId < 0) return;
        boolean completed = intent.getBooleanExtra(TodayTasksWidgetProvider.EXTRA_COMPLETED, true);

        TaskService service = new TaskService(new TaskRepository(new DatabaseHelper(context)));
        Task task = service.getTaskById(taskId);
        // Set an explicit target state so duplicate broadcasts cannot toggle it twice.
        if (task != null && task.isCompleted() != completed) {
            service.setTaskCompleted(taskId, completed);
        }
        TodayTasksWidgetProvider.refreshAll(context);
    }
}
