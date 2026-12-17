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
    private static final Category MUSIC_PRESET = new Category("preset_music", "Музыка");
    private static final Category GAMES_PRESET = new Category("preset_games", "Игры");
    // The legacy "apps" ID is retired by CategoryMigration. Keep the optional new preset distinct.
    private static final Category APPS_PRESET = new Category("preset_apps", "Приложения");
    static List<Category> presets() {
        return Arrays.asList(CINEMA, TV, PLAYERS, YOUTUBE, MUSIC_PRESET, GAMES_PRESET, APPS_PRESET);
    }
    static boolean nameExists(List<Category> categories, String title) {
        for (Category category : categories) if (category.title.trim().equalsIgnoreCase(title.trim())) return true;
        return false;
    }
    static List<Category> availablePresets(List<Category> categories) {
        List<Category> choices = new java.util.ArrayList<>();
        for (Category preset : presets()) {
            if (!categories.contains(preset) && !nameExists(categories,preset.title)) choices.add(preset);
        }
        return choices;
    }
    static int indexOfId(List<Category> list,String id) {
        for(int i=0;i<list.size();i++) if(list.get(i).id.equals(id))return i;
        return -1;
    }
    static boolean canMove(List<Category> list,String id,int step) {
        if(step!=1&&step!=-1)return false;
        int from=indexOfId(list,id),to=from+step;
        return from>=0&&to>=0&&to<list.size();
    }
    static boolean moveAdjacent(List<Category> list,String id,int step) {
        if(!canMove(list,id,step))return false;
        int from=indexOfId(list,id);
        java.util.Collections.swap(list,from,from+step);
        return true;
    }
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

