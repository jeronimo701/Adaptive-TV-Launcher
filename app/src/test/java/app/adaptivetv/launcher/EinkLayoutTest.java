package app.adaptivetv.launcher;
import org.junit.Test;
import java.util.Map;
import static org.junit.Assert.*;
public class EinkLayoutTest {
    @Test public void paperPresetHasGraySurfacesDarkTextAndDistinctContrast()throws Exception{ThemeDraft draft=new ThemeDraft(Map.of("themeId","deck","iconEffect","rainbow","shadow",12));draft.preset("eink");draft.validate();ThemePalette theme=draft.palette();assertEquals(0xffdadada,theme.bg);assertEquals(0xff1b1b1b,theme.ink);assertEquals("solid",theme.effect);assertEquals(0,theme.shadow);assertTrue(ThemePalette.contrast(theme.ink,theme.bg)>10);assertTrue(ThemePalette.contrast(theme.accent,theme.panel)>3);}
    @Test public void newLayoutAndPaperPresetSurviveBackup()throws Exception{String json=SettingsBackup.create(Map.of("layout","split","themeId","eink"),Category.defaults(),Map.of());org.json.JSONObject doc=SettingsBackup.validate(json);assertEquals("split",doc.getJSONObject("launcher").getString("layout"));assertEquals("eink",doc.getJSONObject("launcher").getString("themeId"));}
}
