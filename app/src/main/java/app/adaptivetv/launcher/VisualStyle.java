package app.adaptivetv.launcher;

import android.content.SharedPreferences;

/** Local presets only; loading a style never performs IO or starts background work. */
final class VisualStyle {
    static final String[] BACKGROUNDS = {"charcoal", "midnight", "graphite", "aurora", "ocean", "dusk"};
    static final String[] LABELS = {"Угольный", "Полночь", "Графит", "Северное сияние", "Океан", "Сумерки"};
    static final String[] MOTIONS = {"off", "short", "smooth"};
    static final String[] MOTION_LABELS = {"Без анимаций", "Короткие", "Плавные"};
    static final String CARD_RADIUS_KEY="cardRadius";
    static final String CARD_RADIUS_DEFAULT="standard";
    static final String[] CARD_RADIUS_PRESETS={"less",CARD_RADIUS_DEFAULT,"more"};
    static final String[] CARD_RADIUS_LABELS={"Меньше","Как сейчас","Больше"};
    static int cardRadius(String id){return "less".equals(id)?10:"more".equals(id)?40:20;}
    private static final int[][] COLORS = {
            {0xff101416}, {0xff101726}, {0xff1b1b1e},
            {0xff102820, 0xff101416, 0xff152236},
            {0xff102633, 0xff101923, 0xff101416},
            {0xff2b1b30, 0xff1d1d30, 0xff101416}
    };
    final String background, motion;
    final int dim;
    VisualStyle(SharedPreferences prefs) {
        background = validBackground(prefs.getString("background", "charcoal")) ? prefs.getString("background", "charcoal") : "charcoal";
        motion = validMotion(prefs.getString("motion", "short")) ? prefs.getString("motion", "short") : "short";
        dim = UiTuning.clamp(prefs.getInt("backgroundDim", 0), 0, 60);
    }
    static boolean validBackground(String id) { return index(BACKGROUNDS, id) >= 0; }
    static boolean validMotion(String id) { return index(MOTIONS, id) >= 0; }
    static int index(String[] values, String value) { for(int i=0;i<values.length;i++) if(values[i].equals(value)) return i; return -1; }
    static int duration(String mode, boolean systemEnabled) {
        return !systemEnabled || mode.equals("off") ? 0 : mode.equals("smooth") ? 150 : 80;
    }
    static int[] colors(String id, int dim) {
        int index=index(BACKGROUNDS,id); int[] colors=COLORS[index<0?0:index].clone();
        for(int i=0;i<colors.length;i++)colors[i]=dimColor(colors[i],dim);
        return colors;
    }
    static int dimColor(int c,int dim){int light=100-UiTuning.clamp(dim,0,60);return 0xff000000|(((c>>16)&255)*light/100)<<16|(((c>>8)&255)*light/100)<<8|(c&255)*light/100;}
}
