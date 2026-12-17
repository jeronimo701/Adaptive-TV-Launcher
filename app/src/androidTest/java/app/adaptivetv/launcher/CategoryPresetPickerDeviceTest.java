package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CategoryPresetPickerDeviceTest {
    @Test public void pickerOffersMissingDefaultsThenCustomNameAndUsesNativeIme() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        String name="qa-category-picker";
        context.deleteSharedPreferences(name);
        LauncherStore store=new LauncherStore(context,name);
        store.removeCategory(Category.TV,Collections.emptyList());
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        LauncherStore[] previous=new LauncherStore[1];
        try {
            for(int i=0;i<100&&!(boolean)get(home,"ready");i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)get(home,"ready"));
            it.runOnMainSync(()->{
                previous[0]=(LauncherStore)get(home,"store");
                set(home,"store",store);
                invoke(home,"refreshRanking");
                key(home,"MENU");
                AlertDialog drawer=top(home);
                TextView settings=label(drawer.getWindow().getDecorView(),"Настройки");
                assertNotNull(settings);
                ((View)settings.getParent().getParent()).requestFocusFromTouch();
                key(home,"OK");
                choose(top(home),"Категории");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->choose(top(home),"+ Добавить категорию"));
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog picker=top(home);
                assertEquals("Телевидение",picker.getListView().getItemAtPosition(0).toString());
                assertEquals("Своё название…",picker.getListView().getItemAtPosition(picker.getListView().getCount()-1).toString());
                choose(picker,"Телевидение");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                assertTrue(store.categories().contains(Category.TV));
                choose(top(home),"+ Добавить категорию");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog picker=top(home);
                assertEquals(-1,position(picker,"Телевидение"));
                choose(picker,"Своё название…");
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->{
                AlertDialog editor=top(home);
                EditText field=field(editor.getWindow().getDecorView());
                assertNotNull(field);
                assertEquals("Введите название",field.getHint().toString());
                assertNotNull(field.getBackground());
                assertNotNull(field.getForeground());
                assertEquals(field.getPaddingLeft(),field.getPaddingRight());
                assertEquals(field.getPaddingTop(),field.getPaddingBottom());
                field.setText("Мои папки");
                field.onEditorAction(EditorInfo.IME_ACTION_DONE);
            });
            it.waitForIdleSync();
            it.runOnMainSync(()->assertTrue(store.categories().stream().anyMatch(c->c.title.equals("Мои папки"))));
        } finally {
            it.runOnMainSync(()->{if(previous[0]!=null)set(home,"store",previous[0]);home.finish();});
            store.close();
            context.deleteDatabase(name+".db");
            context.deleteSharedPreferences(name);
        }
    }

    private static void choose(AlertDialog d,String label){
        int n=position(d,label);
        assertTrue(label,n>=0);
        d.getListView().performItemClick(null,n,n);
    }
    private static int position(AlertDialog d,String title){
        for(int n=0;n<d.getListView().getCount();n++)if(title.equals(d.getListView().getItemAtPosition(n).toString()))return n;
        return -1;
    }
    private static EditText field(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){EditText f=field(g.getChildAt(i));if(f!=null)return f;}
        return null;
    }
    private static TextView label(View v,String value){
        if(v instanceof TextView t&&value.equals(t.getText().toString()))return t;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){TextView f=label(g.getChildAt(i),value);if(f!=null)return f;}
        return null;
    }
    private static void key(HomeActivity h,String value){
        try{h.remote(new JSONObject().put("action","key").put("key",value));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static AlertDialog top(HomeActivity h){return (AlertDialog)get(h,"activeDialog");}
    private static Field f(String n){try{Field f=HomeActivity.class.getDeclaredField(n);f.setAccessible(true);return f;}catch(Exception e){throw new AssertionError(e);}}
    private static Object get(HomeActivity h,String n){try{return f(n).get(h);}catch(Exception e){throw new AssertionError(e);}}
    private static void set(HomeActivity h,String n,Object v){try{f(n).set(h,v);}catch(Exception e){throw new AssertionError(e);}}
    private static void invoke(HomeActivity h,String n){try{Method m=HomeActivity.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(h);}catch(Exception e){throw new AssertionError(e);}}
}