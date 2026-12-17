package app.adaptivetv.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SingleFocusOutlineDeviceTest {
    @Test public void contourMatchesCardEdgesWithoutAnyWhiteBackingInSolidOrGradient(){
        Context ctx=ApplicationProvider.getApplicationContext();
        var prefs=ctx.getSharedPreferences("qa-focus-outline",Context.MODE_PRIVATE);
        int accent=Color.rgb(255,190,0),panel=Color.rgb(40,35,42);
        try{
            for(String effect:new String[]{"solid","gradient"}){
                prefs.edit().putString("themeTextColor","#FFFFFF").putString("iconBorderColor","#FFBE00")
                        .putString("iconGradientColor","#A060FF").putString("iconEffect",effect).commit();
                ThemePalette theme=new ThemePalette(prefs);
                InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                    for(int radius:new int[]{10,20,40})for(int[] size:new int[][]{{190,68},{420,128}}){
                        int w=size[0],h=size[1];View owner=new View(ctx);
                        AccentOutline border=new AccentOutline(owner,theme,radius,4);
                        border.setBounds(0,0,w,h);
                        GradientDrawable card=new GradientDrawable();
                        card.setColor(panel);card.setCornerRadius(radius);card.setBounds(0,0,w,h);
                        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                        Canvas canvas=new Canvas(image);card.draw(canvas);border.draw(canvas);
                        assertEquals(Color.TRANSPARENT,image.getPixel(0,0));
                        assertEquals(panel,image.getPixel(w/2,h/2));
                        for(int[] p:new int[][]{{0,h/2},{w-1,h/2},{w/2,0},{w/2,h-1}}){
                            int actual=image.getPixel(p[0],p[1]);
                            assertEquals(255,Color.alpha(actual));
                            assertNotEquals(panel,actual);
                            assertNotEquals(Color.WHITE,actual);
                            if(effect.equals("solid"))assertEquals(accent,actual);
                        }
                        for(int y=0;y<h;y++)for(int x=0;x<w;x++)assertNotEquals(Color.WHITE,image.getPixel(x,y));
                        image.recycle();
                    }
                });
            }
        }finally{ctx.deleteSharedPreferences("qa-focus-outline");}
    }
}
