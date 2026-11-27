package app.adaptivetv.launcher;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.HashSet;

/** Separate opt-in transfer: a settings import never touches launch history. */
final class StatisticsBackup {
    static JSONObject validate(String json,long now)throws JSONException{
        if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>SettingsBackup.LIMIT)throw new JSONException("Файл статистики больше 256 КБ");SettingsBackup.checkNesting(json);
        JSONObject root=new JSONObject(json);if(!root.optString("kind").equals("adaptive-tv-statistics")||root.optInt("version")!=1)throw new JSONException("Неизвестный формат статистики");
        JSONArray events=root.getJSONArray("events");if(events.length()>4000)throw new JSONException("Максимум 4000 событий в копии");HashSet<String> seen=new HashSet<>();
        for(int i=0;i<events.length();i++){JSONObject row=events.getJSONObject(i);Object time=row.get("at");String id=row.getString("app");if(!id.matches("[A-Za-z0-9._@$-]{1,220}")||!(time instanceof Long||time instanceof Integer))throw new JSONException("Некорректное событие запуска");long at=((Number)time).longValue();if(at<0||at>now+300000L)throw new JSONException("Некорректное время события; проверьте часы устройств");if(!seen.add(id+":"+at))throw new JSONException("Повторяющиеся события запуска");}
        return root;
    }
    static JSONObject document(JSONArray events,long now)throws JSONException{return validate(new JSONObject().put("kind","adaptive-tv-statistics").put("version",1).put("exportedAt",now).put("events",events).toString(),now);}
}
