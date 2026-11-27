package app.adaptivetv.launcher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Bounded cards and compact actions for setup screens; independent of full-width settings rows. */
final class SetupUi {
    final Context context;final ThemePalette theme;final float scale;
    SetupUi(Context context){this.context=context;android.content.SharedPreferences prefs=context.getSharedPreferences("launcher",0);theme=new ThemePalette(prefs);scale=new UiTuning(prefs).textScale();}
    int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    LinearLayout column(){LinearLayout view=new LinearLayout(context);view.setOrientation(LinearLayout.VERTICAL);return view;}
    LinearLayout row(){LinearLayout view=new LinearLayout(context);view.setGravity(Gravity.CENTER_VERTICAL);return view;}
    TextView text(String value,int size,int color){TextView view=new TextView(context);view.setText(value);view.setTextSize(size*scale);view.setTextColor(color);FontChoice.apply(view);view.setIncludeFontPadding(false);view.setPadding(0,dp(3),0,dp(3));return view;}
    GradientDrawable shape(int fill,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(16));if(stroke!=0)d.setStroke(dp(2),stroke);return d;}
    StateListDrawable control(boolean primary){int fill=primary?theme.accent:theme.panel;StateListDrawable d=new StateListDrawable();d.addState(new int[]{-android.R.attr.state_enabled},shape(theme.panel,theme.line));d.addState(new int[]{android.R.attr.state_focused},shape(fill,theme.ink));d.addState(new int[]{android.R.attr.state_pressed},shape(primary?theme.accent:theme.selection,theme.ink));d.addState(new int[]{android.R.attr.state_selected},shape(fill,theme.accent));d.addState(new int[]{},shape(fill,primary?theme.accent:theme.line));return d;}
    Button button(String title,boolean primary,Runnable action){Button view=new Button(context);view.setText(title);FontChoice.apply(view);view.setAllCaps(false);view.setTextSize(15*scale);view.setGravity(Gravity.CENTER);view.setMinWidth(dp(112));view.setMinimumWidth(dp(112));view.setMinHeight(dp(48));view.setMinimumHeight(dp(48));view.setMaxLines(2);view.setPadding(dp(18),dp(10),dp(18),dp(10));view.setBackground(control(primary));focus(view);int ink=primary?(ThemePalette.contrast(theme.accent,Color.BLACK)>=4.5?Color.BLACK:Color.WHITE):theme.ink;view.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{theme.muted,ink}));view.setOnClickListener(v->action.run());view.setElevation(dp(theme.shadow==0?0:2));return view;}
    void focus(View view){StateListDrawable outline=new StateListDrawable();outline.addState(new int[]{android.R.attr.state_focused},new AccentOutline(view,theme,dp(16),dp(2)));outline.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));view.setForeground(outline);}
    void addAction(LinearLayout row,View button){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(4),dp(5),dp(4),dp(5));row.addView(button,p);}
    LinearLayout card(){LinearLayout card=column();card.setPadding(dp(20),dp(18),dp(20),dp(18));card.setBackground(shape(theme.panel,theme.line));card.setElevation(dp(theme.shadow==0?0:2));return card;}
    static void fullscreen(android.app.Activity activity){activity.getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);activity.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN);}
}
