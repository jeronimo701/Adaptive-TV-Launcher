package app.adaptivetv.launcher;

import org.json.JSONObject;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

final class AdminApi implements LocalHttpServer.Handler {
    interface Backend {
        JSONObject state() throws Exception;
        JSONObject configure(JSONObject command) throws Exception;
        JSONObject remote(JSONObject command) throws Exception;
        String backup() throws Exception;
        JSONObject restore(String json, String revision) throws Exception;
        byte[] icon(String app) throws Exception;
        void stopSoon();
        default String pairingUrl(){return "";}
        default String statistics()throws Exception{throw new Problem(501,"Статистика недоступна");}
        default JSONObject restoreStatistics(String json)throws Exception{throw new Problem(501,"Статистика недоступна");}
    }
    static final class Problem extends Exception { final int status; Problem(int status,String message) { super(message); this.status=status; } }
    private final Backend backend;
    private final String page, nonce, pin;
    private final Map<String,Long> sessions=new HashMap<>();
    private long window;
    private int failures;
    private final SecureRandom random=new SecureRandom();
    AdminApi(Backend backend, String page) { this.backend=backend; this.page=page; nonce=token(); pin=String.format(java.util.Locale.ROOT,"%08d",random.nextInt(100000000)); }
    String pin() { return pin.substring(0,4)+" "+pin.substring(4); }
    synchronized void clear() { sessions.clear(); failures=0; }
    private String token() { byte[] bytes=new byte[24]; random.nextBytes(bytes); StringBuilder result=new StringBuilder(); for(byte b:bytes) result.append(String.format(java.util.Locale.ROOT,"%02x",b & 255)); return result.toString(); }
    private synchronized String pair(String code) throws Problem {
        long now=System.currentTimeMillis(); if (now-window>=60000) { window=now; failures=0; }
        if (failures>=10) throw new Problem(429,"Слишком много попыток. Подождите минуту.");
        if (!MessageDigest.isEqual(pin.getBytes(StandardCharsets.UTF_8),code.replace(" ","").getBytes(StandardCharsets.UTF_8))) { failures++; throw new Problem(401,"Неверный код с телевизора"); }
        sessions.entrySet().removeIf(entry -> entry.getValue()<now);
        if (sessions.size()>=8) throw new Problem(429,"Уже подключено 8 браузеров. Перезапустите веб-управление.");
        String token=token(); sessions.put(token,now+12*60*60*1000L); return token;
    }
    private synchronized boolean authenticated(String cookie) {
        for (String item:cookie.split(";")) { String value=item.trim(); if (value.startsWith("adaptive_session=")) { Long until=sessions.get(value.substring(17)); return until!=null && until>System.currentTimeMillis(); } }
        return false;
    }
    @Override public LocalHttpServer.Response handle(LocalHttpServer.Request request) throws Exception {
        try {
            if (request.method.equals("POST")) SettingsBackup.checkNesting(request.text());
            String path=request.target.split("\\?",2)[0];
            if (request.method.equals("GET") && path.equals("/")) {
                LocalHttpServer.Response response=LocalHttpServer.Response.text(200,"text/html; charset=utf-8",page.replace("__NONCE__",nonce));
                response.headers.put("Content-Security-Policy","default-src 'none'; script-src 'nonce-"+nonce+"'; style-src 'nonce-"+nonce+"'; img-src 'self'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'"); return response;
            }
            if (request.method.equals("POST") && !"1".equals(request.headers.get("x-adaptive-tv"))) throw new Problem(403,"Недопустимый запрос");
            if (path.equals("/api/pair") && request.method.equals("POST")) {
                String session=pair(new JSONObject(request.text()).optString("code")); LocalHttpServer.Response response=json(200,new JSONObject().put("ok",true));
                response.headers.put("Set-Cookie","adaptive_session="+session+"; HttpOnly; SameSite=Strict; Path=/; Max-Age=43200"); return response;
            }
            if (!authenticated(request.headers.getOrDefault("cookie",""))) throw new Problem(401,"Введите код с телевизора");
            if (request.method.equals("GET")) {
                if(path.equals("/api/pairing-qr")){String link=backend.pairingUrl();if(link.isEmpty())throw new Problem(503,"Адрес подключения недоступен");LocalHttpServer.Response response=LocalHttpServer.Response.text(200,"image/svg+xml; charset=utf-8",PairingQr.svg(link));response.headers.put("Cache-Control","no-store");return response;}
                if (path.equals("/api/state")) return json(200,backend.state());
                if(path.equals("/api/statistics")){LocalHttpServer.Response response=LocalHttpServer.Response.text(200,"application/json; charset=utf-8",backend.statistics());response.headers.put("Content-Disposition","attachment; filename=Adaptive-TV-statistics.json");return response;}
                if (path.equals("/api/backup")) { LocalHttpServer.Response response=LocalHttpServer.Response.text(200,"application/json; charset=utf-8",backend.backup()); response.headers.put("Content-Disposition","attachment; filename=Adaptive-TV-settings.json"); return response; }
                if (path.equals("/api/icon")) {
                    String query=request.target.contains("?")?request.target.split("\\?",2)[1]:""; String app="";
                    for (String value:query.split("&")) if (value.startsWith("app=")) app=URLDecoder.decode(value.substring(4),"UTF-8");
                    return new LocalHttpServer.Response(200,"image/png",backend.icon(app));
                }
            } else if (request.method.equals("POST")) {
                if (path.equals("/api/config")) return json(200,backend.configure(new JSONObject(request.text())));
                if(path.equals("/api/statistics"))return json(200,backend.restoreStatistics(request.text()));
                if (path.equals("/api/remote")) return json(200,backend.remote(new JSONObject(request.text())));
                if (path.equals("/api/import")) return json(200,backend.restore(request.text(),request.headers.getOrDefault("if-match","")));
                if (path.equals("/api/stop")) { backend.stopSoon(); return json(200,new JSONObject().put("ok",true)); }
            }
            throw new Problem(404,"Страница не найдена");
        } catch (Problem error) { return json(error.status,new JSONObject().put("error",error.getMessage())); }
        catch (org.json.JSONException | IllegalArgumentException error) { return json(400,new JSONObject().put("error",error.getMessage())); }
    }
    private LocalHttpServer.Response json(int status,JSONObject body) { return LocalHttpServer.Response.text(status,"application/json; charset=utf-8",body.toString()); }
}
