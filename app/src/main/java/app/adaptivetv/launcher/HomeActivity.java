package app.adaptivetv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.InputDevice;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.SeekBar;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends Activity implements WebRuntime.RemoteTarget {
    private int BG = 0xff080808, PANEL = 0xff191919, INK = 0xfff2f1ed;
    private int MUTED = 0xffa7a59f, ACCENT = 0xffff9800, DARK = 0xff080808;
    private ThemePalette theme;
    private ScreenStyle dialogStyle;
    private String uiSignature="";
    private String signature(){java.util.Map<String,Object> values=new java.util.TreeMap<>();for(java.util.Map.Entry<String,?> entry:store.settings().getAll().entrySet())if(SettingsBackup.managed(entry.getKey()))values.put(entry.getKey(),entry.getValue());return values.toString();}
    private final List<LauncherIcon> icons=new ArrayList<>();
    private android.animation.ValueAnimator iconAnimator;
    private final List<AlertDialog> dialogs=new ArrayList<>();
    private FloatingPanel appPanel;
    private LinearLayout appPanelList;
    private final List<View> appPanelRows=new ArrayList<>();
    private boolean panelLaunching;
    private boolean renderedOverlay;

    private LauncherIcon icon(String name){LauncherIcon view=new LauncherIcon(this,name,theme);icons.add(view);return view;}
    private void stopIconMotion(){if(iconAnimator!=null){iconAnimator.cancel();iconAnimator=null;}}
    private void updateIconMotion(){
        icons.removeIf(view->!view.isAttachedToWindow() && (root==null || view.getRootView()!=root.getRootView()));
        boolean animate=resumed && theme!=null && theme.animated() && motionDuration()>0;
        if(!animate){stopIconMotion();return;}
        boolean visible=false;for(LauncherIcon view:icons)if(view.isShown()&&view.hasWindowFocus()){visible=true;break;}
        if(!visible){stopIconMotion();return;}if(iconAnimator!=null)return;
        iconAnimator=android.animation.ValueAnimator.ofFloat(0,1);iconAnimator.setDuration(theme.speed*1000L);iconAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);iconAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
        iconAnimator.addUpdateListener(animation->{if(!resumed || !android.animation.ValueAnimator.areAnimatorsEnabled()){stopIconMotion();return;}float phase=(float)animation.getAnimatedValue();for(LauncherIcon view:icons)if(view.isShown()&&view.hasWindowFocus())view.phase(phase);});iconAnimator.start();
    }
    private void dismissDialogs(){
        List<AlertDialog> closing=new ArrayList<>(dialogs);boolean hadApps=appPanel!=null;
        dialogs.clear();activeDialog=null;appPanel=null;appPanelList=null;appPanelRows.clear();
        if(hadApps&&!panelLaunching){alternativeMode=false;selectedApp=0;}
        for(AlertDialog window:closing){if(window instanceof FloatingPanel)((FloatingPanel)window).dismissNow();else window.dismiss();}
    }
    private void trackDialog(AlertDialog window){
        View previousFocus=activeDialog==null?getCurrentFocus():activeDialog.getCurrentFocus();
        dialogs.add(window);activeDialog=window;if(ready)render();
        if(window instanceof FloatingPanel){
            FloatingPanel panel=(FloatingPanel)window;
            panel.input=this::updateInput;
            panel.keyInput=this::noteRemoteHint;
        }
        window.setOnKeyListener((d,code,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN){if(!(window instanceof FloatingPanel))noteRemoteHint(code);if(WindowFocus.navigation(code)){updateInput(false);WindowFocus.restore(window.getWindow().getDecorView(),null);}}return false;});
        window.setOnDismissListener(d->{if(!dialogs.remove(window))return;if(activeDialog==window)activeDialog=dialogs.isEmpty()?null:dialogs.get(dialogs.size()-1);
            if(appPanel==window){appPanel=null;appPanelList=null;appPanelRows.clear();if(!panelLaunching){alternativeMode=false;selectedApp=0;if(ready&&!isDestroyed())render();}}
            if(ready&&!isDestroyed())render();
            AlertDialog expected=activeDialog;int generation=homeGeneration;
            handler.post(()->{if(!isDestroyed()&&resumed&&generation==homeGeneration&&activeDialog==expected&&!touchInput())restoreFocus(previousFocus);});
            handler.post(()->{if(dialogs.isEmpty()&&resumed&&!isDestroyed()&&!uiSignature.equals(signature()))buildUi();else updateIconMotion();});
        });
    }
    private LinearLayout panelContent(String title){LinearLayout content=column();content.setPadding(dp(18),dp(18),dp(18),dp(18));content.setBackground(surface(PANEL,theme.line));content.setElevation(dp(theme.shadow));content.setClipToOutline(true);TextView heading=text(title,23,INK);heading.setTypeface(heading.getTypeface(),Typeface.BOLD);heading.setPadding(dp(6),dp(4),dp(6),dp(18));content.addView(heading);return content;}
    private LinearLayout panelRow(String title,String subtitle,String glyph){
        LinearLayout row=horizontal();row.setPadding(dp(10),dp(8),dp(10),dp(8));row.setMinimumHeight(dp(64));row.setBackground(surface(PANEL,0));
        row.addView(icon(glyph),new LinearLayout.LayoutParams(dp(40),dp(40)));LinearLayout labels=column();labels.setGravity(Gravity.CENTER_VERTICAL);labels.setPadding(dp(12),0,0,0);
        TextView caption=text(title,17,INK);caption.setMaxLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);labels.addView(caption);if(subtitle!=null){TextView sub=text(subtitle,12,MUTED);labels.addView(sub);}row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));actionable(row); singleFocusOutline(row);
        row.setOnFocusChangeListener((v,focused)->{v.setBackground(surface(focused?theme.selection:PANEL,0));handler.post(this::updateIconMotion);});return row;
    }
    private void showAppPanel(){
        if(appPanel!=null&&appPanel.isShowing()){focusAppPanel();return;}
        int initialSelection=selectedApp;
        LinearLayout content=panelContent(currentCategory().title);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);appPanelList=column();scroll.addView(appPanelList);content.addView(scroll,new LinearLayout.LayoutParams(-1,-2));appPanelRows.clear();
        List<AppEntry> entries=currentApps();for(int i=0;i<entries.size();i++){final int index=i;AppEntry app=entries.get(i);
            LinearLayout row=panelRow(app.label,i==0?(store.pin(currentCategory()).equals(app.id)?"Основное · закреплено":"Основное · по релевантности"):"Приоритет "+(i+1),"tv");row.setAlpha(Math.max(.40f,1f-i*.16f));
            row.setOnFocusChangeListener((v,focused)->{v.setAlpha(focused?1:Math.max(.40f,1f-index*.16f));v.setBackground(surface(focused?theme.selection:PANEL,0));if(focused){selectedApp=index;alternativeMode=true;render();}handler.post(this::updateIconMotion);});
            row.setOnClickListener(v->{selectedApp=index;panelLaunching=true;dismissDialogs();panelLaunching=false;launchSelected();});row.setOnLongClickListener(v->{selectedApp=index;showQuickCategoryActions();return true;});appPanelList.addView(row,new LinearLayout.LayoutParams(-1,-2));appPanelRows.add(row);
        }
        TextView close=text("← / Назад — к категории",12,MUTED);close.setPadding(dp(4),dp(14),dp(4),0);content.addView(close);
        appPanel=new FloatingPanel(this,content,true,motionDuration());trackDialog(appPanel);appPanel.setOnKeyListener((d,code,event)->{
            if(code==KeyEvent.KEYCODE_DPAD_LEFT || code==KeyEvent.KEYCODE_BACK){if(event.getAction()==KeyEvent.ACTION_UP)appPanel.dismiss();return true;}
            if(code==KeyEvent.KEYCODE_DPAD_RIGHT){if(event.getAction()==KeyEvent.ACTION_DOWN){selectedApp=Math.min(selectedApp+1,appPanelRows.size()-1);focusAppPanel();}return true;}return false;
        });appPanel.show();selectedApp=initialSelection;focusAppPanel();handler.post(this::updateIconMotion);
    }
    private void focusAppPanel(){if(selectedApp<appPanelRows.size()){View row=appPanelRows.get(selectedApp);WindowFocus.restore(appPanel.getWindow().getDecorView(),row);row.post(()->row.requestRectangleOnScreen(new Rect(0,0,row.getWidth(),row.getHeight()),!smoothScroll()));}}
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final RemoteHintTimer remoteHint = new RemoteHintTimer(new RemoteHintTimer.Queue(){
        @Override public void after(Runnable task,long delay){handler.postDelayed(task,delay);}
        @Override public void cancel(Runnable task){handler.removeCallbacks(task);}
    },this::showRemoteHint);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LauncherStore store;
    private List<Category> categories = new ArrayList<>();
    private List<AppEntry> apps = new ArrayList<>();
    private List<List<AppEntry>> ranked = new ArrayList<>();
    private final List<LinearLayout> rowViews = new ArrayList<>();
    private final List<TextView> titles = new ArrayList<>();
    private final List<TextView> subtitles = new ArrayList<>();
    private final List<LinearLayout> inlineApps = new ArrayList<>();
    private final List<TextView> choiceButtons = new ArrayList<>();
    private LinearLayout root, navigation, hero, alternatives;
    private TextView clock, heroCategory, heroName, heroMode, status, menuButton, searchButton, hints;
    private Button launchButton, otherButton;
    private ScrollView navScroll;
    private ScrollView heroScroll;
    private LinearLayout heroActions;
    private android.animation.ValueAnimator splitAnimator;
    private float splitPhase;
    private boolean splitRaised;
    private boolean split(){return layout.equals("split");}
    private void splitPhase(float phase){splitPhase=phase;if(!split()||navScroll==null||heroScroll==null)return;float ratio=SplitLayout.categoryRatio(tuning.columnRatio(),phase);LinearLayout.LayoutParams left=(LinearLayout.LayoutParams)navScroll.getLayoutParams(),right=(LinearLayout.LayoutParams)heroScroll.getLayoutParams();left.weight=ratio;right.weight=1-ratio;navScroll.setLayoutParams(left);heroScroll.setLayoutParams(right);navScroll.setAlpha(1-.25f*phase);heroScroll.setElevation(dp(theme.shadow)*phase);heroScroll.setTranslationX(-dp(5)*phase);}
    private void updateSplit(){if(!split())return;boolean raised=alternativeMode;if(raised==splitRaised){if(splitAnimator==null)splitPhase(raised?1:0);return;}splitRaised=raised;if(splitAnimator!=null){splitAnimator.cancel();splitAnimator=null;}float target=raised?1:0;if(motionDuration()==0){splitPhase(target);return;}splitAnimator=android.animation.ValueAnimator.ofFloat(splitPhase,target);splitAnimator.setDuration(motionDuration());splitAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());splitAnimator.addUpdateListener(a->splitPhase((float)a.getAnimatedValue()));splitAnimator.start();}
    private void stopSplit(){if(splitAnimator!=null){splitAnimator.cancel();splitAnimator=null;}if(tuning!=null&&theme!=null)splitPhase(alternativeMode?1:0);}
    private HorizontalScrollView alternativeScroll;
    private int selectedRow = 1, selectedApp = 0, loadGeneration = 0;
    private boolean alternativeMode, ready, holdTriggered, confirmDown, resumed;
    private int homeGeneration;
    private boolean compact, touchMode, lastTouch, gestureCaptured, gestureRejected;
    private String inputMode(){return store.settings().getString("inputMode","auto");}
    private boolean touchInput(){return RuntimeOptions.touch(inputMode(),lastTouch);}
    private void updateHomeFocusTargets(){
        WindowFocus.tvTargets(root,inputMode().equals("tv"));
        if(menuButton!=null) {
            menuButton.setFocusableInTouchMode(false);
            menuButton.setFocusable(false);
        }
    }
    private void updateInput(boolean touch){wakeIdle();lastTouch=touch;touchMode=touchInput();updateHints();if(touch)remoteHint.touch();}
    private void noteRemoteHint(int code){
        if(WindowFocus.navigation(code)||isConfirm(code)||code==KeyEvent.KEYCODE_MENU
                ||code==KeyEvent.KEYCODE_BACK||code==KeyEvent.KEYCODE_HOME||code==KeyEvent.KEYCODE_SEARCH)remoteHint.input();
    }
    private void showRemoteHint(boolean visible,boolean animated){
        if(hints==null)return;
        hints.animate().cancel();
        float target=visible?RemoteHintTimer.SHOWN_ALPHA:0f;
        hints.setImportantForAccessibility(visible?View.IMPORTANT_FOR_ACCESSIBILITY_YES:View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(animated&&android.animation.ValueAnimator.areAnimatorsEnabled()&&motionDuration()>0)
            hints.animate().alpha(target).setDuration(RemoteHintTimer.FADE_MS).start();
        else hints.setAlpha(target);
    }
    private void restoreFocus(View preferred){if(activeDialog!=null){if(activeDialog.isShowing()&&!(activeDialog instanceof FloatingPanel&&((FloatingPanel)activeDialog).closing()))WindowFocus.restore(activeDialog.getWindow().getDecorView(),preferred!=null?preferred:activeDialog.getListView());}else if(root!=null)WindowFocus.restore(root,preferred!=null?preferred:selectedRow<rowViews.size()?rowViews.get(selectedRow):null);}
    private float gestureX, gestureY;
    private int gestureRow = -1;
    private String layout;
    private UiTuning tuning;
    private VisualStyle visualStyle;
    private int renderedRow=-1;
    private String renderedApp="";
    private boolean renderedAlternatives;
    private final List<android.graphics.drawable.Drawable> rowSurfaces = new ArrayList<>();
    private ScenarioRunner scenarioRunner;
    private String scenarioNotice;
    private AlertDialog activeDialog;
    private String pendingBackup;
    private static final int EXPORT_SETTINGS = 4101, IMPORT_SETTINGS = 4102;
    private final Runnable hold = () -> { if (confirmDown) { holdTriggered = true; showQuickCategoryActions(); } };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
            if (resumed) handler.postDelayed(this, 15_000);
        }
    };
    private final BroadcastReceiver packageChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { if (resumed) loadInventory(); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new LauncherStore(this); layout = store.layout(); categories = store.categories();
        boolean firstRun=!store.settings().getBoolean("onboardingDone",false)&&!store.settings().getBoolean("inventoryReady",false);
        if(isHomeIntent(getIntent()))selectedRow=RuntimeOptions.homeRow(store.settings(),categories);
        else if(state==null)selectedRow=RuntimeOptions.initialRow(store.settings(),categories);
        VpnSupport vpnSupport=new VpnSupport(this);
        scenarioRunner = new ScenarioRunner(new ScenarioRunner.Host() {
            public long now() { return android.os.SystemClock.elapsedRealtime(); }
            public boolean foreground() { return resumed && !isDestroyed(); }
            public boolean vpn() {
                android.net.ConnectivityManager manager=getSystemService(android.net.ConnectivityManager.class);
                if(manager==null) return false;
                for(android.net.Network network:manager.getAllNetworks()) { android.net.NetworkCapabilities caps=manager.getNetworkCapabilities(network); if(caps!=null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) return true; }
                return false;
            }
            public boolean launch(String id) { for(AppEntry app:apps) if(app.id.equals(id)) return HomeActivity.this.launch(app); return false; }
            public int connectVpn(){int result=vpnSupport.connect();if(result==1)recordLaunch(store.settings().getString("vpnApp",""),System.currentTimeMillis());return result;}public String vpnError(){return vpnSupport.error();}
            public void post(Runnable task,long delay) { handler.postDelayed(task,delay); }
            public void remove(Runnable task) { handler.removeCallbacks(task); }
            public void changed(String state,String message) { scenarioNotice=message; if(status!=null) status.setText(message); }
        });
        WebRuntime.get(this).attach(this);
        if (state != null) pendingBackup = state.getString("pendingBackup");
        if (state != null && !isHomeIntent(getIntent())) selectedRow = Math.max(0, Math.min(categories.size() - 1, state.getInt("row", 1)));
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        buildUi();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED); filter.addAction(Intent.ACTION_PACKAGE_REMOVED); filter.addAction(Intent.ACTION_PACKAGE_CHANGED); filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packageChanges, filter, Context.RECEIVER_EXPORTED);
        else registerReceiver(packageChanges, filter);
        if(firstRun&&state==null){startActivity(new Intent(this,OnboardingActivity.class));finish();}else if(!store.settings().getBoolean("onboardingDone",false))store.settings().edit().putBoolean("onboardingDone",true).apply();
    }

    private View idleShade;
    private final Runnable dimIdle=()->{if(resumed&&idleShade!=null&&(activeDialog==null||!activeDialog.isShowing()))idleShade.setAlpha(store.settings().getInt("idlePercent",75)/100f);};
    private void wakeIdle(){handler.removeCallbacks(dimIdle);if(idleShade!=null)idleShade.setAlpha(0);if(resumed){int minutes=store.settings().getInt("idleMinutes",2);if(minutes>0)handler.postDelayed(dimIdle,minutes*60000L);}}
    @Override public void onUserInteraction(){super.onUserInteraction();wakeIdle();}
    @Override protected void onResume() {
        super.onResume(); resumed = true; remoteHint.resume(); wakeIdle(); confirmDown = false; handler.removeCallbacks(hold);
        if(!uiSignature.equals(signature())){layout=store.layout();buildUi();}
        refreshMotion(root); updateIconMotion();
        scenarioRunner.foregroundChanged(true);
        handler.removeCallbacks(tick); tick.run(); loadInventory();if(returnToSettings){returnToSettings=false;showSettingsGroup();}
    }
    @Override protected void onPause() {
        stopSplit();
        resumed = false; remoteHint.pause(); handler.removeCallbacks(dimIdle);stopIconMotion(); cancelMotion(root); scenarioRunner.foregroundChanged(false); confirmDown = false; handler.removeCallbacks(hold); handler.removeCallbacks(tick); super.onPause();
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && ready && !touchInput()) restoreFocus(null);
        if (focused) handler.post(this::maybeRunStartupTarget);
        handler.post(this::updateIconMotion);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if(isHomeIntent(intent)){goHome();return;}
        alternativeMode = false; selectedApp = 0;
        if (ready) render();
    }
    static boolean isHomeIntent(Intent intent) {
        return intent!=null&&Intent.ACTION_MAIN.equals(intent.getAction())&&intent.hasCategory(Intent.CATEGORY_HOME);
    }
    private void goHome(){
        int generation=++homeGeneration;
        confirmDown=false;holdTriggered=false;handler.removeCallbacks(hold);
        returnToSettings=false;
        View focused=activeDialog==null?getCurrentFocus():activeDialog.getCurrentFocus();
        if(focused instanceof EditText){
            android.view.inputmethod.InputMethodManager ime=getSystemService(android.view.inputmethod.InputMethodManager.class);
            if(ime!=null)ime.hideSoftInputFromWindow(focused.getWindowToken(),0);
        }
        dismissDialogs();
        updateInput(false);remoteHint.input();
        selectedApp=0;alternativeMode=false;
        selectedRow=RuntimeOptions.homeRow(store.settings(),categories);
        if(ready)render();
        handler.post(()->{
            if(generation==homeGeneration&&resumed&&ready&&!isDestroyed()&&activeDialog==null)restoreFocus(null);
        });
    }
    @Override protected void onSaveInstanceState(Bundle state) { state.putInt("row", selectedRow); state.putString("pendingBackup", pendingBackup); super.onSaveInstanceState(state); }
    @Override public void onDestroy() {
        stopSplit();
        WebRuntime.get(this).detach(this); scenarioRunner.cancel(); stopIconMotion(); dismissDialogs();
        remoteHint.pause(); unregisterReceiver(packageChanges); handler.removeCallbacksAndMessages(null); worker.shutdown(); store.close(); super.onDestroy();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private LinearLayout horizontal() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.HORIZONTAL); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size * (tuning == null ? 1 : tuning.textScale())); view.setTextColor(color);
        view.setTag(R.id.text_already_scaled,true);if(color==MUTED)view.setTag(R.id.text_role,"muted");else if(color==ACCENT)view.setTag(R.id.text_role,"accent");
        FontChoice.apply(view);view.setFontFeatureSettings("kern"); view.setIncludeFontPadding(false); return view;
    }
    private GradientDrawable surface(int color, int stroke) {
        GradientDrawable result = new GradientDrawable(); result.setColor(color); result.setCornerRadius(dp(20));
        if (stroke != 0) result.setStroke(dp(1), stroke); return result;
    }
    private int cardRadiusPx(){return dp(VisualStyle.cardRadius(store.settings().getString(VisualStyle.CARD_RADIUS_KEY,VisualStyle.CARD_RADIUS_DEFAULT)));}
    private GradientDrawable cardSurface(int color,int stroke){
        GradientDrawable card=surface(color,stroke);card.setCornerRadius(cardRadiusPx());return card;
    }
    private void actionable(View view) {
        view.setFocusable(true); view.setClickable(true);
        focusOutline(view, INK);
        view.setOnFocusChangeListener((v, focused) -> {
            if (v == menuButton) v.setBackground(surface(focused ? PANEL : Color.TRANSPARENT, focused ? ACCENT : 0));
        });
    }
    private void focusOutline(View view, int color) {
        if(view instanceof SeekBar){android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(ACCENT);((SeekBar)view).setProgressTintList(tint);((SeekBar)view).setThumbTintList(tint);}
        AccentOutline.attach(view,theme,dp(20),dp(2));
    }

    private void singleFocusOutline(View row){singleFocusOutline(row,dp(20));}
    private void singleFocusOutline(View row,int radius){AccentOutline.attach(row,theme,radius,dp(2));}

    private int motionDuration() { return VisualStyle.duration(visualStyle==null?"short":visualStyle.motion, android.animation.ValueAnimator.areAnimatorsEnabled()); }
    private boolean smoothScroll() { return motionDuration()>0 && visualStyle.motion.equals("smooth"); }
    private void reveal(View view) {
        view.animate().cancel(); view.setTranslationY(0); view.setAlpha(1);
        int duration=motionDuration();
        if(duration>0 && resumed) { view.setAlpha(.82f); view.setTranslationY(dp(3)); view.animate().alpha(1).translationY(0).setDuration(duration).setInterpolator(new android.view.animation.DecelerateInterpolator()).start(); }
    }
    private void cancelMotion(View view) {
        if(view==null) return; view.animate().cancel(); if(view==root || view==hero || view==alternativeScroll) view.setAlpha(1); view.setTranslationY(0);
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) cancelMotion(((ViewGroup)view).getChildAt(i));
    }
    private void refreshMotion(View view) {
        if(view==null) return;
        if(view.getForeground() instanceof StateListDrawable) { StateListDrawable states=(StateListDrawable)view.getForeground(); states.setEnterFadeDuration(motionDuration()); states.setExitFadeDuration(motionDuration()); }
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) refreshMotion(((ViewGroup)view).getChildAt(i));
    }
    private android.graphics.drawable.Drawable background() {
        if(visualStyle.background.equals("charcoal")) return new android.graphics.drawable.ColorDrawable(VisualStyle.dimColor(theme.bg,visualStyle.dim));
        int[] colors=VisualStyle.colors(visualStyle.background,visualStyle.dim);
        return colors.length==1 ? new android.graphics.drawable.ColorDrawable(colors[0]) : new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);
    }

    private void updateHints() {
        if (hints != null) hints.setText(touchMode
                ? "Нажатие — запуск · › — другое приложение · удержание — настройки · ☰ — меню"
                : "← меню     ↑ ↓ категории     OK запуск     → другое приложение     Удержание OK — настройки");
    }

    private void buildUi() {
        stopSplit();
        touchMode=touchInput();
        boolean changing=root!=null && ready && resumed;
        dismissDialogs(); stopIconMotion(); icons.clear();
        cancelMotion(root);
        tuning = new UiTuning(store.settings());
        visualStyle = new VisualStyle(store.settings());
        theme=new ThemePalette(store.settings()); BG=theme.bg;PANEL=theme.panel;INK=theme.ink;MUTED=theme.muted;ACCENT=theme.accent;DARK=ThemePalette.contrast(ACCENT,0xff000000)>=4.5?0xff000000:0xffffffff;
        dialogStyle=new ScreenStyle(this);
        renderedRow=-1; renderedApp=""; renderedAlternatives=false;
        compact = getResources().getConfiguration().screenHeightDp < 480 || getResources().getConfiguration().screenWidthDp < 700;
        root = column(); root.setBackground(background()); root.setPadding(dp(compact ? 16 : 34), dp(compact ? 10 : 20), dp(compact ? 16 : 34), dp(compact ? 10 : 18));
        DayWallpaper.get(this).bind(root,background());
        LinearLayout header = horizontal();
        menuButton = text("☰  Adaptive TV", 18, INK); menuButton.setPadding(dp(8), dp(10), dp(8), dp(10));
        menuButton.setContentDescription("Боковое меню"); actionable(menuButton); menuButton.setOnClickListener(v -> showDrawer());
        header.addView(menuButton, new LinearLayout.LayoutParams(0, dp(46), 1));
        searchButton = text("", 15, INK); searchButton.setPadding(dp(16), dp(10), dp(16), dp(10));
        actionable(searchButton);
        searchButton.setOnClickListener(v -> { if (sourcePreferences().torrentsInHeader()) openTorrentSearch(); else showTvSources(); });
        searchButton.setOnFocusChangeListener((v, focused) -> paintHeaderAction(focused));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-2, dp(46)); searchParams.rightMargin = dp(25); header.addView(searchButton, searchParams);
        searchButton.setVisibility(store.searchVisible() ? View.VISIBLE : View.GONE);
        clock = text("", compact ? 20 : 24, INK); header.addView(clock);
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(46)));
        updateHeaderAction();

        LinearLayout main = horizontal(); main.setGravity(Gravity.TOP);main.setClipChildren(false);main.setClipToPadding(false);
        LinearLayout.LayoutParams mainParams = new LinearLayout.LayoutParams(-1, 0, 1); mainParams.topMargin = dp(15); mainParams.bottomMargin = dp(12);
        root.addView(main, mainParams);
        navScroll = new ScrollView(this); navScroll.setFillViewport(true); navScroll.setClipToPadding(false); navScroll.setVerticalScrollBarEnabled(false);
        navigation = column(); navScroll.addView(navigation, new ScrollView.LayoutParams(-1, -1));
        main.addView(navScroll, new LinearLayout.LayoutParams(0, -1, split()?SplitLayout.categoryRatio(tuning.columnRatio(),0):layout.equals("spotlight")?tuning.columnRatio():1));
        hero = column(); hero.setGravity(Gravity.CENTER_VERTICAL); hero.setPadding(dp(compact ? 18 : 38), dp(10), 0, dp(10));
        heroScroll = new ScrollView(this); heroScroll.setFillViewport(true); heroScroll.setVerticalScrollBarEnabled(false);
        heroScroll.addView(hero, new ScrollView.LayoutParams(-1, -2));
        main.addView(heroScroll, new LinearLayout.LayoutParams(0, -1,split()?1-SplitLayout.categoryRatio(tuning.columnRatio(),0):1-tuning.columnRatio()));
        hero.setVisibility(layout.equals("spotlight")||split() ? View.VISIBLE : View.GONE); heroScroll.setVisibility(hero.getVisibility());
        if(split()){hero.setPadding(dp(18),dp(20),dp(18),dp(20));heroScroll.setBackground(surface(PANEL,theme.line));LinearLayout.LayoutParams gap=(LinearLayout.LayoutParams)heroScroll.getLayoutParams();gap.leftMargin=dp(14);heroScroll.setLayoutParams(gap);}
        heroCategory = text("", 13, MUTED); hero.addView(heroCategory);
        heroName = text("", compact ? 32 : 52, INK); heroName.setMaxLines(2); heroName.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, -2); nameParams.topMargin = dp(15); nameParams.bottomMargin = dp(12); hero.addView(heroName, nameParams);
        heroMode = text("", 12, MUTED); hero.addView(heroMode);
        launchButton = new Button(this); FontChoice.apply(launchButton); launchButton.setText("Открыть"); launchButton.setTextSize(15); launchButton.setTextColor(DARK); launchButton.setBackground(surface(ACCENT, 0));
        LinearLayout actions = horizontal();
        heroActions=actions;
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48)); actionsParams.topMargin = dp(compact ? 12 : 22); actionsParams.bottomMargin = dp(14); hero.addView(actions, actionsParams);
        launchButton.setMinWidth(0); launchButton.setTextSize(14 * tuning.textScale()); focusOutline(launchButton, DARK);
        launchButton.setOnFocusChangeListener((v,focused)->{
            v.setBackground(surface(focused?theme.selection:ACCENT,0));
            launchButton.setTextColor(focused?INK:DARK);
        });
        LinearLayout.LayoutParams launchParams = new LinearLayout.LayoutParams(0, -1, 1); launchParams.rightMargin = dp(8); actions.addView(launchButton, launchParams);
        otherButton = new Button(this); FontChoice.apply(otherButton); otherButton.setTextSize(13 * tuning.textScale()); otherButton.setMinWidth(0); otherButton.setTextColor(INK); otherButton.setBackground(surface(PANEL, 0)); focusOutline(otherButton, INK);
        actions.addView(otherButton, new LinearLayout.LayoutParams(0, -1, 1));
        otherButton.setOnClickListener(v -> { if (alternativeMode) returnToPrimary(); else nextAlternative(selectedRow); });
        launchButton.setOnClickListener(v -> launchSelected()); launchButton.setOnLongClickListener(v -> { showQuickCategoryActions(); return true; });
        alternativeScroll = new HorizontalScrollView(this); alternativeScroll.setHorizontalScrollBarEnabled(false);
        alternatives = horizontal(); alternativeScroll.addView(alternatives); hero.addView(alternativeScroll, new LinearLayout.LayoutParams(-1, dp(split()?Math.max(120,Math.round(112*tuning.textScale())):tuning.tileHeight()+18)));

        status = text("Поиск установленных приложений…", 12, MUTED); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status, new LinearLayout.LayoutParams(-1, dp(22)));
        if(hints!=null)hints.animate().cancel();
        hints = text("", 11, MUTED); updateHints(); showRemoteHint(remoteHint.isShown(),false);
        root.addView(hints, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);idleShade=new View(this);idleShade.setBackgroundColor(android.graphics.Color.BLACK);idleShade.setAlpha(0);idleShade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);addContentView(idleShade,new android.view.ViewGroup.LayoutParams(-1,-1));wakeIdle();createRows(); handler.removeCallbacks(tick); tick.run();
        updateHomeFocusTargets();
        if (ready) render();
        splitRaised=alternativeMode;splitPhase(alternativeMode?1:0);
        if(changing) reveal(root);
        updateIconMotion();
        uiSignature=signature();
    }

    private void createRows() {
        renderedRow=-1;
        navigation.removeAllViews(); rowViews.clear(); titles.clear(); subtitles.clear(); inlineApps.clear(); choiceButtons.clear(); rowSurfaces.clear();
        for (int i = 0; i < categories.size(); i++) {
            final int rowIndex = i;
            LinearLayout row = horizontal(); row.setPadding(dp(compact ? 10 : 14), dp(6), dp(6), dp(6)); row.setMinimumHeight(dp(tuning.rowHeight(compact)));
            Category rowCategory=categories.get(i);
            row.addView(icon(CategoryIcons.resolve(rowCategory.id,store.settings().getString("categoryIcon:"+rowCategory.id,""))),new LinearLayout.LayoutParams(dp(42),dp(42)));
            rowSurfaces.add(surface(Color.TRANSPARENT,0));
            LinearLayout label = column(); label.setGravity(Gravity.CENTER_VERTICAL);
            label.setPadding(dp(16),0,dp(8),0);
            TextView title = text(categories.get(i).title, compact ? 18 : 20, INK); title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END);
            TextView subtitle = text("…", compact ? 12 : 13, MUTED); subtitle.setPadding(0, dp(4), 0, 0); subtitle.setMaxLines(1); subtitle.setEllipsize(TextUtils.TruncateAt.END);
            label.addView(title); label.addView(subtitle);
            int labelWidth = Math.max(132, Math.round((getResources().getConfiguration().screenWidthDp - (compact ? 32 : 68)) * tuning.columnRatio()));
            row.addView(label, !layout.equals("ribbons") ? new LinearLayout.LayoutParams(0, -1, 1) : new LinearLayout.LayoutParams(dp(labelWidth), -1));
            LinearLayout strip = horizontal(); strip.setPadding(dp(16), 0, 0, 0);
            HorizontalScrollView stripScroll = new HorizontalScrollView(this); stripScroll.setHorizontalScrollBarEnabled(false); stripScroll.addView(strip);
            row.addView(stripScroll, new LinearLayout.LayoutParams(0, -1, layout.equals("ribbons")?1:0));
            stripScroll.setVisibility(layout.equals("ribbons") ? View.VISIBLE : View.GONE);
            TextView choose = text("›", 30, ACCENT); choose.setGravity(Gravity.CENTER); choose.setContentDescription("Выбрать приложение: " + categories.get(i).title); actionable(choose);
            choose.setOnClickListener(v -> nextAlternative(rowIndex));
            row.addView(choose, new LinearLayout.LayoutParams(dp(44), dp(48))); choiceButtons.add(choose);
            actionable(row); singleFocusOutline(row,cardRadiusPx()); row.setElevation(dp(theme.shadow==0?0:1));row.setOnClickListener(v -> { selectRow(rowIndex);if(split()){selectedApp=0;alternativeMode=false;}launchSelected(); });
            row.setOnLongClickListener(v -> { selectedRow = rowIndex; selectedApp = 0; showQuickCategoryActions(); return true; });
            int rowHeight = Math.max(tuning.rowHeight(compact), layout.equals("spotlight") ? 0 : tuning.tileHeight() + 12);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(rowHeight), 1); params.bottomMargin = dp(tuning.spacing());
            // Scroll on small screens; never compress rows below a readable/tappable size.
            navigation.addView(row, params); rowViews.add(row); titles.add(title); subtitles.add(subtitle); inlineApps.add(strip);
        }
    }

    private void loadInventory() {
        final int generation = ++loadGeneration;
        worker.execute(() -> {
            try {
                List<AppEntry> loaded = AppCatalog.load(getApplicationContext());
                handler.post(() -> {
                    if (isDestroyed() || generation != loadGeneration) return;
                    apps = loaded; store.reconcileInventory(apps); updateNewCount(); refreshRanking(); ready = true; render(); handler.post(this::maybeRunStartupTarget);if(getIntent().getBooleanExtra("openNew",false)){getIntent().removeExtra("openNew");showApps(true);}
                });
            } catch (RuntimeException error) {
                handler.post(() -> { if (!isDestroyed()) status.setText("Не удалось прочитать приложения. Откройте меню и обновите список."); });
            }
        });
    }

    private void refreshRanking() {
        if(appPanel!=null)appPanel.dismissNow();
        String previousCategory = categories.isEmpty() ? "" : categories.get(Math.min(selectedRow, categories.size() - 1)).id;
        categories = store.categories();
        selectedRow = Math.min(selectedRow, categories.size() - 1);
        for (int i = 0; i < categories.size(); i++) if (categories.get(i).id.equals(previousCategory)) selectedRow = i;
        store.statistics(apps, System.currentTimeMillis());
        ranked.clear();
        for (Category category : categories) {
            List<AppEntry> members = new ArrayList<>();
            for (AppEntry app : apps) if (!store.isHidden(app) && store.category(app).equals(category.id)) members.add(app);
            String pin = store.pin(category);
            members.sort(Comparator.<AppEntry>comparingInt(a -> a.id.equals(pin) ? 0 : 1)
                    .thenComparing(Comparator.comparingInt((AppEntry a) -> a.score + store.priority(a.id)).reversed())
                    .thenComparing(a -> a.label, String.CASE_INSENSITIVE_ORDER).thenComparing(a -> a.id));
            // "All apps" is a fallback action, never a competitor in adaptive sorting.
            if (members.isEmpty() && category.equals(Category.APPS)) members.add(new AppEntry("@all", "Все приложения", null));
            ranked.add(members);
        }
        selectedApp = Math.min(selectedApp, Math.max(0, currentApps().size() - 1));
        if (rowViews.size() != categories.size()) createRows();
        else for (int i = 0; i < categories.size(); i++) titles.get(i).setText(categories.get(i).title);
    }

    private List<AppEntry> currentApps() { return ranked.isEmpty() ? new ArrayList<>() : ranked.get(selectedRow); }
    private Category currentCategory() { return categories.get(selectedRow); }

    private boolean rendering;
    private void render() {
        if (!ready || ranked.isEmpty() || rendering) return; rendering=true;try{
        for (int i = 0; i < rowViews.size(); i++) {
            boolean active = i == selectedRow; List<AppEntry> entries = ranked.get(i);
            AppEntry app = entries.isEmpty() ? null : entries.get(active ? selectedApp : 0);
            subtitles.get(i).setText(app == null ? "Нет приложений · удерживайте OK" : app.label);
            choiceButtons.get(i).setVisibility(!split()&&entries.size() > 1 ? View.VISIBLE : View.GONE);
            if(renderedRow<0 || (i==renderedRow)!=(i==selectedRow) || renderedOverlay!=(activeDialog!=null)) {
                android.graphics.drawable.Drawable next=cardSurface(active ? theme.selection : PANEL, active ? 0 : theme.line);
                int duration=motionDuration();
                if(renderedRow>=0 && duration>0 && resumed) {
                    android.graphics.drawable.TransitionDrawable transition=new android.graphics.drawable.TransitionDrawable(new android.graphics.drawable.Drawable[]{rowSurfaces.get(i),next});
                    transition.setCrossFadeEnabled(true); rowViews.get(i).setBackground(transition); transition.startTransition(duration);
                } else rowViews.get(i).setBackground(next);
                rowSurfaces.set(i,next);
            }
            if(rowViews.get(i).getForeground()!=null)rowViews.get(i).getForeground().setAlpha(activeDialog==null&&!touchInput()?255:0);
            rowViews.get(i).setContentDescription(categories.get(i).title + ". " + subtitles.get(i).getText());
            LinearLayout strip = inlineApps.get(i);
            syncStrip(strip,entries,i,!layout.equals("ribbons")?0:active && alternativeMode?entries.size():Math.min(1,entries.size()),active);
        }
        List<AppEntry> entries = currentApps(); AppEntry app = entries.isEmpty() ? null : entries.get(selectedApp);
        heroCategory.setText(currentCategory().title);
        heroName.setText(app == null ? "Пока пусто" : app.label);
        heroMode.setText(app == null ? "Добавьте приложение из списка NEW или через настройки категории" :
                alternativeMode ? "Выбор альтернативы · OK — открыть" :
                store.pin(currentCategory()).equals(app.id) ? "Закреплено вами · → другое приложение" : "По вашим привычкам · → другое приложение");
        launchButton.setText(app == null ? "Добавить" : "Открыть");
        otherButton.setText(alternativeMode ? "← Основное" : "Другие →");
        otherButton.setContentDescription(alternativeMode ? "Вернуться к основному приложению" : "Выбрать другое приложение");
        otherButton.setVisibility(entries.size() > 1 ? View.VISIBLE : View.GONE);
        syncStrip(alternatives,entries,selectedRow,split()?entries.size():0,true);
        alternativeScroll.setVisibility(split()&&!entries.isEmpty()?View.VISIBLE:View.GONE);
        if(split()){heroCategory.setText(currentCategory().title);heroCategory.setTextSize(22*tuning.textScale());heroName.setVisibility(entries.isEmpty()?View.VISIBLE:View.GONE);heroActions.setVisibility(entries.isEmpty()?View.VISIBLE:View.GONE);heroMode.setText(entries.isEmpty()?"Добавьте приложения в эту категорию":alternativeMode?"← / → — выбор · OK — открыть · Назад — категории":"Чаще используемые — первыми · → выбрать приложение");updateSplit();}
        if(alternativeMode && !renderedAlternatives) reveal(alternativeScroll);
        if(!split()&&hero.getVisibility()==View.VISIBLE && renderedRow>=0 && (renderedRow!=selectedRow || !renderedApp.equals(app==null?"":app.id))) reveal(hero);
        renderedRow=selectedRow; renderedApp=app==null?"":app.id; renderedAlternatives=alternativeMode;renderedOverlay=activeDialog!=null;
        if (alternativeMode) {
            handler.post(() -> {
                if (selectedApp < alternatives.getChildCount()) scrollHorizontal(alternativeScroll,alternatives.getChildAt(selectedApp).getLeft());
                LinearLayout strip = inlineApps.get(selectedRow);
                if (selectedApp < strip.getChildCount()) scrollHorizontal((HorizontalScrollView)strip.getParent(),strip.getChildAt(selectedApp).getLeft());
            });
        }
        if(activeDialog==null&&!touchInput())WindowFocus.restore(root,split()&&alternativeMode&&selectedApp<alternatives.getChildCount()?alternatives.getChildAt(selectedApp):rowViews.get(selectedRow));
        // Touch scrolling must stay where the user's finger left it.
        if (!touchMode) navScroll.post(() -> { int y=Math.max(0,rowViews.get(selectedRow).getTop()-dp(90)); if(smoothScroll()) navScroll.smoothScrollTo(0,y); else navScroll.scrollTo(0,y); });
        status.setText(scenarioNotice!=null ? scenarioNotice : "← общие действия     " + (app == null ? "Настройте категорию" : "Запустится: " + app.label) + (WebRuntime.get(this).enabled()?" · Веб включено":""));
        }finally{rendering=false;}
    }

    private void scrollHorizontal(HorizontalScrollView scroll,int x) { if(smoothScroll()) scroll.smoothScrollTo(x,0); else scroll.scrollTo(x,0); }
    private void syncStrip(LinearLayout strip,List<AppEntry> entries,int row,int count,boolean active) {
        StringBuilder key=new StringBuilder().append(row).append(':');
        for(int j=0;j<count;j++) key.append(entries.get(j).id).append('\n').append(entries.get(j).label).append('\n');
        String signature=key.toString();
        if(!signature.equals(strip.getTag())) {
            strip.removeAllViews(); strip.setTag(signature);
            for(int j=0;j<count;j++) strip.addView(appButton(entries.get(j),row,j,active && selectedApp==j));
        } else for(int j=0;j<count;j++) styleAppButton((TextView)strip.getChildAt(j),j,active && selectedApp==j);
    }
    private void styleAppButton(TextView button,int column,boolean selected) {
        if(Boolean.valueOf(selected).equals(button.getTag())) return;
        button.setTag(selected); button.setTextColor(selected&&!theme.outline?DARK:INK);
        button.setBackground(cardSurface(selected ? (theme.outline?theme.selection:ACCENT) : layout.equals("ribbons")||split() ? PANEL : Color.TRANSPARENT,split()&&!selected?theme.line:0));
        button.setAlpha(selected?1f:Math.max(.35f,1f-column*.19f));
    }

    private View appButton(AppEntry app, int row, int column, boolean selected) {
        TextView button = text(app.label, layout.equals("ribbons") ? 16 : 17, selected ? DARK : INK);
        button.setGravity(Gravity.CENTER_VERTICAL); button.setPadding(dp(16), dp(10), dp(16), dp(10));
        styleAppButton(button,column,selected);
        if(split()){android.text.SpannableString label=new android.text.SpannableString(app.label+"\n"+(column==0?"Основное":"Приоритет "+(column+1)));label.setSpan(new android.text.style.RelativeSizeSpan(.72f),app.label.length()+1,label.length(),0);button.setText(label);button.setMinHeight(dp(104));button.setGravity(Gravity.CENTER);}
        button.setMaxLines(1); button.setEllipsize(TextUtils.TruncateAt.END); button.setContentDescription(app.label);
        if(split())button.setMaxLines(4);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(layout.equals("quiet") ? -2 : dp(tuning.tileWidth()), dp(split()?Math.max(104,Math.round(104*tuning.textScale())):tuning.tileHeight())); params.rightMargin = dp(tuning.spacing()); button.setLayoutParams(params);
        actionable(button); singleFocusOutline(button,cardRadiusPx()); button.setOnClickListener(v -> {
            if(split()){selectedRow=row;selectedApp=column;alternativeMode=true;launchSelected();return;}
            if (selectedRow == row && selectedApp == column) launchSelected();
            else { selectedRow = row; selectedApp = column; alternativeMode = column > 0; render(); }
        });
        button.setOnLongClickListener(v -> { selectedRow = row; selectedApp = column; showQuickCategoryActions(); return true; });
        if(split())button.setOnFocusChangeListener((v,focused)->{if(focused&&ready&&!rendering&&activeDialog==null&&(selectedApp!=column||!alternativeMode)){selectedRow=row;selectedApp=column;alternativeMode=true;render();}});
        return button;
    }

    private boolean isConfirm(int code) { return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER; }
    private void selectRow(int row) {
        if (selectedRow != row) { selectedRow = row; selectedApp = 0; alternativeMode = false; }
    }
    private void nextAlternative(int row) {
        if (!ready) return;
        selectRow(row);
        if(split()){int next=SplitLayout.right(alternativeMode,selectedApp,currentApps().size());if(next>=0){selectedApp=next;alternativeMode=true;render();}else{render();status.setText("Добавьте приложения в категорию");}return;}
        if (currentApps().size() > 1) { alternativeMode = true; selectedApp = Math.min(selectedApp + 1, currentApps().size() - 1); render(); showAppPanel(); }
        else { render(); status.setText("Других приложений нет · удерживайте категорию, чтобы добавить"); }
    }
    private void returnToPrimary() { if(appPanel!=null)appPanel.dismissNow();alternativeMode = false; selectedApp = 0; render(); }
    private boolean containsPoint(View view, float x, float y) {
        Rect rect = new Rect(); return view.isShown() && view.getGlobalVisibleRect(rect) && rect.contains((int)x, (int)y);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN)updateInput(event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN));
        if(!store.settings().getBoolean("touchGestures",true))return super.dispatchTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            gestureX = event.getRawX(); gestureY = event.getRawY(); gestureCaptured = false; gestureRejected = false; gestureRow = -1;
            if (ready) {
                for (int i = 0; i < rowViews.size(); i++) if (containsPoint(rowViews.get(i), gestureX, gestureY)) { gestureRow = i; break; }
                if (gestureRow < 0 && containsPoint(hero, gestureX, gestureY)) gestureRow = selectedRow;
                if(gestureRow<0 && (gestureX<dp(40)||gestureX>getResources().getDisplayMetrics().widthPixels-dp(40)) && gestureY>dp(70))gestureRow=selectedRow;
                // An already-open app strip keeps normal finger scrolling.
                if ((alternativeMode||split()) && gestureRow == selectedRow && (containsPoint(alternativeScroll, gestureX, gestureY) || containsPoint(inlineApps.get(selectedRow), gestureX, gestureY))) gestureRejected = true;
            }
        }
        if (event.getPointerCount() > 1) gestureRejected = true;
        if (action == MotionEvent.ACTION_MOVE && gestureRow >= 0 && !gestureRejected && !gestureCaptured) {
            float dx = event.getRawX() - gestureX, dy = event.getRawY() - gestureY;
            if (Math.abs(dy) > dp(16) && Math.abs(dy) > Math.abs(dx)) gestureRejected = true;
            else if (SwipeDirection.detect(dx, dy, dp(48)) != SwipeDirection.NONE) {
                MotionEvent cancel = MotionEvent.obtain(event); cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel); cancel.recycle(); gestureCaptured = true;
            }
        }
        if (gestureCaptured) {
            if (action == MotionEvent.ACTION_UP) {
                int direction = gestureRejected ? SwipeDirection.NONE : SwipeDirection.detect(event.getRawX() - gestureX, event.getRawY() - gestureY, dp(48));
                int row = gestureRow; gestureCaptured = false; gestureRow = -1;
                if (direction == SwipeDirection.NEXT) nextAlternative(row);
                else if (direction == SwipeDirection.BACK) { selectRow(row); if (alternativeMode) returnToPrimary(); else { render(); showDrawer(); } }
            } else if (action == MotionEvent.ACTION_CANCEL) { gestureCaptured = false; gestureRow = -1; }
            return true;
        }
        return super.dispatchTouchEvent(event);
    }
    private void openTorrentSearch() { startActivity(new Intent(this, TorrentSearchActivity.class)); }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if(activeDialog!=null&&activeDialog.isShowing())return activeDialog.dispatchKeyEvent(event);
        if (!ready) return super.dispatchKeyEvent(event);
        if (event.getAction() == KeyEvent.ACTION_DOWN) { updateInput(false); noteRemoteHint(code); }
        if (code == KeyEvent.KEYCODE_SEARCH) { if (event.getAction() == KeyEvent.ACTION_UP) openTorrentSearch(); return true; }
        boolean headerFocused = getCurrentFocus() == searchButton && searchButton.isShown();
        if (headerFocused && isConfirm(code)) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) getCurrentFocus().performClick();
            return true;
        }
        if (isConfirm(code)) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                confirmDown = true; holdTriggered = false; handler.postDelayed(hold, 650);
            } else if (event.getAction() == KeyEvent.ACTION_UP) {
                handler.removeCallbacks(hold); boolean launch = confirmDown && !holdTriggered && !event.isCanceled(); confirmDown = false;
                if (launch) launchSelected();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
            confirmDown = false; handler.removeCallbacks(hold);
            if (headerFocused && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) showDrawer(); return true;
            }
            if (headerFocused && (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_BACK)) { render(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_UP && selectedRow == 0 && !alternativeMode) {
                if (searchButton.isShown() && searchButton.isEnabled()) searchButton.requestFocusFromTouch();
                return true;
            }
            if (code == KeyEvent.KEYCODE_MENU) { showDrawer(); return true; }
            if (code == KeyEvent.KEYCODE_BACK) { if(scenarioRunner.active()) scenarioRunner.cancel(); else scenarioNotice=null; alternativeMode = false; selectedApp = 0; render(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                if(split()&&alternativeMode&&selectedApp>0){selectedApp=SplitLayout.left(selectedApp);render();return true;}
                if (alternativeMode) returnToPrimary();
                else showDrawer();
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                nextAlternative(selectedRow);
                return true;
            }
            selectedRow = Math.max(0, Math.min(categories.size() - 1, selectedRow + (code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1)));
            selectedApp = 0; alternativeMode = false; render(); return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void launchSelected() {
        if (currentApps().isEmpty()) { chooseAppForCategory(); return; }
        AppEntry app=currentApps().get(selectedApp);
        String binding=store.scenario(currentCategory());
        if(!app.id.equals("@all")) for(Scenario scenario:store.scenarios()) if(scenario.id.equals(binding)) { scenarioRunner.start(scenario,app.id); return; }
        scenarioRunner.cancel(); scenarioNotice=null; launch(app);
    }
    private boolean launch(AppEntry app) {
        dismissDialogs();
        if (app.id.equals("@all")) { showApps(false); return true; }
        Intent intent;
        if (app.id.equals("@settings")) intent = new Intent(Settings.ACTION_SETTINGS);
        else intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(intent);
            // This records an accepted startActivity request, not verified playback or watch time.
            recordLaunch(app.id,System.currentTimeMillis());
            selectedApp = 0; alternativeMode = false;
            return true;
        } catch (ActivityNotFoundException | SecurityException error) {
            status.setText("Не удалось открыть «" + app.label + "». Обновляю список приложений."); loadInventory();
            return false;
        }
    }
    private void recordLaunch(String app,long when){try{worker.execute(()->{LauncherStore log=new LauncherStore(getApplicationContext());try{log.record(app,when);}catch(RuntimeException error){handler.post(()->{if(resumed&&!isDestroyed())status.setText("Приложение открыто, но статистика не сохранена");});}finally{log.close();}});}catch(java.util.concurrent.RejectedExecutionException ignored){}}

    private AlertDialog.Builder dialog(String title) {return dialog(title,false);}
    private AlertDialog.Builder dialog(String title,boolean keepItems) {
        return new AlertDialog.Builder(new android.view.ContextThemeWrapper(this,theme.style())) {
            private android.content.DialogInterface.OnClickListener itemAction;
            @Override public AlertDialog.Builder setItems(CharSequence[] items,android.content.DialogInterface.OnClickListener listener){if(keepItems){itemAction=listener;return super.setItems(items,null);}return super.setItems(items,listener);}
            @Override public AlertDialog create() {
                AlertDialog result=super.create(); trackDialog(result);
                if(motionDuration()==0 && result.getWindow()!=null) result.getWindow().setWindowAnimations(0);
                result.setOnShowListener(d->{dialogStyle.decorate(result);if(keepItems&&itemAction!=null&&result.getListView()!=null)result.getListView().setOnItemClickListener((parent,view,index,id)->itemAction.onClick(result,index));if(result.getWindow()!=null){result.getWindow().getDecorView().setElevation(dp(theme.shadow==0?0:theme.shadow+4));android.view.WindowManager.LayoutParams attrs=result.getWindow().getAttributes();attrs.dimAmount=.15f;result.getWindow().setAttributes(attrs);}handler.post(()->{if(activeDialog==result&&result.isShowing()&&!touchInput())restoreFocus(null);updateIconMotion();});});return result;
            }
        }.setTitle(title);
    }
    private static final String NEW_COUNTER_TAG = "new-apps-counter";
    private String newCountLabel() { return "NEW · " + store.newApps(apps).size(); }
    private void updateNewCount() {
        String label = newCountLabel();
        for (AlertDialog window : dialogs) {
            if (window.getWindow() == null) continue;
            TextView count = window.getWindow().getDecorView().findViewWithTag(NEW_COUNTER_TAG);
            if (count != null) count.setText(label);
        }
    }
    private void showDrawer() {
        String[] choices={"Все приложения",newCountLabel(),"Настройки","Поиск торрентов"},glyphs={"apps","new","system","search"};
        LinearLayout content=panelContent("Меню"),list=column();ScrollView scroll=new ScrollView(this);scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<choices.length;i++){final int index=i;LinearLayout row=panelRow(choices[i],null,glyphs[i]);if(index==1)((ViewGroup)row.getChildAt(1)).getChildAt(0).setTag(NEW_COUNTER_TAG);list.addView(row,new LinearLayout.LayoutParams(-1,-2));row.setOnClickListener(v->{switch(index){case 0:showApps(false);break;case 1:showApps(true);break;case 2:showSettingsGroup();break;case 3:dismissDialogs();openTorrentSearch();break;}});}
        FloatingPanel drawer=new FloatingPanel(this,content,false,motionDuration());trackDialog(drawer);drawer.setOnKeyListener((d,code,event)->{if(code==KeyEvent.KEYCODE_DPAD_RIGHT){if(event.getAction()==KeyEvent.ACTION_UP)drawer.dismiss();return true;}return false;});drawer.show();WindowFocus.tvTargets(content,inputMode().equals("tv"));if(!touchInput())WindowFocus.restore(content,list.getChildAt(0));handler.post(this::updateIconMotion);
    }
    private TvSourcePreferences sourcePreferences(){return new TvSourcePreferences(store.settings());}
    private void updateHeaderAction() {
        boolean torrents = sourcePreferences().torrentsInHeader();
        String title = torrents ? "Поиск торрентов" : "Источники";
        searchButton.setText(torrents&&compact?"Поиск":title);
        searchButton.setContentDescription(title);
        searchButton.setGravity(Gravity.CENTER);
        if(torrents)searchButton.setTextSize(15*tuning.textScale());
        else searchButton.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,clock.getTextSize());
        int vPadding=dp(torrents?10:6);
        searchButton.setPadding(dp(16),vPadding,dp(16),vPadding);
        android.graphics.Paint.FontMetricsInt metrics=searchButton.getPaint().getFontMetricsInt();
        int height=Math.max(dp(46),metrics.descent-metrics.ascent+2*vPadding);
        ViewGroup.LayoutParams buttonSize=searchButton.getLayoutParams();
        if(buttonSize.height!=height){buttonSize.height=height;searchButton.setLayoutParams(buttonSize);}
        View header=(View)searchButton.getParent();
        ViewGroup.LayoutParams headerSize=header.getLayoutParams();
        if(headerSize.height!=height){headerSize.height=height;header.setLayoutParams(headerSize);}
        searchButton.setDefaultFocusHighlightEnabled(false);
        searchButton.setForeground(null);
        paintHeaderAction(searchButton.hasFocus());
    }
    private void paintHeaderAction(boolean focused){
        GradientDrawable capsule=new GradientDrawable();
        capsule.setColor(focused?theme.selection:PANEL);
        capsule.setCornerRadius(searchButton.getLayoutParams().height/2f);
        if(focused){
            int border=ThemePalette.contrast(ACCENT,theme.selection)>=3?ACCENT:INK;
            capsule.setStroke(dp(2),border);
        }
        searchButton.setBackground(capsule);
    }
    private void showTvSources(){
        TvSourcePreferences prefs = sourcePreferences();
        List<TvSources.Input> all = new ArrayList<>();
        boolean readFailed = false;
        try { all = TvSources.read(this); } catch (RuntimeException failure) { readFailed = true; }
        List<TvSources.Input> visible = prefs.visible(all);
        LinearLayout content = panelContent("Источники");
        LinearLayout list = column();
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        int[] anchor = new int[2];
        searchButton.getLocationOnScreen(anchor);
        int right = getResources().getDisplayMetrics().widthPixels - anchor[0] - searchButton.getWidth();
        int below = anchor[1] + searchButton.getHeight() + dp(6);
        FloatingPanel dropdown = new FloatingPanel(this, content, true, motionDuration(), below, right);
        if (visible.isEmpty()) {
            String message = readFailed ? "Не удалось получить список входов."
                    : (all.isEmpty() ? "Телевизор не передал лаунчеру список входов.\n" + TvSources.REMOTE_HINT
                    : "Все входы скрыты. Включите нужные в настройках.");
            TextView explanation = text(message, 14, MUTED);
            explanation.setPadding(dp(10), 0, dp(10), dp(12));
            list.addView(explanation);
            LinearLayout settings = panelRow("Настроить источники", null, "system");
            list.addView(settings);
            settings.setOnClickListener(v -> showTvSourceSettings());
        } else {
            for (TvSources.Input input : visible) {
                String name = prefs.caption(input);
                String details = name.equals(input.label()) ? input.description() : input.label() + " · " + input.description();
                LinearLayout row = panelRow(name, details, "tv");
                list.addView(row);
                row.setOnClickListener(v -> launchTvSource(input, name));
            }
        }
        trackDialog(dropdown);
        dropdown.show();
        WindowFocus.tvTargets(content, inputMode().equals("tv"));
        if (!touchInput()) WindowFocus.restore(content, null);
        handler.post(this::updateIconMotion);
    }
    private void launchTvSource(TvSources.Input input, String name) {
        if (input.passthrough()) {
            startActivity(new Intent(this,TvSourceActivity.class)
                    .putExtra(TvSourceActivity.INPUT,input.id()).putExtra(TvSourceActivity.LABEL,name));
            return;
        }
        Intent stock = null;
        try { stock = TvSources.stockTv(this, null); } catch (RuntimeException ignored) {}
        if (stock == null) {
            dialog(name).setMessage("Этот источник открывается в штатном приложении телевизора.\n\n"
                    + TvSources.REMOTE_HINT).setNegativeButton("Назад",null).show();
            return;
        }
        try { startActivity(stock); } catch (RuntimeException error) {
            dialog("Не удалось открыть приложение ТВ").setMessage(TvSources.REMOTE_HINT).setNegativeButton("Назад",null).show();
        }
    }
    private void showTvSourceSettings() {
        TvSourcePreferences prefs = sourcePreferences();
        LinearLayout form = column();
        form.setPadding(dp(18), dp(6), dp(18), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        LinearLayout header = panelRow("Кнопка справа на главном экране",
                prefs.torrentsInHeader() ? "Поиск торрентов" : "Источники", "system");
        form.addView(header);
        TextView headerValue = (TextView)((ViewGroup)header.getChildAt(1)).getChildAt(1);
        header.setOnClickListener(v -> dialog("Кнопка справа на главном экране").setSingleChoiceItems(
                new String[]{"Источники", "Поиск торрентов"}, prefs.torrentsInHeader()?1:0, (choice,index) -> {
                    prefs.setTorrentsInHeader(index == 1);
                    updateHeaderAction();
                    headerValue.setText(index == 1 ? "Поиск торрентов" : "Источники");
                    choice.dismiss();
                }).setNegativeButton("Назад",null).show());
        TextView hint = text("Галочками выберите входы для меню. Нажмите на название, чтобы изменить его.", 14, MUTED);
        hint.setPadding(dp(10), dp(12), dp(10), dp(8));
        form.addView(hint);
        List<TvSources.Input> inputs=new ArrayList<>();
        boolean failed=false;
        try { inputs=TvSources.read(this); } catch (RuntimeException failure) { failed=true; }
        if(inputs.isEmpty()){
            String message=failed?"Не удалось получить список входов.":"Телевизор не передал лаунчеру список входов.";
            form.addView(text(message+"\n"+TvSources.REMOTE_HINT,14,MUTED));
        }
        for(TvSources.Input input:inputs){
            LinearLayout row=horizontal();
            row.setGravity(Gravity.CENTER_VERTICAL);
            TvSourceCheckBox check=new TvSourceCheckBox(this,theme);
            check.setChecked(prefs.enabled(input.id()));
            check.setContentDescription("Показывать вход: "+input.label());
            check.setOnCheckedChangeListener((button,enabled)->prefs.setEnabled(input.id(),enabled));
            row.addView(check,new LinearLayout.LayoutParams(dp(52),dp(56)));
            LinearLayout rename=panelRow(prefs.caption(input),"Системное имя: "+input.label(),"tv");
            TextView caption=(TextView)((ViewGroup)rename.getChildAt(1)).getChildAt(0);
            rename.setOnClickListener(v->showTvSourceAlias(input,prefs,()->caption.setText(prefs.caption(input))));
            row.addView(rename,new LinearLayout.LayoutParams(0,-2,1));
            form.addView(row);
        }
        dialog("Источники").setView(scroll).setNegativeButton("Назад",null).show();
    }
    private void showTvSourceAlias(TvSources.Input input,TvSourcePreferences prefs,Runnable redraw) {
        String[] options=new String[TvSourcePreferences.PRESETS.length+2];
        options[0]="Своё название…";
        System.arraycopy(TvSourcePreferences.PRESETS,0,options,1,TvSourcePreferences.PRESETS.length);
        options[options.length-1]="Вернуть системное имя";
        dialog(input.label()+" · название").setItems(options,(choice,which)->{
            if(which==0){
                EditText edit=new EditText(this);
                edit.setSingleLine();
                edit.setHint(input.label());
                edit.setText(prefs.alias(input.id()));
                edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
                dialog("Название входа").setView(dialogStyle.fields(edit)).setPositiveButton("Сохранить",(d,w)->{
                    prefs.setAlias(input.id(),edit.getText().toString());
                    redraw.run();
                }).setNegativeButton("Отмена",null).show();
            }else{
                prefs.setAlias(input.id(),which==options.length-1?"":options[which]);
                redraw.run();
            }
        }).setNegativeButton("Назад",null).show();
    }
    private record StartupOption(String id, String label) {}

    private List<TvSources.Input> startupInputs() {
        try {
            return sourcePreferences().visible(TvSources.read(this)).stream()
                    .filter(TvSources.Input::passthrough)
                    .collect(java.util.stream.Collectors.toList());
        } catch (RuntimeException unavailable) {
            return java.util.Collections.emptyList();
        }
    }

    private int startupBootCount() {
        try { return Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1); }
        catch (RuntimeException unavailable) { return -1; }
    }

    private boolean isDefaultHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo resolved = getPackageManager().resolveActivity(home,
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return resolved != null && resolved.activityInfo != null
                && getComponentName().equals(new android.content.ComponentName(
                        resolved.activityInfo.packageName, resolved.activityInfo.name));
    }

    private void showStartupSettings() {
        var prefs = store.settings();
        String selected = prefs.getString(StartupPolicy.TARGET, "");
        List<StartupOption> choices = new ArrayList<>();
        choices.add(new StartupOption("", "Выключен"));
        for (TvSources.Input input : startupInputs()) {
            choices.add(new StartupOption(StartupPolicy.INPUT + input.id(),
                    "Вход: " + sourcePreferences().caption(input)));
        }
        for (AppEntry app : menuApps()) {
            if (app.component != null && !getPackageName().equals(app.component.getPackageName())) {
                choices.add(new StartupOption(StartupPolicy.APP + app.id, "Приложение: " + app.label));
            }
        }
        int checked = -1;
        String[] labels = new String[choices.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = choices.get(i).label();
            if (choices.get(i).id().equals(selected)) checked = i;
        }
        AlertDialog picker = dialog("Автозапуск после перезагрузки")
                .setSingleChoiceItems(labels, checked, (dlg, index) -> {
                    prefs.edit().putString(StartupPolicy.TARGET, choices.get(index).id())
                            .putInt(StartupPolicy.HANDLED_BOOT, startupBootCount()).apply();
                    dlg.dismiss();
                }).setNegativeButton("Назад", null).create();
        trackDialog(picker);
        picker.show();
    }

    private void maybeRunStartupTarget() {
        if (!resumed || !ready || isFinishing() || isDestroyed() || !hasWindowFocus()
                || !isHomeIntent(getIntent()) || (activeDialog != null && activeDialog.isShowing())
                || getIntent().getBooleanExtra("openNew", false)) return;
        var prefs = store.settings();
        String target = prefs.getString(StartupPolicy.TARGET, "");
        if (target.isEmpty()) return;
        int boot = startupBootCount();
        if (!StartupPolicy.shouldLaunch(target, boot, prefs.getInt(StartupPolicy.HANDLED_BOOT, -1),
                true) || !isDefaultHome()) return;
        // Mark before handoff so Home/Back, process restart or a failing target cannot loop.
        if (!prefs.edit().putInt(StartupPolicy.HANDLED_BOOT, boot).commit()) return;
        if (StartupPolicy.is(target, StartupPolicy.APP)) {
            for (AppEntry app : menuApps()) {
                if (target.equals(StartupPolicy.APP + app.id) && app.component != null
                        && !getPackageName().equals(app.component.getPackageName())) {
                    if (launch(app)) return;
                    break;
                }
            }
        } else {
            for (TvSources.Input input : startupInputs()) {
                if (target.equals(StartupPolicy.INPUT + input.id())) {
                    try {
                        launchTvSource(input, sourcePreferences().caption(input));
                        return;
                    } catch (RuntimeException unavailable) { break; }
                }
            }
        }
        android.widget.Toast.makeText(this, "Не удалось открыть выбранное в автозапуске. Можно изменить выбор в настройках.",
                android.widget.Toast.LENGTH_LONG).show();
    }

    private boolean returnToSettings;
    private void openSettingsScreen(Class<? extends Activity> type){returnToSettings=true;dismissDialogs();startActivity(new Intent(this,type));}
    private record SettingsItem(String label, Runnable open) {}
    private void showSettingsGroup(){
        SettingsItem[] items={
            new SettingsItem("Внешний вид",()->openSettingsScreen(ThemeEditorActivity.class)),
            new SettingsItem("Источники",this::showTvSourceSettings),
            new SettingsItem("Автозапуск",this::showStartupSettings),
            new SettingsItem("Поведение и запуск",()->openSettingsScreen(PreferencesActivity.class)),
            new SettingsItem("Режим ввода",this::showInputMode),
            new SettingsItem("Сценарии",this::showScenarios),
            new SettingsItem("Категории",this::showCategoryManager),
            new SettingsItem("Скрытые приложения",this::showHiddenApps),
            new SettingsItem("Веб-управление",()->openSettingsScreen(WebAdminActivity.class)),
            new SettingsItem("Настройки Android",()->{dismissDialogs();launch(new AppEntry("@settings","Настройки Android",null));}),
            new SettingsItem("Сохранение и перенос",this::showBackupMenu),
            new SettingsItem("Проверить обновления",()->openSettingsScreen(LauncherUpdateActivity.class)),
            new SettingsItem("О лаунчере",this::showAbout)
        };
        String[] labels=new String[items.length];
        for(int i=0;i<items.length;i++)labels[i]=items[i].label();
        AlertDialog settings=dialog("Настройки").setItems(labels,null).setNegativeButton("Назад",null).create();
        settings.show();
        settings.getListView().setOnItemClickListener((parent,view,index,id)->items[index].open().run());
    }
    private String installedVersion(){
        try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){return "—";}
    }
    private void showAbout(){dialog("О лаунчере").setMessage("Adaptive TV\n\nЛюбимые фильмы, телеканалы, YouTube и другие приложения — на одном домашнем экране. Открывайте нужное с пульта одним нажатием, а когда хочется другого — выбирайте стрелками.\n\nЛаунчер подбирает приложения по вашим привычкам. Закрепляйте любимые, создавайте свои разделы и выбирайте оформление. Настройки доступны на телевизоре и в браузере домашней сети.\n\nВерсия "+installedVersion()).setPositiveButton("Понятно",null).show();}

    private void showInputMode(){dialog("Режим ввода").setSingleChoiceItems(RuntimeOptions.INPUT_LABELS,Math.max(0,VisualStyle.index(RuntimeOptions.INPUT_MODES,inputMode())),(d,index)->{store.settings().edit().putString("inputMode",RuntimeOptions.INPUT_MODES[index]).apply();updateInput(lastTouch);updateHomeFocusTargets();render();uiSignature=signature();d.dismiss();}).setNegativeButton("Назад",null).show();}
    private void showAppearance(){openSettingsScreen(ThemeEditorActivity.class);}
    private void showTheme(){
        String[] choices={"Темы и цвета · предпросмотр","Цвет рамки иконки","Второй цвет градиента","Эффект рамки","Период перелива","Тени"};
        dialog("Цветовая тема").setItems(choices,(d,which)->{
            if(which==0){dismissDialogs();startActivity(new Intent(this,ThemeEditorActivity.class));}
            else if(which==1 || which==2)showIconColor(which==1?"iconBorderColor":"iconGradientColor");
            else if(which==3)dialog("Только рамки иконок").setSingleChoiceItems(ThemePalette.EFFECT_LABELS,VisualStyle.index(ThemePalette.EFFECTS,theme.effect),(inner,index)->{store.settings().edit().putString("iconEffect",ThemePalette.EFFECTS[index]).apply();inner.dismiss();buildUi();}).setNegativeButton("Назад",null).show();
            else showThemeSlider(which==4?"iconSpeed":"shadow",which==4?"Период перелива, секунд":"Интенсивность тени",which==4?2:0,which==4?12:24,which==4?theme.speed:theme.shadow);
        }).setNegativeButton("Назад",null).show();
    }
    private void showIconColor(String key){
        String[] colors={"Цвет пресета","Оранжевый","Голубой","Зелёный","Фиолетовый","Розовый","Белый","Свой #RRGGBB"};String[] values={"","#FF9800","#71CAFF","#87D9A1","#B79AFF","#FFA6C7","#F2F1ED"};
        dialog("Цвет рамки иконки").setItems(colors,(d,index)->{
            if(index<values.length){store.settings().edit().putString(key,values[index]).apply();buildUi();return;}
            EditText input=new EditText(this);input.setSingleLine();input.setText(store.settings().getString(key,""));input.setHint("#RRGGBB");input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
            AlertDialog edit=dialog("Свой цвет рамки").setView(dialogStyle.fields(input)).setPositiveButton("Применить",null).setNegativeButton("Отмена",null).create();edit.show();edit.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String color=input.getText().toString().trim();if(!ThemePalette.validColor(color)){input.setError("Формат: #RRGGBB");return;}store.settings().edit().putString(key,color).apply();edit.dismiss();buildUi();});
        }).setNegativeButton("Назад",null).show();
    }
    private void showThemeSlider(String key,String title,int min,int max,int value){
        LinearLayout form=column();form.setPadding(dp(20),dp(10),dp(20),dp(10));TextView label=text(title+": "+value,17,INK);form.addView(label);
        SeekBar slider=new SeekBar(this);slider.setMax(max-min);slider.setProgress(value-min);slider.setKeyProgressIncrement(1);slider.setContentDescription(title);focusOutline(slider,ACCENT);form.addView(slider,new LinearLayout.LayoutParams(-1,dp(60)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar view,int n,boolean user){label.setText(title+": "+(n+min));}public void onStartTrackingTouch(SeekBar view){}public void onStopTrackingTouch(SeekBar view){}});
        dialog(title).setView(form).setPositiveButton("Применить",(d,w)->{store.settings().edit().putInt(key,slider.getProgress()+min).apply();buildUi();}).setNegativeButton("Назад",null).show();
    }
    private void showBackgroundDim() {
        LinearLayout form=column(); form.setPadding(dp(24),dp(12),dp(24),dp(12));
        TextView label=text("Затемнение: "+visualStyle.dim+"%",18,INK); form.addView(label);
        SeekBar slider=new SeekBar(this); slider.setMax(60); slider.setProgress(visualStyle.dim); slider.setKeyProgressIncrement(5); slider.setContentDescription("Затемнение фона, процентов");
        slider.setPadding(dp(8),dp(12),dp(8),dp(12)); focusOutline(slider,ACCENT); form.addView(slider,new LinearLayout.LayoutParams(-1,dp(60)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar view,int progress,boolean user){ label.setText("Затемнение: "+progress+"%"); }
            public void onStartTrackingTouch(SeekBar view){} public void onStopTrackingTouch(SeekBar view){}
        });
        dialog("Затемнение фона").setView(form).setPositiveButton("Применить",(d,which) -> { store.settings().edit().putInt("backgroundDim",slider.getProgress()).apply(); buildUi(); }).setNegativeButton("Отмена",null).show();
    }
    private void showLayoutChooser(){openSettingsScreen(ThemeEditorActivity.class);}
    private void showUiTuning(){openSettingsScreen(ThemeEditorActivity.class);}
    private void showBackupMenu() {
        dialog("Сохранение и перенос",true).setItems(new String[]{"Сохранить копию на приставке", "Восстановить копию с приставки", "Экспорт настроек в файл", "Импорт настроек из файла"}, (d, which) -> {
            try {
                if (which == 0 || which == 2) {
                    String snapshot = SettingsBackup.create(store, getSharedPreferences("torrent-search", MODE_PRIVATE));
                    SettingsBackup.validate(snapshot);
                    if (which == 0) saveLocalBackup(snapshot);
                    else {
                        pendingBackup = snapshot;
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "Adaptive-TV-settings.json"), EXPORT_SETTINGS);
                    }
                } else if (which == 1) {
                    readBackup(null);
                } else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"}), IMPORT_SETTINGS);
            } catch (ActivityNotFoundException error) {
                pendingBackup = null;
                dialog("Выбор файла недоступен").setMessage("Прошивка не предоставляет системный выбор файлов. Можно сохранить и восстановить локальную копию. Для переноса через браузер откройте «Веб-управление» → «Копия настроек».").setPositiveButton("Понятно", null).show();
            } catch (Exception error) { backupError(error); }
        }).setNegativeButton("Назад", null).show();
    }

    private void saveLocalBackup(String snapshot) {
        worker.execute(() -> {
            AtomicFile file = new AtomicFile(new File(getFilesDir(), "settings-backup.json"));
            FileOutputStream output = null;
            try {
                output = file.startWrite(); output.write(snapshot.getBytes(java.nio.charset.StandardCharsets.UTF_8)); file.finishWrite(output);
                handler.post(() -> { if (!isDestroyed()) dialog("Настройки сохранены").setMessage("Локальная копия сохранена на этом устройстве. Для переноса на другое устройство выберите экспорт в файл.").setPositiveButton("Понятно", null).show(); });
            } catch (Exception error) { file.failWrite(output); handler.post(() -> { if (!isDestroyed()) backupError(error); }); }
        });
    }

    private void readBackup(android.net.Uri uri) {
        worker.execute(() -> {
            try {
                String json = uri == null ? SettingsBackup.read(new AtomicFile(new File(getFilesDir(), "settings-backup.json")).openRead()) : SettingsBackup.read(getContentResolver().openInputStream(uri));
                org.json.JSONObject checked = SettingsBackup.validate(json);
                int count = new org.json.JSONArray(checked.getJSONObject("launcher").getString("categories")).length();
                handler.post(() -> {
                    if (isDestroyed()) return;
                    dialog("Восстановить настройки?").setMessage("В копии категорий: " + count + ". Будут заменены категории, назначения приложений, закрепления, приоритеты, сценарии, оформление и настройки источника поиска. Установленные приложения и статистика запусков сохранятся.")
                            .setPositiveButton("Восстановить", (d, which) -> {
                                try {
                                    SettingsBackup.restore(checked, store, getSharedPreferences("torrent-search", MODE_PRIVATE));
                                    scenarioRunner.cancel();
                                    selectedApp = 0; alternativeMode = false; refreshRanking(); layout = store.layout(); buildUi(); status.setText("Настройки восстановлены");
                                } catch (Exception error) { backupError(error); }
                            }).setNegativeButton("Отмена", null).show();
                });
            } catch (Exception error) { handler.post(() -> { if (!isDestroyed()) backupError(error); }); }
        });
    }

    private void backupError(Exception error) {
        dialog("Настройки не перенесены").setMessage(error instanceof java.io.FileNotFoundException ? "Копия не найдена или файл недоступен." : (error.getMessage() == null ? "Не удалось прочитать или сохранить файл." : error.getMessage())).setPositiveButton("Понятно", null).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT_SETTINGS && request != IMPORT_SETTINGS) return;
        if (result != RESULT_OK || data == null || data.getData() == null) { pendingBackup = null; return; }
        if (request == IMPORT_SETTINGS) { readBackup(data.getData()); return; }
        final String snapshot = pendingBackup; pendingBackup = null;
        if (snapshot == null) { backupError(new java.io.IOException("Повторите экспорт настроек")); return; }
        android.net.Uri uri = data.getData();
        worker.execute(() -> {
            try {
                try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new java.io.IOException("Не удалось открыть файл для записи");
                    output.write(snapshot.getBytes(java.nio.charset.StandardCharsets.UTF_8)); output.flush();
                }
                handler.post(() -> { if (!isDestroyed()) dialog("Экспорт завершён").setMessage("Файл настроек сохранён. Его можно перенести и импортировать на другом устройстве с Adaptive TV.").setPositiveButton("Понятно", null).show(); });
            } catch (Exception error) { handler.post(() -> { if (!isDestroyed()) backupError(error); }); }
        });
    }

    private long installedAt(AppEntry app){try{return getPackageManager().getPackageInfo(app.component.getPackageName(),0).firstInstallTime;}catch(Exception error){return 0;}}
    private void showApps(boolean inboxOnly) {
        List<AppEntry> visible = inboxOnly ? store.newApps(apps) : menuApps();
        if(inboxOnly) visible.sort(Comparator.comparingLong((AppEntry a)->installedAt(a)).reversed().thenComparing(a->a.label));
        String[] labels = new String[visible.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = visible.get(i).label;
        if (labels.length == 0) {
            dialog(inboxOnly ? "NEW" : "Все приложения")
                    .setMessage(inboxOnly ? "Новых приложений нет." : "Нет доступных приложений.")
                    .setNegativeButton("Назад", null).show();
            return;
        }
        AlertDialog.Builder listing = dialog(inboxOnly ? "NEW · распределить приложения" : "Все приложения",true).setItems(labels, (d, which) -> {
            AppEntry app = visible.get(which);
            if (inboxOnly) chooseDestination(app);
            else showAppActions(app,d);
        }).setNegativeButton("Назад", null);
        if (inboxOnly) listing.setPositiveButton("Очистить NEW", (window, which) -> {
            store.markNewSeen(visible);
            updateNewCount();
            window.dismiss();
            handler.post(() -> { if (!isDestroyed() && resumed) showApps(true); });
        });
        listing.show();
    }

    private List<AppEntry> menuApps() {
        List<AppEntry> visible = new ArrayList<>();
        for (AppEntry entry : apps) if (!store.isHidden(entry)) visible.add(entry);
        return visible;
    }

    private void showAppActions(AppEntry app, android.content.DialogInterface listing) {
        boolean canHide = !app.id.startsWith("@") && app.component != null;
        String[] actions = canHide
                ? new String[]{"Открыть", "Назначить категорию", "Настройки приложения", "Скрыть из меню", "Удалить"}
                : new String[]{"Открыть", "Назначить категорию", "Настройки приложения", "Удалить"};
        dialog(app.label,true).setItems(actions,(details,action)->{
            if(action==0){launch(app);return;}
            if(action==1){chooseDestination(app);return;}
            if(canHide && action==3){
                store.setHidden(app,true);
                updateNewCount(); refreshRanking(); render();
                details.dismiss(); listing.dismiss();
                handler.post(()->{if(!isDestroyed()&&resumed)showApps(false);});
                return;
            }
            try {
                startActivity(new Intent(action==2?Settings.ACTION_APPLICATION_DETAILS_SETTINGS:Intent.ACTION_DELETE,
                        android.net.Uri.parse("package:"+app.component.getPackageName())));
            }catch(Exception error){status.setText("Не удалось открыть системное действие");}
        }).setNegativeButton("Назад",null).show();
    }

    private void showHiddenApps() {
        List<AppEntry> hidden=new ArrayList<>();
        for(AppEntry app:apps)if(store.isHidden(app))hidden.add(app);
        hidden.sort(Comparator.comparing(app->app.label,String.CASE_INSENSITIVE_ORDER));
        if(hidden.isEmpty()){
            dialog("Скрытые приложения").setMessage("Нет скрытых приложений.").setNegativeButton("Назад",null).show();
            return;
        }
        String[] labels=new String[hidden.size()];
        for(int i=0;i<labels.length;i++)labels[i]=hidden.get(i).label;
        dialog("Скрытые приложения",true).setItems(labels,(list,which)->{
            AppEntry app=hidden.get(which);
            dialog(app.label).setMessage("Вернуть приложение в меню? Категория останется прежней.")
                    .setPositiveButton("Вернуть",(restore,button)->{
                        store.setHidden(app,false);
                        updateNewCount();refreshRanking();render();
                        restore.dismiss();list.dismiss();
                        handler.post(()->{if(!isDestroyed()&&resumed)showHiddenApps();});
                    }).setNegativeButton("Назад",null).show();
        }).setNegativeButton("Назад",null).show();
    }

    private void chooseDestination(AppEntry app) {
        String[] names = new String[categories.size()]; for (int i = 0; i < names.length; i++) names[i] = categories.get(i).title;
        dialog(app.label + " → категория").setItems(names, (d, which) -> {
            store.assign(app, categories.get(which)); updateNewCount(); refreshRanking(); render(); status.setText(app.label + " → " + categories.get(which).title);
        }).setNegativeButton("Назад", null).show();
    }

    private void chooseAppForCategory() {
        chooseAppsForCategory(currentCategory(), false);
    }

    private void chooseAppsForCategory(Category destination, boolean onlyUnassigned){
        List<AppEntry> available = new ArrayList<>(menuApps());
        if(onlyUnassigned)available.removeIf(app->{
            String current=store.category(app);
            return !current.equals(destination.id)&&!current.equals(Category.INBOX.id);
        });
        Comparator<AppEntry> checkedFirst=Comparator
                .comparingInt((AppEntry app)->store.category(app).equals(destination.id)?0:1)
                .thenComparing(app->app.label,String.CASE_INSENSITIVE_ORDER).thenComparing(app->app.id);
        available.sort(checkedFirst);

        ScrollView scroll=new ScrollView(this);
        LinearLayout rows=column();
        rows.setPadding(dp(12),dp(4),dp(12),dp(4));
        scroll.addView(rows);
        if(available.isEmpty()) rows.addView(text("Нет доступных приложений",16,MUTED));
        for(AppEntry app:available) {
            LinearLayout row=panelRow(app.label,null,"tv");
            row.setTag(app.id);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            TvSourceCheckBox check=new TvSourceCheckBox(this,theme);
            check.setFocusable(false);
            check.setClickable(false);
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            check.setChecked(store.category(app).equals(destination.id));
            row.addView(check,0,new LinearLayout.LayoutParams(dp(48),dp(48)));
            row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                    super.onInitializeAccessibilityNodeInfo(host,info);
                    info.setClassName(android.widget.CheckBox.class.getName());
                    info.setText(app.label);
                    info.setCheckable(true);
                    info.setChecked(check.isChecked());
                }
            });
            row.setOnClickListener(v->{
                boolean focused=row.hasFocus();
                int before=available.indexOf(app);
                store.assign(app,check.isChecked()?Category.INBOX:destination);
                check.setChecked(store.category(app).equals(destination.id));
                row.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
                available.sort(checkedFirst);
                int after=available.indexOf(app);
                if(before!=after){
                    int previousScrollY=scroll.getScrollY();
                    rows.removeViewAt(before);
                    rows.addView(row,after,new LinearLayout.LayoutParams(-1,-2));
                    // Keep the cursor on the same position, not on the row that just moved.
                    View replacement=focused?rows.getChildAt(before):null;
                    if(replacement!=null)replacement.requestFocusFromTouch();
                    android.view.ViewTreeObserver observer=scroll.getViewTreeObserver();
                    observer.addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
                        @Override public boolean onPreDraw(){
                            scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                            // ScrollView may scroll automatically during layout. Do not undo newer D-pad moves.
                            if(replacement==null||replacement.hasFocus())scroll.scrollTo(0,previousScrollY);
                            return true;
                        }
                    });
                }
                selectedApp=0;
                updateNewCount();refreshRanking();render();
            });
            rows.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        AlertDialog picker=dialog("Добавить в «" + destination.title + "»").setView(scroll)
                .setNegativeButton("Готово",null).show();
        View done=picker.getButton(AlertDialog.BUTTON_NEGATIVE);
        for(int i=0;i<available.size();i++) {
            View row=rows.getChildAt(i);
            row.setOnKeyListener((view,key,event)->{
                if(key!=KeyEvent.KEYCODE_DPAD_UP&&key!=KeyEvent.KEYCODE_DPAD_DOWN)return false;
                if(event.getAction()==KeyEvent.ACTION_DOWN){
                    int next=rows.indexOfChild(view)+(key==KeyEvent.KEYCODE_DPAD_DOWN?1:-1);
                    if(next>=0)focusCategoryPickerRow(next<rows.getChildCount()?rows.getChildAt(next):done);
                }
                return true;
            });
        }
        done.setOnKeyListener((view,key,event)->{
            if(key!=KeyEvent.KEYCODE_DPAD_UP||available.isEmpty())return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN)focusCategoryPickerRow(rows.getChildAt(rows.getChildCount()-1));
            return true;
        });
        if(!available.isEmpty())rows.post(()->{
            if(picker.isShowing()&&activeDialog==picker&&!touchInput())focusCategoryPickerRow(rows.getChildAt(0));
        });
    }

    private void focusCategoryPickerRow(View row) {
        row.requestFocusFromTouch();
        row.post(()->{
            if(row.hasFocus())row.requestRectangleOnScreen(new Rect(0,0,row.getWidth(),row.getHeight()),true);
        });
    }

    private static final String MOVE_CATEGORY_UP = "Переместить категорию вверх";
    private static final String MOVE_CATEGORY_DOWN = "Переместить категорию вниз";
    private static final String SET_HOME_CATEGORY = "Категория по умолчанию для Home";
    private static final String CURRENT_HOME_CATEGORY = "✓ Категория по умолчанию для Home";
    private static final String ADD_CATEGORY = "+ Добавить категорию";

    private android.widget.ArrayAdapter<String> categoryMenuAdapter(List<String> labels){
        return new android.widget.ArrayAdapter<String>(new android.view.ContextThemeWrapper(this,theme.style()),
                android.R.layout.simple_list_item_1,new ArrayList<>(labels)){
            @Override public View getView(int position,View recycled,ViewGroup parent){
                TextView label=(TextView)super.getView(position,recycled,parent);
                label.setTextColor(INK);
                FontChoice.apply(label);
                return label;
            }
        };
    }
    private void replaceCategoryItems(AlertDialog dialog,List<String> items,int index){
        android.widget.ListView list=dialog.getListView();
        @SuppressWarnings("unchecked") android.widget.ArrayAdapter<String> adapter=
                (android.widget.ArrayAdapter<String>)list.getAdapter();
        adapter.setNotifyOnChange(false);
        adapter.clear();
        adapter.addAll(items);
        adapter.notifyDataSetChanged();
        list.setSelection(Math.max(0,Math.min(index,items.size()-1)));
    }
    private List<String> categoryActions(String id) {
        List<String> actions=new ArrayList<>(java.util.Arrays.asList("Основное приложение",
                "Добавить / перенести приложение","Статистика","Переименовать категорию","Удалить категорию","Иконка категории"));
        actions.add(categories.get(RuntimeOptions.homeRow(store.settings(),categories)).id.equals(id)
                ? CURRENT_HOME_CATEGORY : SET_HOME_CATEGORY);
        if(Category.canMove(categories,id,-1))actions.add(MOVE_CATEGORY_UP);
        if(Category.canMove(categories,id,1))actions.add(MOVE_CATEGORY_DOWN);
        return actions;
    }
    private void showQuickCategoryActions(){
        confirmDown=false;
        Category destination=currentCategory();
        dialog(destination.title,true).setItems(new String[]{"Добавить приложение","Перенести приложение","Основное приложение"},(d,index)->{
            if(index==2)choosePrimary();
            else if(index==0)chooseAppsForCategory(destination,true);
            else chooseQuickAssignment(destination);
        }).setNegativeButton("Назад",null).show();
    }

    private void chooseQuickAssignment(Category destination){
        List<AppEntry> candidates=new ArrayList<>();
        for(AppEntry app:menuApps()){
            String current=store.category(app);
            if(current.equals(destination.id))continue;
            boolean unassigned=Category.INBOX.id.equals(current);
            if(!unassigned)candidates.add(app);
        }
        candidates.sort(Comparator.comparing(app->app.label,String.CASE_INSENSITIVE_ORDER));
        String title="Перенести приложение";
        if(candidates.isEmpty()){
            dialog(title).setMessage("В других категориях нет приложений для переноса.").setNegativeButton("Назад",null).show();
            return;
        }
        String[] names=new String[candidates.size()];
        for(int i=0;i<names.length;i++){
            AppEntry app=candidates.get(i);
            String current=store.category(app);
            int index=Category.indexOfId(categories,current);
            names[i]=index>=0?app.label+" · "+categories.get(index).title:app.label;
        }
        dialog(title).setItems(names,(d,index)->{
            store.assign(candidates.get(index),destination);
            selectedApp=0;
            updateNewCount();
            refreshRanking();
            render();
        }).setNegativeButton("Назад",null).show();
    }

    private void showCategorySettings(AlertDialog manager) {
        confirmDown=false;
        Category category=currentCategory();
        AlertDialog actions=dialog(category.title).setAdapter(categoryMenuAdapter(categoryActions(category.id)),null)
                .setNegativeButton("Назад",null).create();
        actions.show();
        actions.getListView().setOnItemClickListener((parent,view,index,rowId)->{
            String action=(String)parent.getItemAtPosition(index);
            switch(action){
                case "Основное приложение":choosePrimary();break;
                case "Добавить / перенести приложение":chooseAppForCategory();break;
                case "Статистика":showStatistics();break;
                case "Переименовать категорию":editCategory(category);break;
                case "Удалить категорию":removeCategory(category);break;
                case "Иконка категории":chooseCategoryIcon(category);break;
                case SET_HOME_CATEGORY:
                case CURRENT_HOME_CATEGORY:
                    store.settings().edit().putString("startCategory",category.id).apply();
                    replaceCategoryItems(actions,categoryActions(category.id),index);
                    break;
                case MOVE_CATEGORY_UP:
                case MOVE_CATEGORY_DOWN:
                    int step=action.equals(MOVE_CATEGORY_UP)?-1:1;
                    if(!store.moveCategory(category.id,step))return;
                    refreshRanking();
                    createRows(); // The same positions now have different category icons and labels.
                    renderedRow=-1;
                    render();
                    if(manager!=null&&manager.isShowing()){
                        replaceCategoryItems(manager,categoryManagerItems(),Category.indexOfId(categories,category.id)+1);
                    }
                    List<String> next=categoryActions(category.id);
                    int focus=next.indexOf(action);
                    if(focus<0)focus=next.indexOf(step<0?MOVE_CATEGORY_DOWN:MOVE_CATEGORY_UP);
                    replaceCategoryItems(actions,next,focus);
                    break;
            }
        });
    }

    private void chooseCategoryIcon(Category category){
        LinearLayout gallery=column();gallery.setPadding(dp(12),dp(8),dp(12),dp(8));
        ScrollView scroll=new ScrollView(this);scroll.addView(gallery);
        AlertDialog picker=dialog("Иконка · "+category.title).setView(scroll).setNegativeButton("Назад",null)
                .setNeutralButton("По умолчанию",(d,w)->{store.settings().edit().remove("categoryIcon:"+category.id).apply();uiSignature="";}).create();
        int columns=compact?3:5;LinearLayout line=null;View checked=null;
        String selected=CategoryIcons.resolve(category.id,store.settings().getString("categoryIcon:"+category.id,""));
        for(int index=0;index<CategoryIcons.ALL.length;index++){
            String[] entry=CategoryIcons.ALL[index];if(index%columns==0){line=horizontal();gallery.addView(line,new LinearLayout.LayoutParams(-1,dp(100)));}
            LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(6),dp(6),dp(6),dp(6));
            boolean current=selected.equals(entry[0]);tile.setBackground(surface(PANEL,current?ACCENT:theme.line));
            tile.addView(icon(entry[0]),new LinearLayout.LayoutParams(dp(42),dp(42)));TextView label=text(entry[1],12,INK);label.setGravity(Gravity.CENTER);label.setMaxLines(2);tile.addView(label);
            tile.setContentDescription(entry[1]+(current?" · выбрано":""));actionable(tile);focusOutline(tile,ACCENT);
            tile.setOnClickListener(v->{store.settings().edit().putString("categoryIcon:"+category.id,entry[0]).apply();picker.dismiss();uiSignature="";});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-1,1);size.setMargins(dp(3),dp(3),dp(3),dp(3));line.addView(tile,size);if(current)checked=tile;
        }
        picker.show();if(picker.getWindow()!=null)picker.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(760)),(int)(getResources().getDisplayMetrics().heightPixels*.84f));
        if(checked!=null){View initial=checked;initial.post(()->{initial.requestFocus();initial.requestRectangleOnScreen(new Rect(0,0,initial.getWidth(),initial.getHeight()),true);});}
        handler.post(this::updateIconMotion);
    }

    private void choosePrimary() {
        Category category = currentCategory(); List<AppEntry> entries = new ArrayList<>(currentApps());
        List<String> labels = new ArrayList<>(); labels.add("Автоматически по привычкам");
        int checked = 0; String pinned = store.pin(category);
        for (int i = 0; i < entries.size(); i++) { labels.add(entries.get(i).label); if (entries.get(i).id.equals(pinned)) checked = i + 1; }
        dialog("Основное · " + category.title).setSingleChoiceItems(labels.toArray(new String[0]), checked, (d, which) -> {
            if (which == 0) store.unpin(category); else store.pin(category, entries.get(which - 1).id);
            selectedApp = 0; alternativeMode = false; refreshRanking(); render(); d.dismiss();
        }).setNegativeButton("Назад", null).show();
    }

    private void showStatistics() {
        StringBuilder report = new StringBuilder("Рейтинг = за 30 дней + 2 × за 7 дней. Для сортировки прибавляется ручной приоритет из веб-настроек.\n\n");
        for (AppEntry app : currentApps()) report.append(app.label).append(" · ").append(app.score).append(" баллов\nЗа неделю: ").append(app.week).append(" · За месяц: ").append(app.month).append("\nРучной приоритет: ").append(store.priority(app.id)).append("\n\n");
        dialog("Статистика · " + currentCategory().title).setMessage(report.toString()).setPositiveButton("Закрыть", null)
                .setNeutralButton("Сбросить всю статистику", (d, which) -> dialog("Сбросить статистику запусков?").setMessage("Ручные закрепления и категории сохранятся.")
                        .setPositiveButton("Сбросить", (inner, action) -> { store.resetStatistics(); refreshRanking(); render(); }).setNegativeButton("Отмена", null).show()).show();
    }

    private List<String> categoryManagerItems(){
        List<String> choices=new ArrayList<>();
        choices.add(ADD_CATEGORY);
        for(Category category:categories)choices.add(category.title);
        return choices;
    }
    private void showCategoryManager(){
        AlertDialog manager=dialog("Категории").setAdapter(categoryMenuAdapter(categoryManagerItems()),null)
                .setNegativeButton("Назад",null).create();
        manager.show();
        manager.getListView().setOnItemClickListener((parent,view,index,id)->{
            if(index==0)showNewCategory(manager);
            else {
                selectedRow=index-1;
                selectedApp=0;alternativeMode=false;
                render();showCategorySettings(manager);
            }
        });
    }

    private void showNewCategory(android.content.DialogInterface manager) {
        List<Category> presets=Category.availablePresets(store.categories());
        String[] labels=new String[presets.size()+1];
        for(int i=0;i<presets.size();i++) labels[i]=presets.get(i).title;
        labels[presets.size()]="Своё название…";
        dialog("Новая категория",true).setItems(labels,(picker,index)->{
            if(index==presets.size()){
                editCategory(null,()->finishCategoryCreation(manager,picker,true));
            }else if(store.addCategoryPreset(presets.get(index).id)){
                finishCategoryCreation(manager,picker,false);
            }else{
                picker.dismiss();handler.post(()->{if(!isDestroyed()&&resumed)showNewCategory(manager);});
            }
        }).setNegativeButton("Назад",null).show();
    }

    private void finishCategoryCreation(android.content.DialogInterface manager,
                                        android.content.DialogInterface picker, boolean customizeIcon) {
        refreshRanking();updateNewCount();render();
        picker.dismiss();manager.dismiss();
        Category added=categories.get(categories.size()-1);
        handler.post(()->{
            if(isDestroyed()||!resumed)return;
            showCategoryManager();
            if(customizeIcon)chooseCategoryIcon(added);
        });
    }

    private void editCategory(Category category){editCategory(category,null);}
    private void editCategory(Category category,Runnable onAdded) {
        EditText input = new EditText(this); input.setSingleLine(); input.setTextSize(18); input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        input.setHint("Введите название");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        if (category != null) input.setText(category.title);
        LinearLayout field=dialogStyle.fields(input);
        AlertDialog edit = dialog(category == null ? "Своё название" : "Название категории").setView(field)
                .setPositiveButton("Сохранить", null).setNegativeButton("Отмена", null).create();
        edit.show();
        input.setOnEditorActionListener((view,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
            edit.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            return true;
        });
        edit.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = input.getText().toString().trim();
            if (title.isEmpty()) { input.setError("Введите название"); return; }
            if(category==null){
                if(!store.addCategory(title)){input.setError("Категория с таким названием уже есть");return;}
                edit.dismiss();
                if(onAdded!=null)onAdded.run();
            }else{
                store.rename(category,title);
                refreshRanking(); render(); edit.dismiss();
            }
        });
    }

    private void removeCategory(Category category) {
        if (categories.size() <= 1) { dialog("Категории").setMessage("Оставьте хотя бы одну категорию.").setPositiveButton("Понятно", null).show(); return; }
        dialog("Удалить «" + category.title + "»?").setMessage("Приложения перейдут в NEW в левом меню. Установленные приложения не удаляются.")
                .setPositiveButton("Удалить категорию", (d, which) -> { store.removeCategory(category, apps); selectedApp = 0; alternativeMode = false; refreshRanking(); render();dismissDialogs();showCategoryManager(); })
                .setNegativeButton("Отмена", null).show();
    }
    private void showScenarios() {
        List<Scenario> scenarios=store.scenarios(); List<String> labels=new ArrayList<>(); labels.add("Состояние / отмена");
        for(Scenario scenario:scenarios) labels.add(scenario.name);
        dialog("Сценарии · для выбранного приложения",true).setItems(labels.toArray(new String[0]),(d,which) -> {
            if(which==0) {
                AlertDialog.Builder info=dialog("Сценарий").setMessage(scenarioRunner.message()+"\n\nРедактор находится в веб-управлении. Открытие VPN-приложения не включает VPN автоматически.").setNegativeButton("Назад",null);
                if(scenarioRunner.active()) info.setPositiveButton("Отменить",(inner,action) -> scenarioRunner.cancel());
                if(scenarioRunner.state().equals("return")) info.setNeutralButton("Продолжить",(inner,action) -> scenarioRunner.resume());
                info.show();
            } else if(currentApps().isEmpty() || currentApps().get(selectedApp).id.equals("@all")) status.setText("Сначала выберите приложение для сценария");
            else scenarioRunner.start(scenarios.get(which-1),currentApps().get(selectedApp).id);
        }).setNegativeButton("Назад",null).show();
    }
    @Override public boolean remoteVisible() { return resumed && ready && !isDestroyed(); }
    @Override public org.json.JSONObject remoteState() throws Exception {
        org.json.JSONObject result=new org.json.JSONObject().put("available",remoteVisible()).put("message",status==null?"":status.getText().toString()).put("scenarioState",scenarioRunner.state());
        if(ready && !currentApps().isEmpty()) result.put("selectedApp",currentApps().get(selectedApp).id);
        return result;
    }
    @Override public void configChanged(boolean imported) {
        if(isDestroyed()) return;
        if(imported) scenarioRunner.cancel();
        if(!ready) return;
        selectedApp=0; alternativeMode=false; refreshRanking(); layout=store.layout(); buildUi();
    }
    @Override public org.json.JSONObject remote(org.json.JSONObject command) throws Exception {
        String action=command.getString("action");
        if(action.equals("cancelScenario")) scenarioRunner.cancel();
        else if(action.equals("resumeScenario")) scenarioRunner.resume();
        else if(action.equals("key")) {
            String key=command.getString("key"); int code;
            switch(key) {
                case "UP":code=KeyEvent.KEYCODE_DPAD_UP;break; case "DOWN":code=KeyEvent.KEYCODE_DPAD_DOWN;break;
                case "LEFT":code=KeyEvent.KEYCODE_DPAD_LEFT;break; case "RIGHT":code=KeyEvent.KEYCODE_DPAD_RIGHT;break;
                case "OK":code=KeyEvent.KEYCODE_DPAD_CENTER;break; case "BACK":code=KeyEvent.KEYCODE_BACK;break;
                case "HOME": goHome(); return new org.json.JSONObject().put("ok",true);
                case "MENU": updateInput(false);remoteHint.input();dismissDialogs();showDrawer();restoreFocus(null); return new org.json.JSONObject().put("ok",true);
                case "LONG_OK": updateInput(false);remoteHint.input();dismissDialogs();showQuickCategoryActions();restoreFocus(null); return new org.json.JSONObject().put("ok",true);
                default: throw new AdminApi.Problem(400,"Неизвестная кнопка");
            }
            updateInput(false);noteRemoteHint(code);
            AlertDialog current=activeDialog;
            if(current!=null && current.isShowing()) { WindowFocus.dispatch(current,code); }
            else { wakeIdle();dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code)); dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code)); }
        } else if(action.equals("select") || action.equals("launch")) {
            String id=command.getString("app"); AppEntry found=null;
            for(AppEntry app:apps) if(!store.isHidden(app)&&app.id.equals(id)) found=app;
            if(found==null) throw new AdminApi.Problem(404,"Приложение не найдено");
            int row=-1,column=0;
            for(int r=0;r<ranked.size();r++) for(int c=0;c<ranked.get(r).size();c++) if(ranked.get(r).get(c).id.equals(id)) { row=r;column=c; }
            if(row>=0) { selectedRow=row;selectedApp=column;alternativeMode=column>0; render(); }
            else if(action.equals("select")) throw new AdminApi.Problem(409,"Это приложение в NEW. Его можно запустить или назначить в категорию.");
            if(action.equals("launch")) {
                panelLaunching=true;dismissDialogs();panelLaunching=false;
                if(row>=0 && !store.scenario(currentCategory()).isEmpty()) launchSelected();
                else { scenarioRunner.cancel(); scenarioNotice=null; if(!launch(found)) throw new AdminApi.Problem(409,"Не удалось открыть приложение"); }
            }
        } else throw new AdminApi.Problem(400,"Неизвестное действие пульта");
        return new org.json.JSONObject().put("ok",true);
    }
}
