package app.adaptivetv.launcher;

import org.junit.Test;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;

public class RuntimeOptionsTest {
    @Test public void homeFocusUsesSavedIdAfterReorderAndFallsBackWhenMissing(){
        MemoryPreferences prefs=new MemoryPreferences();
        java.util.List<Category> moved=java.util.List.of(Category.PLAYERS,Category.CINEMA,Category.TV);
        assertEquals(0,RuntimeOptions.homeRow(prefs,moved));
        prefs.edit().putString("startCategory","tv").apply();
        assertEquals(2,RuntimeOptions.homeRow(prefs,moved));
        assertEquals(0,RuntimeOptions.homeRow(prefs,java.util.List.of(Category.CINEMA,Category.PLAYERS)));
    }
    @Test public void forcedInputModesIgnoreLastInputAndAutoFollowsIt(){assertTrue(RuntimeOptions.touch("touch",false));assertTrue(RuntimeOptions.touch("touch",true));assertFalse(RuntimeOptions.touch("tv",false));assertFalse(RuntimeOptions.touch("tv",true));assertTrue(RuntimeOptions.touch("auto",true));assertFalse(RuntimeOptions.touch("auto",false));}
    @Test public void inputModeSurvivesBackupAndRejectsUnknownValues()throws Exception{for(String mode:RuntimeOptions.INPUT_MODES){JSONObject doc=AdminConfig.edit(sample(),new JSONObject().put("action","options").put("inputMode",mode),Set.of());MemoryPreferences prefs=new MemoryPreferences();SettingsBackup.restore(doc,prefs,new MemoryPreferences());assertEquals(mode,prefs.getString("inputMode",""));}JSONObject doc=sample();doc.getJSONObject("launcher").put("inputMode","keyboard");try{SettingsBackup.validate(doc.toString());fail();}catch(JSONException expected){}}
    private JSONObject sample()throws Exception{return new JSONObject(SettingsBackup.create(Map.of(),Category.defaults(),Map.of()));}
    @Test public void behaviorSurvivesBrowserEditAndPortableRestore()throws Exception{JSONObject doc=AdminConfig.edit(sample(),new JSONObject().put("action","options").put("startCategory","youtube").put("wallpaperSource","bing").put("wallpaperAuto",true).put("wallpaperHours",12).put("vpnApp","com.wireguard.android").put("vpnMode","wireguard").put("vpnTunnel","TV").put("touchGestures",true).put("controlStyle","outline"),Set.of());MemoryPreferences prefs=new MemoryPreferences();SettingsBackup.restore(doc,prefs,new MemoryPreferences());assertEquals("youtube",prefs.getString("startCategory",""));assertEquals("TV",prefs.getString("vpnTunnel",""));assertTrue(prefs.getBoolean("wallpaperAuto",false));assertEquals(12,prefs.getInt("wallpaperHours",0));assertEquals(3,RuntimeOptions.initialRow(prefs,Category.defaults()));}
    @Test public void deletingInitialCategorySelectsExistingCategory()throws Exception{JSONObject doc=sample();doc.getJSONObject("launcher").put("startCategory","tv");doc=AdminConfig.edit(doc,new JSONObject().put("action","categoryDelete").put("category","tv"),Set.of());assertEquals("cinema",doc.getJSONObject("launcher").getString("startCategory"));}
    @Test public void exportAfterNativeCategoryChangeNormalizesMissingStart()throws Exception{String json=SettingsBackup.create(Map.of("startCategory","tv"),java.util.List.of(Category.PLAYERS),Map.of());assertEquals("players",SettingsBackup.validate(json).getJSONObject("launcher").getString("startCategory"));}
    @Test public void invalidOptionsAreRejectedBeforeWriting()throws Exception{for(Object[] field:new Object[][]{{"startCategory","missing"},{"wallpaperSource","http://localhost"},{"wallpaperHours",5},{"wallpaperHours",169},{"touchGestures","yes"},{"vpnApp","invalid/intent"},{"vpnMode","shell"},{"controlStyle","missing"}}){JSONObject doc=sample();doc.getJSONObject("launcher").put((String)field[0],field[1]);try{SettingsBackup.validate(doc.toString());fail();}catch(JSONException expected){}}}
    @Test public void wireguardCannotBeAssignedToArbitraryClient()throws Exception{JSONObject doc=sample();doc.getJSONObject("launcher").put("vpnApp","org.other").put("vpnMode","wireguard");try{SettingsBackup.validate(doc.toString());fail();}catch(JSONException expected){}}
    @Test public void privatePermissionsAndSetupFlagsNeverEnterSettingsCopy()throws Exception{String json=SettingsBackup.create(Map.of("homeAssist",true,"onboardingDone",true,"wallpaperStatus","private"),Category.defaults(),Map.of());assertFalse(json.contains("homeAssist"));assertFalse(json.contains("onboardingDone"));assertFalse(json.contains("wallpaperStatus"));}
    @Test public void insufficientColorContrastIsRejected()throws Exception{JSONObject doc=sample();doc.getJSONObject("launcher").put("themeSurfaceColor","#F2F1ED");try{SettingsBackup.validate(doc.toString());fail();}catch(JSONException expected){assertTrue(expected.getMessage().contains("читаемость"));}}
    @Test public void customLightPaletteCanBeSavedAtomically()throws Exception{JSONObject doc=sample();doc.getJSONObject("launcher").put("themeBackgroundColor","#FFFFFF").put("themeSurfaceColor","#FFFFFF").put("themeTextColor","#101010").put("themeMutedColor","#404040").put("themeAccentColor","#3030AA");MemoryPreferences prefs=new MemoryPreferences();SettingsBackup.restore(doc,prefs,new MemoryPreferences());ThemePalette theme=new ThemePalette(prefs);assertEquals(0xffffffff,theme.bg);assertEquals(0xff101010,theme.ink);}
    @Test public void photoOverlayKeepsTextReadableEvenOverWhiteOrBlackPhoto(){for(int ink:new int[]{0xfff2f1ed,0xff101010,0xff707070,0xff999999,0xff3030aa}){int overlay=ThemePalette.photoOverlay(ink,0),alpha=overlay>>>24,gray=(overlay&0xffffff)==0?255-alpha:alpha;int worst=0xff000000|(gray<<16)|(gray<<8)|gray;assertTrue(ThemePalette.contrast(ink,worst)>=4.5);assertTrue((ThemePalette.photoOverlay(ink,60)>>>24)>=alpha);}}
}
