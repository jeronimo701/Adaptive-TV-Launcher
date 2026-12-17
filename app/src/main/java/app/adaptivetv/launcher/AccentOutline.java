package app.adaptivetv.launcher;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Only a currently drawn, visible focused outline schedules another frame. */
final class AccentOutline extends Drawable implements Runnable {
    private final android.view.View owner;private final ThemePalette theme;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final Matrix matrix=new Matrix();private final float radius,width;private float strokeRadius;private int alpha=255;private Shader shader;private final RectF frame=new RectF();
    AccentOutline(android.view.View owner,ThemePalette theme,float radius,float width){this.owner=owner;this.theme=theme;this.radius=radius;this.width=width;paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);}
    static void attach(android.view.View view,ThemePalette theme,float radius,float width){
        view.setDefaultFocusHighlightEnabled(false);
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused,android.R.attr.state_window_focused,android.R.attr.state_enabled},
                new AccentOutline(view,theme,radius,width));
        states.addState(new int[]{},new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        view.setForeground(states);
    }
    private boolean activeListFocus(){return !(owner instanceof android.widget.ListView)||(owner.hasFocus()&&owner.hasWindowFocus());}
    @Override public void draw(Canvas canvas){Rect b=getBounds();if(b.isEmpty()||alpha==0||!activeListFocus()){unscheduleSelf(this);return;}boolean animate=theme.animated()&&owner.isShown()&&owner.hasWindowFocus()&&android.animation.ValueAnimator.areAnimatorsEnabled()&&!owner.getContext().getSharedPreferences("launcher",0).getString("motion","short").equals("off");float phase=animate?(android.os.SystemClock.uptimeMillis()%(theme.speed*1000L))/(theme.speed*1000f):0;paint.setShader(null);paint.setStrokeWidth(width);paint.setColor(theme.border);paint.setAlpha(alpha);if(shader!=null){matrix.setRotate(phase*360,b.exactCenterX(),b.exactCenterY());shader.setLocalMatrix(matrix);paint.setShader(shader);}canvas.drawRoundRect(frame,strokeRadius,strokeRadius,paint);paint.setShader(null);if(animate)scheduleSelf(this,android.os.SystemClock.uptimeMillis()+32);else unscheduleSelf(this);}
    @Override protected void onBoundsChange(Rect b){float pad=width/2;strokeRadius=Math.max(0,Math.min(radius,Math.min(b.width(),b.height())/2f)-pad);frame.set(b.left+pad,b.top+pad,b.right-pad,b.bottom-pad);shader=theme.effect.equals("solid")?null:theme.effect.equals("rainbow")?new SweepGradient(b.exactCenterX(),b.exactCenterY(),new int[]{0xffff7777,0xffffc566,0xffa9e982,0xff70d9e8,0xffa997f5,0xffef94cb,0xffff7777},null):new LinearGradient(b.left,b.top,Math.max(b.left+1,b.right),Math.max(b.top+1,b.bottom),new int[]{theme.border,theme.secondary,theme.border},null,Shader.TileMode.MIRROR);}
    @Override public void run(){if(alpha>0&&owner.isShown()&&owner.hasWindowFocus()&&activeListFocus())invalidateSelf();else unscheduleSelf(this);}
    @Override public void setAlpha(int alpha){this.alpha=alpha;if(alpha==0)unscheduleSelf(this);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
