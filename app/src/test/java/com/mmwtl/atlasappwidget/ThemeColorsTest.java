package com.mmwtl.atlasappwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class ThemeColorsTest {
    private static final int LIGHT = 0xFFF0E6D2;
    private static final int DARK = 0xFF102030;

    private final Context context = RuntimeEnvironment.getApplication();

    @Test public void cleanInstallFollowsTheTheme() {
        PanelConfig config = new Prefs(context).panelConfig();

        assertEquals(PanelConfig.THEME_COLOR, config.backgroundColor);
        assertEquals(PanelConfig.THEME_COLOR, config.dayBackgroundColor);
        assertEquals(PanelConfig.TextMode.THEME, config.textMode());
        assertEquals(PanelConfig.GRAPHITE, config.overlayBackgroundColor());
    }

    @Test public void textReadsOnTheBackgroundOfEachMode() {
        assertEquals(PanelConfig.TextMode.THEME, textMode(PanelConfig.THEME_COLOR, DARK));
        assertEquals(PanelConfig.TextMode.THEME, textMode(LIGHT, DARK));
        assertEquals(PanelConfig.TextMode.LIGHT, textMode(DARK, PanelConfig.THEME_COLOR));
        assertEquals(PanelConfig.TextMode.DARK, textMode(PanelConfig.THEME_COLOR, LIGHT));
        assertEquals(PanelConfig.TextMode.INVERSE, textMode(DARK, LIGHT));
    }

    @Test public void themeSurfacesMatchTheResources() {
        assertEquals(context.getColor(R.color.widget_surface), PanelConfig.DAY_SURFACE);
    }

    @Test public void darkTextHasNoOutlineByDay() {
        assertEquals(0, context.getColor(R.color.widget_label_outline));
        assertEquals(0xFF000000, context.getColor(R.color.widget_label_outline_inverse));
    }

    @Config(qualifiers = "night")
    @Test public void darkTextHasNoOutlineAtNight() {
        assertEquals(0xFF000000, context.getColor(R.color.widget_label_outline));
        assertEquals(0, context.getColor(R.color.widget_label_outline_inverse));
    }

    @Config(qualifiers = "night")
    @Test public void nightSurfaceMatchesTheResources() {
        assertEquals(context.getColor(R.color.widget_surface), PanelConfig.NIGHT_SURFACE);
    }

    @Test public void upgradeMakesOldDefaultsFollowTheTheme() {
        stored().putInt(Prefs.KEY_BACKGROUND_COLOR, PanelConfig.GRAPHITE)
                .putInt(Prefs.KEY_BACKGROUND_STROKE_COLOR, PanelConfig.STROKE_ACCENT).commit();

        PanelConfig config = new Prefs(context).panelConfig();
        assertEquals(PanelConfig.THEME_COLOR, config.backgroundColor);
        assertEquals(PanelConfig.THEME_COLOR, config.dayBackgroundColor);
        assertEquals(PanelConfig.THEME_COLOR, config.backgroundStrokeColor);
        assertEquals(PanelConfig.THEME_COLOR, config.dayBackgroundStrokeColor);
    }

    @Test public void upgradeKeepsAPickedColorInBothModes() {
        stored().putInt(Prefs.KEY_BACKGROUND_COLOR, LIGHT).commit();

        PanelConfig config = new Prefs(context).panelConfig();
        assertEquals(LIGHT, config.backgroundColor);
        assertEquals(LIGHT, config.dayBackgroundColor);
        assertEquals(PanelConfig.TextMode.DARK, config.textMode());
    }

    @Test public void graphitePickedAfterTheMigrationStaysPicked() {
        new Prefs(context).putInt(Prefs.KEY_BACKGROUND_COLOR, PanelConfig.GRAPHITE);

        assertEquals(PanelConfig.GRAPHITE, new Prefs(context).panelConfig().backgroundColor);
    }

    @Test public void fixedThemeShowsItsColorsInBothModes() {
        Prefs prefs = new Prefs(context);
        prefs.putInt(Prefs.KEY_DAY_BACKGROUND_COLOR, LIGHT);
        prefs.putInt(Prefs.KEY_BACKGROUND_COLOR, DARK);
        prefs.putInt(Prefs.KEY_THEME_MODE, PanelConfig.THEME_DAY);

        PanelConfig config = prefs.panelConfig();
        assertEquals(LIGHT, config.widgetBackground(false));
        assertEquals(LIGHT, config.widgetBackground(true));
        assertEquals(PanelConfig.TextMode.DARK, config.textMode());

        prefs.putInt(Prefs.KEY_THEME_MODE, PanelConfig.THEME_NIGHT);
        config = prefs.panelConfig();
        assertEquals(DARK, config.widgetBackground(false));
        assertEquals(PanelConfig.TextMode.LIGHT, config.textMode());
    }

    @Test public void fixedThemeResolvesTheThemeColorItself() {
        Prefs prefs = new Prefs(context);
        prefs.putInt(Prefs.KEY_THEME_MODE, PanelConfig.THEME_NIGHT);

        PanelConfig config = prefs.panelConfig();
        assertEquals(PanelConfig.NIGHT_SURFACE, config.widgetBackground(false));
        assertEquals(PanelConfig.NIGHT_SURFACE, config.widgetBackground(true));
        assertEquals(PanelConfig.TextMode.LIGHT, config.textMode());
        assertEquals("the overlay keeps its own colors",
                PanelConfig.GRAPHITE, config.overlayBackgroundColor());

        prefs.putInt(Prefs.KEY_THEME_MODE, PanelConfig.THEME_DAY);
        assertEquals(PanelConfig.TextMode.DARK, prefs.panelConfig().textMode());
    }

    @Test public void autoThemeLeavesTheColorsToTheHost() {
        PanelConfig config = new Prefs(context).panelConfig();

        assertEquals(PanelConfig.THEME_AUTO, config.themeMode);
        assertEquals(PanelConfig.THEME_COLOR, config.widgetBackground(false));
        assertEquals(PanelConfig.THEME_COLOR, config.widgetBackground(true));
    }

    @Test public void themeTextMatchesTheResources() {
        assertEquals(context.getColor(R.color.widget_text), PanelConfig.DAY_TEXT);
    }

    @Config(qualifiers = "night")
    @Test public void nightTextMatchesTheResources() {
        assertEquals(context.getColor(R.color.widget_text), PanelConfig.NIGHT_TEXT);
    }

    @Test public void darkMeansLightTextReadsBetter() {
        assertTrue(PanelConfig.isDark(PanelConfig.NIGHT_SURFACE));
        assertFalse(PanelConfig.isDark(PanelConfig.DAY_SURFACE));
    }

    private PanelConfig.TextMode textMode(int day, int night) {
        Prefs prefs = new Prefs(context);
        prefs.putInt(Prefs.KEY_DAY_BACKGROUND_COLOR, day);
        prefs.putInt(Prefs.KEY_BACKGROUND_COLOR, night);
        return prefs.panelConfig().textMode();
    }

    private SharedPreferences.Editor stored() {
        return context.createDeviceProtectedStorageContext()
                .getSharedPreferences("atlas_app_widget_settings", Context.MODE_PRIVATE).edit();
    }

    @Test public void nonAtlasThemeResolvesSurfacesStrokesAndYieldsToCustomColor() {
        Prefs prefs = new Prefs(context);
        prefs.putThemeSyncLauncher(false);
        prefs.putColorTheme(AtlasTheme.COBALT);

        PanelConfig config = prefs.panelConfig();
        assertEquals(AtlasTheme.COBALT.day.card, config.widgetBackground(false));
        assertEquals(AtlasTheme.COBALT.night.card, config.widgetBackground(true));
        assertEquals(AtlasTheme.COBALT.night.card, config.overlayBackgroundColor());
        assertEquals((AtlasTheme.COBALT.night.strokeAlpha << 24)
                | (AtlasTheme.COBALT.night.stroke & 0x00FFFFFF), config.themeStrokeArgb(true));

        prefs.putInt(Prefs.KEY_BACKGROUND_COLOR, 0xFF102030);
        assertEquals(0xFF102030, prefs.panelConfig().overlayBackgroundColor());
        assertEquals(0xFF102030, prefs.panelConfig().widgetBackground(true));
    }

    @Test public void launcherThemeSyncBroadcastDrivesThemeModeAndOpacity() {
        Prefs prefs = new Prefs(context);
        prefs.putThemeSyncLauncher(true);
        prefs.putSyncOpacity(true);
        FakeThemeProvider provider = new FakeThemeProvider();
        provider.setRow("current", new Object[]{
                3, "glass", "glass", "glass", PanelConfig.THEME_NIGHT, 60, 60, 60, 60,
                AtlasTheme.GLASS.night.card, AtlasTheme.GLASS.night.raised, 0x96667C99,
                AtlasTheme.GLASS.night.text, AtlasTheme.GLASS.night.textSecondary,
                AtlasTheme.GLASS.night.accent
        });
        provider.setRow("day", provider.row("current"));
        provider.setRow("night", provider.row("current"));
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(
                LauncherThemeSync.AUTHORITY, provider);

        android.content.Intent spoofed = new android.content.Intent(
                LauncherThemeSync.ACTION_THEME_CHANGED)
                .putExtra("version", 3)
                .putExtra("theme_id", "crimson")
                .putExtra("widget_opacity", 10);
        assertTrue(LauncherThemeSync.onBroadcast(context, spoofed));

        PanelConfig config = prefs.panelConfig();
        assertEquals(AtlasTheme.GLASS, config.colorTheme);
        assertEquals(PanelConfig.THEME_NIGHT, config.themeMode);
        assertTrue(config.syncedOpacity);
        assertEquals(Math.round(60 * 255f / 100f), config.effectiveBackgroundAlpha(true));
        assertEquals(0, config.themeStrokeArgb(true) == 0 ? -1 : 0);

        provider.setRow("current", new Object[]{
                3, "glass", "titanium", "glass", PanelConfig.THEME_AUTO, 60, 95, 60, 60,
                AtlasTheme.GLASS.night.card, AtlasTheme.GLASS.night.raised, 0x96667C99,
                AtlasTheme.GLASS.night.text, AtlasTheme.GLASS.night.textSecondary,
                AtlasTheme.GLASS.night.accent
        });
        provider.setRow("day", new Object[]{
                3, "titanium", "titanium", "glass", PanelConfig.THEME_AUTO, 95, 95, 60, 95,
                AtlasTheme.TITANIUM.day.card, AtlasTheme.TITANIUM.day.raised, 0x8CCFCFD6,
                AtlasTheme.TITANIUM.day.text, AtlasTheme.TITANIUM.day.textSecondary,
                AtlasTheme.TITANIUM.day.accent
        });
        provider.setRow("night", new Object[]{
                3, "glass", "titanium", "glass", PanelConfig.THEME_AUTO, 60, 95, 60, 60,
                AtlasTheme.GLASS.night.card, AtlasTheme.GLASS.night.raised, 0x96667C99,
                AtlasTheme.GLASS.night.text, AtlasTheme.GLASS.night.textSecondary,
                AtlasTheme.GLASS.night.accent
        });
        assertTrue(LauncherThemeSync.onBroadcast(context,
                new android.content.Intent(LauncherThemeSync.ACTION_THEME_CHANGED)));
        PanelConfig mixed = prefs.panelConfig();
        assertEquals(AtlasTheme.TITANIUM, mixed.dayColorTheme);
        assertEquals(AtlasTheme.GLASS, mixed.nightColorTheme);
        assertEquals(AtlasTheme.TITANIUM.day.card, mixed.widgetBackground(false));
        assertEquals(AtlasTheme.GLASS.night.card, mixed.widgetBackground(true));
        assertEquals(Math.round(95 * 255f / 100f), mixed.effectiveBackgroundAlpha(false));
        assertEquals(Math.round(60 * 255f / 100f), mixed.effectiveBackgroundAlpha(true));
    }

    @Test public void launcherThemeSyncV3AppliesResolvedPaletteForUnknownTheme() {
        Prefs prefs = new Prefs(context);
        prefs.putThemeSyncLauncher(true);
        prefs.putSyncOpacity(true);
        FakeThemeProvider provider = new FakeThemeProvider();
        Object[] customNight = new Object[]{
                3, "future_custom", "future_custom", "future_custom", PanelConfig.THEME_AUTO,
                -1, -1, -1, 74, 0xFF102030, 0xFF203040, 0x88AABBCC,
                0xFFF0F4F8, 0xFFA0B0C0, 0xFF3399FF
        };
        provider.setRow("current", customNight);
        provider.setRow("day", customNight);
        provider.setRow("night", customNight);
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(
                LauncherThemeSync.AUTHORITY, provider);

        assertTrue(LauncherThemeSync.onBroadcast(context,
                new android.content.Intent(LauncherThemeSync.ACTION_THEME_CHANGED)));

        PanelConfig config = prefs.panelConfig();
        assertEquals(0xFF102030, config.widgetBackground(true));
        assertEquals(0xFF102030, config.overlayBackgroundColor());
        assertEquals(0xFF3399FF, config.widgetStroke(true));
        assertEquals(0x88AABBCC, config.themeStrokeArgb(true));
        assertEquals(Math.round(74 * 255f / 100f), config.effectiveBackgroundAlpha(true));
        assertEquals(0xFF102030, config.effectivePalette(true).card);
        assertEquals(0xFFF0F4F8, config.effectivePalette(true).text);
    }

    private static final class FakeThemeProvider extends android.content.ContentProvider {
        private static final String[] COLUMNS = {
                "version", "theme_id", "theme_id_day", "theme_id_night", "theme_mode",
                "widget_opacity", "widget_opacity_day", "widget_opacity_night",
                "effective_opacity", "color_surface", "color_surface_raised", "color_stroke",
                "color_text_primary", "color_text_secondary", "color_accent"
        };
        private final java.util.Map<String, Object[]> rows = new java.util.HashMap<>();

        void setRow(String path, Object[] row) {
            rows.put(path, row);
        }

        Object[] row(String path) {
            return rows.get(path);
        }

        @Override public boolean onCreate() {
            return true;
        }

        @Override public android.database.Cursor query(android.net.Uri uri, String[] projection,
                String selection, String[] selectionArgs, String sortOrder) {
            Object[] row = rows.get(uri.getLastPathSegment());
            if (row == null) return null;
            android.database.MatrixCursor cursor = new android.database.MatrixCursor(COLUMNS, 1);
            cursor.addRow(row);
            return cursor;
        }

        @Override public String getType(android.net.Uri uri) {
            return null;
        }

        @Override public android.net.Uri insert(android.net.Uri uri, android.content.ContentValues v) {
            return null;
        }

        @Override public int delete(android.net.Uri uri, String s, String[] a) {
            return 0;
        }

        @Override public int update(android.net.Uri uri, android.content.ContentValues v, String s, String[] a) {
            return 0;
        }
    }
}
