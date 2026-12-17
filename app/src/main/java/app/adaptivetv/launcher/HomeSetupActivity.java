package app.adaptivetv.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;

/** User-initiated setup only. No boot interception, background watchdog or package disabling. */
public final class HomeSetupActivity extends Activity {
    private static final int REQUEST_HOME_ROLE = 7201;
    private static final int BG = 0xff101416, PANEL = 0xff1b2328, INK = 0xffedf2f3, MUTED = 0xffa5b0b6, ACCENT = 0xffa6dbc4;
    private TextView status, details, outcome;
    private Button assign;
    private ScreenStyle style;
    private HomeSupport.Route route = HomeSupport.Route.UNAVAILABLE;
    private String lastAction = "После назначения вернитесь сюда: статус читается заново из Android.";
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(color); return view;
    }
    private Button button(String title, Runnable action) {
        Button button = new Button(this); button.setText(title); button.setTextSize(15); button.setTextColor(INK);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); button.setMinHeight(dp(52)); button.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable background = new GradientDrawable(); background.setColor(PANEL); background.setCornerRadius(dp(10)); button.setBackground(background);
        StateListDrawable focus = new StateListDrawable();
        GradientDrawable stroke = new GradientDrawable(); stroke.setColor(Color.TRANSPARENT); stroke.setCornerRadius(dp(10)); stroke.setStroke(dp(2), ACCENT);
        focus.addState(new int[]{android.R.attr.state_focused}, stroke); focus.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)); button.setDefaultFocusHighlightEnabled(false);button.setForeground(focus);
        button.setOnClickListener(view -> action.run()); return button;
    }
    private void addAction(LinearLayout parent, Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(8); parent.addView(button, params);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        style=new ScreenStyle(this);
        if (state != null) lastAction = state.getString("lastAction", lastAction);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(28), dp(20), dp(28), dp(24)); scroll.addView(content);
        content.addView(label("Домашний экран", 25, INK));
        status = label("", 18, ACCENT); status.setPadding(0, dp(12), 0, dp(4)); status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE); content.addView(status);
        details = label("", 14, MUTED); content.addView(details);
        outcome = label(lastAction, 13, MUTED); outcome.setPadding(0, dp(8), 0, dp(10)); content.addView(outcome);
        assign = button("Назначить Adaptive TV", this::requestAssignment); addAction(content, assign);
        addAction(content, button("Открыть выбор домашнего приложения", () -> openSettings(true)));
        addAction(content, button("Обновить статус", () -> { lastAction = "Состояние назначения прочитано заново."; refresh(); }));
        addAction(content, button("ADB: помощь для ограниченных прошивок", this::showAdbHelp));
        addAction(content, button("Системные настройки", () -> openSettings(false)));
        addAction(content,button("Помощник HOME · без Shizuku",this::showHomeAssist));
        addAction(content, button("Вернуться в лаунчер", this::finish));
        style.accent(status);style.muted(details);style.muted(outcome);setContentView(scroll);style.attach(scroll);
    }
    @Override protected void onResume() { super.onResume();style.resume(); WebRuntime.get(this).visibleScreen(this,true); refresh(); }
    @Override protected void onPause() {style.pause(); WebRuntime.get(this).visibleScreen(this,false); super.onPause(); }
    @Override protected void onDestroy(){style.close();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle state) { state.putString("lastAction", lastAction); super.onSaveInstanceState(state); }

    private void refresh() {
        PackageManager pm = getPackageManager(); ComponentName home = null; boolean readFailed = false;
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            if (resolved != null && resolved.activityInfo != null) {
                // ResolverActivity is not an assigned HOME. Accept a result only if it
                // is itself one of the visible, real HOME candidates.
                for (ResolveInfo candidate : pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)) {
                    if (candidate.activityInfo != null && candidate.activityInfo.packageName.equals(resolved.activityInfo.packageName)
                            && candidate.activityInfo.name.equals(resolved.activityInfo.name)) {
                        home = new ComponentName(resolved.activityInfo.packageName, resolved.activityInfo.name); break;
                    }
                }
            }
        }
        catch (RuntimeException error) { readFailed = true; }
        boolean roleAvailable = false, roleHeld = false;
        if (Build.VERSION.SDK_INT >= 29) {
            try { roleAvailable = RoleAccess.available(this); roleHeld = roleAvailable && RoleAccess.held(this); }
            catch (RuntimeException error) { roleAvailable = false; }
        }
        boolean ours = home != null && getPackageName().equals(home.getPackageName());
        route = HomeSupport.route(ours, roleAvailable && !roleHeld, canOpen(Settings.ACTION_HOME_SETTINGS), canOpen(Settings.ACTION_SETTINGS));
        status.setText(HomeSupport.status(ours, home != null, roleHeld));
        String current = "Не выбран или недоступен для чтения";
        if (home != null) {
            try { current = pm.getActivityInfo(home, 0).loadLabel(pm).toString() + " · " + home.getPackageName(); }
            catch (PackageManager.NameNotFoundException | SecurityException error) { current = home.getPackageName(); }
        }
        details.setText("Текущий HOME: " + current + "\n" + Build.MANUFACTURER + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE
                + "\nСистемное назначение HOME: " + (roleAvailable ? "доступно" : "через настройки прошивки")
                + (readFailed ? "\nПрошивка ограничила чтение текущего назначения." : ""));
        assign.setEnabled(route != HomeSupport.Route.ALREADY_HOME && route != HomeSupport.Route.UNAVAILABLE);
        assign.setText(route == HomeSupport.Route.ALREADY_HOME ? "Уже назначен" : route == HomeSupport.Route.GENERAL_SETTINGS ? "Выбрать через настройки Android" : route == HomeSupport.Route.UNAVAILABLE ? "Назначение из приложения недоступно" : "Назначить Adaptive TV");
        outcome.setText(lastAction);
    }
    private boolean canOpen(String action) {
        try { ResolveInfo info = getPackageManager().resolveActivity(new Intent(action), PackageManager.MATCH_DEFAULT_ONLY); return info != null; }
        catch (RuntimeException error) { return false; }
    }
    private void requestAssignment() {
        refresh();
        if (route == HomeSupport.Route.ALREADY_HOME || route == HomeSupport.Route.UNAVAILABLE) return;
        if (route == HomeSupport.Route.REQUEST_ROLE && Build.VERSION.SDK_INT >= 29) {
            try { RoleAccess.request(this, REQUEST_HOME_ROLE); return; }
            catch (RuntimeException error) { lastAction = "Прошивка не открыла системный запрос HOME. Пробую настройки домашнего экрана."; }
        }
        openSettings(true);
    }
    private void openSettings(boolean preferHome) {
        String[] actions = preferHome ? new String[]{Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS} : new String[]{Settings.ACTION_SETTINGS};
        for (String action : actions) {
            try {
                startActivity(new Intent(action));
                lastAction = "Настройки открыты. Выберите Adaptive TV и вернитесь сюда, чтобы увидеть фактическое назначение.";
                outcome.setText(lastAction); return;
            } catch (ActivityNotFoundException | SecurityException error) { /* Try the next supported screen. */ }
        }
        lastAction = "Прошивка не предоставляет доступный экран выбора. Откройте помощь ADB; доступность команды зависит от устройства."; refresh();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQUEST_HOME_ROLE) {
            lastAction = "Системный диалог закрыт. Выше показано текущее назначение; результат диалога сам по себе не подтверждает работу кнопки Home."; refresh();
        }
    }
    private void showAdbHelp() {
        String command = "adb shell cmd package set-home-activity --user current " + getPackageName() + "/.HomeActivity";
        String help = "На компьютере с ADB подключите приставку и разрешите отладку. Сначала посмотрите доступные команды:\n\nadb shell cmd package help\n\nЕсли set-home-activity поддерживается, выполните:\n\n" + command
                + "\n\nЗатем вернитесь и обновите статус. Нажмите Home, вернитесь из другого приложения и позднее проверьте перезагрузку. Некоторые прошивки ограничивают этот способ."
                + "\n\nКоманда не выполняется приложением автоматически. Штатный лаунчер остаётся установленным. Для обратного выбора используйте системные настройки домашнего приложения.";
        TextView text = label(help, 14, INK); text.setPadding(dp(20), dp(12), dp(20), dp(12));
        ScrollView scroll = new ScrollView(this); scroll.addView(text);
        AlertDialog helpDialog=style.dialog("Назначение через ADB").setView(scroll).setPositiveButton("Скопировать команду", (dialog, which) -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard != null) { clipboard.setPrimaryClip(ClipData.newPlainText("Adaptive TV HOME", command)); lastAction = "Команда скопирована. Она не выполнялась автоматически."; outcome.setText(lastAction); }
        }).setNegativeButton("Назад", null).create();style.show(helpDialog);
    }
    private void showHomeAssist(){boolean systemEnabled=false;android.view.accessibility.AccessibilityManager manager=getSystemService(android.view.accessibility.AccessibilityManager.class);if(manager!=null)for(android.accessibilityservice.AccessibilityServiceInfo service:manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK))if(service.getResolveInfo()!=null&&service.getResolveInfo().serviceInfo!=null&&service.getResolveInfo().serviceInfo.packageName.equals(getPackageName())&&service.getResolveInfo().serviceInfo.name.equals(HomeAssistService.class.getName()))systemEnabled=true;boolean enabled=systemEnabled&&getSharedPreferences("launcher",MODE_PRIVATE).getBoolean("homeAssist",false);String info="Необязательный способ для прошивок, где нельзя выбрать HOME. После появления штатного домашнего экрана служба попробует открыть Adaptive TV. Используются только имена окон HOME, без чтения содержимого и без перехвата клавиш. Нужен ваш ручной выбор службы в специальных возможностях. Не гарантирует запуск на каждой приставке и после каждой перезагрузки.\n\n"+getSharedPreferences("launcher",MODE_PRIVATE).getString("homeAssistStatus","Ещё не использовался");
        AlertDialog dialog=style.dialog("Помощник HOME").setMessage(info).setPositiveButton(enabled?"Выключить помощник":"Включить и открыть спецвозможности",(d,w)->{getSharedPreferences("launcher",MODE_PRIVATE).edit().putBoolean("homeAssist",!enabled).apply();if(!enabled)try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(ActivityNotFoundException error){lastAction="Экран специальных возможностей недоступен в этой прошивке.";refresh();}}).setNeutralButton("Системные спецвозможности",(d,w)->{try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(ActivityNotFoundException error){lastAction="Экран недоступен.";refresh();}}).setNegativeButton("Назад",null).create();style.show(dialog);
    }
    @TargetApi(29) private static final class RoleAccess {
        static boolean available(Activity activity) { RoleManager role = activity.getSystemService(RoleManager.class); return role != null && role.isRoleAvailable(RoleManager.ROLE_HOME); }
        static boolean held(Activity activity) { RoleManager role = activity.getSystemService(RoleManager.class); return role != null && role.isRoleHeld(RoleManager.ROLE_HOME); }
        static void request(Activity activity, int request) {
            RoleManager role = activity.getSystemService(RoleManager.class);
            if (role == null || !role.isRoleAvailable(RoleManager.ROLE_HOME)) throw new IllegalStateException("HOME unavailable");
            activity.startActivityForResult(role.createRequestRoleIntent(RoleManager.ROLE_HOME), request);
        }
    }
}
