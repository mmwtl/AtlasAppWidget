package com.mmwtl.atlasappwidget;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;

/**
 * Reads and caches the active desktop theme, v3 palette tokens, day/night mode and widget opacity
 * from AtlasLauncher. Falls back cleanly to local widget settings whenever the launcher is absent
 * or sync is off.
 */
final class LauncherThemeSync {
    static final String LAUNCHER_PACKAGE = "com.geely.atlaslauncher";
    static final String AUTHORITY = "com.geely.atlaslauncher.theme";
    static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/current");
    static final Uri CONTENT_URI_DAY = Uri.parse("content://" + AUTHORITY + "/day");
    static final Uri CONTENT_URI_NIGHT = Uri.parse("content://" + AUTHORITY + "/night");
    static final String ACTION_THEME_CHANGED = "com.geely.atlaslauncher.action.THEME_CHANGED";

    private static final String COL_VERSION = "version";
    private static final String COL_THEME_ID = "theme_id";
    private static final String COL_THEME_ID_DAY = "theme_id_day";
    private static final String COL_THEME_ID_NIGHT = "theme_id_night";
    private static final String COL_THEME_MODE = "theme_mode";
    private static final String COL_WIDGET_OPACITY = "widget_opacity";
    private static final String COL_WIDGET_OPACITY_DAY = "widget_opacity_day";
    private static final String COL_WIDGET_OPACITY_NIGHT = "widget_opacity_night";
    private static final String COL_IS_NIGHT = "is_night";
    private static final String COL_EFFECTIVE_OPACITY = "effective_opacity";
    private static final String COL_COLOR_SURFACE = "color_surface";
    private static final String COL_COLOR_SURFACE_RAISED = "color_surface_raised";
    private static final String COL_COLOR_STROKE = "color_stroke";
    private static final String COL_COLOR_TEXT_PRIMARY = "color_text_primary";
    private static final String COL_COLOR_TEXT_SECONDARY = "color_text_secondary";
    private static final String COL_COLOR_ACCENT = "color_accent";

    private LauncherThemeSync() {
    }

    /** Queries AtlasLauncher and updates the local cache. Returns true if cached values changed. */
    static boolean pull(Context context) {
        Prefs prefs = new Prefs(context);
        try (Cursor cursor = context.getContentResolver().query(CONTENT_URI, null, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return false;
            }
            int versionCol = cursor.getColumnIndex(COL_VERSION);
            int version = versionCol >= 0 ? cursor.getInt(versionCol) : 1;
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
            boolean changed = prefs.saveLauncherSync(themeId, dayThemeId, nightThemeId,
                    mode, opacity, dayOpacity, nightOpacity);
            if (version >= 3) {
                changed |= pullPalette(context, prefs, CONTENT_URI_DAY, false);
                changed |= pullPalette(context, prefs, CONTENT_URI_NIGHT, true);
            }
            return changed;
        } catch (RuntimeException error) {
            return false;
        }
    }

    private static boolean pullPalette(Context context, Prefs prefs, Uri uri, boolean night) {
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return false;
            }
            AtlasTheme.Palette palette = readPalette(cursor);
            return palette != null && prefs.saveLauncherPalette(night, palette);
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
        boolean changed = prefs.saveLauncherSync(themeId, dayThemeId, nightThemeId,
                mode, opacity, dayOpacity, nightOpacity);
        if (intent.getIntExtra(COL_VERSION, 0) >= 3) {
            boolean night = intent.getBooleanExtra(COL_IS_NIGHT, false);
            AtlasTheme.Palette palette = readPalette(intent);
            if (palette != null) {
                changed |= prefs.saveLauncherPalette(night, palette);
            }
            changed |= pullPalette(context, prefs, night ? CONTENT_URI_DAY : CONTENT_URI_NIGHT, !night);
        }
        return changed;
    }

    private static AtlasTheme.Palette readPalette(Cursor cursor) {
        int surfaceCol = cursor.getColumnIndex(COL_COLOR_SURFACE);
        int raisedCol = cursor.getColumnIndex(COL_COLOR_SURFACE_RAISED);
        int strokeCol = cursor.getColumnIndex(COL_COLOR_STROKE);
        int textCol = cursor.getColumnIndex(COL_COLOR_TEXT_PRIMARY);
        int mutedCol = cursor.getColumnIndex(COL_COLOR_TEXT_SECONDARY);
        int accentCol = cursor.getColumnIndex(COL_COLOR_ACCENT);
        int effOpacityCol = cursor.getColumnIndex(COL_EFFECTIVE_OPACITY);
        if (surfaceCol < 0 || raisedCol < 0 || textCol < 0 || accentCol < 0) {
            return null;
        }
        int surface = cursor.getInt(surfaceCol);
        int raised = cursor.getInt(raisedCol);
        int strokeRaw = strokeCol >= 0 ? cursor.getInt(strokeCol) : 0;
        int text = cursor.getInt(textCol);
        int muted = mutedCol >= 0 ? cursor.getInt(mutedCol) : text;
        int accent = cursor.getInt(accentCol);
        int effOpacity = effOpacityCol >= 0 ? Math.max(0, Math.min(100, cursor.getInt(effOpacityCol))) : 100;
        return toPalette(surface, raised, strokeRaw, text, muted, accent, effOpacity);
    }

    private static AtlasTheme.Palette readPalette(Intent intent) {
        if (!intent.hasExtra(COL_COLOR_SURFACE) || !intent.hasExtra(COL_COLOR_TEXT_PRIMARY)) {
            return null;
        }
        int surface = intent.getIntExtra(COL_COLOR_SURFACE, 0);
        int raised = intent.getIntExtra(COL_COLOR_SURFACE_RAISED, surface);
        int strokeRaw = intent.getIntExtra(COL_COLOR_STROKE, 0);
        int text = intent.getIntExtra(COL_COLOR_TEXT_PRIMARY, 0xFFFFFFFF);
        int muted = intent.getIntExtra(COL_COLOR_TEXT_SECONDARY, text);
        int accent = intent.getIntExtra(COL_COLOR_ACCENT, 0xFF7893A0);
        int effOpacity = Math.max(0, Math.min(100, intent.getIntExtra(COL_EFFECTIVE_OPACITY, 100)));
        return toPalette(surface, raised, strokeRaw, text, muted, accent, effOpacity);
    }

    private static AtlasTheme.Palette toPalette(int surface, int raised, int strokeRaw,
            int text, int muted, int accent, int effectiveOpacity) {
        int strokeAlpha = (strokeRaw >>> 24) & 0xFF;
        int stroke = strokeAlpha > 0 ? (strokeRaw & 0x00FFFFFF) | 0xFF000000 : 0;
        return new AtlasTheme.Palette(surface, raised, stroke, strokeAlpha,
                text, muted, accent, effectiveOpacity);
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

    static AtlasTheme.Palette resolvePalette(Context context, Prefs prefs, boolean night) {
        if (isSyncActive(context, prefs)) {
            AtlasTheme.Palette synced = prefs.syncedPalette(night);
            if (synced != null) {
                return synced;
            }
        }
        return resolveTheme(context, prefs, night).palette(night);
    }

    static AtlasTheme.Palette syncedPaletteOrNull(Context context, Prefs prefs, boolean night) {
        return isSyncActive(context, prefs) ? prefs.syncedPalette(night) : null;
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
            return resolvePalette(context, prefs, night).defaultOpacity;
        }
        return resolveTheme(context, prefs, night).palette(night).defaultOpacity;
    }
}
