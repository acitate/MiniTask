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
 * Fragment showing every task regardless of daily assignments or deadlines.
 */
public class AllTasksFragment extends BaseTaskListFragment {

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
    }

    @Override
    protected boolean supportsHierarchy() {
        return false;
    }

    @NonNull
    @Override
    protected List<Task> loadTasksFromSource() {
        return taskService.getAllTasks();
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
