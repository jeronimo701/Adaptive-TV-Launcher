package app.adaptivetv.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

final class TvSources {
    private TvSources() {}

    record Input(String id, String label, int state, int type, boolean passthrough) {
        String description() {
            String kind = typeLabel(type);
            return switch (state) {
                case TvInputManager.INPUT_STATE_CONNECTED -> kind + " · Подключён";
                case TvInputManager.INPUT_STATE_CONNECTED_STANDBY -> kind + " · Ожидание";
                case TvInputManager.INPUT_STATE_DISCONNECTED -> kind + " · Не подключён";
                default -> kind;
            };
        }
    }

    static List<Input> read(Context context) {
        TvInputManager manager = context.getSystemService(TvInputManager.class);
        List<Input> result = new ArrayList<>();
        if (manager == null) return result;
        for (TvInputInfo info : manager.getTvInputList()) {
            if (info.isHidden(context) || !supportedType(info.getType())) continue;
            String id = info.getId();
            int state;
            try { state = manager.getInputState(id); }
            catch (IllegalArgumentException e) { continue; } // Hot-unplugged during the snapshot.
            CharSequence custom = info.loadCustomLabel(context);
            CharSequence label = custom == null || custom.toString().trim().isEmpty() ? info.loadLabel(context) : custom;
            result.add(new Input(id, label == null || label.toString().trim().isEmpty() ? typeLabel(info.getType())
                    : label.toString(), state, info.getType(), info.isPassthroughInput()));
        }
        Collator collator = Collator.getInstance();
        result.sort((a, b) -> {
            int cmp = Integer.compare(a.type() == TvInputInfo.TYPE_TUNER ? 0 : a.type(),
                    b.type() == TvInputInfo.TYPE_TUNER ? 0 : b.type());
            if (cmp == 0) cmp = collator.compare(a.label(), b.label());
            return cmp == 0 ? a.id().compareTo(b.id()) : cmp;
        });
        return result;
    }

    static boolean supportedType(int type) {
        return switch (type) {
            case TvInputInfo.TYPE_TUNER, TvInputInfo.TYPE_HDMI, TvInputInfo.TYPE_COMPOSITE,
                    TvInputInfo.TYPE_SVIDEO, TvInputInfo.TYPE_SCART, TvInputInfo.TYPE_COMPONENT,
                    TvInputInfo.TYPE_VGA, TvInputInfo.TYPE_DVI, TvInputInfo.TYPE_DISPLAY_PORT -> true;
            default -> false;
        };
    }

    static String typeLabel(int type) {
        return switch (type) {
            case TvInputInfo.TYPE_TUNER -> "ТВ";
            case TvInputInfo.TYPE_HDMI -> "HDMI";
            case TvInputInfo.TYPE_COMPOSITE -> "AV";
            case TvInputInfo.TYPE_SVIDEO -> "S-Video";
            case TvInputInfo.TYPE_SCART -> "SCART";
            case TvInputInfo.TYPE_COMPONENT -> "Компонентный вход";
            case TvInputInfo.TYPE_VGA -> "VGA";
            case TvInputInfo.TYPE_DVI -> "DVI";
            case TvInputInfo.TYPE_DISPLAY_PORT -> "DisplayPort";
            default -> "Вход";
        };
    }

    static Intent stockTv(Context context, String passthroughId) {
        Intent request = new Intent(Intent.ACTION_VIEW, passthroughId == null
                ? TvContract.Channels.CONTENT_URI
                : TvContract.buildChannelUriForPassthroughInput(passthroughId));
        String mime = passthroughId == null ? TvContract.Channels.CONTENT_TYPE
                : TvContract.Channels.CONTENT_ITEM_TYPE;
        request.setDataAndType(request.getData(), mime);
        TreeMap<String, ComponentName> matches = new TreeMap<>();
        PackageManager pm = context.getPackageManager();
        for (ResolveInfo option : pm.queryIntentActivities(request, PackageManager.MATCH_DEFAULT_ONLY | PackageManager.GET_RESOLVED_FILTER)) {
            ActivityInfo info = option.activityInfo;
            if (info == null || info.applicationInfo == null || option.filter == null
                    || !declaresTvChannel(option, mime) || !info.exported || !info.enabled
                    || context.getPackageName().equals(info.packageName)
                    || (info.applicationInfo.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0
                    || (info.permission != null && context.checkSelfPermission(info.permission) != PackageManager.PERMISSION_GRANTED)) continue;
            ComponentName component = new ComponentName(info.packageName, info.name);
            matches.put(component.flattenToString(), component);
        }
        // Multiple qualified handlers are ambiguous: don't arbitrarily pick one.
        return matches.size() == 1 ? request.setComponent(matches.firstEntry().getValue()) : null;
    }

    private static boolean declaresTvChannel(ResolveInfo option, String mime) {
        for (int i = 0; i < option.filter.countDataTypes(); i++) {
            if (mime.equals(option.filter.getDataType(i))) return true;
        }
        return false;
    }

    static final String REMOTE_HINT = "Нажмите «Источник» (INPUT / SOURCE) на пульте телевизора.";
}