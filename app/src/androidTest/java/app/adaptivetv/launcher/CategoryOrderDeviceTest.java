package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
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
public class CategoryOrderDeviceTest {
    @Test public void categoryOrderAndPinnedAssignmentsPersistWithoutChangingHomeSetting(){
        Context context=ApplicationProvider.getApplicationContext();
        String name="qa-category-order-store";
        context.deleteSharedPreferences(name);
        LauncherStore store=new LauncherStore(context,name);
        AppEntry app=new AppEntry("qa.pin","QA Pin",null);
        try{
            store.settings().edit().putString("startCategory",Category.YOUTUBE.id).commit();
            store.assign(app,Category.TV);store.pin(Category.TV,app.id);
            assertTrue(store.moveCategory("tv",1));
            assertTrue(store.moveCategory("tv",1));
            assertFalse(store.moveCategory("tv",1));
            store.close();store=new LauncherStore(context,name);
            assertEquals(List.of(Category.CINEMA,Category.PLAYERS,Category.YOUTUBE,Category.TV),store.categories());
            assertEquals(Category.TV.id,store.category(app));
            assertEquals(app.id,store.pin(Category.TV));
            assertEquals(Category.YOUTUBE.id,store.settings().getString("startCategory",""));
        }finally{store.close();context.deleteDatabase(name+".db");context.deleteSharedPreferences(name);}
    }

    @Test public void holdOkHasOnlyThreeShortcutsAndSettingsCanMoveRepeatedly() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        String key="qa-category-order-ui";
        context.deleteSharedPreferences(key);
        LauncherStore store=new LauncherStore(context,key);
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        LauncherStore[] previous=new LauncherStore[1];
        AlertDialog[] manager=new AlertDialog[1],actions=new AlertDialog[1];
        try{
            for(int i=0;i<100&&!(boolean)get(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)get(home,"ready"));
            it.runOnMainSync(()->{
                previous[0]=(LauncherStore)get(home,"store");set(home,"store",store);invoke(home,"refreshRanking");
                set(home,"selectedRow",1);set(home,"selectedApp",0);
                ((View)((List<?>)get(home,"rowViews")).get(1)).requestFocusFromTouch();
                assertTrue(home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER)));
            });
            Thread.sleep(780);it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog quick=top(home);
                assertNotNull(quick);
                assertEquals(3,quick.getListView().getCount());
                assertEquals("Добавить приложение",quick.getListView().getItemAtPosition(0));
                assertEquals("Перенести приложение",quick.getListView().getItemAtPosition(1));
                assertEquals("Основное приложение",quick.getListView().getItemAtPosition(2));
                home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER));
                remote(home,"HOME");
                remote(home,"MENU");
                AlertDialog drawer=top(home);
                TextView settings=label(drawer.getWindow().getDecorView(),"Настройки");
                assertNotNull(settings);
                ((View)settings.getParent().getParent()).requestFocusFromTouch();
                remote(home,"OK");
                choose(top(home),"Категории");
                manager[0]=top(home);
                choose(manager[0],"Телевидение");
                actions[0]=top(home);
                assertTrue(position(actions[0],"Статистика")>=0);
                choose(actions[0],"Категория по умолчанию для Home");
                assertEquals("tv",store.settings().getString("startCategory",""));
                assertTrue(position(actions[0],"✓ Категория по умолчанию для Home")>=0);
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                choose(actions[0],"Переместить категорию вниз");
                assertSame(actions[0],top(home));
                assertEquals(2,Category.indexOfId(store.categories(),"tv"));
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertEquals("Переместить категорию вниз",actions[0].getListView().getSelectedItem());
                remote(home,"OK");
                assertSame(actions[0],top(home));
                assertEquals(3,Category.indexOfId(store.categories(),"tv"));
                assertEquals(-1,position(actions[0],"Переместить категорию вниз"));
                assertTrue(position(actions[0],"Переместить категорию вверх")>=0);
                remote(home,"BACK");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertSame(manager[0],top(home));
                assertEquals("Телевидение",manager[0].getListView().getItemAtPosition(4));
            });
        }finally{
            it.runOnMainSync(()->{if(previous[0]!=null)set(home,"store",previous[0]);home.finish();});
            store.close();context.deleteDatabase(key+".db");context.deleteSharedPreferences(key);
        }
    }

    @Test public void homeIntentFromAllAppsAndWebHomeFocusConfiguredCategoryWithoutLaunching() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        String key="qa-category-home-ui";
        context.deleteSharedPreferences(key);
        LauncherStore store=new LauncherStore(context,key);
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        LauncherStore[] previous=new LauncherStore[1];
        try{
            for(int i=0;i<100&&!(boolean)get(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)get(home,"ready"));
            it.runOnMainSync(()->{
                previous[0]=(LauncherStore)get(home,"store");set(home,"store",store);
                store.settings().edit().putString("startCategory","youtube").apply();
                invoke(home,"refreshRanking");remote(home,"MENU");
                AlertDialog drawer=top(home);
                TextView apps=label(drawer.getWindow().getDecorView(),"Все приложения");
                assertNotNull(apps);((View)apps.getParent().getParent()).requestFocusFromTouch();
                remote(home,"OK");
                assertNotSame(drawer,top(home));
            });
            context.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .setClass(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            for(int i=0;i<30&&top(home)!=null;i++){Thread.sleep(100);it.waitForIdleSync();}
            it.runOnMainSync(()->{
                assertNull(top(home));
                assertFalse(home.isFinishing());
                int expected=Category.indexOfId(store.categories(),"youtube");
                View row=(View)((List<?>)get(home,"rowViews")).get(expected);
                assertEquals(expected,get(home,"selectedRow"));
                assertFalse(row.getDefaultFocusHighlightEnabled());
                assertSame(row,home.getCurrentFocus());
                remote(home,"MENU");
                assertNotNull(top(home));
                store.settings().edit().putString("startCategory","missing").apply();
                remote(home,"HOME");
                assertNull(top(home));
                assertEquals(0,get(home,"selectedRow"));
                assertSame(((List<?>)get(home,"rowViews")).get(0),home.getCurrentFocus());
            });
        }finally{
            it.runOnMainSync(()->{if(previous[0]!=null)set(home,"store",previous[0]);home.finish();});
            store.close();context.deleteDatabase(key+".db");context.deleteSharedPreferences(key);
        }
    }
    private static AlertDialog top(HomeActivity h){return (AlertDialog)get(h,"activeDialog");}
    private static int position(AlertDialog d,String title){
        for(int i=0;i<d.getListView().getCount();i++)if(title.equals(d.getListView().getItemAtPosition(i).toString()))return i;
        return -1;
    }
    private static void choose(AlertDialog d,String title){int i=position(d,title);assertTrue(title,i>=0);d.getListView().performItemClick(null,i,i);}
    private static TextView label(View v,String title){
        if(v instanceof TextView tv&&title.equals(tv.getText().toString()))return tv;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){TextView found=label(g.getChildAt(i),title);if(found!=null)return found;}
        return null;
    }
    private static void remote(HomeActivity h,String value){
        try{h.remote(new JSONObject().put("action","key").put("key",value));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Field f(String n){
        try{Field f=HomeActivity.class.getDeclaredField(n);f.setAccessible(true);return f;}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Object get(HomeActivity h,String n){try{return f(n).get(h);}catch(Exception e){throw new AssertionError(e);}}
    private static void set(HomeActivity h,String n,Object v){try{f(n).set(h,v);}catch(Exception e){throw new AssertionError(e);}}
    private static void invoke(HomeActivity h,String n){try{Method m=HomeActivity.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(h);}catch(Exception e){throw new AssertionError(e);}}
}
