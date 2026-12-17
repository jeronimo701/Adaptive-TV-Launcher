package app.adaptivetv.launcher;

import android.content.ComponentName;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Collections;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HiddenAppsStoreDeviceTest {
    @Test public void hiddenFlagPersistsWithoutChangingAssignmentPinOrRanking() {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "qa-hidden-" + UUID.randomUUID();
        AppEntry app = app("Launcher");
        AppEntry anotherComponent = app("Other");
        AppEntry settings = new AppEntry("@settings", "Android", null);
        long now = System.currentTimeMillis();
        try {
            try (LauncherStore store = new LauncherStore(context, name)) {
                store.reconcileInventory(Collections.singletonList(app));
                store.assign(app, Category.TV);
                store.pin(Category.TV, app.id);
                store.record(app.id, now);
                store.setHidden(app, true);
                store.setHidden(settings, true);
                assertTrue(store.isHidden(app));
                assertFalse(store.isHidden(anotherComponent));
                assertFalse(store.isHidden(settings));
            }
            try (LauncherStore store = new LauncherStore(context, name)) {
                AppEntry rediscovered = app("Launcher");
                store.reconcileInventory(Collections.singletonList(rediscovered));
                assertTrue(store.isHidden(rediscovered));
                assertEquals(Category.TV.id, store.category(rediscovered));
                store.setHidden(rediscovered, false);
                assertFalse(store.isHidden(rediscovered));
                assertEquals(Category.TV.id, store.category(rediscovered));
                assertEquals(app.id, store.pin(Category.TV));
                store.statistics(rediscovered, now);
                assertEquals(3, rediscovered.score);
                store.assign(rediscovered, Category.INBOX);
                assertEquals(1, store.newApps(Collections.singletonList(rediscovered)).size());
                store.setHidden(rediscovered, true);
                assertTrue(store.newApps(Collections.singletonList(rediscovered)).isEmpty());
                store.setHidden(rediscovered, false);
                assertEquals(1, store.newApps(Collections.singletonList(rediscovered)).size());
            }
        } finally {
            context.deleteDatabase(name + ".db");
            context.deleteSharedPreferences(name);
        }
    }

    private static AppEntry app(String suffix) {
        return new AppEntry("qa.hidden", "Fixture", new ComponentName("qa.hidden", "qa.hidden." + suffix));
    }
}
