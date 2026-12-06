package sternhalma;

/**
 * Static evaluation of a Sternhalma position: how far each player's pieces
 * are from their home triangle.
 *
 * <p>For one player, the cost is the sum, over all of that player's pieces,
 * of the hex distance to a home hole, where the assignment is greedy: the
 * closest (piece, home hole) pair is matched first, so home holes cannot be
 * double-booked and pieces already sitting in home cost nothing. The
 * evaluation of a position is the difference of the two costs, from the
 * point of view of the player to move (positive = good for the side to
 * move).</p>
 *
 * <p>Pure logic, no AWT: usable from tests and from the search in {@link
 * AiPlayer}. Not thread-safe; one instance belongs to one search. Call
 * {@link #setHome} for both players before evaluating.</p>
 */
public final class Evaluator {

    private final BoardGraph board;

    /** homeDist[player.id][hole * TIP_SIZE + j] = hex distance from hole to
     *  home hole j of that player. Precomputed per player in setHome. */
    private final int[][] homeDist = new int[2][BoardGraph.HOLE_COUNT * BoardGraph.TIP_SIZE];
    /** minDist[player.id][hole] = distance from hole to the nearest home
     *  hole; used by {@link AiPlayer} for move ordering. */
    private final int[][] minDist = new int[2][BoardGraph.HOLE_COUNT];

    /** Scratch for cost(): piece positions and assignment marks. */
    private final int[] pos = new int[BoardGraph.TIP_SIZE];
    private final boolean[] pieceTaken = new boolean[BoardGraph.TIP_SIZE];
    private final boolean[] holeTaken = new boolean[BoardGraph.TIP_SIZE];

    public Evaluator(BoardGraph board) {
        this.board = board;
    }

    /** Registers the home triangle of one player and precomputes all
     *  hole-to-home distances for it. */
    public void setHome(GameState.Player player, int[] homeHoles) {
        int[] dist = homeDist[player.id];
        int[] min = minDist[player.id];
        for (int j = 0; j < homeHoles.length; j++) {
            int[] hc = board.coords(homeHoles[j]);
            for (int hole = 0; hole < BoardGraph.HOLE_COUNT; hole++) {
                int[] c = board.coords(hole);
                int d = hexDistance(c, hc);
                dist[hole * BoardGraph.TIP_SIZE + j] = d;
            }
        }
        for (int hole = 0; hole < BoardGraph.HOLE_COUNT; hole++) {
            int best = Integer.MAX_VALUE;
            for (int j = 0; j < homeHoles.length; j++) {
                best = Math.min(best, dist[hole * BoardGraph.TIP_SIZE + j]);
            }
            min[hole] = best;
        }
    }

    /** Greedy assignment cost of one player's pieces to their home holes.
     *  Lower is better; 0 when every piece sits in home. Positions with
     *  more pieces than home holes are not supported (cannot happen in a
     *  real game). */
    public int cost(int[] owner, GameState.Player player) {
        int count = 0;
        for (int h = 0; h < BoardGraph.HOLE_COUNT; h++) {
            if (owner[h] == player.id) {
                pos[count++] = h;
            }
        }
        for (int i = 0; i < count; i++) {
            pieceTaken[i] = false;
        }
        for (int j = 0; j < BoardGraph.TIP_SIZE; j++) {
            holeTaken[j] = false;
        }
        int[] dist = homeDist[player.id];
        int total = 0;
        for (int round = 0; round < count; round++) {
            int bestI = -1;
            int bestJ = -1;
            int bestD = Integer.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                if (pieceTaken[i]) {
                    continue;
                }
                int row = pos[i] * BoardGraph.TIP_SIZE;
                for (int j = 0; j < BoardGraph.TIP_SIZE; j++) {
                    if (holeTaken[j]) {
                        continue;
                    }
                    int d = dist[row + j];
                    if (d < bestD) {
                        bestD = d;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }
            if (bestI == -1) {
                break; // more pieces than home holes: invalid position
            }
            pieceTaken[bestI] = true;
            holeTaken[bestJ] = true;
            total += bestD;
        }
        return total;
    }

    /** Position score from the point of view of {@code playerToMove}:
     *  opponent cost minus own cost, so positive means the side to move is
     *  closer to home than the opponent. */
    public int evaluate(int[] owner, GameState.Player playerToMove) {
        return cost(owner, playerToMove.opponent()) - cost(owner, playerToMove);
    }

    /** Distance from each hole to the nearest home hole of {@code player};
     *  the array must not be modified. Used for move ordering. */
    public int[] minDistances(GameState.Player player) {
        return minDist[player.id];
    }

    private static int hexDistance(int[] a, int[] b) {
        return (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2])) / 2;
    }
}