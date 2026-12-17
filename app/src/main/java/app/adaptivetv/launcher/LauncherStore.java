package app.adaptivetv.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

public final class LauncherStore extends SQLiteOpenHelper {
    static final String DEFAULT_LAYOUT = "spotlight";
    private final SharedPreferences prefs;

    public LauncherStore(Context context) {
        this(context, "launcher");
    }
    LauncherStore(Context context, String name) {
        super(context, name + ".db", null, 1);
        prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE);
        if (!prefs.contains("layout")) {
            // An older installation with an inventory kept the former implicit Quiet list.
            prefs.edit().putString("layout",prefs.getBoolean("inventoryReady",false)?"quiet":DEFAULT_LAYOUT).apply();
        }
        if(!prefs.getBoolean("menuDefaultsV2",false))try{String saved=prefs.getString("categories",null);{JSONObject values=new JSONObject(prefs.getAll());if(saved==null){JSONArray defaults=new JSONArray();for(Category category:Category.defaults())defaults.put(new JSONObject().put("id",category.id).put("title",category.title));values.put("categories",defaults.toString());}CategoryMigration.normalize(values);SharedPreferences.Editor edit=prefs.edit().putString("categories",values.getString("categories"));for(java.util.Map.Entry<String,?> entry:prefs.getAll().entrySet()){String key=entry.getKey();if(key.startsWith("category:")||key.startsWith("pin:")||key.startsWith("scenario:")||key.startsWith("categoryIcon:")||key.equals("startCategory")){if(!values.has(key))edit.remove(key);else if(values.get(key) instanceof String)edit.putString(key,values.getString(key));}}edit.apply();}prefs.edit().putBoolean("menuDefaultsV2",true).apply();}catch(JSONException error){throw new IllegalStateException("Cannot migrate categories",error);}
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE launches (id INTEGER PRIMARY KEY, app TEXT NOT NULL, at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX launch_app_at ON launches(app, at)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing database migration");
    }

    public List<Category> categories() {
        String saved = prefs.getString("categories", null);
        if (saved == null) return new ArrayList<>(Category.defaults());
        List<Category> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(saved);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                result.add(new Category(obj.getString("id"), obj.getString("title")));
            }
        } catch (JSONException e) { throw new IllegalStateException("Cannot read categories", e); }
        return result;
    }

    private void saveCategories(List<Category> categories) {
        JSONArray array = new JSONArray();
        for (Category category : categories) {
            try { array.put(new JSONObject().put("id", category.id).put("title", category.title)); }
            catch (JSONException e) { throw new IllegalStateException(e); }
        }
        prefs.edit().putString("categories", array.toString()).apply();
    }

    public void rename(Category category, String title) {
        List<Category> list = categories();
        for (int i = 0; i < list.size(); i++) if (list.get(i).equals(category)) list.set(i, new Category(category.id, title));
        saveCategories(list);
    }

    public boolean addCategory(String title) {
        String name=title.trim();
        List<Category> list=categories();
        if(name.isEmpty()||name.length()>40||Category.nameExists(list,name))return false;
        list.add(new Category(UUID.randomUUID().toString(),name));
        saveCategories(list);
        return true;
    }

    boolean addCategoryPreset(String id) {
        List<Category> list=categories();
        for(Category preset:Category.availablePresets(list)){
            if(!preset.id.equals(id))continue;
            list.add(preset);
            saveCategories(list);
            return true;
        }
        return false;
    }

    boolean moveCategory(String id,int step) {
        List<Category> list=categories();
        if(!Category.moveAdjacent(list,id,step))return false;
        saveCategories(list);
        return true;
    }

    public void removeCategory(Category category, List<AppEntry> apps) {
        List<Category> list = categories();
        if (list.size() <= 1) return;
        for (AppEntry app : apps) if (category(app).equals(category.id)) assign(app, Category.INBOX);
        list.remove(category); saveCategories(list); unpin(category);SharedPreferences.Editor edit=prefs.edit().remove("categoryIcon:"+category.id).remove("scenario:" + category.id);if(prefs.getString("startCategory","tv").equals(category.id))edit.putString("startCategory",list.get(0).id);edit.apply();
    }

    public String category(AppEntry app) {
        return prefs.getString("category:" + app.id, app.id.equals("@settings") ? Category.SYSTEM.id : Category.INBOX.id);
    }

    private static final String HIDDEN_APP = "hiddenApp:";

    private static String hiddenKey(AppEntry app) {
        return app == null || app.component == null || app.id.startsWith("@")
                ? null : HIDDEN_APP + app.component.flattenToString();
    }

    public boolean isHidden(AppEntry app) {
        String key = hiddenKey(app);
        return key != null && prefs.getBoolean(key, false);
    }

    public void setHidden(AppEntry app, boolean hidden) {
        String key = hiddenKey(app);
        if (key == null) return;
        SharedPreferences.Editor edit = prefs.edit();
        if (hidden) edit.putBoolean(key, true);
        else edit.remove(key);
        edit.apply();
    }

    private static final String SEEN_NEW = "seenNewApps";

    List<AppEntry> newApps(List<AppEntry> apps) {
        Set<String> seen = prefs.getStringSet(SEEN_NEW, java.util.Collections.emptySet());
        List<AppEntry> result = new ArrayList<>();
        for (AppEntry app : apps) {
            if (!isHidden(app) && Category.INBOX.id.equals(category(app)) && !seen.contains(app.id)) result.add(app);
        }
        return result;
    }

    void markNewSeen(List<AppEntry> displayed) {
        Set<String> seen = new HashSet<>(prefs.getStringSet(SEEN_NEW, java.util.Collections.emptySet()));
        boolean changed = false;
        for (AppEntry app : displayed) {
            if (Category.INBOX.id.equals(category(app))) changed |= seen.add(app.id);
        }
        if (changed) prefs.edit().putStringSet(SEEN_NEW, seen).apply();
    }

    public void reconcileInventory(List<AppEntry> apps) {
        boolean initial = !prefs.getBoolean("inventoryReady", false);
        Set<String> previous = prefs.getStringSet("inventory", new HashSet<>());
        Set<String> current = new HashSet<>();
        Set<String> valid = new HashSet<>();
        for (Category category : categories()) valid.add(category.id);
        SharedPreferences.Editor edit = prefs.edit();
        Set<String> restored = new HashSet<>(prefs.getStringSet("restoredAssignments", new HashSet<>()));
        for (AppEntry app : apps) {
            if (app.id.startsWith("@")) continue;
            current.add(app.id);
            if (!previous.contains(app.id)) {
                if (restored.remove(app.id)) continue;
                String suggested = initial ? Category.guess(app.id, app.label).id : Category.INBOX.id;
                edit.putString("category:" + app.id, valid.contains(suggested) ? suggested : Category.INBOX.id);
            }
        }
        // Forget markers for absent apps so an uninstall/reinstall can appear in NEW again.
        Set<String> seen = new HashSet<>(prefs.getStringSet(SEEN_NEW, java.util.Collections.emptySet()));
        if (seen.retainAll(current)) edit.putStringSet(SEEN_NEW, seen);
        edit.putStringSet("inventory", current).putStringSet("restoredAssignments", restored).putBoolean("inventoryReady", true).apply();
    }

    public void assign(AppEntry app, Category category) {
        SharedPreferences.Editor edit = prefs.edit().putString("category:" + app.id, category.id);
        Set<String> seen = new HashSet<>(prefs.getStringSet(SEEN_NEW, java.util.Collections.emptySet()));
        if (seen.remove(app.id)) edit.putStringSet(SEEN_NEW, seen);
        for (Category old : categories()) {
            if (app.id.equals(pin(old)) && !old.equals(category)) edit.remove("pin:" + old.id);
        }
        edit.apply();
    }

    public String pin(Category category) { return prefs.getString("pin:" + category.id, ""); }
    public void pin(Category category, String id) { prefs.edit().putString("pin:" + category.id, id).apply(); }
    public void unpin(Category category) { prefs.edit().remove("pin:" + category.id).apply(); }
    public String layout() { return prefs.getString("layout", DEFAULT_LAYOUT); }
    public void layout(String layout) { prefs.edit().putString("layout", layout).apply(); }
    public boolean searchVisible() { return prefs.getBoolean("searchVisible", true); }
    SharedPreferences settings() { return prefs; }
    public void searchVisible(boolean visible) { prefs.edit().putBoolean("searchVisible", visible).apply(); }

    public void record(String app, long now) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("app", app); values.put("at", now);
            db.insertOrThrow("launches", null, values);
            db.delete("launches", "at < ?", new String[]{Long.toString(now - 30 * Ranking.DAY)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void statistics(AppEntry app, long now) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN at >= ? THEN 1 ELSE 0 END),0) FROM launches WHERE app = ? AND at >= ? AND at <= ?",
                new String[]{Long.toString(now - 7 * Ranking.DAY), app.id, Long.toString(now - 30 * Ranking.DAY), Long.toString(now)})) {
            cursor.moveToFirst();
            app.month = cursor.getInt(0); app.week = cursor.getInt(1); app.score = app.month + 2 * app.week;
        }
    }

    public void resetStatistics() { getWritableDatabase().delete("launches", null, null); }
    String exportStatistics(long now)throws JSONException{
        JSONArray events=new JSONArray();try(Cursor cursor=getReadableDatabase().rawQuery("SELECT app, at FROM launches WHERE at >= ? AND at <= ? GROUP BY app, at ORDER BY at",new String[]{Long.toString(now-30*Ranking.DAY),Long.toString(now)})){while(cursor.moveToNext()){if(events.length()>=4000)throw new JSONException("Больше 4000 событий: копия статистики слишком велика");events.put(new JSONObject().put("app",cursor.getString(0)).put("at",cursor.getLong(1)));}}
        return StatisticsBackup.document(events,now).toString();
    }
    void importStatistics(String json,long now)throws JSONException{
        JSONArray events=StatisticsBackup.validate(json,now).getJSONArray("events");SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{db.delete("launches",null,null);for(int i=0;i<events.length();i++){JSONObject event=events.getJSONObject(i);if(event.getLong("at")<now-30*Ranking.DAY)continue;ContentValues values=new ContentValues();values.put("app",event.getString("app"));values.put("at",event.getLong("at"));db.insertOrThrow("launches",null,values);}db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    public int priority(String app) { return prefs.getInt("priority:" + app, 0); }
    public List<Scenario> scenarios() {
        try { return Scenario.parse(prefs.getString("scenarios", "[]")); }
        catch (org.json.JSONException error) { throw new IllegalStateException("Не удалось прочитать сценарии", error); }
    }
    public String scenario(Category category) { return prefs.getString("scenario:" + category.id, ""); }
    public void statistics(List<AppEntry> apps, long now) {
        java.util.Map<String, AppEntry> lookup = new java.util.HashMap<>();
        for (AppEntry app : apps) { app.score = app.week = app.month = 0; lookup.put(app.id, app); }
        try (Cursor cursor = getReadableDatabase().rawQuery("SELECT app, COUNT(*), COALESCE(SUM(CASE WHEN at >= ? THEN 1 ELSE 0 END),0) FROM launches WHERE at >= ? AND at <= ? GROUP BY app",
                new String[]{Long.toString(now - 7 * Ranking.DAY), Long.toString(now - 30 * Ranking.DAY), Long.toString(now)})) {
            while (cursor.moveToNext()) { AppEntry app = lookup.get(cursor.getString(0)); if (app != null) { app.month = cursor.getInt(1); app.week = cursor.getInt(2); app.score = app.month + 2 * app.week; } }
        }
    }
}

