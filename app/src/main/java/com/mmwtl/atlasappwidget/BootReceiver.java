package com.mmwtl.atlasappwidget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserManager;
import android.provider.Settings;

public final class BootReceiver extends BroadcastReceiver {
    private static final String RECOVERY_CHANNEL_ID = "atlas_app_widget_recovery";
    private static final int RECOVERY_NOTIFICATION_ID = 2109;
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        Prefs prefs = new Prefs(context);
        String action = intent.getAction();
        if (prefs.isWidgetMode()) {
            prefs.putBoolean(Prefs.KEY_SERVICE_ENABLED, false);
            context.stopService(new Intent(context, OverlayService.class));
            if (isUserUnlocked(context) && (BootStartPolicy.isStartupAction(action)
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))) {
                AtlasAppWidgetProvider.updateAll(context);
            }
            return;
        }
        if (BootStartPolicy.isStartupAction(action)) {
            if (!prefs.getBoolean(Prefs.KEY_AUTO_START, false)) {
                if (isUserUnlocked(context)) {
                    prefs.putBoolean(Prefs.KEY_SERVICE_ENABLED, false);
                }
                return;
            }
            prefs.putBoolean(Prefs.KEY_SERVICE_ENABLED, true);
            AppLog.info("Startup signal " + action + "; starting overlay service");
            startIfAllowed(context, prefs);
        } else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            boolean shouldRestart = prefs.getBoolean(Prefs.KEY_SERVICE_ENABLED, false)
                    || prefs.getBoolean(Prefs.KEY_AUTO_START, false);
            if (shouldRestart) {
                startIfAllowed(context, prefs);
            }
        }
    }

    static void startIfAllowed(Context context, Prefs prefs) {
        if (!Settings.canDrawOverlays(context)) {
            AppLog.info("Boot start skipped: overlay permission is missing");
            return;
        }
        if (!ForegroundAppDetector.hasUsageAccess(context)) {
            AppLog.info("Boot start skipped: usage access is missing");
            return;
        }
        if (!AccessibilityWindowState.isEnabled(context)) {
            AppLog.info("Boot start skipped: window accessibility service is disabled");
            notifyAccessibilityDisabled(context);
            return;
        }
        clearRecoveryNotification(context);
        try {
            OverlayService.start(context);
        } catch (RuntimeException error) {
            prefs.putBoolean(Prefs.KEY_SERVICE_ENABLED, false);
            AppLog.warn("Boot start failed", error);
        }
    }

    static void notifyAccessibilityDisabled(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        try {
            NotificationChannel channel = new NotificationChannel(
                    RECOVERY_CHANNEL_ID,
                    context.getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            manager.createNotificationChannel(channel);
            PendingIntent open = PendingIntent.getActivity(
                    context,
                    RECOVERY_NOTIFICATION_ID,
                    new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            String message = "Оверлей не запущен: включите или перевключите службу спецвозможностей";
            Notification notification = new Notification.Builder(context, RECOVERY_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.app_name))
                    .setContentText(message)
                    .setStyle(new Notification.BigTextStyle().bigText(message))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build();
            manager.notify(RECOVERY_NOTIFICATION_ID, notification);
        } catch (RuntimeException error) {
            AppLog.warn("Cannot post accessibility recovery notification", error);
        }
    }

    static void clearRecoveryNotification(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.cancel(RECOVERY_NOTIFICATION_ID);
        }
    }

    private static boolean isUserUnlocked(Context context) {
        UserManager users = context.getSystemService(UserManager.class);
        return users == null || users.isUserUnlocked();
    }
}
