package com.mmwtl.atlasappwidget;

import java.util.Set;

/** Narrow workarounds for known Atlas/OneOS windows that do not report normal activity state. */
final class HeadUnitWindowRules {
    private static final String JARVIS_PACKAGE = "org.jarvis";
    private static final String JARVIS_VOICE_ACTIVITY = "org.jarvis.VoiceActivity";
    private static final String JARVIS_VOICE_WINDOW_TITLE = "JVoice";
    private static final String JARVIS_VOICE_INDICATOR_VIEW_ID =
            "org.jarvis:id/lottieAnimationView";

    private static final Set<String> FORCE_HIDE_PACKAGES = Set.of(
            "com.salat.gsplit",
            "com.geely.hvac",
            "com.geely.oneosphone",
            "com.android.settings",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
    );
    private static final Set<String> FORCE_HIDE_CLASSES = Set.of(
            "com.salat.gbinder.features.launcher.LauncherEntryActivity"
    );
    private static final Set<String> PASSTHROUGH_COMPONENTS = Set.of(
            JARVIS_PACKAGE + "/" + JARVIS_VOICE_ACTIVITY
    );

    private HeadUnitWindowRules() {
    }

    static boolean forceHide(String packageName, String className) {
        return FORCE_HIDE_PACKAGES.contains(value(packageName))
                || FORCE_HIDE_CLASSES.contains(value(className));
    }

    /**
     * Translucent indicator activities (such as Jarvis's voice-listening screen) sit full-screen
     * over HOME without obscuring it and must not hide HOME overlays.
     */
    static boolean isPassthroughWindow(String packageName, String className) {
        return PASSTHROUGH_COMPONENTS.contains(componentKey(packageName, className));
    }

    static boolean mayHostPassthroughWindow(String packageName) {
        return JARVIS_PACKAGE.equals(value(packageName));
    }

    static String passthroughIndicatorViewId(String packageName) {
        return JARVIS_PACKAGE.equals(value(packageName)) ? JARVIS_VOICE_INDICATOR_VIEW_ID : "";
    }

    static String passthroughClassForWindow(
            String packageName,
            String windowTitle,
            boolean hasIndicatorView
    ) {
        if (JARVIS_PACKAGE.equals(value(packageName))
                && (hasIndicatorView || JARVIS_VOICE_WINDOW_TITLE.equals(value(windowTitle)))) {
            return JARVIS_VOICE_ACTIVITY;
        }
        return "";
    }

    private static String componentKey(String packageName, String className) {
        String packageValue = value(packageName);
        String classValue = value(className);
        if (classValue.startsWith(".")) {
            classValue = packageValue + classValue;
        }
        return packageValue + "/" + classValue;
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }
}
