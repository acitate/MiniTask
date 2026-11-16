package com.minitask.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;

import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.appcompat.app.ActionBar;
import androidx.annotation.NonNull;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.minitask.R;
import com.minitask.theme.ThemeManager;
import com.minitask.theme.ThemePreferences;
import com.minitask.ui.screens.AllTasksFragment;
import com.minitask.ui.screens.LongTermFragment;
import com.minitask.ui.screens.TodayFragment;
import com.minitask.ui.screens.TomorrowFragment;

/**
 * Main activity hosting the four primary views and the navigation drawer.
 */
public class MainActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_DESTINATION = "selected_destination";

    private DrawerLayout drawerLayout;
    private ActionBarDrawerToggle drawerToggle;
    private ThemeManager themeManager;
    private RadioGroup themeRadioGroup;
    private int selectedDestination = R.id.nav_today;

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
        configureDrawerWidth();
        if (savedInstanceState != null) {
            selectedDestination = savedInstanceState.getInt(
                    STATE_SELECTED_DESTINATION, R.id.nav_today);
        }
        setupBottomNavigation();
    }

    private void setupDrawerThemeControls() {
        themeRadioGroup = findViewById(R.id.theme_radio_group);
        String mode = themeManager.getMode();
        int checkedId;
        switch (mode) {
            case ThemePreferences.MODE_LIGHT:
                checkedId = R.id.theme_option_light;
                break;
            case ThemePreferences.MODE_DARK:
                checkedId = R.id.theme_option_dark;
                break;
            case ThemePreferences.MODE_SYSTEM:
            default:
                checkedId = R.id.theme_option_system;
                break;
        }
        themeRadioGroup.check(checkedId);

        themeRadioGroup.setOnCheckedChangeListener((group, selectedThemeId) -> {
            String newMode;
            if (selectedThemeId == R.id.theme_option_light) {
                newMode = ThemePreferences.MODE_LIGHT;
            } else if (selectedThemeId == R.id.theme_option_dark) {
                newMode = ThemePreferences.MODE_DARK;
            } else {
                newMode = ThemePreferences.MODE_SYSTEM;
            }
            themeManager.setMode(newMode);
            themeManager.apply();
            recreate();
        });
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
        if (id == R.id.nav_today) {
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
            actionBar.setTitle(id == R.id.nav_today ? R.string.nav_today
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
