package sternhalma;

import java.util.Arrays;

/**
 * Computer opponent: negamax with alpha-beta pruning and iterative
 * deepening. Levels 1-3 search to depths 1, 2 and 4; every level also
 * carries a wall-clock budget, and when the budget runs out mid-iteration
 * (possible at level 3 only) the best move of the last completed depth is
 * used.
 *
 * <p>The search runs on a private copy of the position (an {@code int[]} of
 * owner ids) with cheap apply/undo, and generates moves without allocating.
 * Move generation mirrors {@link GameState#movesFrom(int)} exactly: single
 * steps to adjacent empty holes, plus one move per landing of a hop chain
 * (a chain may change direction at each landing and be stopped at any
 * landing).</p>
 *
 * <p>Thread safety: one instance belongs to one search. {@link
 * #chooseMove(GameState)} snapshots the state synchronously at call time; a
 * caller that runs the search on a background thread while the game may
 * still be mutated or reset must discard stale results, e.g. by comparing a
 * generation counter (see {@link BoardPanel}).</p>
 */
public final class AiPlayer {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 3;

    /** Search depth per level (index = level). Level 3 iterates up to depth
     *  4 and falls back to a completed shallower depth on timeout. */
    private static final int[] DEPTH = {0, 1, 2, 4};
    /** Wall-clock budget per level in milliseconds (index = level). */
    private static final long[] BUDGET_MS = {0L, 200L, 1000L, 2500L};

    private static final int MATE = 100000;
    private static final int INF = 2 * MATE;
    /** Upper bound on legal moves in one position: 10 pieces x (6 steps +
     *  at most 120 hop landings) = 1260. */
    private static final int MOVE_CAP = 1300;
    /** Ordering scores are differences of home distances; clamp keeps the
     *  bucket sort bounded. */
    private static final int SCORE_CLAMP = 24;
    private static final int SCORE_BUCKETS = 2 * SCORE_CLAMP + 1;

    private final BoardGraph board;
    private final Evaluator evaluator;
    private final int level;
    /** Source of tie-break variety among near-equal root moves. */
    private final java.util.Random random = new java.util.Random();

    /** beyond[hole][k]: landing hole when hopping over neighbors(hole)[k],
     *  or -1 when off board. Indexes pair 1:1 with {@link
     *  BoardGraph#neighbors(int)}. */
    private final int[][] beyond;

    private final int[] owner = new int[BoardGraph.HOLE_COUNT];
    private final int[][] homeHoles = new int[2][];
    private GameState.Player sideToMove;

    // Per-ply move buffers for the recursive search.
    private final int[][] mvFrom = new int[DEPTH[MAX_LEVEL] + 2][MOVE_CAP];
    private final int[][] mvTo = new int[DEPTH[MAX_LEVEL] + 2][MOVE_CAP];
    // Shared scratch, safe because a node finishes its ordering before any
    // child runs and never reads the scratch again afterwards.
    private final int[] mvScore = new int[MOVE_CAP];
    private final int[] tmpFrom = new int[MOVE_CAP];
    private final int[] tmpTo = new int[MOVE_CAP];
    private final int[] visitStamp = new int[BoardGraph.HOLE_COUNT];
    private int stamp;
    private final int[] queue = new int[BoardGraph.HOLE_COUNT];
    private final int[] bucketHead = new int[SCORE_BUCKETS];
    private final int[] bucketNext = new int[MOVE_CAP];

    private long deadlineNanos;
    private long nodes;

    public AiPlayer(BoardGraph board, int level) {
        if (level < MIN_LEVEL || level > MAX_LEVEL) {
            throw new IllegalArgumentException("level out of range: " + level);
        }
        this.board = board;
        this.level = level;
        this.evaluator = new Evaluator(board);
        this.beyond = new int[BoardGraph.HOLE_COUNT][];
        for (int h = 0; h < BoardGraph.HOLE_COUNT; h++) {
            int[] nb = board.neighbors(h);
            int[] c = board.coords(h);
            int[] bd = new int[nb.length];
            for (int k = 0; k < nb.length; k++) {
                int[] nc = board.coords(nb[k]);
                bd[k] = board.holeAt(
                    2 * nc[0] - c[0], 2 * nc[1] - c[1], 2 * nc[2] - c[2]);
            }
            beyond[h] = bd;
        }
    }

    /**
     * Picks a move for the player to move. Returns {from, to}, or null when
     * the game is over or the side to move has no legal move (the latter
     * cannot happen in a real game).
     */
    public int[] chooseMove(GameState state) {
        if (state.winner() != null) {
            return null;
        }
        snapshot(state);
        deadlineNanos = System.nanoTime() + BUDGET_MS[level] * 1000000L;
        nodes = 0;

        int count = generateMoves(mvFrom[0], mvTo[0], sideToMove);
        if (count == 0) {
            return null;
        }
        orderMoves(0, count, sideToMove);

        int[] best = null;
        for (int depth = 1; depth <= DEPTH[level]; depth++) {
            try {
                best = searchRoot(depth, count);
            } catch (SearchTimeout timeout) {
                break; // keep the best move of the last completed depth
            }
        }
        return best;
    }

    private void snapshot(GameState state) {
        for (int h = 0; h < BoardGraph.HOLE_COUNT; h++) {
            owner[h] = state.ownerAt(h);
        }
        sideToMove = state.currentTurn();
        homeHoles[GameState.Player.BLUE.id] = state.homeOf(GameState.Player.BLUE);
        homeHoles[GameState.Player.RED.id] = state.homeOf(GameState.Player.RED);
        evaluator.setHome(GameState.Player.BLUE, homeHoles[GameState.Player.BLUE.id]);
        evaluator.setHome(GameState.Player.RED, homeHoles[GameState.Player.RED.id]);
    }

    private int[] searchRoot(int depth, int count) {
        int alpha = -INF;
        int bestFrom = -1;
        int bestTo = -1;
        for (int i = 0; i < count; i++) {
            int from = mvFrom[0][i];
            int to = mvTo[0][i];
            apply(from, to, sideToMove);
            int value;
            if (justWon(sideToMove)) {
                value = MATE;
            } else {
                value = -negamax(depth - 1, -INF, -alpha, sideToMove.opponent(), 1);
            }
            undo(from, to, sideToMove);
            if (value > alpha) {
                alpha = value;
                bestFrom = from;
                bestTo = to;
            }
        }
        return bestFrom == -1 ? null : new int[] {bestFrom, bestTo};
    }

    /**
     * Negamax with alpha-beta pruning. Returns the value of the position
     * for {@code player} (the side to move at this node); higher is better.
     * {@code ply} counts moves from the root and is used to prefer faster
     * wins.
     */
    private int negamax(int depth, int alpha, int beta,
            GameState.Player player, int ply) {
        if ((++nodes & 1023) == 0 && System.nanoTime() >= deadlineNanos) {
            throw new SearchTimeout();
        }
        if (depth <= 0) {
            return evaluator.evaluate(owner, player);
        }
        int count = generateMoves(mvFrom[ply], mvTo[ply], player);
        if (count == 0) {
            // No legal move: cannot happen in a real game; treat as a leaf.
            return evaluator.evaluate(owner, player);
        }
        orderMoves(ply, count, player);

        int[] from = mvFrom[ply];
        int[] to = mvTo[ply];
        int best = -INF;
        for (int i = 0; i < count; i++) {
            apply(from[i], to[i], player);
            int value;
            if (justWon(player)) {
                value = MATE - ply;
            } else {
                value = -negamax(depth - 1, -beta, -alpha, player.opponent(), ply + 1);
            }
            undo(from[i], to[i], player);
            if (value > best) {
                best = value;
            }
            if (best > alpha) {
                alpha = best;
            }
            if (alpha >= beta) {
                break; // beta cutoff
            }
        }
        return best;
    }

    /**
     * Fills from/to with every legal move of {@code player}, mirroring
     * {@link GameState#movesFrom(int)}: steps to adjacent empty holes plus
     * every landing of a hop chain, one move per landing. Returns the
     * number of moves written (never exceeds MOVE_CAP).
     */
    private int generateMoves(int[] from, int[] to, GameState.Player player) {
        int[] own = owner;
        int n = 0;
        int mark = ++stamp; // never 0: visitStamp is zero-initialized
        for (int h = 0; h < BoardGraph.HOLE_COUNT; h++) {
            if (own[h] != player.id) {
                continue;
            }
            int[] nb = board.neighbors(h);
            for (int k = 0; k < nb.length; k++) {
                if (own[nb[k]] == -1) {
                    from[n] = h;
                    to[n] = nb[k];
                    n++;
                }
            }
            // Hop chains: BFS over landings from h, each hop going over an
            // occupied neighbour to the empty hole directly beyond.
            visitStamp[h] = mark;
            int qh = 0;
            int qt = 0;
            queue[qt++] = h;
            while (qh < qt) {
                int cur = queue[qh++];
                int[] cnb = board.neighbors(cur);
                int[] cbd = beyond[cur];
                for (int k = 0; k < cnb.length; k++) {
                    if (own[cnb[k]] == -1) {
                        continue; // a hop needs an occupied hole to jump over
                    }
                    int land = cbd[k];
                    if (land == -1 || own[land] != -1 || visitStamp[land] == mark) {
                        continue;
                    }
                    visitStamp[land] = mark;
                    queue[qt++] = land;
                    from[n] = h;
                    to[n] = land;
                    n++;
                }
            }
        }
        return n;
    }

    /**
     * Orders the moves of one ply by the change in distance-to-home (best
     * first) using a bucket sort, so alpha-beta sees promising moves early.
     * Writes the ordered moves back into mvFrom[ply]/mvTo[ply]. At the root
     * the scores get a small random jitter, so near-equal moves are tried
     * in a different order from game to game (tie-break variety; moves
     * whose scores differ by more than the jitter never swap).
     */
    private void orderMoves(int ply, int count, GameState.Player player) {
        int[] from = mvFrom[ply];
        int[] to = mvTo[ply];
        int[] minDist = evaluator.minDistances(player);
        boolean jitter = ply == 0;
        for (int i = 0; i < count; i++) {
            int score = minDist[from[i]] - minDist[to[i]];
            if (jitter) {
                score += random.nextInt(3);
            }
            if (score > SCORE_CLAMP) {
                score = SCORE_CLAMP;
            } else if (score < -SCORE_CLAMP) {
                score = -SCORE_CLAMP;
            }
            mvScore[i] = score;
        }
        Arrays.fill(bucketHead, -1);
        for (int i = 0; i < count; i++) {
            int b = mvScore[i] + SCORE_CLAMP;
            bucketNext[i] = bucketHead[b];
            bucketHead[b] = i;
        }
        int n = 0;
        for (int b = SCORE_BUCKETS - 1; b >= 0; b--) {
            for (int i = bucketHead[b]; i != -1; i = bucketNext[i]) {
                tmpFrom[n] = from[i];
                tmpTo[n] = to[i];
                n++;
            }
        }
        System.arraycopy(tmpFrom, 0, from, 0, count);
        System.arraycopy(tmpTo, 0, to, 0, count);
    }

    private void apply(int from, int to, GameState.Player player) {
        owner[from] = -1;
        owner[to] = player.id;
    }

    private void undo(int from, int to, GameState.Player player) {
        owner[to] = -1;
        owner[from] = player.id;
    }

    private boolean justWon(GameState.Player player) {
        int[] home = homeHoles[player.id];
        for (int h : home) {
            if (owner[h] != player.id) {
                return false;
            }
        }
        return true;
    }

    /** Internal signal: the wall-clock budget is exhausted. */
    private static final class SearchTimeout extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}