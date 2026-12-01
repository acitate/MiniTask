package com.minitask.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.minitask.R;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;
import com.minitask.services.TaskTimestampFormatter;

import java.util.Calendar;

/** Task editor and hierarchy entry point. */
public class TaskDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_TASK_ID = "task_id";

    private TaskService tasks;
    private DailyPlanService plans;
    private int taskId;
    private String dueDate;
    private EditText titleInput;
    private EditText notesInput;
    private TextView deadlineLabel;
    private LinearLayout children;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_task_details);
        DatabaseHelper db = new DatabaseHelper(this);
        tasks = new TaskService(new TaskRepository(db));
        plans = new DailyPlanService(new DailyPlanRepository(db), tasks);
        taskId = getIntent().getIntExtra(EXTRA_TASK_ID, -1);
        titleInput = findViewById(R.id.details_title);
        notesInput = findViewById(R.id.details_notes);
        deadlineLabel = findViewById(R.id.details_deadline_label);
        children = findViewById(R.id.details_children);
        Task task = tasks.getTaskById(taskId);
        if (task == null) { finish(); return; }
        titleInput.setText(task.getTitle());
        notesInput.setText(task.getNotes());
        TextView addedAt = findViewById(R.id.details_added_at);
        String addedAtText = TaskTimestampFormatter.dateTime(task.getAddedAt());
        if (addedAtText != null) addedAt.setText(getString(R.string.details_added_at, addedAtText));
        TextView completedAt = findViewById(R.id.details_completed_at);
        String completedAtText = TaskTimestampFormatter.dateTime(task.getCompletedAt());
        if (completedAtText != null) {
            completedAt.setText(getString(R.string.details_completed_at, completedAtText));
            completedAt.setVisibility(android.view.View.VISIBLE);
        }
        dueDate = task.getDueDate();
        updateDeadlineLabel();

        findViewById(R.id.details_deadline).setOnClickListener(v -> showDatePicker());
        findViewById(R.id.details_clear_deadline).setOnClickListener(v -> {
            dueDate = null;
            updateDeadlineLabel();
        });
        findViewById(R.id.details_save).setOnClickListener(v -> save());
        findViewById(R.id.details_delete).setOnClickListener(v -> confirmDelete());
        findViewById(R.id.details_add_subtask).setOnClickListener(v -> addSubtask());
        findViewById(R.id.details_add_today).setOnClickListener(v -> addToPlan(plans.getTodayDate()));
        findViewById(R.id.details_add_tomorrow).setOnClickListener(v -> addToPlan(plans.getTomorrowDate()));
        findViewById(R.id.details_remove_today).setOnClickListener(v -> removeFromPlan(plans.getTodayDate()));
        findViewById(R.id.details_remove_tomorrow).setOnClickListener(v -> removeFromPlan(plans.getTomorrowDate()));
        renderChildren();
    }

    private void save() {
        try {
            tasks.updateTaskDetails(taskId, titleInput.getText().toString(),
                    notesInput.getText().toString(), dueDate);
            Toast.makeText(this, R.string.task_saved, Toast.LENGTH_SHORT).show();
            finish();
        } catch (IllegalArgumentException e) {
            titleInput.setError(getString(R.string.error_title_required));
        }
    }

    private void showDatePicker() {
        Calendar c = Calendar.getInstance();
        if (dueDate != null) {
            String[] parts = dueDate.split("-");
            if (parts.length == 3) {
                c.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1,
                        Integer.parseInt(parts[2]));
            }
        }
        new DatePickerDialog(this, (picker, year, month, day) -> {
            dueDate = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                    year, month + 1, day);
            updateDeadlineLabel();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDeadlineLabel() {
        deadlineLabel.setText(dueDate == null ? getString(R.string.no_deadline) : dueDate);
    }

    private void addSubtask() {
        EditText input = new EditText(this);
        input.setHint(R.string.hint_title);
        new android.app.AlertDialog.Builder(this).setTitle(R.string.action_add_subtask)
                .setView(input).setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (!value.isEmpty()) {
                        tasks.createSubtask(taskId, value, null, null);
                        renderChildren();
                    }
                }).show();
    }

    private void confirmDelete() {
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.action_delete)
                .setMessage(R.string.confirm_delete_task)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    tasks.deleteTask(taskId);
                    finish();
                }).show();
    }

    private void renderChildren() {
        children.removeAllViews();
        for (Task child : tasks.getChildTasks(taskId)) {
            TextView row = new TextView(this);
            row.setText("•  " + child.getTitle());
            row.setTextSize(16);
            row.setPadding(12, 12, 12, 12);
            row.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(this, TaskDetailsActivity.class);
                intent.putExtra(EXTRA_TASK_ID, child.getId());
                startActivity(intent);
            });
            children.addView(row);
        }
    }

    private void addToPlan(String date) {
        if (plans.addExistingTask(taskId, date)) {
            Toast.makeText(this, R.string.task_added_to_plan, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.task_already_in_plan, Toast.LENGTH_SHORT).show();
        }
    }

    private void removeFromPlan(String date) {
        boolean removed = plans.removeTaskFromDate(taskId, date);
        Toast.makeText(this, removed ? R.string.task_removed_from_plan
                : R.string.task_not_in_plan, Toast.LENGTH_SHORT).show();
    }
}
