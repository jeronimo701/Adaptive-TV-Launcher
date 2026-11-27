package app.adaptivetv.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Validates a whole candidate document before any persisted mutation. */
final class AdminConfig {
    private AdminConfig() {}
    static JSONObject edit(JSONObject original, JSONObject command, Set<String> installed) throws JSONException {
        JSONObject root = new JSONObject(original.toString()), prefs = root.getJSONObject("launcher");
        JSONArray categories = new JSONArray(prefs.getString("categories"));
        String action = command.getString("action"), category = command.optString("category"), app = command.optString("app");
        switch (action) {
            case "categoryAdd":
                if (categories.length() >= 60) throw new JSONException("Максимум 60 категорий");
                categories.put(new JSONObject().put("id", UUID.randomUUID().toString()).put("title", title(command))); break;
            case "categoryRename":
                categories.getJSONObject(categoryIndex(categories, category)).put("title", title(command)); break;
            case "categoryIcon":
                categoryIndex(categories,category);String glyph=command.getString("icon");
                if(glyph.isEmpty())prefs.remove("categoryIcon:"+category);else prefs.put("categoryIcon:"+category,glyph);break;
            case "categoryDelete":
                if (categories.length() <= 1) throw new JSONException("Оставьте хотя бы одну категорию");
                categories.remove(categoryIndex(categories, category));
                List<String> keys = new ArrayList<>(); for (Iterator<String> it = prefs.keys(); it.hasNext();) keys.add(it.next());
                for (String key : keys) if (key.startsWith("category:") && prefs.optString(key).equals(category)) prefs.put(key, "inbox");
                prefs.remove("categoryIcon:"+category);prefs.remove("pin:" + category); prefs.remove("scenario:" + category);if(prefs.optString("startCategory").equals(category))prefs.put("startCategory",categories.getJSONObject(0).getString("id"));break;
            case "assign":
                requireApp(app, installed); if (!category.equals("inbox")) categoryIndex(categories, category);
                prefs.put("category:" + app, category);
                for (int i = 0; i < categories.length(); i++) { String id = categories.getJSONObject(i).getString("id"); if (!id.equals(category) && prefs.optString("pin:" + id).equals(app)) prefs.remove("pin:" + id); }
                break;
            case "pin":
                categoryIndex(categories, category);
                if (app.isEmpty()) prefs.remove("pin:" + category);
                else {
                    requireApp(app, installed);
                    String assigned = prefs.optString("category:" + app, app.equals("@settings") ? "system" : "inbox");
                    if (!assigned.equals(category)) throw new JSONException("Сначала назначьте приложение в эту категорию");
                    prefs.put("pin:" + category, app);
                } break;
            case "priority": requireApp(app, installed); prefs.put("priority:" + app, command.get("value")); break;
            case "options":
                for(String key:RuntimeOptions.KEYS)if(command.has(key))prefs.put(key,command.get(key));break;
            case "appearance":
                prefs.put("layout", command.get("layout")).put("searchVisible", command.get("searchVisible"));
                for(String key:new String[]{"background","backgroundDim","motion"}) if(command.has(key)) prefs.put(key,command.get(key));
                for(String key:ThemePalette.KEYS) if(command.has(key)) prefs.put(key,command.get(key));
                JSONObject ui = command.getJSONObject("ui"); for (String key : UiTuning.KEYS) prefs.put("ui:" + key, ui.get(key)); break;
            case "source":
                JSONObject source = root.getJSONObject("search"); source.put("base", command.getString("base")).put("jackett", command.getBoolean("jackett"));
                if (!command.optBoolean("keepKey", true)) source.put("key", command.getString("key")); break;
            case "scenarioSave":
                JSONArray scenarios = new JSONArray(prefs.optString("scenarios", "[]"));
                JSONObject item = new JSONObject(command.getJSONObject("scenario").toString());
                if (item.optString("id").isEmpty()) item.put("id", UUID.randomUUID().toString());
                boolean replaced = false;
                for (int i = 0; i < scenarios.length(); i++) if (scenarios.getJSONObject(i).getString("id").equals(item.getString("id"))) { scenarios.put(i, item); replaced = true; break; }
                if (!replaced) scenarios.put(item); prefs.put("scenarios", scenarios.toString()); break;
            case "scenarioDelete":
                JSONArray old = new JSONArray(prefs.optString("scenarios", "[]")); JSONArray remaining = new JSONArray(); String id = command.getString("id");
                for (int i = 0; i < old.length(); i++) if (!old.getJSONObject(i).getString("id").equals(id)) remaining.put(old.getJSONObject(i));
                prefs.put("scenarios", remaining.toString());
                for (int i = 0; i < categories.length(); i++) { String key = "scenario:" + categories.getJSONObject(i).getString("id"); if (prefs.optString(key).equals(id)) prefs.remove(key); } break;
            case "scenarioBind":
                categoryIndex(categories, category); String scenario = command.getString("id");
                if (scenario.isEmpty()) prefs.remove("scenario:" + category); else prefs.put("scenario:" + category, scenario); break;
            default: throw new JSONException("Неизвестное действие настройки");
        }
        prefs.put("categories", categories.toString()); return SettingsBackup.validate(root.toString());
    }
    private static int categoryIndex(JSONArray categories, String id) throws JSONException {
        for (int i = 0; i < categories.length(); i++) if (categories.getJSONObject(i).getString("id").equals(id)) return i;
        throw new JSONException("Категория не найдена");
    }
    private static String title(JSONObject command) throws JSONException {
        String title = command.getString("title").trim(); if (title.isEmpty() || title.length() > 40) throw new JSONException("Название: от 1 до 40 символов"); return title;
    }
    private static void requireApp(String id, Set<String> installed) throws JSONException { if (!installed.contains(id)) throw new JSONException("Приложение не найдено на устройстве"); }
}
