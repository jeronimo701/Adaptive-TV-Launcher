package app.adaptivetv.launcher;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class CategoryOrderTest {
    @Test public void movesOnlyTheRequestedAdjacentCategoryWithoutChangingItsIdentity() {
        List<Category> list=new ArrayList<>(Category.defaults());
        assertTrue(Category.moveAdjacent(list,"tv",1));
        assertEquals(List.of(Category.CINEMA,Category.PLAYERS,Category.TV,Category.YOUTUBE),list);
        assertTrue(Category.moveAdjacent(list,"tv",1));
        assertSame(Category.TV,list.get(3));
        assertFalse(Category.moveAdjacent(list,"tv",1));
        assertFalse(Category.moveAdjacent(list,"cinema",-1));
        assertFalse(Category.moveAdjacent(list,"missing",1));
        assertFalse(Category.moveAdjacent(list,"tv",-2));
        assertTrue(Category.moveAdjacent(list,"tv",-1));
        assertSame(Category.TV,list.get(2));
    }
}