package app.adaptivetv.launcher;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class RankingTest {
    @Test public void recentLaunchCountsInBothWindows() {
        long now = 40 * Ranking.DAY;
        assertEquals(4, Ranking.score(Arrays.asList(now, now - 8 * Ranking.DAY), now));
    }
    @Test public void expiredAndFutureEventsDoNotCount() {
        long now = 40 * Ranking.DAY;
        assertEquals(0, Ranking.score(Arrays.asList(now - 30 * Ranking.DAY - 1, now + 1), now));
    }
    @Test public void windowBoundariesAreInclusive() {
        long now = 40 * Ranking.DAY;
        assertEquals(4, Ranking.score(Arrays.asList(now - 7 * Ranking.DAY, now - 30 * Ranking.DAY), now));
    }
    @Test public void classifiesKnownTvAppsAndKeepsUnknownAppsAvailable() {
        assertEquals(Category.YOUTUBE, Category.guess("com.teamsmart.videomanager.tv", "SmartTube"));
        assertEquals(Category.TV, Category.guess("ar.tvplayer.tv", "TiviMate"));
        assertEquals(Category.PLAYERS, Category.guess("app.neon.player", "Neon Player"));
        assertEquals(Category.INBOX, Category.guess("my.custom.app", "Моё приложение"));
    }
    @Test public void renamingDoesNotChangeCategoryIdentity() { assertEquals(Category.TV, new Category("tv", "Эфир")); }
}
