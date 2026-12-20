package com.minitask.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.minitask.R;
import com.minitask.notifications.NotificationPreferences;
import com.minitask.notifications.NotificationSystem;
import com.minitask.sync.DataSync;

/**
 * Asks for the notification permission on behalf of an activity.
 * Must be constructed before the activity is started (for example as a field initializer).
 */
final class NotificationPermissionRequester {

    private final AppCompatActivity activity;
    private final ActivityResultLauncher<String> launcher;

    NotificationPermissionRequester(@NonNull AppCompatActivity activity) {
        this.activity = activity;
        this.launcher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (!granted && NotificationPreferences.from(activity).anyEnabled()) {
                        showDeniedMessage();
                    }
                    DataSync.onDataChanged(activity);
                });
    }

    /** Requests the permission if it is missing, or explains that notifications are blocked. */
    void requestIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else if (!NotificationSystem.canPost(activity)) {
            showDeniedMessage();
        }
    }

    private void showDeniedMessage() {
        Toast.makeText(activity, R.string.notifications_permission_denied, Toast.LENGTH_LONG).show();
    }
}
