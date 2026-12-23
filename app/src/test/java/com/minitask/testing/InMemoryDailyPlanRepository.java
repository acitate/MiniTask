package com.minitask.testing;

import com.minitask.database.DailyPlanRepository;
import com.minitask.models.DailyPlanItem;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** JVM-only DailyPlanRepository enforcing the UNIQUE(task_id, plan_date) constraint. */
public class InMemoryDailyPlanRepository extends DailyPlanRepository {
    private final Map<String, List<DailyPlanItem>> byDate = new TreeMap<>();
    private int nextId = 1;

    public InMemoryDailyPlanRepository() {
        super(null);
    }

    @Override public void runInTransaction(Runnable operation) { operation.run(); }

    @Override
    public DailyPlanItem createDailyPlanItem(int taskId, String planDate) {
        if (isTaskAssignedToDate(taskId, planDate)) {
            throw new IllegalStateException("UNIQUE constraint failed: daily_plan_items");
        }
        List<DailyPlanItem> items = byDate.get(planDate);
        if (items == null) {
            items = new ArrayList<>();
            byDate.put(planDate, items);
        }
        DailyPlanItem item = new DailyPlanItem(nextId++, taskId, planDate, items.size());
        items.add(item);
        return item;
    }

    @Override
    public List<DailyPlanItem> getDailyPlanItemsForDate(String planDate) {
        List<DailyPlanItem> items = byDate.get(planDate);
        return items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    @Override
    public boolean removeTaskFromDate(int taskId, String planDate) {
        List<DailyPlanItem> items = byDate.get(planDate);
        if (items == null) return false;
        boolean removed = false;
        for (Iterator<DailyPlanItem> it = items.iterator(); it.hasNext(); ) {
            if (it.next().getTaskId() == taskId) {
                it.remove();
                removed = true;
            }
        }
        if (items.isEmpty()) byDate.remove(planDate);
        return removed;
    }

    @Override
    public boolean isTaskAssignedToDate(int taskId, String planDate) {
        for (DailyPlanItem item : getDailyPlanItemsForDate(planDate)) {
            if (item.getTaskId() == taskId) return true;
        }
        return false;
    }

    @Override
    public boolean reorderDailyPlan(String planDate, List<Integer> taskIds) {
        List<DailyPlanItem> items = getDailyPlanItemsForDate(planDate);
        if (items.size() != taskIds.size()) return false;
        for (DailyPlanItem item : items) {
            if (!taskIds.contains(item.getTaskId())) return false;
        }
        List<DailyPlanItem> reordered = new ArrayList<>();
        for (int i = 0; i < taskIds.size(); i++) {
            for (DailyPlanItem item : items) {
                if (item.getTaskId() == taskIds.get(i)) {
                    reordered.add(new DailyPlanItem(item.getId(), item.getTaskId(), planDate, i));
                }
            }
        }
        byDate.put(planDate, reordered);
        return true;
    }

    @Override
    public List<DailyPlanItem> getDailyPlanItemsBetween(String fromDate, String toDate) {
        List<DailyPlanItem> result = new ArrayList<>();
        for (Map.Entry<String, List<DailyPlanItem>> entry : byDate.entrySet()) {
            String date = entry.getKey();
            if (date.compareTo(fromDate) >= 0 && date.compareTo(toDate) <= 0) {
                result.addAll(entry.getValue());
            }
        }
        return result;
    }

    @Override
    public List<String> getAllPlanDates() {
        return new ArrayList<>(byDate.keySet());
    }

    void removeAllForTask(int taskId) {
        for (String date : new ArrayList<>(byDate.keySet())) removeTaskFromDate(taskId, date);
    }

    /** Number of assignments across all dates, for duplicate-record assertions. */
    public int assignmentCount() {
        int count = 0;
        for (List<DailyPlanItem> items : byDate.values()) count += items.size();
        return count;
    }
}
