package app.adaptivetv.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.lang.ref.WeakReference;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** In-memory, explicitly enabled session. It never starts itself after process restart. */
final class WebRuntime implements AdminApi.Backend {
    interface RemoteTarget {
        boolean remoteVisible(); JSONObject remoteState() throws Exception;
        void configChanged(boolean imported); JSONObject remote(JSONObject request) throws Exception;
    }
    private static WebRuntime instance;
    static synchronized WebRuntime get(Context context) { if (instance==null) instance=new WebRuntime(context.getApplicationContext()); return instance; }
    private final Context context;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LauncherStore store;
    private WeakReference<RemoteTarget> target=new WeakReference<>(null);
    private WeakReference<WebAdminActivity> screen=new WeakReference<>(null);
    private WeakReference<android.app.Activity> ownScreen=new WeakReference<>(null);
    private volatile LocalHttpServer server;
    private volatile int generation;
    private AdminApi api;
    private List<AppEntry> cached=new ArrayList<>(); private long catalogAt;
    private final Map<String,byte[]> icons=new LinkedHashMap<String,byte[]>(32,.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,byte[]> entry) { return size()>32; }
    };
    private WebRuntime(Context context) { this.context=context; store=new LauncherStore(context); }
    void attach(RemoteTarget target) { this.target=new WeakReference<>(target); }
    void detach(RemoteTarget target) { if (this.target.get()==target) this.target.clear(); }
    void screen(WebAdminActivity screen) { this.screen=new WeakReference<>(screen); }
    void visibleScreen(android.app.Activity activity,boolean visible) { if(visible) ownScreen=new WeakReference<>(activity); else if(ownScreen.get()==activity) ownScreen.clear(); }
    boolean enabled() { return server!=null && !server.closed(); }
    synchronized String code() { return api==null?"":api.pin(); }
    synchronized void start() throws Exception {
        if (enabled()) return;
        generation++;
        String page=SettingsBackup.read(context.getAssets().open("web-admin.html"));
        AdminApi fresh=new AdminApi(this,page);
        LocalHttpServer running=new LocalHttpServer(InetAddress.getByName("0.0.0.0"),0,fresh);
        api=fresh; server=running;
    }
    synchronized void stop() {
        generation++;
        if (server!=null) server.close(); server=null;
        if (api!=null) api.clear(); api=null;
        store.close();
        synchronized (icons) { icons.clear(); }
        synchronized (this) { cached=new ArrayList<>(); catalogAt=0; }
        main.post(() -> { RemoteTarget view=target.get(); if(view!=null) view.configChanged(false); WebAdminActivity activity=screen.get(); if(activity!=null && !activity.isDestroyed()) activity.refreshStatus(); });
    }
    @Override public String pairingUrl(){if(!enabled())return "";String first=addresses().split("\n")[0];return first.startsWith("http://")?PairingQr.link(first,code()):"";}
    String addresses() {
        if (!enabled()) return "Выключено";
        List<String> addresses=new ArrayList<>();
        try {
            java.util.List<NetworkInterface> interfaces=java.util.Collections.list(NetworkInterface.getNetworkInterfaces());interfaces.sort(java.util.Comparator.comparingInt(n->n.getName().startsWith("wlan")||n.getName().startsWith("eth")?0:1));
            for (NetworkInterface network:interfaces) {
                if (!network.isUp() || network.isLoopback()) continue;
                for (InetAddress address:java.util.Collections.list(network.getInetAddresses())) if(address instanceof Inet4Address && (address.isSiteLocalAddress() || address.isLinkLocalAddress())) addresses.add("http://"+address.getHostAddress()+":"+server.port());
            }
        } catch (Exception ignored) { }
        return addresses.isEmpty()?"Локальный адрес не найден. Подключите Wi-Fi или Ethernet.":android.text.TextUtils.join("\n",addresses);
    }
    private <T> T ui(Callable<T> action) throws Exception {
        int session=generation;
        Callable<T> guarded=() -> { if (!enabled() || session!=generation) throw new AdminApi.Problem(410,"Веб-управление выключено"); return action.call(); };
        if (Looper.myLooper()==Looper.getMainLooper()) return guarded.call();
        FutureTask<T> task=new FutureTask<>(guarded); main.post(task);
        try { return task.get(5,TimeUnit.SECONDS); }
        catch (java.util.concurrent.ExecutionException error) { if(error.getCause() instanceof Exception) throw (Exception)error.getCause(); throw new Exception("Ошибка выполнения"); }
        catch (java.util.concurrent.TimeoutException error) { task.cancel(false); throw new AdminApi.Problem(503,"Телевизор занят. Повторите запрос позже."); }
    }
    private synchronized List<AppEntry> apps() {
        if (System.currentTimeMillis()-catalogAt>10000 || cached.isEmpty()) { cached=AppCatalog.load(context); catalogAt=System.currentTimeMillis(); }
        return new ArrayList<>(cached);
    }
    private String snapshot() throws Exception { return SettingsBackup.create(store,context.getSharedPreferences("torrent-search",Context.MODE_PRIVATE)); }
    private String revision() throws Exception {
        StringBuilder value=new StringBuilder();
        for(Map.Entry<String,?> entry:new TreeMap<>(store.settings().getAll()).entrySet()) if(SettingsBackup.managed(entry.getKey())) value.append(entry.getKey()).append('=').append(canonical(entry.getValue())).append('\n');
        Map<String,?> source=context.getSharedPreferences("torrent-search",Context.MODE_PRIVATE).getAll();
        for(String key:new String[]{"base","key","jackett"}) value.append(key).append('=').append(canonical(source.get(key))).append('\n');
        byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder hex=new StringBuilder(); for(byte b:digest) hex.append(String.format(java.util.Locale.ROOT,"%02x",b & 255)); return hex.toString();
    }
    private void checkRevision(String expected) throws Exception { if (!revision().equals(expected)) throw new AdminApi.Problem(409,"Настройки изменились на ТВ или в другом браузере. Обновите страницу."); }
    private String canonical(Object value) { return value instanceof String ? JSONObject.quote((String)value) : String.valueOf(value); }
    @Override public JSONObject state() throws Exception { List<AppEntry> apps=apps(); return ui(() -> state(apps)); }
    private JSONObject state(List<AppEntry> apps) throws Exception {
        JSONObject root=new JSONObject(snapshot()), prefs=root.getJSONObject("launcher");
        JSONArray categories=new JSONArray(prefs.getString("categories")), rows=new JSONArray();
        store.statistics(apps,System.currentTimeMillis());
        for(AppEntry app:apps) if(!store.isHidden(app)) rows.put(new JSONObject().put("id",app.id).put("label",app.label).put("category",store.category(app)).put("score",app.score).put("week",app.week).put("month",app.month).put("priority",store.priority(app.id)));
        for(int i=0;i<categories.length();i++) { JSONObject category=categories.getJSONObject(i); String id=category.getString("id"); category.put("icon",CategoryIcons.resolve(id,prefs.optString("categoryIcon:"+id))).put("pin",prefs.optString("pin:"+id)).put("scenario",prefs.optString("scenario:"+id)); }
        JSONObject ui=new JSONObject(); for(int i=0;i<UiTuning.KEYS.length;i++) ui.put(UiTuning.KEYS[i],prefs.optInt("ui:"+UiTuning.KEYS[i],UiTuning.DEFAULT[i]));
        RemoteTarget view=target.get(); android.app.Activity activity=ownScreen.get();
        JSONObject remote=view==null?new JSONObject().put("available",false):view.remoteState();
        remote.put("canReturnHome",activity!=null && !activity.isDestroyed());
        JSONObject source=root.getJSONObject("search"); source.put("hasKey",!source.optString("key").isEmpty()); source.remove("key");
        JSONObject theme=new JSONObject();for(String key:ThemePalette.KEYS) theme.put(key,prefs.get(key));
        JSONObject options=new JSONObject();for(String key:RuntimeOptions.KEYS)options.put(key,prefs.get(key));
        JSONObject wallpaper=new JSONObject().put("status",DayWallpaper.get(context).status()).put("hasToken",!context.getSharedPreferences("wallpaper-auth",Context.MODE_PRIVATE).getString("token","").isEmpty()).put("user",context.getSharedPreferences("wallpaper-auth",Context.MODE_PRIVATE).getString("user",""));
        return new JSONObject().put("revision",revision()).put("gradientPresets",GradientPresets.json()).put("categoryIcons",CategoryIcons.json()).put("categories",categories).put("apps",rows).put("ui",ui).put("theme",theme).put("options",options).put("wallpaper",wallpaper)
                .put("layout",prefs.optString("layout",LauncherStore.DEFAULT_LAYOUT)).put("searchVisible",prefs.optBoolean("searchVisible",true)).put("source",source)
                .put("background",prefs.optString("background","charcoal")).put("backgroundDim",prefs.optInt("backgroundDim",0)).put("motion",prefs.optString("motion","short"))
                .put("scenarios",new JSONArray(prefs.optString("scenarios","[]"))).put("remote",remote);
    }
    @Override public JSONObject configure(JSONObject command) throws Exception {
        List<AppEntry> apps=apps(); Set<String> installed=new HashSet<>(); for(AppEntry app:apps) if(!store.isHidden(app)) installed.add(app.id);
        return ui(() -> {
            checkRevision(command.optString("revision"));
            if(command.optString("action").equals("wallpaperRefresh")){DayWallpaper.get(context).refresh(true,null);return state(apps);}
            if(command.optString("action").equals("wallpaperAccess")){String token=command.getString("token").trim(),user=command.optString("user").trim();if(token.length()>4096||token.contains("\r")||token.contains("\n")||(!token.isEmpty()&&!user.matches("[A-Za-z0-9_-]{1,32}")))throw new AdminApi.Problem(400,"Нужны корректные токен и имя Reddit для User-Agent");context.getSharedPreferences("wallpaper-auth",Context.MODE_PRIVATE).edit().putString("token",token).putString("user",token.isEmpty()?"":user).apply();return state(apps);}
            if (command.optString("action").equals("resetStats")) store.resetStatistics();
            else {
                JSONObject next=AdminConfig.edit(new JSONObject(snapshot()),command,installed);
                SettingsBackup.restore(next,store,context.getSharedPreferences("torrent-search",Context.MODE_PRIVATE));
            }
            RemoteTarget view=target.get(); if(view!=null) view.configChanged(false); return state(apps);
        });
    }
    @Override public JSONObject remote(JSONObject command) throws Exception {
        return ui(() -> {
            android.app.Activity activity=ownScreen.get();
            if (command.optString("action").equals("key") && command.optString("key").equals("HOME") && activity!=null && !activity.isDestroyed()) { activity.finish(); return new JSONObject().put("ok",true); }
            RemoteTarget view=target.get(); if (view==null || !view.remoteVisible()) throw new AdminApi.Problem(409,"Лаунчер сейчас не на экране ТВ. Глобальное управление другими приложениями требует дополнительных прав.");
            return view.remote(command);
        });
    }
    @Override public String backup() throws Exception { return ui(this::snapshot); }
    @Override public String statistics()throws Exception{return ui(()->store.exportStatistics(System.currentTimeMillis()));}
    @Override public JSONObject restoreStatistics(String json)throws Exception{StatisticsBackup.validate(json,System.currentTimeMillis());return ui(()->{store.importStatistics(json,System.currentTimeMillis());RemoteTarget view=target.get();if(view!=null)view.configChanged(false);return new JSONObject().put("ok",true);});}
    @Override public JSONObject restore(String json,String expected) throws Exception {
        JSONObject checked=SettingsBackup.validate(json); List<AppEntry> apps=apps();
        return ui(() -> { checkRevision(expected); SettingsBackup.restore(checked,store,context.getSharedPreferences("torrent-search",Context.MODE_PRIVATE)); RemoteTarget view=target.get(); if(view!=null) view.configChanged(true); return state(apps); });
    }
    @Override public byte[] icon(String app) throws Exception {
        if (!app.matches("[A-Za-z0-9._@$-]{1,220}")) throw new AdminApi.Problem(404,"Приложение не найдено");
        synchronized(icons) { byte[] cached=icons.get(app); if(cached!=null) return cached; }
        Drawable drawable;
        try { drawable=app.equals("@settings")?context.getDrawable(android.R.drawable.ic_menu_preferences):context.getPackageManager().getApplicationIcon(app); }
        catch (android.content.pm.PackageManager.NameNotFoundException error) { throw new AdminApi.Problem(404,"Значок не найден"); }
        Bitmap bitmap=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888); drawable.setBounds(0,0,72,72); drawable.draw(new Canvas(bitmap));
        ByteArrayOutputStream output=new ByteArrayOutputStream(); bitmap.compress(Bitmap.CompressFormat.PNG,100,output); bitmap.recycle(); byte[] result=output.toByteArray(); synchronized(icons) { if(enabled()) icons.put(app,result); } return result;
    }
    @Override public void stopSoon() { int session=generation; main.postDelayed(() -> { if(session==generation) stop(); },200); }
}
