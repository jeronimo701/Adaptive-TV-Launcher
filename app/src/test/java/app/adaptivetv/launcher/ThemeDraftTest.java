package app.adaptivetv.launcher;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ThemeDraftTest {
    @Test public void previewDoesNotMutateSavedValues(){Map<String,Object> saved=new HashMap<>();saved.put("themeId","deck");saved.put("iconEffect","solid");ThemeDraft draft=new ThemeDraft(saved);draft.preset("forest");draft.values.put("iconEffect","shimmer");assertEquals("deck",saved.get("themeId"));assertEquals("solid",saved.get("iconEffect"));assertEquals("forest",draft.palette().id);}
    @Test public void allPresetSamplesAreValidAndClearCustomColors()throws Exception{for(String id:ThemePalette.IDS){ThemeDraft draft=new ThemeDraft(Map.of("themeTextColor","#010101","themeAccentColor","#101010","iconBorderColor","#112233"));draft.preset(id);draft.validate();assertFalse(draft.values.containsKey("themeTextColor"));assertFalse(draft.values.containsKey("iconBorderColor"));assertEquals(id,draft.palette().id);}}
    @Test public void invalidContrastCanBePreviewedButNotApplied()throws Exception{ThemeDraft draft=new ThemeDraft(Map.of());draft.values.put("themeTextColor","#080808");assertEquals(0xff080808,draft.palette().ink);try{draft.validate();fail();}catch(org.json.JSONException expected){assertTrue(expected.getMessage().contains("читаемость"));}}
    @Test public void sampleUsesCurrentControlStyleAndCustomFrameColors(){ThemeDraft draft=new ThemeDraft(Map.of("controlStyle","deck","themeAccentColor","#00AAFF","iconBorderColor","#EE6600","iconGradientColor","#9922FF"));assertFalse(draft.palette().outline);assertEquals(0xff00aaff,draft.palette().accent);assertEquals(0xffee6600,draft.palette().border);assertEquals(0xff9922ff,draft.palette().secondary);}
}
