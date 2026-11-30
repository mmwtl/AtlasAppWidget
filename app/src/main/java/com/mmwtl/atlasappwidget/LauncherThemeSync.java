package com.mmwtl.atlasappwidget;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;

/**
 * Reads and caches the active desktop theme, day/night mode and widget opacity from AtlasLauncher.
 * Falls back cleanly to local widget settings whenever the launcher is absent or sync is off.
 */
final class LauncherThemeSync {
    static final String LAUNCHER_PACKAGE = "com.geely.atlaslauncher";
    static final String AUTHORITY = "com.geely.atlaslauncher.theme";
    static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/current");
    static final String ACTION_THEME_CHANGED = "com.geely.atlaslauncher.action.THEME_CHANGED";

    private static final String COL_THEME_ID = "theme_id";
    private static final String COL_THEME_MODE = "theme_mode";
    private static final String COL_WIDGET_OPACITY = "widget_opacity";

    private LauncherThemeSync() {
    }

    /** Queries AtlasLauncher and updates the local cache. Returns true if cached values changed. */
    static boolean pull(Context context) {
        Prefs prefs = new Prefs(context);
        try (Cursor cursor = context.getContentResolver().query(CONTENT_URI, null, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return false;
            }
            int idCol = cursor.getColumnIndex(COL_THEME_ID);
            int modeCol = cursor.getColumnIndex(COL_THEME_MODE);
            int opacityCol = cursor.getColumnIndex(COL_WIDGET_OPACITY);
            String themeId = idCol >= 0 ? cursor.getString(idCol) : AtlasTheme.ATLAS.id;
            int mode = modeCol >= 0 ? cursor.getInt(modeCol) : PanelConfig.THEME_AUTO;
            int opacity = opacityCol >= 0 ? cursor.getInt(opacityCol) : -1;
            return prefs.saveLauncherSync(themeId, mode, opacity);
        } catch (RuntimeException error) {
            return false;
        }
    }

    static boolean onBroadcast(Context context, Intent intent) {
        if (intent == null || !ACTION_THEME_CHANGED.equals(intent.getAction())) {
            return false;
        }
        Prefs prefs = new Prefs(context);
        String themeId = intent.getStringExtra(COL_THEME_ID);
        int mode = intent.getIntExtra(COL_THEME_MODE, PanelConfig.THEME_AUTO);
        int opacity = intent.getIntExtra(COL_WIDGET_OPACITY, -1);
        return prefs.saveLauncherSync(themeId, mode, opacity);
    }

    static boolean isLauncherAvailable(Context context, Prefs prefs) {
        if (prefs.hasLauncherSync()) {
            return true;
        }
        return pull(context);
    }

    static boolean isSyncActive(Context context, Prefs prefs) {
        return prefs.themeSyncLauncher() && isLauncherAvailable(context, prefs);
    }

    static AtlasTheme resolveTheme(Context context, Prefs prefs) {
        if (isSyncActive(context, prefs)) {
            return prefs.syncedColorTheme();
        }
        return prefs.colorTheme();
    }

    static int resolveMode(Context context, Prefs prefs) {
        if (isSyncActive(context, prefs)) {
            return prefs.syncedThemeMode();
        }
        return Math.max(PanelConfig.THEME_AUTO, Math.min(PanelConfig.THEME_NIGHT,
                prefs.getInt(Prefs.KEY_THEME_MODE, PanelConfig.THEME_AUTO)));
    }

    static int resolveOpacityPercent(Context context, Prefs prefs, boolean night) {
        if (isSyncActive(context, prefs) && prefs.syncOpacity()) {
            int synced = prefs.syncedWidgetOpacity();
            if (synced >= 0) {
                return Math.min(100, synced);
            }
        }
        return resolveTheme(context, prefs).palette(night).defaultOpacity;
    }
}
