package com.mmwtl.atlasappwidget;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

/** Reads the fuel sensors and converts their values to tank liters and range. */
final class FuelLevelProvider {
    static final String BRIDGE_PACKAGE = "com.salat.gbinder";
    static final String ACTION_GET_FLOAT_SENSOR =
            "com.salat.gbinder.GET_FLOAT_SENSOR";
    static final String ACTION_SENSOR_FLOAT_RESULT =
            "com.salat.gbinder.SENSOR_FLOAT_RESULT";
    static final String ACTION_SENSOR_FLOAT_CHANGED =
            "com.salat.gbinder.SENSOR_FLOAT_CHANGED";
    static final String EXTRA_ID = "id";
    static final String EXTRA_VALUE = "value";
    static final int SENSOR_TYPE_FUEL_PERCENTAGE = 4_211_968;
    static final int SENSOR_TYPE_ENDURANCE_MILEAGE_FUEL = 1_054_720;
    static final float API_MIN_VALUE = 0f;
    static final float API_MAX_VALUE = 100f;
    static final float DEFAULT_MULTIPLIER = 0.5f;
    static final float DEFAULT_OFFSET = 4f;
    static final int DEFAULT_TANK_CAPACITY_LITERS = calculateTankCapacityLiters(
            DEFAULT_MULTIPLIER, DEFAULT_OFFSET);
    static final long SENSOR_REFRESH_INTERVAL_MS = 60_000L;
    static final long READING_STALE_AFTER_MS = 120_000L;

    private final Context context;
    private final Prefs prefs;
    private final Runnable onReadingChanged;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile float currentSensorValue = Float.NaN;
    private volatile long currentReceivedAtMillis;
    private volatile long currentReceivedAtElapsedRealtime;
    private volatile float currentRangeSensorValue = Float.NaN;
    private volatile long currentRangeReceivedAtElapsedRealtime;
    private int lastLoggedLiters = SystemStatusSnapshot.UNAVAILABLE;
    private boolean registered;
    private boolean useGib;
    private HandlerThread directThread;

    private static final long DIRECT_RETRY_MS = 3_000L;

    private final Runnable sensorRefresh = new Runnable() {
        @Override
        public void run() {
            if (!registered) {
                return;
            }
            requestFuelData();
            handler.postDelayed(this, SENSOR_REFRESH_INTERVAL_MS);
        }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context receiverContext, Intent intent) {
            if (!registered || intent == null) {
                return;
            }
            String action = intent.getAction();
            if (!ACTION_SENSOR_FLOAT_RESULT.equals(action)
                    && !ACTION_SENSOR_FLOAT_CHANGED.equals(action)) {
                return;
            }
            Object rawId = extraValue(intent, EXTRA_ID);
            Object rawValue = extraValue(intent, EXTRA_VALUE);
            Float fuelValue = parseSensorValue(rawId, rawValue);
            Float rangeValue = parseRangeSensorValue(rawId, rawValue);
            updateReading(fuelValue == null ? Float.NaN : fuelValue,
                    rangeValue == null ? Float.NaN : rangeValue);
        }
    };

    FuelLevelProvider(Context context, Prefs prefs) {
        this(context, prefs, null);
    }

    FuelLevelProvider(Context context, Prefs prefs, Runnable onReadingChanged) {
        this.context = context.getApplicationContext();
        this.prefs = prefs;
        this.onReadingChanged = onReadingChanged;
    }

    void start() {
        boolean requestedGib = prefs.useGibForFuel();
        if ((registered || directThread != null) && useGib == requestedGib) {
            return;
        }
        stop();
        useGib = requestedGib;
        EcarxFuel direct = useGib ? null : EcarxFuel.connect(context);
        if (direct == null) {
            startBridge();
            return;
        }
        HandlerThread thread = new HandlerThread("atlasappwidget-fuel");
        directThread = thread;
        thread.start();
        Handler worker = new Handler(thread.getLooper());
        worker.post(new Runnable() {
            @Override
            public void run() {
                float fuel = direct.read(SENSOR_TYPE_FUEL_PERCENTAGE);
                float range = direct.read(SENSOR_TYPE_ENDURANCE_MILEAGE_FUEL);
                handler.post(() -> {
                    if (directThread == thread) {
                        updateReading(fuel, range);
                    }
                });
                worker.postDelayed(this, Float.isFinite(fuel)
                        ? SENSOR_REFRESH_INTERVAL_MS : DIRECT_RETRY_MS);
            }
        });
        AppLog.info("Fuel polling started through ECarX");
    }

    private void updateReading(float fuel, float range) {
        long now = SystemClock.elapsedRealtime();
        if (Float.isFinite(range)) {
            currentRangeReceivedAtElapsedRealtime = now;
            currentRangeSensorValue = range;
        }
        if (Float.isFinite(fuel)) {
            currentReceivedAtMillis = System.currentTimeMillis();
            currentReceivedAtElapsedRealtime = now;
            currentSensorValue = fuel;
            Reading reading = reading();
            if (reading != null && reading.liters != lastLoggedLiters) {
                lastLoggedLiters = reading.liters;
                AppLog.info("Fuel level received: " + reading.liters + " L");
            }
        }
        if ((Float.isFinite(fuel) || Float.isFinite(range)) && onReadingChanged != null) {
            onReadingChanged.run();
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @SuppressWarnings("deprecation")
    private void startBridge() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_SENSOR_FLOAT_RESULT);
        filter.addAction(ACTION_SENSOR_FLOAT_CHANGED);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, filter);
            }
            registered = true;
            AppLog.info("Fuel sensor listener registered");
        } catch (RuntimeException error) {
            AppLog.warn("Cannot register GInputBridge fuel listener", error);
            return;
        }
        requestFuelData();
        handler.removeCallbacks(sensorRefresh);
        handler.postDelayed(sensorRefresh, SENSOR_REFRESH_INTERVAL_MS);
        AppLog.info("Fuel polling started through GInputBridge");
    }

    void stop() {
        if (directThread != null) {
            directThread.quitSafely();
            directThread = null;
        }
        boolean wasRegistered = registered;
        registered = false;
        handler.removeCallbacks(sensorRefresh);
        clearReading();
        if (!wasRegistered) {
            return;
        }
        try {
            context.unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // Android may already have detached the receiver during process teardown.
        }
    }

    Reading reading() {
        return readingAt(SystemClock.elapsedRealtime());
    }

    private Reading readingAt(long nowElapsedRealtime) {
        float sensorValue = currentSensorValue;
        long receivedAtElapsedRealtime = currentReceivedAtElapsedRealtime;
        if (!Float.isFinite(sensorValue)
                || !isReadingFresh(receivedAtElapsedRealtime, nowElapsedRealtime)) {
            return Reading.unavailable();
        }
        return fromSensorValue(
                sensorValue,
                prefs.fuelMultiplier(),
                prefs.fuelOffset(),
                currentReceivedAtMillis,
                isReadingFresh(currentRangeReceivedAtElapsedRealtime, nowElapsedRealtime)
                        ? rangeKmFromSensorValue(currentRangeSensorValue)
                        : SystemStatusSnapshot.UNAVAILABLE
        );
    }

    private void clearReading() {
        currentSensorValue = Float.NaN;
        currentReceivedAtMillis = 0L;
        currentReceivedAtElapsedRealtime = 0L;
        currentRangeSensorValue = Float.NaN;
        currentRangeReceivedAtElapsedRealtime = 0L;
        lastLoggedLiters = SystemStatusSnapshot.UNAVAILABLE;
    }

    private void requestFuelData() {
        sendSensorCommand(SENSOR_TYPE_FUEL_PERCENTAGE);
        sendSensorCommand(SENSOR_TYPE_ENDURANCE_MILEAGE_FUEL);
    }

    private void sendSensorCommand(int sensorType) {
        Intent request = new Intent(ACTION_GET_FLOAT_SENSOR)
                .setPackage(BRIDGE_PACKAGE)
                .putExtra(EXTRA_ID, Integer.toString(sensorType));
        try {
            context.sendBroadcast(request);
        } catch (RuntimeException error) {
            AppLog.warn("Cannot request GInputBridge fuel sensor", error);
        }
    }

    @SuppressWarnings("deprecation")
    private static Object extraValue(Intent intent, String name) {
        try {
            Bundle extras = intent.getExtras();
            // GInputBridge documents strings, but older builds may use primitive extras.
            return extras == null ? null : extras.get(name);
        } catch (RuntimeException error) {
            return null;
        }
    }

    static boolean isReadingFresh(long receivedAtElapsedRealtime, long nowElapsedRealtime) {
        return receivedAtElapsedRealtime > 0L
                && nowElapsedRealtime >= receivedAtElapsedRealtime
                && nowElapsedRealtime - receivedAtElapsedRealtime <= READING_STALE_AFTER_MS;
    }

    static Float parseSensorValue(Object rawId, Object rawValue) {
        return parseSensorValue(rawId, rawValue, SENSOR_TYPE_FUEL_PERCENTAGE);
    }

    static Float parseRangeSensorValue(Object rawId, Object rawValue) {
        return parseSensorValue(rawId, rawValue, SENSOR_TYPE_ENDURANCE_MILEAGE_FUEL);
    }

    private static Float parseSensorValue(Object rawId, Object rawValue, int expectedSensorType) {
        if (rawId == null || rawValue == null) {
            return null;
        }
        try {
            if (Integer.parseInt(rawId.toString().trim()) != expectedSensorType) {
                return null;
            }
            float value = Float.parseFloat(rawValue.toString().trim());
            return Float.isFinite(value) ? value : null;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    static Reading fromSensorValue(float sensorValue) {
        return fromSensorValue(sensorValue, DEFAULT_MULTIPLIER, DEFAULT_OFFSET, 0L,
                SystemStatusSnapshot.UNAVAILABLE);
    }

    static Reading fromSensorValue(float sensorValue, float multiplier, float offset) {
        return fromSensorValue(sensorValue, multiplier, offset, 0L,
                SystemStatusSnapshot.UNAVAILABLE);
    }

    static int calculateTankCapacityLiters(float multiplier, float offset) {
        float atMinimumApi = API_MIN_VALUE * multiplier + offset;
        float atMaximumApi = API_MAX_VALUE * multiplier + offset;
        if (!Float.isFinite(atMinimumApi) || !Float.isFinite(atMaximumApi)) {
            return -1;
        }
        return Math.max(0, Math.round(Math.max(atMinimumApi, atMaximumApi)));
    }

    static int rangeKmFromSensorValue(float sensorValue) {
        if (!Float.isFinite(sensorValue) || sensorValue <= 1f) {
            return SystemStatusSnapshot.UNAVAILABLE;
        }
        return (int) sensorValue;
    }

    private static Reading fromSensorValue(
            float sensorValue,
            float multiplier,
            float offset,
            long receivedAtMillis,
            int rangeKm
    ) {
        if (!Float.isFinite(sensorValue)
                || !Float.isFinite(multiplier)
                || !Float.isFinite(offset)) {
            return null;
        }
        float calculatedLiters = sensorValue * multiplier + offset;
        if (!Float.isFinite(calculatedLiters)) {
            return null;
        }
        int tankCapacityLiters = calculateTankCapacityLiters(multiplier, offset);
        if (tankCapacityLiters < 0) {
            return null;
        }
        float boundedLiters = Math.max(0f,
                Math.min(tankCapacityLiters, calculatedLiters));
        int liters = Math.round(boundedLiters);
        int percent = tankCapacityLiters == 0
                ? 0
                : Math.round(liters * 100f / tankCapacityLiters);
        return new Reading(
                sensorValue,
                multiplier,
                offset,
                calculatedLiters,
                tankCapacityLiters,
                Math.max(0, Math.min(tankCapacityLiters, liters)),
                Math.max(0, Math.min(100, percent)),
                rangeKm,
                receivedAtMillis
        );
    }

    static final class Reading {
        final float sensorValue;
        final float multiplier;
        final float offset;
        final float calculatedLiters;
        final int tankCapacityLiters;
        final int liters;
        final int freeLiters;
        final int percent;
        final int rangeKm;
        final long receivedAtMillis;

        Reading(
                float sensorValue,
                float multiplier,
                float offset,
                float calculatedLiters,
                int tankCapacityLiters,
                int liters,
                int percent,
                int rangeKm,
                long receivedAtMillis
        ) {
            this.sensorValue = sensorValue;
            this.multiplier = multiplier;
            this.offset = offset;
            this.calculatedLiters = calculatedLiters;
            this.tankCapacityLiters = tankCapacityLiters;
            this.liters = liters;
            this.freeLiters = liters == SystemStatusSnapshot.UNAVAILABLE
                    ? SystemStatusSnapshot.UNAVAILABLE
                    : Math.max(0, tankCapacityLiters - liters);
            this.percent = percent;
            this.rangeKm = rangeKm;
            this.receivedAtMillis = receivedAtMillis;
        }

        boolean isAvailable() {
            return liters != SystemStatusSnapshot.UNAVAILABLE;
        }

        String filledDisplayValue() {
            if (!isAvailable()) {
                return "—";
            }
            return sensorValue == API_MIN_VALUE
                    ? "<" + liters
                    : Integer.toString(liters);
        }

        String freeDisplayValue() {
            if (!isAvailable()) {
                return "—";
            }
            return sensorValue == API_MIN_VALUE
                    ? ">" + freeLiters
                    : Integer.toString(freeLiters);
        }

        static Reading unavailable() {
            return new Reading(
                    Float.NaN,
                    Float.NaN,
                    Float.NaN,
                    Float.NaN,
                    -1,
                    SystemStatusSnapshot.UNAVAILABLE,
                    SystemStatusSnapshot.UNAVAILABLE,
                    SystemStatusSnapshot.UNAVAILABLE,
                    0L
            );
        }
    }

}
