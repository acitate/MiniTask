package com.minitask.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThemePreferencesTest {

    @Test
    public void explicitModesIgnoreTheSystem() {
        assertTrue(ThemePreferences.isDarkSelected(ThemePreferences.MODE_DARK, false));
        assertTrue(ThemePreferences.isDarkSelected(ThemePreferences.MODE_DARK, true));
        assertFalse(ThemePreferences.isDarkSelected(ThemePreferences.MODE_LIGHT, false));
        assertFalse(ThemePreferences.isDarkSelected(ThemePreferences.MODE_LIGHT, true));
    }

    @Test
    public void systemModeFollowsTheSystem() {
        assertTrue(ThemePreferences.isDarkSelected(ThemePreferences.MODE_SYSTEM, true));
        assertFalse(ThemePreferences.isDarkSelected(ThemePreferences.MODE_SYSTEM, false));
    }

    @Test
    public void switchStoresAnExplicitMode() {
        assertEquals(ThemePreferences.MODE_DARK, ThemePreferences.modeForDarkSwitch(true));
        assertEquals(ThemePreferences.MODE_LIGHT, ThemePreferences.modeForDarkSwitch(false));
    }
}
