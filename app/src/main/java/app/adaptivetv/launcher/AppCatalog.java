package app.adaptivetv.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

public final class AppCatalog {
    private AppCatalog() {}

    public static List<AppEntry> load(Context context) {
        PackageManager pm = context.getPackageManager();
        LinkedHashMap<String, AppEntry> found = new LinkedHashMap<>();
        // TV front doors win over mobile front doors of the same package.
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(intent, 0)) {
                String pkg = info.activityInfo.packageName;
                if (pkg.equals(context.getPackageName()) || found.containsKey(pkg)) continue;
                found.put(pkg, new AppEntry(pkg, info.loadLabel(pm).toString(),
                        new ComponentName(pkg, info.activityInfo.name)));
            }
        }
        List<AppEntry> result = new ArrayList<>(found.values());
        result.sort(Comparator.comparing(a -> a.label, String.CASE_INSENSITIVE_ORDER));
        result.add(new AppEntry("@settings", "Настройки Android", null));
        return result;
    }
}

