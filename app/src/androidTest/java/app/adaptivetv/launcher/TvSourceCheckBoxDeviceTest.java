package app.adaptivetv.launcher;

import android.content.Context;
import android.content.Intent;
import android.widget.FrameLayout;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TvSourceCheckBoxDeviceTest {
    @Test public void focusUsesPaletteAccentOutsideTheCheckedSquare() {
        Context context=ApplicationProvider.getApplicationContext();
        var it=InstrumentationRegistry.getInstrumentation();
        TvSourceActivity host=(TvSourceActivity)it.startActivitySync(new Intent(context,TvSourceActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(TvSourceActivity.INPUT,"qa-no-tif-checkbox"));
        try {it.runOnMainSync(()->{
            FrameLayout fixture=new FrameLayout(host);
            fixture.setFocusableInTouchMode(true);host.setContentView(fixture);
            for(String id:new String[]{"deck","arctic"}){
                ThemePalette theme=new ThemePalette(Map.of("themeId",id));
                TvSourceCheckBox check=new TvSourceCheckBox(host,theme);
                check.setChecked(true);
                float density=context.getResources().getDisplayMetrics().density;
                int w=Math.round(52*density),h=Math.round(56*density);
                fixture.removeAllViews();fixture.addView(check,new FrameLayout.LayoutParams(w,h));
                check.setFocusableInTouchMode(true);
                check.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
                check.layout(0,0,w,h);
                assertFalse(check.getDefaultFocusHighlightEnabled());
                assertNull(check.getButtonDrawable());
                assertNull(check.getBackground());
                assertNull(check.getForeground());
                fixture.requestFocusFromTouch();
                int noFocus=accentAtEdge(check,theme,w,h,density);
                assertTrue(check.requestFocusFromTouch());
                int withFocus=accentAtEdge(check,theme,w,h,density);
                assertTrue("Only focus paints the exterior accent border: "+id,withFocus>noFocus);
                assertTrue(check.isChecked());
                check.performClick();
                assertFalse(check.isChecked());
                assertTrue(check.hasFocus());
            }
        });} finally {it.runOnMainSync(host::finish);}
    }
    private static int accentAtEdge(View view,ThemePalette theme,int w,int h,float density){
        Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);view.draw(canvas);
        int count=0,inside=Math.round(13*density);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            if(Math.abs(x-w/2)>inside && bmp.getPixel(x,y)==theme.accent)count++;
        }
        bmp.recycle();
        return count;
    }
}