package app.adaptivetv.launcher;

import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.Set;

final class RuntimeOptions {
    static final String[] KEYS={"idleMinutes","idlePercent","fontFamily","torrentApp","inputMode","startCategory","touchGestures","wallpaperSource","wallpaperAuto","wallpaperHours","vpnApp","vpnMode","vpnTunnel","controlStyle"};
    static final String[] INPUT_MODES={"auto","tv","touch"};
    static final String[] INPUT_LABELS={"Авто","ТВ-пульт","Сенсор"};
    static boolean touch(String mode,boolean lastTouch){return mode.equals("touch")||(!mode.equals("tv")&&lastTouch);}
    static final String[] SOURCES={"off","bing","reddit_earth","reddit_space"};
    static final String[] SOURCE_LABELS={"Без сетевых обоев","Bing · изображение дня","Reddit · EarthPorn (OAuth)","Reddit · SpacePorn (OAuth)"};
    static boolean managed(String key){for(String name:KEYS)if(name.equals(key))return true;return false;}
    static JSONObject defaults()throws JSONException{return new JSONObject().put("idleMinutes",2).put("idlePercent",75).put("fontFamily",FontChoice.DEFAULT).put("torrentApp","").put("inputMode","auto").put("startCategory","tv").put("touchGestures",true).put("wallpaperSource","off").put("wallpaperAuto",false).put("wallpaperHours",24).put("vpnApp","").put("vpnMode","open").put("vpnTunnel","").put("controlStyle","outline");}
    static void validate(JSONObject values,Set<String> categories)throws JSONException{
        for(String key:KEYS)if(values.has(key)){
            Object value=values.get(key);
            if(key.equals("idleMinutes")||key.equals("idlePercent")){if(!(value instanceof Integer)||(int)value<0||(int)value>(key.equals("idleMinutes")?60:90))throw new JSONException("Некорректное затемнение");}
            else if(key.equals("touchGestures")||key.equals("wallpaperAuto")){if(!(value instanceof Boolean))throw new JSONException("Параметр должен быть переключателем: "+key);}
            else if(key.equals("wallpaperHours")){if(!(value instanceof Integer)||(int)value<6||(int)value>168)throw new JSONException("Обновление обоев: от 6 до 168 часов");}
            else{
                if(!(value instanceof String))throw new JSONException("Некорректный параметр: "+key);String text=(String)value;
                if(key.equals("fontFamily")&&!java.util.Arrays.asList(FontChoice.DEFAULT,"sans-serif","serif","monospace","cursive","marck","custom").contains(text))throw new JSONException("Неизвестный шрифт");
                if(key.equals("startCategory")&&!text.isEmpty()&&!categories.contains(text))throw new JSONException("Начальная категория отсутствует");
                if(key.equals("torrentApp")&&!TorrentOpener.valid(text))throw new JSONException("Некорректное приложение для торрентов");
                if(key.equals("inputMode")&&VisualStyle.index(INPUT_MODES,text)<0)throw new JSONException("Неизвестный режим ввода");
                if(key.equals("wallpaperSource")&&VisualStyle.index(SOURCES,text)<0)throw new JSONException("Неизвестный источник обоев");
                if(key.equals("vpnApp")&&!text.isEmpty()&&!text.matches("[A-Za-z0-9._]{1,220}"))throw new JSONException("Некорректное VPN-приложение");
                if(key.equals("vpnMode")&&!text.equals("open")&&!text.equals("wireguard"))throw new JSONException("Неизвестный способ управления VPN");
                if(key.equals("vpnTunnel")&&(text.length()>64||text.contains("\n")||text.contains("\r")))throw new JSONException("Имя туннеля: до 64 символов");
                if(key.equals("controlStyle")&&!text.equals("outline")&&!text.equals("deck"))throw new JSONException("Неизвестный стиль элементов");
            }
        }
        if(values.optString("vpnMode","open").equals("wireguard")&&!values.optString("vpnApp").equals("com.wireguard.android"))throw new JSONException("Автоподключение WireGuard требует выбрать WireGuard");
    }
    static int homeRow(SharedPreferences prefs,java.util.List<Category> categories){return homeRow(prefs.getString("startCategory",""),categories);}
    static int homeRow(String id,java.util.List<Category> categories){return Math.max(0,Category.indexOfId(categories,id));}
    static int initialRow(SharedPreferences prefs,java.util.List<Category> categories){String id=prefs.getString("startCategory","tv");for(int i=0;i<categories.size();i++)if(categories.get(i).id.equals(id))return i;return 0;}
}
