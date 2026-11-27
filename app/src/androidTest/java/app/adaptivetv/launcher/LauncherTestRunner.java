package app.adaptivetv.launcher;
/** Ordinary UI regression tests start past onboarding; wizard tests launch it explicitly. */
public final class LauncherTestRunner extends androidx.test.runner.AndroidJUnitRunner {
    private android.content.SharedPreferences prefs;private Boolean previous;
    @Override public void onStart(){prefs=getTargetContext().getSharedPreferences("launcher",android.content.Context.MODE_PRIVATE);previous=prefs.contains("onboardingDone")?prefs.getBoolean("onboardingDone",false):null;prefs.edit().putBoolean("onboardingDone",true).commit();super.onStart();}
    @Override public void finish(int result,android.os.Bundle results){if(prefs!=null){android.content.SharedPreferences.Editor edit=prefs.edit();if(previous==null)edit.remove("onboardingDone");else edit.putBoolean("onboardingDone",previous);edit.commit();}super.finish(result,results);}
}
