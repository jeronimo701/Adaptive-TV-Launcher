package app.adaptivetv.launcher;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Search protocol and response formats ported from NeonPlayer/NetworkClients.kt. */
public final class TorrentClient {
    public static final class Hit {
        public final String title, link, tracker;
        public final long size;
        public final int seeds;
        final TorrentInfo info;
        Hit(String title, String link, String tracker, long size, int seeds) {this(title,link,tracker,size,seeds,new JSONObject());}
        Hit(String title, String link, String tracker, long size, int seeds,JSONObject metadata) { this.title = title; this.link = link; this.tracker = tracker; this.size = size; this.seeds = seeds;this.info=new TorrentInfo(metadata,title); }
    }
    private volatile HttpURLConnection active;
    private volatile boolean cancelled;
    public void cancel() { cancelled = true; HttpURLConnection connection = active; if (connection != null) connection.disconnect(); }
    public List<Hit> search(String base, String key, String query, boolean jackett) throws Exception {
        String endpoint = jackett ? "/api/v2.0/indexers/all/results?query=" : "/api/v1.0/torrents?search=";
        HttpURLConnection connection = (HttpURLConnection) new URL(TorrentQuery.checkedBase(base) + endpoint + URLEncoder.encode(TorrentQuery.normalize(query), "UTF-8")).openConnection();
        active = connection;
        try {
            if (cancelled) throw new IOException("Поиск отменён");
            connection.setConnectTimeout(6000); connection.setReadTimeout(15000); connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "AdaptiveTV/0.6.6");
            if (!key.trim().isEmpty()) connection.setRequestProperty("X-Api-Key", key.trim());
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + (code == 401 || code == 403 ? " · проверьте адрес и API-ключ" : " · сервер не вернул результаты"));
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int count;
                while ((count = input.read(buffer)) != -1) {
                    if (cancelled || Thread.currentThread().isInterrupted()) throw new IOException("Поиск отменён");
                    if (output.size() + count > 8 * 1024 * 1024) throw new IOException("Ответ сервера слишком большой");
                    output.write(buffer, 0, count);
                }
                return parse(output.toString("UTF-8"));
            }
        } finally { active = null; connection.disconnect(); }
    }
    public static List<Hit> parse(String raw) throws JSONException, IOException {
        String text = raw.trim(); JSONArray array;
        if (text.startsWith("[")) array = new JSONArray(text);
        else { JSONObject object = new JSONObject(text); array = object.optJSONArray("Results"); if (array == null) array = object.optJSONArray("results"); }
        if (array == null) throw new IOException("Ответ не содержит результатов JacRed / Jackett");
        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.optJSONObject(i); if (row == null) continue;
            String title = row.optString("title", row.optString("Title"));
            String link = row.optString("magnet"); if (link.isEmpty()) link = row.optString("MagnetUri"); if (link.isEmpty()) link = row.optString("Link");
            if (title.isEmpty() || !(link.startsWith("magnet:?") || link.startsWith("https://") || link.startsWith("http://"))) continue;
            hits.add(new Hit(title, link, row.optString("tracker", row.optString("Tracker")), row.optLong("size", row.optLong("Size", -1)),TorrentInfo.seeds(row),row));
        }
        hits.sort(Comparator.comparingInt((Hit hit) -> hit.seeds).reversed());
        return new ArrayList<>(hits.subList(0, Math.min(500, hits.size())));
    }
}
