package app.adaptivetv.launcher;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Portable configuration only: never copies inventory, Android permissions, APKs or usage events. */
final class SettingsBackup {
    static final int LIMIT = 256 * 1024;
    private static final String KIND = "adaptive-tv-launcher";
    private SettingsBackup() {}

    static boolean managed(String key) {
        if(RuntimeOptions.managed(key))return true;
        for(String name:ThemePalette.KEYS) if(key.equals(name)) return true;
        if (key.equals("categories") || key.equals("layout") || key.equals("searchVisible") || key.equals("scenarios") || key.equals("background") || key.equals("backgroundDim") || key.equals("motion") || key.equals(VisualStyle.CARD_RADIUS_KEY)) return true;
        if (key.startsWith("categoryIcon:") || key.startsWith("category:") || key.startsWith("pin:") || key.startsWith("priority:") || key.startsWith("scenario:")) return true;
        for (String name : UiTuning.KEYS) if (key.equals("ui:" + name)) return true;
        return false;
    }
    static String create(LauncherStore store, SharedPreferences source) throws JSONException {
        return create(store.settings().getAll(), store.categories(), source.getAll());
    }
    static String create(Map<String, ?> launcher, java.util.List<Category> categoryList, Map<String, ?> source) throws JSONException {
        JSONObject values = new JSONObject();
        for (Map.Entry<String, ?> entry : launcher.entrySet()) if (managed(entry.getKey())) values.put(entry.getKey(), entry.getValue());
        if (!values.has("layout")) values.put("layout", LauncherStore.DEFAULT_LAYOUT);
        if (!values.has("searchVisible")) values.put("searchVisible", true);
        if (!values.has("scenarios")) values.put("scenarios", "[]");
        if (!values.has("background")) values.put("background", "charcoal");
        if (!values.has("backgroundDim")) values.put("backgroundDim", 0);
        if (!values.has("motion")) values.put("motion", "short");
        if (!values.has("themeId")) values.put("themeId","deck");
        if (!values.has("iconBorderColor")) values.put("iconBorderColor","");
        if (!values.has("iconGradientColor")) values.put("iconGradientColor","");
        if (!values.has("iconEffect")) values.put("iconEffect","solid");
        if (!values.has("iconSpeed")) values.put("iconSpeed",6);
        if (!values.has("shadow")) values.put("shadow",12);
        for(String key:ThemePalette.COLOR_KEYS)if(!values.has(key))values.put(key,"");
        JSONObject options=RuntimeOptions.defaults();for(Iterator<String> keys=options.keys();keys.hasNext();){String key=keys.next();if(!values.has(key))values.put(key,options.get(key));}
        for (int i = 0; i < UiTuning.KEYS.length; i++) if (!values.has("ui:" + UiTuning.KEYS[i])) values.put("ui:" + UiTuning.KEYS[i], UiTuning.DEFAULT[i]);
        JSONArray categories = new JSONArray();
        Set<String> valid = new HashSet<>(); valid.add(Category.INBOX.id);
        for (Category category : categoryList) { categories.put(new JSONObject().put("id", category.id).put("title", category.title)); valid.add(category.id); }
        values.put("categories", categories.toString());
        CategoryMigration.normalize(values);valid.clear();valid.add("inbox");JSONArray normalizedCategories=new JSONArray(values.getString("categories"));for(int i=0;i<normalizedCategories.length();i++)valid.add(normalizedCategories.getJSONObject(i).getString("id"));
        if(!valid.contains(values.optString("startCategory")))values.put("startCategory",normalizedCategories.getJSONObject(0).getString("id"));
        // A removed category may still be referenced by an uninstalled app's retained preference.
        for (Iterator<String> keys = values.keys(); keys.hasNext();) {
            String key = keys.next();
            if (key.startsWith("category:") && !valid.contains(values.getString(key))) values.put(key, Category.INBOX.id);
        }
        JSONObject search = new JSONObject().put("base", source.containsKey("base") ? source.get("base") : "https://jac.red")
                .put("key", source.containsKey("key") ? source.get("key") : "").put("jackett", source.containsKey("jackett") ? source.get("jackett") : false).put("sort",source.containsKey("sort")?source.get("sort"):"seeds");
        String json = new JSONObject().put("kind", KIND).put("version", 1).put("launcher", values).put("search", search).toString(2);
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > LIMIT) throw new JSONException("Слишком много настроек для одного файла");
        return json;
    }
    static String read(InputStream input) throws IOException {
        if (input == null) throw new IOException("Не удалось открыть файл");
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = stream.read(buffer)) != -1) {
                if (output.size() + count > LIMIT) throw new IOException("Файл настроек слишком большой");
                output.write(buffer, 0, count);
            }
            return output.toString("UTF-8");
        }
    }
    static JSONObject validate(String json) throws JSONException {
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > LIMIT) throw new JSONException("Файл слишком большой");
        checkNesting(json);
        JSONObject root = new JSONObject(json);
        if (!KIND.equals(root.optString("kind")) || root.optInt("version", -1) != 1) throw new JSONException("Неподдерживаемый формат настроек");
        JSONObject values = root.getJSONObject("launcher");
        String categoryJson = values.getString("categories"); checkNesting(categoryJson);CategoryMigration.normalize(values);categoryJson=values.getString("categories");
        JSONArray categories = new JSONArray(categoryJson);
        if (categories.length() < 1 || categories.length() > 60) throw new JSONException("Допустимо от 1 до 60 категорий");
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < categories.length(); i++) {
            JSONObject category = categories.getJSONObject(i); String id = category.getString("id"), title = category.getString("title");
            if (!id.matches("[A-Za-z0-9_-]{1,80}") || id.equals(Category.INBOX.id) || !ids.add(id) || title.trim().isEmpty() || title.length() > 40) throw new JSONException("Некорректная категория");
        }
        RuntimeOptions.validate(values,ids);
        ThemePalette.validateColors(values);
        Set<String> scenarioIds = new HashSet<>();
        for (Scenario scenario : Scenario.parse(values.optString("scenarios", "[]"))) scenarioIds.add(scenario.id);
        for (Iterator<String> keys = values.keys(); keys.hasNext();) {
            String key = keys.next(); Object value = values.get(key);
            if (!managed(key)) throw new JSONException("Неизвестный параметр: " + key);
            if (key.equals("categories")) continue;
            if (key.equals("scenarios")) {
                if (!(value instanceof String)) throw new JSONException("Некорректный список сценариев");
            } else if (key.startsWith("categoryIcon:")) {
                if(!ids.contains(key.substring(13)) || !(value instanceof String) || !CategoryIcons.valid((String)value))throw new JSONException("Некорректная иконка категории");
            } else if (key.startsWith("scenario:")) {
                if (!ids.contains(key.substring(9)) || !(value instanceof String) || !scenarioIds.contains(value)) throw new JSONException("Некорректная привязка сценария");
            } else if (key.startsWith("priority:")) {
                if (!key.substring(9).matches("[A-Za-z0-9._@$-]{1,220}") || !(value instanceof Integer) || (int)value < -100 || (int)value > 100) throw new JSONException("Поправка приоритета: от -100 до 100");
            } else if (key.equals("layout")) {
                if (!(value instanceof String) || !(value.equals("quiet") || value.equals("ribbons") || value.equals("spotlight") || value.equals("split"))) throw new JSONException("Неизвестное оформление");
            } else if (key.equals("themeId")) {
                if (!(value instanceof String) || !ThemePalette.validId((String)value)) throw new JSONException("Неизвестная тема");
            } else if (key.equals("iconEffect")) {
                if (!(value instanceof String) || !ThemePalette.validEffect((String)value)) throw new JSONException("Неизвестный эффект рамки");
            } else if (key.equals("iconBorderColor") || key.equals("iconGradientColor")) {
                if (!(value instanceof String) || !ThemePalette.validColor((String)value)) throw new JSONException("Цвет рамки: #RRGGBB или пусто для цвета темы");
            } else if (key.equals("iconSpeed") || key.equals("shadow")) {
                if (!(value instanceof Integer) || (int)value < (key.equals("shadow")?0:2) || (int)value > (key.equals("shadow")?24:12)) throw new JSONException("Параметр эффекта вне диапазона");
            } else if (key.equals("background")) {
                if (!(value instanceof String) || !VisualStyle.validBackground((String)value)) throw new JSONException("Неизвестный фон");
            } else if (key.equals("motion")) {
                if (!(value instanceof String) || !VisualStyle.validMotion((String)value)) throw new JSONException("Неизвестный режим анимаций");
            } else if (key.equals(VisualStyle.CARD_RADIUS_KEY)) {
                if (!(value instanceof String) || VisualStyle.index(VisualStyle.CARD_RADIUS_PRESETS,(String)value)<0)
                    throw new JSONException("Неизвестное скругление карточек");
            } else if (key.equals("backgroundDim")) {
                if (!(value instanceof Integer) || (int)value < 0 || (int)value > 60) throw new JSONException("Затемнение: от 0 до 60%");
            } else if (key.equals("searchVisible")) {
                if (!(value instanceof Boolean)) throw new JSONException("Некорректная видимость поиска");
            } else if (key.startsWith("ui:")) {
                for (int i = 0; i < UiTuning.KEYS.length; i++) if (key.equals("ui:" + UiTuning.KEYS[i])) {
                    if (!(value instanceof Integer) || (int)value < UiTuning.MIN[i] || (int)value > UiTuning.MAX[i]) throw new JSONException("Размер вне допустимого диапазона");
                }
            } else if (key.startsWith("category:")) {
                if (!key.substring(9).matches("[A-Za-z0-9._@$-]{1,220}") || !(value instanceof String) || !(ids.contains(value) || value.equals(Category.INBOX.id))) throw new JSONException("Некорректное назначение приложения");
            } else if (key.startsWith("pin:")) {
                if (!ids.contains(key.substring(4)) || !(value instanceof String) || !((String)value).matches("[A-Za-z0-9._@$-]{1,220}")) throw new JSONException("Некорректное закрепление");
            }
        }
        JSONObject search = root.getJSONObject("search");
        if (!(search.get("base") instanceof String) || !(search.get("key") instanceof String) || !(search.get("jackett") instanceof Boolean)) throw new JSONException("Некорректный источник поиска");
        try { TorrentQuery.checkedBase(search.getString("base")); }
        catch (IllegalArgumentException error) { throw new JSONException(error.getMessage()); }
        if(search.has("sort")&&(!(search.get("sort") instanceof String)||VisualStyle.index(TorrentInfo.SORTS,search.getString("sort"))<0))throw new JSONException("Неизвестная сортировка торрентов");
        if (search.getString("key").length() > 4096 || search.getString("key").contains("\r") || search.getString("key").contains("\n")) throw new JSONException("Некорректный API-ключ");
        return root;
    }
    static void checkNesting(String json) throws JSONException {
        int depth = 0; boolean quoted = false, escaped = false;
        for (int i = 0; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (quoted) {
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') quoted = false;
            } else if (ch == '"') quoted = true;
            else if (ch == '{' || ch == '[') { if (++depth > 8) throw new JSONException("Некорректная структура файла настроек"); }
            else if (ch == '}' || ch == ']') depth--;
        }
    }

    static void restore(JSONObject root, LauncherStore store, SharedPreferences search) throws JSONException, IOException {
        restore(root, store.settings(), search);
    }
    static void restore(JSONObject root, SharedPreferences launcher, SharedPreferences search) throws JSONException, IOException {
        // Revalidate on entry, even if the caller has already previewed this file.
        root = validate(root.toString());
        Map<String, ?> previousLauncher = new HashMap<>(launcher.getAll()), previousSearch = new HashMap<>(search.getAll());
        SharedPreferences.Editor edit = launcher.edit();
        for (String key : launcher.getAll().keySet()) if (managed(key)) edit.remove(key);
        JSONObject values = root.getJSONObject("launcher");
        Set<String> restored = new HashSet<>();
        for (Iterator<String> keys = values.keys(); keys.hasNext();) {
            String key = keys.next(); Object value = values.get(key);
            put(edit, key, value);
            if (key.startsWith("category:")) restored.add(key.substring(9));
        }
        edit.putStringSet("restoredAssignments", restored);
        JSONObject source = root.getJSONObject("search");
        boolean saved = edit.commit();
        if (saved) saved = search.edit().putString("base", source.getString("base")).putString("key", source.getString("key")).putBoolean("jackett", source.getBoolean("jackett")).putString("sort",source.optString("sort","seeds")).commit();
        if (!saved) {
            restorePreferences(launcher, previousLauncher); restorePreferences(search, previousSearch);
            throw new IOException("Не удалось записать настройки. Проверьте свободное место.");
        }
    }
    private static void put(SharedPreferences.Editor edit, String key, Object value) throws JSONException {
        if (value instanceof String) edit.putString(key, (String)value);
        else if (value instanceof Boolean) edit.putBoolean(key, (boolean)value);
        else if (value instanceof Integer) edit.putInt(key, (int)value);
        else throw new JSONException("Некорректный тип параметра");
    }
    @SuppressWarnings("unchecked") private static void restorePreferences(SharedPreferences prefs, Map<String, ?> previous) {
        SharedPreferences.Editor edit = prefs.edit().clear();
        for (Map.Entry<String, ?> entry : previous.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Set) edit.putStringSet(entry.getKey(), (Set<String>)value);
            else if (value instanceof String) edit.putString(entry.getKey(), (String)value);
            else if (value instanceof Boolean) edit.putBoolean(entry.getKey(), (boolean)value);
            else if (value instanceof Integer) edit.putInt(entry.getKey(), (int)value);
            else if (value instanceof Long) edit.putLong(entry.getKey(), (long)value);
            else if (value instanceof Float) edit.putFloat(entry.getKey(), (float)value);
        }
        edit.commit();
    }
}
