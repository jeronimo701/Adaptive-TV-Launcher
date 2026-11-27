package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class VisualStyleDeviceTest {
    private Object field(HomeActivity home,String name)throws Exception {Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(home);}
    @Test public void repeatedDpadSelectionReusesTilesAndOffModeKeepsContentOpaque() throws Exception {
        Context context=ApplicationProvider.getApplicationContext();
        LauncherStore store=new LauncherStore(context);SharedPreferences prefs=store.settings();
        String oldLayout=prefs.getString("layout",null),oldMotion=prefs.getString("motion",null);
        prefs.edit().putString("layout","ribbons").putString("motion","off").commit();
        HomeActivity home=null;
        try {
            home=(HomeActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            for(int i=0;i<100 && (!(boolean)field(home,"ready") || !home.hasWindowFocus());i++){Thread.sleep(100);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
            assertTrue((boolean)field(home,"ready"));HomeActivity activity=home;
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                try {
                    int row=(int)field(activity,"selectedRow");
                    @SuppressWarnings("unchecked") List<List<AppEntry>> ranked=(List<List<AppEntry>>)field(activity,"ranked");
                    ranked.get(row).clear();ranked.get(row).add(new AppEntry("qa.first","First",null));ranked.get(row).add(new AppEntry("qa.second","Second",null));
                    Method render=HomeActivity.class.getDeclaredMethod("render");render.setAccessible(true);render.invoke(activity);
                    activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
                    LinearLayout alternatives=(LinearLayout)field(activity,"appPanelList");
                    View first=alternatives.getChildAt(0),second=alternatives.getChildAt(1);
                    for(int i=0;i<30;i++) activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
                    assertSame(first,alternatives.getChildAt(0));assertSame(second,alternatives.getChildAt(1));
                    assertEquals(1,(int)field(activity,"selectedApp"));
                    assertEquals(1f,((View)field(activity,"root")).getAlpha(),0f);
                    assertEquals(1f,((View)field(activity,"alternativeScroll")).getAlpha(),0f);
                } catch(Exception error){throw new AssertionError(error);}
            });
        } finally {
            if(home!=null){HomeActivity activity=home;InstrumentationRegistry.getInstrumentation().runOnMainSync(activity::finish);}
            SharedPreferences.Editor edit=prefs.edit();if(oldLayout==null)edit.remove("layout");else edit.putString("layout",oldLayout);
            if(oldMotion==null)edit.remove("motion");else edit.putString("motion",oldMotion);edit.commit();store.close();
        }
    }
}
