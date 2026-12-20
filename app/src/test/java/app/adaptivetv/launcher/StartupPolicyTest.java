package app.adaptivetv.launcher;

import org.junit.Test;
import static org.junit.Assert.*;

public class StartupPolicyTest {
    @Test public void bothTargetsRunOnlyForNewBootAndReadyHome() {
        for (String target : new String[]{"app:test/.Main", "input:vendor/.HDMI/HDMI1001"}) {
            assertTrue(StartupPolicy.shouldLaunch(target, 10, 9, true));
            assertFalse(StartupPolicy.shouldLaunch(target, 10, 10, true));
            assertFalse(StartupPolicy.shouldLaunch(target, 10, 9, false));
            assertFalse(StartupPolicy.shouldLaunch(target, -1, 9, true));
        }
    }

    @Test public void disabledOrMalformedPreferencesDoNothing() {
        for (String target : new String[]{null, "", "app:", "input:", "other:thing"}) {
            assertFalse(StartupPolicy.shouldLaunch(target, 10, 9, true));
        }
    }
}
