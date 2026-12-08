package com.minitask.ui;

import android.os.Bundle;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.app.PendingIntent;
import android.view.View;

import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.appcompat.app.ActionBar;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.minitask.R;
import com.minitask.theme.ThemeManager;
import com.minitask.theme.ThemePreferences;
import com.minitask.ui.screens.AllTasksFragment;
import com.minitask.ui.screens.LongTermFragment;
import com.minitask.ui.screens.TodayFragment;
import com.minitask.ui.screens.TomorrowFragment;
import com.minitask.ui.screens.CalendarFragment;
import com.minitask.notifications.NotificationPreferences;
import com.minitask.notifications.NotificationSystem;
import com.minitask.sync.DataSync;
import com.minitask.widget.TodayTasksWidgetProvider;

/**
 * Main activity hosting the four primary views and the navigation drawer.
 */
public class MainActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_DESTINATION = "selected_destination";
    /** Optional launch extra selecting the initial screen, e.g. from the widget. */
    public static final String EXTRA_DESTINATION = "com.minitask.extra.DESTINATION";
    public static final String DESTINATION_TODAY = "today";
    public static final String DESTINATION_LONG_TERM = "long_term";

    private DrawerLayout drawerLayout;
    private ActionBarDrawerToggle drawerToggle;
    private ThemeManager themeManager;
    private int selectedDestination = R.id.nav_today;
    private NotificationPreferences notificationPreferences;
    private final androidx.activity.result.ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (!granted && notificationPreferences != null && notificationPreferences.anyEnabled()) {
                            android.widget.Toast.makeText(this, R.string.notifications_permission_denied,
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                        DataSync.onDataChanged(this);
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        themeManager = new ThemeManager(this);
        themeManager.apply();

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        drawerLayout = findViewById(R.id.drawer_layout);
        drawerToggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar,
                R.string.navigation_drawer_open,
                R.string.navigation_drawer_close);
        drawerLayout.addDrawerListener(drawerToggle);
        drawerToggle.syncState();

        setupDrawerThemeControls();
        setupNotificationSettings();
        setupCalendarDrawerEntry();
        setupAddWidgetEntry();
        configureDrawerWidth();
        if (savedInstanceState != null) {
            selectedDestination = savedInstanceState.getInt(
                    STATE_SELECTED_DESTINATION, R.id.nav_today);
        } else {
            Integer requested = destinationFrom(getIntent());
            if (requested != null) selectedDestination = requested;
        }
        setupBottomNavigation();
        if (selectedDestination == R.id.nav_calendar) selectFragment(R.id.nav_calendar);
    }

    private void setupCalendarDrawerEntry() {
        android.widget.FrameLayout container = findViewById(R.id.drawer_content_container);
        android.widget.TextView calendar = new android.widget.TextView(this);
        calendar.setText(R.string.nav_calendar);
        calendar.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary_text));
        calendar.setTextSize(16);
        calendar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        calendar.setPadding(dp(20), 0, dp(16), 0);
        calendar.setBackgroundResource(android.R.drawable.list_selector_background);
        calendar.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_calendar, 0, 0, 0);
        calendar.setCompoundDrawablePadding(dp(16));
        container.addView(calendar, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        calendar.setOnClickListener(v -> {
            selectFragment(R.id.nav_calendar);
            drawerLayout.closeDrawer(GravityCompat.START);
        });
    }

    private void setupAddWidgetEntry() {
        android.widget.FrameLayout container = findViewById(R.id.drawer_content_container);
        android.widget.TextView addWidget = new android.widget.TextView(this);
        addWidget.setText(R.string.action_add_widget);
        addWidget.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary_text));
        addWidget.setTextSize(16);
        addWidget.setGravity(android.view.Gravity.CENTER_VERTICAL);
        addWidget.setPadding(dp(20), 0, dp(16), 0);
        addWidget.setBackgroundResource(android.R.drawable.list_selector_background);
        addWidget.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_today, 0, 0, 0);
        addWidget.setCompoundDrawablePadding(dp(16));
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.topMargin = dp(52);
        container.addView(addWidget, params);
        addWidget.setOnClickListener(v -> {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                AppWidgetManager manager = AppWidgetManager.getInstance(this);
                ComponentName provider = new ComponentName(this, TodayTasksWidgetProvider.class);
                if (manager.isRequestPinAppWidgetSupported()) {
                    Intent callback = new Intent(this, TodayTasksWidgetProvider.class);
                    callback.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                    PendingIntent result = PendingIntent.getBroadcast(this, 0, callback,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    manager.requestPinAppWidget(provider, null, result);
                } else {
                    android.widget.Toast.makeText(this, R.string.widget_add_from_launcher,
                            android.widget.Toast.LENGTH_LONG).show();
                }
            } else {
                android.widget.Toast.makeText(this, R.string.widget_add_from_launcher,
                        android.widget.Toast.LENGTH_LONG).show();
            }
            drawerLayout.closeDrawer(GravityCompat.START);
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Integer requested = destinationFrom(intent);
        if (requested == null) return;
        if (drawerLayout != null) drawerLayout.closeDrawer(GravityCompat.START);
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setSelectedItemId(requested); // Fires selectFragment when the item changes.
        if (selectedDestination != requested) selectFragment(requested);
    }

    private static Integer destinationFrom(Intent intent) {
        if (intent == null) return null;
        String destination = intent.getStringExtra(EXTRA_DESTINATION);
        if (DESTINATION_TODAY.equals(destination)) return R.id.nav_today;
        if (DESTINATION_LONG_TERM.equals(destination)) return R.id.nav_long_term;
        return null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reconciles widgets and notifications against the database on every app start.
        DataSync.onDataChanged(this);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void setupDrawerThemeControls() {
        SwitchCompat themeSwitch = findViewById(R.id.theme_switch);
        String mode = themeManager.getMode();
        boolean systemIsDark = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        themeSwitch.setChecked(ThemePreferences.MODE_DARK.equals(mode)
                || (ThemePreferences.MODE_SYSTEM.equals(mode) && systemIsDark));

        themeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            String newMode = isChecked
                    ? ThemePreferences.MODE_DARK : ThemePreferences.MODE_LIGHT;
            themeManager.setMode(newMode);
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
                pickReminderTime(notificationPreferences.getDeadlineTime(), minutes -> notificationPreferences.setDeadlineTime(minutes)));
        findViewById(R.id.notify_plan_time_row).setOnClickListener(v ->
                pickReminderTime(notificationPreferences.getPlanTime(), minutes -> notificationPreferences.setPlanTime(minutes)));

        // Ask once on first launch since deadline reminders are on by default.
        if (notificationPreferences.anyEnabled() && !notificationPreferences.wasPermissionRequested()) {
            notificationPreferences.setPermissionRequested();
            requestNotificationPermissionIfNeeded();
        }
    }

    private void onNotificationSettingChanged(boolean enabled) {
        updateReminderTimeRows();
        if (enabled) requestNotificationPermissionIfNeeded();
        DataSync.onDataChanged(this);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && androidx.core.content.ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        } else if (!NotificationSystem.canPost(this)) {
            android.widget.Toast.makeText(this, R.string.notifications_permission_denied,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void updateReminderTimeRows() {
        View deadlineRow = findViewById(R.id.notify_deadline_time_row);
        View planRow = findViewById(R.id.notify_plan_time_row);
        android.widget.TextView deadlineTime = findViewById(R.id.notify_deadline_time);
        android.widget.TextView planTime = findViewById(R.id.notify_plan_time);
        deadlineTime.setText(NotificationPreferences.formatTime(notificationPreferences.getDeadlineTime()));
        planTime.setText(NotificationPreferences.formatTime(notificationPreferences.getPlanTime()));
        setRowEnabled(deadlineRow, notificationPreferences.isDeadlineEnabled());
        setRowEnabled(planRow, notificationPreferences.isPlanEnabled());
    }

    private static void setRowEnabled(View row, boolean enabled) {
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.45f);
    }

    private interface MinutesSetter { void set(int minutesOfDay); }

    private void pickReminderTime(int current, MinutesSetter setter) {
        new android.app.TimePickerDialog(this, (picker, hour, minute) -> {
            setter.set(hour * 60 + minute);
            updateReminderTimeRows();
            DataSync.onDataChanged(this);
        }, current / 60, current % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
    }

    private void configureDrawerWidth() {
        View drawerContent = findViewById(R.id.drawer_content);
        android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
        int screenWidth = metrics.widthPixels;
        int targetWidth = (int) (screenWidth * 0.82);
        float maxDp = 320f * metrics.density;
        int finalWidth = Math.min(targetWidth, (int) maxDp);
        drawerContent.getLayoutParams().width = finalWidth;
        drawerContent.requestLayout();
    }

    private void setupBottomNavigation() {
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_today || id == R.id.nav_tomorrow
                    || id == R.id.nav_long_term || id == R.id.nav_all) {
                selectFragment(id);
                return true;
            }
            return false;
        });
        bottomNav.setSelectedItemId(selectedDestination);
    }

    private void selectFragment(int id) {
        selectedDestination = id;
        Fragment fragment;
        String tag;
        if (id == R.id.nav_calendar) {
            fragment = new CalendarFragment();
            tag = CalendarFragment.class.getSimpleName();
        } else if (id == R.id.nav_today) {
            fragment = new TodayFragment();
            tag = TodayFragment.class.getSimpleName();
        } else if (id == R.id.nav_tomorrow) {
            fragment = new TomorrowFragment();
            tag = TomorrowFragment.class.getSimpleName();
        } else if (id == R.id.nav_long_term) {
            fragment = new LongTermFragment();
            tag = LongTermFragment.class.getSimpleName();
        } else {
            fragment = new AllTasksFragment();
            tag = AllTasksFragment.class.getSimpleName();
        }
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment, tag)
                .commit();

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setTitle(id == R.id.nav_calendar ? R.string.nav_calendar
                    : id == R.id.nav_today ? R.string.nav_today
                    : id == R.id.nav_tomorrow ? R.string.nav_tomorrow
                    : id == R.id.nav_long_term ? R.string.nav_long_term : R.string.nav_all);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt(STATE_SELECTED_DESTINATION, selectedDestination);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
