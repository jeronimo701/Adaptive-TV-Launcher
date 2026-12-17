package app.adaptivetv.launcher;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SearchLayoutDeviceTest {
    @Test public void openFromLauncherAndDpadTraversesSpacedCenteredSearchActions() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context ctx=ApplicationProvider.getApplicationContext();
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(ctx,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        TorrentSearchActivity search=null;
        Instrumentation.ActivityMonitor monitor=it.addMonitor(TorrentSearchActivity.class.getName(),null,false);
        try{
            var ready=HomeActivity.class.getDeclaredField("ready");ready.setAccessible(true);
            for(int i=0;i<70&&!ready.getBoolean(home);i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue(ready.getBoolean(home));
            // The real launcher search key and the drawer both call openTorrentSearch().
            it.runOnMainSync(()->{
                assertTrue(home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_SEARCH)));
                assertTrue(home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_SEARCH)));
            });
            search=(TorrentSearchActivity)it.waitForMonitorWithTimeout(monitor,5000);assertNotNull(search);
            TorrentSearchActivity screen=search;
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                View root=screen.getWindow().getDecorView();
                Button sort=button(root,"Сортировка"),source=button(root,"Источник"),close=button(root,"Закрыть");
                Button find=button(root,"Найти"),cancel=button(root,"Отмена");
                EditText field=edit(root);assertNotNull(field);
                for(Button action:new Button[]{sort,source,close,find,cancel}){
                    assertEquals(Gravity.CENTER,action.getGravity());
                    assertEquals(action.getPaddingLeft(),action.getPaddingRight());
                    assertEquals(action.getPaddingTop(),action.getPaddingBottom());
                    assertFalse(action.getDefaultFocusHighlightEnabled());
                    assertNotNull(action.getForeground());
                    assertTrue(action.getHeight()>0);
                }
                int gap=Math.round(10*screen.getResources().getDisplayMetrics().density);
                assertEquals(gap,source.getLeft()-sort.getRight());
                assertEquals(gap,close.getLeft()-source.getRight());
                assertEquals(gap,cancel.getLeft()-find.getRight());
                assertTrue(surfaceY(find)>=surfaceY(sort)+sort.getHeight()+gap);
                if(field.getParent()==find.getParent())assertEquals(gap,find.getLeft()-field.getRight());
                assertEquals(EditorInfo.IME_ACTION_SEARCH,field.getImeOptions()&EditorInfo.IME_MASK_ACTION);
                assertTrue(find.requestFocusFromTouch());
                assertSame(find,screen.getCurrentFocus());
            });
            it.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT);
            it.waitForIdleSync();
            it.runOnMainSync(()->assertEquals("Отмена",((Button)screen.getCurrentFocus()).getText().toString()));
            it.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
            it.waitForIdleSync();
            it.runOnMainSync(()->assertNotNull(label(screen.getWindow().getDecorView(),"Поиск отменён")));
        }finally{
            TorrentSearchActivity screen=search;
            it.runOnMainSync(()->{if(screen!=null)screen.finish();home.finish();});
            it.removeMonitor(monitor);
        }
    }
    private static int surfaceY(View v){int[] p=new int[2];v.getLocationOnScreen(p);return p[1];}
    private static TextView label(View view,String title){
        if(view instanceof TextView text&&text.getText().toString().equals(title))return text;
        if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            TextView result=label(group.getChildAt(i),title);if(result!=null)return result;
        }
        return null;
    }
    private static Button button(View root,String title){TextView found=label(root,title);assertTrue(title,found instanceof Button);return (Button)found;}
    private static EditText edit(View view){
        if(view instanceof EditText text)return text;
        if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            EditText found=edit(group.getChildAt(i));if(found!=null)return found;
        }
        return null;
    }
}
