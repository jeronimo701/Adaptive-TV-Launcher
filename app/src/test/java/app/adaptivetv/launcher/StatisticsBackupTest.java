package app.adaptivetv.launcher;

import org.junit.Test;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import static org.junit.Assert.*;

public class StatisticsBackupTest {
    private final long now=1760000000000L;
    @Test public void separateDocumentContainsOnlyLaunchEvents()throws Exception{JSONObject doc=StatisticsBackup.document(new JSONArray().put(new JSONObject().put("app","org.player").put("at",now-1000)),now);assertEquals("adaptive-tv-statistics",doc.getString("kind"));assertFalse(doc.has("launcher"));assertEquals(1,StatisticsBackup.validate(doc.toString(),now).getJSONArray("events").length());}
    @Test public void olderBackupIsReadableSoImporterCanDropExpiredEvents()throws Exception{StatisticsBackup.document(new JSONArray().put(new JSONObject().put("app","org.player").put("at",now-31*Ranking.DAY)),now);}
    @Test(expected=JSONException.class)public void duplicateEventsAreRejected()throws Exception{JSONObject row=new JSONObject().put("app","org.player").put("at",now);StatisticsBackup.document(new JSONArray().put(row).put(row),now);}
    @Test(expected=JSONException.class)public void futureClockIsRejected()throws Exception{StatisticsBackup.document(new JSONArray().put(new JSONObject().put("app","org.player").put("at",now+3600000)),now);}
    @Test(expected=JSONException.class)public void arbitraryIdentifiersAreRejected()throws Exception{StatisticsBackup.document(new JSONArray().put(new JSONObject().put("app","shell:delete").put("at",now)),now);}
}
