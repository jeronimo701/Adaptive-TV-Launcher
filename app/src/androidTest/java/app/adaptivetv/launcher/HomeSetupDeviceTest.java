package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class HomeSetupDeviceTest {
    @Test public void openingSetupOnlyReadsStatusAndProvidesRemoteFocusableActions() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        HomeSetupActivity activity = (HomeSetupActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context, HomeSetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                try {
                    Field status = HomeSetupActivity.class.getDeclaredField("status"); status.setAccessible(true);
                    assertFalse(((TextView)status.get(activity)).getText().toString().isEmpty());
                    assertEquals(6, countButtons(activity.getWindow().getDecorView()));
                } catch (Exception error) { throw new AssertionError(error); }
            });
        } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync(activity::finish); }
    }
    private int countButtons(View view) {
        if (view instanceof Button) { if (view.isEnabled()) assertTrue(view.isFocusable()); return 1; }
        int count = 0;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup)view).getChildCount(); i++) count += countButtons(((ViewGroup)view).getChildAt(i));
        return count;
    }
}
