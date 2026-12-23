package com.minitask.testing;

import com.minitask.services.DailyPlanService;
import com.minitask.services.StatisticsService;
import com.minitask.services.TaskOverviewService;
import com.minitask.services.TaskService;

import java.util.Locale;
import java.util.TimeZone;

/** Wires real services over in-memory repositories with a controllable "today". */
public class TestData {
    public final InMemoryTaskRepository taskRepository = new InMemoryTaskRepository();
    public final InMemoryDailyPlanRepository planRepository = new InMemoryDailyPlanRepository();
    private final String[] today;
    public final TaskService tasks;
    public final DailyPlanService plans;
    public final TaskOverviewService overview;
    /** Uses UTC for timestamp-to-date conversion and Sunday-first weeks (Locale.US). */
    public final StatisticsService statistics;

    public TestData(String today) {
        this(today, null);
    }

    /** Uses {@code dateProvider} for "today" when given, e.g. one backed by a test clock. */
    public TestData(TaskService.DateProvider dateProvider) {
        this(null, dateProvider);
    }

    private TestData(String today, TaskService.DateProvider dateProvider) {
        this.today = new String[]{today};
        taskRepository.attachPlans(planRepository);
        tasks = new TaskService(taskRepository,
                dateProvider != null ? dateProvider : () -> this.today[0]);
        plans = new DailyPlanService(planRepository, tasks);
        overview = new TaskOverviewService(tasks, plans);
        statistics = new StatisticsService(tasks, plans, TimeZone.getTimeZone("UTC"), Locale.US);
    }

    public void setToday(String date) { today[0] = date; }
}
