package com.mmwtl.atlasappwidget;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/** Real AppWidget RemoteViews previews shared by the settings screen and the setup dialog. */
final class WidgetPreview {
    private WidgetPreview() {
    }

    /**
     * Applies the widget RemoteViews at the host-reported size, scaled down to fit the host
     * width and {@code maxHeightPx}. A transparent blocker keeps the preview inert.
     */
    static void render(Context context, FrameLayout host, Prefs prefs, List<AppEntry> entries,
            Bundle options, int maxHeightPx) {
        render(context, host, prefs, entries, options, maxHeightPx, null);
    }

    /**
     * Renders the widget preview and, when {@code listener} is supplied and entries are present,
     * enables drag-to-reorder and long-press shortcut settings directly on the preview tiles.
     */
    static void render(Context context, FrameLayout host, Prefs prefs, List<AppEntry> entries,
            Bundle options, int maxHeightPx, PreviewTileInteraction.Listener listener) {
        int width = Ui.dp(context, AtlasAppWidgetProvider.widthDp(context, options));
        int height = Ui.dp(context, AtlasAppWidgetProvider.heightDp(context, options));
        PanelConfig config = prefs.panelConfig();
        View preview = AtlasAppWidgetProvider.panelViews(context, prefs, config,
                entries, options, AppWidgetManager.INVALID_APPWIDGET_ID).apply(context, host);
        int available = Math.max(1,
                host.getWidth() - host.getPaddingLeft() - host.getPaddingRight());
        float scale = Math.min(1f, Math.min(available / (float) width,
                maxHeightPx / (float) height));
        preview.setScaleX(scale);
        preview.setScaleY(scale);
        host.removeAllViews();
        host.addView(preview, new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
        View overlay = createOverlay(context, host, preview, config, entries, options, listener);
        host.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ViewGroup.LayoutParams params = host.getLayoutParams();
        params.height = Math.round(height * scale) + host.getPaddingTop()
                + host.getPaddingBottom();
        host.setLayoutParams(params);
    }

    private static View createOverlay(
            Context context,
            FrameLayout host,
            View preview,
            PanelConfig config,
            List<AppEntry> entries,
            Bundle options,
            PreviewTileInteraction.Listener listener
    ) {
        if (listener == null || entries.isEmpty()) {
            View blocker = new View(host.getContext());
            blocker.setClickable(true);
            return blocker;
        }
        View gridView = preview.findViewById(R.id.widget_grid);
        if (!(gridView instanceof ViewGroup gridGroup)) {
            View blocker = new View(host.getContext());
            blocker.setClickable(true);
            return blocker;
        }
        disableClippingUpTo(gridGroup, preview);
        WidgetGrid grid = AtlasAppWidgetProvider.grid(context, config, options);
        List<PreviewTileInteraction.Slot> slots = new ArrayList<>();
        for (int rowIndex = 0; rowIndex < gridGroup.getChildCount(); rowIndex++) {
            View rowView = gridGroup.getChildAt(rowIndex);
            if (!(rowView instanceof ViewGroup rowGroup)) {
                continue;
            }
            rowGroup.setClipChildren(false);
            rowGroup.setClipToPadding(false);
            for (int col = 0; col < rowGroup.getChildCount(); col++) {
                int index = rowIndex * grid.columns + col;
                AppEntry entry = index < entries.size() ? entries.get(index) : null;
                int insetLeft = col == 0 ? 0 : grid.layout.horizontalGap;
                int insetTop = rowIndex == 0 ? 0 : grid.layout.verticalGap;
                slots.add(new PreviewTileInteraction.Slot(
                        rowGroup.getChildAt(col), insetLeft, insetTop, entry));
            }
        }
        if (slots.isEmpty()) {
            View blocker = new View(host.getContext());
            blocker.setClickable(true);
            return blocker;
        }
        return new PreviewTileInteraction(host.getContext(), preview, slots, listener);
    }

    private static void disableClippingUpTo(ViewGroup start, View stop) {
        View current = start;
        while (current != null) {
            if (current instanceof ViewGroup group) {
                group.setClipChildren(false);
                group.setClipToPadding(false);
            }
            if (current == stop) {
                break;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View parentView ? parentView : null;
        }
    }
}
