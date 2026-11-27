package app.adaptivetv.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Scenario {
    final String id, name;
    final List<Step> steps;
    static final class Step {
        final String type, app;
        final int ms;
        Step(String type, String app, int ms) { this.type = type; this.app = app; this.ms = ms; }
    }
    Scenario(String id, String name, List<Step> steps) { this.id = id; this.name = name; this.steps = java.util.Collections.unmodifiableList(steps); }
    static List<Scenario> parse(String json) throws JSONException {
        if (json.length() > 64000) throw new JSONException("Слишком большой список сценариев");
        SettingsBackup.checkNesting(json);
        JSONArray array = new JSONArray(json); if (array.length() > 16) throw new JSONException("Максимум 16 сценариев");
        List<Scenario> result = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i); String id = item.getString("id"), name = item.getString("name").trim();
            if (!id.matches("[A-Za-z0-9_-]{1,80}") || !ids.add(id) || name.isEmpty() || name.length() > 60) throw new JSONException("Некорректное имя или ID сценария");
            JSONArray rows = item.getJSONArray("steps"); if (rows.length() < 1 || rows.length() > 12) throw new JSONException("В сценарии нужно от 1 до 12 шагов");
            List<Step> steps = new ArrayList<>(); int total = 0;
            for (int j = 0; j < rows.length(); j++) {
                JSONObject row = rows.getJSONObject(j); String type = row.getString("type"), app = ""; int ms = 0;
                switch (type) {
                    case "vpnConnect":
                        boolean waits=false;for(int k=j+1;k<rows.length();k++)if(rows.getJSONObject(k).optString("type").equals("vpn"))waits=true;
                        if(!waits)throw new JSONException("После подключения VPN добавьте ожидание соединения");break;
                    case "app":
                        app = row.getString("app"); if (!app.matches("[A-Za-z0-9._]{1,220}")) throw new JSONException("Выберите приложение для промежуточного шага"); break;
                    case "delay": case "vpn":
                        Object duration = row.get("ms"); if (!(duration instanceof Integer)) throw new JSONException("Время ожидания должно быть целым числом");
                        ms = (int)duration;
                        if (ms < (type.equals("vpn") ? 1000 : 0) || ms > (type.equals("vpn") ? 120000 : 60000)) throw new JSONException("Время ожидания вне диапазона");
                        total += ms; break;
                    case "target":
                        if (j != rows.length() - 1) throw new JSONException("Запуск выбранного приложения должен быть последним"); break;
                    default: throw new JSONException("Неизвестный шаг сценария");
                }
                steps.add(new Step(type, app, ms));
            }
            if (!steps.get(steps.size() - 1).type.equals("target") || total > 300000) throw new JSONException("Завершите сценарием запуска выбранного приложения; ожидания — не более 5 минут");
            result.add(new Scenario(id, name, steps));
        }
        return result;
    }
}
