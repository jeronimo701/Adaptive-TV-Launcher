package app.adaptivetv.launcher;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Port of NeonPlayer/TorrentQuery.kt, with no player or Kotlin runtime dependency. */
public final class TorrentQuery {
    private TorrentQuery() {}
    public static String normalize(String raw) {
        String value = raw.trim();
        if (value.length() < 2) throw new IllegalArgumentException("Введите хотя бы два символа");
        if (value.matches("(?i)kp[1-9][0-9]*|tt[0-9]{7,12}")) return value.toLowerCase(Locale.ROOT);
        if (!value.toLowerCase(Locale.ROOT).startsWith("http://") && !value.toLowerCase(Locale.ROOT).startsWith("https://")) return value;
        try {
            URI uri = new URI(value); String host = uri.getHost();
            if (host == null) throw new IllegalArgumentException("Проверьте ссылку");
            host = host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
            Matcher kp = Pattern.compile("^/(?:film|series)/([1-9][0-9]*)/?$").matcher(uri.getPath());
            if (host.equals("kinopoisk.ru") && kp.matches()) return "kp" + kp.group(1);
            Matcher imdb = Pattern.compile("^/title/(tt[0-9]{7,12})/?$", Pattern.CASE_INSENSITIVE).matcher(uri.getPath());
            if ((host.equals("imdb.com") || host.equals("m.imdb.com")) && imdb.matches()) return imdb.group(1).toLowerCase(Locale.ROOT);
        } catch (java.net.URISyntaxException e) { throw new IllegalArgumentException("Проверьте ссылку Кинопоиска или IMDb"); }
        throw new IllegalArgumentException("Введите название, код или ссылку на фильм Кинопоиска / IMDb");
    }
    public static String checkedBase(String raw) {
        try {
            URI uri = new URI(raw.trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) throw new IllegalArgumentException("Нужен адрес http(s)://сервер[:порт] без пароля, запроса и #");
            return raw.trim().replaceAll("/+$", "");
        } catch (java.net.URISyntaxException e) { throw new IllegalArgumentException("Некорректный адрес сервера"); }
    }
}
