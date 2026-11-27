package app.adaptivetv.launcher;

public final class WallpaperJob extends android.app.job.JobService {
    private android.app.job.JobParameters current;
    @Override public boolean onStartJob(android.app.job.JobParameters params){current=params;DayWallpaper.get(this).refresh(true,()->{if(current==params){current=null;jobFinished(params,false);}});return true;}
    @Override public boolean onStopJob(android.app.job.JobParameters params){current=null;DayWallpaper.get(this).cancel();return false;}
}
