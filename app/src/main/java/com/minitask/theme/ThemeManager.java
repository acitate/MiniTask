package com.minitask.theme;

import android.content.Context;

import androidx.annotation.NonNull;

/**
 * Central entry point for theme handling.
 * Wraps ThemePreferences and provides a single place to read/apply theme state.
 */
public class ThemeManager {

    private final ThemePreferences preferences;

    public ThemeManager(@NonNull Context context) {
        preferences = new ThemePreferences(context.getApplicationContext());
    }

    @NonNull
    public String getMode() {
        return preferences.getMode();
    }

    public void setMode(@NonNull String mode) {
        preferences.setMode(mode);
    }

    public void apply() {
        preferences.apply();
    }
}
