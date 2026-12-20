package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TvSourcesDeviceTest {
    private static Object field(HomeActivity home, String name) {
        try {
            Field field = HomeActivity.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(home);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static void key(HomeActivity home, String value) {
        try { home.remote(new JSONObject().put("action","key").put("key",value)); }
        catch (Exception ex) { throw new AssertionError(ex); }
    }
    private static View focusTopCategory(HomeActivity home) {
        key(home,"HOME");
        for(int i=0;(int)field(home,"selectedRow")>0 && i<24;i++) key(home,"UP");
        assertEquals(0,field(home,"selectedRow"));
        View row=(View)((List<?>)field(home,"rowViews")).get(0);
        assertTrue(row.requestFocusFromTouch());
        return row;
    }
    private static void physical(HomeActivity home,int key) {
        assertTrue(home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key)));
        boolean handledUp=home.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
        if (key == KeyEvent.KEYCODE_DPAD_UP) assertTrue(handledUp);
    }
    private static int position(AlertDialog dialog,String label) {
        for(int i=0;i<dialog.getListView().getCount();i++)if(label.equals(dialog.getListView().getItemAtPosition(i)))return i;
        throw new AssertionError(label+" not found");
    }
    private static AlertDialog top(HomeActivity home) { return (AlertDialog) field(home, "activeDialog"); }
    private static int capsuleEdge(View button) {
        assertTrue(button.getBackground() instanceof android.graphics.drawable.GradientDrawable);
        android.graphics.drawable.GradientDrawable capsule=(android.graphics.drawable.GradientDrawable)button.getBackground();
        assertTrue(capsule.getCornerRadius()>0);
        android.graphics.Rect saved=new android.graphics.Rect(capsule.getBounds());
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(180,52,android.graphics.Bitmap.Config.ARGB_8888);
        capsule.setBounds(0,0,180,52);capsule.draw(new android.graphics.Canvas(bitmap));capsule.setBounds(saved);
        int fill=bitmap.getPixel(90,26), left=bitmap.getPixel(1,26), top=bitmap.getPixel(90,1);
        assertEquals(255,fill>>>24);assertEquals(255,left>>>24);assertEquals(255,top>>>24);
        assertEquals(0,bitmap.getPixel(0,0)>>>24);
        bitmap.recycle();return left;
    }
    private static TextView text(View root, String value) {
        if (root instanceof TextView && value.equals(((TextView) root).getText().toString())) return (TextView) root;
        if (root instanceof android.view.ViewGroup group) {
            for (int i=0;i<group.getChildCount();i++) {
                TextView match=text(group.getChildAt(i),value);
                if(match!=null)return match;
            }
        }
        return null;
    }

    @Test public void sourcesDropdownAndSettingsAreReachableAndRestoreFocus() throws Exception {
        var instrumentation=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        SharedPreferences prefs=context.getSharedPreferences("launcher",0);
        String mode=prefs.getString("inputMode",null), action=prefs.getString(TvSourcePreferences.HEADER_ACTION,null);
        Boolean shown=prefs.contains("searchVisible")?prefs.getBoolean("searchVisible",false):null;
        prefs.edit().putString("inputMode","tv").remove(TvSourcePreferences.HEADER_ACTION).putBoolean("searchVisible",true).commit();
        HomeActivity home=(HomeActivity)instrumentation.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            for(int i=0;i<100&&(!(boolean)field(home,"ready")||!home.hasWindowFocus());i++){Thread.sleep(100);instrumentation.waitForIdleSync();}
            assertTrue((boolean)field(home,"ready"));
            View[] header=new View[1]; AlertDialog[] editor=new AlertDialog[1]; AlertDialog[] base=new AlertDialog[1];
            instrumentation.runOnMainSync(()->{
                header[0]=(View)field(home,"searchButton");
                assertEquals("Источники",header[0].getContentDescription().toString());
                assertEquals("Источники",((TextView)header[0]).getText().toString());
                assertEquals(Gravity.CENTER,((TextView)header[0]).getGravity());
                assertNull(header[0].getForeground());
                TextView capsule=(TextView)header[0], clock=(TextView)field(home,"clock");
                assertEquals(clock.getTextSize(),capsule.getTextSize(),.01f);
                assertEquals(capsule.getPaddingLeft(),capsule.getPaddingRight());
                assertEquals(capsule.getPaddingTop(),capsule.getPaddingBottom());
                int innerWidth=capsule.getWidth()-capsule.getPaddingLeft()-capsule.getPaddingRight();
                assertTrue("entire Sources label fits",innerWidth>=Math.ceil(capsule.getPaint().measureText(capsule.getText().toString())));
                android.graphics.Paint.FontMetricsInt metrics=capsule.getPaint().getFontMetricsInt();
                assertTrue("enlarged glyphs fit the pill",capsule.getHeight()-capsule.getPaddingTop()-capsule.getPaddingBottom()>=metrics.descent-metrics.ascent);
                int idle=capsuleEdge(capsule);
                assertFalse(((View)field(home,"menuButton")).isFocusable());
                focusTopCategory(home);
                physical(home,KeyEvent.KEYCODE_DPAD_UP);
                assertSame(header[0],home.getCurrentFocus());
                int focused=capsuleEdge(header[0]);
                assertNotEquals(idle,focused);

                key(home,"OK");
                AlertDialog popup=top(home);
                assertTrue(popup instanceof FloatingPanel);
                assertEquals(Gravity.TOP,popup.getWindow().getAttributes().gravity & Gravity.VERTICAL_GRAVITY_MASK);
                assertNotNull(text(popup.getWindow().getDecorView(),"Источники"));
                key(home,"BACK");
            });
            for(int i=0;i<40 && top(home)!=null;i++){Thread.sleep(75);instrumentation.waitForIdleSync();}
            instrumentation.runOnMainSync(()->{
                assertNull(top(home));
                assertSame(header[0],home.getCurrentFocus());
                assertTrue(((View)field(home,"menuButton")).performClick());
                AlertDialog drawer=top(home);
                assertNull(text(drawer.getWindow().getDecorView(),"Источники"));
                assertNotNull(text(drawer.getWindow().getDecorView(),"Поиск торрентов"));
                TextView settings=text(drawer.getWindow().getDecorView(),"Настройки");
                assertNotNull(settings);
                ((View)settings.getParent().getParent()).requestFocusFromTouch();
                key(home,"OK");
                AlertDialog list=top(home); base[0]=list;
                assertNotSame(drawer,list);
                int inputs=position(list,"Источники");
                assertEquals(position(list,"Внешний вид")+1,inputs);
                assertEquals(position(list,"Категории")+1,position(list,"Скрытые приложения"));
                assertEquals(list.getListView().getCount()-3,position(list,"Сохранение и перенос"));
                assertEquals(list.getListView().getCount()-2,position(list,"Проверить обновления"));
                assertEquals(list.getListView().getCount()-1,position(list,"О лаунчере"));
                list.getListView().performItemClick(null,inputs,inputs);
                editor[0]=top(home);
                assertNotSame(list,editor[0]);
                assertNotNull(text(editor[0].getWindow().getDecorView(),"Кнопка справа на главном экране"));
                assertNotNull(text(editor[0].getWindow().getDecorView(),"Телевизор не передал лаунчеру список входов.\n"+TvSources.REMOTE_HINT));
            });
            instrumentation.waitForIdleSync();
            instrumentation.runOnMainSync(()->key(home,"BACK"));
            instrumentation.waitForIdleSync();
            instrumentation.runOnMainSync(()->assertSame(base[0],top(home)));
        } finally {
            instrumentation.runOnMainSync(home::finish);
            SharedPreferences.Editor edit=prefs.edit();
            if(mode==null)edit.remove("inputMode");else edit.putString("inputMode",mode);
            if(action==null)edit.remove(TvSourcePreferences.HEADER_ACTION);else edit.putString(TvSourcePreferences.HEADER_ACTION,action);
            if(shown==null)edit.remove("searchVisible");else edit.putBoolean("searchVisible",shown);
            edit.commit();
        }
    }

    @Test public void upRespectsTorrentAndHiddenHeaderAndLeftStillOpensDrawer() throws Exception {
        var it=InstrumentationRegistry.getInstrumentation();
        Context context=ApplicationProvider.getApplicationContext();
        SharedPreferences prefs=context.getSharedPreferences("launcher",0);
        String original=prefs.getString(TvSourcePreferences.HEADER_ACTION,null);
        Boolean wasShown=prefs.contains("searchVisible")?prefs.getBoolean("searchVisible",false):null;
        prefs.edit().putString(TvSourcePreferences.HEADER_ACTION,TvSourcePreferences.TORRENTS)
                .putBoolean("searchVisible",true).commit();
        HomeActivity home=(HomeActivity)it.startActivitySync(new Intent(context,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            for(int i=0;i<100&&(!(boolean)field(home,"ready")||!home.hasWindowFocus());i++){Thread.sleep(100);it.waitForIdleSync();}
            assertTrue((boolean)field(home,"ready"));
            it.runOnMainSync(()->{
                TextView right=(TextView)field(home,"searchButton");
                assertEquals((boolean)field(home,"compact")?"Поиск":"Поиск торрентов",right.getText().toString());
                assertEquals(Gravity.CENTER,right.getGravity());
                assertEquals(right.getPaddingLeft(),right.getPaddingRight());
                assertEquals(right.getPaddingTop(),right.getPaddingBottom());
                assertFalse(right.getDefaultFocusHighlightEnabled());
                assertNull(right.getForeground());
                int padding=right.getPaddingLeft()+right.getPaddingRight();
                assertTrue(right.getWidth()-padding>=Math.ceil(right.getPaint().measureText(right.getText().toString())));
                android.graphics.drawable.GradientDrawable before=(android.graphics.drawable.GradientDrawable)right.getBackground();
                assertEquals(right.getHeight()/2f,before.getCornerRadius(),.01f);
                assertEquals("Поиск торрентов",right.getContentDescription().toString());
                focusTopCategory(home);
                key(home,"UP");
                assertSame(right,home.getCurrentFocus());
                physical(home,KeyEvent.KEYCODE_DPAD_LEFT);
                assertTrue(top(home) instanceof FloatingPanel);
                assertNotNull(text(top(home).getWindow().getDecorView(),"Поиск торрентов"));
                key(home,"HOME");
                prefs.edit().putBoolean("searchVisible",false).commit();
                home.configChanged(false);
                View hidden=(View)field(home,"searchButton");
                assertEquals(View.GONE,hidden.getVisibility());
                View row=focusTopCategory(home);
                physical(home,KeyEvent.KEYCODE_DPAD_UP);
                assertSame(row,home.getCurrentFocus());
                physical(home,KeyEvent.KEYCODE_DPAD_LEFT);
                assertTrue(top(home) instanceof FloatingPanel);
            });
        } finally {
            it.runOnMainSync(home::finish);
            SharedPreferences.Editor edit=prefs.edit();
            if(original==null)edit.remove(TvSourcePreferences.HEADER_ACTION);else edit.putString(TvSourcePreferences.HEADER_ACTION,original);
            if(wasShown==null)edit.remove("searchVisible");else edit.putBoolean("searchVisible",wasShown);
            edit.commit();
        }
    }

    @Test public void sourceNamesAndVisibilityUseStableIdsAndPersist() {
        Context context=ApplicationProvider.getApplicationContext();
        String key="qa-tv-sources";
        context.deleteSharedPreferences(key);
        try {
            var prefs=new TvSourcePreferences(context.getSharedPreferences(key,0));
            TvSources.Input a=new TvSources.Input("Vendor/HDMI1","HDMI 1",1,1007,true);
            TvSources.Input b=new TvSources.Input("Vendor/HDMI2","HDMI 2",1,1007,true);
            TvSources.Input c=new TvSources.Input("Vendor/HDMI3","HDMI 3",1,1007,true);
            assertEquals(List.of(a,b),prefs.visible(List.of(a,b)));
            assertFalse(prefs.torrentsInHeader());
            prefs.setAlias(a.id(),"  Консоль  ");
            prefs.setEnabled(b.id(),false);
            prefs.setTorrentsInHeader(true);
            prefs=new TvSourcePreferences(context.getSharedPreferences(key,0));
            assertEquals("Консоль",prefs.caption(a));
            assertEquals("HDMI 1",a.label());
            assertEquals(List.of(a,c),prefs.visible(List.of(a,b,c)));
            assertTrue(prefs.torrentsInHeader());
            prefs.setAlias(a.id(),"");
            prefs.setEnabled(b.id(),true);
            prefs.setTorrentsInHeader(false);
            assertEquals("HDMI 1",prefs.caption(a));
            assertEquals(List.of(a,b,c),prefs.visible(List.of(a,b,c)));
            assertFalse(prefs.torrentsInHeader());
        } finally { context.deleteSharedPreferences(key); }
    }
}
