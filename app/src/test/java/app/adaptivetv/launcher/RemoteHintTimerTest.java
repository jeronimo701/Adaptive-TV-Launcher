package app.adaptivetv.launcher;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteHintTimerTest {
    private static final class FakeQueue implements RemoteHintTimer.Queue {
        long now,deadline;
        Runnable task;
        @Override public void after(Runnable action,long delay){task=action;deadline=now+delay;}
        @Override public void cancel(Runnable action){if(task==action)task=null;}
        void advance(long time){
            now=time;
            if(task!=null&&now>=deadline){Runnable due=task;task=null;due.run();}
        }
    }
    @Test public void remoteInputResetsTheFiveSecondDeadlineWithoutReplayingTheReveal(){
        FakeQueue queue=new FakeQueue();
        List<String> drawn=new ArrayList<>();
        RemoteHintTimer hint=new RemoteHintTimer(queue,(visible,animate)->drawn.add(visible+":"+animate));
        hint.input();
        hint.resume();
        assertTrue(drawn.isEmpty());
        hint.input();
        assertEquals(5000,queue.deadline);
        queue.advance(4000);
        hint.input();
        assertEquals(9000,queue.deadline);
        queue.advance(8999);
        assertTrue(hint.isShown());
        assertEquals(List.of("true:true"),drawn);
        queue.advance(9000);
        assertFalse(hint.isShown());
        assertEquals(List.of("true:true","false:true"),drawn);
        assertEquals(.5f,RemoteHintTimer.SHOWN_ALPHA,0f);
        assertEquals(250,RemoteHintTimer.FADE_MS);
    }
    @Test public void touchAndLifecycleCancelPendingHidesAndResumeDoesNotFlash(){
        FakeQueue queue=new FakeQueue();
        List<String> drawn=new ArrayList<>();
        RemoteHintTimer hint=new RemoteHintTimer(queue,(visible,animate)->drawn.add(visible+":"+animate));
        hint.resume();hint.input();hint.touch();
        assertFalse(hint.isShown());assertNull(queue.task);
        hint.input();hint.pause();
        assertFalse(hint.isShown());assertNull(queue.task);
        queue.advance(30000);hint.resume();
        assertEquals(List.of("true:true","false:true","true:true","false:false"),drawn);
        hint.input();assertTrue(hint.isShown());assertEquals(35000,queue.deadline);
        hint.pause();assertNull(queue.task);
    }
}