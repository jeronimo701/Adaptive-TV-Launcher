package app.adaptivetv.launcher;
import org.junit.Test;
import java.util.Set;
import static org.junit.Assert.*;
public class HomeAssistPolicyTest {
    private final Set<String> homes=Set.of("org.home/org.home.Main");
    @Test public void exactHomeWindowMayTriggerOnce(){assertTrue(HomeAssistPolicy.launch(true,homes,"org.home","org.home.Main",10000,0));}
    @Test public void settingsWindowInSamePackageIsIgnored(){assertFalse(HomeAssistPolicy.launch(true,homes,"org.home","org.home.Settings",10000,0));}
    @Test public void disabledModeNeverLaunches(){assertFalse(HomeAssistPolicy.launch(false,homes,"org.home","org.home.Main",10000,0));}
    @Test public void rapidEventsDoNotCreateLoop(){assertFalse(HomeAssistPolicy.launch(true,homes,"org.home","org.home.Main",10000,8000));assertTrue(HomeAssistPolicy.launch(true,homes,"org.home","org.home.Main",11000,8000));}
    @Test public void missingMetadataAndReversedClockAreIgnored(){assertFalse(HomeAssistPolicy.launch(true,homes,null,null,10000,0));assertFalse(HomeAssistPolicy.launch(true,homes,"org.home","org.home.Main",1000,8000));}
    @Test public void shortActivityNameIsCanonicalized(){assertTrue(HomeAssistPolicy.launch(true,homes,"org.home",".Main",10000,0));}
}
