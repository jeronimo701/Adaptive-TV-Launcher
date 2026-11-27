package app.adaptivetv.launcher;

import org.junit.Test;
import static org.junit.Assert.*;

public class SwipeDirectionTest {
    @Test public void deliberateHorizontalSwipesMapToNavigation() {
        assertEquals(SwipeDirection.NEXT, SwipeDirection.detect(-80, 5, 48));
        assertEquals(SwipeDirection.BACK, SwipeDirection.detect(80, -5, 48));
    }
    @Test public void tapsAndVerticalScrollingAreNotCommands() {
        assertEquals(SwipeDirection.NONE, SwipeDirection.detect(12, 2, 48));
        assertEquals(SwipeDirection.NONE, SwipeDirection.detect(60, 80, 48));
        assertEquals(SwipeDirection.NONE, SwipeDirection.detect(-50, -40, 48));
    }
    @Test public void thresholdIsIndependentOfSwipeSpeed() {
        assertEquals(SwipeDirection.NEXT, SwipeDirection.detect(-48, 0, 48));
        assertEquals(SwipeDirection.NONE, SwipeDirection.detect(-47, 0, 48));
    }
}
