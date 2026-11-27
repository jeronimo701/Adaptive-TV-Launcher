package app.adaptivetv.launcher;

import org.junit.Test;
import static org.junit.Assert.*;

public class HomeSupportTest {
    @Test public void alreadyAssignedDoesNotRequestAgain() { assertEquals(HomeSupport.Route.ALREADY_HOME, HomeSupport.route(true, true, true, true)); }
    @Test public void requestsRoleOnlyWhenAvailable() { assertEquals(HomeSupport.Route.REQUEST_ROLE, HomeSupport.route(false, true, true, true)); }
    @Test public void usesHomeSettingsWithoutRoleSupport() { assertEquals(HomeSupport.Route.HOME_SETTINGS, HomeSupport.route(false, false, true, true)); }
    @Test public void fallsBackToGeneralSettings() { assertEquals(HomeSupport.Route.GENERAL_SETTINGS, HomeSupport.route(false, false, false, true)); }
    @Test public void handlesFirmwareWithNoAvailableRoute() { assertEquals(HomeSupport.Route.UNAVAILABLE, HomeSupport.route(false, false, false, false)); }
    @Test public void roleGrantAloneIsNotReportedAsSuccessfulHomeAssignment() {
        assertTrue(HomeSupport.status(false, true, true).contains("требует уточнения"));
        assertEquals("Adaptive TV назначен домашним экраном", HomeSupport.status(true, true, true));
    }
}
