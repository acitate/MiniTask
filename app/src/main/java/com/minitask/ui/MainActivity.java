package com.minitask.ui;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.minitask.R;

import com.minitask.database.DatabaseHelper;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.TaskRepository;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;
import com.minitask.models.Task;

import java.util.List;

/**
 * Main activity for MiniTask application.
 * Demonstrates the implemented business logic.
 */
public class MainActivity extends AppCompatActivity {

    private TaskService taskService;
    private DailyPlanService dailyPlanService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeServices();
        demonstrateBusinessLogic();
    }

    private void initializeServices() {
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        TaskRepository taskRepository = new TaskRepository(dbHelper);
        DailyPlanRepository dailyPlanRepository = new DailyPlanRepository(dbHelper);

        taskService = new TaskService(taskRepository);
        dailyPlanService = new DailyPlanService(dailyPlanRepository, taskService);
    }

    private void demonstrateBusinessLogic() {
        TextView welcomeText = findViewById(R.id.welcomeText);
        TextView featureText = findViewById(R.id.featureText);

        StringBuilder result = new StringBuilder();
        result.append("Phase 2 Complete!\n\n");

        // Create some sample tasks
        Task task1 = taskService.createTask("Complete MiniTask Android App", null, "Build native Android implementation", null, true);
        Task task2 = taskService.createTask("Write unit tests", null, "Comprehensive test coverage", null, true);
        Task subtask1 = taskService.createSubtask(task1.getId(), "Implement database layer", null, null);
        Task subtask2 = taskService.createSubtask(task1.getId(), "Implement business logic", null, null);

        result.append("Created tasks:\n");
        result.append("- ").append(task1.getTitle()).append("\n");
        result.append("- ").append(task2.getTitle()).append("\n");
        result.append("- Subtasks: ").append(subtask1.getTitle()).append(", ").append(subtask2.getTitle()).append("\n\n");

        // Assign task to today
        String today = dailyPlanService.getTodayDate();
        dailyPlanService.addExistingTask(task1.getId(), today);
        
        List<Task> todayTasks = dailyPlanService.getTodayTasks();
        result.append("Today's tasks (").append(today).append("):\n");
        for (Task task : todayTasks) {
            result.append("- ").append(task.getTitle());
            if (task.isCompleted()) {
                result.append(" [COMPLETED]");
            }
            result.append("\n");
        }
        result.append("\n");

        // Complete a task
        taskService.setTaskCompleted(task2.getId(), true);
        result.append("Completed task: ").append(task2.getTitle()).append("\n\n");

        // Show long-term tasks
        List<Task> longTermTasks = taskService.getLongTermTasks();
        result.append("Long-term tasks:\n");
        for (Task task : longTermTasks) {
            result.append("- ").append(task.getTitle());
            if (task.isCompleted()) {
                result.append(" [COMPLETED]");
            }
            result.append("\n");
        }

        featureText.setText(result.toString());
    }
}
