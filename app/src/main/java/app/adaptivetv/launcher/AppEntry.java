package app.adaptivetv.launcher;

import android.content.ComponentName;

public final class AppEntry {
    public final String id;
    public final String label;
    public final ComponentName component;
    public int score;
    public int week;
    public int month;

    public AppEntry(String id, String label, ComponentName component) {
        this.id = id;
        this.label = label;
        this.component = component;
    }
}

