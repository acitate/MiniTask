package com.minitask.ui.screens;

import android.app.Dialog;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.minitask.R;
import com.minitask.database.DatabaseHelper;
import com.minitask.database.DailyPlanRepository;
import com.minitask.database.TaskRepository;
import com.minitask.models.Task;
import com.minitask.models.TaskState;
import com.minitask.services.DailyPlanService;
import com.minitask.services.TaskService;
import com.minitask.ui.TaskDetailsActivity;

import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Additive monthly view over existing plans and task deadlines. */
public class CalendarFragment extends Fragment {
    private Calendar month;
    private String selectedDate;
    private LinearLayout root;
    private View popupAnchor;
    private PopupWindow popupWindow;
    private Dialog bottomSheet;
    private TaskService taskService;
    private DailyPlanService planService;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        DatabaseHelper db = new DatabaseHelper(requireContext());
        taskService = new TaskService(new TaskRepository(db));
        planService = new DailyPlanService(new DailyPlanRepository(db), taskService);
        month = Calendar.getInstance();
        month.set(Calendar.DAY_OF_MONTH, 1);
        if (state != null) {
            month.setTimeInMillis(state.getLong("calendar_month", month.getTimeInMillis()));
            selectedDate = state.getString("calendar_selected");
        }
        root = new SwipeCalendarLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(12));
        root.setBackgroundColor(color(R.color.content_background));
        render();
        return root;
    }

    @Override public void onResume() { super.onResume(); if (root != null) render(); }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        if (month != null) out.putLong("calendar_month", month.getTimeInMillis());
        if (selectedDate != null) out.putString("calendar_selected", selectedDate);
        super.onSaveInstanceState(out);
    }

    private void render() {
        dismissPopup();
        root.removeAllViews();
        LinearLayout header = new LinearLayout(requireContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView previous = navButton("‹");
        TextView title = label(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.getTime()), 20, true);
        TextView next = navButton("›");
        TextView today = label(getString(R.string.calendar_today), 14, false);
        previous.setOnClickListener(v -> shiftMonth(-1));
        next.setOnClickListener(v -> shiftMonth(1));
        today.setOnClickListener(v -> { month = Calendar.getInstance(); month.set(Calendar.DAY_OF_MONTH, 1); selectedDate = null; render(); });
        header.addView(previous, new LinearLayout.LayoutParams(dp(44), dp(48)));
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        header.addView(today, new LinearLayout.LayoutParams(-2, dp(48)));
        header.addView(next, new LinearLayout.LayoutParams(dp(44), dp(48)));
        root.addView(header);

        Set<String> planDates = new HashSet<>(planService.getAllPlanDates());
        Set<String> deadlineDates = new HashSet<>();
        for (Task task : taskService.getAllTasks()) if (task.getDueDate() != null) deadlineDates.add(task.getDueDate());
        Calendar first = (Calendar) month.clone();
        int offset = (first.get(Calendar.DAY_OF_WEEK) - first.getFirstDayOfWeek() + 7) % 7;
        first.add(Calendar.DAY_OF_MONTH, -offset);
        String[] weekdays = new DateFormatSymbols(Locale.getDefault()).getShortWeekdays();
        LinearLayout weekHeader = new LinearLayout(requireContext());
        for (int col = 0; col < 7; col++) {
            int day = ((month.getFirstDayOfWeek() - Calendar.SUNDAY + col) % 7) + Calendar.SUNDAY;
            TextView name = label(weekdays[day], 12, true);
            name.setGravity(Gravity.CENTER);
            weekHeader.addView(name, new LinearLayout.LayoutParams(0, dp(36), 1));
        }
        root.addView(weekHeader);
        for (int row = 0; row < 6; row++) {
            LinearLayout week = new LinearLayout(requireContext());
            for (int col = 0; col < 7; col++) {
                Calendar day = (Calendar) first.clone();
                day.add(Calendar.DAY_OF_MONTH, row * 7 + col);
                String date = iso(day);
                LinearLayout cell = new LinearLayout(requireContext());
                cell.setTag(date);
                cell.setGravity(Gravity.CENTER);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setPadding(0, dp(3), 0, dp(3));
                boolean inMonth = day.get(Calendar.MONTH) == month.get(Calendar.MONTH);
                boolean isToday = date.equals(iso(Calendar.getInstance()));
                boolean isSelected = date.equals(selectedDate);
                TextView number = label(String.valueOf(day.get(Calendar.DAY_OF_MONTH)), 14, isSelected || isToday);
                number.setGravity(Gravity.CENTER);
                number.setWidth(dp(34)); number.setHeight(dp(34));
                if (isSelected) number.setBackground(circle(color(R.color.accent)));
                else if (isToday) number.setBackground(circle(color(R.color.secondary_surface)));
                if (!inMonth) number.setAlpha(0.38f);
                cell.addView(number);
                TextView marker = label((planDates.contains(date) ? "•" : "") + (deadlineDates.contains(date) ? " •" : ""), 10, false);
                marker.setTextColor(color(R.color.accent));
                marker.setGravity(Gravity.CENTER);
                cell.addView(marker, new LinearLayout.LayoutParams(-1, dp(12)));
                week.addView(cell, new LinearLayout.LayoutParams(0, dp(58), 1));
                cell.setOnClickListener(v -> selectDate(date, cell));
            }
            root.addView(week);
        }
        View separator = new View(requireContext()); separator.setBackgroundColor(color(R.color.separator));
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(1)); line.topMargin = dp(8);
        root.addView(separator, line);
    }

    private void selectDate(String date, View anchor) {
        if (date.equals(selectedDate)) { selectedDate = null; dismissPopup(); render(); return; }
        selectedDate = date;
        popupAnchor = anchor;
        render();
        // Reacquire matching visible cell after rebuilding the grid.
        popupAnchor = findCell(date);
        if (popupAnchor != null) showDayPopup(date, popupAnchor);
    }

    private View findCell(String date) {
        for (int i = 2; i < root.getChildCount(); i++) {
            View rowView = root.getChildAt(i);
            if (!(rowView instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) rowView;
            for (int c = 0; c < row.getChildCount(); c++) {
                View cell = row.getChildAt(c);
                Object tag = cell.getTag();
                if (date.equals(tag)) return cell;
            }
        }
        return null;
    }

    private void shiftMonth(int amount) { dismissPopup(); month.add(Calendar.MONTH, amount); selectedDate = null; render(); }

    private void showDayPopup(String date, View anchor) {
        View content = buildDayContent(date);
        content.measure(View.MeasureSpec.makeMeasureSpec(getResources().getDisplayMetrics().widthPixels - dp(32), View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int[] loc = new int[2]; anchor.getLocationOnScreen(loc);
        Rect visible = new Rect(); root.getWindowVisibleDisplayFrame(visible);
        int available = visible.bottom - (loc[1] + anchor.getHeight());
        if (available < dp(190)) {
            BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
            sheet.setContentView(buildDayContent(date));
            sheet.setOnDismissListener(d -> { bottomSheet = null; });
            bottomSheet = sheet;
            sheet.show();
        } else {
            int maxHeight = Math.min(dp(320), available - dp(8));
            popupWindow = new PopupWindow(content, Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(340)), maxHeight, true);
            popupWindow.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(color(R.color.popover_background)));
            popupWindow.setOutsideTouchable(true);
            popupWindow.setElevation(dp(8));
            popupWindow.setOnDismissListener(() -> popupWindow = null);
            popupWindow.showAsDropDown(anchor, 0, dp(2), Gravity.START);
        }
    }

    private View buildDayContent(String date) {
        LinearLayout box = new LinearLayout(requireContext()); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(12)); box.setBackgroundColor(color(R.color.popover_background));
        TextView heading = label(date, 16, true); box.addView(heading);
        List<Task> planned = planService.getTasksForDate(date);
        List<Task> deadlines = new ArrayList<>();
        for (Task task : taskService.getAllTasks()) if (date.equals(task.getDueDate())) deadlines.add(task);
        addSection(box, getString(R.string.calendar_planned), planned, date, true);
        addSection(box, getString(R.string.calendar_deadlines), deadlines, date, false);
        return box;
    }

    private void addSection(LinearLayout box, String title, List<Task> tasks, String date, boolean planned) {
        TextView heading = label(title, 13, true); heading.setTextColor(color(R.color.secondary_text));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2); hp.topMargin = dp(10); box.addView(heading, hp);
        if (tasks.isEmpty()) { TextView empty = label(getString(R.string.calendar_empty), 13, false); empty.setAlpha(0.7f); box.addView(empty); return; }
        for (Task task : tasks) {
            LinearLayout row = new LinearLayout(requireContext()); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(5), 0, dp(5));
            TextView name = label(task.getTitle(), 14, false);
            TextView status = label(statusText(planned ? planService.getAssignmentStateOn(task, date, date)
                    : taskService.getTaskStateOn(task, date)), 11, false);
            status.setTextColor(color(R.color.secondary_text));
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1)); row.addView(status);
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setOnClickListener(v -> {
                dismissPopup();
                android.content.Intent intent = new android.content.Intent(requireContext(), TaskDetailsActivity.class);
                intent.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId()); startActivity(intent);
            });
            box.addView(row);
        }
    }

    private String statusText(TaskState state) {
        return getString(state == TaskState.COMPLETED ? R.string.calendar_completed
                : state == TaskState.EXPIRED ? R.string.calendar_expired : R.string.calendar_open);
    }
    private TextView label(String text, int size, boolean bold) { TextView v = new TextView(requireContext()); v.setText(text); v.setTextSize(size); v.setTextColor(color(R.color.primary_text)); if (bold) v.setTypeface(null, android.graphics.Typeface.BOLD); return v; }
    private TextView navButton(String value) { TextView v = label(value, 25, false); v.setGravity(Gravity.CENTER); v.setBackgroundResource(android.R.drawable.list_selector_background); return v; }
    private android.graphics.drawable.Drawable circle(int fill) { android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(); d.setShape(android.graphics.drawable.GradientDrawable.OVAL); d.setColor(fill); return d; }
    private int color(int id) { return ContextCompat.getColor(requireContext(), id); }
    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + .5f); }
    private String iso(Calendar date) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime()); }
    private void dismissPopup() { if (popupWindow != null) { popupWindow.dismiss(); popupWindow = null; } if (bottomSheet != null) { bottomSheet.dismiss(); bottomSheet = null; } }

    private class SwipeCalendarLayout extends LinearLayout {
        private float downX;
        private float downY;
        private boolean horizontalSwipe;

        SwipeCalendarLayout(android.content.Context context) { super(context); }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                downX = event.getX(); downY = event.getY(); horizontalSwipe = false;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = event.getX() - downX, dy = event.getY() - downY;
                horizontalSwipe = Math.abs(dx) > dp(18) && Math.abs(dx) > Math.abs(dy);
                if (horizontalSwipe) return true;
            }
            return super.onInterceptTouchEvent(event);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP && horizontalSwipe) {
                float dx = event.getX() - downX;
                shiftMonth(dx < 0 ? 1 : -1);
                return true;
            }
            return true;
        }
    }
}
