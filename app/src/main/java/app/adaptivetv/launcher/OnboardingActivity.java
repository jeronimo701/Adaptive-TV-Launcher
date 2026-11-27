package app.adaptivetv.launcher;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class OnboardingActivity extends android.app.Activity {
    private LauncherStore store;private int step;private SetupUi ui;private ThemePreview preview;private String signature="";
    @Override public void onCreate(Bundle state){super.onCreate(state);store=new LauncherStore(this);SetupUi.fullscreen(this);if(state!=null)step=Math.max(0,Math.min(3,state.getInt("step",0)));draw();}
    private String signature(){return store.settings().getAll().toString();}
    private void draw(){
        if(preview!=null)preview.active(false);ui=new SetupUi(this);signature=signature();
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.setBackgroundColor(ui.theme.bg);frame.setPadding(ui.dp(24),ui.dp(16),ui.dp(24),ui.dp(16));
        LinearLayout root=ui.column();android.widget.FrameLayout.LayoutParams bounds=new android.widget.FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels-ui.dp(48),ui.dp(1100)),-1,Gravity.CENTER_HORIZONTAL);frame.addView(root,bounds);
        LinearLayout header=ui.row();TextView brand=ui.text("Adaptive TV",20,ui.theme.ink);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));header.addView(ui.text("Шаг "+(step+1)+" из 4",14,ui.theme.muted));root.addView(header);
        root.addView(ui.text(new String[]{"●  ○  ○  ○","●  ●  ○  ○","●  ●  ●  ○","●  ●  ●  ●"}[step],13,ui.theme.accent));
        boolean wide=getResources().getConfiguration().screenWidthDp>=800;
        LinearLayout body=wide?ui.row():ui.column();body.setGravity(Gravity.CENTER_VERTICAL);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(body);LinearLayout.LayoutParams bodySpace=new LinearLayout.LayoutParams(-1,0,1);bodySpace.setMargins(0,ui.dp(12),0,ui.dp(10));root.addView(scroll,bodySpace);
        LinearLayout content=ui.card();body.addView(content,wide?new LinearLayout.LayoutParams(0,-2,1.08f):new LinearLayout.LayoutParams(-1,-2));
        TextView title=ui.text(new String[]{"Добро пожаловать","Выберите свой стиль","Ваш домашний экран","Всё готово к запуску"}[step],26,ui.theme.ink);title.setTypeface(null,android.graphics.Typeface.BOLD);content.addView(title);
        TextView info=ui.text(new String[]{
            "Любимое кино, телеканалы, YouTube и другие приложения — под рукой. Открывайте нужное с пульта одним нажатием.\n\nДавайте подберём оформление и настроим ваш домашний экран.",
            "Сравните темы, акценты и рамки на примере главного экрана. Изменения сохранятся после «Применить».",
            "Выберите Adaptive TV домашним экраном в настройках Android. Если прошивка ограничивает выбор, доступны помощь ADB и опциональный помощник HOME.",
            "↑/↓ — категории · OK — запуск\n→ — альтернативы · ← — меню\nУдержание OK — настройки\n\nНовые приложения ждут распределения в NEW."
        }[step],16,ui.theme.muted);info.setPadding(0,ui.dp(12),0,ui.dp(14));info.setLineSpacing(ui.dp(3),1);content.addView(info);
        if(step==0)content.addView(ui.text("Настроить сейчас или начать пользоваться сразу",14,ui.theme.accent));
        if(step==1){LinearLayout actions=ui.row();ui.addAction(actions,ui.button("Темы и цвета",false,()->startActivity(new Intent(this,ThemeEditorActivity.class))));content.addView(actions);}
        if(step==2){LinearLayout actions=ui.row();ui.addAction(actions,ui.button("Назначить HOME",false,()->startActivity(new Intent(this,HomeSetupActivity.class))));content.addView(actions);}
        if(step==3){LinearLayout actions=ui.column();LinearLayout one=ui.row();ui.addAction(one,ui.button("Распределить NEW",false,()->finishWizard(true)));actions.addView(one);LinearLayout two=ui.row();ui.addAction(two,ui.button("Обои и VPN",false,()->startActivity(new Intent(this,PreferencesActivity.class))));actions.addView(two);content.addView(actions);}
        LinearLayout sample=ui.column();LinearLayout.LayoutParams sampleSpace=wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);if(wide)sampleSpace.leftMargin=ui.dp(20);else sampleSpace.topMargin=ui.dp(16);body.addView(sample,sampleSpace);
        sample.addView(ui.text("Ваше оформление",14,ui.theme.muted));preview=new ThemePreview(this,ui.theme);preview.setLayout(store.layout());sample.addView(preview,new LinearLayout.LayoutParams(-1,ui.dp(Math.max(120,Math.min(230,getResources().getConfiguration().screenHeightDp-200)))));sample.addView(ui.text("Цвета темы · пример главного экрана",12,ui.theme.muted));preview.setTheme(ui.theme,VisualStyle.duration(store.settings().getString("motion","short"),android.animation.ValueAnimator.areAnimatorsEnabled())>0);
        LinearLayout nav=ui.row();if(step>0)ui.addAction(nav,ui.button("Назад",false,()->{step--;draw();}));ui.addAction(nav,ui.button("Пропустить мастер",false,()->finishWizard(false)));View space=new View(this);nav.addView(space,new LinearLayout.LayoutParams(0,1,1));android.widget.Button next=ui.button(step==3?"Начать":"Далее",true,()->{if(step==3)finishWizard(false);else{step++;draw();}});ui.addAction(nav,next);
        android.widget.HorizontalScrollView footer=new android.widget.HorizontalScrollView(this);footer.setHorizontalScrollBarEnabled(false);footer.setFillViewport(true);footer.addView(nav);root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        setContentView(frame);WindowFocus.tvTargets(frame,store.settings().getString("inputMode","auto").equals("tv"));preview.active(true);if(!store.settings().getString("inputMode","auto").equals("touch"))next.post(()->WindowFocus.restore(frame,next));
    }
    private void finishWizard(boolean openNew){store.settings().edit().putBoolean("onboardingDone",true).apply();startActivity(new Intent(this,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("openNew",openNew));finish();}
    @Override public void onBackPressed(){if(step>0){step--;draw();}else finishWizard(false);}
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("step",step);super.onSaveInstanceState(state);}
    @Override protected void onResume(){super.onResume();SetupUi.fullscreen(this);if(!signature.equals(signature()))draw();if(preview!=null)preview.active(true);WebRuntime.get(this).visibleScreen(this,true);}
    @Override protected void onPause(){if(preview!=null)preview.active(false);WebRuntime.get(this).visibleScreen(this,false);super.onPause();}
    @Override protected void onDestroy(){if(preview!=null)preview.active(false);store.close();super.onDestroy();}
}
