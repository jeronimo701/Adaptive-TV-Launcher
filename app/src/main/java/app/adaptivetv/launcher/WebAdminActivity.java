package app.adaptivetv.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class WebAdminActivity extends Activity {
    boolean visible;
    private WebRuntime runtime;
    private TextView address,code,message;private android.widget.ImageView qr;
    private Button toggle;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean starting;
    private ScreenStyle style;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private TextView text(String value,int size) { TextView view=new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(0xffedf2f3); view.setPadding(0,dp(6),0,dp(6)); return view; }
    private Button button(String title,Runnable action) {
        Button view=new Button(this); view.setText(title); view.setTextSize(15); view.setMinHeight(dp(52)); view.setTextColor(0xffedf2f3);
        GradientDrawable background=new GradientDrawable(); background.setColor(0xff1b2328); background.setCornerRadius(dp(10)); view.setBackground(background);
        StateListDrawable focus=new StateListDrawable(); GradientDrawable border=new GradientDrawable(); border.setColor(Color.TRANSPARENT); border.setCornerRadius(dp(10)); border.setStroke(dp(2),0xffa6dbc4);
        focus.addState(new int[]{android.R.attr.state_focused},border); focus.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)); view.setDefaultFocusHighlightEnabled(false);view.setForeground(focus); view.setOnClickListener(v -> action.run()); return view;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);style=new ScreenStyle(this); runtime=WebRuntime.get(this); runtime.screen(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(28),dp(20),dp(28),dp(20)); root.setGravity(Gravity.CENTER_VERTICAL); root.setBackgroundColor(0xff101416);
        root.addView(text("Веб-управление",25)); address=text("",20); root.addView(address); code=text("",28); code.setTextColor(0xffa6dbc4); root.addView(code);
        message=text("",14); root.addView(message);qr=new android.widget.ImageView(this);qr.setContentDescription("QR-код подключения к веб-пульту");root.addView(qr,new LinearLayout.LayoutParams(dp(Math.min(220,Math.max(136,getResources().getConfiguration().screenHeightDp/3))),dp(Math.min(220,Math.max(136,getResources().getConfiguration().screenHeightDp/3)))));
        toggle=button("Включить",this::toggle); LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2); params.topMargin=dp(12); root.addView(toggle,params);
        root.addView(button("На главный экран — управление из браузера",this::finish),params);
        style.accent(code);style.accent(address);style.muted(message);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.addView(root);root.setBackgroundColor(Color.TRANSPARENT);setContentView(scroll);style.attach(scroll); refreshStatus();
    }
    @Override protected void onResume() { super.onResume(); visible=true;style.resume(); runtime.visibleScreen(this,true); refreshStatus(); }
    @Override protected void onPause() { visible=false;style.pause(); runtime.visibleScreen(this,false); super.onPause(); }
    @Override public void onDestroy() {style.close(); handler.removeCallbacksAndMessages(null); super.onDestroy(); }
    void refreshStatus() {
        if (address==null) return;
        address.setText(runtime.addresses()); code.setText(runtime.enabled()?"Код: "+runtime.code():"");
        String link=runtime.pairingUrl();qr.setVisibility(link.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);if(!link.isEmpty())try{qr.setImageDrawable(new QrDrawable(link));}catch(Exception error){qr.setVisibility(android.view.View.GONE);}
        toggle.setText(starting?"Включение…":runtime.enabled()?"Выключить веб-управление":"Включить веб-управление"); toggle.setEnabled(!starting);
        message.setText(runtime.enabled()?"Наведите камеру телефона на QR-код: страница откроется и подключится автоматически. Или откройте адрес и введите код вручную. В браузере доступны настройки, сценарии и пульт. Нажмите «На главный экран» здесь или Home в браузере. Сеанс работает до выключения или завершения процесса Android.":"Веб-сервер выключен: порт и рабочие потоки закрыты. Он не включается автоматически при запуске или перезагрузке.");
    }
    private void toggle() {
        if(runtime.enabled()) { runtime.stop(); refreshStatus(); return; }
        starting=true; refreshStatus();
        Thread task=new Thread(() -> {
            String error=null; try { runtime.start(); } catch(Exception failure) { error="Не удалось включить: "+failure.getMessage(); }
            String result=error;
            handler.post(() -> { starting=false; if(isDestroyed()) return; refreshStatus(); if(result!=null) message.setText(result); });
        },"AdaptiveTV-web-start"); task.setDaemon(true); task.start();
    }
}
