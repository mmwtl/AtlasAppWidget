package com.mmwtl.atlasappwidget;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.os.UserManager;
import android.view.accessibility.AccessibilityWindowInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public final class ForegroundWindowRecheckTest {
    private int requests;

    @Test
    public void voiceRetainsHomeButPersistentUnknownAndIdentifiedAppsHide() {
        Context context = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(context.getSystemService(UserManager.class)).setUserUnlocked(true);
        ResolveInfo home = new ResolveInfo();
        home.activityInfo = new ActivityInfo();
        home.activityInfo.packageName = "launcher";
        home.activityInfo.name = "launcher.Home";
        home.activityInfo.applicationInfo = new ApplicationInfo();
        home.activityInfo.applicationInfo.packageName = "launcher";
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        Shadows.shadowOf(context.getPackageManager()).addResolveInfoForIntent(intent, home);

        ForegroundAppDetector detector = new ForegroundAppDetector(context);
        publish("launcher", "launcher.Home");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());
        publish("", "");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());
        SystemClock.sleep(200);
        assertEquals(true, detector.isHomeVisible()); // A poll reads the same old snapshot.
        assertEquals(1, requests);
        publish("org.jarvis", "org.jarvis.VoiceActivity");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());

        publish("org.jarvis", "android.widget.FrameLayout");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());
        publish("org.jarvis", "org.jarvis.MainActivity");
        assertEquals(Boolean.FALSE, detector.isHomeVisibleFromAccessibility());
        publish("", "");
        assertEquals(Boolean.FALSE, detector.isHomeVisibleFromAccessibility());
        assertEquals(2, requests);

        publish("launcher", "launcher.Home");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());
        publish("", "");
        assertEquals(Boolean.TRUE, detector.isHomeVisibleFromAccessibility());
        SystemClock.sleep(200);
        publish("", "");
        assertEquals(Boolean.FALSE, detector.isHomeVisibleFromAccessibility());
        assertEquals(3, requests);
    }

    private void publish(String pkg, String cls) {
        WindowObservation top = new WindowObservation(pkg, cls,
                AccessibilityWindowInfo.TYPE_APPLICATION, true, true, 5, 0, 0, 1440, 1920);
        AccessibilityWindowState.update(List.of(top), 1440, 1920, pkg, cls,
                SystemClock.elapsedRealtime(), () -> requests++);
    }
}
