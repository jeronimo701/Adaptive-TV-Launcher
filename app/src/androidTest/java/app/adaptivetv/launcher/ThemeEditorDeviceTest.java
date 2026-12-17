package app.adaptivetv.launcher;

import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ThemeEditorDeviceTest {
    private View find(View view,String label){if(view instanceof android.widget.TextView&&((android.widget.TextView)view).getText().toString().equals(label))return view;if(view.getContentDescription()!=null&&view.getContentDescription().toString().startsWith(label))return view;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){View result=find(((ViewGroup)view).getChildAt(i),label);if(result!=null)return result;}return null;}
    @Test public void previewAndCancelKeepPreferencesWhileApplyChangesOnlyTheme()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();android.content.SharedPreferences prefs=context.getSharedPreferences("launcher",0);java.util.Map<String,?> before=prefs.getAll();String choice=prefs.getString("themeId","deck").equals("forest")?"Ирис":"Лес",id=choice.equals("Лес")?"forest":"iris";android.app.Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();ThemeEditorActivity[] screen=new ThemeEditorActivity[1];
        try{for(boolean apply:new boolean[]{false,true}){screen[0]=(ThemeEditorActivity)instrumentation.startActivitySync(new android.content.Intent(context,ThemeEditorActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));instrumentation.waitForIdleSync();instrumentation.runOnMainSync(()->{View card=find(screen[0].getWindow().getDecorView(),choice);assertNotNull(card);card.performClick();assertEquals(before.get("themeId"),prefs.getAll().get("themeId"));View sample=find(screen[0].getWindow().getDecorView(),"Предпросмотр · "+choice);assertNotNull(sample);View footer=find(screen[0].getWindow().getDecorView(),apply?"Применить":"Закрыть");assertNotNull(footer);assertFalse(footer.getDefaultFocusHighlightEnabled());assertNotNull(footer.getForeground());footer.performClick();});instrumentation.waitForIdleSync();if(apply){assertFalse(screen[0].isFinishing());assertEquals(id,prefs.getString("themeId",""));}else assertEquals(before.get("themeId"),prefs.getAll().get("themeId"));assertEquals(before.getOrDefault("layout",null)==null?(Boolean.TRUE.equals(before.get("inventoryReady"))?"quiet":"spotlight"):before.get("layout"),prefs.getString("layout","quiet"));assertEquals(Boolean.TRUE.equals(before.get("wallpaperAuto")),prefs.getBoolean("wallpaperAuto",false));}}
        finally{if(screen[0]!=null)instrumentation.runOnMainSync(screen[0]::finish);android.content.SharedPreferences.Editor edit=prefs.edit();for(String key:ThemePalette.KEYS){Object old=before.get(key);if(old==null)edit.remove(key);else if(old instanceof String)edit.putString(key,(String)old);else if(old instanceof Integer)edit.putInt(key,(Integer)old);}edit.commit();}
    }
}
