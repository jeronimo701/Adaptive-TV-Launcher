package app.adaptivetv.launcher;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class StoreDeviceTest {
    private Context context;
    private LauncherStore store;
    private final String name = "qa-store";
    @Before public void setup() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(name + ".db"); context.deleteSharedPreferences(name);
        store = new LauncherStore(context, name);
    }
    @After public void teardown() { store.close(); context.deleteDatabase(name + ".db"); context.deleteSharedPreferences(name); }

    @Test public void realSqliteWindowsAndResetMatchRating() {
        AppEntry app = new AppEntry("test.player", "Player", null); long now = System.currentTimeMillis();
        store.record(app.id, now - 31 * Ranking.DAY);
        store.record(app.id, now - 8 * Ranking.DAY);
        store.record(app.id, now - 7 * Ranking.DAY);
        store.record(app.id, now);
        store.statistics(app, now);
        assertEquals(3, app.month); assertEquals(2, app.week); assertEquals(7, app.score);
        store.assign(app, Category.PLAYERS); store.pin(Category.PLAYERS, app.id); store.resetStatistics();
        store.statistics(app, now); assertEquals(0, app.score); assertEquals(app.id, store.pin(Category.PLAYERS));
    }

    @Test public void newInstallsGoToNewAndDeletionPreservesApps() {
        AppEntry old = new AppEntry("test.old", "Old", null);
        AppEntry installed = new AppEntry("test.new", "New", null);
        store.reconcileInventory(Arrays.asList(old)); store.assign(old, Category.TV);
        store.reconcileInventory(Arrays.asList(old, installed));
        assertEquals(Category.TV.id, store.category(old)); assertEquals(Category.INBOX.id, store.category(installed));
        store.removeCategory(Category.TV, Arrays.asList(old, installed));
        assertEquals(Category.INBOX.id, store.category(old)); assertEquals(5, store.categories().size());
        assertFalse(store.categories().contains(Category.INBOX));
    }

    @Test public void renamePinAssignmentAndAppearanceSurviveReopen() {
        AppEntry app = new AppEntry("test.player", "Player", null);
        store.rename(Category.TV, "Мой эфир"); store.assign(app, Category.TV); store.pin(Category.TV, app.id); store.layout("quiet");
        store.close(); store = new LauncherStore(context, name);
        assertEquals("Мой эфир", store.categories().get(1).title); assertEquals(app.id, store.pin(Category.TV)); assertEquals("quiet", store.layout());
        store.assign(app, Category.PLAYERS); assertEquals("", store.pin(Category.TV));
        store.addCategory("Детям"); assertEquals(7, store.categories().size());
    }
    @Test public void importedAssignmentsSurviveADeviceWithDifferentInstalledApps() throws Exception {
        android.content.SharedPreferences search = context.getSharedPreferences("qa-source", Context.MODE_PRIVATE);
        try {
            AppEntry player = new AppEntry("qa.player", "Player", null);
            store.assign(player, Category.PLAYERS); store.pin(Category.PLAYERS, player.id);
            store.settings().edit().putInt("ui:tileWidth", 180).apply();
            String snapshot = SettingsBackup.create(store, search);
            store.removeCategory(Category.PLAYERS, Arrays.asList(player));
            store.reconcileInventory(java.util.Collections.emptyList());
            SettingsBackup.restore(SettingsBackup.validate(snapshot), store, search);
            store.reconcileInventory(Arrays.asList(player));
            assertEquals(Category.PLAYERS.id, store.category(player));
            assertEquals(player.id, store.pin(Category.PLAYERS));
            assertEquals(180, new UiTuning(store.settings()).tileWidth());
        } finally { context.deleteSharedPreferences("qa-source"); }
    }

    @Test public void clearingNewDoesNotAssignAppsAndSurvivesAReopen() {
        AppEntry seen = new AppEntry("qa.seen", "Seen", null);
        AppEntry other = new AppEntry("qa.following", "Following", null);
        store.reconcileInventory(Arrays.asList(seen, other));
        assertEquals(Arrays.asList(seen, other), store.newApps(Arrays.asList(seen, other)));

        store.markNewSeen(Arrays.asList(seen));
        store.close();
        store = new LauncherStore(context, name);
        store.reconcileInventory(Arrays.asList(seen, other));
        assertEquals(Arrays.asList(other), store.newApps(Arrays.asList(seen, other)));
        assertEquals(Category.INBOX.id, store.category(seen));

        store.markNewSeen(Arrays.asList(other));
        assertTrue(store.newApps(Arrays.asList(seen, other)).isEmpty());
        AppEntry installed = new AppEntry("qa.installed", "Installed", null);
        store.reconcileInventory(Arrays.asList(seen, other, installed));
        assertEquals(Arrays.asList(installed), store.newApps(Arrays.asList(seen, other, installed)));
        store.reconcileInventory(Arrays.asList(other, installed));
        store.reconcileInventory(Arrays.asList(seen, other, installed));
        assertEquals(Arrays.asList(seen, installed), store.newApps(Arrays.asList(seen, other, installed)));
    }    @Test public void freshInstallDefaultsToSpotlightButPreservesExistingLayout() {
        assertEquals("spotlight",store.layout());
        store.reconcileInventory(java.util.Collections.emptyList());
        store.close();store=new LauncherStore(context,name);
        assertEquals("spotlight",store.layout());
        store.layout("ribbons");
        store.close();store=new LauncherStore(context,name);
        assertEquals("ribbons",store.layout());
        store.settings().edit().remove("layout").putBoolean("inventoryReady",true).commit();
        store.close();store=new LauncherStore(context,name);
        assertEquals("quiet",store.layout());
    }

    @Test public void presetRestoresCanonicalIdWithoutInventingDeletedAssignments() {
        AppEntry cleared=new AppEntry("qa.cleared","Cleared",null);
        AppEntry retained=new AppEntry("qa.retained","Retained",null);
        store.assign(cleared,Category.TV);store.assign(retained,Category.TV);
        assertFalse(store.addCategoryPreset(Category.TV.id));
        store.removeCategory(Category.TV,Arrays.asList(cleared));
        assertEquals(Category.INBOX.id,store.category(cleared));
        assertEquals(Category.TV.id,store.category(retained));
        assertTrue(store.addCategoryPreset(Category.TV.id));
        assertFalse(store.addCategoryPreset(Category.TV.id));
        assertEquals(Category.INBOX.id,store.category(cleared));
        assertEquals(Category.TV.id,store.category(retained));
        assertEquals("Телевидение",store.categories().get(store.categories().size()-1).title);
        assertTrue(store.addCategory("Каналы для кухни"));
        assertFalse(store.addCategory(" КАНАЛЫ ДЛЯ КУХНИ "));
        assertTrue(store.addCategoryPreset("preset_apps"));
        store.close();store=new LauncherStore(context,name);
        assertTrue(store.categories().stream().anyMatch(c->c.id.equals("preset_apps")));
        assertTrue(store.categories().stream().anyMatch(c->c.title.equals("Каналы для кухни")&&c.id.matches("[a-f0-9-]{36}")));
    }
}
