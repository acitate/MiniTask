package com.minitask.ui;

import android.app.TimePickerDialog;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.minitask.R;
import com.minitask.notifications.NotificationPreferences;
import com.minitask.sync.DataSync;
import com.minitask.theme.ThemeManager;
import com.minitask.theme.ThemePreferences;

/** App settings: notifications and theme. Opened from the navigation drawer. */
public class SettingsActivity extends AppCompatActivity {

    private final NotificationPermissionRequester permissionRequester =
            new NotificationPermissionRequester(this);
    private ThemeManager themeManager;
    private NotificationPreferences notificationPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        themeManager = new ThemeManager(this);
        themeManager.apply();

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        setupNotificationSettings();
        setupThemeSettings();
    }

    private void setupThemeSettings() {
        SwitchCompat themeSwitch = findViewById(R.id.theme_switch);
        boolean systemIsDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        themeSwitch.setChecked(ThemePreferences.isDarkSelected(themeManager.getMode(), systemIsDark));
        themeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            themeManager.setMode(ThemePreferences.modeForDarkSwitch(isChecked));
            themeManager.apply();
            recreate();
        });
    }

    private void setupNotificationSettings() {
        notificationPreferences = NotificationPreferences.from(this);
        SwitchCompat persistent = findViewById(R.id.notify_persistent_switch);
        SwitchCompat deadline = findViewById(R.id.notify_deadline_switch);
        SwitchCompat plan = findViewById(R.id.notify_plan_switch);
        persistent.setChecked(notificationPreferences.isPersistentEnabled());
        deadline.setChecked(notificationPreferences.isDeadlineEnabled());
        plan.setChecked(notificationPreferences.isPlanEnabled());
        updateReminderTimeRows();

        persistent.setOnCheckedChangeListener((v, on) -> {
            notificationPreferences.setPersistentEnabled(on);
            onNotificationSettingChanged(on);
        });
        deadline.setOnCheckedChangeListener((v, on) -> {
            notificationPreferences.setDeadlineEnabled(on);
            onNotificationSettingChanged(on);
        });
        plan.setOnCheckedChangeListener((v, on) -> {
            notificationPreferences.setPlanEnabled(on);
            onNotificationSettingChanged(on);
        });
        findViewById(R.id.notify_deadline_time_row).setOnClickListener(v ->
                pickReminderTime(notificationPreferences.getDeadlineTime(),
                        notificationPreferences::setDeadlineTime));
        findViewById(R.id.notify_plan_time_row).setOnClickListener(v ->
                pickReminderTime(notificationPreferences.getPlanTime(),
                        notificationPreferences::setPlanTime));
    }

    private void onNotificationSettingChanged(boolean enabled) {
        updateReminderTimeRows();
        if (enabled) permissionRequester.requestIfNeeded();
        DataSync.onDataChanged(this);
    }

    private void updateReminderTimeRows() {
        TextView deadlineTime = findViewById(R.id.notify_deadline_time);
        TextView planTime = findViewById(R.id.notify_plan_time);
        deadlineTime.setText(NotificationPreferences.formatTime(notificationPreferences.getDeadlineTime()));
        planTime.setText(NotificationPreferences.formatTime(notificationPreferences.getPlanTime()));
        setRowEnabled(findViewById(R.id.notify_deadline_time_row), notificationPreferences.isDeadlineEnabled());
        setRowEnabled(findViewById(R.id.notify_plan_time_row), notificationPreferences.isPlanEnabled());
    }

    private static void setRowEnabled(View row, boolean enabled) {
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.45f);
    }

    private interface MinutesSetter { void set(int minutesOfDay); }

    private void pickReminderTime(int current, MinutesSetter setter) {
        new TimePickerDialog(this, (picker, hour, minute) -> {
            setter.set(hour * 60 + minute);
            updateReminderTimeRows();
            DataSync.onDataChanged(this);
        }, current / 60, current % 60, DateFormat.is24HourFormat(this)).show();
    }
}
