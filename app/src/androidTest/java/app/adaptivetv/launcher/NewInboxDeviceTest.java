package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class NewInboxDeviceTest {
    private static Field field(String name) {
        try { Field f = HomeActivity.class.getDeclaredField(name); f.setAccessible(true); return f; }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static Object get(HomeActivity home, String name) {
        try { return field(name).get(home); }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static void set(HomeActivity home, String name, Object value) {
        try { field(name).set(home, value); }
        catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    private static void key(HomeActivity home, String value) {
        try { home.remote(new JSONObject().put("action", "key").put("key", value)); }
        catch (Exception ex) { throw new AssertionError(ex); }
    }
    private static AlertDialog top(HomeActivity home) { return (AlertDialog) get(home, "activeDialog"); }

    @Test public void clearFromFooterUpdatesDrawerAndKeepsAppInAllApps() throws Exception {
        var instrument = InstrumentationRegistry.getInstrumentation();
        Context context = ApplicationProvider.getApplicationContext();
        SharedPreferences mainPrefs = context.getSharedPreferences("launcher", 0);
        String oldMode = mainPrefs.getString("inputMode", null);
        mainPrefs.edit().putString("inputMode", "tv").commit();
        String testPrefs = "qa-new-inbox";
        Context device = context;
        device.deleteSharedPreferences(testPrefs);
        LauncherStore isolated = new LauncherStore(device, testPrefs);
        AppEntry fresh = new AppEntry("qa.inbox.fresh", "QA New App", null);
        isolated.reconcileInventory(List.of(fresh));
        HomeActivity home = (HomeActivity) instrument.startActivitySync(new Intent(context, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        LauncherStore[] original = new LauncherStore[1];
        AlertDialog[] drawer = new AlertDialog[1];
        try {
            for (int i = 0; i < 100 && !(boolean) get(home, "ready"); i++) {
                Thread.sleep(100);
                instrument.waitForIdleSync();
            }
            assertTrue((boolean) get(home, "ready"));
            instrument.runOnMainSync(() -> {
                original[0] = (LauncherStore) get(home, "store");
                set(home, "store", isolated);
                set(home, "apps", List.of(fresh));
                assertTrue(((View) get(home, "menuButton")).performClick());
                drawer[0] = top(home);
                assertNotNull(drawer[0]);
                assertEquals("NEW · 1", count(drawer[0]));
            });
            instrument.waitForIdleSync();
            instrument.runOnMainSync(() -> {
                View listEntry = (View) drawer[0].getWindow().getDecorView().findViewWithTag("new-apps-counter");
                ((View) listEntry.getParent().getParent()).requestFocusFromTouch();
                key(home, "OK");
                assertNotSame(drawer[0], top(home));
            });
            for (int i = 0; i < 50 && top(home).getListView().getWidth() == 0; i++) {
                Thread.sleep(100); instrument.waitForIdleSync();
            }
            instrument.runOnMainSync(() -> {
                AlertDialog list = top(home);
                assertTrue("Dialog is laid out", list.getListView().getWidth() > 0);
                assertEquals("QA New App", list.getListView().getItemAtPosition(0).toString());
                View clear = list.getButton(AlertDialog.BUTTON_POSITIVE);
                assertEquals("Очистить NEW", ((TextView) clear).getText().toString());
                assertEquals("Назад", list.getButton(AlertDialog.BUTTON_NEGATIVE).getText().toString());
                assertTrue(list.getListView().requestFocusFromTouch());
                key(home, "DOWN");
                for (int i = 0; i < 3 && list.getCurrentFocus() != clear; i++) {
                    key(home, "RIGHT");
                    if (list.getCurrentFocus() != clear) key(home, "DOWN");
                }
                assertSame("Remote can focus the clear action", clear, list.getCurrentFocus());
                key(home, "OK");
            });
            instrument.waitForIdleSync();
            instrument.runOnMainSync(() -> {
                assertEquals("NEW · 0", count(drawer[0]));
                assertTrue(isolated.newApps(List.of(fresh)).isEmpty());
                assertEquals(Category.INBOX.id, isolated.category(fresh));
                AlertDialog empty = top(home);
                assertNotNull(empty);
                assertNotSame(drawer[0], empty);
                assertNull(empty.getListView());
                assertEquals("Новых приложений нет.", ((TextView) empty.findViewById(android.R.id.message)).getText().toString());
                key(home, "BACK");
            });
            instrument.waitForIdleSync();
            instrument.runOnMainSync(() -> {
                assertSame(drawer[0], top(home));
                View entry = ((View) drawer[0].getWindow().getDecorView().findViewWithTag("new-apps-counter"));
                View row = (View) entry.getParent().getParent();
                View list = (View) row.getParent();
                ((android.view.ViewGroup) list).getChildAt(0).requestFocusFromTouch();
                key(home, "OK");
                assertEquals("QA New App", top(home).getListView().getItemAtPosition(0).toString());
            });
        } finally {
            instrument.runOnMainSync(() -> {
                if (original[0] != null) set(home, "store", original[0]);
                home.finish();
            });
            isolated.close();
            device.deleteDatabase(testPrefs + ".db");
            device.deleteSharedPreferences(testPrefs);
            SharedPreferences.Editor edit = mainPrefs.edit();
            if (oldMode == null) edit.remove("inputMode"); else edit.putString("inputMode", oldMode);
            edit.commit();
        }
    }
    private static String count(AlertDialog drawer) {
        TextView value = drawer.getWindow().getDecorView().findViewWithTag("new-apps-counter");
        return value.getText().toString();
    }
}
