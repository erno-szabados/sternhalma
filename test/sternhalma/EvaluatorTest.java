package sternhalma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

public final class EvaluatorTest {

    /** Blue home = tip 3, red home = tip 0 (the standard 0/3 deal). */
    private static Evaluator evaluator(BoardGraph board) {
        Evaluator ev = new Evaluator(board);
        ev.setHome(GameState.Player.BLUE, board.tip(3));
        ev.setHome(GameState.Player.RED, board.tip(0));
        return ev;
    }

    private static int[] emptyOwners(BoardGraph board) {
        int[] owner = new int[board.holeCount()];
        Arrays.fill(owner, -1);
        return owner;
    }

    @Test
    public void allPiecesInHomeCostNothing() {
        BoardGraph board = new BoardGraph();
        Evaluator ev = evaluator(board);
        int[] owner = emptyOwners(board);
        for (int h : board.tip(3)) {
            owner[h] = GameState.Player.BLUE.id;
        }
        // Every piece must find its own home hole: a greedy assignment that
        // double-booked holes would leave a cost above zero.
        assertEquals("pieces in home must cost nothing", 0,
            ev.cost(owner, GameState.Player.BLUE));
    }

    @Test
    public void fartherPiecesCostMore() {
        BoardGraph board = new BoardGraph();
        Evaluator ev = evaluator(board);

        int[] atHome = emptyOwners(board);
        atHome[board.tip(3)[0]] = GameState.Player.BLUE.id;

        int[] midBoard = emptyOwners(board);
        midBoard[board.holeAt(0, 0, 0)] = GameState.Player.BLUE.id;

        int[] farTip = emptyOwners(board);
        farTip[board.tip(0)[0]] = GameState.Player.BLUE.id;

        int cHome = ev.cost(atHome, GameState.Player.BLUE);
        int cMid = ev.cost(midBoard, GameState.Player.BLUE);
        int cFar = ev.cost(farTip, GameState.Player.BLUE);
        assertTrue("cost must grow with distance: " + cHome + " < " + cMid,
            cHome < cMid);
        assertTrue("cost must grow with distance: " + cMid + " < " + cFar,
            cMid < cFar);
    }

    @Test
    public void evaluateIsFromMoversPointOfView() {
        BoardGraph board = new BoardGraph();
        Evaluator ev = evaluator(board);

        // Blue in home, red far from its home: good for the side to move.
        int[] blueAhead = emptyOwners(board);
        blueAhead[board.tip(3)[0]] = GameState.Player.BLUE.id;
        blueAhead[board.tip(3)[1]] = GameState.Player.RED.id;
        assertTrue("ahead must score positive for the mover",
            ev.evaluate(blueAhead, GameState.Player.BLUE) > 0);

        // Blue far from home, red at home: bad for the side to move.
        int[] blueBehind = emptyOwners(board);
        blueBehind[board.tip(0)[0]] = GameState.Player.BLUE.id;
        blueBehind[board.tip(0)[1]] = GameState.Player.RED.id;
        assertTrue("behind must score negative for the mover",
            ev.evaluate(blueBehind, GameState.Player.BLUE) < 0);
    }

    @Test
    public void minDistancesSanity() {
        BoardGraph board = new BoardGraph();
        Evaluator ev = evaluator(board);
        assertEquals("home hole must be at distance 0", 0,
            ev.minDistances(GameState.Player.BLUE)[board.tip(3)[0]]);
        for (int h : board.tip(0)) {
            assertEquals("red home holes must be at distance 0 for red", 0,
                ev.minDistances(GameState.Player.RED)[h]);
        }
    }
}