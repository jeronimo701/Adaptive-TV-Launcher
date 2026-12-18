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
    public static final class SearchResult {
        public final List<Hit> hits;
        public final boolean switchedToJackett;
        SearchResult(List<Hit> hits, boolean switchedToJackett) {
            this.hits = hits; this.switchedToJackett = switchedToJackett;
        }
    }
    private static final class IncompatibleEndpoint extends IOException {
        IncompatibleEndpoint(String message) { super(message); }
    }
    public SearchResult searchWithFallback(String base, String key, String query, boolean jackett,
                                           java.util.function.BooleanSupplier current) throws Exception {
        try {
            return new SearchResult(search(base, key, query, jackett), false);
        } catch (IncompatibleEndpoint error) {
            if (jackett || cancelled || Thread.currentThread().isInterrupted() || !current.getAsBoolean()) throw error;
            return new SearchResult(search(base, key, query, true), true);
        }
    }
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
            if (!jackett && (code == 404 || code == 405 || code == 410 || code == 415 || code == 501))
                throw new IncompatibleEndpoint("HTTP " + code);
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + (code == 401 || code == 403 ? " · проверьте адрес и API-ключ" : " · сервер не вернул результаты"));
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int count;
                while ((count = input.read(buffer)) != -1) {
                    if (cancelled || Thread.currentThread().isInterrupted()) throw new IOException("Поиск отменён");
                    if (output.size() + count > 8 * 1024 * 1024) throw new IOException("Ответ сервера слишком большой");
                    output.write(buffer, 0, count);
                }
                String body = output.toString("UTF-8");
                try {
                    return parseResponse(body, jackett);
                } catch (JSONException | IncompatibleEndpoint invalid) {
                    throw new IncompatibleEndpoint("Источник вернул неподходящий формат ответа");
                }
            }
        } finally { active = null; connection.disconnect(); }
    }
    private static boolean hasResponseError(JSONObject object, String key) {
        Object value = object.opt(key);
        if (value == null || value == JSONObject.NULL || Boolean.FALSE.equals(value)) return false;
        if (value instanceof JSONArray) return ((JSONArray) value).length() != 0;
        if (value instanceof JSONObject) return ((JSONObject) value).length() != 0;
        return !value.toString().trim().isEmpty();
    }
    public static List<Hit> parse(String raw) throws JSONException, IOException {
        return parseResponse(raw, false);
    }
    private static List<Hit> parseResponse(String raw, boolean jackett) throws JSONException, IOException {
        String text = raw.trim(); JSONArray array;
        if (text.startsWith("\uFEFF")) text = text.substring(1).trim();
        org.json.JSONTokener tokener = new org.json.JSONTokener(text);
        Object decoded = tokener.nextValue();
        if (tokener.nextClean() != 0) throw new IncompatibleEndpoint("Лишние данные в ответе");
        if (!jackett && decoded instanceof JSONArray) array = (JSONArray) decoded;
        else if (decoded instanceof JSONObject) {
            JSONObject object = (JSONObject) decoded;
            array = object.optJSONArray("Results");
            if (array == null) array = object.optJSONArray("results");
            if (array != null && array.length() == 0 &&
                    (!object.optBoolean("success", true) || hasResponseError(object, "Error")
                     || hasResponseError(object, "error") || hasResponseError(object, "Errors")
                     || hasResponseError(object, "errors"))) {
                throw new IOException("Источник сообщил об ошибке");
            }
        } else array = null;
        if (array == null) throw new IncompatibleEndpoint("Источник не вернул список результатов");
        if (array.length() != 0) {
            boolean knownRow = false;
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                if (row != null && (row.has("title") || row.has("Title"))
                     && (row.has("magnet") || row.has("MagnetUri") || row.has("Link"))) {
                    knownRow = true; break;
                }
            }
            if (!knownRow) throw new IncompatibleEndpoint("Источник вернул неизвестные поля результатов");
        }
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
