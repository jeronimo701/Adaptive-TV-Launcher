package app.adaptivetv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.WeakHashMap;

/** Shared styling for utility screens. Repaints in place without replacing focus or user input. */
final class ScreenStyle implements SharedPreferences.OnSharedPreferenceChangeListener {
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Set<Button> centeredActions=Collections.newSetFromMap(new WeakHashMap<>());
    void centerAction(Button button){centeredActions.add(button);}
    private final Set<TextView> accents=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<TextView> muted=Collections.newSetFromMap(new IdentityHashMap<>());
    private final WeakHashMap<TextView,Float> sizes=new WeakHashMap<>();
    private final Set<TextView> resultRows=Collections.newSetFromMap(new WeakHashMap<>());
    private final ArrayList<AlertDialog> dialogs=new ArrayList<>();
    private ThemePalette theme;
    private UiTuning tuning;
    private VisualStyle visual;
    private View root;
    private boolean listening;
    private final Runnable refresh=this::apply;
    ScreenStyle(Activity activity){this.activity=activity;prefs=activity.getSharedPreferences("launcher",Activity.MODE_PRIVATE);load();}
    private void load(){theme=new ThemePalette(prefs);tuning=new UiTuning(prefs);visual=new VisualStyle(prefs);}
    int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    int accent(){return theme.accent;}
    int ink(){return theme.ink;}
    int muted(){return theme.muted;}
    void accent(TextView view){accents.add(view);muted.remove(view);}
    void muted(TextView view){muted.add(view);accents.remove(view);}
    void attach(View root){this.root=root;apply();}
    void resume(){if(!listening){prefs.registerOnSharedPreferenceChangeListener(this);listening=true;}apply();}
    void pause(){if(listening){prefs.unregisterOnSharedPreferenceChangeListener(this);listening=false;}handler.removeCallbacks(refresh);}
    void close(){pause();for(AlertDialog dialog:new ArrayList<>(dialogs))dialog.dismiss();dialogs.clear();sizes.clear();resultRows.clear();centeredActions.clear();accents.clear();muted.clear();root=null;}
    @Override public void onSharedPreferenceChanged(SharedPreferences prefs,String key){
        if(key==null || RuntimeOptions.managed(key) || key.startsWith("ui:") || key.equals("background") || key.equals("backgroundDim") || key.equals("motion") || java.util.Arrays.asList(ThemePalette.KEYS).contains(key)){handler.removeCallbacks(refresh);handler.post(refresh);}
    }
    private Drawable shape(int fill,int border){GradientDrawable drawable=new GradientDrawable();drawable.setColor(fill);drawable.setCornerRadius(dp(20));if(border!=0)drawable.setStroke(dp(1),border);return drawable;}
    private StateListDrawable interactive(){StateListDrawable drawable=new StateListDrawable();drawable.addState(new int[]{android.R.attr.state_focused,android.R.attr.state_window_focused},shape(theme.selection,0));drawable.addState(new int[]{android.R.attr.state_pressed},shape(theme.selection,theme.accent));drawable.addState(new int[]{},shape(theme.panel,theme.line));return drawable;}
    Drawable selector(){GradientDrawable outline=(GradientDrawable)shape(Color.TRANSPARENT,theme.accent);outline.setStroke(dp(2),theme.accent);return outline;}
    private void text(TextView view){Float base=sizes.get(view);if(base==null){base=view.getTextSize()/activity.getResources().getDisplayMetrics().scaledDensity;if(Boolean.TRUE.equals(view.getTag(R.id.text_already_scaled)))base/=tuning.textScale();sizes.put(view,base);}view.setTextSize(base*tuning.textScale());Object role=view.getTag(R.id.text_role);view.setTextColor(accents.contains(view)||"accent".equals(role)?theme.accent:muted.contains(view)||"muted".equals(role)?theme.muted:theme.ink);}
    void result(TextView view){resultRows.add(view);text(view);view.setBackground(shape(theme.panel,theme.line));view.setPadding(dp(18),dp(14),dp(18),dp(14));view.setMinHeight(dp(76));view.setMaxLines(4);view.setEllipsize(android.text.TextUtils.TruncateAt.END);}
    android.widget.LinearLayout fields(EditText... inputs){
        android.widget.LinearLayout box=new android.widget.LinearLayout(activity);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(8),dp(20),dp(8));
        for(int i=0;i<inputs.length;i++){
            android.widget.LinearLayout.LayoutParams size=new android.widget.LinearLayout.LayoutParams(-1,-2);
            if(i>0)size.topMargin=dp(8);
            box.addView(inputs[i],size);
        }
        return box;
    }
    private void paint(View view){
        if(view instanceof TvSourceCheckBox)return; // This control paints its own focused frame and check mark.
        if(view instanceof TextView){FontChoice.apply((TextView)view);if(resultRows.contains(view))result((TextView)view);else text((TextView)view);}
        ColorStateList colors=new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{theme.accent,theme.muted});
        if(view instanceof CompoundButton){((CompoundButton)view).setButtonTintList(colors);}
        else if(view instanceof Button){Button button=(Button)view;button.setAllCaps(false);button.setGravity(centeredActions.contains(button)?Gravity.CENTER:Gravity.START|Gravity.CENTER_VERTICAL);button.setMinHeight(dp(52));button.setMinimumHeight(dp(52));button.setPadding(dp(18),dp(10),dp(18),dp(10));button.setBackground(interactive());AccentOutline.attach(button,theme,dp(20),dp(2));button.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{theme.muted,theme.ink}));button.setElevation(dp(theme.shadow==0?0:1));}
        else if(view instanceof EditText){EditText input=(EditText)view;input.setDefaultFocusHighlightEnabled(false);input.setHintTextColor(theme.muted);input.setBackground(interactive());input.setPadding(dp(16),dp(10),dp(16),dp(10));input.setMinHeight(dp(52));input.setBackgroundTintList(null);}
        if(view instanceof EditText||view instanceof CompoundButton)AccentOutline.attach(view,theme,dp(20),dp(2));
        if(view instanceof CheckedTextView)((CheckedTextView)view).setCheckMarkTintList(colors);
        if(view instanceof ListView){ListView list=(ListView)view;list.setSelector(new AccentOutline(list,theme,dp(20),dp(2)));list.setDefaultFocusHighlightEnabled(false);list.setDrawSelectorOnTop(true);if(!(list.getOnFocusChangeListener() instanceof InvalidateListFocus))list.setOnFocusChangeListener(new InvalidateListFocus(list.getOnFocusChangeListener()));list.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(dp(8));}
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)paint(((ViewGroup)view).getChildAt(i));
    }
    private record InvalidateListFocus(View.OnFocusChangeListener previous) implements View.OnFocusChangeListener {
        @Override public void onFocusChange(View list,boolean focused){
            list.invalidate();
            if(previous!=null)previous.onFocusChange(list,focused);
        }
    }
    void apply(){
        if(activity.isDestroyed())return;load();
        if(root!=null){int[] colors=VisualStyle.colors(visual.background,visual.dim);Drawable fallback=visual.background.equals("charcoal")?new android.graphics.drawable.ColorDrawable(VisualStyle.dimColor(theme.bg,visual.dim)):colors.length==1?new android.graphics.drawable.ColorDrawable(colors[0]):new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);DayWallpaper.get(activity).bind(root,fallback);paint(root);WindowFocus.tvTargets(root,prefs.getString("inputMode","auto").equals("tv"));}
        for(AlertDialog dialog:new ArrayList<>(dialogs))if(dialog.isShowing())decorate(dialog);
    }
    AlertDialog.Builder dialog(String title){
        return new AlertDialog.Builder(new ContextThemeWrapper(activity,theme.style())){
            @Override public AlertDialog create(){AlertDialog dialog=super.create();dialogs.add(dialog);dialog.setOnDismissListener(d->dialogs.remove(dialog));return dialog;}
        }.setTitle(title);
    }
    void show(AlertDialog dialog){dialog.show();decorate(dialog);}
    void decorate(AlertDialog dialog){if(dialog.getWindow()==null)return;dialog.getWindow().setBackgroundDrawable(shape(theme.panel,theme.line));dialog.getWindow().getDecorView().setElevation(dp(theme.shadow));if(VisualStyle.duration(visual.motion,android.animation.ValueAnimator.areAnimatorsEnabled())==0)dialog.getWindow().setWindowAnimations(0);View decor=dialog.getWindow().getDecorView();paint(decor);WindowFocus.tvTargets(decor,prefs.getString("inputMode","auto").equals("tv"));}
}
