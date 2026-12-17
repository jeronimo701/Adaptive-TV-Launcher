package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/** A real modal window: input cannot leak through to a lower menu. */
final class FloatingPanel extends AlertDialog {
    private final View panel;
    private final boolean right;
    private final int duration;
    private final int topOffset, rightOffset;
    private boolean closing;
    private android.animation.ValueAnimator animator;private float progress=1;private float shadow;
    private float downX,downY;private boolean swiping,multiple;
    java.util.function.Consumer<Boolean> input;
    java.util.function.IntConsumer keyInput;
    FloatingPanel(Context context,View panel,boolean right,int duration){this(context,panel,right,duration,-1,-1);}
    FloatingPanel(Context context,View panel,boolean right,int duration,int topOffset,int rightOffset){super(context);this.panel=panel;this.right=right;this.duration=duration;this.topOffset=topOffset;this.rightOffset=rightOffset;setView(panel,0,0,0,0);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);Window window=getWindow();if(window==null)return;
        android.graphics.drawable.Drawable background=panel.getBackground();
        shadow=panel.getElevation();window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.getDecorView().setElevation(shadow);window.setWindowAnimations(0);
        float density=getContext().getResources().getDisplayMetrics().density;
        int screenWidth=getContext().getResources().getDisplayMetrics().widthPixels,screenHeight=getContext().getResources().getDisplayMetrics().heightPixels;
        int width=Math.min(screenWidth-(int)(32*density),Math.max((int)(300*density),(int)(screenWidth*.34f)));
        int maxHeight=topOffset<0?(int)(screenHeight*.84f):Math.max((int)(96*density),screenHeight-topOffset-(int)(24*density));
        panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(maxHeight,View.MeasureSpec.AT_MOST));
        window.setLayout(width,Math.min(maxHeight,panel.getMeasuredHeight()));
        window.setGravity((right?Gravity.RIGHT:Gravity.LEFT)|(topOffset<0?Gravity.CENTER_VERTICAL:Gravity.TOP));
        WindowManager.LayoutParams attrs=window.getAttributes();attrs.x=rightOffset<0?(int)(20*density):Math.max((int)(12*density),rightOffset);
        if(topOffset>=0)attrs.y=topOffset;
        attrs.dimAmount=.22f;window.setAttributes(attrs);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    }
    private View animatedView(){return getWindow()==null?panel:getWindow().getDecorView();}
    private void phase(float value){progress=value;View view=animatedView();view.setAlpha(value);float density=getContext().getResources().getDisplayMetrics().density;if(topOffset<0)view.setTranslationX((right?1:-1)*64*density*(1-value));else view.setTranslationY(-18*density*(1-value));view.setElevation(shadow*value);if(getWindow()!=null){WindowManager.LayoutParams attributes=getWindow().getAttributes();attributes.dimAmount=.22f*value;getWindow().setAttributes(attributes);}}
    private void transition(float to,Runnable finished){if(animator!=null)animator.cancel();if(duration==0||!android.animation.ValueAnimator.areAnimatorsEnabled()){phase(to);if(finished!=null)finished.run();return;}animator=android.animation.ValueAnimator.ofFloat(progress,to);animator.setDuration(Math.max(1,Math.round(duration*Math.abs(progress-to))));animator.setInterpolator(new android.view.animation.DecelerateInterpolator());animator.addUpdateListener(value->phase((float)value.getAnimatedValue()));animator.addListener(new android.animation.AnimatorListenerAdapter(){private boolean cancelled;@Override public void onAnimationCancel(android.animation.Animator a){cancelled=true;}@Override public void onAnimationEnd(android.animation.Animator a){if(!cancelled&&finished!=null)finished.run();}});animator.start();}
    @Override public void show(){super.show();closing=false;WindowFocus.tvTargets(animatedView(),getContext().getSharedPreferences("launcher",Context.MODE_PRIVATE).getString("inputMode","auto").equals("tv"));animatedView().animate().cancel();phase(duration>0?0:1);transition(1,null);}
    @Override public void dismiss(){
        if(closing)return;
        if(isShowing()){closing=true;transition(0,this::dismissNow);}else dismissNow();
    }
    void dismissNow(){closing=true;if(animator!=null){android.animation.ValueAnimator current=animator;animator=null;current.cancel();}animatedView().animate().cancel();super.dismiss();}
    boolean closing(){return closing;}
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){if(closing)return true;if(event.getAction()==android.view.KeyEvent.ACTION_DOWN&&keyInput!=null)keyInput.accept(event.getKeyCode());if(topOffset>=0 && event.getKeyCode()==android.view.KeyEvent.KEYCODE_BACK){if(event.getAction()==android.view.KeyEvent.ACTION_UP&&!event.isCanceled())dismiss();return true;}if(event.getAction()==android.view.KeyEvent.ACTION_DOWN){if(input!=null)input.accept(false);if(WindowFocus.navigation(event.getKeyCode())&&getWindow()!=null)WindowFocus.restore(getWindow().getDecorView(),null);}return super.dispatchKeyEvent(event);}
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event){
        if(event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN&&input!=null)input.accept(true);
        if(closing)return true;if(!getContext().getSharedPreferences("launcher",Context.MODE_PRIVATE).getBoolean("touchGestures",true))return super.dispatchTouchEvent(event);
        int action=event.getActionMasked();if(action==android.view.MotionEvent.ACTION_DOWN){downX=event.getX();downY=event.getY();swiping=false;multiple=false;}
        if(event.getPointerCount()>1){multiple=true;if(!swiping){android.view.MotionEvent cancel=android.view.MotionEvent.obtain(event);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();swiping=true;}}
        float dx=event.getX()-downX,dy=event.getY()-downY;
        if(action==android.view.MotionEvent.ACTION_MOVE&&!swiping&&Math.abs(dx)>48*getContext().getResources().getDisplayMetrics().density&&Math.abs(dx)>Math.abs(dy)*1.5f){android.view.MotionEvent cancel=android.view.MotionEvent.obtain(event);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();swiping=true;}
        if(swiping){if(action==android.view.MotionEvent.ACTION_UP&&!multiple&&((right&&dx>0)||(!right&&dx<0)))dismiss();return true;}return super.dispatchTouchEvent(event);
    }
}
