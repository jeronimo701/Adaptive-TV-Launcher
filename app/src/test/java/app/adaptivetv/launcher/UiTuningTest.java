package app.adaptivetv.launcher;
import org.junit.Test;
import static org.junit.Assert.*;
public class UiTuningTest {
    @Test public void largeTextKeepsRowsAndTilesReadable() {
        UiTuning ui = new UiTuning(); ui.values[0] = 130;
        assertTrue(ui.rowHeight(false) >= 78); assertTrue(ui.rowHeight(true) >= 98); assertTrue(ui.tileHeight() >= 57);
    }
    @Test public void invalidStoredSizesAreClamped() {
        MemoryPreferences prefs = new MemoryPreferences(); prefs.edit().putInt("ui:columnPercent", 90).putInt("ui:rowHeight", 1).apply();
        UiTuning ui = new UiTuning(prefs); assertEquals(.55f, ui.columnRatio(), .001f); assertTrue(ui.rowHeight(false) >= 60);
    }
}
