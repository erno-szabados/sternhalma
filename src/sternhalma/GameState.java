package sternhalma;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Mutable state of a two-player Sternhalma game plus all move
 * generation/validation. Works purely on the {@link BoardGraph}: no geometry.
 *
 * A move is either
 *  - a single step to an adjacent empty hole, or
 *  - a chain of one or more hops: over an adjacent occupied hole (own or
 *    opponent) to the empty hole directly beyond it; hops may change
 *    direction at each landing and the chain may be stopped at any landing.
 * Steps and hops cannot be combined in one move, and nothing is captured.
 *
 * Each player starts with 10 pieces on one tip triangle; home is the opposite
 * triangle (the opponent's start, per docs/rules.txt). The first player to
 * get all 10 pieces into home wins.
 */
public final class GameState {

    public enum Player {
        BLUE(0), RED(1);

        public final int id;

        Player(int id) {
            this.id = id;
        }

        public Player opponent() {
            return this == BLUE ? RED : BLUE;
        }
    }

    /** One legal move. {@code path} starts with {@code from} and lists every
     *  landing hole, ending with {@code to}. */
    public static final class Move {
        public final int from;
        public final int to;
        public final int[] path;

        Move(int from, int to, int[] path) {
            this.from = from;
            this.to = to;
            this.path = path;
        }
    }

    private final BoardGraph board;
    private final int[] owner;      // -1 = empty, otherwise a Player id
    private final int[][] home;     // home[Player.id] = hole ids of that player's home triangle
    private Player turn;
    private Player winner;
    private Move lastMove;

    /** Standard two-player deal: 10 pieces each on opposite tip triangles. */
    public GameState(BoardGraph board, int blueStartTip, int redStartTip) {
        this(board, initialOwners(board, blueStartTip, redStartTip), blueStartTip, redStartTip);
    }

    /** Constructor with an arbitrary board position (tests, diagnostics). */
    public GameState(BoardGraph board, int[] owner, int blueStartTip, int redStartTip) {
        if (redStartTip != (blueStartTip + BoardGraph.TIP_COUNT / 2) % BoardGraph.TIP_COUNT) {
            throw new IllegalArgumentException("start tips must be opposite");
        }
        this.board = board;
        this.owner = owner.clone();
        this.home = new int[2][];
        home[Player.BLUE.id] = board.tip(redStartTip);
        home[Player.RED.id] = board.tip(blueStartTip);
        this.turn = Player.BLUE;
        this.winner = null;
        this.lastMove = null;
    }

    private static int[] initialOwners(BoardGraph board, int blueStartTip, int redStartTip) {
        int[] owner = new int[BoardGraph.HOLE_COUNT];
        Arrays.fill(owner, -1);
        for (int h : board.tip(blueStartTip)) {
            owner[h] = Player.BLUE.id;
        }
        for (int h : board.tip(redStartTip)) {
            owner[h] = Player.RED.id;
        }
        return owner;
    }

    public int ownerAt(int hole) {
        return owner[hole];
    }

    public Player currentTurn() {
        return turn;
    }

    /** The winner, or null while the game is running. */
    public Player winner() {
        return winner;
    }

    public Move lastMove() {
        return lastMove;
    }

    public int[] homeOf(Player player) {
        return home[player.id];
    }

    /** All legal moves for the piece on {@code hole}; empty when empty or game over. */
    public List<Move> movesFrom(int hole) {
        List<Move> moves = new ArrayList<Move>();
        if (winner != null || owner[hole] == -1) {
            return moves;
        }

        // Single steps to adjacent empty holes.
        for (int n : board.neighbors(hole)) {
            if (owner[n] == -1) {
                moves.add(new Move(hole, n, new int[] {n}));
            }
        }

        // Hop chains: BFS over landings, each hop going over one occupied
        // neighbour to the empty hole directly beyond; direction may change.
        Set<Integer> visited = new HashSet<Integer>();
        visited.add(hole);
        List<int[]> queue = new ArrayList<int[]>();
        queue.add(new int[] {hole});
        for (int qi = 0; qi < queue.size(); qi++) {
            int[] path = queue.get(qi);
            int cur = path[path.length - 1];
            int[] cc = board.coords(cur);
            for (int n : board.neighbors(cur)) {
                if (owner[n] == -1) {
                    continue; // must hop over an occupied hole
                }
                int[] nc = board.coords(n);
                int beyond = board.holeAt(
                    2 * nc[0] - cc[0], 2 * nc[1] - cc[1], 2 * nc[2] - cc[2]);
                if (beyond == -1 || owner[beyond] != -1 || visited.contains(beyond)) {
                    continue;
                }
                visited.add(beyond);
                int[] landing = Arrays.copyOf(path, path.length + 1);
                landing[path.length] = beyond;
                moves.add(new Move(hole, beyond, landing));
                queue.add(landing);
            }
        }
        return moves;
    }

    /**
     * Validates and applies {@code from -> to} for the player to move.
     * Returns false when the move is illegal or the game is over.
     */
    public boolean play(int from, int to) {
        if (winner != null) {
            return false;
        }
        Move chosen = null;
        for (Move m : movesFrom(from)) {
            if (m.to == to) {
                chosen = m;
                break;
            }
        }
        if (chosen == null) {
            return false;
        }
        owner[chosen.from] = -1;
        owner[chosen.to] = turn.id;
        lastMove = chosen;
        Player mover = turn;
        turn = turn.opponent();
        if (allHome(mover)) {
            winner = mover;
        }
        return true;
    }

    /** The given side resigns; the opponent wins. No effect once the game
     *  is over. */
    public void resign(Player side) {
        if (winner == null) {
            winner = side.opponent();
        }
    }

    private boolean allHome(Player player) {
        for (int h : home[player.id]) {
            if (owner[h] != player.id) {
                return false;
            }
        }
        return true;
    }
}