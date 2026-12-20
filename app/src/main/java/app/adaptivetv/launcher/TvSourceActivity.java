package app.adaptivetv.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.media.tv.TvView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

public final class TvSourceActivity extends Activity {
    static final String INPUT = "input";
    static final String LABEL = "label";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final String FALLBACK_HINT = "Проверьте, включено ли подключённое устройство. Чтобы выбрать другой вход, нажмите INPUT / SOURCE на пульте телевизора.";
    private final Runnable timeout = this::showFallback;
    private final List<Button> actions = new ArrayList<>();
    private TvView tv;
    private FrameLayout overlay;
    private LinearLayout card;
    private ThemePalette palette;
    private String inputId;
    private String label;
    private boolean viewing;
    private boolean hdmiInput;
    private int selectedAction = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        inputId = getIntent().getStringExtra(INPUT);
        label = getIntent().getStringExtra(LABEL);
        if (inputId == null || inputId.trim().isEmpty()) { finish(); return; }
        palette = new ThemePalette(getSharedPreferences("launcher", MODE_PRIVATE));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        tv = new TvView(this);
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        frame.addView(tv, new FrameLayout.LayoutParams(-1, -1));

        overlay = new FrameLayout(this);
        overlay.setPadding(dp(40), dp(24), dp(40), dp(24));
        overlay.setBackgroundColor(palette.bg);
        frame.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        int width = Math.min(dp(660), Math.max(dp(200), getResources().getDisplayMetrics().widthPixels - dp(80)));
        overlay.addView(scroll, new FrameLayout.LayoutParams(width, -2, Gravity.CENTER));
        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(22), dp(24), dp(24));
        card.setBackground(shape(palette.panel, palette.line, 1, 18));
        scroll.addView(card, new FrameLayout.LayoutParams(-1, -2));
        setContentView(frame);

        tv.setCallback(new TvView.TvInputCallback() {
            @Override public void onVideoAvailable(String id) {
                if (!viewing || !inputId.equals(id)) return;
                handler.removeCallbacks(timeout);
                overlay.setVisibility(View.GONE);
                updateKeepScreenOn(true);
            }
            @Override public void onVideoUnavailable(String id, int reason) {
                if (!viewing || !inputId.equals(id)) return;
                updateKeepScreenOn(false);
                if (reason != TvInputManager.VIDEO_UNAVAILABLE_REASON_TUNING) {
                    handler.removeCallbacks(timeout);
                    handler.postDelayed(timeout, 4000);
                }
            }
            @Override public void onConnectionFailed(String id) {
                if (viewing && inputId.equals(id)) showFallback();
            }
            @Override public void onDisconnected(String id) {
                if (viewing && inputId.equals(id)) showFallback();
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (inputId == null || inputId.trim().isEmpty()) return;
        try {
            TvInputManager manager = getSystemService(TvInputManager.class);
            TvInputInfo info = manager == null ? null : manager.getTvInputInfo(inputId);
            if (info == null || !info.isPassthroughInput() || info.isHidden(this)
                    || !TvSources.supportedType(info.getType())) {
                showFallback();
                return;
            }
            renderMessage("Открываем источник…", null,false);
            tv.setVisibility(View.VISIBLE);
            hdmiInput = info.getType() == TvInputInfo.TYPE_HDMI;
            viewing = true;
            handler.removeCallbacks(timeout);
            handler.postDelayed(timeout, 8000);
            tv.tune(inputId, TvContract.buildChannelUriForPassthroughInput(inputId));
        } catch (RuntimeException error) {
            showFallback();
        }
    }

    @Override protected void onStop() {
        stopViewing();
        super.onStop();
    }

    private void updateKeepScreenOn(boolean videoAvailable) {
        if (viewing && hdmiInput && videoAvailable) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void stopViewing() {
        viewing = false;
        updateKeepScreenOn(false);
        handler.removeCallbacks(timeout);
        if (tv != null) {
            tv.clearFocus();
            tv.setVisibility(View.INVISIBLE);
            try { tv.reset(); } catch (RuntimeException ignored) { /* Firmware may have removed the session. */ }
        }
    }

    private void showFallback() {
        stopViewing();
        Intent stock = null;
        try { stock = TvSources.stockTv(this, inputId); } catch (RuntimeException ignored) {}
        renderMessage(FALLBACK_HINT,stock,true);
    }

    private void renderMessage(String message,Intent stock,boolean fallback) {
        card.removeAllViews();
        actions.clear();
        overlay.setVisibility(View.VISIBLE);
        TextView heading = new TextView(this);
        String source = label == null || label.trim().isEmpty() ? "Источник ТВ" : label;
        heading.setText(fallback?"Нет сигнала":source);
        heading.setTextSize(26);
        heading.setTypeface(heading.getTypeface(), Typeface.BOLD);
        FontChoice.apply(heading);
        heading.setTextColor(palette.ink);
        card.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        if (fallback) {
            TextView sourceName=new TextView(this);
            FontChoice.apply(sourceName);
            sourceName.setText(source);
            sourceName.setTextSize(19);
            sourceName.setTextColor(palette.ink);
            sourceName.setPadding(0,dp(6),0,0);
            card.addView(sourceName,new LinearLayout.LayoutParams(-1,-2));
        }
        TextView description = new TextView(this);
        FontChoice.apply(description);
        description.setText(message);
        description.setTextColor(palette.muted);
        description.setTextSize(18);
        description.setPadding(0, dp(8), 0, dp(12));
        card.addView(description, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout buttons=new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams buttonRow=new LinearLayout.LayoutParams(-1,-2);
        buttonRow.topMargin=dp(8);
        card.addView(buttons,buttonRow);
        makeAction(buttons,"Назад к источникам",this::finish,false);
        if (stock != null) {
            makeAction(buttons,"Попробовать через приложение ТВ", () -> {
                try { startActivity(stock); finish(); }
                catch (RuntimeException ex) { renderMessage("Не удалось открыть приложение ТВ.\n"+FALLBACK_HINT,null,true); }
            },true);
        }
        focusAction(0);
        overlay.post(() -> { if (!isFinishing() && overlay.isShown()) focusAction(selectedAction); });
    }

    private Button makeAction(LinearLayout row,String label,Runnable run,boolean second) {
        Button button = new Button(this);
        button.setId(View.generateViewId());
        FontChoice.apply(button);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(17);
        button.setMaxLines(2);
        button.setTextColor(palette.ink);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setPadding(dp(16), dp(6), dp(16), dp(6));
        button.setMinHeight(dp(52));
        button.setMinimumHeight(dp(52));
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setBackgroundTintList(null);
        button.setDefaultFocusHighlightEnabled(false);
        int focusColor = ThemePalette.contrast(palette.accent, palette.selection) >= 3 ? palette.accent
                : (ThemePalette.contrast(Color.WHITE, palette.selection) >= 3 ? Color.WHITE : Color.BLACK);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, shape(palette.selection, focusColor, 3, 12));
        states.addState(new int[]{android.R.attr.state_selected}, shape(palette.selection, focusColor, 3, 12));
        states.addState(new int[]{android.R.attr.state_pressed}, shape(palette.selection, focusColor, 3, 12));
        states.addState(new int[]{}, shape(palette.panel, palette.line, 1, 12));
        button.setBackground(states);
        button.setOnClickListener(view -> run.run());
        int index = actions.size();
        button.setOnFocusChangeListener((view, focused) -> {
            if (focused && index < actions.size() && actions.get(index) == view) paintSelection(index);
        });
        actions.add(button);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(0,-2,1);
        if(second)position.leftMargin=dp(10);
        row.addView(button,position);
        return button;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int border, int thickness, int radius) {
        GradientDrawable value = new GradientDrawable();
        value.setColor(color);
        value.setCornerRadius(dp(radius));
        value.setStroke(dp(thickness), border);
        return value;
    }

    private void paintSelection(int index) {
        selectedAction = index;
        for (int i = 0; i < actions.size(); i++) actions.get(i).setSelected(i == index);
    }

    private void focusAction(int index) {
        if (actions.isEmpty()) return;
        int bounded = Math.max(0, Math.min(index, actions.size() - 1));
        paintSelection(bounded);
        actions.get(bounded).requestFocusFromTouch();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && overlay != null && overlay.isShown()) focusAction(selectedAction);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (overlay == null || !overlay.isShown() || actions.isEmpty()) return super.dispatchKeyEvent(event);
        int key = event.getKeyCode();
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (event.getAction() == KeyEvent.ACTION_DOWN) focusAction(selectedAction + (key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1));
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) actions.get(selectedAction).performClick();
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) finish();
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }
}
