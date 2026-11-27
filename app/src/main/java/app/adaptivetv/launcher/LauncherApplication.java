package app.adaptivetv.launcher;

public final class LauncherApplication extends android.app.Application {
    @Override public void onCreate(){super.onCreate();DayWallpaper.get(this).sync();}
}
