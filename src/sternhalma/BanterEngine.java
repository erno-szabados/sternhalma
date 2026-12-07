package sternhalma;

/**
 * The computer opponents' banter: picks the occasional one-line remark a
 * persona makes after a game event (greeting, a big lead, a long jump, a
 * piece reaching home, a close game, ...). Pure logic, no AWT:
 * the UI ({@link BoardPanel}) feeds it game events and shows whatever line
 * it returns in a fading speech bubble.
 *
 * <p>Each computer level is one persona (see {@link #personaName}): the
 * trainee C.A.D.E.T., the tactical Vanguard-4 and the supremely confident
 * OVERMIND. Etiquette is built in: at most one line per event, and a
 * cooldown between lines, so the personas chat but never nag.</p>
 */
public final class BanterEngine {

    /** Wall-clock source; injectable so tests can control the cooldown. */
    public interface Clock {
        long now();
    }

    /** Minimum gap between two lines, milliseconds. */
    public static final long DEFAULT_COOLDOWN_MS = 15000;

    /** A move of this many hops or more counts as a long jump. */
    private static final int LONG_JUMP_HOPS = 3;
    /** Home-piece difference that reads as a big lead. */
    private static final int LEAD = 3;

    private final BoardGraph board;
    private final Clock clock;
    private final long cooldownMs;

    /** When the last line was shown; Long.MIN_VALUE/4 so the first line is
     *  never blocked by overflow. */
    private long lastSpoken = Long.MIN_VALUE / 4;

    public BanterEngine(BoardGraph board) {
        this(board, new Clock() {
            public long now() {
                return System.currentTimeMillis();
            }
        }, DEFAULT_COOLDOWN_MS);
    }

    /** Test constructor: injectable clock and cooldown. */
    BanterEngine(BoardGraph board, Clock clock, long cooldownMs) {
        this.board = board;
        this.clock = clock;
        this.cooldownMs = cooldownMs;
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
     * Returns the localized line, or null (it is not the computer's turn,
     * the level has no persona, or the cooldown is still running).
     */
    public String onGameStart(GameState game, int[] aiLevel) {
        GameState.Player side = game.currentTurn();
        if (aiLevel[side.id] <= 0) {
            return null;
        }
        return say("banter.greeting." + aiLevel[side.id]);
    }

    /**
     * A move was just applied. {@code homeCountBefore} is the mover's
     * home-piece count from before the move. At most one line is returned
     * per move — the highest-priority trigger wins — and only while the
     * cooldown allows.
     */
    public String onMove(GameState game, int moverId, int[] aiLevel,
            int homeCountBefore) {
        GameState.Move mv = game.lastMove();
        if (mv == null) {
            return null;
        }
        GameState.Player mover = moverId == GameState.Player.BLUE.id
            ? GameState.Player.BLUE : GameState.Player.RED;
        int moverLevel = aiLevel[moverId];
        if (moverLevel <= 0) {
            return null; // the computer only banters about its own moves
        }
        int[] homeAfter = new int[] {homeCount(game, GameState.Player.BLUE),
            homeCount(game, GameState.Player.RED)};
        int before = homeCountBefore;
        int after = homeAfter[moverId];

        String key = null;
        if (game.winner() != null) {
            // The game ended with this move; a win against an opponent one
            // piece short of home deserves a comment.
            if (homeAfter[mover.opponent().id] >= BoardGraph.TIP_SIZE - 1) {
                key = "banter.closeWin";
            }
        } else if (after > before) {
            if (after == BoardGraph.TIP_SIZE - 1) {
                key = "banter.homeAlmost." + moverLevel;
            } else {
                key = "banter.home." + moverLevel;
            }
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
        return key == null ? null : say(key);
    }

    /** The given side resigned; the winning computer comments briefly. */
    public String onResign(GameState game, int[] aiLevel) {
        GameState.Player winner = game.winner();
        if (winner == null || aiLevel[winner.id] <= 0) {
            return null;
        }
        return say("banter.resign");
    }

    /** The side's controller just changed; the new persona introduces
     *  itself, provided it is the side to move (the game has not usually
     *  started yet, so that is blue). */
    public String onLevelChange(GameState game, int playerId, int level) {
        if (level <= 0 || game.currentTurn().id != playerId) {
            return null;
        }
        return say("banter.greeting." + level);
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

    /** Applies the cooldown: a line is spoken only when the gap since the
     *  last one has passed; the localized text is returned then, null
     *  otherwise. */
    private String say(String key) {
        long now = clock.now();
        if (now - lastSpoken < cooldownMs) {
            return null;
        }
        lastSpoken = now;
        return Messages.get(key);
    }
}