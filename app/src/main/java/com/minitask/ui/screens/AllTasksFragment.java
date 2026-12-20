package com.minitask.ui.screens;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.services.TaskGroupingService;
import com.minitask.services.TaskGroupingService.TaskGroup;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fragment showing every task regardless of daily assignments or deadlines.
 * Long-term tasks form one group, daily tasks are grouped by plan date, and daily tasks
 * without a plan form a last group. Each group is then split by state.
 */
public class AllTasksFragment extends BaseTaskListFragment {

    private TaskGroupingService groupingService;
    /** Group views by {@link TaskGroup#getKey()}, reused so collapsed sections stay collapsed. */
    private final Map<String, TaskStateSections> sectionsByKey = new HashMap<>();

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        groupingService = new TaskGroupingService(taskService, dailyPlanService);
        sectionsByKey.clear();
        setPrimarySectionsVisible(false);
    }

    @Override
    protected boolean supportsHierarchy() {
        return false;
    }

    @NonNull
    @Override
    protected List<Task> loadTasksFromSource() {
        return taskService.getAllTasks();
    }

    @Override
    protected boolean renderTasks() {
        List<TaskGroup> groups = groupingService.groupAllTasks();
        ViewGroup container = getGroupsContainer();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        Map<String, TaskStateSections> previous = new HashMap<>(sectionsByKey);
        sectionsByKey.clear();
        container.removeAllViews();

        for (int i = 0; i < groups.size(); i++) {
            TaskGroup group = groups.get(i);
            TaskStateSections sections = previous.get(group.getKey());
            if (sections == null) sections = createGroupSections(inflater);
            sectionsByKey.put(group.getKey(), sections);

            View card = sections.getRoot();
            ViewGroup.MarginLayoutParams params =
                    (ViewGroup.MarginLayoutParams) card.getLayoutParams();
            if (params == null) {
                params = new ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            // The first card sits where the (hidden) primary card would be.
            params.topMargin = i == 0 ? 0
                    : getResources().getDimensionPixelSize(R.dimen.task_group_spacing);
            container.addView(card, params);

            sections.setTitle(titleFor(group));
            sections.bind(group.getOpen(), group.getCompleted(), group.getExpired(),
                    false, expandedIds);
        }

        // The primary card only remains to show the empty-state text.
        setPrimaryCardVisible(groups.isEmpty());
        return !groups.isEmpty();
    }

    @NonNull
    private String titleFor(@NonNull TaskGroup group) {
        switch (group.getKind()) {
            case LONG_TERM:
                return getString(R.string.group_long_term);
            case UNPLANNED:
                return getString(R.string.group_unplanned);
            default:
                return dateTitle(group.getDate());
        }
    }

    @NonNull
    private String dateTitle(@NonNull String isoDate) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Date date;
        try {
            date = format.parse(isoDate);
        } catch (ParseException e) {
            return isoDate;
        }
        if (date == null) return isoDate;
        String formatted = DateUtils.formatDateTime(requireContext(), date.getTime(),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                        | DateUtils.FORMAT_ABBREV_WEEKDAY | DateUtils.FORMAT_ABBREV_MONTH
                        | DateUtils.FORMAT_SHOW_YEAR);

        String today = dailyPlanService.getTodayDate();
        int relative;
        if (isoDate.equals(today)) {
            relative = R.string.group_today;
        } else if (isoDate.equals(shiftDays(format, today, 1))) {
            relative = R.string.group_tomorrow;
        } else if (isoDate.equals(shiftDays(format, today, -1))) {
            relative = R.string.group_yesterday;
        } else {
            return formatted;
        }
        return getString(R.string.group_relative_date, getString(relative), formatted);
    }

    @Nullable
    private static String shiftDays(@NonNull SimpleDateFormat format, @NonNull String isoDate,
                                    int days) {
        try {
            Date date = format.parse(isoDate);
            if (date == null) return null;
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(date);
            calendar.add(Calendar.DAY_OF_YEAR, days);
            return format.format(calendar.getTime());
        } catch (ParseException e) {
            return null;
        }
    }

    @Override
    protected void onCreateAction() {
        showTitleInputDialog(R.string.action_add_task, title -> {
            taskService.createTask(title, null, null, null, true);
            if (getView() != null) {
                loadTasks();
            }
        });
    }
}
