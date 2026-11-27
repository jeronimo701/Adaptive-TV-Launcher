package app.adaptivetv.launcher;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Test double for disk preferences, including a failed commit after a memory update. */
final class MemoryPreferences implements SharedPreferences {
    final Map<String, Object> values = new HashMap<>();
    boolean failNextCommit;
    @Override public Map<String, ?> getAll() { return new HashMap<>(values); }
    @Override public String getString(String key, String fallback) { return (String)values.getOrDefault(key, fallback); }
    @SuppressWarnings("unchecked") @Override public Set<String> getStringSet(String key, Set<String> fallback) { return new HashSet<>((Set<String>)values.getOrDefault(key, fallback)); }
    @Override public int getInt(String key, int fallback) { return (int)values.getOrDefault(key, fallback); }
    @Override public long getLong(String key, long fallback) { return (long)values.getOrDefault(key, fallback); }
    @Override public float getFloat(String key, float fallback) { return (float)values.getOrDefault(key, fallback); }
    @Override public boolean getBoolean(String key, boolean fallback) { return (boolean)values.getOrDefault(key, fallback); }
    @Override public boolean contains(String key) { return values.containsKey(key); }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { }
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { }
    @Override public Editor edit() {
        return new Editor() {
            final Map<String, Object> changes = new HashMap<>();
            final Set<String> removed = new HashSet<>(); boolean clear;
            @Override public Editor putString(String key, String value) { changes.put(key, value); return this; }
            @Override public Editor putStringSet(String key, Set<String> value) { changes.put(key, new HashSet<>(value)); return this; }
            @Override public Editor putInt(String key, int value) { changes.put(key, value); return this; }
            @Override public Editor putLong(String key, long value) { changes.put(key, value); return this; }
            @Override public Editor putFloat(String key, float value) { changes.put(key, value); return this; }
            @Override public Editor putBoolean(String key, boolean value) { changes.put(key, value); return this; }
            @Override public Editor remove(String key) { removed.add(key); return this; }
            @Override public Editor clear() { clear = true; return this; }
            @Override public boolean commit() {
                if (clear) values.clear();
                for (String key : removed) values.remove(key);
                values.putAll(changes);
                if (failNextCommit) { failNextCommit = false; return false; }
                return true;
            }
            @Override public void apply() { commit(); }
        };
    }
}
