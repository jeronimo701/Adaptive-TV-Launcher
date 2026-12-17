package app.adaptivetv.launcher;
import org.junit.Test;import java.util.Map;import static org.junit.Assert.*;
public class IdleFontOptionsTest {
 @Test public void optionsSurvivePortableSettings()throws Exception{org.json.JSONObject doc=SettingsBackup.validate(SettingsBackup.create(Map.of("idleMinutes",2,"idlePercent",75,"fontFamily","marck","themeId","amoled"),Category.defaults(),Map.of()));org.json.JSONObject p=doc.getJSONObject("launcher");assertEquals(2,p.getInt("idleMinutes"));assertEquals(75,p.getInt("idlePercent"));assertEquals("marck",p.getString("fontFamily"));assertEquals("amoled",p.getString("themeId"));ThemePalette theme=new ThemePalette(Map.of("themeId","amoled"));assertEquals(0xff000000,theme.bg);assertTrue(java.util.Arrays.asList(ThemePalette.IDS).contains("amoled"));}
 @Test public void ubuntuIsTheDefaultOnlyWithoutASavedChoice()throws Exception{
    MemoryPreferences preferences=new MemoryPreferences();
    assertEquals("ubuntu",FontChoice.selected(preferences));
    assertEquals("ubuntu",RuntimeOptions.defaults().getString("fontFamily"));
    org.json.JSONObject defaults=SettingsBackup.validate(SettingsBackup.create(Map.of(),Category.defaults(),Map.of()));
    assertEquals("ubuntu",defaults.getJSONObject("launcher").getString("fontFamily"));
    for(String font:new String[]{"sans-serif","marck","custom","monospace","ubuntu"}){
        org.json.JSONObject backup=SettingsBackup.validate(SettingsBackup.create(Map.of("fontFamily",font),Category.defaults(),Map.of()));
        SettingsBackup.restore(backup,preferences,new MemoryPreferences());
        assertEquals(font,FontChoice.selected(preferences));
    }
 }
 @Test public void excessiveDimmingRejected()throws Exception{try{SettingsBackup.validate(SettingsBackup.create(Map.of("idlePercent",101),Category.defaults(),Map.of()));fail();}catch(org.json.JSONException expected){}}
}
