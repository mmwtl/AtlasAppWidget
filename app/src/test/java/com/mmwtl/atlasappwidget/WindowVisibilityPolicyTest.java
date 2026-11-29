package com.mmwtl.atlasappwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.accessibility.AccessibilityWindowInfo;

import org.junit.Test;

import java.util.List;
import java.util.Set;

public final class WindowVisibilityPolicyTest {
    private static final int WIDTH = 1440;
    private static final int HEIGHT = 1920;
    private static final Set<String> HOME_PACKAGES = Set.of("launcher", "settings");
    private static final Set<String> HOME_COMPONENTS = Set.of(
            "launcher/HomeActivity",
            "settings/FallbackHome"
    );

    @Test
    public void onlyAnUnidentifiedForegroundWindowCanDelayHiding() {
        WindowObservation anonymous = window("", "", true, true, 0, 0, WIDTH, HEIGHT, 4);
        WindowObservation genericJarvis = window("org.jarvis", "android.widget.FrameLayout",
                true, true, 0, 0, WIDTH, HEIGHT, 4);
        WindowObservation settings = window("com.android.settings", "Settings", false, false,
                0, 0, WIDTH, HEIGHT, 3);
        for (WindowObservation unknown : List.of(anonymous, genericJarvis)) {
            assertDecision(WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                    List.of(unknown), null, "", "");
            assertEquals(WindowVisibilityPolicy.Decision.PRESERVE_CURRENT,
                    WindowVisibilityPolicy.evaluate(List.of(unknown), WIDTH, HEIGHT, HOME_PACKAGES,
                            HOME_COMPONENTS, null, "", "", "own", 85, false, true));
            assertEquals(WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                    WindowVisibilityPolicy.evaluate(List.of(unknown, settings), WIDTH, HEIGHT,
                            HOME_PACKAGES, HOME_COMPONENTS, null, "", "", "own", 85, false, true));
        }
        assertFalse(WindowVisibilityPolicy.isUnidentifiedWindow(window("org.jarvis",
                "org.jarvis.MainActivity", true, true, 0, 0, WIDTH, HEIGHT, 4)));
        assertFalse(WindowVisibilityPolicy.isUnidentifiedWindow(window("maps",
                "android.widget.FrameLayout", true, true, 0, 0, WIDTH, HEIGHT, 4)));
    }

    @Test
    public void repeatedPollsDoNotRestartTheDelayOrConfirmAnOldSnapshot() {
        WindowHideRecheck recheck = new WindowHideRecheck();
        int[] requests = {0};
        Runnable refresh = () -> requests[0]++;
        assertTrue(recheck.awaitFreshRead(100, 110, refresh));
        assertTrue(recheck.awaitFreshRead(140, 250, refresh));
        assertTrue(recheck.awaitFreshRead(140, 315, refresh));
        assertFalse(recheck.awaitFreshRead(311, 320, refresh));
        assertEquals(1, requests[0]);
        recheck.reset();
        assertTrue(recheck.awaitFreshRead(400, 400, refresh));
        assertFalse(recheck.awaitFreshRead(400, 3000, refresh));
        assertEquals(2, requests[0]);
    }

    @Test
    public void homeWithFocusedFreeformWindowRemainsVisible() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(
                        window("launcher", "HomeActivity", true, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("maps", "MapActivity", true, true,
                                180, 300, 1180, 1450, 4)
                ),
                activity("maps", "MapActivity"),
                "maps",
                "MapActivity"
        );
    }

    @Test
    public void fullscreenApplicationAboveHomeHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("video", "PlayerActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("video", "PlayerActivity"),
                "video",
                "PlayerActivity"
        );
    }

    @Test
    public void settingsActivityIsNotMistakenForFallbackHome() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(window("settings", "Settings", true, true,
                        0, 0, WIDTH, HEIGHT, 3)),
                activity("settings", "Settings"),
                "settings",
                "Settings"
        );
    }

    @Test
    public void freeformSettingsAboveRealHomeRemainsVisible() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("settings", "Settings", true, true,
                                250, 300, 1100, 1500, 4)
                ),
                activity("settings", "Settings"),
                "settings",
                "Settings"
        );
    }

    @Test
    public void arbitraryFullscreenOverlayHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        new WindowObservation(
                                "third.party.overlay", "Overlay", 3,
                                true, true, 8, 0, 0, WIDTH, HEIGHT)
                ),
                null,
                "third.party.overlay",
                "Overlay"
        );
    }

    @Test
    public void knownGInputBridgeLauncherEntryAlwaysHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(window("launcher", "HomeActivity", false, false,
                        0, 0, WIDTH, HEIGHT, 0)),
                activity("com.salat.gbinder",
                        "com.salat.gbinder.features.launcher.LauncherEntryActivity"),
                "com.salat.gbinder",
                "com.salat.gbinder.features.launcher.LauncherEntryActivity"
        );
    }

    @Test
    public void restoredFreeformGsplitHidesPanelWithStaleLauncherEvent() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("com.salat.gsplit", "com.salat.gsplit.presentation.MainActivity",
                                true, true, 180, 300, 1180, 1450, 4)
                ),
                activity("launcher", "HomeActivity"),
                "launcher",
                "HomeActivity"
        );
    }

    @Test
    public void staleGsplitUsageDoesNotHideActiveHomeWindow() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(window("launcher", "HomeActivity", true, true,
                        0, 0, WIDTH, HEIGHT, 0)),
                activity("com.salat.gsplit", "com.salat.gsplit.presentation.MainActivity"),
                "",
                ""
        );
    }

    @Test
    public void twoFreeformWindowsHidePanelWhenTheirUnionReachesThreshold() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("maps", "MapActivity", true, true,
                                0, 0, WIDTH / 2, HEIGHT, 4),
                        window("music", "MusicActivity", false, false,
                                WIDTH / 2, 0, WIDTH, HEIGHT, 4)
                ),
                activity("maps", "MapActivity"),
                "maps",
                "MapActivity"
        );
    }

    @Test
    public void overlappingFreeformWindowsCountSharedAreaOnlyOnce() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("maps", "MapActivity", true, true,
                                0, 0, 864, 1536, 4),
                        window("music", "MusicActivity", false, false,
                                576, 0, WIDTH, 1536, 4)
                ),
                activity("maps", "MapActivity"),
                "maps",
                "MapActivity"
        );
    }

    @Test
    public void configuredThresholdAppliesToCombinedWindowArea() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("maps", "MapActivity", true, true,
                                0, 0, 864, 1536, 4),
                        window("music", "MusicActivity", false, false,
                                576, 0, WIDTH, 1536, 4)
                ),
                activity("maps", "MapActivity"),
                "maps",
                "MapActivity",
                80
        );
    }

    @Test
    public void homeWithoutOtherWindowsIsVisible() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(window("launcher", "HomeActivity", true, true,
                        0, 0, WIDTH, HEIGHT, 0)),
                activity("launcher", "HomeActivity"),
                "launcher",
                "HomeActivity"
        );
    }

    @Test
    public void launcherAllAppsStateHidesPanelEvenWithinHomeActivity() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(new WindowObservation(
                        "launcher",
                        "com.android.launcher3.Launcher",
                        AccessibilityWindowInfo.TYPE_APPLICATION,
                        true,
                        true,
                        0,
                        0,
                        0,
                        WIDTH,
                        HEIGHT,
                        true
                )),
                activity("launcher", "com.android.launcher3.Launcher"),
                "launcher",
                "com.android.launcher3.Launcher"
        );
    }

    @Test
    public void appListOnlyShowsPanelForFocusedLauncher3AllApps() {
        assertAppListDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(new WindowObservation(
                        "com.android.launcher3",
                        "com.android.launcher3.Launcher",
                        AccessibilityWindowInfo.TYPE_APPLICATION,
                        true,
                        true,
                        0,
                        0,
                        0,
                        WIDTH,
                        HEIGHT,
                        true
                ))
        );
    }

    @Test
    public void appListOnlyHidesPanelOnLauncherWorkspace() {
        assertAppListDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(window("launcher", "HomeActivity", true, true,
                        0, 0, WIDTH, HEIGHT, 0))
        );
    }

    private static WindowObservation window(
            String packageName,
            String className,
            boolean active,
            boolean focused,
            int left,
            int top,
            int right,
            int bottom,
            int layer
    ) {
        return new WindowObservation(
                packageName,
                className,
                AccessibilityWindowInfo.TYPE_APPLICATION,
                active,
                focused,
                layer,
                left,
                top,
                right,
                bottom
        );
    }

    private static ForegroundEventTracker.VisibleActivity activity(
            String packageName,
            String className
    ) {
        return new ForegroundEventTracker.VisibleActivity(packageName, className, 1L);
    }

    @Test
    public void settingsWindowAboveRealHomeHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("com.android.settings", "SubSettings", true, true,
                                0, 120, WIDTH, 1680, 4)
                ),
                activity("com.android.settings", "SubSettings"),
                "com.android.settings",
                "SubSettings"
        );
    }

    @Test
    public void permissionControllerDialogAboveRealHomeHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("com.android.permissioncontroller", "GrantPermissionsActivity", true, true,
                                200, 500, 1240, 1400, 4)
                ),
                activity("com.android.permissioncontroller", "GrantPermissionsActivity"),
                "com.android.permissioncontroller",
                "GrantPermissionsActivity"
        );
    }

    @Test
    public void jarvisVoiceActivityAboveHomeKeepsPanelVisible() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity"
        );
    }

    @Test
    public void jarvisVoiceActivityWithGenericRootClassUsesForegroundDisambiguation() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("org.jarvis", "android.widget.FrameLayout", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "",
                ""
        );
    }

    @Test
    public void jarvisMainActivityAboveHomeHidesPanel() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("org.jarvis", "org.jarvis.MainActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.MainActivity"),
                "org.jarvis",
                "org.jarvis.MainActivity"
        );
    }

    @Test
    public void jarvisVoiceActivityAboveFullscreenAppKeepsPanelHidden() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("org.jarvis", "android.widget.FrameLayout", false, false,
                                0, 0, WIDTH, HEIGHT, 3),
                        window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity"
        );
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("video", "PlayerActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 1),
                        window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity"
        );
    }

    @Test
    public void jarvisVoiceActivityAbovePermissionDialogKeepsPanelHidden() {
        assertDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        window("launcher", "HomeActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 0),
                        window("com.android.permissioncontroller", "GrantPermissionsActivity",
                                false, false, 200, 500, 1240, 1400, 4),
                        window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                                0, 0, WIDTH, HEIGHT, 5)
                ),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity"
        );
    }

    @Test
    public void jarvisVoiceActivityOverLauncherAllAppsPreservesVisibilityMode() {
        WindowObservation allApps = new WindowObservation(
                "com.android.launcher3",
                "com.android.launcher3.Launcher",
                AccessibilityWindowInfo.TYPE_APPLICATION,
                false,
                false,
                0,
                0,
                0,
                WIDTH,
                HEIGHT,
                true
        );
        WindowObservation voice = window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                0, 0, WIDTH, HEIGHT, 5);
        assertEquals(WindowVisibilityPolicy.Decision.HOME_HIDDEN, WindowVisibilityPolicy.evaluate(
                List.of(allApps, voice),
                WIDTH,
                HEIGHT,
                Set.of("com.android.launcher3"),
                Set.of("com.android.launcher3/com.android.launcher3.Launcher"),
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity",
                "com.mmwtl.atlasappwidget",
                WindowVisibilityPolicy.DEFAULT_HIDE_THRESHOLD_PERCENT,
                false
        ));
        assertAppListDecision(
                WindowVisibilityPolicy.Decision.HOME_VISIBLE,
                List.of(allApps, voice)
        );
        assertAppListDecision(
                WindowVisibilityPolicy.Decision.HOME_HIDDEN,
                List.of(
                        allApps,
                        window("maps", "MapActivity", false, false,
                                0, 0, WIDTH, HEIGHT, 2),
                        voice
                )
        );
    }

    @Test
    public void jarvisVoiceActivityOccludingUnderlyingWindowsPreservesCurrentVisibility() {
        List<WindowObservation> occludedByVoice = List.of(
                new WindowObservation(
                        "com.android.systemui", "", AccessibilityWindowInfo.TYPE_SYSTEM,
                        false, false, 2, 0, 1864, WIDTH, HEIGHT),
                new WindowObservation(
                        "com.mmwtl.atlasappwidget", "", AccessibilityWindowInfo.TYPE_SYSTEM,
                        false, false, 1, 100, 1200, 900, 1500),
                window("org.jarvis", "org.jarvis.VoiceActivity", true, true,
                        0, 0, WIDTH, HEIGHT, 0)
        );
        assertDecision(
                WindowVisibilityPolicy.Decision.PRESERVE_CURRENT,
                occludedByVoice,
                activity("org.jarvis", "org.jarvis.VoiceActivity"),
                "org.jarvis",
                "org.jarvis.VoiceActivity"
        );
        assertAppListDecision(
                WindowVisibilityPolicy.Decision.PRESERVE_CURRENT,
                occludedByVoice
        );
    }

    @Test
    public void jarvisPassthroughRulesIdentifyVoiceWindowOnly() {
        assertTrue(HeadUnitWindowRules.isPassthroughWindow("org.jarvis", "org.jarvis.VoiceActivity"));
        assertTrue(HeadUnitWindowRules.isPassthroughWindow("org.jarvis", ".VoiceActivity"));
        assertFalse(HeadUnitWindowRules.isPassthroughWindow("org.jarvis", "org.jarvis.MainActivity"));
        assertEquals("org.jarvis.VoiceActivity",
                HeadUnitWindowRules.passthroughClassForWindow("org.jarvis", "JVoice", false));
        assertEquals("org.jarvis.VoiceActivity",
                HeadUnitWindowRules.passthroughClassForWindow("org.jarvis", "", true));
        assertEquals("",
                HeadUnitWindowRules.passthroughClassForWindow("org.jarvis", "Jarvis", false));
        assertEquals("",
                HeadUnitWindowRules.passthroughClassForWindow("other.app", "JVoice", true));
    }

    private static void assertDecision(
            WindowVisibilityPolicy.Decision expected,
            List<WindowObservation> windows,
            ForegroundEventTracker.VisibleActivity foreground,
            String eventPackage,
            String eventClass
    ) {
        assertDecision(expected, windows, foreground, eventPackage, eventClass,
                WindowVisibilityPolicy.DEFAULT_HIDE_THRESHOLD_PERCENT);
    }

    private static void assertDecision(
            WindowVisibilityPolicy.Decision expected,
            List<WindowObservation> windows,
            ForegroundEventTracker.VisibleActivity foreground,
            String eventPackage,
            String eventClass,
            int thresholdPercent
    ) {
        assertEquals(expected, WindowVisibilityPolicy.evaluate(
                windows,
                WIDTH,
                HEIGHT,
                HOME_PACKAGES,
                HOME_COMPONENTS,
                foreground,
                eventPackage,
                eventClass,
                "com.mmwtl.atlasappwidget",
                thresholdPercent
        ));
    }

    private static void assertAppListDecision(
            WindowVisibilityPolicy.Decision expected,
            List<WindowObservation> windows
    ) {
        assertEquals(expected, WindowVisibilityPolicy.evaluate(
                windows,
                WIDTH,
                HEIGHT,
                HOME_PACKAGES,
                HOME_COMPONENTS,
                null,
                "",
                "",
                "com.mmwtl.atlasappwidget",
                WindowVisibilityPolicy.DEFAULT_HIDE_THRESHOLD_PERCENT,
                true
        ));
    }
}
