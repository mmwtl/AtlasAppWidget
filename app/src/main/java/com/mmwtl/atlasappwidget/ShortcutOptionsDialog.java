package com.mmwtl.atlasappwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.concurrent.ExecutorService;

/**
 * Per-shortcut quick-settings dialog opened by long-pressing a tile on the panel/widget preview:
 * custom icon selection/reset, climate-transition toggle, fuel formula (for the fuel tile), and
 * removal from the panel or shortcut catalog.
 */
final class ShortcutOptionsDialog {
    interface Callbacks {
        void onPickIcon(AppEntry entry);

        void onChanged();
    }

    private ShortcutOptionsDialog() {
    }

    static Intent iconPickerIntent() {
        return new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    }

    static void importIcon(
            Activity activity,
            ExecutorService executor,
            Prefs prefs,
            String component,
            Uri uri,
            Runnable onImported
    ) {
        Toast.makeText(activity, R.string.icon_importing, Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            try {
                String previous = prefs.customIcon(component);
                String stored = CustomIconStore.importIcon(
                        activity.getApplicationContext(),
                        uri,
                        component
                );
                prefs.setCustomIcon(component, stored);
                if (!stored.equals(previous)) {
                    CustomIconStore.delete(activity.getApplicationContext(), previous);
                }
                IconLoader.clearComponent(component);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    Toast.makeText(activity, R.string.icon_saved, Toast.LENGTH_SHORT).show();
                    if (onImported != null) {
                        onImported.run();
                    }
                });
            } catch (IOException | SecurityException error) {
                AppLog.warn("Custom icon import failed for " + component, error);
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(activity,
                                R.string.icon_save_failed,
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    static void show(Activity activity, Prefs prefs, AppEntry entry, Callbacks callbacks) {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 18),
                Ui.dp(activity, 20), Ui.dp(activity, 6));

        content.addView(buildHeader(activity, prefs, entry));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(content)
                .setNegativeButton(R.string.close, null)
                .create();

        if (entry.isFuel()) {
            addFuelControls(activity, prefs, entry, dialog, content, callbacks);
        } else {
            addShortcutControls(activity, prefs, entry, dialog, content, callbacks);
        }

        CompactDialog.show(dialog);
    }

    private static View buildHeader(Activity activity, Prefs prefs, AppEntry entry) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        int iconSize = Ui.dp(activity, 48);
        PanelConfig config = prefs.panelConfig();
        FrameLayout mask = new FrameLayout(activity);
        mask.setBackground(Ui.rounded(Color.TRANSPARENT,
                iconSize * Math.max(0, Math.min(50, config.iconCornerPercent)) / 100f));
        mask.setClipToOutline(true);

        ImageView icon = new ImageView(activity);
        if (entry.isFuel()) {
            FuelTileDrawable fuel = new FuelTileDrawable(
                    activity.getString(R.string.fuel_free_short),
                    activity.getString(R.string.fuel_filled_short));
            fuel.showPreview();
            icon.setImageDrawable(fuel);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        } else {
            IconLoader.Result loaded = IconLoader.load(activity, prefs, entry, iconSize);
            icon.setImageDrawable(loaded.drawable);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }
        mask.addView(icon, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams maskParams = new LinearLayout.LayoutParams(iconSize, iconSize);
        maskParams.rightMargin = Ui.dp(activity, 14);
        header.addView(mask, maskParams);

        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(Ui.heading(activity, entry.label, 18));
        String subtitle = subtitleFor(activity, entry);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = Ui.text(activity, subtitle, 13, Ui.TEXT_SECONDARY);
            Ui.topMargin(subView, 2);
            titles.addView(subView);
        }
        header.addView(titles, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return header;
    }

    private static String subtitleFor(Activity activity, AppEntry entry) {
        if (entry.isFuel()) {
            return activity.getString(R.string.fuel_tile_picker_description);
        }
        if (entry.activityLabel != null && !entry.activityLabel.isEmpty()
                && !entry.activityLabel.equals(entry.label)) {
            return entry.activityLabel;
        }
        return entry.componentName != null ? entry.componentName.getPackageName() : "";
    }

    private static void addShortcutControls(
            Activity activity,
            Prefs prefs,
            AppEntry entry,
            AlertDialog dialog,
            LinearLayout parent,
            Callbacks callbacks
    ) {
        Button chooseIcon = Ui.button(activity, R.string.choose_image);
        Ui.topMargin(chooseIcon, 16);
        chooseIcon.setOnClickListener(view -> {
            dialog.dismiss();
            if (callbacks != null) {
                callbacks.onPickIcon(entry);
            }
        });
        parent.addView(chooseIcon);

        boolean hasCustom = prefs.customIcon(entry.componentKey) != null;
        if (hasCustom) {
            Button restoreIcon = Ui.button(activity, R.string.restore_system_icon);
            Ui.topMargin(restoreIcon, 8);
            restoreIcon.setOnClickListener(view -> {
                CustomIconStore.delete(activity, prefs.customIcon(entry.componentKey));
                prefs.setCustomIcon(entry.componentKey, null);
                IconLoader.clearComponent(entry.componentKey);
                dialog.dismiss();
                if (callbacks != null) {
                    callbacks.onChanged();
                }
            });
            parent.addView(restoreIcon);
        }

        Switch climateSwitch = new Switch(activity);
        climateSwitch.setText(R.string.climate_transition_enabled);
        climateSwitch.setTextColor(Ui.TEXT);
        climateSwitch.setTextSize(15);
        climateSwitch.setPadding(0, Ui.dp(activity, 14), 0, Ui.dp(activity, 8));
        climateSwitch.setChecked(prefs.isClimateTransitionEnabled(entry.componentKey));
        climateSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs.setClimateTransitionEnabled(entry.componentKey, checked);
            if (callbacks != null) {
                callbacks.onChanged();
            }
        });
        parent.addView(climateSwitch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button removeFromPanel = Ui.button(activity, R.string.remove_from_panel);
        Ui.topMargin(removeFromPanel, 8);
        removeFromPanel.setOnClickListener(view -> {
            prefs.setComponentSelected(entry.componentKey, false);
            dialog.dismiss();
            if (callbacks != null) {
                callbacks.onChanged();
            }
        });
        parent.addView(removeFromPanel);

        if (entry.isShortcut()) {
            Button deleteShortcut = Ui.button(activity, R.string.remove_shortcut);
            Ui.topMargin(deleteShortcut, 8);
            deleteShortcut.setOnClickListener(view -> {
                String custom = prefs.customIcon(entry.componentKey);
                if (custom != null) {
                    CustomIconStore.delete(activity, custom);
                }
                prefs.setCustomIcon(entry.componentKey, null);
                IconLoader.clearComponent(entry.componentKey);
                prefs.removeShortcut(entry.componentKey);
                dialog.dismiss();
                if (callbacks != null) {
                    callbacks.onChanged();
                }
            });
            parent.addView(deleteShortcut);
        }
    }

    private static void addFuelControls(
            Activity activity,
            Prefs prefs,
            AppEntry entry,
            AlertDialog dialog,
            LinearLayout parent,
            Callbacks callbacks
    ) {
        TextView summary = Ui.text(activity, FuelFormulaDialog.summary(activity, prefs),
                13, Ui.TEXT_SECONDARY);
        summary.setLineSpacing(0, 1.1f);
        Ui.topMargin(summary, 14);
        parent.addView(summary);

        Button editFormula = Ui.button(activity, R.string.change_fuel_formula);
        Ui.topMargin(editFormula, 8);
        boolean custom = prefs.getBoolean(Prefs.KEY_USE_CUSTOM_FUEL_FORMULA, false);
        editFormula.setVisibility(custom ? View.VISIBLE : View.GONE);

        Switch customSwitch = new Switch(activity);
        customSwitch.setText(R.string.use_custom_fuel_formula);
        customSwitch.setTextColor(Ui.TEXT);
        customSwitch.setTextSize(15);
        customSwitch.setPadding(0, Ui.dp(activity, 12), 0, Ui.dp(activity, 4));
        customSwitch.setChecked(custom);
        customSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs.putBoolean(Prefs.KEY_USE_CUSTOM_FUEL_FORMULA, checked);
            editFormula.setVisibility(checked ? View.VISIBLE : View.GONE);
            summary.setText(FuelFormulaDialog.summary(activity, prefs));
            if (callbacks != null) {
                callbacks.onChanged();
            }
        });
        parent.addView(customSwitch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        editFormula.setOnClickListener(view -> FuelFormulaDialog.show(activity, prefs, () -> {
            summary.setText(FuelFormulaDialog.summary(activity, prefs));
            if (callbacks != null) {
                callbacks.onChanged();
            }
        }));
        parent.addView(editFormula);

        Button removeFromPanel = Ui.button(activity, R.string.remove_from_panel);
        Ui.topMargin(removeFromPanel, 12);
        removeFromPanel.setOnClickListener(view -> {
            prefs.setComponentSelected(entry.componentKey, false);
            dialog.dismiss();
            if (callbacks != null) {
                callbacks.onChanged();
            }
        });
        parent.addView(removeFromPanel);
    }
}
