package sternhalma;

/**
 * The computer opponents' banter: picks the occasional one-line remark a
 * persona makes after a game event (greeting, a big lead, a long jump, a
 * piece reaching home, a close game, ...). Pure logic, no AWT: the UI
 * ({@link BoardPanel}) feeds it game events and shows whatever line it
 * returns in a fading speech bubble.
 *
 * <p>Each computer level is one persona (see {@link #personaName}): the
 * trainee C.A.D.E.T., the tactical Vanguard-4 and the supremely confident
 * OVERMIND. Etiquette is built in: at most one line per event, and a
 * cooldown between lines, so the personas chat but never nag.</p>
 *
 * <p>The cooldown counts <em>moves</em>, not wall-clock time, so the
 * banter stays in sync with the game whatever the animation speed: a line
 * always comments on a move from a few moves ago, never on something from
 * half a game back. Milestone lines — the greeting at the start of a game,
 * the comments when a game is won (by win or resignation) and a persona's
 * introduction when it is switched on — always speak, whatever the
 * cooldown.</p>
 */
public final class BanterEngine {

    /** Minimum gap between two lines, in game moves. */
    public static final int DEFAULT_COOLDOWN_MOVES = 3;

    /** A move of this many hops or more counts as a long jump. */
    private static final int LONG_JUMP_HOPS = 3;
    /** Home-piece difference that reads as a big lead. */
    private static final int LEAD = 3;
    /** How much closer a piece must get in one plain move for it to read
     *  as a good (human) move worth a compliment. */
    private static final int GOOD_MOVE_CLOSER = 2;

    private final BoardGraph board;
    private final int cooldownMoves;

    /** Moves played since the last line; starts at the cooldown so the
     *  first line is never blocked. */
    private int movesSinceSpoken;

    public BanterEngine(BoardGraph board) {
        this(board, DEFAULT_COOLDOWN_MOVES);
    }

    /** Test constructor: injectable cooldown (in moves). */
    BanterEngine(BoardGraph board, int cooldownMoves) {
        this.board = board;
        this.cooldownMoves = cooldownMoves;
        this.movesSinceSpoken = cooldownMoves;
    }

    /** The call sign of the computer persona at a level; empty for a human. */
    public static String personaName(int level) {
        switch (level) {
            case 1:
                return "C.A.D.E.T.";
            case 2:
                return "Vanguard-4";
            case 3:
                return "OVERMIND";
            default:
                return "";
        }
    }

    /** The name a side is addressed by: the player's own name when set,
     *  else the localized default ("Blue" / "Red"). */
    public static String sideName(GameState.Player player, String custom) {
        if (custom != null && custom.trim().length() > 0) {
            return custom.trim();
        }
        return Messages.get(player == GameState.Player.BLUE ? "player.blue"
            : "player.red");
    }

    /**
     * A fresh game started: the computer side to move introduces itself.
     * The greeting is a milestone: it always speaks, whatever the cooldown.
     * Returns the localized line, or null (it is not the computer's turn,
     * or the level has no persona).
     */
    public String onGameStart(GameState game, int[] aiLevel) {
        GameState.Player side = game.currentTurn();
        if (aiLevel[side.id] <= 0) {
            return null;
        }
        return always("banter.greeting." + aiLevel[side.id]);
    }

    /**
     * A move was just applied. {@code homeCountBefore} is the mover's
     * home-piece count from before the move. At most one line is returned
     * per move — the highest-priority trigger wins — and the ordinary
     * lines only while the cooldown allows. When a human moved, the
     * computer praises a good move instead (so it does not only brag).
     */
    public String onMove(GameState game, int moverId, int[] aiLevel,
            int homeCountBefore) {
        GameState.Move mv = game.lastMove();
        if (mv == null) {
            return null;
        }
        movesSinceSpoken++;
        GameState.Player mover = moverId == GameState.Player.BLUE.id
            ? GameState.Player.BLUE : GameState.Player.RED;
        int moverLevel = aiLevel[moverId];
        int[] homeAfter = new int[] {homeCount(game, GameState.Player.BLUE),
            homeCount(game, GameState.Player.RED)};
        int before = homeCountBefore;
        int after = homeAfter[moverId];

        if (moverLevel > 0) {
            // The computer comments on its own moves.
            if (game.winner() != null) {
                // The game ended with this move; a win is a milestone and
                // always gets a comment. A win against an opponent one
                // piece short of home deserves a special one.
                String key =
                    homeAfter[mover.opponent().id] >= BoardGraph.TIP_SIZE - 1
                    ? "banter.closeWin"
                    : "banter.win." + moverLevel;
                return always(key);
            }
            String key = null;
            if (after > before) {
                key = after == BoardGraph.TIP_SIZE - 1
                    ? "banter.homeAlmost." + moverLevel
                    : "banter.home." + moverLevel;
            } else if (Math.abs(homeAfter[0] - homeAfter[1]) >= LEAD) {
                key = homeAfter[moverId] > homeAfter[mover.opponent().id]
                    ? "banter.lead." + moverLevel
                    : "banter.encourage." + moverLevel;
            } else if (mv.path.length - 1 >= LONG_JUMP_HOPS) {
                key = "banter.longJump." + moverLevel;
            }
            if (key == null && mv.path.length == 1
                    && !reducedDistance(game, mv, mover)) {
                key = "banter.slowMove." + moverLevel;
            }
            return say(key);
        }

        // A human moved: the computer opponent praises a good move, so the
        // banter is not all bragging. No computer on the other side means
        // nobody speaks.
        int speakerLevel = aiLevel[mover.opponent().id];
        if (speakerLevel > 0 && goodMove(game, mv, mover, before, after)) {
            return say("banter.compliment." + speakerLevel);
        }
        return null;
    }

    /** The given side resigned; the winning computer comments briefly.
     *  A finished game is a milestone: the comment always speaks. */
    public String onResign(GameState game, int[] aiLevel) {
        GameState.Player winner = game.winner();
        if (winner == null || aiLevel[winner.id] <= 0) {
            return null;
        }
        return always("banter.resign");
    }

    /** The side's controller just changed; the new persona introduces
     *  itself, provided it is the side to move (the game has not usually
     *  started yet, so that is blue). The introduction is a milestone:
     *  it always speaks. */
    public String onLevelChange(GameState game, int playerId, int level) {
        if (level <= 0 || game.currentTurn().id != playerId) {
            return null;
        }
        return always("banter.greeting." + level);
    }

    /** True when the move was a plain step that did not bring the piece
     *  closer to its home (the "slow move" trigger). The piece now sits on
     *  {@code mv.to}, so the mover's distances are the ones that count. */
    private boolean reducedDistance(GameState game, GameState.Move mv,
            GameState.Player mover) {
        Evaluator ev = evaluator(game);
        int[] min = ev.minDistances(mover);
        return min[mv.to] < min[mv.from];
    }

    /** A human move is worth a compliment when it sent a piece home, was
     *  a long jump, or brought a piece clearly closer to home in one go. */
    private boolean goodMove(GameState game, GameState.Move mv,
            GameState.Player mover, int homeBefore, int homeAfterCount) {
        if (homeAfterCount > homeBefore) {
            return true;
        }
        if (mv.path.length - 1 >= LONG_JUMP_HOPS) {
            return true;
        }
        Evaluator ev = evaluator(game);
        int[] min = ev.minDistances(mover);
        return min[mv.from] - min[mv.to] >= GOOD_MOVE_CLOSER;
    }

    private static int homeCount(GameState game, GameState.Player player) {
        int count = 0;
        for (int h : game.homeOf(player)) {
            if (game.ownerAt(h) == player.id) {
                count++;
            }
        }
        return count;
    }

    /** An evaluator registered with both home triangles of the game. */
    private Evaluator evaluator(GameState game) {
        Evaluator ev = new Evaluator(board);
        ev.setHome(GameState.Player.BLUE, game.homeOf(GameState.Player.BLUE));
        ev.setHome(GameState.Player.RED, game.homeOf(GameState.Player.RED));
        return ev;
    }

    /** A cooldown-gated line: spoken only when enough moves have passed
     *  since the last one; the localized text is returned then, null
     *  otherwise. */
    private String say(String key) {
        if (key == null || movesSinceSpoken < cooldownMoves) {
            return null;
        }
        movesSinceSpoken = 0;
        return Messages.get(key);
    }

    /** A milestone line (greeting, win, resignation, introduction): always
     *  spoken, whatever the cooldown; also restarts it. */
    private String always(String key) {
        movesSinceSpoken = 0;
        return Messages.get(key);
    }
}
