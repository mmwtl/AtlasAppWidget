package com.mmwtl.atlasappwidget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Switch;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class PreviewTileInteractionTest {
    private final Context context = RuntimeEnvironment.getApplication();

    @Test
    public void prefsMoveSelectedToReordersForwardBackwardAndPreservesHiddenKeys() {
        Prefs prefs = new Prefs(context);
        prefs.setComponentSelected("a/A", true);
        prefs.setComponentSelected("hidden/H", true);
        prefs.setComponentSelected("b/B", true);
        prefs.setComponentSelected("c/C", true);

        assertTrue(prefs.moveSelectedTo("a/A", "c/C"));
        assertEquals(Arrays.asList("hidden/H", "b/B", "c/C", "a/A"), prefs.selectedComponents());

        assertTrue(prefs.moveSelectedTo("a/A", "b/B"));
        assertEquals(Arrays.asList("hidden/H", "a/A", "b/B", "c/C"), prefs.selectedComponents());

        assertFalse(prefs.moveSelectedTo("a/A", "a/A"));
        assertFalse(prefs.moveSelectedTo("missing/M", "b/B"));
    }

    @Test
    public void prefsMoveSelectedToStaysIsolatedPerWidgetProfile() {
        Prefs shared = new Prefs(context);
        shared.setComponentSelected("a/A", true);
        shared.setComponentSelected("b/B", true);
        shared.setComponentSelected("c/C", true);

        Prefs widget = shared.forWidget(42);
        assertTrue(widget.moveSelectedTo("c/C", "a/A"));
        assertEquals(Arrays.asList("c/C", "a/A", "b/B"), widget.selectedComponents());
        assertEquals(Arrays.asList("a/A", "b/B", "c/C"), shared.selectedComponents());
    }

    @Test
    public void reorderArrayShiftsSlotsCleanly() {
        int[] forward = {0, 1, 2, 3};
        PreviewTileInteraction.reorderArray(forward, 0, 2);
        assertArrayEquals(new int[]{1, 2, 0, 3}, forward);

        int[] backward = {0, 1, 2, 3};
        PreviewTileInteraction.reorderArray(backward, 3, 1);
        assertArrayEquals(new int[]{0, 3, 1, 2}, backward);
    }

    @Test
    public void dragOnScaledPreviewReordersAndCancelsLongPress() {
        List<AppEntry> entries = Arrays.asList(
                app("com.one", ".A", "One"),
                app("com.two", ".B", "Two"),
                app("com.three", ".C", "Three")
        );
        AppEntry[] reordered = new AppEntry[2];
        AppEntry[] longPressed = new AppEntry[1];
        PreviewTileInteraction overlay = buildInteractionHost(entries, 4, 0.5f,
                new PreviewTileInteraction.Listener() {
                    @Override
                    public void onReorder(AppEntry moved, AppEntry target) {
                        reordered[0] = moved;
                        reordered[1] = target;
                    }

                    @Override
                    public void onLongPress(AppEntry entry) {
                        longPressed[0] = entry;
                    }
                });

        // Host is 400px wide, preview is 400px scaled 0.5x around center (200),
        // so preview occupies [100..300] and 4 cells of 100px each map to [100..150], [150..200],
        // [200..250], [250..300] in overlay coords.
        long downTime = SystemClock.uptimeMillis();
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_DOWN, 125f, 50f));
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_MOVE, 180f, 50f));
        // Drag onto the 4th (empty) slot: should clamp to the last occupied slot (index 2).
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_MOVE, 275f, 50f));
        ShadowLooper.idleMainLooper(overlay.longPressTimeoutMs() + 100, TimeUnit.MILLISECONDS);
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_UP, 275f, 50f));

        assertNull("dragging must cancel long press", longPressed[0]);
        assertEquals(entries.get(0), reordered[0]);
        assertEquals(entries.get(2), reordered[1]);
    }

    @Test
    public void canceledDragDoesNotCommitReorder() {
        List<AppEntry> entries = Arrays.asList(
                app("com.one", ".A", "One"),
                app("com.two", ".B", "Two")
        );
        boolean[] called = {false};
        PreviewTileInteraction overlay = buildInteractionHost(entries, 2, 1f,
                new PreviewTileInteraction.Listener() {
                    @Override
                    public void onReorder(AppEntry moved, AppEntry target) {
                        called[0] = true;
                    }

                    @Override
                    public void onLongPress(AppEntry entry) {
                        called[0] = true;
                    }
                });

        long downTime = SystemClock.uptimeMillis();
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_DOWN, 50f, 50f));
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_MOVE, 150f, 50f));
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_CANCEL, 150f, 50f));

        assertFalse(called[0]);
    }

    @Test
    public void longPressWithoutDragInvokesOptionsCallback() {
        List<AppEntry> entries = Arrays.asList(
                app("com.one", ".A", "One"),
                app("com.two", ".B", "Two")
        );
        AppEntry[] longPressed = new AppEntry[1];
        boolean[] reordered = {false};
        PreviewTileInteraction overlay = buildInteractionHost(entries, 2, 1f,
                new PreviewTileInteraction.Listener() {
                    @Override
                    public void onReorder(AppEntry moved, AppEntry target) {
                        reordered[0] = true;
                    }

                    @Override
                    public void onLongPress(AppEntry entry) {
                        longPressed[0] = entry;
                    }
                });

        long downTime = SystemClock.uptimeMillis();
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_DOWN, 150f, 50f));
        ShadowLooper.idleMainLooper(overlay.longPressTimeoutMs() + 50, TimeUnit.MILLISECONDS);
        // Subsequent finger movement after long press must not start a drag.
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_MOVE, 50f, 50f));
        overlay.onTouchEvent(motion(downTime, MotionEvent.ACTION_UP, 50f, 50f));

        assertEquals(entries.get(1), longPressed[0]);
        assertFalse(reordered[0]);
    }

    @Test
    public void shortcutOptionsDialogControlsIconClimateAndRemoval() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).create().start().resume();
        try {
            Activity activity = controller.get();
            Prefs prefs = new Prefs(context);
            AppEntry entry = app("com.example", ".Main", "Maps");
            prefs.setComponentSelected(entry.componentKey, true);
            prefs.setCustomIcon(entry.componentKey, "internal:test.img");

            AppEntry[] picked = new AppEntry[1];
            int[] changed = {0};
            ShortcutOptionsDialog.show(activity, prefs, entry,
                    new ShortcutOptionsDialog.Callbacks() {
                        @Override
                        public void onPickIcon(AppEntry pickedEntry) {
                            picked[0] = pickedEntry;
                        }

                        @Override
                        public void onChanged() {
                            changed[0]++;
                        }
                    });

            AlertDialog dialog = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            assertNotNull(dialog);
            assertTrue(dialog.isShowing());
            View root = dialog.findViewById(android.R.id.content);
            assertNotNull(MainActivityTest.find(root, "Выбрать изображение"));
            assertNotNull(MainActivityTest.find(root, "Вернуть системную иконку"));
            View climate = MainActivityTest.find(root, "Скрывать климат при запуске");
            assertNotNull(climate);
            ((Switch) climate).performClick();
            assertTrue(prefs.isClimateTransitionEnabled(entry.componentKey));

            MainActivityTest.find(root, "Вернуть системную иконку").performClick();
            assertNull(prefs.customIcon(entry.componentKey));
            assertTrue(changed[0] >= 2);
            assertFalse(dialog.isShowing());

            // Reopen without custom icon: restore button is hidden; picking icon triggers callback.
            ShortcutOptionsDialog.show(activity, prefs, entry,
                    new ShortcutOptionsDialog.Callbacks() {
                        @Override
                        public void onPickIcon(AppEntry pickedEntry) {
                            picked[0] = pickedEntry;
                        }

                        @Override
                        public void onChanged() {
                            changed[0]++;
                        }
                    });
            AlertDialog second = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            View secondRoot = second.findViewById(android.R.id.content);
            assertNull(MainActivityTest.find(secondRoot, "Вернуть системную иконку"));
            MainActivityTest.find(secondRoot, "Выбрать изображение").performClick();
            assertEquals(entry, picked[0]);

            // Remove from panel clears selection.
            ShortcutOptionsDialog.show(activity, prefs, entry,
                    new ShortcutOptionsDialog.Callbacks() {
                        @Override
                        public void onPickIcon(AppEntry pickedEntry) {
                        }

                        @Override
                        public void onChanged() {
                            changed[0]++;
                        }
                    });
            AlertDialog third = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            MainActivityTest.find(third.findViewById(android.R.id.content), "Убрать с панели")
                    .performClick();
            assertFalse(prefs.selectedComponents().contains(entry.componentKey));
        } finally {
            controller.pause().stop().destroy();
            ShadowLooper.runUiThreadTasks();
        }
    }

    @Test
    public void shortcutOptionsDialogForFuelShowsFormulaAndRemoval() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).create().start().resume();
        try {
            Activity activity = controller.get();
            Prefs prefs = new Prefs(context);
            AppEntry fuel = AppEntry.fuel("Топливо", "Встроенная живая плитка бака");
            prefs.setComponentSelected(fuel.componentKey, true);

            ShortcutOptionsDialog.show(activity, prefs, fuel,
                    new ShortcutOptionsDialog.Callbacks() {
                        @Override
                        public void onPickIcon(AppEntry pickedEntry) {
                        }

                        @Override
                        public void onChanged() {
                        }
                    });

            AlertDialog dialog = (AlertDialog) ShadowAlertDialog.getLatestDialog();
            assertNotNull(dialog);
            View root = dialog.findViewById(android.R.id.content);
            assertNull(MainActivityTest.find(root, "Выбрать изображение"));
            assertNull(MainActivityTest.find(root, "Скрывать климат при запуске"));
            View customSwitch = MainActivityTest.find(root, "Использовать свою формулу");
            assertNotNull(customSwitch);
            View editButton = MainActivityTest.find(root, "Изменить формулу");
            assertNotNull(editButton);
            assertFalse(MainActivityTest.shown(editButton));

            ((Switch) customSwitch).performClick();
            assertTrue(prefs.getBoolean(Prefs.KEY_USE_CUSTOM_FUEL_FORMULA, false));
            assertTrue(MainActivityTest.shown(editButton));

            MainActivityTest.find(root, "Убрать с панели").performClick();
            assertFalse(prefs.selectedComponents().contains(fuel.componentKey));
        } finally {
            controller.pause().stop().destroy();
            ShadowLooper.runUiThreadTasks();
        }
    }

    private PreviewTileInteraction buildInteractionHost(
            List<AppEntry> entries,
            int totalSlots,
            float scale,
            PreviewTileInteraction.Listener listener
    ) {
        int cellSize = 100;
        int totalWidth = totalSlots * cellSize;
        FrameLayout host = new FrameLayout(context);
        android.widget.LinearLayout preview = new android.widget.LinearLayout(context);
        preview.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        List<PreviewTileInteraction.Slot> slots = new ArrayList<>();
        for (int i = 0; i < totalSlots; i++) {
            View cell = new View(context);
            preview.addView(cell, new android.widget.LinearLayout.LayoutParams(cellSize, cellSize));
            AppEntry entry = i < entries.size() ? entries.get(i) : null;
            slots.add(new PreviewTileInteraction.Slot(cell, 0, 0, entry));
        }
        host.addView(preview, new FrameLayout.LayoutParams(totalWidth, cellSize));
        PreviewTileInteraction overlay =
                new PreviewTileInteraction(context, preview, slots, listener);
        host.addView(overlay, new FrameLayout.LayoutParams(totalWidth, cellSize));

        host.measure(
                View.MeasureSpec.makeMeasureSpec(totalWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(cellSize, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, totalWidth, cellSize);
        preview.setPivotX(totalWidth / 2f);
        preview.setPivotY(cellSize / 2f);
        preview.setScaleX(scale);
        preview.setScaleY(scale);
        return overlay;
    }

    private static AppEntry app(String pkg, String cls, String label) {
        return new AppEntry(new ComponentName(pkg, pkg + cls), label, label);
    }

    private static MotionEvent motion(long downTime, int action, float x, float y) {
        return MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0);
    }
}
