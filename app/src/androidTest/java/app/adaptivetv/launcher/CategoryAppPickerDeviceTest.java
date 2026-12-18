package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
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
public class CategoryAppPickerDeviceTest {
    @Test public void settingsPickerReordersWithoutMovingDpadFocus() throws Exception {
        assertPicker(false);
    }
    @Test public void homeCategoryPickerReordersWithoutMovingDpadFocus() throws Exception {
        assertPicker(true);
    }
    private void assertPicker(boolean fromHomeCategory) throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        SharedPreferences prefs=context.getSharedPreferences("launcher",0);
        String previous=prefs.getString("inputMode",null);
        prefs.edit().putString("inputMode","tv").commit();
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        String alpha="qa.category.alpha", bravo="qa.category.bravo", charlie="qa.category.charlie";
        final AlertDialog[] picker={null};
        try {
            for(int i=0;i<100&&!(boolean)field(home,"ready");i++) {Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)field(home,"ready"));
            it.runOnMainSync(()->{
                var apps=new java.util.ArrayList<>(List.of(new AppEntry(alpha,"Alpha",null),new AppEntry(bravo,"Bravo",null),
                        new AppEntry(charlie,"Charlie",null)));
                for(int i=0;i<30;i++)apps.add(new AppEntry("qa.category.filler"+i,"Delta "+String.format(java.util.Locale.ROOT,"%02d",i),null));
                setField(home,"apps",apps);
                Category destination=(Category)call(home,"currentCategory");
                ((LauncherStore)field(home,"store")).assign(apps.get(1),destination);
                call(home,fromHomeCategory?"showQuickCategoryActions":"chooseAppForCategory");
            });
            if(fromHomeCategory){
                it.waitForIdleSync();
                it.runOnMainSync(()->{
                    AlertDialog menu=(AlertDialog)field(home,"activeDialog");
                    var list=menu.getListView();
                    assertNotNull(list);
                    assertTrue(list.performItemClick(list.getChildAt(0),0,list.getAdapter().getItemId(0)));
                });
            }
            it.runOnMainSync(()->{ picker[0]=(AlertDialog)field(home,"activeDialog"); });
            AlertDialog dialog=picker[0];
            View root=dialog.getWindow().getDecorView();
            for(int i=0;i<60&&!root.hasWindowFocus();i++){Thread.sleep(70);it.waitForIdleSync();}
            it.runOnMainSync(()->{
                ViewGroup a=root.findViewWithTag(alpha), b=root.findViewWithTag(bravo), c=root.findViewWithTag(charlie);
                ViewGroup rows=(ViewGroup)a.getParent();
                assertSame(b,rows.getChildAt(0));
                assertSame(b,dialog.getCurrentFocus());
                assertSame(a,rows.getChildAt(1));
                assertSame(c,rows.getChildAt(2));
                assertTrue(((TvSourceCheckBox)b.getChildAt(0)).isChecked());
                assertFalse(((TvSourceCheckBox)c.getChildAt(0)).isChecked());
                assertTrue(c.requestFocusFromTouch());
                WindowFocus.dispatch(dialog,KeyEvent.KEYCODE_DPAD_CENTER);
                assertTrue(dialog.isShowing());
                assertTrue(((TvSourceCheckBox)c.getChildAt(0)).isChecked());
                assertSame(c,rows.getChildAt(1));
                assertSame(a,dialog.getCurrentFocus());
                WindowFocus.dispatch(dialog,KeyEvent.KEYCODE_DPAD_UP);
                assertSame(c,dialog.getCurrentFocus());
                WindowFocus.dispatch(dialog,KeyEvent.KEYCODE_DPAD_CENTER);
                assertTrue(dialog.isShowing());
                assertFalse(((TvSourceCheckBox)c.getChildAt(0)).isChecked());
                assertSame(c,rows.getChildAt(2));
                assertSame(a,dialog.getCurrentFocus());
                assertFalse(prefs.getString("category:"+bravo,"").equals(prefs.getString("category:"+charlie,"")));
            });
            int[] previousScroll={0};
            it.runOnMainSync(()->{
                View last=root.findViewWithTag("qa.category.filler28");
                assertTrue(last.requestFocusFromTouch());
                last.requestRectangleOnScreen(new android.graphics.Rect(0,0,last.getWidth(),last.getHeight()),true);
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                ViewGroup last=root.findViewWithTag("qa.category.filler28");
                var rows=(ViewGroup)last.getParent();
                var scroll=(android.widget.ScrollView)rows.getParent();
                previousScroll[0]=scroll.getScrollY();
                assertTrue(previousScroll[0]>0);
                WindowFocus.dispatch(dialog,KeyEvent.KEYCODE_DPAD_CENTER);
                assertTrue(((TvSourceCheckBox)last.getChildAt(0)).isChecked());
                assertSame(last,rows.getChildAt(1));
                assertSame(root.findViewWithTag("qa.category.filler27"),dialog.getCurrentFocus());
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                View row=root.findViewWithTag("qa.category.filler27");
                var scroll=(android.widget.ScrollView)row.getParent().getParent();
                assertEquals(previousScroll[0],scroll.getScrollY());
                assertSame(row,dialog.getCurrentFocus());
            });
        } finally {
            it.runOnMainSync(home::finish);
            SharedPreferences.Editor edit=prefs.edit().remove("category:"+alpha).remove("category:"+bravo)
                    .remove("category:"+charlie).remove("category:qa.category.filler28");
            if(previous==null)edit.remove("inputMode");else edit.putString("inputMode",previous);
            edit.commit();
        }
    }
    private static Object call(HomeActivity home,String name) {
        try {Method m=HomeActivity.class.getDeclaredMethod(name);m.setAccessible(true);return m.invoke(home);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static Field member(String name) throws ReflectiveOperationException {
        Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static Object field(HomeActivity home,String name) {
        try{return member(name).get(home);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void setField(HomeActivity home,String name,Object value) {
        try{member(name).set(home,value);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
}
