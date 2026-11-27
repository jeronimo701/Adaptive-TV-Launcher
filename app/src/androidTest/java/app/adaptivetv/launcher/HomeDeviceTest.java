package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.util.List;
import java.io.File;
import java.io.FileOutputStream;
import android.graphics.Bitmap;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class HomeDeviceTest {
    private Object field(HomeActivity home, String name) throws Exception { Field field = HomeActivity.class.getDeclaredField(name); field.setAccessible(true); return field.get(home); }

    @Test public void homeHasFourDefaultsAndDpadKeepsCategoryOrder() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        HomeActivity home = (HomeActivity) InstrumentationRegistry.getInstrumentation().startActivitySync(intent);
        try {
            for (int i = 0; i < 100 && (!(boolean) field(home, "ready") || !home.hasWindowFocus()); i++) { Thread.sleep(100); InstrumentationRegistry.getInstrumentation().waitForIdleSync(); }
            assertTrue((boolean) field(home, "ready"));
            assertTrue(home.hasWindowFocus());
            Thread.sleep(150);
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertEquals(2, field(home, "selectedRow"));
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_UP);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            android.view.accessibility.AccessibilityNodeInfo menu = null;
            for (int attempt = 0; attempt < 30; attempt++) {
                menu = InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
                if (menu != null && !menu.findAccessibilityNodeInfosByText("NEW").isEmpty()) break;
                Thread.sleep(100);
            }
            assertNotNull(menu); assertFalse(menu.findAccessibilityNodeInfosByText("NEW").isEmpty());
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                try {
                    assertEquals(4, ((List<?>) field(home, "categories")).size());
                    assertEquals(1, field(home, "selectedRow"));
                    home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN));
                    assertEquals(2, field(home, "selectedRow"));
                    home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP));
                    assertEquals(1, field(home, "selectedRow"));
                    List<?> labels = (List<?>) field(home, "subtitles");
                    for (Object label : labels) assertFalse(((TextView) label).getText().toString().isEmpty());
                    assertEquals(((String)field(home,"layout")).equals("spotlight")?View.VISIBLE:View.GONE, ((View) field(home, "hero")).getVisibility());
                    @SuppressWarnings("unchecked") List<List<AppEntry>> ranked = (List<List<AppEntry>>) field(home, "ranked");
                    ranked.get(1).add(new AppEntry("qa.one", "Первый плеер", null));
                    ranked.get(1).add(new AppEntry("qa.two", "Второй плеер", null));
                    home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
                    assertEquals(1, field(home, "selectedApp"));
                    assertTrue((boolean) field(home, "alternativeMode"));
                    assertEquals("Второй плеер", ((TextView) labels.get(1)).getText().toString());
                    home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT));
                    assertEquals(0, field(home, "selectedApp"));
                    assertFalse((boolean) field(home, "alternativeMode"));
                    assertEquals("Первый плеер", ((TextView) labels.get(1)).getText().toString());
                    ranked.get(1).removeIf(app -> app.id.startsWith("qa."));
                } catch (Exception e) { throw new AssertionError(e); }
            });
            for (String style : new String[]{"quiet", "ribbons", "spotlight"}) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    try {
                        Field layoutField = HomeActivity.class.getDeclaredField("layout"); layoutField.setAccessible(true); layoutField.set(home, style);
                        ((LauncherStore)field(home, "store")).layout(style);
                        Field selected = HomeActivity.class.getDeclaredField("selectedRow"); selected.setAccessible(true); selected.setInt(home, 3);
                        java.lang.reflect.Method build = HomeActivity.class.getDeclaredMethod("buildUi"); build.setAccessible(true); build.invoke(home);
                        List<android.widget.LinearLayout> rows = (List<android.widget.LinearLayout>) field(home, "rowViews");
                        View firstRow = rows.get(0);
                        assertTrue(rows.get(0).getChildAt(0) instanceof LauncherIcon);
                        java.lang.reflect.Method refresh = HomeActivity.class.getDeclaredMethod("refreshRanking"); refresh.setAccessible(true);
                        refresh.invoke(home);
                        refresh.invoke(home);
                        assertSame(firstRow, rows.get(0));
                        List<TextView> titles = (List<TextView>) field(home, "titles");
                        List<Category> categories = (List<Category>) field(home, "categories");
                        assertEquals(categories.size(), titles.size());
                        for (int row = 0; row < titles.size(); row++) assertEquals(categories.get(row).title, titles.get(row).getText().toString());
                        assertEquals(style.equals("spotlight") ? View.VISIBLE : View.GONE, ((View)field(home, "hero")).getVisibility());
                    } catch (Exception e) { throw new AssertionError(e); }
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                Thread.sleep(150); // Wait for the newly selected layout's frame before capturing it.
                Bitmap screenshot = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
                assertNotNull(screenshot);
                File directory = context.getExternalFilesDir("qa"); assertNotNull(directory); directory.mkdirs();
                try (FileOutputStream output = new FileOutputStream(new File(directory, style + ".png"))) { assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output)); }
                screenshot.recycle();
            }
        } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync(home::finish); }
    }
}
