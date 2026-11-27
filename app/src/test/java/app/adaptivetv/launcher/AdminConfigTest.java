package app.adaptivetv.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;

public class AdminConfigTest {
    private JSONObject sample() throws Exception {return new JSONObject(SettingsBackup.create(Map.of("category:org.player","tv","pin:tv","org.player"),Category.defaults(),Map.of("key","secret")));}
    @Test public void movingAppClearsItsPreviousPin() throws Exception {JSONObject next=AdminConfig.edit(sample(),new JSONObject().put("action","assign").put("app","org.player").put("category","players"),Set.of("org.player"));assertEquals("players",next.getJSONObject("launcher").getString("category:org.player"));assertFalse(next.getJSONObject("launcher").has("pin:tv"));}
    @Test public void deletionMovesEvenMissingAppsIntoNew() throws Exception {JSONObject next=AdminConfig.edit(sample(),new JSONObject().put("action","categoryDelete").put("category","tv"),Set.of());assertEquals("inbox",next.getJSONObject("launcher").getString("category:org.player"));assertFalse(next.getJSONObject("launcher").has("pin:tv"));}
    @Test public void invalidEditDoesNotMutateOriginal() throws Exception {JSONObject root=sample();String before=root.toString();try{AdminConfig.edit(root,new JSONObject().put("action","priority").put("app","org.player").put("value",101),Set.of("org.player"));fail();}catch(JSONException expected){assertEquals(before,root.toString());}}
    @Test public void keepingKeyDoesNotClearSavedSecret() throws Exception {JSONObject next=AdminConfig.edit(sample(),new JSONObject().put("action","source").put("base","http://192.168.1.2").put("jackett",true).put("keepKey",true),Set.of());assertEquals("secret",next.getJSONObject("search").getString("key"));}
    @Test public void scenariosAndBindingsSurvivePortableBackupValidation() throws Exception {
        JSONObject scenario=new JSONObject().put("id","vpn").put("name","VPN first").put("steps",new JSONArray("[{\"type\":\"vpn\",\"ms\":30000},{\"type\":\"target\"}]"));
        JSONObject saved=AdminConfig.edit(sample(),new JSONObject().put("action","scenarioSave").put("scenario",scenario),Set.of());
        saved=AdminConfig.edit(saved,new JSONObject().put("action","scenarioBind").put("category","youtube").put("id","vpn"),Set.of());
        assertEquals("vpn",SettingsBackup.validate(saved.toString()).getJSONObject("launcher").getString("scenario:youtube"));
        JSONObject removed=AdminConfig.edit(saved,new JSONObject().put("action","scenarioDelete").put("id","vpn"),Set.of());assertFalse(removed.getJSONObject("launcher").has("scenario:youtube"));
    }
    @Test(expected=JSONException.class) public void appMustBelongToCategoryBeforePinning() throws Exception {AdminConfig.edit(sample(),new JSONObject().put("action","pin").put("category","players").put("app","org.player"),Set.of("org.player"));}
    @Test(expected=JSONException.class) public void unknownScenarioCannotBeBound() throws Exception {AdminConfig.edit(sample(),new JSONObject().put("action","scenarioBind").put("category","tv").put("id","missing"),Set.of());}
}
