package app.adaptivetv.launcher;
import org.junit.Test;
import static org.junit.Assert.*;
public class SplitLayoutTest {
    @Test public void defaultThirdFoldsToQuarterAndAnimationIsBounded(){assertEquals(.34f,SplitLayout.categoryRatio(.39f,0),.001f);assertEquals(.26f,SplitLayout.categoryRatio(.39f,1),.001f);assertEquals(.30f,SplitLayout.categoryRatio(.39f,.5f),.001f);assertEquals(SplitLayout.categoryRatio(.39f,1),SplitLayout.categoryRatio(.39f,2),0);}
    @Test public void rightStartsAtPrimaryAndMovesToAlternativesWithoutWrapping(){assertEquals(0,SplitLayout.right(false,0,3));assertEquals(1,SplitLayout.right(true,0,3));assertEquals(2,SplitLayout.right(true,2,3));assertEquals(-1,SplitLayout.right(false,0,0));assertEquals(0,SplitLayout.right(false,0,1));assertEquals(-1,SplitLayout.left(0));assertEquals(1,SplitLayout.left(2));}
}
