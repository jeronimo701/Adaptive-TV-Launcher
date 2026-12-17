package app.adaptivetv.launcher;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Source settings are local to the TV: an input ID only has meaning on its firmware. */
final class TvSourcePreferences {
    static final String HEADER_ACTION = "rightHeaderAction";
    static final String SOURCES = "sources";
    static final String TORRENTS = "torrents";
    static final String[] PRESETS = {"ТВ-приставка", "Android TV", "Консоль", "Компьютер"};

    private final SharedPreferences prefs;

    TvSourcePreferences(SharedPreferences prefs) { this.prefs = prefs; }
    boolean enabled(String id) { return !prefs.getBoolean("disabledTvInput:" + id, false); }
    void setEnabled(String id, boolean enabled) {
        SharedPreferences.Editor edit = prefs.edit();
        if (enabled) edit.remove("disabledTvInput:" + id);
        else edit.putBoolean("disabledTvInput:" + id, true);
        edit.apply();
    }
    String alias(String id) { return prefs.getString("tvInputAlias:" + id, ""); }
    void setAlias(String id, String value) {
        String text = value == null ? "" : value.trim();
        SharedPreferences.Editor edit = prefs.edit();
        if (text.isEmpty()) edit.remove("tvInputAlias:" + id);
        else edit.putString("tvInputAlias:" + id, text);
        edit.apply();
    }
    String caption(TvSources.Input input) {
        String alias = alias(input.id());
        return alias.isEmpty() ? input.label() : alias;
    }
    List<TvSources.Input> visible(List<TvSources.Input> inputs) {
        List<TvSources.Input> result = new ArrayList<>();
        for (TvSources.Input input : inputs) if (enabled(input.id())) result.add(input);
        return result;
    }
    boolean torrentsInHeader() { return TORRENTS.equals(prefs.getString(HEADER_ACTION, SOURCES)); }
    void setTorrentsInHeader(boolean torrents) {
        SharedPreferences.Editor edit = prefs.edit();
        if (torrents) edit.putString(HEADER_ACTION, TORRENTS);
        else edit.remove(HEADER_ACTION);
        edit.apply();
    }
}