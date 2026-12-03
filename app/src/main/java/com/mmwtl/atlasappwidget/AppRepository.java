package com.mmwtl.atlasappwidget;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class AppRepository {
    private AppRepository() {
    }

    static List<AppEntry> loadLaunchableActivities(Context context) {
        PackageManager packageManager = context.getPackageManager();
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.MATCH_ALL
        );
        Map<String, AppEntry> unique = new LinkedHashMap<>();
        for (ResolveInfo info : resolved) {
            ActivityInfo activity = info.activityInfo;
            if (!available(activity)) {
                continue;
            }
            ComponentName component = new ComponentName(activity.packageName, activity.name);
            String appLabel = safeLabel(activity.applicationInfo.loadLabel(packageManager), activity.packageName);
            String activityLabel = safeLabel(info.loadLabel(packageManager), activity.name);
            AppEntry entry = new AppEntry(component, appLabel, activityLabel);
            unique.put(entry.componentKey, entry);
        }

        for (ShortcutEntry shortcut : loadValidShortcuts(context)) {
            String targetLabel = safeActivityLabel(packageManager, shortcut.componentName);
            unique.put(shortcut.spec.key, new AppEntry(shortcut, targetLabel));
        }

        ArrayList<AppEntry> result = new ArrayList<>(unique.values());
        result.add(carPlayEntry(context, new ComponentName(context, CarPlayLaunchActivity.class)));
        result.add(AppEntry.fuel(
                context.getString(R.string.fuel_tile_name),
                context.getString(R.string.fuel_tile_picker_description)
        ));
        result.sort(Comparator
                .comparingInt((AppEntry item) -> item.isFuel() ? 0 : 1)
                .thenComparing(item -> item.label.toLowerCase(Locale.getDefault()))
                .thenComparing(item -> item.activityLabel.toLowerCase(Locale.getDefault())));
        return result;
    }

    static List<ResolveInfo> loadShortcutProviders(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent createShortcut = new Intent(Intent.ACTION_CREATE_SHORTCUT);
        List<ResolveInfo> shortcuts = new ArrayList<>(
                pm.queryIntentActivities(createShortcut, PackageManager.MATCH_DEFAULT_ONLY));
        shortcuts.removeIf(info -> !available(info.activityInfo)
                || (info.activityInfo.permission != null && context.checkSelfPermission(
                        info.activityInfo.permission) != PackageManager.PERMISSION_GRANTED));
        shortcuts.sort(new ResolveInfo.DisplayNameComparator(pm));
        return shortcuts;
    }

    static List<AppEntry> loadSelectedActivities(Context context, Prefs prefs) {
        List<String> selectedKeys = prefs.selectedComponents();
        if (selectedKeys.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> selectedKeySet = new LinkedHashSet<>(selectedKeys);

        PackageManager packageManager = context.getPackageManager();
        Map<String, AppEntry> byComponent = new LinkedHashMap<>();
        ComponentName carPlay = new ComponentName(context, CarPlayLaunchActivity.class);
        String carPlayKey = carPlay.flattenToString();
        if (selectedKeySet.contains(carPlayKey)) {
            byComponent.put(carPlayKey, carPlayEntry(context, carPlay));
        }
        if (selectedKeySet.contains(AppEntry.FUEL_COMPONENT_KEY)) {
            byComponent.put(AppEntry.FUEL_COMPONENT_KEY, AppEntry.fuel(
                    context.getString(R.string.fuel_tile_name),
                    context.getString(R.string.fuel_tile_picker_description)
            ));
        }
        for (ShortcutEntry shortcut : loadValidShortcuts(context)) {
            if (selectedKeySet.contains(shortcut.spec.key)) {
                byComponent.put(shortcut.spec.key, new AppEntry(shortcut,
                        safeActivityLabel(packageManager, shortcut.componentName)));
            }
        }
        Intent launcherIntent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.MATCH_ALL
        );
        for (ResolveInfo info : resolved) {
            ActivityInfo activity = info.activityInfo;
            if (!available(activity)) {
                continue;
            }
            ComponentName component = new ComponentName(activity.packageName, activity.name);
            String key = component.flattenToString();
            if (!selectedKeySet.contains(key)) {
                continue;
            }
            String appLabel = safeLabel(
                    activity.applicationInfo.loadLabel(packageManager),
                    activity.packageName
            );
            String activityLabel = safeLabel(info.loadLabel(packageManager), activity.name);
            byComponent.put(key, new AppEntry(component, appLabel, activityLabel));
        }

        ArrayList<AppEntry> selected = new ArrayList<>();
        for (String key : selectedKeys) {
            AppEntry entry = byComponent.get(key);
            if (entry != null) {
                selected.add(entry);
            }
        }
        return selected;
    }

    static List<AppEntry> placeholderSelectedActivities(Context context, Prefs prefs) {
        List<AppEntry> result = new ArrayList<>();
        Map<String, ShortcutEntry> shortcuts = new LinkedHashMap<>();
        for (ShortcutEntry shortcut : loadValidShortcuts(context)) {
            shortcuts.put(shortcut.spec.key, shortcut);
        }
        ComponentName carPlay = new ComponentName(context, CarPlayLaunchActivity.class);
        for (String key : prefs.selectedComponents()) {
            if (AppEntry.FUEL_COMPONENT_KEY.equals(key)) {
                result.add(AppEntry.fuel(
                        context.getString(R.string.fuel_tile_name),
                        context.getString(R.string.fuel_tile_picker_description)
                ));
                continue;
            }
            ComponentName component = ComponentName.unflattenFromString(key);
            if (component != null) {
                result.add(carPlay.equals(component)
                        ? carPlayEntry(context, carPlay) : new AppEntry(component, "", ""));
                continue;
            }
            ShortcutEntry shortcut = shortcuts.get(key);
            if (shortcut != null) {
                result.add(new AppEntry(shortcut, ""));
            }
        }
        return result;
    }

    private static AppEntry carPlayEntry(Context context, ComponentName component) {
        return new AppEntry(component, context.getString(R.string.carplay_shortcut_name),
                context.getString(R.string.carplay_shortcut_description));
    }

    private static List<ShortcutEntry> loadValidShortcuts(Context context) {
        PackageManager packageManager = context.getPackageManager();
        ArrayList<ShortcutEntry> result = new ArrayList<>();
        for (ShortcutSpec spec : new Prefs(context).shortcutCatalog()) {
            try {
                ShortcutEntry entry = new ShortcutEntry(spec);
                Intent intent = ShortcutSpec.sanitize(spec.parseIntent());
                if (shortcutTarget(packageManager, intent) == null) {
                    continue;
                }
                result.add(entry);
            } catch (Exception invalid) {
                AppLog.warnRateLimited("shortcut-invalid-" + spec.key,
                        "Ignoring unavailable shortcut", invalid);
            }
        }
        return result;
    }

    /**
     * Returns the exported, enabled activity a sanitized shortcut intent opens, or null. Explicit
     * intents name it; implicit ones (Contacts call/message shortcuts) resolve to the current
     * default handler.
     */
    static ActivityInfo shortcutTarget(PackageManager packageManager, Intent intent) {
        ActivityInfo info;
        try {
            if (intent.getComponent() != null) {
                info = packageManager.getActivityInfo(intent.getComponent(), 0);
            } else {
                // With several handlers resolveActivity returns the system chooser, so prefer
                // the default handler among the real candidates and otherwise take the first.
                ResolveInfo preferred = packageManager.resolveActivity(
                        intent, PackageManager.MATCH_DEFAULT_ONLY);
                info = null;
                for (ResolveInfo candidate : packageManager.queryIntentActivities(
                        intent, PackageManager.MATCH_DEFAULT_ONLY)) {
                    if (info == null || preferred != null
                            && candidate.activityInfo.name.equals(preferred.activityInfo.name)
                            && candidate.activityInfo.packageName.equals(
                                    preferred.activityInfo.packageName)) {
                        info = candidate.activityInfo;
                    }
                }
            }
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
        if (!available(info)) {
            return null;
        }
        return info;
    }

    private static boolean available(ActivityInfo info) {
        return info != null && info.exported && info.enabled
                && info.applicationInfo != null && info.applicationInfo.enabled
                && (info.applicationInfo.flags & ApplicationInfo.FLAG_SUSPENDED) == 0;
    }

    private static String safeActivityLabel(PackageManager packageManager,
            ComponentName component) {
        try {
            ActivityInfo info = packageManager.getActivityInfo(component, 0);
            return safeLabel(info.loadLabel(packageManager), component.getClassName());
        } catch (Exception ignored) {
            return component.getClassName();
        }
    }

    private static String safeLabel(CharSequence value, String fallback) {
        if (value == null || value.toString().trim().isEmpty()) {
            return fallback;
        }
        return value.toString().trim();
    }
}
