package sternhalma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

public final class AiPlayerTest {

    @Test
    public void invalidLevelsRejected() {
        BoardGraph board = new BoardGraph();
        try {
            new AiPlayer(board, AiPlayer.MIN_LEVEL - 1);
            fail("level below MIN_LEVEL must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            new AiPlayer(board, AiPlayer.MAX_LEVEL + 1);
            fail("level above MAX_LEVEL must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void legalMoveFromInitialPosition() {
        BoardGraph board = new BoardGraph();
        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL; level++) {
            GameState g = new GameState(board, 0, 3);
            int[] move = new AiPlayer(board, level).chooseMove(g);
            assertNotNull("level " + level + " must return a move", move);
            assertTrue("level " + level + " must return a legal move",
                isLegal(g, move[0], move[1]));
        }
    }

    @Test
    public void findsWinningMove() {
        BoardGraph board = new BoardGraph();
        int[] owner = winningSetup(board);

        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL; level++) {
            GameState copy = new GameState(board, owner, 0, 3);
            int[] move = new AiPlayer(board, level).chooseMove(copy);
            assertNotNull("level " + level + " must return a move", move);
            assertTrue("level " + level + " must play a legal move",
                copy.play(move[0], move[1]));
            assertEquals("level " + level + " must find the winning move",
                GameState.Player.BLUE, copy.winner());
        }
    }

    @Test
    public void midgameMovesStayLegal() {
        BoardGraph board = new BoardGraph();
        Random rnd = new Random(42);
        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL; level++) {
            GameState g = new GameState(board, 0, 3);
            for (int i = 0; i < 30 && g.winner() == null; i++) {
                List<int[]> all = allMoves(board, g);
                assertTrue("midgame position must have moves", !all.isEmpty());
                int[] m = all.get(rnd.nextInt(all.size()));
                assertTrue("random move must apply", g.play(m[0], m[1]));
            }
            if (g.winner() != null) {
                continue; // random play ended the game; nothing to check
            }
            int[] move = new AiPlayer(board, level).chooseMove(g);
            assertNotNull("level " + level + " must return a move", move);
            assertTrue("level " + level + " must return a legal move",
                isLegal(g, move[0], move[1]));
        }
    }

    @Test
    public void level3SearchStaysResponsive() {
        BoardGraph board = new BoardGraph();
        GameState g = new GameState(board, 0, 3);
        Random rnd = new Random(7);
        for (int i = 0; i < 40 && g.winner() == null; i++) {
            List<int[]> all = allMoves(board, g);
            assertTrue("midgame position must have moves", !all.isEmpty());
            int[] m = all.get(rnd.nextInt(all.size()));
            assertTrue("random move must apply", g.play(m[0], m[1]));
        }
        long start = System.nanoTime();
        int[] move = new AiPlayer(board, 3).chooseMove(g);
        long elapsedMs = (System.nanoTime() - start) / 1000000L;
        assertNotNull("level 3 must return a move", move);
        assertTrue("level 3 search must stay responsive (took "
            + elapsedMs + " ms)", elapsedMs < 10000L);
    }

    @Test
    public void noMoveAfterGameOver() {
        BoardGraph board = new BoardGraph();
        int[] owner = winningSetup(board);
        // Rebuild the pre-win position and play the winning step.
        int target = -1;
        for (int h : board.tip(3)) {
            for (int n : board.neighbors(h)) {
                if (owner[n] == -1) {
                    target = h;
                    break;
                }
            }
            if (target != -1) {
                break;
            }
        }
        int mover = -1;
        for (int n : board.neighbors(target)) {
            if (owner[n] == GameState.Player.BLUE.id) {
                mover = n;
                break;
            }
        }
        assertTrue("no blue piece next to the target hole", mover != -1);
        GameState g = new GameState(board, owner, 0, 3);
        assertTrue("winning step must apply", g.play(mover, target));
        assertEquals(GameState.Player.BLUE, g.winner());
        assertNull("finished game must yield no move",
            new AiPlayer(board, 2).chooseMove(g));
    }

    /**
     * Position one step from a blue win: blue has nine pieces in home
     * (tip 3) plus one next to the last empty home hole; red idles with
     * all pieces on tip 0. Returns the owner array of that position.
     */
    private static int[] winningSetup(BoardGraph board) {
        int[] owner = new int[board.holeCount()];
        Arrays.fill(owner, -1);
        for (int h : board.tip(3)) {
            owner[h] = GameState.Player.BLUE.id;
        }
        int target = -1;
        for (int h : board.tip(3)) {
            for (int n : board.neighbors(h)) {
                if (owner[n] == -1) {
                    target = h;
                    break;
                }
            }
            if (target != -1) {
                break;
            }
        }
        assertTrue("winning position not constructible", target != -1);
        owner[target] = -1;
        int mover = -1;
        for (int n : board.neighbors(target)) {
            if (owner[n] == -1) {
                mover = n;
                break;
            }
        }
        assertTrue("no empty neighbour of the target hole", mover != -1);
        owner[mover] = GameState.Player.BLUE.id;
        for (int h : board.tip(0)) {
            owner[h] = GameState.Player.RED.id;
        }
        return owner;
    }

    private static boolean isLegal(GameState g, int from, int to) {
        for (GameState.Move m : g.movesFrom(from)) {
            if (m.to == to) {
                return true;
            }
        }
        return false;
    }

    private static List<int[]> allMoves(BoardGraph board, GameState g) {
        List<int[]> moves = new ArrayList<int[]>();
        for (int h = 0; h < board.holeCount(); h++) {
            if (g.ownerAt(h) == g.currentTurn().id) {
                for (GameState.Move m : g.movesFrom(h)) {
                    moves.add(new int[] {m.from, m.to});
                }
            }
        }
        return moves;
    }
}