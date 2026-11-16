package com.minitask.ui.screens;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.Task;
import com.minitask.services.DailyPlanService;

import java.util.List;

/**
 * Fragment showing tasks manually assigned to the current calendar date.
 */
public class TodayFragment extends BaseTaskListFragment {

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
    }

    @NonNull
    @Override
    protected List<Task> loadTasksFromSource() {
        return dailyPlanService.getTodayTasks();
    }

    @Override
    protected void onCreateAction() {
        showTitleInputDialog(R.string.action_add_task, title -> {
            dailyPlanService.createTaskForDate(title, dailyPlanService.getTodayDate(), null, null);
            loadTasks();
        });
    }
}
