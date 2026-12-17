package app.adaptivetv.launcher;

import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import org.junit.Test;
import static org.junit.Assert.*;

public class TvSourcesTest {
    @Test public void physicalInputsAndTunerAreSupportedWithoutGuessingPorts() {
        assertTrue(TvSources.supportedType(TvInputInfo.TYPE_HDMI));
        assertTrue(TvSources.supportedType(TvInputInfo.TYPE_COMPOSITE));
        assertTrue(TvSources.supportedType(TvInputInfo.TYPE_TUNER));
        assertFalse(TvSources.supportedType(-1));
        assertFalse(TvSources.supportedType(TvInputInfo.TYPE_OTHER));
    }

    @Test public void actualPortIdAndLabelArePreserved() {
        TvSources.Input input = new TvSources.Input("oem/real-port", "Консоль",
                TvInputManager.INPUT_STATE_CONNECTED, TvInputInfo.TYPE_HDMI, true);
        assertEquals("oem/real-port", input.id());
        assertEquals("Консоль", input.label());
        assertEquals("HDMI · Подключён", input.description());
        assertTrue(input.passthrough());
    }

    @Test public void unknownAndInactiveStatusesRemainDistinct() {
        assertEquals("AV", new TvSources.Input("av", "AV", -1, TvInputInfo.TYPE_COMPOSITE, true).description());
        assertEquals("HDMI · Не подключён", new TvSources.Input("h1", "HDMI 1", TvInputManager.INPUT_STATE_DISCONNECTED, TvInputInfo.TYPE_HDMI, true).description());
        assertEquals("HDMI · Ожидание", new TvSources.Input("h2", "HDMI 2", TvInputManager.INPUT_STATE_CONNECTED_STANDBY, TvInputInfo.TYPE_HDMI, true).description());
    }
}