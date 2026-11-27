package app.adaptivetv.launcher;

/** QA-only JVM fixture. Uses real HTTP/auth/config code; never ships in the Android APK. */
public final class WebPreview {
    public static void main(String[] args) throws Exception {
        String page=java.nio.file.Files.readString(java.nio.file.Path.of(args[0]));
        java.util.concurrent.CountDownLatch closed=new java.util.concurrent.CountDownLatch(1);
        class Backend implements AdminApi.Backend {
            org.json.JSONObject document=new org.json.JSONObject(SettingsBackup.create(java.util.Map.of("category:org.demo.player","players","category:org.demo.video","cinema"),Category.defaults(),java.util.Map.of()));
            org.json.JSONObject stats=StatisticsBackup.document(new org.json.JSONArray(),System.currentTimeMillis());boolean hasToken;String wallpaperStatus="Тестовый источник обоев, без загрузки сети";int revision; String message="Тестовые данные для проверки веб-панели"; LocalHttpServer server;AdminApi api;
            public String pairingUrl(){return PairingQr.link("http://127.0.0.1:"+server.port(),api.pin());}
            public synchronized org.json.JSONObject state() throws Exception {
                org.json.JSONObject prefs=document.getJSONObject("launcher"),ui=new org.json.JSONObject();
                for(int i=0;i<UiTuning.KEYS.length;i++)ui.put(UiTuning.KEYS[i],prefs.optInt("ui:"+UiTuning.KEYS[i],UiTuning.DEFAULT[i]));
                org.json.JSONArray categories=new org.json.JSONArray(prefs.getString("categories")),apps=new org.json.JSONArray();
                for(int i=0;i<categories.length();i++){org.json.JSONObject row=categories.getJSONObject(i);String id=row.getString("id");row.put("icon",CategoryIcons.resolve(id,prefs.optString("categoryIcon:"+id))).put("pin",prefs.optString("pin:"+id)).put("scenario",prefs.optString("scenario:"+id));}
                String[][] examples={{"org.demo.player","Тестовый плеер"},{"org.demo.video","Тестовое кино"},{"org.demo.vpn","Тестовый VPN"},{"com.wireguard.android","Тестовый WireGuard"}};
                for(String[] app:examples)apps.put(new org.json.JSONObject().put("id",app[0]).put("label",app[1]).put("category",prefs.optString("category:"+app[0],"inbox")).put("score",12).put("week",4).put("month",4).put("priority",prefs.optInt("priority:"+app[0],0)));
                org.json.JSONObject source=new org.json.JSONObject(document.getJSONObject("search").toString());source.remove("key");source.put("hasKey",false);
                org.json.JSONObject theme=new org.json.JSONObject();for(String key:ThemePalette.KEYS)theme.put(key,prefs.get(key));org.json.JSONObject options=new org.json.JSONObject();for(String key:RuntimeOptions.KEYS)options.put(key,prefs.get(key));return new org.json.JSONObject().put("options",options).put("wallpaper",new org.json.JSONObject().put("status",wallpaperStatus).put("hasToken",hasToken)).put("theme",theme).put("revision","demo-"+revision).put("gradientPresets",GradientPresets.json()).put("categoryIcons",CategoryIcons.json()).put("categories",categories).put("apps",apps).put("ui",ui).put("layout",prefs.optString("layout","quiet")).put("searchVisible",prefs.optBoolean("searchVisible",true)).put("scenarios",new org.json.JSONArray(prefs.optString("scenarios","[]"))).put("source",source).put("background",prefs.optString("background","charcoal")).put("backgroundDim",prefs.optInt("backgroundDim",0)).put("motion",prefs.optString("motion","short")).put("remote",new org.json.JSONObject().put("available",true).put("canReturnHome",false).put("scenarioState","idle").put("message",message));
            }
            public synchronized org.json.JSONObject configure(org.json.JSONObject command)throws Exception {
                if(!command.optString("revision").equals("demo-"+revision))throw new AdminApi.Problem(409,"Настройки изменились");
                if(command.optString("action").equals("wallpaperRefresh")){wallpaperStatus="Тестовое обновление запрошено";return state();}if(command.optString("action").equals("wallpaperAccess")){hasToken=!command.optString("token").isEmpty();return state();}if(!command.optString("action").equals("resetStats"))document=AdminConfig.edit(document,command,java.util.Set.of("org.demo.player","org.demo.video","org.demo.vpn","com.wireguard.android"));revision++;return state();
            }
            public synchronized org.json.JSONObject remote(org.json.JSONObject command)throws Exception{message="Тестовая команда: "+command.optString("action")+" "+command.optString("key",command.optString("app"));return new org.json.JSONObject().put("ok",true);}
            public synchronized String statistics(){return stats.toString();} public synchronized org.json.JSONObject restoreStatistics(String json)throws Exception{stats=StatisticsBackup.validate(json,System.currentTimeMillis());return new org.json.JSONObject().put("ok",true);} public synchronized String backup(){return document.toString();}
            public synchronized org.json.JSONObject restore(String json,String expected)throws Exception{if(!expected.equals("demo-"+revision))throw new AdminApi.Problem(409,"Настройки изменились");document=SettingsBackup.validate(json);revision++;return state();}
            public byte[] icon(String app){return java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVQIHWP4z8DwHwAFgAI/ScLbtAAAAABJRU5ErkJggg==");}
            public void stopSoon(){new Thread(()->{try{Thread.sleep(200);}catch(InterruptedException ignored){}server.close();closed.countDown();},"WebPreview-stop").start();}
        }
        Backend backend=new Backend();AdminApi api=new AdminApi(backend,page);
        try(LocalHttpServer server=new LocalHttpServer(java.net.InetAddress.getByName("127.0.0.1"),0,api)){
            backend.server=server;backend.api=api;System.out.println("PREVIEW http://127.0.0.1:"+server.port()+" CODE "+api.pin());System.out.flush();closed.await();
        }
    }
}
