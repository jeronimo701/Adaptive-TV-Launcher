package app.adaptivetv.launcher;

import java.util.Locale;
import java.util.Arrays;
import java.util.List;

public final class Category {
    public static final Category CINEMA = new Category("cinema", "Онлайн-кинотеатры");
    public static final Category TV = new Category("tv", "Телевидение");
    public static final Category PLAYERS = new Category("players", "Видеоплееры");
    public static final Category YOUTUBE = new Category("youtube", "YouTube");
    public static final Category APPS = new Category("apps", "Приложения");
    public static final Category SYSTEM = new Category("system", "Система");
    public static final Category INBOX = new Category("inbox", "NEW");
    public final String id;
    public final String title;
    public Category(String id, String title) { this.id = id; this.title = title; }
    public static List<Category> defaults() { return Arrays.asList(CINEMA, TV, PLAYERS, YOUTUBE); }
    @Override public boolean equals(Object other) { return other instanceof Category && id.equals(((Category) other).id); }
    @Override public int hashCode() { return id.hashCode(); }

    public static Category guess(String packageName, String label) {
        String value = (packageName + " " + label).toLowerCase(Locale.ROOT);
        if (contains(value, "smarttube", "youtube", "smartyoutubetv")) return YOUTUBE;
        if (contains(value, "lampa", "kinopoisk", "кинопоиск", "wink", "ru.ivi", "okko", "netflix", "hdvideobox", "filmix") || label.equalsIgnoreCase("ivi") || label.equalsIgnoreCase("иви")) return CINEMA;
        if (contains(value, "iptv", "televizo", "tivimate", "ottplay", "ott.navigator", "ott_nav", "limehd", "лайм", "tvirl")) return TV;
        if (contains(value, "mpv", "videolan", "vlc", "mxtech", "vimu", "app.neon.player", "nova.video", "kodi", "justplayer")) return PLAYERS;
        return INBOX;
    }

    private static boolean contains(String value, String... terms) {
        for (String term : terms) if (value.contains(term)) return true;
        return false;
    }
}

