package app.adaptivetv.launcher;

import org.junit.Test;
import org.json.JSONException;
import static org.junit.Assert.*;

public class ScenarioTest {
    static Scenario scenario(String steps) throws Exception { return Scenario.parse("[{\"id\":\"test\",\"name\":\"Test\",\"steps\":"+steps+"}]").get(0); }
    @Test public void parsesConfiguredVpnWorkflow() throws Exception { assertEquals(4,scenario("[{\"type\":\"app\",\"app\":\"org.vpn.client\"},{\"type\":\"delay\",\"ms\":3000},{\"type\":\"vpn\",\"ms\":30000},{\"type\":\"target\"}]").steps.size()); }
    @Test(expected=JSONException.class) public void shellActionsCannotBeImported() throws Exception { scenario("[{\"type\":\"shell\",\"command\":\"anything\"},{\"type\":\"target\"}]"); }
    @Test(expected=JSONException.class) public void targetMustBeLast() throws Exception { scenario("[{\"type\":\"target\"},{\"type\":\"delay\",\"ms\":10}]"); }
    @Test(expected=JSONException.class) public void missingTargetIsRejected() throws Exception { scenario("[{\"type\":\"delay\",\"ms\":10}]"); }
    @Test(expected=JSONException.class) public void arbitraryUriIsNotAnApp() throws Exception { scenario("[{\"type\":\"app\",\"app\":\"intent://anything\"},{\"type\":\"target\"}]"); }
    @Test(expected=JSONException.class) public void hugeWaitIsRejected() throws Exception { scenario("[{\"type\":\"delay\",\"ms\":60001},{\"type\":\"target\"}]"); }
    @Test(expected=JSONException.class) public void duplicateScenarioIdsAreRejected() throws Exception { Scenario.parse("[{\"id\":\"same\",\"name\":\"A\",\"steps\":[{\"type\":\"target\"}]},{\"id\":\"same\",\"name\":\"B\",\"steps\":[{\"type\":\"target\"}]}]"); }
}
