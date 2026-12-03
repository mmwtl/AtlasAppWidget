package com.mmwtl.atlasappwidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Prefs {
    private static final String NAME = "atlas_app_widget_settings";
    private static final Object MIGRATION_LOCK = new Object();
    private static volatile boolean credentialMigrationAttempted;
    static final String KEY_AUTO_START = "auto_start";
    // Legacy launch flags are read once for migration and are not part of the active contract.
    static final String KEY_USE_LAUNCH_PROXY = "use_launch_proxy";
    static final String KEY_USE_DIAGNOSTIC_LAUNCH_ACTIVITY =
            "use_diagnostic_launch_activity";
    private static final String KEY_PANEL_RADIUS_DEFAULT_MIGRATION_DONE =
            "panel_radius_default_migration_done";
    private static final String KEY_LEGACY_DAY_COLORS_ENABLED = "day_colors_enabled";
    private static final String KEY_THEME_COLORS_MIGRATION_DONE = "theme_colors_migration_done";
    private static final String KEY_LEGACY_CLIMATE_MIGRATION_DONE =
            "climate_transition_legacy_migration_done";
    static final String KEY_CLIMATE_TRANSITION_COMPONENTS =
            "climate_transition_components_json";
    static final String KEY_CLIMATE_TRANSITION_DURATION_MS =
            "climate_transition_duration_ms";
    static final String KEY_SHOW_ONLY_IN_APP_LIST = "show_only_in_app_list";
    static final String KEY_SERVICE_ENABLED = "service_enabled";
    static final String KEY_DISPLAY_MODE = "display_mode";
    static final String DISPLAY_MODE_OVERLAY = "overlay";
    static final String DISPLAY_MODE_WIDGET = "widget";
    /** Device-local AppWidget IDs confirmed in the setup dialog; never part of backups. */
    private static final String KEY_CONFIGURED_WIDGET_IDS = "configured_widget_ids";
    static final String KEY_APP_UI_SCALE_TENTHS = "app_ui_scale_tenths";
    static final String KEY_FREEFORM_HIDE_THRESHOLD_PERCENT =
            "freeform_hide_threshold_percent";
    static final String KEY_SHOW_DRAG_HANDLE = "show_drag_handle";
    static final String KEY_DRAG_HANDLE_POSITION = "drag_handle_position";
    static final String KEY_SHOW_APP_LABELS = "show_app_labels";
    static final String KEY_APP_LABEL_TEXT_SIZE_SP = "app_label_text_size_sp";
    static final String KEY_APP_LABEL_GAP_DP = "app_label_gap_dp";
    static final String KEY_APP_LABEL_OUTLINE_ENABLED = "app_label_outline_enabled";
    static final String KEY_SHOW_SYSTEM_STATUS = "show_system_status";
    static final String KEY_SHOW_CPU_STATUS = "show_cpu_status";
    static final String KEY_SHOW_RAM_STATUS = "show_ram_status";
    static final String KEY_SHOW_FUEL_STATUS = "show_fuel_status";
    static final String KEY_SYSTEM_STATUS_POSITION = "system_status_position";
    static final String KEY_SYSTEM_STATUS_LINE_HEIGHT_DP = "system_status_line_height_dp";
    static final String KEY_SYSTEM_STATUS_TEXT_SIZE_SP = "system_status_text_size_sp";
    static final String KEY_SYSTEM_STATUS_TEXT_WEIGHT = "system_status_text_weight";
    static final String KEY_USE_GIB_FOR_FUEL = "use_gib_for_fuel";
    static final String KEY_FUEL_MULTIPLIER = "fuel_multiplier";
    static final String KEY_FUEL_OFFSET = "fuel_offset";
    static final String KEY_USE_CUSTOM_FUEL_FORMULA = "use_custom_fuel_formula";
    static final String KEY_WIDTH_PIXELS = "width_pixels";
    private static final String KEY_LEGACY_WIDTH_PERCENT = "width_percent";
    static final String KEY_MANUAL_HEIGHT_ENABLED = "manual_height_enabled";
    static final String KEY_HEIGHT_PIXELS = "height_pixels";
    static final String KEY_COLUMNS = "columns";
    static final String KEY_ROWS = "rows";
    static final String KEY_ICON_SIZE_DP = "icon_size_dp";
    static final String KEY_ICON_CORNER_PERCENT = "icon_corner_percent";
    static final String KEY_PADDING_DP = "padding_dp";
    static final String KEY_GAP_DP = "gap_dp";
    static final String KEY_BACKGROUND_COLOR = "background_color";
    static final String KEY_BACKGROUND_ALPHA = "background_alpha";
    static final String KEY_BACKGROUND_STROKE_ENABLED = "background_stroke_enabled";
    static final String KEY_BACKGROUND_STROKE_WIDTH_DP = "background_stroke_width_dp";
    static final String KEY_BACKGROUND_STROKE_ALPHA = "background_stroke_alpha";
    static final String KEY_BACKGROUND_STROKE_COLOR = "background_stroke_color";
    static final String KEY_PANEL_RADIUS_DP = "panel_radius_dp";
    static final String KEY_CONTENT_ALPHA = "content_alpha";
    static final String KEY_DAY_BACKGROUND_COLOR = "day_background_color";
    static final String KEY_DAY_BACKGROUND_STROKE_COLOR = "day_background_stroke_color";
    static final String KEY_THEME_MODE = "widget_theme_mode";
    static final String KEY_THEME_SYNC_LAUNCHER = "theme_sync_launcher";
    static final String KEY_COLOR_THEME = "color_theme";
    static final String KEY_COLOR_THEME_SEPARATE = "color_theme_separate_day_night";
    static final String KEY_COLOR_THEME_DAY = "color_theme_day";
    static final String KEY_COLOR_THEME_NIGHT = "color_theme_night";
    static final String KEY_SYNC_OPACITY = "sync_opacity";
    private static final String KEY_LAUNCHER_SYNC_THEME_ID = "launcher_sync_theme_id";
    private static final String KEY_LAUNCHER_SYNC_THEME_ID_DAY = "launcher_sync_theme_id_day";
    private static final String KEY_LAUNCHER_SYNC_THEME_ID_NIGHT = "launcher_sync_theme_id_night";
    private static final String KEY_LAUNCHER_SYNC_THEME_MODE = "launcher_sync_theme_mode";
    private static final String KEY_LAUNCHER_SYNC_WIDGET_OPACITY = "launcher_sync_widget_opacity";
    private static final String KEY_LAUNCHER_SYNC_WIDGET_OPACITY_DAY = "launcher_sync_widget_opacity_day";
    private static final String KEY_LAUNCHER_SYNC_WIDGET_OPACITY_NIGHT = "launcher_sync_widget_opacity_night";
    private static final String KEY_LAUNCHER_SYNC_PALETTE_DAY = "launcher_sync_palette_day";
    private static final String KEY_LAUNCHER_SYNC_PALETTE_NIGHT = "launcher_sync_palette_night";
    private static final String KEY_LAUNCHER_SYNC_KNOWN = "launcher_sync_known";
    static final String KEY_POSITION_X = "position_x";
    static final String KEY_POSITION_Y = "position_y";
    static final String KEY_POSITION_CORNER = "position_corner";
    static final String KEY_SELECTED_COMPONENTS = "selected_components_json";
    static final String KEY_SHORTCUT_CATALOG = "shortcut_catalog_json";
    private static final String KEY_CUSTOM_ICONS = "custom_icons_json";
    private static final String KEY_PORTABLE_SETTINGS_REVISION = "portable_settings_revision";

    static final int CLIMATE_TRANSITION_DURATION_MIN_MS = 50;
    static final int CLIMATE_TRANSITION_DURATION_MAX_MS = 500;
    static final int CLIMATE_TRANSITION_DURATION_STEP_MS = 50;
    static final int CLIMATE_TRANSITION_DURATION_DEFAULT_MS = 500;

    static final int POSITION_UNSET = Integer.MIN_VALUE;

    private static final int NO_WIDGET = 0;
    private static final String KEY_PROFILE_PREFIX = "widget_profile_";
    private static final String PROFILE_MARKER = "exists";
    /** Look and shortcuts a widget keeps for itself; everything else is shared by the app. */
    private static final Set<String> PROFILE_KEYS = Set.of(
            KEY_SHOW_APP_LABELS, KEY_APP_LABEL_TEXT_SIZE_SP, KEY_APP_LABEL_GAP_DP,
            KEY_APP_LABEL_OUTLINE_ENABLED, KEY_SHOW_SYSTEM_STATUS, KEY_SHOW_CPU_STATUS,
            KEY_SHOW_RAM_STATUS, KEY_SHOW_FUEL_STATUS, KEY_SYSTEM_STATUS_POSITION,
            KEY_SYSTEM_STATUS_LINE_HEIGHT_DP, KEY_SYSTEM_STATUS_TEXT_SIZE_SP,
            KEY_SYSTEM_STATUS_TEXT_WEIGHT, KEY_COLUMNS, KEY_ROWS, KEY_ICON_SIZE_DP,
            KEY_ICON_CORNER_PERCENT, KEY_PADDING_DP, KEY_GAP_DP, KEY_BACKGROUND_COLOR,
            KEY_BACKGROUND_ALPHA, KEY_BACKGROUND_STROKE_ENABLED, KEY_BACKGROUND_STROKE_WIDTH_DP,
            KEY_BACKGROUND_STROKE_ALPHA, KEY_BACKGROUND_STROKE_COLOR, KEY_PANEL_RADIUS_DP,
            KEY_CONTENT_ALPHA, KEY_DAY_BACKGROUND_COLOR, KEY_DAY_BACKGROUND_STROKE_COLOR,
            KEY_THEME_MODE, KEY_THEME_SYNC_LAUNCHER, KEY_COLOR_THEME,
            KEY_COLOR_THEME_SEPARATE, KEY_COLOR_THEME_DAY, KEY_COLOR_THEME_NIGHT, KEY_SYNC_OPACITY,
            KEY_SELECTED_COMPONENTS);

    private final Context appContext;
    private final SharedPreferences values;
    private final int widgetId;

    Prefs(Context context) {
        Context app = context.getApplicationContext();
        appContext = app;
        widgetId = NO_WIDGET;
        Context storage = app.createDeviceProtectedStorageContext();
        migrateCredentialPreferencesWhenAvailable(app, storage);
        values = storage.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        // Runs before the other migrations, which write keys even on a clean install.
        migrateLegacyPanelRadiusDefault();
        migrateLegacyWidth(app);
        migrateLegacyClimateTransitionSettings();
        migrateThemeColors();
    }

    private Prefs(Prefs base, int widgetId) {
        appContext = base.appContext;
        values = base.values;
        this.widgetId = widgetId;
    }

    /**
     * The same settings as seen by one widget: its own look and shortcuts once it has a profile,
     * and the shared ones (the overlay's, also the template for new widgets) until then.
     */
    Prefs forWidget(int id) {
        return new Prefs(this, id);
    }

    /** The shared settings, whichever widget this instance edits. */
    Prefs global() {
        return widgetId == NO_WIDGET ? this : new Prefs(this, NO_WIDGET);
    }

    boolean hasProfile() {
        return widgetId != NO_WIDGET && values.contains(profilePrefix(widgetId) + PROFILE_MARKER);
    }

    /** Detaches the widget from the template, keeping how it looks right now. */
    void ensureProfile() {
        if (widgetId == NO_WIDGET || hasProfile()) {
            return;
        }
        SharedPreferences.Editor editor = values.edit();
        putProfile(editor, widgetId, profile());
        editor.apply();
    }

    void removeProfile() {
        if (widgetId == NO_WIDGET) {
            return;
        }
        SharedPreferences.Editor editor = values.edit();
        removeProfile(editor, widgetId);
        editor.apply();
    }

    /**
     * Archives the widget profile instead of erasing it immediately so an automatic rebind
     * after pm disable-user / pm enable can restore the widget's settings.
     */
    void archiveProfile() {
        if (widgetId == NO_WIDGET || !hasProfile()) {
            return;
        }
        Map<String, Object> saved = profile();
        SharedPreferences.Editor editor = values.edit();
        removeByPrefix(editor, archivedPrefix(widgetId));
        putWithPrefix(editor, archivedPrefix(widgetId), saved);
        editor.putLong(archivedPrefix(widgetId) + ARCHIVED_AT_SUFFIX, System.currentTimeMillis());
        removeProfile(editor, widgetId);
        pruneArchive(editor, widgetId);
        editor.apply();
    }

    /** A restored widget gets a new id from the launcher and keeps its profile (active or archived). */
    void moveProfile(int oldId, int newId) {
        if (oldId == NO_WIDGET || newId == NO_WIDGET || oldId == newId || forWidget(newId).hasProfile()) {
            return;
        }
        Prefs old = forWidget(oldId);
        if (old.hasProfile()) {
            SharedPreferences.Editor editor = values.edit();
            putProfile(editor, newId, old.profile());
            removeProfile(editor, oldId);
            removeByPrefix(editor, archivedPrefix(oldId));
            editor.apply();
            return;
        }
        String archive = archivedPrefix(oldId);
        if (!values.contains(archive + PROFILE_MARKER)) {
            return;
        }
        Map<String, Object> restored = readByPrefix(archive);
        SharedPreferences.Editor editor = values.edit();
        putProfile(editor, newId, restored);
        removeByPrefix(editor, archive);
        editor.apply();
    }

    /** Gives the listed widgets a copy of this profile; the template and overlay keep theirs. */
    void copyProfileTo(int[] ids) {
        Map<String, Object> copied = profile();
        SharedPreferences.Editor editor = values.edit();
        for (int id : ids) {
            if (id != widgetId) {
                putProfile(editor, id, copied);
            }
        }
        editor.apply();
    }

    /** Placed widgets in id order; null stands for a widget still following the template. */
    List<Map<String, Object>> widgetProfiles() {
        List<Map<String, Object>> profiles = new ArrayList<>();
        for (int id : AtlasAppWidgetProvider.sortedIds(appContext)) {
            Prefs widget = forWidget(id);
            profiles.add(widget.hasProfile() ? widget.profile() : null);
        }
        return profiles;
    }

    static boolean isProfileKey(String key) {
        return PROFILE_KEYS.contains(key);
    }

    private Map<String, Object> profile() {
        Map<String, Object> result = new LinkedHashMap<>();
        boolean own = hasProfile();
        String prefix = profilePrefix(widgetId);
        for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
            String key = entry.getKey();
            if (!own) {
                if (isProfileKey(key)) result.put(key, entry.getValue());
            } else if (key.startsWith(prefix) && !key.endsWith("_" + PROFILE_MARKER)) {
                result.put(key.substring(prefix.length()), entry.getValue());
            }
        }
        return result;
    }

    private static final String KEY_ARCHIVED_PREFIX = "widget_archived_";
    private static final String ARCHIVED_AT_SUFFIX = "_archived_at";
    private static final int MAX_ARCHIVED_PROFILES = 10;

    private static String profilePrefix(int id) {
        return KEY_PROFILE_PREFIX + id + "_";
    }

    private static String archivedPrefix(int id) {
        return KEY_ARCHIVED_PREFIX + id + "_";
    }

    private void putProfile(SharedPreferences.Editor editor, int id, Map<String, Object> profile) {
        removeProfile(editor, id);
        putWithPrefix(editor, profilePrefix(id), profile);
    }

    private void putWithPrefix(SharedPreferences.Editor editor, String prefix,
            Map<String, Object> profile) {
        for (Map.Entry<String, Object> entry : profile.entrySet()) {
            if (entry.getValue() instanceof Integer number) {
                editor.putInt(prefix + entry.getKey(), number);
            } else if (entry.getValue() instanceof Boolean flag) {
                editor.putBoolean(prefix + entry.getKey(), flag);
            } else if (entry.getValue() instanceof String text) {
                editor.putString(prefix + entry.getKey(), text);
            }
        }
        editor.putBoolean(prefix + PROFILE_MARKER, true);
    }

    private Map<String, Object> readByPrefix(String prefix) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(prefix) && !key.endsWith("_" + PROFILE_MARKER)
                    && !key.endsWith(ARCHIVED_AT_SUFFIX)) {
                result.put(key.substring(prefix.length()), entry.getValue());
            }
        }
        return result;
    }

    private void removeProfile(SharedPreferences.Editor editor, int id) {
        removeByPrefix(editor, profilePrefix(id));
    }

    private void removeByPrefix(SharedPreferences.Editor editor, String prefix) {
        for (String key : values.getAll().keySet()) {
            if (key.startsWith(prefix)) {
                editor.remove(key);
            }
        }
    }

    private void pruneArchive(SharedPreferences.Editor editor, int keepId) {
        Map<Integer, Long> timestamps = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(KEY_ARCHIVED_PREFIX) && key.endsWith(ARCHIVED_AT_SUFFIX)
                    && entry.getValue() instanceof Long ts) {
                String middle = key.substring(KEY_ARCHIVED_PREFIX.length(),
                        key.length() - ARCHIVED_AT_SUFFIX.length());
                if (middle.endsWith("_")) {
                    middle = middle.substring(0, middle.length() - 1);
                }
                try {
                    int id = Integer.parseInt(middle);
                    if (id != keepId) {
                        timestamps.put(id, ts);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (timestamps.size() < MAX_ARCHIVED_PROFILES) {
            return;
        }
        List<Map.Entry<Integer, Long>> entries = new ArrayList<>(timestamps.entrySet());
        entries.sort(Map.Entry.comparingByValue());
        int toDrop = entries.size() - (MAX_ARCHIVED_PROFILES - 1);
        for (int i = 0; i < toDrop; i++) {
            removeByPrefix(editor, archivedPrefix(entries.get(i).getKey()));
        }
    }

    private String readKey(String key) {
        return hasProfile() && isProfileKey(key) ? profilePrefix(widgetId) + key : key;
    }

    private String writeKey(String key) {
        if (widgetId == NO_WIDGET || !isProfileKey(key)) {
            return key;
        }
        ensureProfile();
        return profilePrefix(widgetId) + key;
    }

    private SharedPreferences.Editor edit() {
        return widgetId == NO_WIDGET ? values.edit() : new ProfileEditor(values.edit());
    }

    /** Writes the profile keys of an edited widget to its profile; other keys pass through. */
    private final class ProfileEditor implements SharedPreferences.Editor {
        private final SharedPreferences.Editor editor;

        ProfileEditor(SharedPreferences.Editor editor) {
            this.editor = editor;
        }

        @Override
        public SharedPreferences.Editor putString(String key, String value) {
            editor.putString(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putStringSet(String key, Set<String> value) {
            editor.putStringSet(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putInt(String key, int value) {
            editor.putInt(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putLong(String key, long value) {
            editor.putLong(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putFloat(String key, float value) {
            editor.putFloat(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putBoolean(String key, boolean value) {
            editor.putBoolean(writeKey(key), value);
            return this;
        }

        @Override
        public SharedPreferences.Editor remove(String key) {
            editor.remove(writeKey(key));
            return this;
        }

        @Override
        public SharedPreferences.Editor clear() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean commit() {
            return editor.commit();
        }

        @Override
        public void apply() {
            editor.apply();
        }
    }

    /**
     * Earlier versions stored the graphite panel and the accent stroke as plain colors and had
     * one color set: the old defaults become «по теме», and a picked color stays in both modes.
     */
    private void migrateThemeColors() {
        synchronized (MIGRATION_LOCK) {
            if (values.getBoolean(KEY_THEME_COLORS_MIGRATION_DONE, false)) {
                return;
            }
            int background = PanelConfig.fromLegacyColor(
                    values.getInt(KEY_BACKGROUND_COLOR, PanelConfig.GRAPHITE),
                    PanelConfig.GRAPHITE);
            int stroke = PanelConfig.fromLegacyColor(
                    values.getInt(KEY_BACKGROUND_STROKE_COLOR, PanelConfig.STROKE_ACCENT),
                    PanelConfig.STROKE_ACCENT);
            values.edit()
                    .putBoolean(KEY_THEME_COLORS_MIGRATION_DONE, true)
                    .putInt(KEY_BACKGROUND_COLOR, background)
                    .putInt(KEY_DAY_BACKGROUND_COLOR, background)
                    .putInt(KEY_BACKGROUND_STROKE_COLOR, stroke)
                    .putInt(KEY_DAY_BACKGROUND_STROKE_COLOR, stroke)
                    .remove(KEY_LEGACY_DAY_COLORS_ENABLED)
                    .commit();
        }
    }

    /**
     * The panel radius default changed from 8 to 24 dp. Installs that already have settings but
     * never stored a radius keep the 8 dp they see; a clean install gets the new default.
     */
    private void migrateLegacyPanelRadiusDefault() {
        synchronized (MIGRATION_LOCK) {
            if (values.getBoolean(KEY_PANEL_RADIUS_DEFAULT_MIGRATION_DONE, false)) {
                return;
            }
            SharedPreferences.Editor editor = values.edit()
                    .putBoolean(KEY_PANEL_RADIUS_DEFAULT_MIGRATION_DONE, true);
            if (!values.getAll().isEmpty() && !values.contains(KEY_PANEL_RADIUS_DP)) {
                editor.putInt(KEY_PANEL_RADIUS_DP, PanelConfig.PANEL_RADIUS_LEGACY_DEFAULT_DP);
            }
            editor.commit();
        }
    }

    private void migrateLegacyWidth(Context context) {
        synchronized (MIGRATION_LOCK) {
            if (values.contains(KEY_WIDTH_PIXELS) || !values.contains(KEY_LEGACY_WIDTH_PERCENT)) {
                return;
            }
            int legacyPercent = Math.max(25, Math.min(100,
                    values.getInt(KEY_LEGACY_WIDTH_PERCENT, 72)));
            int displayWidth = context.getResources().getDisplayMetrics().widthPixels;
            if (displayWidth <= 0) {
                displayWidth = PanelConfig.WIDTH_REFERENCE_PIXELS;
            }
            values.edit()
                    .putInt(KEY_WIDTH_PIXELS,
                            PanelConfig.widthPixelsFromLegacyPercent(
                                    legacyPercent, displayWidth))
                    .remove(KEY_LEGACY_WIDTH_PERCENT)
                    .commit();
        }
    }

    private static void migrateCredentialPreferencesWhenAvailable(
            Context credentialContext,
            Context deviceContext
    ) {
        if (credentialMigrationAttempted) {
            return;
        }
        UserManager users = credentialContext.getSystemService(UserManager.class);
        if (users != null && !users.isUserUnlocked()) {
            return;
        }
        synchronized (MIGRATION_LOCK) {
            if (credentialMigrationAttempted) {
                return;
            }
            try {
                deviceContext.moveSharedPreferencesFrom(credentialContext, NAME);
            } catch (RuntimeException error) {
                AppLog.warn("Cannot migrate preferences to Direct Boot storage", error);
            }
            credentialMigrationAttempted = true;
        }
    }

    SharedPreferences raw() {
        return values;
    }

    boolean isWidgetMode() {
        return DISPLAY_MODE_WIDGET.equals(values.getString(
                KEY_DISPLAY_MODE, DISPLAY_MODE_OVERLAY));
    }

    void setWidgetMode(boolean widget) {
        values.edit().putString(KEY_DISPLAY_MODE,
                widget ? DISPLAY_MODE_WIDGET : DISPLAY_MODE_OVERLAY).apply();
    }

    boolean isWidgetConfigured(int widgetId) {
        return values.getStringSet(KEY_CONFIGURED_WIDGET_IDS, Set.of())
                .contains(Integer.toString(widgetId));
    }

    void setWidgetsConfigured(int[] widgetIds, boolean configured) {
        if (widgetIds == null) {
            return;
        }
        Set<String> stored = new HashSet<>(
                values.getStringSet(KEY_CONFIGURED_WIDGET_IDS, Set.of()));
        for (int widgetId : widgetIds) {
            if (configured) {
                stored.add(Integer.toString(widgetId));
            } else {
                stored.remove(Integer.toString(widgetId));
            }
        }
        values.edit().putStringSet(KEY_CONFIGURED_WIDGET_IDS, stored).apply();
    }

    boolean contains(String key) {
        return values.contains(readKey(key));
    }

    boolean getBoolean(String key, boolean fallback) {
        return values.getBoolean(readKey(key), fallback);
    }

    void putBoolean(String key, boolean value) {
        edit().putBoolean(key, value).apply();
    }

    int getInt(String key, int fallback) {
        return values.getInt(readKey(key), fallback);
    }

    void putInt(String key, int value) {
        edit().putInt(key, value).apply();
    }

    void putPosition(OverlayCorner corner, int offsetX, int offsetY) {
        values.edit()
                .putString(KEY_POSITION_CORNER, corner.preferenceValue)
                .putInt(KEY_POSITION_X, Math.max(0, offsetX))
                .putInt(KEY_POSITION_Y, Math.max(0, offsetY))
                .apply();
    }

    float getFloat(String key, float fallback) {
        return values.getFloat(key, fallback);
    }

    void putFloat(String key, float value) {
        values.edit().putFloat(key, value).apply();
    }

    void applyOneOsPreset() {
        edit()
                .putBoolean(KEY_SHOW_APP_LABELS, true)
                .putInt(KEY_APP_LABEL_TEXT_SIZE_SP, PanelConfig.ONEOS_APP_LABEL_TEXT_SIZE_SP)
                .putInt(KEY_APP_LABEL_GAP_DP, PanelConfig.ONEOS_APP_LABEL_GAP_DP)
                .putBoolean(KEY_APP_LABEL_OUTLINE_ENABLED, false)
                .putInt(KEY_ICON_SIZE_DP, PanelConfig.ONEOS_ICON_SIZE_DP)
                .putInt(KEY_ICON_CORNER_PERCENT, PanelConfig.ONEOS_ICON_CORNER_PERCENT)
                .apply();
    }

    void putFuelFormula(float multiplier, float offset) {
        values.edit()
                .putFloat(KEY_FUEL_MULTIPLIER, multiplier)
                .putFloat(KEY_FUEL_OFFSET, offset)
                .apply();
    }

    boolean useGibForFuel() {
        return getBoolean(KEY_USE_GIB_FOR_FUEL, false);
    }

    float fuelMultiplier() {
        if (!getBoolean(KEY_USE_CUSTOM_FUEL_FORMULA, false)) {
            return FuelLevelProvider.DEFAULT_MULTIPLIER;
        }
        return getFloat(KEY_FUEL_MULTIPLIER, FuelLevelProvider.DEFAULT_MULTIPLIER);
    }

    float fuelOffset() {
        if (!getBoolean(KEY_USE_CUSTOM_FUEL_FORMULA, false)) {
            return FuelLevelProvider.DEFAULT_OFFSET;
        }
        return getFloat(KEY_FUEL_OFFSET, FuelLevelProvider.DEFAULT_OFFSET);
    }

    void remove(String key) {
        edit().remove(key).apply();
    }

    Context context() {
        return appContext;
    }

    String getString(String key, String fallback) {
        return values.getString(readKey(key), fallback);
    }

    void putString(String key, String value) {
        edit().putString(key, value).apply();
    }

    boolean themeSyncLauncher() {
        return getBoolean(KEY_THEME_SYNC_LAUNCHER, true);
    }

    void putThemeSyncLauncher(boolean enabled) {
        putBoolean(KEY_THEME_SYNC_LAUNCHER, enabled);
    }

    AtlasTheme colorTheme() {
        return AtlasTheme.fromId(getString(KEY_COLOR_THEME, AtlasTheme.ATLAS.id));
    }

    AtlasTheme colorTheme(boolean night) {
        String fallback = getString(KEY_COLOR_THEME, AtlasTheme.ATLAS.id);
        if (colorThemeSeparateDayNight()) {
            return AtlasTheme.fromId(getString(
                    night ? KEY_COLOR_THEME_NIGHT : KEY_COLOR_THEME_DAY, fallback));
        }
        return AtlasTheme.fromId(fallback);
    }

    void putColorTheme(AtlasTheme theme) {
        putString(KEY_COLOR_THEME, (theme == null ? AtlasTheme.ATLAS : theme).id);
    }

    void putColorTheme(AtlasTheme theme, boolean night) {
        String id = (theme == null ? AtlasTheme.ATLAS : theme).id;
        if (colorThemeSeparateDayNight()) {
            putString(night ? KEY_COLOR_THEME_NIGHT : KEY_COLOR_THEME_DAY, id);
        } else {
            putString(KEY_COLOR_THEME, id);
        }
    }

    boolean colorThemeSeparateDayNight() {
        return getBoolean(KEY_COLOR_THEME_SEPARATE, false);
    }

    void putColorThemeSeparateDayNight(boolean separate, boolean activeNight) {
        SharedPreferences.Editor editor = edit().putBoolean(KEY_COLOR_THEME_SEPARATE, separate);
        if (separate) {
            String current = colorTheme().id;
            if (!values.contains(readKey(KEY_COLOR_THEME_DAY))) {
                editor.putString(KEY_COLOR_THEME_DAY, current);
            }
            if (!values.contains(readKey(KEY_COLOR_THEME_NIGHT))) {
                editor.putString(KEY_COLOR_THEME_NIGHT, current);
            }
        } else {
            editor.putString(KEY_COLOR_THEME, colorTheme(activeNight).id);
        }
        editor.apply();
    }

    boolean syncOpacity() {
        return getBoolean(KEY_SYNC_OPACITY, true);
    }

    void putSyncOpacity(boolean enabled) {
        putBoolean(KEY_SYNC_OPACITY, enabled);
    }

    boolean saveLauncherSync(String themeId, int themeMode, int widgetOpacity) {
        return saveLauncherSync(themeId, themeId, themeId, themeMode,
                widgetOpacity, widgetOpacity, widgetOpacity);
    }

    boolean saveLauncherSync(String themeId, String dayThemeId, String nightThemeId,
            int themeMode, int widgetOpacity, int dayWidgetOpacity, int nightWidgetOpacity) {
        String normalizedTheme = AtlasTheme.fromId(themeId).id;
        String normalizedDay = AtlasTheme.fromId(dayThemeId != null ? dayThemeId : normalizedTheme).id;
        String normalizedNight = AtlasTheme.fromId(nightThemeId != null ? nightThemeId : normalizedTheme).id;
        int normalizedMode = themeMode >= PanelConfig.THEME_AUTO
                && themeMode <= PanelConfig.THEME_NIGHT
                ? themeMode : PanelConfig.THEME_AUTO;
        int normalizedOpacity = widgetOpacity < 0 ? -1 : Math.min(100, widgetOpacity);
        int normalizedDayOpacity = dayWidgetOpacity < 0 ? -1 : Math.min(100, dayWidgetOpacity);
        int normalizedNightOpacity = nightWidgetOpacity < 0 ? -1 : Math.min(100, nightWidgetOpacity);
        boolean changed = !values.getBoolean(KEY_LAUNCHER_SYNC_KNOWN, false)
                || !normalizedTheme.equals(values.getString(
                        KEY_LAUNCHER_SYNC_THEME_ID, AtlasTheme.ATLAS.id))
                || !normalizedDay.equals(values.getString(
                        KEY_LAUNCHER_SYNC_THEME_ID_DAY, AtlasTheme.ATLAS.id))
                || !normalizedNight.equals(values.getString(
                        KEY_LAUNCHER_SYNC_THEME_ID_NIGHT, AtlasTheme.ATLAS.id))
                || normalizedMode != values.getInt(
                        KEY_LAUNCHER_SYNC_THEME_MODE, PanelConfig.THEME_AUTO)
                || normalizedOpacity != values.getInt(
                        KEY_LAUNCHER_SYNC_WIDGET_OPACITY, -1)
                || normalizedDayOpacity != values.getInt(
                        KEY_LAUNCHER_SYNC_WIDGET_OPACITY_DAY, -2)
                || normalizedNightOpacity != values.getInt(
                        KEY_LAUNCHER_SYNC_WIDGET_OPACITY_NIGHT, -2);
        if (changed) {
            values.edit()
                    .putBoolean(KEY_LAUNCHER_SYNC_KNOWN, true)
                    .putString(KEY_LAUNCHER_SYNC_THEME_ID, normalizedTheme)
                    .putString(KEY_LAUNCHER_SYNC_THEME_ID_DAY, normalizedDay)
                    .putString(KEY_LAUNCHER_SYNC_THEME_ID_NIGHT, normalizedNight)
                    .putInt(KEY_LAUNCHER_SYNC_THEME_MODE, normalizedMode)
                    .putInt(KEY_LAUNCHER_SYNC_WIDGET_OPACITY, normalizedOpacity)
                    .putInt(KEY_LAUNCHER_SYNC_WIDGET_OPACITY_DAY, normalizedDayOpacity)
                    .putInt(KEY_LAUNCHER_SYNC_WIDGET_OPACITY_NIGHT, normalizedNightOpacity)
                    .apply();
        }
        return changed;
    }

    AtlasTheme.Palette syncedPalette(boolean night) {
        String raw = values.getString(
                night ? KEY_LAUNCHER_SYNC_PALETTE_NIGHT : KEY_LAUNCHER_SYNC_PALETTE_DAY, null);
        return decodePalette(raw);
    }

    boolean saveLauncherPalette(boolean night, AtlasTheme.Palette palette) {
        String key = night ? KEY_LAUNCHER_SYNC_PALETTE_NIGHT : KEY_LAUNCHER_SYNC_PALETTE_DAY;
        String encoded = encodePalette(palette);
        String previous = values.getString(key, null);
        if (encoded == null ? previous == null : encoded.equals(previous)) {
            return false;
        }
        SharedPreferences.Editor editor = values.edit();
        if (encoded == null) {
            editor.remove(key);
        } else {
            editor.putString(key, encoded);
        }
        editor.apply();
        return true;
    }

    private static String encodePalette(AtlasTheme.Palette p) {
        if (p == null) {
            return null;
        }
        return p.card + "," + p.raised + "," + p.stroke + "," + p.strokeAlpha
                + "," + p.text + "," + p.textSecondary + "," + p.accent + "," + p.defaultOpacity;
    }

    private static AtlasTheme.Palette decodePalette(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String[] parts = raw.split(",");
        if (parts.length != 8) {
            return null;
        }
        try {
            return new AtlasTheme.Palette(
                    Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5]),
                    Integer.parseInt(parts[6]), Integer.parseInt(parts[7]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    boolean hasLauncherSync() {
        return values.getBoolean(KEY_LAUNCHER_SYNC_KNOWN, false);
    }

    AtlasTheme syncedColorTheme() {
        return AtlasTheme.fromId(values.getString(
                KEY_LAUNCHER_SYNC_THEME_ID, AtlasTheme.ATLAS.id));
    }

    AtlasTheme syncedColorTheme(boolean night) {
        String fallback = values.getString(KEY_LAUNCHER_SYNC_THEME_ID, AtlasTheme.ATLAS.id);
        return AtlasTheme.fromId(values.getString(
                night ? KEY_LAUNCHER_SYNC_THEME_ID_NIGHT : KEY_LAUNCHER_SYNC_THEME_ID_DAY,
                fallback));
    }

    int syncedThemeMode() {
        int value = values.getInt(KEY_LAUNCHER_SYNC_THEME_MODE, PanelConfig.THEME_AUTO);
        return value >= PanelConfig.THEME_AUTO && value <= PanelConfig.THEME_NIGHT
                ? value : PanelConfig.THEME_AUTO;
    }

    int syncedWidgetOpacity() {
        int value = values.getInt(KEY_LAUNCHER_SYNC_WIDGET_OPACITY, -1);
        return value < 0 ? -1 : Math.min(100, value);
    }

    int syncedWidgetOpacity(boolean night) {
        String key = night ? KEY_LAUNCHER_SYNC_WIDGET_OPACITY_NIGHT
                : KEY_LAUNCHER_SYNC_WIDGET_OPACITY_DAY;
        int value = values.contains(key)
                ? values.getInt(key, -1)
                : values.getInt(KEY_LAUNCHER_SYNC_WIDGET_OPACITY, -1);
        return value < 0 ? -1 : Math.min(100, value);
    }

    PanelConfig panelConfig() {
        return new PanelConfig(this);
    }

    int freeformHideThresholdPercent() {
        return Math.max(
                WindowVisibilityPolicy.MIN_HIDE_THRESHOLD_PERCENT,
                Math.min(
                        WindowVisibilityPolicy.MAX_HIDE_THRESHOLD_PERCENT,
                        getInt(KEY_FREEFORM_HIDE_THRESHOLD_PERCENT,
                                WindowVisibilityPolicy.DEFAULT_HIDE_THRESHOLD_PERCENT)
                )
        );
    }

    boolean needsFuelData() {
        boolean fuelGraphEnabled = getBoolean(KEY_SHOW_SYSTEM_STATUS, false)
                && getBoolean(KEY_SHOW_FUEL_STATUS, true);
        return fuelGraphEnabled || selectedComponents().contains(AppEntry.FUEL_COMPONENT_KEY);
    }

    synchronized List<String> selectedComponents() {
        return parseSelected(values.getString(readKey(KEY_SELECTED_COMPONENTS), "[]"));
    }

    /** What the overlay and every widget profile show, for settings kept per component. */
    private Set<String> allSelectedComponents() {
        Set<String> result = new HashSet<>();
        for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
            if (isSelectedKey(entry.getKey()) && entry.getValue() instanceof String json) {
                result.addAll(parseSelected(json));
            }
        }
        return result;
    }

    private static boolean isSelectedKey(String key) {
        return key.equals(KEY_SELECTED_COMPONENTS) || key.startsWith(KEY_PROFILE_PREFIX)
                && key.endsWith("_" + KEY_SELECTED_COMPONENTS);
    }

    private static List<String> parseSelected(String json) {
        ArrayList<String> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(json);
            for (int index = 0; index < array.length(); index++) {
                String value = array.optString(index, "");
                if (!value.isEmpty() && !result.contains(value)) {
                    result.add(value);
                }
            }
        } catch (JSONException error) {
            // Corrupt preferences should not prevent the settings screen opening.
            AppLog.warnRateLimited(
                    "selected-components-json", "Selected-components JSON is corrupt", error);
        }
        return result;
    }

    synchronized void setComponentSelected(String component, boolean selected) {
        List<String> current = selectedComponents();
        current.remove(component);
        if (selected) {
            current.add(component);
        }
        writeSelected(current);
        if (!selected && !allSelectedComponents().contains(component)) {
            removeClimateTransitionComponent(component);
        }
    }

    synchronized void moveSelected(String component, int delta) {
        List<String> current = selectedComponents();
        int from = current.indexOf(component);
        if (from < 0) {
            return;
        }
        int to = Math.max(0, Math.min(current.size() - 1, from + delta));
        if (from == to) {
            return;
        }
        current.remove(from);
        current.add(to, component);
        writeSelected(current);
    }

    synchronized boolean moveSelectedTo(String component, String targetComponent) {
        if (component == null || targetComponent == null || component.equals(targetComponent)) {
            return false;
        }
        List<String> current = selectedComponents();
        int from = current.indexOf(component);
        int to = current.indexOf(targetComponent);
        if (from < 0 || to < 0 || from == to) {
            return false;
        }
        current.remove(from);
        current.add(to, component);
        writeSelected(current);
        return true;
    }

    synchronized void retainSelectedComponents(Set<String> availableComponents) {
        List<String> current = selectedComponents();
        if (current.removeIf(component -> !availableComponents.contains(component))) {
            writeSelected(current);
        }
        Set<String> selected = allSelectedComponents();
        Set<String> climate = climateTransitionComponents();
        if (climate.removeIf(component -> !selected.contains(component))) {
            writeClimateTransitionComponents(climate);
        }
    }

    synchronized boolean isClimateTransitionEnabled(String component) {
        return component != null && climateTransitionComponents().contains(component);
    }

    synchronized void setClimateTransitionEnabled(String component, boolean enabled) {
        if (component == null || AppEntry.FUEL_COMPONENT_KEY.equals(component)) {
            return;
        }
        Set<String> current = climateTransitionComponents();
        if (enabled) {
            if (!selectedComponents().contains(component)) {
                return;
            }
            current.add(component);
        } else {
            current.remove(component);
        }
        writeClimateTransitionComponents(current);
    }

    synchronized Set<String> climateTransitionComponents() {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        String json = values.getString(KEY_CLIMATE_TRANSITION_COMPONENTS, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int index = 0; index < array.length(); index++) {
                String value = array.optString(index, "");
                if (!value.isEmpty() && !AppEntry.FUEL_COMPONENT_KEY.equals(value)) {
                    result.add(value);
                }
            }
        } catch (JSONException error) {
            AppLog.warnRateLimited("climate-transition-components-json",
                    "Climate-transition components JSON is corrupt", error);
        }
        return result;
    }

    synchronized int climateTransitionDurationMs() {
        return normalizeClimateTransitionDuration(getInt(
                KEY_CLIMATE_TRANSITION_DURATION_MS,
                CLIMATE_TRANSITION_DURATION_DEFAULT_MS));
    }

    void setClimateTransitionDurationMs(int durationMs) {
        putInt(KEY_CLIMATE_TRANSITION_DURATION_MS,
                normalizeClimateTransitionDuration(durationMs));
    }

    static int normalizeClimateTransitionDuration(int durationMs) {
        int clamped = Math.max(CLIMATE_TRANSITION_DURATION_MIN_MS,
                Math.min(CLIMATE_TRANSITION_DURATION_MAX_MS, durationMs));
        return ((clamped + CLIMATE_TRANSITION_DURATION_STEP_MS / 2)
                / CLIMATE_TRANSITION_DURATION_STEP_MS)
                * CLIMATE_TRANSITION_DURATION_STEP_MS;
    }

    private void removeClimateTransitionComponent(String component) {
        Set<String> current = climateTransitionComponents();
        if (current.remove(component)) {
            writeClimateTransitionComponents(current);
        }
    }

    private void writeClimateTransitionComponents(Set<String> components) {
        JSONArray array = new JSONArray();
        for (String component : components) {
            array.put(component);
        }
        values.edit().putString(KEY_CLIMATE_TRANSITION_COMPONENTS, array.toString()).apply();
    }

    private void migrateLegacyClimateTransitionSettings() {
        synchronized (MIGRATION_LOCK) {
            migrateLegacyClimateTransitionSettingsLocked();
        }
    }

    private void migrateLegacyClimateTransitionSettingsLocked() {
        if (values.getBoolean(KEY_LEGACY_CLIMATE_MIGRATION_DONE, false)) {
            return;
        }
        boolean legacyEnabled = values.getBoolean(KEY_USE_LAUNCH_PROXY, false)
                || values.getBoolean(KEY_USE_DIAGNOSTIC_LAUNCH_ACTIVITY, false);
        LinkedHashSet<String> climate = new LinkedHashSet<>(climateTransitionComponents());
        if (legacyEnabled) {
            for (String component : selectedComponents()) {
                if (!AppEntry.FUEL_COMPONENT_KEY.equals(component)) {
                    climate.add(component);
                }
            }
        } else {
            climate.clear();
        }
        JSONArray array = new JSONArray();
        for (String component : climate) array.put(component);
        values.edit()
                .putString(KEY_CLIMATE_TRANSITION_COMPONENTS, array.toString())
                .putInt(KEY_CLIMATE_TRANSITION_DURATION_MS,
                        climateTransitionDurationMs())
                .putBoolean(KEY_LEGACY_CLIMATE_MIGRATION_DONE, true)
                .remove(KEY_USE_LAUNCH_PROXY)
                .remove(KEY_USE_DIAGNOSTIC_LAUNCH_ACTIVITY)
                .commit();
    }

    synchronized List<ShortcutSpec> shortcutCatalog() {
        ArrayList<ShortcutSpec> result = new ArrayList<>();
        String json = values.getString(KEY_SHORTCUT_CATALOG, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int index = 0; index < array.length(); index++) {
                JSONObject item = array.optJSONObject(index);
                if (item == null) continue;
                try {
                    result.add(new ShortcutSpec(
                            item.getString("key"), item.getString("title"),
                            item.getString("intentUri"), item.getString("targetComponent")));
                } catch (Exception invalid) {
                    AppLog.warnRateLimited("shortcut-catalog-entry-" + index,
                            "Ignoring invalid shortcut catalog entry", invalid);
                }
            }
        } catch (JSONException error) {
            AppLog.warnRateLimited("shortcut-catalog-json",
                    "Shortcut catalog JSON is corrupt", error);
        }
        return result;
    }

    synchronized void saveShortcut(ShortcutSpec shortcut) {
        ArrayList<ShortcutSpec> current = new ArrayList<>(shortcutCatalog());
        boolean replacing = current.removeIf(item -> item.key.equals(shortcut.key));
        if (!replacing && current.size() >= ShortcutSpec.MAX_SHORTCUTS) {
            throw new IllegalArgumentException("Too many shortcuts");
        }
        current.add(shortcut);
        values.edit().putString(KEY_SHORTCUT_CATALOG, shortcutJson(current)).apply();
    }

    synchronized void removeShortcut(String key) {
        ArrayList<ShortcutSpec> current = new ArrayList<>(shortcutCatalog());
        if (current.removeIf(item -> item.key.equals(key))) {
            values.edit().putString(KEY_SHORTCUT_CATALOG, shortcutJson(current)).apply();
        }
        SharedPreferences.Editor editor = values.edit();
        for (Map.Entry<String, ?> entry : values.getAll().entrySet()) {
            if (isSelectedKey(entry.getKey()) && entry.getValue() instanceof String json) {
                List<String> selected = parseSelected(json);
                if (selected.remove(key)) {
                    editor.putString(entry.getKey(), selectedJson(selected));
                }
            }
        }
        editor.commit();
        removeClimateTransitionComponent(key);
    }

    private static String shortcutJson(List<ShortcutSpec> shortcuts) {
        JSONArray array = new JSONArray();
        for (ShortcutSpec shortcut : shortcuts) {
            try {
                array.put(new JSONObject()
                        .put("key", shortcut.key)
                        .put("title", shortcut.title)
                        .put("intentUri", shortcut.intentUri)
                        .put("targetComponent", shortcut.targetComponent));
            } catch (JSONException impossible) {
                throw new AssertionError(impossible);
            }
        }
        return array.toString();
    }

    private void writeSelected(List<String> selected) {
        edit().putString(KEY_SELECTED_COMPONENTS, selectedJson(selected)).apply();
    }

    boolean replacePortableSettings(Context context, SettingsBackup.Data data) {
        Map<String, String> previousIcons = customIcons();
        Set<String> previousShortcutKeys = new java.util.HashSet<>();
        for (ShortcutSpec shortcut : shortcutCatalog()) previousShortcutKeys.add(shortcut.key);
        Map<String, String> importedIcons = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, byte[]> item : data.customIcons.entrySet()) {
                importedIcons.put(item.getKey(), CustomIconStore.importIcon(
                        context, item.getValue(), item.getKey()));
            }
        } catch (IOException error) {
            AppLog.warn("Cannot restore custom icons", error);
            for (String stored : importedIcons.values()) {
                if (!previousIcons.containsValue(stored)) {
                    CustomIconStore.delete(context, stored);
                }
            }
            return false;
        }
        Map<String, String> mergedIcons = new LinkedHashMap<>();
        Set<String> importedShortcutKeys = new java.util.HashSet<>();
        for (ShortcutSpec shortcut : data.shortcuts) importedShortcutKeys.add(shortcut.key);
        for (Map.Entry<String, String> item : previousIcons.entrySet()) {
            if (!previousShortcutKeys.contains(item.getKey())
                    && !importedShortcutKeys.contains(item.getKey())) {
                mergedIcons.put(item.getKey(), item.getValue());
            }
        }
        mergedIcons.putAll(importedIcons);
        SharedPreferences.Editor editor = values.edit()
                .putBoolean(KEY_AUTO_START, data.autoStart)
                .putBoolean(KEY_SHOW_ONLY_IN_APP_LIST, data.showOnlyInAppList)
                .putInt(KEY_APP_UI_SCALE_TENTHS, data.appUiScaleTenths)
                .putInt(KEY_FREEFORM_HIDE_THRESHOLD_PERCENT,
                        data.freeformHideThresholdPercent)
                .putBoolean(KEY_SHOW_DRAG_HANDLE, data.movement.showDragHandle)
                .putInt(KEY_DRAG_HANDLE_POSITION, data.movement.dragHandlePosition)
                .putBoolean(KEY_SHOW_APP_LABELS, data.content.showAppLabels)
                .putInt(KEY_APP_LABEL_TEXT_SIZE_SP, data.content.appLabelTextSizeSp)
                .putInt(KEY_APP_LABEL_GAP_DP, data.content.appLabelGapDp)
                .putBoolean(KEY_APP_LABEL_OUTLINE_ENABLED,
                        data.content.appLabelOutlineEnabled)
                .putBoolean(KEY_SHOW_SYSTEM_STATUS, data.systemStatus.enabled)
                .putBoolean(KEY_SHOW_CPU_STATUS, data.systemStatus.showCpu)
                .putBoolean(KEY_SHOW_RAM_STATUS, data.systemStatus.showRam)
                .putBoolean(KEY_SHOW_FUEL_STATUS, data.systemStatus.showFuel)
                .putInt(KEY_SYSTEM_STATUS_POSITION, data.systemStatus.position)
                .putInt(KEY_SYSTEM_STATUS_LINE_HEIGHT_DP, data.systemStatus.lineHeightDp)
                .putInt(KEY_SYSTEM_STATUS_TEXT_SIZE_SP, data.systemStatus.textSizeSp)
                .putInt(KEY_SYSTEM_STATUS_TEXT_WEIGHT, data.systemStatus.textWeight)
                .putBoolean(KEY_USE_GIB_FOR_FUEL, data.fuel.useGib)
                .putBoolean(KEY_USE_CUSTOM_FUEL_FORMULA, data.fuel.useCustomFormula)
                .putFloat(KEY_FUEL_MULTIPLIER, data.fuel.multiplier)
                .putFloat(KEY_FUEL_OFFSET, data.fuel.offset)
                .putInt(KEY_WIDTH_PIXELS, data.geometry.widthPixels)
                .putBoolean(KEY_MANUAL_HEIGHT_ENABLED, data.geometry.manualHeightEnabled)
                .putInt(KEY_HEIGHT_PIXELS, data.geometry.heightPixels)
                .putInt(KEY_COLUMNS, data.geometry.columns)
                .putInt(KEY_ROWS, data.geometry.rows)
                .putInt(KEY_ICON_SIZE_DP, data.geometry.iconSizeDp)
                .putInt(KEY_ICON_CORNER_PERCENT, data.geometry.iconCornerPercent)
                .putInt(KEY_PADDING_DP, data.geometry.paddingDp)
                .putInt(KEY_GAP_DP, data.geometry.gapDp)
                .putInt(KEY_BACKGROUND_COLOR, data.appearance.backgroundColor)
                .putInt(KEY_BACKGROUND_ALPHA, data.appearance.backgroundAlpha)
                .putBoolean(KEY_BACKGROUND_STROKE_ENABLED,
                        data.appearance.backgroundStrokeEnabled)
                .putInt(KEY_BACKGROUND_STROKE_WIDTH_DP,
                        data.appearance.backgroundStrokeWidthDp)
                .putInt(KEY_BACKGROUND_STROKE_ALPHA,
                        data.appearance.backgroundStrokeAlpha)
                .putInt(KEY_BACKGROUND_STROKE_COLOR,
                        data.appearance.backgroundStrokeColor)
                .putInt(KEY_PANEL_RADIUS_DP, data.appearance.panelRadiusDp)
                .putInt(KEY_CONTENT_ALPHA, data.appearance.contentAlpha)
                .putInt(KEY_DAY_BACKGROUND_COLOR, data.appearance.dayBackgroundColor)
                .putInt(KEY_DAY_BACKGROUND_STROKE_COLOR,
                        data.appearance.dayBackgroundStrokeColor)
                .putBoolean(KEY_THEME_SYNC_LAUNCHER, data.themeSyncLauncher)
                .putString(KEY_COLOR_THEME, data.colorTheme.id)
                .putBoolean(KEY_COLOR_THEME_SEPARATE, data.colorThemeSeparate)
                .putString(KEY_COLOR_THEME_DAY, data.colorThemeDay.id)
                .putString(KEY_COLOR_THEME_NIGHT, data.colorThemeNight.id)
                .putBoolean(KEY_SYNC_OPACITY, data.syncOpacity)
                .putString(KEY_SELECTED_COMPONENTS, selectedJson(data.selectedComponents))
                .putString(KEY_SHORTCUT_CATALOG, shortcutJson(data.shortcuts))
                .putString(KEY_CLIMATE_TRANSITION_COMPONENTS,
                        climateTransitionJson(allClimateComponents(data)))
                .putInt(KEY_CLIMATE_TRANSITION_DURATION_MS, data.climateTransitionDurationMs)
                .putBoolean(KEY_LEGACY_CLIMATE_MIGRATION_DONE, true)
                .remove(KEY_USE_LAUNCH_PROXY)
                .remove(KEY_USE_DIAGNOSTIC_LAUNCH_ACTIVITY)
                .putString(KEY_CUSTOM_ICONS, customIconJson(mergedIcons))
                .putInt(KEY_PORTABLE_SETTINGS_REVISION,
                        values.getInt(KEY_PORTABLE_SETTINGS_REVISION, 0) + 1);
        if (data.positionX == null) {
            editor.remove(KEY_POSITION_X).remove(KEY_POSITION_Y)
                    .remove(KEY_POSITION_CORNER);
        } else {
            editor.putInt(KEY_POSITION_X, data.positionX)
                    .putInt(KEY_POSITION_Y, data.positionY);
            if (data.positionCorner == null) {
                editor.remove(KEY_POSITION_CORNER);
            } else {
                editor.putString(KEY_POSITION_CORNER, data.positionCorner.preferenceValue);
            }
        }
        for (String key : values.getAll().keySet()) {
            if (key.startsWith(KEY_PROFILE_PREFIX)) {
                editor.remove(key);
            }
        }
        int[] ids = AtlasAppWidgetProvider.sortedIds(appContext);
        for (int index = 0; index < ids.length && index < data.widgetProfiles.size(); index++) {
            Map<String, Object> profile = data.widgetProfiles.get(index);
            if (profile != null) {
                putProfile(editor, ids[index], profile);
            }
        }
        boolean saved = editor.commit();
        if (!saved) {
            for (String stored : importedIcons.values()) {
                if (!previousIcons.containsValue(stored)) {
                    CustomIconStore.delete(context, stored);
                }
            }
            return false;
        }
        for (Map.Entry<String, String> item : previousIcons.entrySet()) {
            String replacement = mergedIcons.get(item.getKey());
            if (!item.getValue().equals(replacement)) {
                CustomIconStore.delete(context, item.getValue());
                IconLoader.clearComponent(item.getKey());
            }
        }
        for (String component : importedIcons.keySet()) {
            IconLoader.clearComponent(component);
        }
        return true;
    }

    private static List<String> allClimateComponents(SettingsBackup.Data data) {
        LinkedHashSet<String> components = new LinkedHashSet<>(data.climateTransitionComponents);
        components.addAll(data.widgetClimateComponents);
        return new ArrayList<>(components);
    }

    private static String selectedJson(List<String> selected) {
        JSONArray array = new JSONArray();
        for (String component : selected) {
            array.put(component);
        }
        return array.toString();
    }

    private static String climateTransitionJson(List<String> components) {
        JSONArray array = new JSONArray();
        for (String component : components) {
            array.put(component);
        }
        return array.toString();
    }

    private static String customIconJson(Map<String, String> icons) {
        JSONObject object = new JSONObject();
        for (Map.Entry<String, String> item : icons.entrySet()) {
            try {
                object.put(item.getKey(), item.getValue());
            } catch (JSONException impossible) {
                throw new AssertionError(impossible);
            }
        }
        return object.toString();
    }

    synchronized String customIcon(String component) {
        JSONObject object = readCustomIcons();
        String value = object.optString(component, null);
        return value == null || value.isEmpty() ? null : value;
    }

    synchronized Map<String, String> customIcons() {
        JSONObject object = readCustomIcons();
        Map<String, String> result = new LinkedHashMap<>();
        java.util.Iterator<String> keys = object.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            String value = object.optString(key, null);
            if (value != null && !value.isEmpty()) {
                result.put(key, value);
            }
        }
        return result;
    }

    synchronized void setCustomIcon(String component, String uri) {
        JSONObject object = readCustomIcons();
        try {
            if (uri == null || uri.isEmpty()) {
                object.remove(component);
            } else {
                object.put(component, uri);
            }
            values.edit().putString(KEY_CUSTOM_ICONS, object.toString()).apply();
        } catch (JSONException error) {
            // A component name is always a valid JSONObject key.
            AppLog.warnRateLimited("custom-icons-write", "Cannot update custom-icon JSON", error);
        }
    }

    private JSONObject readCustomIcons() {
        try {
            return new JSONObject(values.getString(KEY_CUSTOM_ICONS, "{}"));
        } catch (JSONException error) {
            AppLog.warnRateLimited("custom-icons-json", "Custom-icon JSON is corrupt", error);
            return new JSONObject();
        }
    }
}
