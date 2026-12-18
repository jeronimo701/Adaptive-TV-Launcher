package app.adaptivetv.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.widget.TextView;
import java.io.File;

/** Keep the chosen family and the originating platform weight/style independent. */
final class FontChoice {
    static final String DEFAULT = "ubuntu";
    private static String cachedKey="";
    private static Typeface cachedFile;
    private FontChoice() {}

    static String selected(SharedPreferences prefs){return prefs.getString("fontFamily",DEFAULT);}
    static Typeface face(Context context){
        String family=selected(context.getSharedPreferences("launcher",0));
        if(DEFAULT.equals(family))return context.getResources().getFont(R.font.ubuntu_family);
        if(!family.equals("custom")&&!family.equals("marck"))return Typeface.create(family,Typeface.NORMAL);
        File custom=new File(context.getFilesDir(),"custom-font.ttf");
        String key=family.equals("custom")?custom.getAbsolutePath()+":"+custom.lastModified()+":"+custom.length():family;
        if(cachedFile!=null&&key.equals(cachedKey))return cachedFile;
        try{
            cachedFile=family.equals("marck")?Typeface.createFromAsset(context.getAssets(),"fonts/MarckScript-Regular.ttf")
                    :Typeface.createFromFile(custom);
            cachedKey=key;
            return cachedFile;
        }catch(RuntimeException unavailable){
            // An imported preference may outlive the separately stored custom font.
            return context.getResources().getFont(R.font.ubuntu_family);
        }
    }
    static void apply(TextView view){
        Typeface original=view.getTypeface();
        Typeface family=face(view.getContext());
        if(original==null)view.setTypeface(family);
        else if(Build.VERSION.SDK_INT>=28)view.setTypeface(Typeface.create(family,Math.max(1,Math.min(1000,original.getWeight())),original.isItalic()));
        else view.setTypeface(family,original.getStyle());
    }
}
