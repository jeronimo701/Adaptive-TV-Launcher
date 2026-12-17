package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DialogListFocusDeviceTest {
    @Test public void settingsAndAllAppsOnlyPaintTheOutlineOfTheCurrentOwner() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        SharedPreferences prefs=context.getSharedPreferences("launcher",0);
        String previous=prefs.getString("inputMode",null);
        prefs.edit().putString("inputMode","tv").commit();
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            for(int i=0;i<100&&!(boolean)field(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)field(home,"ready"));
            verify(home,"Настройки");
            verify(home,"Все приложения");
        } finally {
            it.runOnMainSync(home::finish);
            SharedPreferences.Editor edit=prefs.edit();
            if(previous==null)edit.remove("inputMode");else edit.putString("inputMode",previous);
            edit.commit();
        }
    }

    private static void verify(HomeActivity home,String entry) throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        final AlertDialog[] window=new AlertDialog[1];
        it.runOnMainSync(()->{
            key(home,"HOME");key(home,"MENU");
            AlertDialog drawer=(AlertDialog)field(home,"activeDialog");
            TextView target=text(drawer.getWindow().getDecorView(),entry);
            assertNotNull(target);
            ((View)target.getParent().getParent()).requestFocusFromTouch();
            key(home,"OK");window[0]=(AlertDialog)field(home,"activeDialog");
            assertNotSame(drawer,window[0]);
        });
        AlertDialog dialog=window[0];
        ListView list=dialog.getListView();
        assertNotNull(list);
        for(int i=0;i<60&&(list.getWidth()==0||!list.hasWindowFocus());i++){Thread.sleep(70);it.waitForIdleSync();}
        it.runOnMainSync(()->{
            assertTrue(list.hasWindowFocus());
            assertTrue(list.requestFocusFromTouch());
            list.setSelection(list.getCount()-1);
        });
        it.waitForIdleSync();
        it.runOnMainSync(()->{
            Button back=dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            assertEquals(list.getCount()-1,list.getSelectedItemPosition());
            assertTrue("row outline while list focused",paintCount(list.getSelector())>0);
            assertEquals("footer not focused",0,paintCount(back.getForeground()));
            key(home,"DOWN");
            assertSame(back,dialog.getCurrentFocus());
            assertEquals("no row outline under focused footer",0,paintCount(list.getSelector()));
            assertTrue("footer outline",paintCount(back.getForeground())>0);
            key(home,"UP");
            assertSame(list,dialog.getCurrentFocus());
            assertEquals(list.getCount()-1,list.getSelectedItemPosition());
            assertTrue("row outline restored",paintCount(list.getSelector())>0);
            assertEquals("no footer outline with list focus",0,paintCount(back.getForeground()));
        });
    }

    private static int paintCount(Drawable drawing){
        if(drawing==null)return 0;
        Rect previous=new Rect(drawing.getBounds());
        Bitmap bitmap=Bitmap.createBitmap(240,56,Bitmap.Config.ARGB_8888);
        drawing.setBounds(0,0,240,56); drawing.draw(new Canvas(bitmap)); drawing.setBounds(previous);
        int count=0;
        for(int y=0;y<56;y++)for(int x=0;x<240;x++)if((bitmap.getPixel(x,y)>>>24)>0)count++;
        bitmap.recycle();return count;
    }

    private static void key(HomeActivity home,String value){
        try{home.remote(new JSONObject().put("action","key").put("key",value));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Object field(HomeActivity home,String name){
        try{Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(home);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static TextView text(View root,String value){
        if(root instanceof TextView&&value.equals(((TextView)root).getText().toString()))return (TextView)root;
        if(root instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            TextView found=text(group.getChildAt(i),value);if(found!=null)return found;
        }
        return null;
    }
}