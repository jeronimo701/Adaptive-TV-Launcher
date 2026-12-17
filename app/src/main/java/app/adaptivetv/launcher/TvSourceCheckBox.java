package app.adaptivetv.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.widget.CheckBox;

/** Compact themed switch for an input row: keyboard focus is separate from its checked state. */
final class TvSourceCheckBox extends CheckBox {
    private final ThemePalette theme;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Path tick = new Path();

    TvSourceCheckBox(Context context, ThemePalette theme) {
        super(context);
        this.theme = theme;
        setButtonDrawable((Drawable)null);
        setBackground(null);
        setForeground(null);
        setDefaultFocusHighlightEnabled(false);
        setFocusable(true);
        setClickable(true);
        setMinimumHeight(dp(48));
        setMinHeight(dp(48));
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float x=getWidth()/2f, y=getHeight()/2f;
        int focusColor=ThemePalette.contrast(theme.accent,theme.panel)>=3 ? theme.accent : theme.ink;
        if (isFocused() || isPressed()) {
            bounds.set(x-dp(20),y-dp(19),x+dp(20),y+dp(19));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((focusColor & 0xffffff) | 0x22000000);
            canvas.drawRoundRect(bounds,dp(9),dp(9),paint);
            if (isFocused()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.8f));
                paint.setColor(focusColor);
                canvas.drawRoundRect(bounds,dp(9),dp(9),paint);
            }
        }
        bounds.set(x-dp(10),y-dp(10),x+dp(10),y+dp(10));
        paint.setStyle(isChecked()?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setColor(isChecked()?focusColor:theme.muted);
        paint.setStrokeWidth(dp(1.6f));
        canvas.drawRoundRect(bounds,dp(3),dp(3),paint);
        if(isChecked()) {
            tick.reset();
            tick.moveTo(x-dp(5),y);
            tick.lineTo(x-dp(1),y+dp(4));
            tick.lineTo(x+dp(5),y-dp(4));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(dp(2));
            paint.setColor(ThemePalette.contrast(Color.BLACK,focusColor)>=4.5 ? Color.BLACK : Color.WHITE);
            canvas.drawPath(tick,paint);
        }
    }
}