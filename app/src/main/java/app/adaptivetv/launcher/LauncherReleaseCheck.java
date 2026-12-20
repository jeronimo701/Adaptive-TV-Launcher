package app.adaptivetv.launcher;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Public stable release metadata; remote strings cannot select another repository. */
final class LauncherReleaseCheck {
    private static final String REPO = "/jeronimo701/Adaptive-TV-Launcher";
    private static final URI LATEST = URI.create("https://api.github.com/repos" + REPO + "/releases/latest");
    private static final Pattern TAG = Pattern.compile("v?([0-9]{1,6})[.]([0-9]{1,6})[.]([0-9]{1,6})");
    private static final Pattern SHA = Pattern.compile("sha256:[0-9a-f]{64}");
    private static final long MAX_APK = 80L * 1024 * 1024;
    private static final int MAX_API = 512 * 1024;

    record Release(String version, URI url, long size, String digest, boolean reinstall) {}

    static Release check(String installedVersion) throws Exception {
        long deadline = deadline(25);
        HttpURLConnection c = connect(LATEST, false, deadline);
        try (InputStream input = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            transfer(input, (b,n) -> out.write(b,0,n), MAX_API, -1, deadline, null);
            return parseLatest(out.toString(StandardCharsets.UTF_8.name()), installedVersion);
        } finally { c.disconnect(); }
    }

    static Release parseLatest(String body, String installedVersion) throws JSONException, IOException {
        JSONObject release = new JSONObject(body);
        if (!release.has("draft") || !release.has("prerelease"))
            throw new IOException("Некорректный ответ GitHub.");
        if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true)) return null;
        String tag = release.optString("tag_name", "");
        String version = normalized(tag);
        String current = normalized(installedVersion);
        if (version == null || current == null) throw new IOException("Не удалось сравнить версии.");
        int comparison=compareVersions(version,current);
        if (comparison < 0) return null;
        JSONArray assets = release.optJSONArray("assets");
        Release result = null;
        if (assets != null) for (int i=0; i<assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null || !"uploaded".equals(asset.optString("state"))) continue;
            String name = asset.optString("name");
            if (!name.equals("Adaptive-TV-Launcher-" + version + ".apk")) continue;
            URI expected = URI.create("https://github.com" + REPO + "/releases/download/" + tag + "/" + name);
            if (!expected.toString().equals(asset.optString("browser_download_url"))) continue;
            long size = asset.optLong("size", -1);
            if (size <= 0 || size > MAX_APK) continue;
            String digest = asset.isNull("digest") ? "" : asset.optString("digest");
            if (!digest.isEmpty() && !SHA.matcher(digest).matches()) continue;
            if (result != null) throw new IOException("В релизе найдено несколько одинаковых APK.");
            result = new Release(version, expected, size, digest, comparison==0);
        }
        if (result == null) throw new IOException("У новой версии нет подходящего APK.");
        return result;
    }

    static String normalized(String value) {
        if (value == null) return null;
        Matcher m = TAG.matcher(value);
        return m.matches() ? Integer.parseInt(m.group(1)) + "." + Integer.parseInt(m.group(2))
                + "." + Integer.parseInt(m.group(3)) : null;
    }

    static boolean versionAllowed(long installedCode, String installed, long candidateCode,
                                  String candidate, boolean allowReinstall) {
        if (installed==null || candidate==null || candidateCode<installedCode || compareVersions(candidate,installed)<0)
            return false;
        return candidateCode>installedCode || (allowReinstall && installed.equals(candidate));
    }

    private static int compareVersions(String a, String b) {
        String[] x = a.split("[.]"), y = b.split("[.]");
        for (int i=0; i<3; i++) {
            int diff = Integer.compare(Integer.parseInt(x[i]), Integer.parseInt(y[i]));
            if (diff != 0) return diff;
        }
        return 0;
    }

    static void download(Release release, File partial, IntConsumer progress) throws Exception {
        long deadline = deadline(180);
        HttpURLConnection c = connect(release.url, true, deadline);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try {
            long length = c.getContentLengthLong();
            if (length != -1 && length != release.size) throw new IOException("Размер APK не совпадает с релизом.");
            try (InputStream input = c.getInputStream(); FileOutputStream out = new FileOutputStream(partial)) {
                transfer(input, (b,n) -> { out.write(b,0,n); sha.update(b,0,n); },
                        MAX_APK, release.size, deadline, progress);
            }
            if (!release.digest.isEmpty() && !release.digest.equals("sha256:" + hex(sha.digest())))
                throw new IOException("Контрольная сумма APK не совпадает с релизом.");
        } finally { c.disconnect(); }
    }

    private static String hex(byte[] data) {
        final String digits = "0123456789abcdef";
        StringBuilder out = new StringBuilder(data.length * 2);
        for (byte b : data) out.append(digits.charAt((b & 0xff) >>> 4)).append(digits.charAt(b & 15));
        return out.toString();
    }

    static boolean permittedCdn(URI candidate) {
        if (!secureUri(candidate)) return false;
        String path = candidate.getRawPath();
        if (path == null || !path.matches("/github-production-release-asset(?:-[A-Za-z0-9]+)?/[0-9]+/[a-fA-F0-9-]+")) return false;
        return "release-assets.githubusercontent.com".equals(candidate.getHost())
                || "objects.githubusercontent.com".equals(candidate.getHost());
    }
    private static boolean secureUri(URI candidate) {
        return "https".equals(candidate.getScheme()) && candidate.getRawUserInfo() == null
                && candidate.getRawFragment() == null && (candidate.getPort() == -1 || candidate.getPort() == 443);
    }
    private static HttpURLConnection connect(URI initial, boolean asset, long deadline) throws IOException {
        if (!secureUri(initial) || !(asset ? "github.com".equals(initial.getHost())
                && initial.getRawPath().startsWith(REPO + "/releases/download/")
                : LATEST.equals(initial))) throw new IOException("Недопустимый адрес обновления.");
        URI next = initial;
        for (int redirect=0; redirect<=3; redirect++) {
            timeLeft(deadline);
            HttpURLConnection c = (HttpURLConnection) next.toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8_000);
            c.setReadTimeout(10_000);
            c.setRequestProperty("User-Agent","Adaptive-TV-Launcher-Update");
            c.setRequestProperty("Accept-Encoding","identity");
            c.setRequestProperty("Accept",asset ? "application/octet-stream" : "application/vnd.github+json");
            if (!asset) c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
            boolean returned = false;
            try {
                int status = c.getResponseCode();
                if (status == 200) { returned = true; return c; }
                if (asset && (status == 301 || status == 302 || status == 303 || status == 307 || status == 308)) {
                    String location = c.getHeaderField("Location");
                    URI target;
                    try { target = location == null ? null : next.resolve(location); }
                    catch (IllegalArgumentException ex) { target = null; }
                    if (target == null || !permittedCdn(target))
                        throw new IOException("GitHub перенаправил скачивание на недоверенный адрес.");
                    next = target;
                    continue;
                }
                if (status == 403 || status == 429) throw new IOException("GitHub временно ограничил запросы. Попробуй позже.");
                throw new IOException("GitHub ответил: HTTP " + status + ".");
            } finally { if (!returned) c.disconnect(); }
        }
        throw new IOException("Слишком много перенаправлений.");
    }
    private static long deadline(int seconds) { return System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds); }
    private static void timeLeft(long deadline) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("Загрузка отменена.");
        if (System.nanoTime() - deadline >= 0) throw new IOException("Истекло время ожидания GitHub.");
    }
    interface Chunk { void accept(byte[] bytes, int count) throws IOException; }
    private static void transfer(InputStream input, Chunk action, long limit, long expected,
                                 long deadline, IntConsumer progress) throws IOException {
        byte[] buffer = new byte[32 * 1024];
        long total = 0;
        int previous = -1;
        while (true) {
            timeLeft(deadline);
            int n = input.read(buffer);
            if (n < 0) break;
            total += n;
            if (total > limit || (expected >= 0 && total > expected)) throw new IOException("Слишком большой файл.");
            action.accept(buffer,n);
            if (progress != null && expected > 0) {
                int percent = (int)(100L * total / expected);
                if (previous != percent) { previous = percent; progress.accept(percent); }
            }
        }
        if (expected >= 0 && total != expected) throw new IOException("APK скачался не полностью.");
    }
}
