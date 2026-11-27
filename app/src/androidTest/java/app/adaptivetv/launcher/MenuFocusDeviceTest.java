package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.KeyEvent;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MenuFocusDeviceTest {
    private Object field(HomeActivity home,String name)throws Exception{java.lang.reflect.Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(home);}
    private AlertDialog top(HomeActivity home)throws Exception{return (AlertDialog)field(home,"activeDialog");}
    private void key(HomeActivity home,String key)throws Exception{home.remote(new org.json.JSONObject().put("action","key").put("key",key));}
    private void main(Runnable task){InstrumentationRegistry.getInstrumentation().runOnMainSync(task);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
    private HomeActivity launch()throws Exception{Context context=ApplicationProvider.getApplicationContext();HomeActivity home=(HomeActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));for(int i=0;i<100&&!(boolean)field(home,"ready");i++){Thread.sleep(100);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}assertTrue((boolean)field(home,"ready"));return home;}
    @Test public void browserMenuAfterTouchNavigatesAndRestoresParentInEveryInputMode()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();SharedPreferences prefs=context.getSharedPreferences("launcher",0);String oldMode=prefs.getString("inputMode",null),oldMotion=prefs.getString("motion",null);prefs.edit().putString("motion","off").commit();HomeActivity home=launch();
        try{for(String mode:RuntimeOptions.INPUT_MODES){prefs.edit().putString("inputMode",mode).commit();InstrumentationRegistry.getInstrumentation().setInTouchMode(true);
            final AlertDialog[] drawer=new AlertDialog[1];final View[] original=new View[1];final int[] category=new int[1];
            main(()->{try{home.configChanged(false);category[0]=(int)field(home,"selectedRow");key(home,"MENU");drawer[0]=top(home);original[0]=drawer[0].getCurrentFocus();assertNotNull(original[0]);key(home,"DOWN");assertNotSame(original[0],drawer[0].getCurrentFocus());key(home,"UP");assertSame(original[0],drawer[0].getCurrentFocus());key(home,"DOWN");key(home,"DOWN");original[0]=drawer[0].getCurrentFocus();key(home,"OK");assertNotSame(drawer[0],top(home));}catch(Exception e){throw new AssertionError(e);}});
            main(()->{try{assertNotNull(top(home).getListView());key(home,"DOWN");assertTrue(top(home).getListView().getSelectedItemPosition()>=0);key(home,"BACK");}catch(Exception e){throw new AssertionError(e);}});
            main(()->{try{assertSame(drawer[0],top(home));if(!mode.equals("touch"))assertSame(original[0],drawer[0].getCurrentFocus());key(home,"DOWN");assertNotNull(drawer[0].getCurrentFocus());assertEquals(category[0],field(home,"selectedRow"));key(home,"BACK");}catch(Exception e){throw new AssertionError(e);}});
            main(()->{try{assertNull(top(home));}catch(Exception e){throw new AssertionError(e);}});
        }}finally{main(home::finish);SharedPreferences.Editor edit=prefs.edit();if(oldMode==null)edit.remove("inputMode");else edit.putString("inputMode",oldMode);if(oldMotion==null)edit.remove("motion");else edit.putString("motion",oldMotion);edit.commit();}
    }
    @Test public void physicalDpadMovesInsideMenuAndReturnsFromChild()throws Exception{
        HomeActivity home=launch();final AlertDialog[] drawer=new AlertDialog[1];final View[] first=new View[1];
        try{InstrumentationRegistry.getInstrumentation().setInTouchMode(true);InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_MENU);InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            main(()->{try{drawer[0]=top(home);assertNotNull(drawer[0]);first[0]=drawer[0].getCurrentFocus();assertNotNull(first[0]);}catch(Exception e){throw new AssertionError(e);}});
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN);InstrumentationRegistry.getInstrumentation().waitForIdleSync();main(()->assertNotSame(first[0],drawer[0].getCurrentFocus()));
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN);InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);InstrumentationRegistry.getInstrumentation().waitForIdleSync();main(()->{try{assertNotSame(drawer[0],top(home));}catch(Exception e){throw new AssertionError(e);}});
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);InstrumentationRegistry.getInstrumentation().waitForIdleSync();main(()->{try{assertSame(drawer[0],top(home));assertNotNull(drawer[0].getCurrentFocus());}catch(Exception e){throw new AssertionError(e);}});
        }finally{main(home::finish);}
    }
}
