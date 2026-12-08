package com.minitask.services;

import androidx.annotation.NonNull;

import com.minitask.models.Task;
import com.minitask.models.TaskState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only summaries of task data shared by the home-screen widget and notifications.
 * All queries go through the existing services so state rules stay in one place.
 */
public class TaskOverviewService {

    /** A task paired with its visual nesting depth within a hierarchy listing. */
    public static final class Entry {
        public final Task task;
        public final int depth;

        public Entry(@NonNull Task task, int depth) {
            this.task = task;
            this.depth = depth;
        }
    }

    private final TaskService taskService;
    private final DailyPlanService dailyPlanService;

    public TaskOverviewService(@NonNull TaskService taskService,
                               @NonNull DailyPlanService dailyPlanService) {
        this.taskService = taskService;
        this.dailyPlanService = dailyPlanService;
    }

    /**
     * Today's manual plan: open assignments first, then completed ones so they can be
     * reopened. Expired assignments are omitted.
     */
    @NonNull
    public List<Task> getTodayPlan() {
        String today = dailyPlanService.getTodayDate();
        List<Task> open = new ArrayList<>();
        List<Task> completed = new ArrayList<>();
        for (Task task : dailyPlanService.getTasksForDate(today)) {
            TaskState state = dailyPlanService.getAssignmentState(task, today);
            if (state == TaskState.OPEN) open.add(task);
            else if (state == TaskState.COMPLETED) completed.add(task);
        }
        open.addAll(completed);
        return open;
    }

    /** Open (incomplete, unexpired) tasks assigned to the given date, in plan order. */
    @NonNull
    public List<Task> getOpenTasksForDate(@NonNull String date) {
        List<Task> open = new ArrayList<>();
        for (Task task : dailyPlanService.getTasksForDate(date)) {
            if (dailyPlanService.getAssignmentState(task, date) == TaskState.OPEN) open.add(task);
        }
        return open;
    }

    /** Number of entries in a plan that still need doing. */
    public int countOpen(@NonNull List<Task> tasks) {
        int count = 0;
        for (Task task : tasks) if (!task.isCompleted()) count++;
        return count;
    }

    /**
     * Open long-term tasks ordered parent-before-child. A subtask whose parent is not
     * open is listed at the top level so it stays visible.
     */
    @NonNull
    public List<Entry> getOpenLongTermTasks() {
        List<Task> open = new ArrayList<>();
        Set<Integer> openIds = new HashSet<>();
        for (Task task : taskService.getLongTermTasks()) {
            if (taskService.getTaskState(task) == TaskState.OPEN) {
                open.add(task);
                openIds.add(task.getId());
            }
        }
        Map<Integer, List<Task>> children = new HashMap<>();
        List<Task> roots = new ArrayList<>();
        for (Task task : open) {
            Integer parent = task.getParentId();
            if (parent != null && openIds.contains(parent)) {
                List<Task> siblings = children.get(parent);
                if (siblings == null) {
                    siblings = new ArrayList<>();
                    children.put(parent, siblings);
                }
                siblings.add(task);
            } else {
                roots.add(task);
            }
        }
        List<Entry> result = new ArrayList<>();
        for (Task root : roots) appendWithChildren(root, 0, children, result, new HashSet<>());
        return result;
    }

    private void appendWithChildren(Task task, int depth, Map<Integer, List<Task>> children,
                                    List<Entry> out, Set<Integer> visiting) {
        if (!visiting.add(task.getId())) return;
        out.add(new Entry(task, depth));
        List<Task> kids = children.get(task.getId());
        if (kids != null) {
            for (Task child : kids) appendWithChildren(child, depth + 1, children, out, visiting);
        }
    }
}
