package app.adaptivetv.launcher;

import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class SettingsBackupTest {
    private String sample() throws Exception {
        Map<String, Object> launcher = new HashMap<>();
        launcher.put("layout", "ribbons"); launcher.put("category:org.example.player", "tv"); launcher.put("pin:tv", "org.example.player"); launcher.put("ui:tileWidth", 180); launcher.put("searchVisible", false);
        launcher.put("inventory", new java.util.HashSet<>(Arrays.asList("org.example.player"))); launcher.put("inventoryReady", true);
        return SettingsBackup.create(launcher, Arrays.asList(new Category("tv", "Мой эфир"), Category.PLAYERS), Map.of("base", "http://192.168.1.2:9117", "key", "qa-key", "jackett", true));
    }
    @Test public void roundTripCopiesPortableSettingsAndRetainsDeviceInventory() throws Exception {
        String json = sample(); assertFalse(json.contains("inventory"));
        MemoryPreferences target = new MemoryPreferences(), source = new MemoryPreferences();
        target.edit().putString("device-local", "keep").putBoolean("inventoryReady", true).putString("layout", "quiet").putInt("ui:spacing", 20).apply();
        SettingsBackup.restore(SettingsBackup.validate(json), target, source);
        assertEquals("ribbons", target.getString("layout", "")); assertEquals(180, target.getInt("ui:tileWidth", 0));
        assertEquals(UiTuning.DEFAULT[5], target.getInt("ui:spacing", -1)); assertEquals("keep", target.getString("device-local", "")); assertTrue(target.getBoolean("inventoryReady", false));
        assertEquals("tv", target.getString("category:org.example.player", "")); assertEquals("org.example.player", target.getString("pin:tv", ""));
        assertEquals("qa-key", source.getString("key", "")); assertTrue(source.getBoolean("jackett", false));
        assertTrue(target.getStringSet("restoredAssignments", java.util.Collections.emptySet()).contains("org.example.player"));
    }
    @Test public void sourceWriteFailureRollsBackBothPreferenceFiles() throws Exception {
        MemoryPreferences target = new MemoryPreferences(), source = new MemoryPreferences();
        target.edit().putString("layout", "quiet").putInt("ui:spacing", 8).apply(); source.edit().putString("base", "https://example.com").apply();
        Map<String, ?> before = target.getAll(), beforeSource = source.getAll(); source.failNextCommit = true;
        try { SettingsBackup.restore(SettingsBackup.validate(sample()), target, source); fail("Expected disk failure"); }
        catch (IOException expected) { assertEquals(before, target.getAll()); assertEquals(beforeSource, source.getAll()); }
    }
    @Test public void invalidSizesAreRejectedBeforeAnyWrite() throws Exception {
        JSONObject root = new JSONObject(sample()); root.getJSONObject("launcher").put("ui:columnPercent", 99);
        MemoryPreferences target = new MemoryPreferences(); target.edit().putString("layout", "quiet").apply();
        try { SettingsBackup.restore(root, target, new MemoryPreferences()); fail("Expected validation failure"); }
        catch (JSONException expected) { assertEquals(Map.of("layout", "quiet"), target.getAll()); }
    }
    @Test(expected=JSONException.class) public void unknownFormatIsRejected() throws Exception { SettingsBackup.validate(new JSONObject(sample()).put("version", 99).toString()); }
    @Test(expected=JSONException.class) public void unknownDeviceSpecificFieldsCannotBeImported() throws Exception {
        JSONObject root = new JSONObject(sample()); root.getJSONObject("launcher").put("inventoryReady", true); SettingsBackup.validate(root.toString());
    }
    @Test public void removedCategoryReferencesExportIntoNew() throws Exception {
        String json = SettingsBackup.create(Map.of("category:org.old.app", "deleted"), Category.defaults(), Map.of());
        assertEquals("inbox", SettingsBackup.validate(json).getJSONObject("launcher").getString("category:org.old.app"));
    }
    @Test(expected=IOException.class) public void oversizedInputIsRejected() throws Exception { SettingsBackup.read(new ByteArrayInputStream(new byte[SettingsBackup.LIMIT + 1])); }
    @Test public void unicodeNamesAndTextSurviveFileRead() throws Exception {
        String json = sample(); assertEquals(json, SettingsBackup.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
    }
    @Test(expected=JSONException.class) public void deeplyNestedBodyIsRejectedBeforeParsing() throws Exception { SettingsBackup.validate("[".repeat(10000) + "0" + "]".repeat(10000)); }
    @Test(expected=JSONException.class) public void deeplyNestedCategoryStringIsRejectedBeforeParsing() throws Exception {
        JSONObject root = new JSONObject(sample()); root.getJSONObject("launcher").put("categories", "[".repeat(10000) + "0" + "]".repeat(10000)); SettingsBackup.validate(root.toString());
    }
}
