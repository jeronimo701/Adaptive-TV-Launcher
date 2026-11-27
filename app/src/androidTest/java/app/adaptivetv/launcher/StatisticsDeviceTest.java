package app.adaptivetv.launcher;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class StatisticsDeviceTest {
    @Test public void invalidImportAndSqlFailurePreserveExistingStatistics()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();String name="qa-stats-"+java.util.UUID.randomUUID();LauncherStore store=new LauncherStore(context,name);long now=System.currentTimeMillis();
        try{store.record("org.old",now);String before=store.exportStatistics(now);try{store.importStatistics("{}",now);fail();}catch(org.json.JSONException expected){}assertEquals(before,store.exportStatistics(now));
            store.getWritableDatabase().execSQL("CREATE TRIGGER reject_import BEFORE INSERT ON launches WHEN NEW.app='org.fail' BEGIN SELECT RAISE(ABORT,'qa'); END");String document=StatisticsBackup.document(new org.json.JSONArray().put(new org.json.JSONObject().put("app","org.fail").put("at",now)),now).toString();try{store.importStatistics(document,now);fail();}catch(android.database.SQLException expected){}assertEquals(before,store.exportStatistics(now));
        }finally{store.close();context.deleteDatabase(name+".db");context.deleteSharedPreferences(name);}
    }
    @Test public void replacementDropsExpiredEventsAndDoesNotChangeConfiguration()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();String name="qa-stats-"+java.util.UUID.randomUUID();LauncherStore store=new LauncherStore(context,name);long now=System.currentTimeMillis();
        try{store.layout("ribbons");store.record("org.old",now);org.json.JSONArray events=new org.json.JSONArray().put(new org.json.JSONObject().put("app","org.new").put("at",now-1000)).put(new org.json.JSONObject().put("app","org.expired").put("at",now-31*Ranking.DAY));store.importStatistics(StatisticsBackup.document(events,now).toString(),now);AppEntry old=new AppEntry("org.old","old",null),fresh=new AppEntry("org.new","new",null);store.statistics(old,now);store.statistics(fresh,now);assertEquals(0,old.month);assertEquals(1,fresh.month);assertEquals("ribbons",store.layout());}
        finally{store.close();context.deleteDatabase(name+".db");context.deleteSharedPreferences(name);}
    }
}
