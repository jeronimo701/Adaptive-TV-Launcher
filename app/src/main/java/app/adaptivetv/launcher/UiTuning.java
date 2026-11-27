package app.adaptivetv.launcher;

import android.content.SharedPreferences;

final class UiTuning {
    static final String[] KEYS = {"textScale", "rowHeight", "columnPercent", "tileWidth", "tileHeight", "spacing"};
    static final String[] LABELS = {"Размер текста, %", "Высота строки, dp", "Ширина категорий, %", "Ширина плитки, dp", "Высота плитки, dp", "Расстояние между элементами, dp"};
    static final int[] MIN = {80, 60, 20, 100, 44, 4};
    static final int[] MAX = {130, 110, 55, 240, 80, 20};
    static final int[] DEFAULT = {100, 60, 39, 144, 48, 4};
    final int[] values = DEFAULT.clone();
    UiTuning() { }
    UiTuning(SharedPreferences prefs) {
        for (int i = 0; i < KEYS.length; i++) values[i] = clamp(prefs.getInt("ui:" + KEYS[i], DEFAULT[i]), MIN[i], MAX[i]);
    }
    static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    float textScale() { return values[0] / 100f; }
    int rowHeight(boolean compact) { return Math.max(values[1], Math.round((compact ? 76 : 60) * textScale())); }
    float columnRatio() { return values[2] / 100f; }
    int tileWidth() { return values[3]; }
    int tileHeight() { return Math.max(values[4], Math.round(44 * textScale())); }
    int spacing() { return values[5]; }
    void save(SharedPreferences prefs) {
        SharedPreferences.Editor edit = prefs.edit();
        for (int i = 0; i < KEYS.length; i++) edit.putInt("ui:" + KEYS[i], values[i]);
        edit.apply();
    }
}
