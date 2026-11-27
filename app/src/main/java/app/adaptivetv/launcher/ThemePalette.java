package app.adaptivetv.launcher;

import android.content.SharedPreferences;

/** Portable theme settings; no images, libraries or background tasks. */
final class ThemePalette {
    static final String[] IDS={"deck","arctic","forest","iris","sakura","sand","eink","amoled"};
    static final String[] LABELS={"Deck · Neon Orange","Арктика","Лес","Ирис","Сакура","Песок","Электронная бумага","AMOLED"};
    static final String[] EFFECTS={"solid","gradient","shimmer","rainbow"};
    static final String[] EFFECT_LABELS={"Однотонная рамка","Статичный градиент","Плавный перелив","Радуга"};
    static final String[] COLOR_KEYS={"themeBackgroundColor","themeSurfaceColor","themeTextColor","themeMutedColor","themeAccentColor"};
    static final String[] KEYS={"themeId","iconBorderColor","iconGradientColor","iconEffect","iconSpeed","shadow","themeBackgroundColor","themeSurfaceColor","themeTextColor","themeMutedColor","themeAccentColor"};
    private static final int[] ACCENTS={0xffff9800,0xff71caff,0xff87d9a1,0xffb79aff,0xffffa6c7,0xffe7c480,0xff303030,0xffffb247};
    private static final int[] SECONDARY={0xffffcf70,0xffa79aff,0xff75d5cb,0xffff9ccf,0xffbaa7ff,0xffffa67e,0xff838383,0xffa88aff};
    final String id,effect;final boolean outline;
    final int bg,panel,line,ink,muted,accent,secondary,border,selection,shadow,speed;
    ThemePalette(SharedPreferences prefs) { this(prefs.getAll()); }
    ThemePalette(java.util.Map<String,?> prefs) {
        String chosen=value(prefs,"themeId","deck"); id=validId(chosen)?chosen:"deck";boolean legacy=id.equals("amoled");int index=VisualStyle.index(IDS,canonical(id));
        outline=value(prefs,"controlStyle","outline").equals("outline");
        accent=color(value(prefs,"themeAccentColor",""),(legacy?0xffffb247:ACCENTS[index]));secondary=color(value(prefs,"iconGradientColor",""),(legacy?0xffa88aff:SECONDARY[index]));border=color(value(prefs,"iconBorderColor",""),accent);
        bg=color(value(prefs,"themeBackgroundColor",""),id.equals("eink")?0xffdadada:legacy?0xff000000:0xff080808);panel=color(value(prefs,"themeSurfaceColor",""),id.equals("eink")?0xffeeeeee:legacy?0xff080808:outline?0xff0d0d0d:0xff191919);line=id.equals("eink")?0xff858585:0xff39362f;
        ink=color(value(prefs,"themeTextColor",""),id.equals("eink")?0xff1b1b1b:0xfff2f1ed);muted=color(value(prefs,"themeMutedColor",""),id.equals("eink")?0xff505050:0xffa7a59f);
        selection=outline?panel:0xff000000|blend(panel,accent,18);
        String mode=value(prefs,"iconEffect","solid");effect=validEffect(mode)?mode:"solid";
        shadow=UiTuning.clamp(value(prefs,"shadow",id.equals("eink")?0:12),0,24);speed=UiTuning.clamp(value(prefs,"iconSpeed",6),2,12);
    }
    private static String value(java.util.Map<String,?> prefs,String key,String fallback){Object value=prefs.get(key);return value instanceof String?(String)value:fallback;}
    private static int value(java.util.Map<String,?> prefs,String key,int fallback){Object value=prefs.get(key);return value instanceof Integer?(int)value:fallback;}
    private static int blend(int base,int top,int amount){int result=0;for(int shift:new int[]{16,8,0})result|=((((base>>shift)&255)*(100-amount)+((top>>shift)&255)*amount)/100)<<shift;return result;}
    static String canonical(String value){return value;}
    static boolean validId(String value){return VisualStyle.index(IDS,canonical(value))>=0;}
    static boolean validEffect(String value){return VisualStyle.index(EFFECTS,value)>=0;}
    static boolean validColor(String value){return value.isEmpty()||value.matches("#[A-Fa-f0-9]{6}");}
    static int color(String value,int fallback){return validColor(value)&&!value.isEmpty()?(int)(0xff000000L|Long.parseLong(value.substring(1),16)):fallback;}
    static int defaultAccent(String id){if(id.equals("amoled"))return 0xffffb247;int index=VisualStyle.index(IDS,canonical(id));return ACCENTS[index<0?0:index];}
    static void validateColors(org.json.JSONObject values)throws org.json.JSONException{
        for(String key:COLOR_KEYS)if(values.has(key)&&(!(values.get(key) instanceof String)||!validColor(values.getString(key))))throw new org.json.JSONException("Цвет темы: #RRGGBB или пусто");
        ThemePalette palette=new ThemePalette(jsonMap(values));int bg=palette.bg,surface=palette.panel,text=palette.ink,muted=palette.muted,accent=palette.accent;
        if(contrast(text,bg)<4.5||contrast(text,surface)<4.5||contrast(muted,bg)<4.5||contrast(muted,surface)<4.5||contrast(text,0xff000000|blend(surface,accent,18))<4.5||contrast(accent,surface)<3)throw new org.json.JSONException("Цвета слишком близки: сохраните читаемость текста и фокуса");
    }
    private static java.util.Map<String,Object> jsonMap(org.json.JSONObject values)throws org.json.JSONException{java.util.Map<String,Object> map=new java.util.HashMap<>();for(java.util.Iterator<String> keys=values.keys();keys.hasNext();){String key=keys.next();map.put(key,values.get(key));}return map;}
    static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    static int photoOverlay(int ink,int dim){int base=contrast(ink,0xffffffff)>contrast(ink,0xff000000)?0xffffffff:0xff000000;return photoOverlay(ink,ink,base,dim);}
    static int photoOverlay(int ink,int muted,int base,int dim){int alpha=90;for(;alpha<255;alpha++){int low=photoBound(base,alpha,false),high=photoBound(base,alpha,true);if(rangeContrast(ink,low,high)>=4.5&&rangeContrast(muted,low,high)>=4.5)break;}alpha+=(255-alpha)*UiTuning.clamp(dim,0,60)/100;return (alpha<<24)|(base&0xffffff);}
    private static int photoBound(int color,int alpha,boolean white){int result=0xff000000;for(int shift:new int[]{16,8,0}){int channel=(((color>>shift)&255)*alpha+(white?255*(255-alpha):0))/255;result|=channel<<shift;}return result;}
    private static double rangeContrast(int ink,int low,int high){double value=luminance(ink);if(value>=luminance(low)&&value<=luminance(high))return 1;return Math.min(contrast(ink,low),contrast(ink,high));}
    private static double luminance(int c){double value=0;double[] weights={.2126,.7152,.0722};int i=0;for(int shift:new int[]{16,8,0}){double v=((c>>shift)&255)/255.0;value+=weights[i++]*(v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4));}return value;}
    boolean animated(){return effect.equals("shimmer")||effect.equals("rainbow");}
    int style(){switch(id){case "arctic":return R.style.ThemeArctic;case "forest":return R.style.ThemeForest;case "iris":return R.style.ThemeIris;case "sakura":return R.style.ThemeSakura;case "sand":return R.style.ThemeSand;case "eink":return R.style.ThemeEink;case "amoled":return R.style.ThemeAmoled;default:return R.style.AppTheme;}}
}
