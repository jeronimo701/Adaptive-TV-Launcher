package app.adaptivetv.launcher;

import android.app.AlertDialog;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

/** Focus stays inside the current window. Virtual keys also work after touch input. */
final class WindowFocus {
    private WindowFocus(){}
    static boolean inside(View root,View view){if(root==null||view==null)return false;for(View node=view;node!=null;){if(node==root)return true;android.view.ViewParent parent=node.getParent();node=parent instanceof View?(View)parent:null;}return false;}
    private static boolean target(View view){return view!=null&&view.isShown()&&view.isEnabled()&&view.isFocusable()&&(view.isClickable()||view instanceof ListView||view instanceof android.widget.EditText||view instanceof android.widget.SeekBar);}
    static View first(View root){if(root==null)return null;if(target(root))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=first(((ViewGroup)root).getChildAt(i));if(found!=null)return found;}return null;}
    static boolean restore(View root,View preferred){
        View chosen=inside(root,preferred)&&target(preferred)?preferred:root==null?null:root.findFocus();
        if(!target(chosen))chosen=first(root);if(chosen==null)return false;
        boolean focused=chosen.requestFocusFromTouch();
        if(chosen instanceof ListView){ListView list=(ListView)chosen;if(list.getSelectedItemPosition()<0&&list.getCount()>0)list.setSelection(0);}
        return focused;
    }
    static boolean navigation(int code){return direction(code)!=0||code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER||code==KeyEvent.KEYCODE_NUMPAD_ENTER;}
    private static int direction(int code){switch(code){case KeyEvent.KEYCODE_DPAD_UP:return View.FOCUS_UP;case KeyEvent.KEYCODE_DPAD_DOWN:return View.FOCUS_DOWN;case KeyEvent.KEYCODE_DPAD_LEFT:return View.FOCUS_LEFT;case KeyEvent.KEYCODE_DPAD_RIGHT:return View.FOCUS_RIGHT;default:return 0;}}
    static void dispatch(AlertDialog dialog,int code){
        if(dialog instanceof FloatingPanel&&((FloatingPanel)dialog).closing())return;
        View root=dialog.getWindow().getDecorView();if(navigation(code))restore(root,null);
        boolean down=dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        // Dialog.dispatchKeyEvent bypasses ViewRootImpl's unhandled D-Pad navigation.
        if(!down&&direction(code)!=0){View current=root.findFocus(),next=current==null?null:current.focusSearch(direction(code));if(inside(root,next)&&target(next))next.requestFocusFromTouch();}
        boolean up=dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
        if(!down&&!up&&(code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER)){View current=root.findFocus();if(target(current))current.performClick();}
    }
    static void tvTargets(View root,boolean enabled){if(root==null)return;if(!(root instanceof android.widget.EditText)&&(root.isClickable()||root instanceof ListView||root instanceof android.widget.SeekBar))root.setFocusableInTouchMode(enabled);if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++)tvTargets(((ViewGroup)root).getChildAt(i),enabled);}
}
