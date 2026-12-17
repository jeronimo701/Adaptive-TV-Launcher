package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.view.View;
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
public class RemoteHintDeviceTest {
    @Test public void footerFadesWithoutReflowOrChangingStatus() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            for(int i=0;i<100&&!(boolean)field(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            TextView hints=(TextView)field(home,"hints"),status=(TextView)field(home,"status");
            assertEquals(0f,hints.getAlpha(),.01f);
            View statusParent=(View)status.getParent();
            int reserved=hints.getHeight();
            it.runOnMainSync(()->key(home,"UP"));
            Thread.sleep(360);it.waitForIdleSync();
            assertEquals(.5f,hints.getAlpha(),.02f);
            Thread.sleep(3000);
            it.runOnMainSync(()->key(home,"UP"));
            Thread.sleep(2300);it.waitForIdleSync();
            assertEquals(.5f,hints.getAlpha(),.02f);
            Thread.sleep(3000);it.waitForIdleSync();
            assertEquals(0f,hints.getAlpha(),.02f);
            assertEquals(reserved,hints.getHeight());
            assertEquals(View.VISIBLE,hints.getVisibility());
            assertSame(statusParent,status.getParent());
            assertEquals(1f,status.getAlpha(),.02f);
        }finally{it.runOnMainSync(home::finish);}
    }
    private static void key(HomeActivity home,String value){
        try{home.remote(new JSONObject().put("action","key").put("key",value));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Object field(HomeActivity home,String name){
        try{Field f=HomeActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(home);}
        catch(Exception e){throw new AssertionError(e);}
    }
}