package app.adaptivetv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class TorrentSearchActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private EditText query;
    private TextView status;private Button sortButton;
    private ListView results;
    private List<TorrentClient.Hit> hits = new ArrayList<>();
    private TorrentClient client;
    private Future<?> job;
    private int generation;
    private ScreenStyle style;
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private static final int GAP=10;
    private Button button(String name,Runnable action){
        Button button=new Button(this);button.setText(name);button.setTextSize(14);
        button.setIncludeFontPadding(false);
        button.setMaxLines(2);
        button.setOnClickListener(v->action.run());style.centerAction(button);return button;
    }
    private LinearLayout row(){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setBaselineAligned(false);return row;}
    private void addRow(LinearLayout root,LinearLayout row,boolean gap){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        if(gap)p.topMargin=dp(GAP);root.addView(row,p);
    }
    private void addAction(LinearLayout row,Button action,boolean gap,boolean equal){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(equal?0:-2,-2,equal?1:0);
        if(gap)p.setMarginStart(dp(GAP));
        if(equal){action.setMinWidth(0);action.setMinimumWidth(0);}
        row.addView(action,p);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);style=new ScreenStyle(this); prefs = getSharedPreferences("torrent-search", MODE_PRIVATE);
        android.content.res.Configuration config=getResources().getConfiguration();
        float textScale=config.fontScale*new UiTuning(getSharedPreferences("launcher",MODE_PRIVATE)).textScale();
        boolean narrow=config.screenWidthDp<Math.max(500,600*textScale);
        boolean separateInput=config.screenWidthDp<Math.max(365,405*textScale);
        int sides=dp(narrow?16:32);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(sides,dp(18),sides,dp(18));root.setBackgroundColor(0xff101416);

        LinearLayout top=row();
        TextView title=new TextView(this);title.setText("Поиск торрентов");title.setTextSize(24);title.setTextColor(0xffedf2f3);
        if(narrow)root.addView(title,new LinearLayout.LayoutParams(-1,-2));else top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        sortButton=button("Сортировка",this::chooseSort);
        addAction(top,sortButton,!narrow,narrow);
        addAction(top,button("Источник",this::sourceSettings),true,narrow);
        addAction(top,button("Закрыть",this::finish),true,narrow);
        addRow(root,top,narrow);

        LinearLayout input=row();
        query=new EditText(this);query.setSingleLine();query.setTextColor(0xffedf2f3);
        query.setHintTextColor(0xff97a4ac);query.setTextSize(18);query.setHint("Например, kp123456, tt1234567 или ссылка");
        query.setText(state==null?prefs.getString("query",""):state.getString("query",""));
        if(separateInput){
            LinearLayout.LayoutParams queryParams=new LinearLayout.LayoutParams(-1,-2);queryParams.topMargin=dp(GAP);
            root.addView(query,queryParams);
        }else input.addView(query,new LinearLayout.LayoutParams(0,-2,1));
        addAction(input,button("Найти",this::search),!separateInput,separateInput);
        addAction(input,button("Отмена",this::cancelSearch),true,separateInput);
        addRow(root,input,true);
        status = new TextView(this); status.setTextColor(0xff97a4ac); status.setTextSize(13); status.setPadding(0, dp(8), 0, dp(8)); status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE); root.addView(status);
        results = new ListView(this); root.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
        results.setOnItemLongClickListener((parent,view,position,id)->{if(position<hits.size())showInfo(hits.get(position));return true;});
        results.setOnItemClickListener((parent, view, position, id) -> showActions(hits.get(position)));
        style.muted(status);setContentView(root);style.attach(root); status.setText("Источник: " + prefs.getString("base", "https://jac.red") + " · поиск по нажатию «Найти»");
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v, action, event) -> {
            if (event == null || event.getAction() == android.view.KeyEvent.ACTION_DOWN) search();
            return true;
        });
    }
    @Override protected void onSaveInstanceState(Bundle state) { state.putString("query", query.getText().toString()); super.onSaveInstanceState(state); }
    @Override public void onDestroy() {style.close(); cancelSearch(); worker.shutdownNow(); handler.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override protected void onResume() { super.onResume();style.resume(); WebRuntime.get(this).visibleScreen(this,true); }
    @Override protected void onPause() {style.pause(); WebRuntime.get(this).visibleScreen(this,false); super.onPause(); }
    private void cancelSearch() { generation++; if (client != null) client.cancel(); if (job != null) job.cancel(true); if (status != null) status.setText("Поиск отменён"); }
    private void search() {
        final String normalized;
        try { normalized = TorrentQuery.normalize(query.getText().toString()); }
        catch (IllegalArgumentException error) { query.setError(error.getMessage()); return; }
        cancelSearch(); final int request = generation; client = new TorrentClient(); final TorrentClient requestClient = client;
        final String base = prefs.getString("base", "https://jac.red"), key = prefs.getString("key", ""); final boolean jackett = prefs.getBoolean("jackett", false);
        prefs.edit().putString("query", query.getText().toString()).apply(); status.setText("Поиск: " + normalized + "…");
        hits.clear(); results.setAdapter(null);
        job = worker.submit(() -> {
            try {
                java.util.function.BooleanSupplier current = () -> base.equals(prefs.getString("base", "https://jac.red"))
                        && key.equals(prefs.getString("key", ""))
                        && jackett == prefs.getBoolean("jackett", false);
                TorrentClient.SearchResult found = requestClient.searchWithFallback(base, key, normalized, jackett, current);
                handler.post(() -> { if (isDestroyed() || request != generation || !current.getAsBoolean()) return;
                    if (found.switchedToJackett) prefs.edit().putBoolean("jackett", true).apply();
                    hits = found.hits;
                    renderResults("");
                    if (found.switchedToJackett) status.append(" · Jackett API");
                    if (!hits.isEmpty()) results.requestFocus();
                });
            } catch (Exception error) {
                handler.post(() -> { if (!isDestroyed() && request == generation
                        && base.equals(prefs.getString("base", "https://jac.red"))
                        && key.equals(prefs.getString("key", ""))
                        && jackett == prefs.getBoolean("jackett", false)) status.setText("Поиск не выполнен: " + (error.getMessage() == null ? "проверьте подключение и источник" : error.getMessage())); });
            }
        });
    }
    private String detail(TorrentClient.Hit hit){TorrentInfo info=hit.info;return (hit.size>=0?String.format(Locale.getDefault(),"%.2f ГБ",hit.size/1073741824.0):"Размер неизвестен")+" · ↑ "+(hit.seeds<0?"?":hit.seeds)+" · ↓ "+(info.peers<0?"?":info.peers)+" · "+info.quality()+(info.type.isEmpty()?"":" · "+info.type)+(info.codec.isEmpty()?"":" · "+info.codec)+(hit.tracker.isEmpty()?"":" · "+hit.tracker)+"\nДобавлено: "+TorrentInfo.dateLabel(info.published)+" · обновлено: "+TorrentInfo.dateLabel(info.updated);}
    private void renderResults(String selected){String mode=prefs.getString("sort","seeds");TorrentInfo.sort(hits,mode);List<String> labels=new ArrayList<>();for(TorrentClient.Hit hit:hits)labels.add(hit.title+"\n"+detail(hit));results.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){@Override public android.view.View getView(int position,android.view.View recycled,android.view.ViewGroup parent){TextView view=(TextView)super.getView(position,recycled,parent);style.result(view);view.setMaxLines(7);return view;}});int modeIndex=Math.max(0,VisualStyle.index(TorrentInfo.SORTS,mode));sortButton.setText("Сортировка · "+TorrentInfo.SORT_LABELS[modeIndex]);status.setText(hits.isEmpty()?"Ничего не найдено":"Найдено: "+hits.size()+" · "+TorrentInfo.SORT_LABELS[modeIndex]+" · удержание — сведения");for(int i=0;i<hits.size();i++)if(hits.get(i).link.equals(selected)){results.setSelection(i);break;}}
    private void chooseSort(){style.show(style.dialog("Сортировка результатов").setSingleChoiceItems(TorrentInfo.SORT_LABELS,Math.max(0,VisualStyle.index(TorrentInfo.SORTS,prefs.getString("sort","seeds"))),(d,index)->{int selected=results.getSelectedItemPosition();String link=selected>=0&&selected<hits.size()?hits.get(selected).link:"";prefs.edit().putString("sort",TorrentInfo.SORTS[index]).apply();renderResults(link);d.dismiss();}).setNegativeButton("Назад",null).create());}
    private void showInfo(TorrentClient.Hit hit){TorrentInfo info=hit.info;String message=detail(hit)+"\n\nБитрейт видео: "+info.bitrate()+"\n\nРазмер относится ко всей раздаче: это может быть несколько серий или сезонов. Качество и кодек с пометкой «название» определены по названию, остальные поля получены от источника.";style.show(style.dialog(hit.title).setMessage(message).setPositiveButton("Открыть",(d,w)->showActions(hit)).setNeutralButton("Выбрать приложение",(d,w)->TorrentOpener.choose(this,style,hit.link,null)).setNegativeButton("Закрыть",null).create());}
    private void showActions(TorrentClient.Hit hit){TorrentOpener.open(this,style,hit.link);}
    private void sourceSettings() {
        EditText base = new EditText(this); base.setSingleLine(); base.setHint("Адрес JacRed / Jackett"); base.setText(prefs.getString("base", "https://jac.red"));
        EditText key = new EditText(this); key.setSingleLine(); key.setHint("API-ключ, если нужен"); key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); key.setText(prefs.getString("key", ""));
        LinearLayout form = style.fields(base,key);
        CheckBox jackett = new CheckBox(this); jackett.setText("Jackett API (иначе JacRed Native)"); jackett.setChecked(prefs.getBoolean("jackett", false)); form.addView(jackett);
        AlertDialog dialog = style.dialog("Источник поиска").setView(form).setPositiveButton("Сохранить", null).setNegativeButton("Отмена", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try { String url = TorrentQuery.checkedBase(base.getText().toString()); cancelSearch(); prefs.edit().putString("base", url).putString("key", key.getText().toString()).putBoolean("jackett", jackett.isChecked()).apply(); status.setText("Источник: " + url); dialog.dismiss(); }
            catch (IllegalArgumentException error) { base.setError(error.getMessage()); }
        })); style.show(dialog);
    }
}
