package com.minitask.theme;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Persists the user's theme preference using SharedPreferences.
 */
public class ThemePreferences {

    private static final String PREFS_NAME = "minitask_theme";
    private static final String KEY_MODE = "theme_mode";

    public static final String MODE_SYSTEM = "system";
    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private final SharedPreferences prefs;

    public ThemePreferences(@NonNull Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public String getMode() {
        return prefs.getString(KEY_MODE, MODE_SYSTEM);
    }

    public void setMode(@NonNull String mode) {
        prefs.edit().putString(KEY_MODE, mode).apply();
    }

    /**
     * Whether the dark-mode switch should appear on for the given stored mode.
     * In system mode it mirrors whatever the system is currently showing.
     */
    public static boolean isDarkSelected(@NonNull String mode, boolean systemIsDark) {
        return MODE_DARK.equals(mode) || (!MODE_LIGHT.equals(mode) && systemIsDark);
    }

    /** The mode stored when the user flips the dark-mode switch. */
    @NonNull
    public static String modeForDarkSwitch(boolean dark) {
        return dark ? MODE_DARK : MODE_LIGHT;
    }

    /**
     * Applies the stored theme mode to the AppCompatDelegate.
     */
    public void apply() {
        String mode = getMode();
        switch (mode) {
            case MODE_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case MODE_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case MODE_SYSTEM:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }
}
