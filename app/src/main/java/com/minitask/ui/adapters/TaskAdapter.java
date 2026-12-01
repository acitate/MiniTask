package com.minitask.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.TaskTimestampFormatter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Adapter for displaying tasks in a RecyclerView.
 * Supports flat lists and hierarchical lists with indentation.
 */
public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    public interface TaskListener {
        void onTaskClicked(Task task);
        void onTaskChecked(Task task, boolean isChecked, View taskRow);
        void onTaskExpandClicked(Task task);
        void onTaskOrderChanged();
    }

    private static class TaskItem {
        final Task task;
        final int level;
        final boolean hasChildren;
        final boolean isExpanded;
        final TaskState state;

        TaskItem(Task task, int level, boolean hasChildren, boolean isExpanded, TaskState state) {
            this.task = task;
            this.level = level;
            this.hasChildren = hasChildren;
            this.isExpanded = isExpanded;
            this.state = state;
        }
    }

    private final List<TaskItem> items = new ArrayList<>();
    private final TaskListener listener;

    public TaskAdapter(@NonNull TaskListener listener) {
        this.listener = listener;
    }

    /**
     * Submits a flat list of tasks with no hierarchy.
     */
    public void submitFlatList(@NonNull List<Task> tasks, TaskState state) {
        items.clear();
        for (Task task : tasks) {
            items.add(new TaskItem(task, 0, false, false, state));
        }
        notifyDataSetChanged();
    }

    /**
     * Submits a hierarchical list. The input must be ordered parent-before-child.
     * Descendants of collapsed parents are hidden.
     */
    public void submitHierarchy(@NonNull List<Task> tasks, @NonNull Set<Integer> expandedIds,
                                TaskState state) {
        items.clear();
        Map<Integer, Task> byId = new HashMap<>();
        Map<Integer, Integer> levelByTaskId = new HashMap<>();
        Map<Integer, Boolean> hasChildrenByTaskId = new HashMap<>();

        for (Task task : tasks) {
            byId.put(task.getId(), task);
        }
        for (Task task : tasks) {
            if (task.getParentId() != null) {
                hasChildrenByTaskId.put(task.getParentId(), true);
            }
        }
        for (Task task : tasks) {
            levelByTaskId.put(task.getId(), computeLevel(task, byId));
        }

        // Only include tasks whose ancestors are all expanded
        for (Task task : tasks) {
            if (isVisible(task, byId, expandedIds)) {
                boolean expanded = expandedIds.contains(task.getId());
                items.add(new TaskItem(task, levelByTaskId.get(task.getId()),
                        Boolean.TRUE.equals(hasChildrenByTaskId.get(task.getId())), expanded, state));
            }
        }
        notifyDataSetChanged();
    }

    private boolean isVisible(Task task, Map<Integer, Task> byId, Set<Integer> expandedIds) {
        Integer parentId = task.getParentId();
        Set<Integer> visited = new HashSet<>();
        while (parentId != null && byId.containsKey(parentId) && !visited.contains(parentId)) {
            visited.add(parentId);
            if (!expandedIds.contains(parentId)) {
                return false;
            }
            parentId = byId.get(parentId).getParentId();
        }
        return true;
    }

    private int computeLevel(Task task, Map<Integer, Task> byId) {
        int level = 0;
        Integer parentId = task.getParentId();
        Set<Integer> visited = new HashSet<>();
        while (parentId != null && byId.containsKey(parentId) && !visited.contains(parentId)) {
            visited.add(parentId);
            level++;
            Task parent = byId.get(parentId);
            parentId = parent.getParentId();
        }
        return level;
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskItem item = items.get(position);
        Task task = item.task;

        int paddingDp = 16 + (item.level * 24);
        float density = holder.itemView.getResources().getDisplayMetrics().density;
        holder.itemView.setPadding((int) (paddingDp * density), 0, 0, 0);
        holder.itemView.setTranslationY(0f);
        holder.itemView.setAlpha(1f);

        holder.title.setText(task.getTitle());
        // RecyclerView reuses checkboxes. Clear the previous task's listener before
        // applying this task's state, since setChecked() can invoke that listener.
        holder.checkbox.setOnCheckedChangeListener(null);
        boolean completed = item.state == TaskState.COMPLETED;
        boolean expired = item.state == TaskState.EXPIRED;
        holder.checkbox.setChecked(completed);
        String completionDate = completed
                ? TaskTimestampFormatter.completionDate(task.getCompletedAt()) : null;
        if (completionDate == null) {
            holder.completedDate.setVisibility(View.GONE);
        } else {
            holder.completedDate.setText(completionDate);
            holder.completedDate.setVisibility(View.VISIBLE);
        }

        if (completed) {
            holder.title.setPaintFlags(holder.title.getPaintFlags()
                    | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.title.setPaintFlags(holder.title.getPaintFlags()
                    & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }
        holder.title.setAlpha(completed || expired ? 0.55f : 1.0f);
        holder.title.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(),
                expired ? com.minitask.R.color.secondary_text : com.minitask.R.color.primary_text));
        holder.checkbox.setAlpha(completed || expired ? 0.65f : 1.0f);
        holder.expandIndicator.setAlpha(completed || expired ? 0.65f : 1.0f);

        if (task.getDueDate() != null && !task.getDueDate().isEmpty()) {
            holder.dueDate.setVisibility(View.VISIBLE);
            holder.dueDate.setText(task.getDueDate());
            holder.dueDate.setAlpha(completed || expired ? 0.65f : 1.0f);
        } else {
            holder.dueDate.setVisibility(View.GONE);
        }

        if (item.hasChildren) {
            holder.expandIndicator.setVisibility(View.VISIBLE);
            holder.expandIndicator.setImageResource(
                    item.isExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        } else {
            holder.expandIndicator.setVisibility(View.GONE);
        }

        holder.checkbox.setOnCheckedChangeListener((buttonView, isChecked) ->
                listener.onTaskChecked(task, isChecked, holder.itemView));

        holder.itemView.setOnClickListener(v -> listener.onTaskClicked(task));
        holder.expandIndicator.setOnClickListener(v -> listener.onTaskExpandClicked(task));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void moveItem(int from, int to) {
        if (from < 0 || to < 0 || from >= items.size() || to >= items.size()) return;
        TaskItem item = items.remove(from);
        items.add(to, item);
        notifyItemMoved(from, to);
        listener.onTaskOrderChanged();
    }

    public List<Task> getTasks() {
        List<Task> tasks = new ArrayList<>();
        for (TaskItem item : items) tasks.add(item.task);
        return tasks;
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        final CheckBox checkbox;
        final TextView title;
        final TextView dueDate;
        final TextView completedDate;
        final ImageButton expandIndicator;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            checkbox = itemView.findViewById(R.id.task_checkbox);
            title = itemView.findViewById(R.id.task_title);
            dueDate = itemView.findViewById(R.id.task_due_date);
            completedDate = itemView.findViewById(R.id.task_completed_date);
            expandIndicator = itemView.findViewById(R.id.task_expand_indicator);
        }
    }
}
