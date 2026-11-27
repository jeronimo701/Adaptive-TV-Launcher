package app.adaptivetv.launcher;
import org.junit.Test;
import static org.junit.Assert.*;
public class TorrentQueryTest {
    @Test public void convertsFilmLinksAndPreservesOrdinaryNames() {
        assertEquals("kp123", TorrentQuery.normalize("https://www.kinopoisk.ru/film/123/?foo=bar"));
        assertEquals("tt1234567", TorrentQuery.normalize("https://imdb.com/title/tt1234567/"));
        assertEquals("Фильм 2026", TorrentQuery.normalize("  Фильм 2026  "));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsUnrelatedUrl() { TorrentQuery.normalize("https://example.com/film/123"); }
    @Test(expected=IllegalArgumentException.class) public void rejectsCredentialsInServerUrl() { TorrentQuery.checkedBase("https://user:password@example.com"); }
    @Test public void preservesLocalServerAndPath() { assertEquals("http://192.168.1.10:9117/jackett", TorrentQuery.checkedBase("http://192.168.1.10:9117/jackett/")); }
}
