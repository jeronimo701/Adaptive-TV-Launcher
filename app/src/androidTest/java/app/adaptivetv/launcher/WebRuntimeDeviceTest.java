package app.adaptivetv.launcher;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WebRuntimeDeviceTest {
    @Test public void manualSessionCanBeStartedStoppedAndRestarted() throws Exception {
        Context context=ApplicationProvider.getApplicationContext(); WebRuntime runtime=WebRuntime.get(context);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(runtime::stop);
        assertFalse(runtime.enabled()); assertEquals("",runtime.code());
        try {
            runtime.start(); assertTrue(runtime.enabled()); assertTrue(runtime.code().matches("[0-9]{4} [0-9]{4}"));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(runtime::stop);
            assertFalse(runtime.enabled()); assertEquals("",runtime.code());
            runtime.start(); assertTrue(runtime.enabled());
        } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync(runtime::stop); }
    }
}
