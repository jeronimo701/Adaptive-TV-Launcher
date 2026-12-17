package app.adaptivetv.launcher;

import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;

public class ThemePaletteTest {
    private JSONObject sample()throws Exception{return new JSONObject(SettingsBackup.create(Map.of(),Category.defaults(),Map.of()));}
    private JSONObject edit(JSONObject root,String id,String effect)throws Exception{
        JSONObject ui=new JSONObject();for(int i=0;i<UiTuning.KEYS.length;i++)ui.put(UiTuning.KEYS[i],UiTuning.DEFAULT[i]);
        return AdminConfig.edit(root,new JSONObject().put("action","appearance").put("layout","quiet").put("searchVisible",true).put("ui",ui).put("themeId",id).put("iconEffect",effect).put("iconBorderColor","#1234AB").put("iconGradientColor","#FEDC98").put("iconSpeed",8).put("shadow",0),Set.of());
    }
    @Test public void allPresetsAndEffectsRoundTripThroughBrowserAndBackup()throws Exception{
        for(String id:ThemePalette.IDS)for(String effect:ThemePalette.EFFECTS){JSONObject root=edit(sample(),id,effect);MemoryPreferences prefs=new MemoryPreferences();SettingsBackup.restore(root,prefs,new MemoryPreferences());ThemePalette theme=new ThemePalette(prefs);assertEquals(id,theme.id);assertEquals(effect,theme.effect);assertEquals(0xff1234ab,theme.border);assertEquals(0xfffedc98,theme.secondary);assertEquals(8,theme.speed);assertEquals(0,theme.shadow);}
    }
    @Test public void oldBackupsUseNewDefaultsWithoutOverwritingTheirChosenLayout()throws Exception{
        JSONObject root=sample(),prefs=root.getJSONObject("launcher");for(String key:ThemePalette.KEYS)prefs.remove(key);prefs.put("layout","spotlight");
        MemoryPreferences target=new MemoryPreferences();target.edit().putString("themeId","sakura").putString("iconEffect","rainbow").apply();SettingsBackup.restore(root,target,new MemoryPreferences());ThemePalette theme=new ThemePalette(target);assertEquals("deck",theme.id);assertEquals("solid",theme.effect);assertEquals("spotlight",target.getString("layout",""));
    }
    @Test public void newConfigurationUsesSpotlightAndDeck()throws Exception{JSONObject prefs=sample().getJSONObject("launcher");assertEquals("spotlight",prefs.getString("layout"));assertEquals("deck",prefs.getString("themeId"));assertEquals("solid",prefs.getString("iconEffect"));}
    @Test public void invalidThemeSettingsNeverOverwriteDevicePreferences()throws Exception{
        for(Object[] field:new Object[][]{{"themeId","missing"},{"iconEffect","backgroundRainbow"},{"iconBorderColor","#abc"},{"iconGradientColor","url(secret)"},{"shadow",25},{"shadow",-1},{"iconSpeed",1},{"iconSpeed",13},{"iconSpeed",2.5}}){JSONObject root=sample();root.getJSONObject("launcher").put((String)field[0],field[1]);MemoryPreferences target=new MemoryPreferences();target.edit().putString("layout","ribbons").apply();try{SettingsBackup.restore(root,target,new MemoryPreferences());fail();}catch(JSONException expected){assertEquals(Map.of("layout","ribbons"),target.getAll());}}
    }
    @Test public void amoledKeepsTrueBlackBackgroundAndVisibleSurfaceOutline(){MemoryPreferences prefs=new MemoryPreferences();prefs.edit().putString("themeId","amoled").apply();ThemePalette theme=new ThemePalette(prefs);assertEquals(0xff000000,theme.bg);assertNotEquals(theme.bg,theme.line);assertNotEquals(theme.bg,theme.ink);}
    @Test public void emptyFrameColorUsesPresetAndAnimationIsOptIn(){MemoryPreferences prefs=new MemoryPreferences();ThemePalette theme=new ThemePalette(prefs);assertEquals(theme.accent,theme.border);assertFalse(theme.animated());prefs.edit().putString("iconEffect","rainbow").apply();assertTrue(new ThemePalette(prefs).animated());}
}
