package app.adaptivetv.launcher;

/** Policy for the non-interactive bottom help; layout and drawing belong to the launcher. */
final class RemoteHintTimer {
    static final long IDLE_MS=5000;
    static final long FADE_MS=250;
    static final float SHOWN_ALPHA=.5f;

    interface Queue {
        void after(Runnable task,long delay);
        void cancel(Runnable task);
    }
    interface Visibility { void change(boolean visible,boolean animated); }

    private final Queue queue;
    private final Visibility visibility;
    private final Runnable timeout=()->hide(true);
    private boolean active;
    private boolean shown;

    RemoteHintTimer(Queue queue,Visibility visibility){
        this.queue=queue;
        this.visibility=visibility;
    }
    void resume(){active=true;}
    void pause(){
        active=false;
        queue.cancel(timeout);
        shown=false;
        visibility.change(false,false);
    }
    boolean isShown(){return shown;}
    void input(){
        if(!active)return;
        if(!shown){shown=true;visibility.change(true,true);}
        queue.cancel(timeout);
        queue.after(timeout,IDLE_MS);
    }
    void touch(){hide(true);}
    private void hide(boolean animated){
        queue.cancel(timeout);
        if(!shown)return;
        shown=false;
        visibility.change(false,animated);
    }
}