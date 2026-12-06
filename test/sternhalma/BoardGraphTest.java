package sternhalma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public final class BoardGraphTest {

    @Test
    public void hasExpectedHoleCount() {
        BoardGraph board = new BoardGraph();
        assertEquals(121, board.holeCount());
    }

    @Test
    public void hasSixTipsOfTenHolesWithNoOverlap() {
        BoardGraph board = new BoardGraph();
        assertEquals(BoardGraph.TIP_COUNT, 6);

        List<Integer> tipHoles = new ArrayList<Integer>();
        for (int t = 0; t < BoardGraph.TIP_COUNT; t++) {
            assertEquals("tip size " + t, 10, board.tip(t).length);
            for (int h : board.tip(t)) {
                assertFalse("tip overlap at " + t, tipHoles.contains(h));
                tipHoles.add(h);
            }
        }
        assertEquals("tip total", 60, tipHoles.size());
    }

    @Test
    public void isConnected() {
        BoardGraph board = new BoardGraph();
        boolean[] seen = new boolean[board.holeCount()];
        List<Integer> queue = new ArrayList<Integer>();
        seen[0] = true;
        queue.add(0);
        for (int qi = 0; qi < queue.size(); qi++) {
            for (int n : board.neighbors(queue.get(qi))) {
                if (!seen[n]) {
                    seen[n] = true;
                    queue.add(n);
                }
            }
        }
        for (boolean s : seen) {
            assertTrue("board not connected", s);
        }
    }
}
