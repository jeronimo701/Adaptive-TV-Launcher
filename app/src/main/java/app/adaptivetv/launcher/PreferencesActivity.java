package app.adaptivetv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Button;
import android.widget.TextView;
import android.widget.EditText;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Remote-friendly settings; browser and TV write the same validated portable document. */
public final class PreferencesActivity extends Activity {
    private LauncherStore store;private ScreenStyle style;private TextView status;
    private final Map<Button,java.util.function.Supplier<String>> labels=new LinkedHashMap<>();
    private final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->runOnUiThread(this::refreshLabels);
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void row(LinearLayout root,java.util.function.Supplier<String> label,Runnable action){Button button=new Button(this);button.setTextSize(16);button.setText(label.get());button.setOnClickListener(v->action.run());labels.put(button,label);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(10);root.addView(button,params);}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);store=new LauncherStore(this);style=new ScreenStyle(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(28),dp(20),dp(28),dp(24));TextView title=new TextView(this);title.setText("Поведение, обои и VPN");title.setTextSize(25);root.addView(title);status=new TextView(this);status.setTextSize(14);style.muted(status);root.addView(status);
        row(root,()->"Приложение для торрентов · "+TorrentOpener.label(this),()->TorrentOpener.choose(this,style,null,this::refreshLabels));
        row(root,()->"Затемнение при бездействии · "+store.settings().getInt("idleMinutes",2)+" мин",()->choose("Затемнять через",new String[]{"Выключено","1 минуту","2 минуты","5 минут","10 минут"},new String[]{"0","1","2","5","10"},"idleMinutes"));
        row(root,()->"Сила затемнения · "+store.settings().getInt("idlePercent",75)+"%",()->choose("Сила затемнения",new String[]{"70%","75%","80%","90%"},new String[]{"70","75","80","90"},"idlePercent"));
        row(root,()->"Начальная категория · "+startTitle(),this::chooseStart);
        row(root,()->"Режим ввода · "+RuntimeOptions.INPUT_LABELS[Math.max(0,VisualStyle.index(RuntimeOptions.INPUT_MODES,store.settings().getString("inputMode","auto")))],()->choose("Режим ввода",RuntimeOptions.INPUT_LABELS,RuntimeOptions.INPUT_MODES,"inputMode"));
        row(root,()->"Стиль элементов · "+(store.settings().getString("controlStyle","outline").equals("outline")?"Контур":"Deck"),()->choose("Стиль элементов",new String[]{"Контур","Deck"},new String[]{"outline","deck"},"controlStyle"));
        row(root,()->"Темы и цвета · предпросмотр",()->startActivity(new android.content.Intent(this,ThemeEditorActivity.class)));
        row(root,()->"Жесты · "+(store.settings().getBoolean("touchGestures",true)?"включены":"выключены"),()->toggle("touchGestures","Жесты"));
        row(root,()->"Изображение дня · "+sourceTitle(),()->choose("Источник изображения",RuntimeOptions.SOURCE_LABELS,RuntimeOptions.SOURCES,"wallpaperSource"));
        row(root,()->"Автообновление · "+(store.settings().getBoolean("wallpaperAuto",false)?"включено":"выключено"),()->toggle("wallpaperAuto","Автообновление"));
        row(root,()->"Интервал · "+store.settings().getInt("wallpaperHours",24)+" ч",()->choose("Обновлять не чаще",new String[]{"6 часов","12 часов","24 часа","48 часов","Неделя"},new String[]{"6","12","24","48","168"},"wallpaperHours"));
        row(root,()->"Обновить изображение сейчас",()->{DayWallpaper.get(this).refresh(true,()->{if(!isDestroyed())refreshLabels();});status.setText("Загрузка в фоне…");});
        row(root,()->"Доступ Reddit · OAuth",this::redditAccess);
        row(root,()->"VPN-приложение · "+store.settings().getString("vpnApp","не выбрано"),this::chooseVpn);
        row(root,()->"Управление VPN · "+store.settings().getString("vpnMode","open"),()->choose("Управление VPN",new String[]{"Открыть клиент и вернуться вручную","WireGuard · запрос подключения API"},new String[]{"open","wireguard"},"vpnMode"));
        row(root,()->"Туннель WireGuard · "+store.settings().getString("vpnTunnel",""),()->edit("vpnTunnel","Имя существующего туннеля WireGuard",64));
        row(root,()->"Разрешить управление WireGuard",()->{try{getPackageManager().getPackageInfo(VpnSupport.WIREGUARD,0);requestPermissions(new String[]{VpnSupport.PERMISSION},6601);status.setText("Также включите в WireGuard разрешение удалённого управления. Запрос API ещё не означает подключения.");}catch(Exception error){status.setText("Установите WireGuard и создайте туннель. Для других клиентов доступно открытие приложения.");}});
        row(root,()->"Назначение HOME и запуск без Shizuku",()->startActivity(new android.content.Intent(this,HomeSetupActivity.class)));
        row(root,()->"Мастер первого запуска · открыть снова",()->startActivity(new android.content.Intent(this,OnboardingActivity.class).putExtra("replay",true)));
        row(root,()->"Копия статистики",()->style.show(style.dialog("Перенос статистики").setMessage("В браузере откройте «Перенос» → отдельная копия статистики. Импорт статистики заменяет события запусков за 30 дней и не меняет настройки. Обычная копия настроек по-прежнему сохраняет статистику принимающей приставки.").setPositiveButton("Понятно",null).create()));
        row(root,()->"Назад",this::finish);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);style.attach(scroll);refreshLabels();
    }
    private String startTitle(){String id=store.settings().getString("startCategory","tv");for(Category category:store.categories())if(category.id.equals(id))return category.title;return "Первая категория";}
    private String sourceTitle(){int index=VisualStyle.index(RuntimeOptions.SOURCES,store.settings().getString("wallpaperSource","off"));return RuntimeOptions.SOURCE_LABELS[index<0?0:index];}
    private void refreshLabels(){if(status==null)return;for(Map.Entry<Button,java.util.function.Supplier<String>> entry:labels.entrySet())entry.getKey().setText(entry.getValue().get());status.setText(DayWallpaper.get(this).status());}
    private void save(String key,Object value){try{org.json.JSONObject document=new org.json.JSONObject(SettingsBackup.create(store,getSharedPreferences("torrent-search",MODE_PRIVATE)));document.getJSONObject("launcher").put(key,value);SettingsBackup.restore(document,store,getSharedPreferences("torrent-search",MODE_PRIVATE));refreshLabels();}catch(Exception error){status.setText(error.getMessage());}}
    private void chooseStart(){List<Category> categories=store.categories();String[] names=new String[categories.size()],ids=new String[categories.size()];for(int i=0;i<names.length;i++){names[i]=categories.get(i).title;ids[i]=categories.get(i).id;}choose("Начальная категория",names,ids,"startCategory");}
    private void choose(String title,String[] names,String[] values,String key){style.show(style.dialog(title).setItems(names,(d,index)->save(key,(key.equals("wallpaperHours")||key.equals("idleMinutes")||key.equals("idlePercent"))?Integer.valueOf(values[index]):values[index])).setNegativeButton("Назад",null).create());}
    private void toggle(String key,String title){style.show(style.dialog(title).setItems(new String[]{"Включить","Выключить"},(d,index)->save(key,index==0)).setNegativeButton("Назад",null).create());}
    private void edit(String key,String title,int limit){EditText field=new EditText(this);field.setSingleLine();field.setText(store.settings().getString(key,""));field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(limit)});AlertDialog dialog=style.dialog(title).setView(field).setPositiveButton("Сохранить",null).setNeutralButton(key.startsWith("theme")?"Цвет пресета":"Очистить",(d,w)->save(key,"")).setNegativeButton("Назад",null).create();style.show(dialog);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=field.getText().toString().trim();try{org.json.JSONObject document=new org.json.JSONObject(SettingsBackup.create(store,getSharedPreferences("torrent-search",MODE_PRIVATE)));document.getJSONObject("launcher").put(key,value);SettingsBackup.restore(document,store,getSharedPreferences("torrent-search",MODE_PRIVATE));dialog.dismiss();refreshLabels();}catch(Exception error){field.setError(error.getMessage());}});}
    private void colors(){String[] names={"Фон · #RRGGBB","Поверхности · #RRGGBB","Основной текст · #RRGGBB","Подписи · #RRGGBB","Акцент / фокус · #RRGGBB"};style.show(style.dialog("Цвета темы").setItems(names,(d,index)->edit(ThemePalette.COLOR_KEYS[index],names[index],7)).setNegativeButton("Назад",null).create());}
    private void chooseVpn(){status.setText("Читаю список приложений…");worker.execute(()->{List<AppEntry> apps=AppCatalog.load(this);runOnUiThread(()->{if(isDestroyed())return;java.util.ArrayList<AppEntry> available=new java.util.ArrayList<>();for(AppEntry app:apps)if(!app.id.startsWith("@"))available.add(app);String[] names=new String[available.size()+1];names[0]="Не выбрано";for(int i=0;i<available.size();i++)names[i+1]=available.get(i).label;style.show(style.dialog("Выберите VPN-клиент").setItems(names,(d,index)->{store.settings().edit().putString("vpnMode","open").apply();save("vpnApp",index==0?"":available.get(index-1).id);}).setNegativeButton("Назад",null).create());});});}
    private void redditAccess(){EditText field=new EditText(this);field.setSingleLine();field.setHint("Одобренный OAuth access token");field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);EditText user=new EditText(this);user.setSingleLine();user.setHint("Имя Reddit для User-Agent");user.setText(getSharedPreferences("wallpaper-auth",MODE_PRIVATE).getString("user",""));LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.addView(user);form.addView(field);style.show(style.dialog("Reddit · доступ API").setMessage("Нужен разрешённый Reddit OAuth-доступ. Токен хранится только на этом устройстве, не входит в копию настроек. Можно задать его удобнее через браузер. При отсутствии доступа используйте Bing.").setView(form).setPositiveButton("Сохранить",(d,w)->{String token=field.getText().toString().trim();if(token.length()>4096||token.contains("\n")||token.contains("\r")||(!token.isEmpty()&&!user.getText().toString().trim().matches("[A-Za-z0-9_-]{1,32}"))){status.setText("Некорректный токен");return;}getSharedPreferences("wallpaper-auth",MODE_PRIVATE).edit().putString("token",token).putString("user",user.getText().toString().trim()).apply();}).setNeutralButton("Удалить",(d,w)->getSharedPreferences("wallpaper-auth",MODE_PRIVATE).edit().clear().apply()).setNegativeButton("Назад",null).create());}
    @Override protected void onResume(){super.onResume();style.resume();store.settings().registerOnSharedPreferenceChangeListener(listener);WebRuntime.get(this).visibleScreen(this,true);refreshLabels();}
    @Override protected void onPause(){store.settings().unregisterOnSharedPreferenceChangeListener(listener);style.pause();WebRuntime.get(this).visibleScreen(this,false);super.onPause();}
    @Override protected void onDestroy(){style.close();worker.shutdownNow();store.close();super.onDestroy();}
}
