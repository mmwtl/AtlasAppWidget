package com.mmwtl.atlasappwidget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive overlay for panel and widget previews: dragging a shortcut reorders tiles in place
 * with smooth sliding animations, and holding a tile still opens its per-shortcut settings.
 */
@SuppressLint("ViewConstructor")
final class PreviewTileInteraction extends FrameLayout {
    interface Listener {
        void onReorder(AppEntry moved, AppEntry target);

        void onLongPress(AppEntry entry);
    }

    static final class Slot {
        final View cellView;
        final int insetLeftPx;
        final int insetTopPx;
        final AppEntry entry;

        Slot(View cellView, int insetLeftPx, int insetTopPx, AppEntry entry) {
            this.cellView = cellView;
            this.insetLeftPx = insetLeftPx;
            this.insetTopPx = insetTopPx;
            this.entry = entry;
        }
    }

    private static final long MIN_LONG_PRESS_MS = 350L;
    private static final long MAX_LONG_PRESS_MS = 550L;
    private static final long SHIFT_ANIMATION_MS = 150L;
    private static final long PRESS_ANIMATION_MS = 90L;
    private static final float PRESSED_SCALE = 0.94f;
    private static final float GHOST_SCALE = 1.10f;
    private static final float GHOST_ALPHA = 0.94f;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final View previewRoot;
    private final List<Slot> slots;
    private final int occupiedCount;
    private final Listener listener;
    private final int touchSlopSquared;
    private final int hitPaddingPx;
    private final long longPressTimeoutMs;
    private final Runnable longPressTrigger = this::triggerLongPress;

    private RectF[] slotRects;
    private float[] previewCentersX;
    private float[] previewCentersY;
    private RectF gridBounds;

    private int pressedIndex = -1;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean longPressTriggered;
    private int dragStartIndex = -1;
    private int currentTargetIndex = -1;
    private int[] viewAtSlot;
    private View dropPlaceholder;
    private View dragGhost;
    private Bitmap ghostBitmap;
    private float ghostStartLeft;
    private float ghostStartTop;
    private float ghostWidth;
    private float ghostHeight;

    PreviewTileInteraction(
            Context context,
            View previewRoot,
            List<Slot> slots,
            Listener listener
    ) {
        super(context);
        this.previewRoot = previewRoot;
        this.slots = new ArrayList<>(slots);
        this.listener = listener;
        int count = 0;
        for (Slot slot : this.slots) {
            if (slot.entry != null) {
                count++;
            } else {
                break;
            }
        }
        occupiedCount = count;
        int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        touchSlopSquared = slop * slop;
        hitPaddingPx = Ui.dp(context, 6);
        longPressTimeoutMs = Math.max(MIN_LONG_PRESS_MS,
                Math.min(MAX_LONG_PRESS_MS, ViewConfiguration.getLongPressTimeout()));
        setClickable(true);
        setClipChildren(false);
        setClipToPadding(false);
    }

    int occupiedCount() {
        return occupiedCount;
    }

    long longPressTimeoutMs() {
        return longPressTimeoutMs;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelInteraction(false);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (occupiedCount == 0 || listener == null) {
            return true;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                handleDown(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                handleMove(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_UP:
                handleEnd(true);
                return true;
            case MotionEvent.ACTION_CANCEL:
                handleEnd(false);
                return true;
            default:
                return true;
        }
    }

    private void handleDown(float x, float y) {
        cancelInteraction(false);
        computeGeometry();
        int hit = hitTestOccupied(x, y);
        if (hit < 0) {
            return;
        }
        pressedIndex = hit;
        downX = x;
        downY = y;
        longPressTriggered = false;
        requestParentDisallowIntercept(true);
        animateCellScale(slots.get(pressedIndex).cellView, PRESSED_SCALE);
        mainHandler.postDelayed(longPressTrigger, longPressTimeoutMs);
    }

    private void handleMove(float x, float y) {
        if (pressedIndex < 0 || longPressTriggered) {
            return;
        }
        if (!dragging) {
            float dx = x - downX;
            float dy = y - downY;
            if (dx * dx + dy * dy <= touchSlopSquared) {
                return;
            }
            mainHandler.removeCallbacks(longPressTrigger);
            if (occupiedCount <= 1) {
                animateCellScale(slots.get(pressedIndex).cellView, 1f);
                pressedIndex = -1;
                requestParentDisallowIntercept(false);
                return;
            }
            startDrag(x, y);
        }
        updateDrag(x, y);
    }

    private void handleEnd(boolean commitIfMoved) {
        mainHandler.removeCallbacks(longPressTrigger);
        requestParentDisallowIntercept(false);
        if (dragging) {
            boolean moved = commitIfMoved && currentTargetIndex >= 0
                    && currentTargetIndex != dragStartIndex;
            AppEntry movedEntry = moved ? slots.get(dragStartIndex).entry : null;
            AppEntry targetEntry = moved ? slots.get(currentTargetIndex).entry : null;
            finishDragVisuals(moved);
            dragging = false;
            pressedIndex = -1;
            dragStartIndex = -1;
            currentTargetIndex = -1;
            viewAtSlot = null;
            if (moved && movedEntry != null && targetEntry != null) {
                listener.onReorder(movedEntry, targetEntry);
            }
        } else if (pressedIndex >= 0) {
            animateCellScale(slots.get(pressedIndex).cellView, 1f);
            pressedIndex = -1;
            if (commitIfMoved && !longPressTriggered) {
                performClick();
            }
        }
        longPressTriggered = false;
    }

    private void triggerLongPress() {
        if (pressedIndex < 0 || dragging) {
            return;
        }
        longPressTriggered = true;
        Slot slot = slots.get(pressedIndex);
        animateCellScale(slot.cellView, 1f);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        requestParentDisallowIntercept(false);
        AppEntry entry = slot.entry;
        pressedIndex = -1;
        if (entry != null) {
            listener.onLongPress(entry);
        }
    }

    private void startDrag(float x, float y) {
        dragging = true;
        dragStartIndex = pressedIndex;
        currentTargetIndex = pressedIndex;
        viewAtSlot = new int[occupiedCount];
        for (int i = 0; i < occupiedCount; i++) {
            viewAtSlot[i] = i;
        }
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);

        Slot draggedSlot = slots.get(dragStartIndex);
        View cellView = draggedSlot.cellView;
        cellView.animate().cancel();
        cellView.setScaleX(1f);
        cellView.setScaleY(1f);

        RectF startRect = slotRects[dragStartIndex];
        ghostStartLeft = startRect.left;
        ghostStartTop = startRect.top;
        ghostWidth = Math.max(1f, startRect.width());
        ghostHeight = Math.max(1f, startRect.height());

        dropPlaceholder = buildDropPlaceholder(ghostWidth, ghostHeight);
        addView(dropPlaceholder, new LayoutParams(
                Math.round(ghostWidth), Math.round(ghostHeight)));
        dropPlaceholder.setX(ghostStartLeft);
        dropPlaceholder.setY(ghostStartTop);

        dragGhost = buildDragGhost(draggedSlot, Math.round(ghostWidth), Math.round(ghostHeight));
        addView(dragGhost, new LayoutParams(
                Math.round(ghostWidth), Math.round(ghostHeight)));
        dragGhost.setPivotX(ghostWidth / 2f);
        dragGhost.setPivotY(ghostHeight / 2f);
        dragGhost.setX(ghostStartLeft + (x - downX));
        dragGhost.setY(ghostStartTop + (y - downY));
        dragGhost.setElevation(Ui.dp(getContext(), 8));
        dragGhost.animate()
                .scaleX(GHOST_SCALE)
                .scaleY(GHOST_SCALE)
                .alpha(GHOST_ALPHA)
                .setDuration(PRESS_ANIMATION_MS)
                .start();

        cellView.setAlpha(0f);
    }

    private void updateDrag(float x, float y) {
        if (dragGhost == null) {
            return;
        }
        float ghostX = ghostStartLeft + (x - downX);
        float ghostY = ghostStartTop + (y - downY);
        dragGhost.setX(ghostX);
        dragGhost.setY(ghostY);

        int candidate = findTargetSlot(ghostX + ghostWidth / 2f, ghostY + ghostHeight / 2f);
        if (candidate < 0 || candidate == currentTargetIndex) {
            return;
        }
        reorderArray(viewAtSlot, currentTargetIndex, candidate);
        currentTargetIndex = candidate;
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);

        if (dropPlaceholder != null) {
            RectF targetRect = slotRects[currentTargetIndex];
            dropPlaceholder.animate()
                    .x(targetRect.left)
                    .y(targetRect.top)
                    .setDuration(SHIFT_ANIMATION_MS)
                    .start();
        }
        for (int slotIndex = 0; slotIndex < occupiedCount; slotIndex++) {
            int origIndex = viewAtSlot[slotIndex];
            if (origIndex == dragStartIndex) {
                continue;
            }
            float tx = previewCentersX[slotIndex] - previewCentersX[origIndex];
            float ty = previewCentersY[slotIndex] - previewCentersY[origIndex];
            slots.get(origIndex).cellView.animate()
                    .translationX(tx)
                    .translationY(ty)
                    .setDuration(SHIFT_ANIMATION_MS)
                    .start();
        }
    }

    private void finishDragVisuals(boolean keepCommittedPositions) {
        removeFloatingViews();
        if (keepCommittedPositions && dragStartIndex >= 0 && currentTargetIndex >= 0
                && previewCentersX != null) {
            // Keep the dragged tile parked at its destination until the preview rebuilds,
            // avoiding any single-frame jump back to its old slot.
            View draggedView = slots.get(dragStartIndex).cellView;
            draggedView.animate().cancel();
            draggedView.setTranslationX(
                    previewCentersX[currentTargetIndex] - previewCentersX[dragStartIndex]);
            draggedView.setTranslationY(
                    previewCentersY[currentTargetIndex] - previewCentersY[dragStartIndex]);
            draggedView.setAlpha(1f);
            return;
        }
        for (int i = 0; i < occupiedCount; i++) {
            View cell = slots.get(i).cellView;
            cell.animate().cancel();
            cell.setAlpha(1f);
            cell.setScaleX(1f);
            cell.setScaleY(1f);
            cell.setTranslationX(0f);
            cell.setTranslationY(0f);
        }
    }

    private void cancelInteraction(boolean keepCommittedPositions) {
        mainHandler.removeCallbacks(longPressTrigger);
        requestParentDisallowIntercept(false);
        if (dragging) {
            finishDragVisuals(keepCommittedPositions);
        } else if (pressedIndex >= 0 && pressedIndex < slots.size()) {
            View cell = slots.get(pressedIndex).cellView;
            cell.animate().cancel();
            cell.setScaleX(1f);
            cell.setScaleY(1f);
        }
        dragging = false;
        longPressTriggered = false;
        pressedIndex = -1;
        dragStartIndex = -1;
        currentTargetIndex = -1;
        viewAtSlot = null;
    }

    private void removeFloatingViews() {
        if (dropPlaceholder != null) {
            dropPlaceholder.animate().cancel();
            removeView(dropPlaceholder);
            dropPlaceholder = null;
        }
        if (dragGhost != null) {
            dragGhost.animate().cancel();
            removeView(dragGhost);
            dragGhost = null;
        }
        if (ghostBitmap != null) {
            ghostBitmap.recycle();
            ghostBitmap = null;
        }
    }

    private View buildDropPlaceholder(float width, float height) {
        View placeholder = new View(getContext());
        int fill = Color.argb(46, Color.red(Ui.ACCENT), Color.green(Ui.ACCENT),
                Color.blue(Ui.ACCENT));
        int stroke = Color.argb(190, Color.red(Ui.ACCENT), Color.green(Ui.ACCENT),
                Color.blue(Ui.ACCENT));
        GradientDrawable drawable = Ui.rounded(fill, Math.min(width, height) * 0.18f);
        drawable.setStroke(Math.max(1, Ui.dp(getContext(), 2)), stroke);
        placeholder.setBackground(drawable);
        return placeholder;
    }

    private View buildDragGhost(Slot slot, int targetWidth, int targetHeight) {
        int visWidth = slot.cellView.getWidth() - slot.insetLeftPx;
        int visHeight = slot.cellView.getHeight() - slot.insetTopPx;
        if (visWidth > 0 && visHeight > 0) {
            try {
                Bitmap snapshot = Bitmap.createBitmap(visWidth, visHeight,
                        Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(snapshot);
                canvas.translate(-slot.insetLeftPx, -slot.insetTopPx);
                slot.cellView.draw(canvas);
                ghostBitmap = snapshot;
                ImageView image = new ImageView(getContext());
                image.setImageBitmap(snapshot);
                image.setScaleType(ImageView.ScaleType.FIT_XY);
                return image;
            } catch (RuntimeException ignored) {
                // Fall back to a tinted tile placeholder when software snapshotting is unavailable.
            }
        }
        View fallback = new View(getContext());
        fallback.setBackground(Ui.rounded(Ui.ACCENT,
                Math.min(targetWidth, targetHeight) * 0.18f));
        return fallback;
    }

    private void computeGeometry() {
        int count = slots.size();
        slotRects = new RectF[count];
        previewCentersX = new float[count];
        previewCentersY = new float[count];
        gridBounds = new RectF();

        float pivotX = previewRoot.getPivotX();
        float pivotY = previewRoot.getPivotY();
        float scaleX = previewRoot.getScaleX();
        float scaleY = previewRoot.getScaleY();
        float previewLeft = previewRoot.getLeft();
        float previewTop = previewRoot.getTop();
        float overlayLeft = getLeft();
        float overlayTop = getTop();

        for (int i = 0; i < count; i++) {
            Slot slot = slots.get(i);
            float localX = 0f;
            float localY = 0f;
            View current = slot.cellView;
            while (current != null && current != previewRoot) {
                localX += current.getLeft();
                localY += current.getTop();
                ViewParent parent = current.getParent();
                current = parent instanceof View parentView ? parentView : null;
            }
            float visLeft = localX + slot.insetLeftPx;
            float visTop = localY + slot.insetTopPx;
            float visRight = localX + slot.cellView.getWidth();
            float visBottom = localY + slot.cellView.getHeight();
            previewCentersX[i] = (visLeft + visRight) / 2f;
            previewCentersY[i] = (visTop + visBottom) / 2f;

            float left = previewLeft + pivotX + (visLeft - pivotX) * scaleX - overlayLeft;
            float top = previewTop + pivotY + (visTop - pivotY) * scaleY - overlayTop;
            float right = previewLeft + pivotX + (visRight - pivotX) * scaleX - overlayLeft;
            float bottom = previewTop + pivotY + (visBottom - pivotY) * scaleY - overlayTop;
            RectF rect = new RectF(left, top, right, bottom);
            slotRects[i] = rect;
            if (i == 0) {
                gridBounds.set(rect);
            } else {
                gridBounds.union(rect);
            }
        }
    }

    private int hitTestOccupied(float x, float y) {
        int best = -1;
        float bestDistSq = Float.MAX_VALUE;
        for (int i = 0; i < occupiedCount; i++) {
            RectF rect = slotRects[i];
            if (x < rect.left - hitPaddingPx || x > rect.right + hitPaddingPx
                    || y < rect.top - hitPaddingPx || y > rect.bottom + hitPaddingPx) {
                continue;
            }
            float dx = x - rect.centerX();
            float dy = y - rect.centerY();
            float distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = i;
            }
        }
        return best;
    }

    private int findTargetSlot(float cx, float cy) {
        if (slotRects == null || slotRects.length == 0 || gridBounds == null) {
            return -1;
        }
        float margin = Math.max(ghostWidth, ghostHeight) * 0.75f;
        if (cx < gridBounds.left - margin || cx > gridBounds.right + margin
                || cy < gridBounds.top - margin || cy > gridBounds.bottom + margin) {
            return -1;
        }
        int best = -1;
        float bestDistSq = Float.MAX_VALUE;
        for (int i = 0; i < slotRects.length; i++) {
            RectF rect = slotRects[i];
            float dx = cx - rect.centerX();
            float dy = cy - rect.centerY();
            float distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = i;
            }
        }
        if (best < 0) {
            return -1;
        }
        return Math.min(best, occupiedCount - 1);
    }

    static void reorderArray(int[] order, int from, int to) {
        if (order == null || from == to || from < 0 || to < 0
                || from >= order.length || to >= order.length) {
            return;
        }
        int moved = order[from];
        if (to > from) {
            for (int i = from; i < to; i++) {
                order[i] = order[i + 1];
            }
        } else {
            for (int i = from; i > to; i--) {
                order[i] = order[i - 1];
            }
        }
        order[to] = moved;
    }

    private void animateCellScale(View view, float scale) {
        view.animate()
                .scaleX(scale)
                .scaleY(scale)
                .setDuration(PRESS_ANIMATION_MS)
                .start();
    }

    private void requestParentDisallowIntercept(boolean disallow) {
        ViewParent parent = getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(disallow);
        }
    }
}
