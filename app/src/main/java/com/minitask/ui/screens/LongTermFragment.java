package com.minitask.ui.screens;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.services.TaskService;

import java.util.List;

/**
 * Fragment showing persistent long-term tasks and their subtasks.
 */
public class LongTermFragment extends BaseTaskListFragment {

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
    }

    @Override
    protected boolean supportsHierarchy() {
        return true;
    }

    @NonNull
    @Override
    protected List<Task> loadTasksFromSource() {
        return taskService.getLongTermTasks();
    }

    @Override
    protected void onCreateAction() {
        showTitleInputDialog(R.string.action_add_task, title -> {
            taskService.createTask(title, null, null, null, true);
            if (getView() != null) {
                loadTasks();
            }
        });
    }
}
