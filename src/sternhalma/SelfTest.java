package sternhalma;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Plain-Java self-tests (no JUnit, per the no-external-dependencies goal).
 * Run via {@code ant test}. Headless: touches no AWT classes.
 */
public final class SelfTest {

    public static void main(String[] args) {
        testBoardGraph();
        testInitialDeal();
        testPackedApexHasNoMoves();
        testHopChain();
        testStepAndTurn();
        testWinDetection();
        System.out.println("All self-tests passed.");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void testBoardGraph() {
        BoardGraph board = new BoardGraph();
        check(board.holeCount() == 121, "hole count");

        List<Integer> tipHoles = new ArrayList<Integer>();
        for (int t = 0; t < BoardGraph.TIP_COUNT; t++) {
            check(board.tip(t).length == 10, "tip size " + t);
            for (int h : board.tip(t)) {
                check(!tipHoles.contains(h), "tip overlap at " + t);
                tipHoles.add(h);
            }
        }
        check(tipHoles.size() == 60, "tip total");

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
            check(s, "board not connected");
        }
        System.out.println("board graph OK");
    }

    private static void testInitialDeal() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int blue = 0, red = 0, empty = 0;
        for (int h = 0; h < board.holeCount(); h++) {
            int o = g.ownerAt(h);
            if (o == GameState.Player.BLUE.id) blue++;
            else if (o == GameState.Player.RED.id) red++;
            else empty++;
        }
        check(blue == 10 && red == 10 && empty == 101, "initial piece counts");

        // Home is the opposite triangle: blue's home is still red-occupied.
        for (int h : g.homeOf(GameState.Player.BLUE)) {
            check(g.ownerAt(h) == GameState.Player.RED.id, "blue home start");
        }
        for (int h : g.homeOf(GameState.Player.RED)) {
            check(g.ownerAt(h) == GameState.Player.BLUE.id, "red home start");
        }
        System.out.println("initial deal OK");
    }

    private static void testPackedApexHasNoMoves() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int apex = -1;
        for (int h : board.tip(0)) {
            if (board.neighbors(h).length == 2) {
                apex = h;
                break;
            }
        }
        check(apex != -1, "apex hole not found");
        check(g.movesFrom(apex).isEmpty(), "packed apex must have no legal move");
        System.out.println("packed apex OK");
    }

    private static void testHopChain() {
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
        check(a != -1 && b != -1 && c != -1 && e != -1 && f != -1,
            "chain holes on board");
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
        check(oneHop, "single hop offered");
        check(twoHops, "double hop offered");

        check(g.play(a, f), "chain move applies");
        check(g.ownerAt(a) == -1 && g.ownerAt(f) == GameState.Player.BLUE.id,
            "chain move result");
        check(g.currentTurn() == GameState.Player.RED, "turn switched");
        System.out.println("hop chain OK");
    }

    private static void testStepAndTurn() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        int from = -1, to = -1;
        outer:
        for (int h : board.tip(0)) {
            for (int n : board.neighbors(h)) {
                if (g.ownerAt(n) == -1) {
                    from = h;
                    to = n;
                    break outer;
                }
            }
        }
        check(from != -1, "no step available from the start tips");

        boolean offered = false;
        for (GameState.Move m : g.movesFrom(from)) {
            offered |= (m.to == to);
        }
        check(offered, "step not offered");

        int far = board.tip(3)[0]; // opposite tip: never adjacent to the start tip
        check(!g.play(from, far), "illegal move accepted");
        check(g.currentTurn() == GameState.Player.BLUE, "illegal move changed turn");

        check(g.play(from, to), "legal step rejected");
        check(g.ownerAt(from) == -1 && g.ownerAt(to) == GameState.Player.BLUE.id,
            "step result");
        check(g.currentTurn() == GameState.Player.RED, "turn not switched");
        System.out.println("step and turn OK");
    }

    private static void testWinDetection() {
        BoardGraph board = new BoardGraph();
        int[] owners = new int[board.holeCount()];
        Arrays.fill(owners, -1);
        // Blue's home is the opposite tip (tip 3): fill it except one hole,
        // and put a blue piece next to that hole.
        int target = -1, mover = -1;
        outer:
        for (int h : board.tip(3)) {
            for (int n : board.neighbors(h)) {
                if (owners[n] == -1) {
                    target = h;
                    mover = n;
                    break outer;
                }
            }
        }
        check(target != -1, "no winning step found");
        for (int h : board.tip(3)) {
            owners[h] = GameState.Player.BLUE.id;
        }
        owners[target] = -1;
        owners[mover] = GameState.Player.BLUE.id;
        owners[board.tip(0)[0]] = GameState.Player.RED.id;
        GameState g = new GameState(board, owners, 0, 3);

        check(g.winner() == null, "winner declared too early");
        check(g.play(mover, target), "winning step rejected");
        check(g.winner() == GameState.Player.BLUE, "blue did not win");
        check(!g.play(mover, target), "moves accepted after game over");
        System.out.println("win detection OK");
    }
}