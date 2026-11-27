package app.adaptivetv.launcher;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class OnboardingDeviceTest {
    @Test public void navigationUsesCompactActionsAndThemeStepHasPreview()throws Exception{
        android.app.Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();android.content.Context context=ApplicationProvider.getApplicationContext();OnboardingActivity screen=(OnboardingActivity)instrumentation.startActivitySync(new android.content.Intent(context,OnboardingActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));instrumentation.waitForIdleSync();
        try{instrumentation.runOnMainSync(()->{android.view.View next=find(screen.getWindow().getDecorView(),"Далее"),skip=find(screen.getWindow().getDecorView(),"Пропустить мастер");assertNotNull(next);assertNotNull(skip);assertEquals(android.view.ViewGroup.LayoutParams.WRAP_CONTENT,next.getLayoutParams().width);assertEquals(android.view.ViewGroup.LayoutParams.WRAP_CONTENT,skip.getLayoutParams().width);next.performClick();assertNotNull(find(screen.getWindow().getDecorView(),"Темы и цвета"));assertNotNull(findDescription(screen.getWindow().getDecorView()));});}finally{instrumentation.runOnMainSync(screen::finish);}
    }
    private android.view.View findDescription(android.view.View view){if(view instanceof ThemePreview)return view;if(view instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++){android.view.View result=findDescription(((android.view.ViewGroup)view).getChildAt(i));if(result!=null)return result;}return null;}
    private android.view.View find(android.view.View root,String text){if(root instanceof android.widget.Button&&((android.widget.Button)root).getText().toString().equals(text))return root;if(root instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)root).getChildCount();i++){android.view.View match=find(((android.view.ViewGroup)root).getChildAt(i),text);if(match!=null)return match;}return null;}
    @Test public void skippingWizardKeepsConfigurationAndDoesNotEnableNetworkOrPermissions()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();android.content.SharedPreferences prefs=context.getSharedPreferences("launcher",0);String layout=prefs.getString("layout",null);boolean auto=prefs.getBoolean("wallpaperAuto",false),assist=prefs.getBoolean("homeAssist",false);android.app.Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();OnboardingActivity screen=(OnboardingActivity)instrumentation.startActivitySync(new android.content.Intent(context,OnboardingActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));android.app.Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(HomeActivity.class.getName(),null,false);android.app.Activity home=null;
        try{instrumentation.runOnMainSync(()->{android.view.View skip=find(screen.getWindow().getDecorView(),"Пропустить мастер");assertNotNull(skip);skip.performClick();});home=monitor.waitForActivityWithTimeout(5000);assertTrue(prefs.getBoolean("onboardingDone",false));assertEquals(layout,prefs.getString("layout",null));assertEquals(auto,prefs.getBoolean("wallpaperAuto",false));assertEquals(assist,prefs.getBoolean("homeAssist",false));}
        finally{instrumentation.removeMonitor(monitor);android.app.Activity launched=home;instrumentation.runOnMainSync(()->{screen.finish();if(launched!=null)launched.finish();});}
    }
}
