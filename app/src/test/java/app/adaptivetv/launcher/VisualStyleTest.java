package app.adaptivetv.launcher;

import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import java.util.Map;
import java.util.Set;
import static org.junit.Assert.*;

public class VisualStyleTest {
    private JSONObject sample() throws Exception { return new JSONObject(SettingsBackup.create(Map.of(),Category.defaults(),Map.of())); }
    @Test public void browserAppearanceSurvivesTransferToAnotherDevice() throws Exception {
        JSONObject root=sample(), ui=new JSONObject();
        for(int i=0;i<UiTuning.KEYS.length;i++) ui.put(UiTuning.KEYS[i],UiTuning.DEFAULT[i]);
        root=AdminConfig.edit(root,new JSONObject().put("action","appearance").put("layout","ribbons").put("searchVisible",false)
                .put("background","aurora").put("backgroundDim",35).put("motion","off").put("ui",ui),Set.of());
        MemoryPreferences prefs=new MemoryPreferences(); SettingsBackup.restore(root,prefs,new MemoryPreferences());
        VisualStyle style=new VisualStyle(prefs);
        assertEquals("aurora",style.background); assertEquals(35,style.dim); assertEquals("off",style.motion);
    }
    @Test public void oldBackupResetsNewOptionsToDefaultsInsteadOfKeepingDeviceValues() throws Exception {
        JSONObject root=sample(),launcher=root.getJSONObject("launcher");
        launcher.remove("background"); launcher.remove("backgroundDim"); launcher.remove("motion");
        MemoryPreferences prefs=new MemoryPreferences();prefs.edit().putString("background","dusk").putInt("backgroundDim",60).putString("motion","smooth").apply();
        SettingsBackup.restore(root,prefs,new MemoryPreferences()); VisualStyle style=new VisualStyle(prefs);
        assertEquals("charcoal",style.background);assertEquals(0,style.dim);assertEquals("short",style.motion);
    }
    @Test public void invalidAppearanceIsRejectedBeforeOverwritingPreferences() throws Exception {
        for(Object[] field:new Object[][]{{"background","https://example.com/image.jpg"},{"motion","fast"},{"backgroundDim",61},{"backgroundDim",20.5},{"backgroundDim",-1}}) {
            JSONObject root=sample();root.getJSONObject("launcher").put((String)field[0],field[1]);
            MemoryPreferences prefs=new MemoryPreferences();prefs.edit().putString("background","ocean").apply();
            try {SettingsBackup.restore(root,prefs,new MemoryPreferences());fail();}catch(JSONException expected){assertEquals(Map.of("background","ocean"),prefs.getAll());}
        }
    }
    @Test public void systemAnimationSwitchOverridesEveryUserMode() {
        for(String mode:VisualStyle.MOTIONS) assertEquals(0,VisualStyle.duration(mode,false));
        assertEquals(0,VisualStyle.duration("off",true));
        assertTrue(VisualStyle.duration("short",true)<VisualStyle.duration("smooth",true));
    }
}
