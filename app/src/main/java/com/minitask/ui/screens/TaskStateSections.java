package com.minitask.ui.screens;

import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.ui.adapters.TaskAdapter;

import java.util.List;
import java.util.Set;

/**
 * Binds one {@code view_task_state_sections} layout: an optional title followed by the
 * Open, Completed, and Expired sections. A titled group can be collapsed as a whole, and
 * Completed and Expired can be collapsed on their own. The collapsed state lives here so
 * it survives reloads of the same group.
 */
final class TaskStateSections {

    private final View root;
    private final View groupHeaderContainer;
    private final TextView title;
    private final ImageButton groupToggleButton;
    private final View groupContent;
    private final TextView openHeader;
    private final RecyclerView openRecycler;
    private final View completedSeparator;
    private final View completedHeaderContainer;
    private final ImageButton completedToggleButton;
    private final RecyclerView completedRecycler;
    private final View expiredSeparator;
    private final View expiredHeaderContainer;
    private final ImageButton expiredToggleButton;
    private final RecyclerView expiredRecycler;
    private final TaskAdapter openAdapter;
    private final TaskAdapter completedAdapter;
    private final TaskAdapter expiredAdapter;

    private boolean groupExpanded = true;
    private boolean completedExpanded = true;
    private boolean expiredExpanded = true;

    /**
     * @param root     a view containing the {@code view_task_state_sections} ids
     * @param onToggle called after a section is collapsed or expanded, to re-render
     */
    TaskStateSections(@NonNull View root, @NonNull TaskAdapter.TaskListener listener,
                      @NonNull Runnable onToggle) {
        this.root = root;
        groupHeaderContainer = root.findViewById(R.id.group_header_container);
        title = root.findViewById(R.id.group_title);
        groupToggleButton = root.findViewById(R.id.group_toggle_button);
        groupContent = root.findViewById(R.id.group_content);
        openHeader = root.findViewById(R.id.section_header_open);
        openRecycler = root.findViewById(R.id.open_tasks_recycler);
        completedSeparator = root.findViewById(R.id.completed_separator);
        completedHeaderContainer = root.findViewById(R.id.completed_header_container);
        completedToggleButton = root.findViewById(R.id.completed_toggle_button);
        completedRecycler = root.findViewById(R.id.completed_tasks_recycler);
        expiredSeparator = root.findViewById(R.id.expired_separator);
        expiredHeaderContainer = root.findViewById(R.id.expired_header_container);
        expiredToggleButton = root.findViewById(R.id.expired_toggle_button);
        expiredRecycler = root.findViewById(R.id.expired_tasks_recycler);

        openRecycler.setLayoutManager(new LinearLayoutManager(root.getContext()));
        completedRecycler.setLayoutManager(new LinearLayoutManager(root.getContext()));
        expiredRecycler.setLayoutManager(new LinearLayoutManager(root.getContext()));
        openAdapter = new TaskAdapter(listener);
        completedAdapter = new TaskAdapter(listener);
        expiredAdapter = new TaskAdapter(listener);
        openRecycler.setAdapter(openAdapter);
        completedRecycler.setAdapter(completedAdapter);
        expiredRecycler.setAdapter(expiredAdapter);

        groupHeaderContainer.setOnClickListener(v -> {
            groupExpanded = !groupExpanded;
            updateToggleIcons();
            onToggle.run();
        });
        completedHeaderContainer.setOnClickListener(v -> {
            completedExpanded = !completedExpanded;
            updateToggleIcons();
            onToggle.run();
        });
        expiredHeaderContainer.setOnClickListener(v -> {
            expiredExpanded = !expiredExpanded;
            updateToggleIcons();
            onToggle.run();
        });
        updateToggleIcons();
    }

    @NonNull View getRoot() { return root; }

    /**
     * Shows a title above the sections, or hides it when null. Only a titled group can be
     * collapsed as a whole, because the title row is what toggles it.
     */
    void setTitle(@Nullable CharSequence text) {
        title.setText(text);
        boolean titled = text != null;
        groupHeaderContainer.setVisibility(titled ? View.VISIBLE : View.GONE);
        // Under a title, the title row already provides the gap above the first section.
        int topPadding = Math.round((titled ? 4 : 16)
                * root.getResources().getDisplayMetrics().density);
        openHeader.setPadding(openHeader.getPaddingLeft(), topPadding,
                openHeader.getPaddingRight(), openHeader.getPaddingBottom());
    }

    /**
     * Fills the three sections and updates their visibility.
     *
     * @param expandedIds expanded parents when {@code hierarchy} is true, otherwise unused
     * @return true when any of the lists is non-empty
     */
    boolean bind(@NonNull List<Task> open, @NonNull List<Task> completed,
                 @NonNull List<Task> expired, boolean hierarchy,
                 @NonNull Set<Integer> expandedIds) {
        if (hierarchy) {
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

        boolean collapsed = groupHeaderContainer.getVisibility() == View.VISIBLE && !groupExpanded;
        groupContent.setVisibility(collapsed ? View.GONE : View.VISIBLE);

        openHeader.setVisibility(hasOpen ? View.VISIBLE : View.GONE);
        completedRecycler.setVisibility(hasCompleted && completedExpanded ? View.VISIBLE : View.GONE);
        completedSeparator.setVisibility(hasOpen && hasCompleted ? View.VISIBLE : View.GONE);
        completedHeaderContainer.setVisibility(hasCompleted ? View.VISIBLE : View.GONE);
        expiredRecycler.setVisibility(hasExpired && expiredExpanded ? View.VISIBLE : View.GONE);
        expiredHeaderContainer.setVisibility(hasExpired ? View.VISIBLE : View.GONE);
        expiredSeparator.setVisibility(hasExpired && (hasOpen || hasCompleted) ? View.VISIBLE : View.GONE);
        return hasOpen || hasCompleted || hasExpired;
    }

    @NonNull TaskAdapter getOpenAdapter() { return openAdapter; }
    @NonNull TaskAdapter getCompletedAdapter() { return completedAdapter; }
    @NonNull TaskAdapter getExpiredAdapter() { return expiredAdapter; }
    @NonNull RecyclerView getOpenRecycler() { return openRecycler; }
    @NonNull RecyclerView getCompletedRecycler() { return completedRecycler; }
    @NonNull RecyclerView getExpiredRecycler() { return expiredRecycler; }

    private void updateToggleIcons() {
        groupToggleButton.setImageResource(
                groupExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        completedToggleButton.setImageResource(
                completedExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        expiredToggleButton.setImageResource(
                expiredExpanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
    }
}
