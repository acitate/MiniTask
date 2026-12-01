package com.minitask.ui.screens;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.ItemTouchHelper;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.minitask.R;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.DailyPlanService;
import com.minitask.widget.TodayTasksWidgetProvider;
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
    private TextView openHeader;
    private View completedSeparator;
    private View completedHeaderContainer;
    private ImageButton completedToggleButton;
    private RecyclerView completedRecycler;
    private TaskAdapter expiredAdapter;
    private View expiredSeparator;
    private View expiredHeaderContainer;
    private ImageButton expiredToggleButton;
    private RecyclerView expiredRecycler;

    protected boolean completedExpanded = true;
    protected boolean expiredExpanded = true;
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
        openHeader = view.findViewById(R.id.section_header_open);
        completedSeparator = view.findViewById(R.id.completed_separator);
        completedHeaderContainer = view.findViewById(R.id.completed_header_container);
        completedToggleButton = view.findViewById(R.id.completed_toggle_button);
        completedRecycler = view.findViewById(R.id.completed_tasks_recycler);
        expiredSeparator = view.findViewById(R.id.expired_separator);
        expiredHeaderContainer = view.findViewById(R.id.expired_header_container);
        expiredToggleButton = view.findViewById(R.id.expired_toggle_button);
        expiredRecycler = view.findViewById(R.id.expired_tasks_recycler);

        RecyclerView openRecycler = view.findViewById(R.id.open_tasks_recycler);
        openRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        completedRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        expiredRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));

        openAdapter = new TaskAdapter(this);
        completedAdapter = new TaskAdapter(this);
        expiredAdapter = new TaskAdapter(this);
        openRecycler.setAdapter(openAdapter);
        completedRecycler.setAdapter(completedAdapter);
        expiredRecycler.setAdapter(expiredAdapter);
        if (getDailyPlanDate() != null) {
            attachReordering(openRecycler, openAdapter);
            attachReordering(completedRecycler, completedAdapter);
            attachReordering(expiredRecycler, expiredAdapter);
        }

        completedHeaderContainer.setOnClickListener(v -> {
            completedExpanded = !completedExpanded;
            completedToggleButton.setImageResource(
                    completedExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
            loadTasks();
        });
        expiredHeaderContainer.setOnClickListener(v -> {
            expiredExpanded = !expiredExpanded;
            expiredToggleButton.setImageResource(
                    expiredExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
            loadTasks();
        });

        FloatingActionButton fab = view.findViewById(R.id.fab_add_task);
        fab.setOnClickListener(v -> onCreateAction());
    }

    @Override
    public void onResume() {
        super.onResume();
        android.content.IntentFilter filter = new android.content.IntentFilter();
        filter.addAction(android.content.Intent.ACTION_DATE_CHANGED);
        filter.addAction(android.content.Intent.ACTION_TIME_CHANGED);
        filter.addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED);
        androidx.core.content.ContextCompat.registerReceiver(requireContext(), dateReceiver,
                filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
        loadTasks();
    }

    @Override public void onPause() {
        requireContext().unregisterReceiver(dateReceiver);
        super.onPause();
    }

    private final android.content.BroadcastReceiver dateReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, android.content.Intent intent) {
            loadTasks();
        }
    };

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

    @Nullable
    protected String getDailyPlanDate() { return null; }

    private void attachReordering(RecyclerView recycler, TaskAdapter adapter) {
        ItemTouchHelper helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView list, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                adapter.moveItem(from.getBindingAdapterPosition(), to.getBindingAdapterPosition());
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) { }
        });
        helper.attachToRecyclerView(recycler);
    }

    /**
     * Called when the FAB is clicked.
     */
    protected abstract void onCreateAction();

    protected void loadTasks() {
        List<Task> tasks = loadTasksFromSource();
        List<Task> open = new ArrayList<>();
        List<Task> completed = new ArrayList<>();
        List<Task> expired = new ArrayList<>();
        for (Task task : tasks) {
            TaskState state = getDailyPlanDate() == null
                    ? taskService.getTaskState(task)
                    : dailyPlanService.getAssignmentState(task, getDailyPlanDate());
            if (state == TaskState.COMPLETED) {
                completed.add(task);
            } else if (state == TaskState.EXPIRED) {
                expired.add(task);
            } else {
                open.add(task);
            }
        }

        if (supportsHierarchy()) {
            openAdapter.submitHierarchy(open, expandedIds, TaskState.OPEN);
            completedAdapter.submitHierarchy(completed, expandedIds, TaskState.COMPLETED);
            expiredAdapter.submitHierarchy(expired, expandedIds, TaskState.EXPIRED);
        } else {
            openAdapter.submitFlatList(open, TaskState.OPEN);
            completedAdapter.submitFlatList(completed, TaskState.COMPLETED);
            expiredAdapter.submitFlatList(expired, TaskState.EXPIRED);
        }

        boolean hasOpen = !open.isEmpty();
        boolean hasCompleted = !completed.isEmpty();
        boolean hasExpired = !expired.isEmpty();
        boolean hasAny = hasOpen || hasCompleted || hasExpired;

        emptyView.setVisibility(hasAny ? View.GONE : View.VISIBLE);
        openHeader.setVisibility(hasOpen ? View.VISIBLE : View.GONE);
        boolean showCompleted = hasCompleted && completedExpanded;
        completedRecycler.setVisibility(showCompleted ? View.VISIBLE : View.GONE);
        completedSeparator.setVisibility(hasOpen && hasCompleted ? View.VISIBLE : View.GONE);
        completedHeaderContainer.setVisibility(hasAny && hasCompleted ? View.VISIBLE : View.GONE);
        expiredRecycler.setVisibility(hasExpired && expiredExpanded ? View.VISIBLE : View.GONE);
        expiredHeaderContainer.setVisibility(hasExpired ? View.VISIBLE : View.GONE);
        expiredSeparator.setVisibility(hasExpired && (hasOpen || hasCompleted) ? View.VISIBLE : View.GONE);
        TodayTasksWidgetProvider.refreshAll(requireContext());
    }

    @Override
    public void onTaskClicked(Task task) {
        android.content.Intent intent = new android.content.Intent(
                requireContext(), com.minitask.ui.TaskDetailsActivity.class);
        intent.putExtra(com.minitask.ui.TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
        startActivity(intent);
    }

    @Override
    public void onTaskChecked(Task task, boolean isChecked, View taskRow) {
        taskService.setTaskCompleted(task.getId(), isChecked);

        TextView title = taskRow.findViewById(R.id.task_title);
        View dueDate = taskRow.findViewById(R.id.task_due_date);
        View checkbox = taskRow.findViewById(R.id.task_checkbox);
        View expandIndicator = taskRow.findViewById(R.id.task_expand_indicator);
        float targetTitleAlpha = isChecked ? 0.55f : 1.0f;
        float targetDetailAlpha = isChecked ? 0.65f : 1.0f;
        int strikeFlag = android.graphics.Paint.STRIKE_THRU_TEXT_FLAG;

        title.animate().alpha(0.08f).setDuration(90).withEndAction(() -> {
            int flags = title.getPaintFlags();
            title.setPaintFlags(isChecked ? flags | strikeFlag : flags & ~strikeFlag);
            title.animate().alpha(targetTitleAlpha).setDuration(130).start();
        }).start();
        dueDate.animate().alpha(targetDetailAlpha).setDuration(220).start();
        checkbox.animate().alpha(targetDetailAlpha).setDuration(220).start();
        expandIndicator.animate().alpha(targetDetailAlpha).setDuration(220).start();

        float density = taskRow.getResources().getDisplayMetrics().density;
        float slideDistance = 56f * density * (isChecked ? 1 : -1);
        taskRow.setEnabled(false);
        checkbox.setEnabled(false);
        expandIndicator.setEnabled(false);
        taskRow.animate()
                .translationYBy(slideDistance)
                .alpha(0.82f)
                .setDuration(240)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        taskRow.animate().setListener(null);
                        taskRow.setEnabled(true);
                        checkbox.setEnabled(true);
                        expandIndicator.setEnabled(true);
                        title.setAlpha(targetTitleAlpha);
                        dueDate.setAlpha(targetDetailAlpha);
                        checkbox.setAlpha(targetDetailAlpha);
                        expandIndicator.setAlpha(targetDetailAlpha);
                        if (isAdded()) {
                            loadTasks();
                        }
                    }
                })
                .start();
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

    @Override
    public void onTaskOrderChanged() {
        String date = getDailyPlanDate();
        if (date == null) return;
        List<Integer> ids = new ArrayList<>();
        for (Task task : openAdapter.getTasks()) ids.add(task.getId());
        for (Task task : completedAdapter.getTasks()) ids.add(task.getId());
        for (Task task : expiredAdapter.getTasks()) ids.add(task.getId());
        dailyPlanService.reorderTasksInDate(date, ids);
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

    protected void showDailyTaskOptions(String date) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.action_add_task)
                .setItems(new CharSequence[]{getString(R.string.action_add_task),
                        getString(R.string.action_add_existing)}, (dialog, choice) -> {
                    if (choice == 0) {
                        showTitleInputDialog(R.string.action_add_task, title -> {
                            dailyPlanService.createTaskForDate(title, date, null, null);
                            loadTasks();
                        });
                    } else {
                        showExistingTaskPicker(date);
                    }
                }).show();
    }

    private void showExistingTaskPicker(String date) {
        List<Task> available = new ArrayList<>();
        for (Task task : taskService.getAllTasks()) {
            if (!dailyPlanService.isTaskAssignedToDate(task.getId(), date)) available.add(task);
        }
        if (available.isEmpty()) {
            android.widget.Toast.makeText(requireContext(), R.string.no_tasks_to_add,
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence[] labels = new CharSequence[available.size()];
        for (int i = 0; i < available.size(); i++) labels[i] = available.get(i).getTitle();
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.action_add_existing)
                .setItems(labels, (dialog, index) -> {
                    dailyPlanService.addExistingTask(available.get(index).getId(), date);
                    loadTasks();
                }).show();
    }

    protected interface OnTitleSubmittedListener {
        void onTitleSubmitted(String title);
    }
}
