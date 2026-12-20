package com.minitask.services;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.Task;
import com.minitask.models.TaskState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Groups every task for the "All" screen. Long-term tasks form one group. Daily tasks are
 * grouped by the dates they are planned for (latest date first), and daily tasks without
 * any plan form a final group. Within each group, tasks are split by state.
 */
public class TaskGroupingService {

    /** What a group is keyed by. */
    public enum Kind { LONG_TERM, DATE, UNPLANNED }

    /** One group of tasks, split by state. Lists keep the source order. */
    public static final class TaskGroup {
        private final Kind kind;
        private final String date;
        private final List<Task> open = new ArrayList<>();
        private final List<Task> completed = new ArrayList<>();
        private final List<Task> expired = new ArrayList<>();

        TaskGroup(@NonNull Kind kind, @Nullable String date) {
            this.kind = kind;
            this.date = date;
        }

        @NonNull public Kind getKind() { return kind; }
        /** The plan date for {@link Kind#DATE} groups, otherwise null. */
        @Nullable public String getDate() { return date; }
        @NonNull public List<Task> getOpen() { return Collections.unmodifiableList(open); }
        @NonNull public List<Task> getCompleted() { return Collections.unmodifiableList(completed); }
        @NonNull public List<Task> getExpired() { return Collections.unmodifiableList(expired); }

        /** A stable identifier, used to keep per-group UI state across reloads. */
        @NonNull
        public String getKey() {
            return kind == Kind.DATE ? "date:" + date : kind.name();
        }

        public boolean isEmpty() {
            return open.isEmpty() && completed.isEmpty() && expired.isEmpty();
        }

        void add(@NonNull Task task, @NonNull TaskState state) {
            if (state == TaskState.COMPLETED) {
                completed.add(task);
            } else if (state == TaskState.EXPIRED) {
                expired.add(task);
            } else {
                open.add(task);
            }
        }
    }

    private final TaskService taskService;
    private final DailyPlanService dailyPlanService;

    public TaskGroupingService(@NonNull TaskService taskService,
                               @NonNull DailyPlanService dailyPlanService) {
        this.taskService = taskService;
        this.dailyPlanService = dailyPlanService;
    }

    /**
     * Returns the non-empty groups in display order: long-term tasks, then each plan date
     * from latest to earliest, then unplanned daily tasks. A daily task planned for several
     * dates appears under each of them, with the state of that assignment.
     */
    @NonNull
    public List<TaskGroup> groupAllTasks() {
        List<TaskGroup> groups = new ArrayList<>();
        List<Task> allTasks = taskService.getAllTasks();

        TaskGroup longTerm = new TaskGroup(Kind.LONG_TERM, null);
        for (Task task : allTasks) {
            if (task.isLongTerm()) longTerm.add(task, taskService.getTaskState(task));
        }
        addIfNotEmpty(groups, longTerm);

        Set<Integer> plannedIds = new HashSet<>();
        List<String> dates = new ArrayList<>(dailyPlanService.getAllPlanDates());
        Collections.sort(dates, Collections.reverseOrder());
        for (String date : dates) {
            TaskGroup group = new TaskGroup(Kind.DATE, date);
            for (Task task : dailyPlanService.getTasksForDate(date)) {
                if (task.isLongTerm()) continue;
                plannedIds.add(task.getId());
                group.add(task, dailyPlanService.getAssignmentState(task, date));
            }
            addIfNotEmpty(groups, group);
        }

        TaskGroup unplanned = new TaskGroup(Kind.UNPLANNED, null);
        for (Task task : allTasks) {
            if (!task.isLongTerm() && !plannedIds.contains(task.getId())) {
                unplanned.add(task, taskService.getTaskState(task));
            }
        }
        addIfNotEmpty(groups, unplanned);
        return groups;
    }

    private static void addIfNotEmpty(List<TaskGroup> groups, TaskGroup group) {
        if (!group.isEmpty()) groups.add(group);
    }
}
