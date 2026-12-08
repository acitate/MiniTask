package com.minitask.testing;

import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskOverviewService;
import com.minitask.services.TaskService;

/** Wires real services over in-memory repositories with a controllable "today". */
public class TestData {
    public final InMemoryTaskRepository taskRepository = new InMemoryTaskRepository();
    public final InMemoryDailyPlanRepository planRepository = new InMemoryDailyPlanRepository();
    private final String[] today;
    public final TaskService tasks;
    public final DailyPlanService plans;
    public final TaskOverviewService overview;

    public TestData(String today) {
        this.today = new String[]{today};
        taskRepository.attachPlans(planRepository);
        tasks = new TaskService(taskRepository, () -> this.today[0]);
        plans = new DailyPlanService(planRepository, tasks);
        overview = new TaskOverviewService(tasks, plans);
    }

    public void setToday(String date) { today[0] = date; }
}
