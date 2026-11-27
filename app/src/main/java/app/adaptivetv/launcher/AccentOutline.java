package app.adaptivetv.launcher;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** Only a currently drawn, visible focused outline schedules another frame. */
final class AccentOutline extends Drawable implements Runnable {
    private final android.view.View owner;private final ThemePalette theme;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final Matrix matrix=new Matrix();private final float radius,width;private int alpha=255;private Shader shader;private final RectF frame=new RectF();
    AccentOutline(android.view.View owner,ThemePalette theme,float radius,float width){this.owner=owner;this.theme=theme;this.radius=radius;this.width=width;paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);}
    @Override public void draw(Canvas canvas){Rect b=getBounds();if(b.isEmpty()||alpha==0)return;boolean animate=theme.animated()&&owner.isShown()&&owner.hasWindowFocus()&&android.animation.ValueAnimator.areAnimatorsEnabled()&&!owner.getContext().getSharedPreferences("launcher",0).getString("motion","short").equals("off");float phase=animate?(android.os.SystemClock.uptimeMillis()%(theme.speed*1000L))/(theme.speed*1000f):0;paint.setShader(null);paint.setStrokeWidth(width+2*owner.getResources().getDisplayMetrics().density);paint.setColor(theme.ink);paint.setAlpha(alpha);canvas.drawRoundRect(frame,radius,radius,paint);paint.setStrokeWidth(width);paint.setColor(theme.border);paint.setAlpha(alpha);if(shader!=null){matrix.setRotate(phase*360,b.exactCenterX(),b.exactCenterY());shader.setLocalMatrix(matrix);paint.setShader(shader);}canvas.drawRoundRect(frame,radius,radius,paint);paint.setShader(null);if(animate)scheduleSelf(this,android.os.SystemClock.uptimeMillis()+32);else unscheduleSelf(this);}
    @Override protected void onBoundsChange(Rect b){float pad=width/2+owner.getResources().getDisplayMetrics().density;frame.set(b.left+pad,b.top+pad,b.right-pad,b.bottom-pad);shader=theme.effect.equals("solid")?null:theme.effect.equals("rainbow")?new SweepGradient(b.exactCenterX(),b.exactCenterY(),new int[]{0xffff7777,0xffffc566,0xffa9e982,0xff70d9e8,0xffa997f5,0xffef94cb,0xffff7777},null):new LinearGradient(b.left,b.top,Math.max(b.left+1,b.right),Math.max(b.top+1,b.bottom),new int[]{theme.border,theme.secondary,theme.border},null,Shader.TileMode.MIRROR);}
    @Override public void run(){if(alpha>0&&owner.isShown()&&owner.hasWindowFocus())invalidateSelf();else unscheduleSelf(this);}
    @Override public void setAlpha(int alpha){this.alpha=alpha;if(alpha==0)unscheduleSelf(this);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
