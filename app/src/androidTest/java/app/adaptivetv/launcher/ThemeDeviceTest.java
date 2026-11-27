package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.KeyEvent;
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
public class ThemeDeviceTest {
    private Object field(HomeActivity home,String key)throws Exception{Field f=HomeActivity.class.getDeclaredField(key);f.setAccessible(true);return f.get(home);}
    private void invoke(HomeActivity home,String key)throws Exception{Method method=HomeActivity.class.getDeclaredMethod(key);method.setAccessible(true);method.invoke(home);}
    @Test public void upperDialogReturnsToDrawerAndBackClosesOnlyUpperLayer()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();SharedPreferences prefs=context.getSharedPreferences("launcher",Context.MODE_PRIVATE);String motion=prefs.getString("motion",null);prefs.edit().putString("motion","off").commit();
        HomeActivity home=(HomeActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            for(int i=0;i<100&&!(boolean)field(home,"ready");i++){Thread.sleep(100);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
            final AlertDialog[] windows=new AlertDialog[2];final int[] originalRow=new int[1];
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{
                originalRow[0]=(int)field(home,"selectedRow");invoke(home,"showDrawer");AlertDialog drawer=(AlertDialog)field(home,"activeDialog");windows[0]=drawer;assertTrue(drawer instanceof FloatingPanel);assertTrue(drawer.isShowing());
                invoke(home,"showTheme");AlertDialog child=(AlertDialog)field(home,"activeDialog");assertNotSame(drawer,child);assertTrue(drawer.isShowing());assertTrue(child.isShowing());
                windows[1]=child;child.dismiss();
            }catch(Exception error){throw new AssertionError(error);}});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{
                assertSame(windows[0],field(home,"activeDialog"));home.remote(new org.json.JSONObject().put("action","key").put("key","BACK"));
            }catch(Exception error){throw new AssertionError(error);}});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{
                assertFalse(windows[0].isShowing());assertNull(field(home,"activeDialog"));assertEquals(originalRow[0],field(home,"selectedRow"));
                invoke(home,"showDrawer");invoke(home,"showTheme");home.remote(new org.json.JSONObject().put("action","key").put("key","HOME"));assertTrue(((List<?>)field(home,"dialogs")).isEmpty());assertNull(field(home,"activeDialog"));
            }catch(Exception error){throw new AssertionError(error);}});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{assertNull(field(home,"activeDialog"));assertTrue(((List<?>)field(home,"dialogs")).isEmpty());}catch(Exception error){throw new AssertionError(error);}});
        }finally{InstrumentationRegistry.getInstrumentation().runOnMainSync(home::finish);SharedPreferences.Editor edit=prefs.edit();if(motion==null)edit.remove("motion");else edit.putString("motion",motion);edit.commit();}
    }
}
