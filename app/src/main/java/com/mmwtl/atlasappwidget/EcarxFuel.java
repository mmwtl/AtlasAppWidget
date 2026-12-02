package com.mmwtl.atlasappwidget;

import android.content.Context;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Reads the same fuel sensors as the bridge through the head unit's ECarX API. */
final class EcarxFuel {
    private static final String API = "com.ecarx.xui.adaptapi.car.";

    private final Context context;
    private final Method create;
    private final Method getSensorManager;
    private final Method getSensorLatestValue;
    private Object sensors;

    private EcarxFuel(Context context) throws ReflectiveOperationException {
        this.context = context;
        create = Class.forName(API + "Car").getMethod("create", Context.class);
        getSensorManager = Class.forName(API + "ICar").getMethod("getSensorManager");
        getSensorLatestValue = Class.forName(API + "sensor.ISensor")
                .getMethod("getSensorLatestValue", int.class);
    }

    static EcarxFuel connect(Context context) {
        try {
            return new EcarxFuel(context);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            AppLog.warnRateLimited("fuel-ecarx-api", "ECarX fuel API unavailable", error);
            return null;
        }
    }

    /** Called on the polling thread, where the car service can safely be contacted. */
    float read(int sensorId) {
        try {
            if (sensors == null) {
                Object car = create.invoke(null, context);
                sensors = car == null ? null : getSensorManager.invoke(car);
            }
            if (sensors != null) {
                Object value = getSensorLatestValue.invoke(sensors, sensorId);
                if (value instanceof Float) {
                    return (Float) value;
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            Throwable cause = error instanceof InvocationTargetException ? error.getCause() : error;
            if (!(cause instanceof UnsupportedOperationException)) {
                sensors = null;
                AppLog.warnRateLimited("fuel-ecarx-read", "Cannot read ECarX fuel sensor", error);
            }
        }
        return Float.NaN;
    }
}
