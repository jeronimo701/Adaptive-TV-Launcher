package app.adaptivetv.launcher;

import android.content.Intent;
import android.view.WindowManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HdmiScreenDeviceTest {
    @Test public void keepScreenOnOnlyWhileHdmiHasVideoAndClearOnExit() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var context = instrumentation.getTargetContext();
        TvSourceActivity activity = (TvSourceActivity) instrumentation.startActivitySync(
                new Intent(context, TvSourceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(TvSourceActivity.INPUT, "qa-no-hardware-input"));
        Field viewing = field("viewing");
        Field hdmi = field("hdmiInput");
        Method update = method("updateKeepScreenOn", boolean.class);
        Method stop = method("stopViewing");
        try {
            instrumentation.runOnMainSync(() -> {
                try {
                    assertFalse(keepsScreenOn(activity));
                    // Simulate signal state: the emulator has no physical HDMI input.
                    viewing.setBoolean(activity, true);
                    update.invoke(activity, true);
                    assertFalse(keepsScreenOn(activity));
                    hdmi.setBoolean(activity, true);
                    update.invoke(activity, false);
                    assertFalse(keepsScreenOn(activity));
                    update.invoke(activity, true);
                    assertTrue(keepsScreenOn(activity));
                    update.invoke(activity, false);
                    assertFalse(keepsScreenOn(activity));
                    update.invoke(activity, true);
                    assertTrue(keepsScreenOn(activity));
                    stop.invoke(activity);
                    assertFalse(keepsScreenOn(activity));
                    update.invoke(activity, true);
                    assertFalse(keepsScreenOn(activity));
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
    }

    private static boolean keepsScreenOn(TvSourceActivity activity) {
        return (activity.getWindow().getAttributes().flags
                & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field result = TvSourceActivity.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Method method(String name, Class<?>... types) throws ReflectiveOperationException {
        Method result = TvSourceActivity.class.getDeclaredMethod(name, types);
        result.setAccessible(true);
        return result;
    }
}