package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class HiddenAppsUiDeviceTest {
    private static Field field(String n) {
        try { Field f=HomeActivity.class.getDeclaredField(n);f.setAccessible(true);return f; }
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static Object get(HomeActivity h,String n) {
        try{return field(n).get(h);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void set(HomeActivity h,String n,Object value) {
        try{field(n).set(h,value);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void rank(HomeActivity h){
        try{Method m=HomeActivity.class.getDeclaredMethod("refreshRanking");m.setAccessible(true);m.invoke(h);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static AlertDialog top(HomeActivity h){return (AlertDialog)get(h,"activeDialog");}
    private static void key(HomeActivity h,String value){
        try{h.remote(new JSONObject().put("action","key").put("key",value));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static TextView text(View root,String value){
        if(root instanceof TextView&&value.equals(((TextView)root).getText().toString()))return (TextView)root;
        if(root instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            TextView match=text(group.getChildAt(i),value);
            if(match!=null)return match;
        }
        return null;
    }
    private static void openRow(HomeActivity h,AlertDialog dialog,String value){
        TextView text=text(dialog.getWindow().getDecorView(),value);
        assertNotNull(text);
        ((View)text.getParent().getParent()).requestFocusFromTouch();
        key(h,"OK");
    }
    private static int position(AlertDialog dialog,String label) {
        for(int i=0;i<dialog.getListView().getCount();i++)if(label.equals(dialog.getListView().getItemAtPosition(i)))return i;
        throw new AssertionError(label+" not found");
    }
    private static void choose(AlertDialog dialog,int index){
        assertNotNull(dialog.getListView());
        dialog.getListView().performItemClick(null,index,index);
    }
    @SuppressWarnings("unchecked")
    private static boolean ranked(HomeActivity h,AppEntry entry){
        return ((List<List<AppEntry>>)get(h,"ranked")).stream().anyMatch(list->list.contains(entry));
    }
    @Test public void hiddenActionRemovesAppFromMenusAndRestoreKeepsCategory() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        SharedPreferences prefs=context.getSharedPreferences("launcher",0);
        String originalMode=prefs.getString("inputMode",null);
        prefs.edit().putString("inputMode","tv").commit();
        String testKey="qa-hidden-ui";
        context.deleteSharedPreferences(testKey);
        LauncherStore testStore=new LauncherStore(context,testKey);
        AppEntry app=new AppEntry("qa.hidden.example","QA Hidden Example",new ComponentName("qa.hidden.example","qa.hidden.example.Player"));
        testStore.reconcileInventory(List.of(app));
        testStore.assign(app,Category.TV);
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        LauncherStore[] original=new LauncherStore[1];
        AlertDialog[] drawer=new AlertDialog[1];
        try{
            for(int i=0;i<100&&!(boolean)get(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)get(home,"ready"));
            it.runOnMainSync(()->{
                original[0]=(LauncherStore)get(home,"store");
                set(home,"store",testStore);
                set(home,"apps",List.of(app));
                rank(home);assertTrue(ranked(home,app));
                assertTrue(((View)get(home,"menuButton")).performClick());
                drawer[0]=top(home);
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                openRow(home,drawer[0],"Все приложения");
                AlertDialog all=top(home);assertNotSame(drawer[0],all);
                assertEquals("QA Hidden Example",all.getListView().getItemAtPosition(0).toString());
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->choose(top(home),0));
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog details=top(home);
                assertEquals("Скрыть из меню",details.getListView().getItemAtPosition(3).toString());
                assertEquals("Удалить",details.getListView().getItemAtPosition(4).toString());
                choose(details,3);
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertTrue(testStore.isHidden(app));
                assertEquals(Category.TV.id,testStore.category(app));
                assertFalse(ranked(home,app));
                assertNull(top(home).getListView());
                key(home,"BACK");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertSame(drawer[0],top(home));openRow(home,drawer[0],"Настройки");
                AlertDialog settings=top(home);
                choose(settings,position(settings,"Скрытые приложения"));
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog hidden=top(home);
                assertEquals("QA Hidden Example",hidden.getListView().getItemAtPosition(0).toString());
                choose(hidden,0);
                AlertDialog restore=top(home);
                assertEquals("Вернуть",restore.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
                assertTrue(restore.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertFalse(testStore.isHidden(app));
                assertEquals(Category.TV.id,testStore.category(app));
                assertTrue(ranked(home,app));
                assertNull(top(home).getListView());
            });
        }finally{
            it.runOnMainSync(()->{if(original[0]!=null)set(home,"store",original[0]);home.finish();});
            testStore.close();context.deleteDatabase(testKey+".db"); context.deleteSharedPreferences(testKey);
            SharedPreferences.Editor edit=prefs.edit();
            if(originalMode==null)edit.remove("inputMode");else edit.putString("inputMode",originalMode);
            edit.commit();
        }
    }
}