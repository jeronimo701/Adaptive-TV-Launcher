package app.adaptivetv.launcher;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class LayoutPreviewDeviceTest {
    @Test public void allFourLayoutPreviewsRenderDifferentImages(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{android.content.Context context=ApplicationProvider.getApplicationContext();ThemePreview preview=new ThemePreview(context,new ThemePalette(java.util.Map.of()));java.util.List<int[]> images=new java.util.ArrayList<>();for(String layout:new String[]{"quiet","ribbons","spotlight","split"}){preview.setLayout(layout);preview.layout(0,0,640,360);android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(640,360,android.graphics.Bitmap.Config.ARGB_8888);preview.draw(new android.graphics.Canvas(bitmap));int[] pixels=new int[640*360];bitmap.getPixels(pixels,0,640,0,0,640,360);for(int[] previous:images)assertFalse(java.util.Arrays.equals(previous,pixels));images.add(pixels);bitmap.recycle();}assertEquals(4,images.size());});}

    @Test public void roundingPresetsAffectCardPreviewInEveryLayout(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            android.content.Context context=ApplicationProvider.getApplicationContext();
            ThemePreview preview=new ThemePreview(context,new ThemePalette(java.util.Map.of()));
            for(String layout:new String[]{"quiet","ribbons","spotlight","split"}){
                preview.setLayout(layout);preview.layout(0,0,640,360);
                java.util.List<int[]> images=new java.util.ArrayList<>();
                for(String preset:VisualStyle.CARD_RADIUS_PRESETS){
                    preview.setCardRadius(VisualStyle.cardRadius(preset));
                    android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(640,360,android.graphics.Bitmap.Config.ARGB_8888);
                    preview.draw(new android.graphics.Canvas(bitmap));
                    int[] pixels=new int[640*360];bitmap.getPixels(pixels,0,640,0,0,640,360);
                    for(int[] previous:images)assertFalse(layout,java.util.Arrays.equals(previous,pixels));
                    images.add(pixels);bitmap.recycle();
                }
            }
        });
    }
}
