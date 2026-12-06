package sternhalma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

public final class GameStateTest {

    @Test
    public void initialDeal() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int blue = 0, red = 0, empty = 0;
        for (int h = 0; h < board.holeCount(); h++) {
            int o = g.ownerAt(h);
            if (o == GameState.Player.BLUE.id) blue++;
            else if (o == GameState.Player.RED.id) red++;
            else empty++;
        }
        assertEquals("initial piece counts", 10, blue);
        assertEquals("initial piece counts", 10, red);
        assertEquals("initial piece counts", 101, empty);

        // Home is the opposite triangle: blue's home is still red-occupied.
        for (int h : g.homeOf(GameState.Player.BLUE)) {
            assertEquals("blue home start", GameState.Player.RED.id, g.ownerAt(h));
        }
        for (int h : g.homeOf(GameState.Player.RED)) {
            assertEquals("red home start", GameState.Player.BLUE.id, g.ownerAt(h));
        }
    }

    @Test
    public void packedApexHasNoMoves() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int apex = -1;
        for (int h : board.tip(0)) {
            if (board.neighbors(h).length == 2) {
                apex = h;
                break;
            }
        }
        assertTrue("apex hole not found", apex != -1);
        assertTrue("packed apex must have no legal move", g.movesFrom(apex).isEmpty());
    }

    @Test
    public void hopChain() {
        BoardGraph board = new BoardGraph();
        int[] owners = new int[board.holeCount()];
        Arrays.fill(owners, -1);
        // Chain along one line: a hops over b to c, then over e to f.
        // Landing holes c and f must be empty; b and e are the pieces hopped.
        int a = board.holeAt(0, 0, 0);
        int b = board.holeAt(1, -1, 0);
        int c = board.holeAt(2, -2, 0);
        int e = board.holeAt(3, -3, 0);
        int f = board.holeAt(4, -4, 0);
        assertTrue("chain holes on board",
            a != -1 && b != -1 && c != -1 && e != -1 && f != -1);
        owners[a] = GameState.Player.BLUE.id;
        owners[b] = GameState.Player.BLUE.id;
        owners[e] = GameState.Player.BLUE.id;
        GameState g = new GameState(board, owners, 0, 3);

        boolean oneHop = false, twoHops = false;
        for (GameState.Move m : g.movesFrom(a)) {
            if (m.to == c) {
                oneHop = m.path.length == 2 && m.path[0] == a && m.path[1] == c;
            }
            if (m.to == f) {
                twoHops = m.path.length == 3 && m.path[1] == c && m.path[2] == f;
            }
        }
        assertTrue("single hop offered", oneHop);
        assertTrue("double hop offered", twoHops);

        assertTrue("chain move applies", g.play(a, f));
        assertEquals("chain move result", -1, g.ownerAt(a));
        assertEquals("chain move result", GameState.Player.BLUE.id, g.ownerAt(f));
        assertEquals("turn switched", GameState.Player.RED, g.currentTurn());
    }

    @Test
    public void stepAndTurn() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int from = -1, to = -1;
        for (int h : board.tip(0)) {
            for (int n : board.neighbors(h)) {
                if (g.ownerAt(n) == -1) {
                    from = h;
                    to = n;
                    break;
                }
            }
            if (from != -1) break;
        }
        assertTrue("no step available from the start tips", from != -1);

        boolean offered = false;
        for (GameState.Move m : g.movesFrom(from)) {
            offered |= (m.to == to);
        }
        assertTrue("step not offered", offered);

        int far = board.tip(3)[0]; // opposite tip: never adjacent to the start tip
        assertFalse("illegal move accepted", g.play(from, far));
        assertEquals("illegal move changed turn", GameState.Player.BLUE, g.currentTurn());

        assertTrue("legal step rejected", g.play(from, to));
        assertEquals("step result", -1, g.ownerAt(from));
        assertEquals("step result", GameState.Player.BLUE.id, g.ownerAt(to));
        assertEquals("turn not switched", GameState.Player.RED, g.currentTurn());
    }

    @Test
    public void winDetection() {
        BoardGraph board = new BoardGraph();
        int[] owners = new int[board.holeCount()];
        Arrays.fill(owners, -1);
        // Blue's home is the opposite tip (tip 3): fill it except one hole,
        // and put a blue piece next to that hole.
        int target = -1, mover = -1;
        loop:
        for (int h : board.tip(3)) {
            for (int n : board.neighbors(h)) {
                if (owners[n] == -1) {
                    target = h;
                    mover = n;
                    break loop;
                }
            }
        }
        assertTrue("no winning step found", target != -1);
        for (int h : board.tip(3)) {
            owners[h] = GameState.Player.BLUE.id;
        }
        owners[target] = -1;
        owners[mover] = GameState.Player.BLUE.id;
        owners[board.tip(0)[0]] = GameState.Player.RED.id;
        GameState g = new GameState(board, owners, 0, 3);

        assertNull("winner declared too early", g.winner());
        assertTrue("winning step rejected", g.play(mover, target));
        assertEquals("blue did not win", GameState.Player.BLUE, g.winner());
        assertFalse("moves accepted after game over", g.play(mover, target));
    }

    @Test
    public void resignGivesOpponentTheWin() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);

        assertNull("winner declared too early", g.winner());
        g.resign(GameState.Player.BLUE);
        assertEquals("red did not win by resignation",
            GameState.Player.RED, g.winner());

        // Resignation is a no-op once the game is over.
        GameState over = new GameState(board, 0, 3);
        over.resign(GameState.Player.RED);
        over.resign(GameState.Player.BLUE);
        assertEquals("later resignation overrode the first",
            GameState.Player.BLUE, over.winner());
    }
}
