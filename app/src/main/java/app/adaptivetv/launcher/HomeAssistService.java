package app.adaptivetv.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityEvent;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.HashSet;

/** Explicit opt-in fallback. Observes only HOME window identities, never window content or keystrokes. */
public final class HomeAssistService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private SharedPreferences prefs;private final HashSet<String> homes=new HashSet<>();private long lastLaunch=-10000;
    @Override protected void onServiceConnected(){prefs=getSharedPreferences("launcher",MODE_PRIVATE);prefs.edit().putBoolean("homeAssist",true).apply();prefs.registerOnSharedPreferenceChangeListener(this);configure();}
    private void configure(){if(!prefs.getBoolean("homeAssist",false)){disableSelf();return;}homes.clear();for(android.content.pm.ResolveInfo info:getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0))if(info.activityInfo!=null&&!info.activityInfo.packageName.equals(getPackageName()))homes.add(info.activityInfo.packageName+"/"+info.activityInfo.name);
        AccessibilityServiceInfo info=getServiceInfo();if(info==null)return;info.eventTypes=prefs.getBoolean("homeAssist",false)&&!homes.isEmpty()?AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED:0;info.feedbackType=AccessibilityServiceInfo.FEEDBACK_GENERIC;info.notificationTimeout=200;java.util.ArrayList<String> packages=new java.util.ArrayList<>();for(String component:homes)packages.add(component.substring(0,component.indexOf('/')));info.packageNames=packages.toArray(new String[0]);setServiceInfo(info);
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if("homeAssist".equals(key))configure();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){if(prefs==null||event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)return;long now=android.os.SystemClock.elapsedRealtime();if(!HomeAssistPolicy.launch(prefs.getBoolean("homeAssist",false),homes,event.getPackageName()==null?null:event.getPackageName().toString(),event.getClassName()==null?null:event.getClassName().toString(),now,lastLaunch))return;lastLaunch=now;try{startActivity(new Intent(this,HomeActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));prefs.edit().putString("homeAssistStatus","Запрос запуска отправлен после появления штатного HOME").apply();}catch(RuntimeException error){prefs.edit().putString("homeAssistStatus","Прошивка не разрешила запуск. Используйте назначение HOME или ADB.").apply();}}
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(this);super.onDestroy();}
}
