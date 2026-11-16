package com.minitask.ui.screens;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.minitask.R;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;
import com.minitask.ui.adapters.TaskAdapter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared logic for all four task-list screens.
 * Subclasses provide the data source and creation behavior.
 */
public abstract class BaseTaskListFragment extends Fragment implements TaskAdapter.TaskListener {

    protected TaskService taskService;
    protected DailyPlanService dailyPlanService;

    private TaskAdapter openAdapter;
    private TaskAdapter completedAdapter;
    private TextView emptyView;
    private View completedSeparator;
    private View completedHeaderContainer;
    private ImageButton completedToggleButton;
    private RecyclerView completedRecycler;

    protected boolean completedExpanded = true;
    protected final Set<Integer> expandedIds = new HashSet<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_task_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        DatabaseHelper dbHelper = new DatabaseHelper(requireContext());
        TaskRepository taskRepository = new TaskRepository(dbHelper);
        DailyPlanRepository dailyPlanRepository = new DailyPlanRepository(dbHelper);
        taskService = new TaskService(taskRepository);
        dailyPlanService = new DailyPlanService(dailyPlanRepository, taskService);

        emptyView = view.findViewById(R.id.empty_view);
        completedSeparator = view.findViewById(R.id.completed_separator);
        completedHeaderContainer = view.findViewById(R.id.completed_header_container);
        completedToggleButton = view.findViewById(R.id.completed_toggle_button);
        completedRecycler = view.findViewById(R.id.completed_tasks_recycler);

        RecyclerView openRecycler = view.findViewById(R.id.open_tasks_recycler);
        openRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        completedRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));

        openAdapter = new TaskAdapter(this);
        completedAdapter = new TaskAdapter(this);
        openRecycler.setAdapter(openAdapter);
        completedRecycler.setAdapter(completedAdapter);

        completedHeaderContainer.setOnClickListener(v -> {
            completedExpanded = !completedExpanded;
            completedToggleButton.setImageResource(
                    completedExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
            loadTasks();
        });

        FloatingActionButton fab = view.findViewById(R.id.fab_add_task);
        fab.setOnClickListener(v -> onCreateAction());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadTasks();
    }

    /**
     * Returns the full ordered list of tasks to display.
     */
    @NonNull
    protected abstract List<Task> loadTasksFromSource();

    /**
     * Returns true if this screen displays a task hierarchy with expandable subtasks.
     */
    protected boolean supportsHierarchy() {
        return false;
    }

    /**
     * Called when the FAB is clicked.
     */
    protected abstract void onCreateAction();

    protected void loadTasks() {
        List<Task> tasks = loadTasksFromSource();
        List<Task> open = new ArrayList<>();
        List<Task> completed = new ArrayList<>();
        for (Task task : tasks) {
            if (task.isCompleted()) {
                completed.add(task);
            } else {
                open.add(task);
            }
        }

        if (supportsHierarchy()) {
            openAdapter.submitHierarchy(open, expandedIds);
            completedAdapter.submitHierarchy(completed, expandedIds);
        } else {
            openAdapter.submitFlatList(open);
            completedAdapter.submitFlatList(completed);
        }

        boolean hasOpen = !open.isEmpty();
        boolean hasCompleted = !completed.isEmpty();
        boolean hasAny = hasOpen || hasCompleted;

        emptyView.setVisibility(hasAny ? View.GONE : View.VISIBLE);
        boolean showCompleted = hasCompleted && completedExpanded;
        completedRecycler.setVisibility(showCompleted ? View.VISIBLE : View.GONE);
        completedSeparator.setVisibility(hasAny && hasCompleted ? View.VISIBLE : View.GONE);
        completedHeaderContainer.setVisibility(hasAny && hasCompleted ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onTaskClicked(Task task) {
        // Task details screen wired in Phase 4
    }

    @Override
    public void onTaskChecked(Task task, boolean isChecked) {
        taskService.setTaskCompleted(task.getId(), isChecked);
        loadTasks();
    }

    @Override
    public void onTaskExpandClicked(Task task) {
        if (!supportsHierarchy()) {
            return;
        }
        if (expandedIds.contains(task.getId())) {
            expandedIds.remove(task.getId());
        } else {
            expandedIds.add(task.getId());
        }
        loadTasks();
    }

    protected void showTitleInputDialog(int titleRes, OnTitleSubmittedListener listener) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle(titleRes);
        final android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setHint(R.string.hint_title);
        builder.setView(input);
        builder.setPositiveButton(R.string.action_save, (dialog, which) -> {
            String title = input.getText().toString().trim();
            if (!title.isEmpty()) {
                listener.onTitleSubmitted(title);
            }
        });
        builder.setNegativeButton(R.string.action_cancel, null);
        builder.show();
    }

    protected interface OnTitleSubmittedListener {
        void onTitleSubmitted(String title);
    }
}
