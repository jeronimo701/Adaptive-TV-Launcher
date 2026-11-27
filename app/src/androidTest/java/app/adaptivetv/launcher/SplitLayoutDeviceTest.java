package app.adaptivetv.launcher;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class SplitLayoutDeviceTest {
    private Object field(HomeActivity home,String name)throws Exception{java.lang.reflect.Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(home);}
    @Test public void rightEntersPersistentHorizontalListAndLeftReturnsToCategories()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();android.content.SharedPreferences prefs=context.getSharedPreferences("launcher",0);String oldLayout=prefs.getString("layout",null),oldMotion=prefs.getString("motion",null);prefs.edit().putString("layout","split").putString("motion","off").commit();android.app.Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();HomeActivity home=(HomeActivity)instrumentation.startActivitySync(new android.content.Intent(context,HomeActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        try{for(int i=0;i<100&&!(boolean)field(home,"ready");i++){Thread.sleep(100);instrumentation.waitForIdleSync();}instrumentation.runOnMainSync(()->{try{
            java.util.List<java.util.List<AppEntry>> ranked=(java.util.List<java.util.List<AppEntry>>)field(home,"ranked");java.lang.reflect.Field row=HomeActivity.class.getDeclaredField("selectedRow");row.setAccessible(true);row.setInt(home,1);ranked.get(1).add(new AppEntry("qa.split.one","Первое",null));ranked.get(1).add(new AppEntry("qa.split.two","Второе",null));
            java.lang.reflect.Method render=HomeActivity.class.getDeclaredMethod("render");render.setAccessible(true);render.invoke(home);home.remote(new org.json.JSONObject().put("action","key").put("key","RIGHT"));assertTrue((boolean)field(home,"alternativeMode"));assertEquals(0,field(home,"selectedApp"));assertNull(field(home,"appPanel"));assertEquals(android.view.View.VISIBLE,((android.view.View)field(home,"alternativeScroll")).getVisibility());
            home.remote(new org.json.JSONObject().put("action","key").put("key","RIGHT"));assertEquals(1,field(home,"selectedApp"));home.remote(new org.json.JSONObject().put("action","key").put("key","LEFT"));assertEquals(0,field(home,"selectedApp"));home.remote(new org.json.JSONObject().put("action","key").put("key","LEFT"));assertFalse((boolean)field(home,"alternativeMode"));assertEquals(1,field(home,"selectedRow"));assertNull(field(home,"appPanel"));
        }catch(Exception e){throw new AssertionError(e);}});}finally{instrumentation.runOnMainSync(home::finish);android.content.SharedPreferences.Editor edit=prefs.edit();if(oldLayout==null)edit.remove("layout");else edit.putString("layout",oldLayout);if(oldMotion==null)edit.remove("motion");else edit.putString("motion",oldMotion);edit.commit();}
    }
}
