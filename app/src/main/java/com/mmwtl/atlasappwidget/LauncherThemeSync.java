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
    private static final String COL_THEME_ID_DAY = "theme_id_day";
    private static final String COL_THEME_ID_NIGHT = "theme_id_night";
    private static final String COL_THEME_MODE = "theme_mode";
    private static final String COL_WIDGET_OPACITY = "widget_opacity";
    private static final String COL_WIDGET_OPACITY_DAY = "widget_opacity_day";
    private static final String COL_WIDGET_OPACITY_NIGHT = "widget_opacity_night";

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
            int dayIdCol = cursor.getColumnIndex(COL_THEME_ID_DAY);
            int nightIdCol = cursor.getColumnIndex(COL_THEME_ID_NIGHT);
            int modeCol = cursor.getColumnIndex(COL_THEME_MODE);
            int opacityCol = cursor.getColumnIndex(COL_WIDGET_OPACITY);
            int dayOpacityCol = cursor.getColumnIndex(COL_WIDGET_OPACITY_DAY);
            int nightOpacityCol = cursor.getColumnIndex(COL_WIDGET_OPACITY_NIGHT);
            String themeId = idCol >= 0 ? cursor.getString(idCol) : AtlasTheme.ATLAS.id;
            String dayThemeId = dayIdCol >= 0 ? cursor.getString(dayIdCol) : themeId;
            String nightThemeId = nightIdCol >= 0 ? cursor.getString(nightIdCol) : themeId;
            int mode = modeCol >= 0 ? cursor.getInt(modeCol) : PanelConfig.THEME_AUTO;
            int opacity = opacityCol >= 0 ? cursor.getInt(opacityCol) : -1;
            int dayOpacity = dayOpacityCol >= 0 ? cursor.getInt(dayOpacityCol) : opacity;
            int nightOpacity = nightOpacityCol >= 0 ? cursor.getInt(nightOpacityCol) : opacity;
            return prefs.saveLauncherSync(themeId, dayThemeId, nightThemeId,
                    mode, opacity, dayOpacity, nightOpacity);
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
        String dayThemeId = intent.hasExtra(COL_THEME_ID_DAY)
                ? intent.getStringExtra(COL_THEME_ID_DAY) : themeId;
        String nightThemeId = intent.hasExtra(COL_THEME_ID_NIGHT)
                ? intent.getStringExtra(COL_THEME_ID_NIGHT) : themeId;
        int mode = intent.getIntExtra(COL_THEME_MODE, PanelConfig.THEME_AUTO);
        int opacity = intent.getIntExtra(COL_WIDGET_OPACITY, -1);
        int dayOpacity = intent.hasExtra(COL_WIDGET_OPACITY_DAY)
                ? intent.getIntExtra(COL_WIDGET_OPACITY_DAY, -1) : opacity;
        int nightOpacity = intent.hasExtra(COL_WIDGET_OPACITY_NIGHT)
                ? intent.getIntExtra(COL_WIDGET_OPACITY_NIGHT, -1) : opacity;
        return prefs.saveLauncherSync(themeId, dayThemeId, nightThemeId,
                mode, opacity, dayOpacity, nightOpacity);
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
        boolean night = (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return resolveTheme(context, prefs, night);
    }

    static AtlasTheme resolveTheme(Context context, Prefs prefs, boolean night) {
        if (isSyncActive(context, prefs)) {
            return prefs.syncedColorTheme(night);
        }
        return prefs.colorTheme(night);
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
            int synced = prefs.syncedWidgetOpacity(night);
            if (synced >= 0) {
                return Math.min(100, synced);
            }
        }
        return resolveTheme(context, prefs, night).palette(night).defaultOpacity;
    }
}
