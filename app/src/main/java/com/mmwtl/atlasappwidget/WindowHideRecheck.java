package com.mmwtl.atlasappwidget;

/** One fresh accessibility read before an unidentified application can hide a visible overlay. */
final class WindowHideRecheck {
    static final long DELAY_MS = 200L;
    private long deadline;

    boolean awaitFreshRead(long readStartedAt, long now, Runnable requestRecheck) {
        if (deadline == 0L) {
            deadline = now + DELAY_MS;
            requestRecheck.run();
        }
        // A poll can revisit the same snapshot. Only a fresh read can confirm the hide.
        // If the accessibility service fails to publish it, bound the wait as well.
        return readStartedAt < deadline && now < deadline + 2_000L;
    }

    void reset() {
        deadline = 0L;
    }
}
