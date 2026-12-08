package com.minitask.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.minitask.R;
import com.minitask.models.Task;
import com.minitask.ui.MainActivity;
import com.minitask.ui.TaskDetailsActivity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Posts MiniTask notifications through the platform, honouring notification permission. */
class SystemNotifier implements Notifier {
    static final String CHANNEL_TODAY = "today_summary";
    static final String CHANNEL_DEADLINES = "deadline_reminders";
    static final String CHANNEL_PLAN = "plan_reminders";

    private static final int ID_TODAY = 1;
    private static final int ID_PLAN = 2;
    private static final String TAG_DEADLINE = "deadline";
    private static final int MAX_SUMMARY_LINES = 5;

    private final Context context;
    private final NotificationManagerCompat manager;

    SystemNotifier(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.manager = NotificationManagerCompat.from(this.context);
        createChannels();
    }

    /** True when the app may post notifications (runtime permission on Android 13+). */
    static boolean canPost(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager system = context.getSystemService(NotificationManager.class);
        if (system == null) return;
        NotificationChannel today = new NotificationChannel(CHANNEL_TODAY,
                context.getString(R.string.channel_today), NotificationManager.IMPORTANCE_LOW);
        today.setShowBadge(false);
        system.createNotificationChannel(today);
        system.createNotificationChannel(new NotificationChannel(CHANNEL_DEADLINES,
                context.getString(R.string.channel_deadlines), NotificationManager.IMPORTANCE_DEFAULT));
        system.createNotificationChannel(new NotificationChannel(CHANNEL_PLAN,
                context.getString(R.string.channel_plan), NotificationManager.IMPORTANCE_DEFAULT));
    }

    @Override
    public void showTodaySummary(@NonNull List<Task> openTasks, @NonNull String signature) {
        if (!canPost(context)) return;
        String title = context.getString(R.string.notification_today_title);
        String remaining = openTasks.isEmpty()
                ? context.getString(R.string.notification_today_empty)
                : context.getResources().getQuantityString(R.plurals.notification_tasks_remaining,
                        openTasks.size(), openTasks.size());
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_TODAY)
                .setSmallIcon(R.drawable.ic_today)
                .setContentTitle(title)
                .setContentText(remaining)
                .setContentIntent(openApp(MainActivity.DESTINATION_TODAY))
                .setDeleteIntent(dismissed(signature))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_LOW);
        if (!openTasks.isEmpty()) {
            NotificationCompat.InboxStyle style = new NotificationCompat.InboxStyle()
                    .setBigContentTitle(title)
                    .setSummaryText(remaining);
            for (int i = 0; i < openTasks.size() && i < MAX_SUMMARY_LINES; i++) {
                style.addLine("• " + openTasks.get(i).getTitle());
            }
            if (openTasks.size() > MAX_SUMMARY_LINES) {
                style.addLine(context.getString(R.string.notification_more,
                        openTasks.size() - MAX_SUMMARY_LINES));
            }
            builder.setStyle(style);
        }
        notify(null, ID_TODAY, builder);
    }

    @Override
    public void cancelTodaySummary() {
        manager.cancel(ID_TODAY);
    }

    @Override
    public void showDeadlineReminder(@NonNull Task task) {
        if (!canPost(context)) return;
        Intent details = new Intent(context, TaskDetailsActivity.class);
        details.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
        details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent open = PendingIntent.getActivity(context, 1000 + task.getId(), details,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DEADLINES)
                .setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(context.getString(R.string.notification_deadline_title))
                .setContentText(task.getTitle() + " — " + context.getString(R.string.notification_due_tomorrow))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(
                        task.getTitle() + "\n" + context.getString(R.string.notification_due_tomorrow)))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER);
        notify(TAG_DEADLINE, task.getId(), builder);
    }

    @Override
    public void cancelDeadlineReminder(int taskId) {
        manager.cancel(TAG_DEADLINE, taskId);
    }

    @NonNull
    @Override
    public Set<Integer> activeDeadlineReminders() {
        Set<Integer> ids = new HashSet<>();
        NotificationManager system = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (system == null) return ids;
        for (StatusBarNotification posted : system.getActiveNotifications()) {
            if (TAG_DEADLINE.equals(posted.getTag())) ids.add(posted.getId());
        }
        return ids;
    }

    @Override
    public void showPlanReminder(@NonNull String planDate, @NonNull List<Task> tasks) {
        postPlanReminder(tasks, false);
    }

    @Override
    public void updatePlanReminder(@NonNull String planDate, @NonNull List<Task> tasks) {
        postPlanReminder(tasks, true);
    }

    @Override
    public boolean isPlanReminderShowing() {
        NotificationManager system = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (system == null) return false;
        for (StatusBarNotification posted : system.getActiveNotifications()) {
            if (posted.getTag() == null && posted.getId() == ID_PLAN) return true;
        }
        return false;
    }

    private void postPlanReminder(@NonNull List<Task> tasks, boolean silentUpdate) {
        if (!canPost(context) || tasks.isEmpty()) return;
        String text = context.getResources().getQuantityString(R.plurals.notification_plan_count,
                tasks.size(), tasks.size());
        NotificationCompat.InboxStyle style = new NotificationCompat.InboxStyle()
                .setBigContentTitle(context.getString(R.string.notification_plan_title));
        for (int i = 0; i < tasks.size() && i < MAX_SUMMARY_LINES; i++) {
            style.addLine("• " + tasks.get(i).getTitle());
        }
        if (tasks.size() > MAX_SUMMARY_LINES) {
            style.addLine(context.getString(R.string.notification_more, tasks.size() - MAX_SUMMARY_LINES));
        }
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_PLAN)
                .setSmallIcon(R.drawable.ic_tomorrow)
                .setContentTitle(context.getString(R.string.notification_plan_title))
                .setContentText(text)
                .setStyle(style)
                .setContentIntent(openApp(null))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setSilent(silentUpdate)
                .setCategory(NotificationCompat.CATEGORY_REMINDER);
        notify(null, ID_PLAN, builder);
    }

    @Override
    public void cancelPlanReminder() {
        manager.cancel(ID_PLAN);
    }

    @SuppressWarnings("MissingPermission") // Checked by canPost() before every call.
    private void notify(String tag, int id, NotificationCompat.Builder builder) {
        try {
            manager.notify(tag, id, builder.build());
        } catch (SecurityException ignored) {
            // Permission revoked between the check and the post.
        }
    }

    private PendingIntent openApp(String destination) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (destination != null) intent.putExtra(MainActivity.EXTRA_DESTINATION, destination);
        return PendingIntent.getActivity(context, destination == null ? 20 : 21, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent dismissed(String signature) {
        Intent intent = new Intent(context, NotificationReceiver.class);
        intent.setAction(NotificationReceiver.ACTION_SUMMARY_DISMISSED);
        intent.putExtra(NotificationReceiver.EXTRA_SIGNATURE, signature);
        return PendingIntent.getBroadcast(context, 30, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
