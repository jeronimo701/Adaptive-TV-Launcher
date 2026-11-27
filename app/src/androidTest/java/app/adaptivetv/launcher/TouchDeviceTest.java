package app.adaptivetv.launcher;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TouchDeviceTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private Object field(HomeActivity activity, String name) throws Exception {
        Field field = HomeActivity.class.getDeclaredField(name); field.setAccessible(true); return field.get(activity);
    }
    private void pointer(long down, long now, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, now, action, x, y, 0); event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        instrumentation.sendPointerSync(event); event.recycle();
    }
    private Rect bounds(View view) {
        Rect rect = new Rect(); instrumentation.runOnMainSync(() -> assertTrue(view.getGlobalVisibleRect(rect))); return rect;
    }
    private void tap(View view) {
        Rect rect = bounds(view); long down = SystemClock.uptimeMillis();
        pointer(down, down, MotionEvent.ACTION_DOWN, rect.centerX(), rect.centerY());
        pointer(down, down + 40, MotionEvent.ACTION_UP, rect.centerX(), rect.centerY()); instrumentation.waitForIdleSync();
    }
    private void swipe(View view, boolean left) {
        Rect rect = bounds(view); long down = SystemClock.uptimeMillis();
        float start = rect.left + rect.width() * (left ? .85f : .1f), end = rect.left + rect.width() * (left ? .1f : .85f);
        pointer(down, down, MotionEvent.ACTION_DOWN, start, rect.centerY());
        for (int i = 1; i <= 8; i++) pointer(down, down + 20L * i, MotionEvent.ACTION_MOVE, start + (end - start) * i / 8f, rect.centerY());
        pointer(down, down + 180, MotionEvent.ACTION_UP, end, rect.centerY()); instrumentation.waitForIdleSync();
    }
    @Test public void touchSelectionAndSwipesDoNotBreakRemoteOrLaunchTheWrongApp() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        HomeActivity home = (HomeActivity)instrumentation.startActivitySync(new Intent(context, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Instrumentation.ActivityMonitor monitor = null;
        try {
            for (int i = 0; i < 100 && (!(boolean)field(home, "ready") || !home.hasWindowFocus()); i++) { Thread.sleep(100); instrumentation.waitForIdleSync(); }
            assertTrue((boolean)field(home, "ready")); assertTrue(home.hasWindowFocus());
            instrumentation.runOnMainSync(() -> {
                try {
                    Field row = HomeActivity.class.getDeclaredField("selectedRow"); row.setAccessible(true); row.setInt(home, 1);
                    @SuppressWarnings("unchecked") List<List<AppEntry>> ranked = (List<List<AppEntry>>)field(home, "ranked");
                    ComponentName component = new ComponentName(context, HomeActivity.class);
                    ranked.get(1).clear();
                    ranked.get(1).add(new AppEntry("qa.touch.primary", "Основной", component));
                    ranked.get(1).add(new AppEntry("qa.touch.second", "Второй", component));
                    ranked.get(1).add(new AppEntry("qa.touch.third", "Третий", component));
                    Method render = HomeActivity.class.getDeclaredMethod("render"); render.setAccessible(true); render.invoke(home);
                } catch (Exception error) { throw new AssertionError(error); }
            });
            instrumentation.waitForIdleSync(); Thread.sleep(150);
            IntentFilter starts = new IntentFilter(Intent.ACTION_MAIN); starts.addCategory(Intent.CATEGORY_LAUNCHER);
            monitor = instrumentation.addMonitor(starts, new Instrumentation.ActivityResult(Activity.RESULT_OK, null), true);
            List<?> buttons = (List<?>)field(home, "choiceButtons"); List<?> rows = (List<?>)field(home, "rowViews");
            tap((View)buttons.get(1)); assertEquals(1, field(home, "selectedApp"));
            swipe((View)rows.get(1), true); assertEquals(2, field(home, "selectedApp")); assertEquals(0, monitor.getHits());
            swipe((View)rows.get(1), false); assertEquals(0, field(home, "selectedApp")); assertFalse((boolean)field(home, "alternativeMode"));
            // Remote navigation must keep working immediately after touching the screen.
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT); instrumentation.waitForIdleSync();
            assertEquals(1, field(home, "selectedApp"));
            // Tap the category label: it must launch the alternative named in its subtitle.
            View row = (View)rows.get(1); Rect rect = bounds(row); long down = SystemClock.uptimeMillis();
            pointer(down, down, MotionEvent.ACTION_DOWN, rect.left + 24, rect.centerY());
            pointer(down, down + 40, MotionEvent.ACTION_UP, rect.left + 24, rect.centerY()); instrumentation.waitForIdleSync();
            assertEquals(1, monitor.getHits());
            instrumentation.runOnMainSync(() -> {
                try {
                    AppEntry selected = new AppEntry("qa.touch.second", "Второй", null);
                    ((LauncherStore)field(home, "store")).statistics(selected, System.currentTimeMillis()); assertEquals(1, selected.week);
                } catch (Exception error) { throw new AssertionError(error); }
            });
        } finally {
            if (monitor != null) instrumentation.removeMonitor(monitor);
            instrumentation.runOnMainSync(() -> {
                try { ((LauncherStore)field(home, "store")).getWritableDatabase().delete("launches", "app LIKE ?", new String[]{"qa.touch.%"}); }
                catch (Exception error) { throw new AssertionError(error); }
                finally { home.finish(); }
            });
        }
    }
}
