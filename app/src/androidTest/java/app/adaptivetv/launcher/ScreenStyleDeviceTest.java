package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ScreenStyleDeviceTest {
    private EditText query(TorrentSearchActivity screen)throws Exception{Field field=TorrentSearchActivity.class.getDeclaredField("query");field.setAccessible(true);return (EditText)field.get(screen);}
    @Test public void liveThemeChangesPreserveInputCursorFocusAndTextScale()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();SharedPreferences prefs=context.getSharedPreferences("launcher",Context.MODE_PRIVATE);
        String theme=prefs.getString("themeId",null);Integer scale=prefs.contains("ui:textScale")?prefs.getInt("ui:textScale",100):null;
        TorrentSearchActivity screen=(TorrentSearchActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,TorrentSearchActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        EditText[] original=new EditText[1];float[] size=new float[1];
        try{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{original[0]=query(screen);original[0].setText("QA query, no network request");original[0].setSelection(4);original[0].requestFocus();prefs.edit().putString("themeId","iris").putInt("ui:textScale",110).commit();}catch(Exception error){throw new AssertionError(error);}});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{size[0]=original[0].getTextSize();prefs.edit().putString("themeId","amoled").commit();});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{try{assertSame(original[0],query(screen));assertEquals("QA query, no network request",query(screen).getText().toString());assertEquals(4,query(screen).getSelectionStart());assertSame(query(screen),screen.getCurrentFocus());assertEquals(size[0],query(screen).getTextSize(),.05f);}catch(Exception error){throw new AssertionError(error);}});
        }finally{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(screen::finish);
            SharedPreferences.Editor restore=prefs.edit();if(theme==null)restore.remove("themeId");else restore.putString("themeId",theme);if(scale==null)restore.remove("ui:textScale");else restore.putInt("ui:textScale",scale);restore.commit();
        }
    }
}
