package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TvFallbackDeviceTest {
    private static Object get(TvSourceActivity activity, String name) {
        try {
            Field field = TvSourceActivity.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(activity);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }

    @Test public void noVideoPanelHasVisibleFocusAndHandlesRemoteButtons() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = ApplicationProvider.getApplicationContext();
        TvSourceActivity activity = (TvSourceActivity) instrumentation.startActivitySync(
                new Intent(context, TvSourceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(TvSourceActivity.INPUT, "qa-no-tif-input")
                        .putExtra(TvSourceActivity.LABEL, "HDMI 2"));
        try {
            for (int i = 0; i < 50 && !activity.hasWindowFocus(); i++) {
                Thread.sleep(100); instrumentation.waitForIdleSync();
            }
            // The phone AVD has no TV handler. Exercise the identical private two-button rendering
            // with an inert fixture; don't start any external app.
            Method render = TvSourceActivity.class.getDeclaredMethod("renderMessage", String.class, Intent.class,boolean.class);
            render.setAccessible(true);
            instrumentation.runOnMainSync(() -> {
                assertEquals(View.INVISIBLE, ((View) get(activity, "tv")).getVisibility());
                try { render.invoke(activity,"Проверьте, включено ли подключённое устройство.",new Intent(),true); }
                catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
                @SuppressWarnings("unchecked")
                List<Button> actions = (List<Button>) get(activity, "actions");
                assertEquals(2, actions.size());
                android.widget.LinearLayout card=(android.widget.LinearLayout)get(activity,"card");
                assertEquals("Нет сигнала",((android.widget.TextView)card.getChildAt(0)).getText().toString());
                assertEquals("HDMI 2",((android.widget.TextView)card.getChildAt(1)).getText().toString());
                Button back = actions.get(0), open = actions.get(1);
                assertEquals("Попробовать через приложение ТВ", open.getText().toString());
                assertEquals("Назад к источникам", back.getText().toString());
                assertSame(back.getParent(),open.getParent());
                assertEquals(android.widget.LinearLayout.HORIZONTAL,((android.widget.LinearLayout)back.getParent()).getOrientation());
                assertTrue(back.isSelected());
                assertTrue(back.hasFocus());
                assertEquals(Gravity.START, open.getGravity() & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK);
                assertTrue(open.getBackground() instanceof android.graphics.drawable.StateListDrawable);
                press(activity, KeyEvent.KEYCODE_DPAD_RIGHT);
                assertTrue(open.isSelected()); assertTrue(open.hasFocus()); assertFalse(back.isSelected());
                press(activity, KeyEvent.KEYCODE_DPAD_LEFT);
                assertTrue(back.isSelected()); assertTrue(back.hasFocus());
                press(activity, KeyEvent.KEYCODE_DPAD_CENTER);
                assertTrue(activity.isFinishing());
            });
        } finally { instrumentation.runOnMainSync(activity::finish); }
    }

    private static void press(TvSourceActivity activity, int key) {
        assertTrue(activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key)));
        assertTrue(activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key)));
    }
}