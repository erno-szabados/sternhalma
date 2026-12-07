package sternhalma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.junit.Test;

/**
 * Tests for the banter engine. Headless, like the rest of the suite: the
 * cooldown counts moves (injected, so it is deterministic), and the game
 * positions are crafted through the arbitrary-position {@link GameState}
 * constructor.
 */
public class BanterEngineTest {

    /** The cooldown used in the tests: two moves between ordinary lines. */
    private static final int COOLDOWN = 2;

    private final BoardGraph board = new BoardGraph();
    private final Layout layout = new Layout(board);
    private final BanterEngine engine =
        new BanterEngine(board, COOLDOWN);

    /** A standard game (the standard deal, nothing played yet). */
    private GameState standardGame() {
        int blueTip = layout.tipIndexAtTop(board);
        return new GameState(board, blueTip,
            (blueTip + BoardGraph.TIP_COUNT / 2) % BoardGraph.TIP_COUNT);
    }

    /** A game with an arbitrary piece placement (everything else empty). */
    private GameState position(int[] owner) {
        int blueTip = layout.tipIndexAtTop(board);
        return new GameState(board, owner, blueTip,
            (blueTip + BoardGraph.TIP_COUNT / 2) % BoardGraph.TIP_COUNT);
    }

    private static int[] emptyOwners() {
        int[] owner = new int[BoardGraph.HOLE_COUNT];
        java.util.Arrays.fill(owner, -1);
        return owner;
    }

    private static boolean inSet(int[] holes, int hole) {
        for (int h : holes) {
            if (h == hole) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void personaNamesFollowTheLevel() {
        assertEquals("C.A.D.E.T.", BanterEngine.personaName(1));
        assertEquals("Vanguard-4", BanterEngine.personaName(2));
        assertEquals("OVERMIND", BanterEngine.personaName(3));
        assertEquals("", BanterEngine.personaName(-1));
    }

    @Test
    public void sideNamePrefersTheCustomName() {
        assertEquals("Jane", BanterEngine.sideName(GameState.Player.BLUE,
            "Jane"));
        // Empty, blank or null falls back to the localized default.
        String blue = BanterEngine.sideName(GameState.Player.BLUE, "");
        assertTrue(blue.length() > 0);
        assertEquals(blue, BanterEngine.sideName(GameState.Player.BLUE,
            null));
        assertEquals(blue, BanterEngine.sideName(GameState.Player.BLUE,
            "   "));
    }

    @Test
    public void greetingComesFromTheComputerSideToMove() {
        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.greeting.1"),
            engine.onGameStart(standardGame(), blueIsComputer));

        // Blue to move is a human: nobody speaks.
        int[] redIsComputer = {-1, 2};
        assertNull(engine.onGameStart(standardGame(), redIsComputer));
    }

    @Test
    public void cooldownCountsMoves() {
        int[] blueIsComputer = {1, -1};
        // The milestone greeting restarts the cooldown count.
        assertNotNull(engine.onGameStart(standardGame(), blueIsComputer));
        // Ordinary lines need COOLDOWN moves between them: the first move
        // after a line is silent, the next one may speak again.
        assertNull("an ordinary line must respect the cooldown",
            gatedLine(engine, blueIsComputer));
        assertNotNull("the line comes once the cooldown passed",
            gatedLine(engine, blueIsComputer));
    }

    /** An ordinary (cooldown-gated) line: a blue computer's slow step.
     *  Builds a single-piece position so the step is always available
     *  (the pieces of the standard deal have no empty neighbour to step
     *  to: the tips of the board are packed). */
    private String gatedLine(BanterEngine engine, int[] ai) {
        Evaluator ev = new Evaluator(board);
        GameState game = standardGame();
        ev.setHome(GameState.Player.BLUE, game.homeOf(GameState.Player.BLUE));
        ev.setHome(GameState.Player.RED, game.homeOf(GameState.Player.RED));
        int[] min = ev.minDistances(GameState.Player.BLUE);
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] redHome = game.homeOf(GameState.Player.RED);
        int from = -1;
        int to = -1;
        for (int h = 0; h < BoardGraph.HOLE_COUNT && from == -1; h++) {
            if (inSet(blueHome, h) || inSet(redHome, h)) {
                continue;
            }
            for (int n : board.neighbors(h)) {
                if (min[n] >= min[h]) {
                    from = h;
                    to = n;
                    break;
                }
            }
        }
        assertTrue("no slow step found", from != -1);
        int[] owner = emptyOwners();
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, to));
        return engine.onMove(pos, GameState.Player.BLUE.id, ai, 0);
    }

    @Test
    public void milestonesAlwaysSpeak() {
        int[] blueIsComputer = {1, -1};
        // An ordinary line, then immediately a milestone: the greeting
        // comes anyway.
        assertNotNull(gatedLine(engine, blueIsComputer));
        assertEquals(Messages.get("banter.greeting.1"),
            engine.onGameStart(standardGame(), blueIsComputer));
        assertEquals(Messages.get("banter.greeting.1"),
            engine.onLevelChange(standardGame(),
                GameState.Player.BLUE.id, 1));
        GameState resigned = standardGame();
        resigned.resign(GameState.Player.BLUE); // red wins...
        assertNull(engine.onResign(resigned, blueIsComputer));
        // ...and the winning computer's comment is a milestone.
        assertEquals(Messages.get("banter.resign"),
            engine.onResign(resigned, new int[] {-1, 1}));
    }

    @Test
    public void bigLeadTriggersATaunt() {
        // Three blue pieces in blue's home, one blue piece roaming outside,
        // nothing for red: a lead of three after blue's roaming move.
        GameState game = standardGame();
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] owner = emptyOwners();
        owner[blueHome[0]] = GameState.Player.BLUE.id;
        owner[blueHome[1]] = GameState.Player.BLUE.id;
        owner[blueHome[2]] = GameState.Player.BLUE.id;
        int from = -1;
        int to = -1;
        Set<Integer> placed = new HashSet<Integer>();
        for (int i = 0; i < 3; i++) {
            placed.add(blueHome[i]);
        }
        outer:
        for (int h = 0; h < BoardGraph.HOLE_COUNT; h++) {
            if (placed.contains(h)) {
                continue;
            }
            for (int n : board.neighbors(h)) {
                if (!placed.contains(n)) {
                    from = h;
                    to = n;
                    break outer;
                }
            }
        }
        assertTrue("no roaming piece move found", from != -1);
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, to));

        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.lead.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                3));
        // Immediately again: the cooldown holds the next line back; the
        // line comes on the next move.
        assertNull(engine.onMove(pos, GameState.Player.BLUE.id,
            blueIsComputer, 3));
        assertEquals(Messages.get("banter.lead.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                3));
    }

    @Test
    public void humanMovesNeverBanter() {
        GameState game = standardGame();
        int[] owner = emptyOwners();
        // Any legal human move: find one for blue.
        int from = -1;
        int to = -1;
        for (int h = 0; h < BoardGraph.HOLE_COUNT && from == -1; h++) {
            if (game.ownerAt(h) == GameState.Player.BLUE.id) {
                for (GameState.Move m : game.movesFrom(h)) {
                    from = h;
                    to = m.to;
                    break;
                }
            }
        }
        assertTrue("no human move found", from != -1);
        assertTrue(game.play(from, to));
        int[] nobodyIsComputer = {-1, -1};
        assertNull(engine.onMove(game, GameState.Player.BLUE.id,
            nobodyIsComputer, 0));
    }

    @Test
    public void pieceReachingHomeTriggers() {
        // One blue piece already in home, one next to an empty home hole:
        // stepping in raises the count.
        GameState game = standardGame();
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] owner = emptyOwners();
        owner[blueHome[0]] = GameState.Player.BLUE.id;
        int target = blueHome[1];
        int from = -1;
        for (int n : board.neighbors(target)) {
            if (!inSet(blueHome, n)) {
                from = n;
                break;
            }
        }
        assertTrue("no piece next to home found", from != -1);
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, target));

        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.home.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                1));
    }

    @Test
    public void closeWinTriggers() {
        // Blue nine in home plus one piece finishing the set wins; red
        // sits nine in its own home, so the win is close. The star-point
        // tip of a home triangle may only be enterable through a hop
        // chain, so the winning move is searched for rather than assumed.
        GameState game = standardGame();
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] redHome = game.homeOf(GameState.Player.RED);
        int emptyIdx = -1;
        int from = -1;
        int to = -1;
        search:
        for (int e = 0; e < BoardGraph.TIP_SIZE; e++) {
            int[] owner = emptyOwners();
            for (int i = 0; i < BoardGraph.TIP_SIZE; i++) {
                if (i != e) {
                    owner[blueHome[i]] = GameState.Player.BLUE.id;
                }
                owner[redHome[i]] = GameState.Player.RED.id;
            }
            for (int x = 0; x < BoardGraph.HOLE_COUNT; x++) {
                if (inSet(blueHome, x)) {
                    continue;
                }
                owner[x] = GameState.Player.BLUE.id;
                GameState probe = position(owner);
                for (GameState.Move m : probe.movesFrom(x)) {
                    if (m.to == blueHome[e]) {
                        emptyIdx = e;
                        from = x;
                        to = m.to;
                        break search;
                    }
                }
            }
        }
        assertTrue("no winning move found", from != -1);
        int[] owner = emptyOwners();
        for (int i = 0; i < BoardGraph.TIP_SIZE; i++) {
            if (i != emptyIdx) {
                owner[blueHome[i]] = GameState.Player.BLUE.id;
            }
            owner[redHome[i]] = GameState.Player.RED.id;
        }
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, to));
        assertEquals(GameState.Player.BLUE, pos.winner());

        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.closeWin"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                BoardGraph.TIP_SIZE - 1));
    }

    @Test
    public void plainWinAlwaysGetsAComment() {
        // Blue nine in home plus one piece finishing the set wins; red
        // sits with a single piece in its home, so the win is comfortable.
        GameState game = standardGame();
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] redHome = game.homeOf(GameState.Player.RED);
        int emptyIdx = -1;
        int from = -1;
        int to = -1;
        search:
        for (int e = 0; e < BoardGraph.TIP_SIZE; e++) {
            int[] owner = emptyOwners();
            for (int i = 0; i < BoardGraph.TIP_SIZE; i++) {
                if (i != e) {
                    owner[blueHome[i]] = GameState.Player.BLUE.id;
                }
            }
            owner[redHome[0]] = GameState.Player.RED.id;
            for (int x = 0; x < BoardGraph.HOLE_COUNT; x++) {
                if (inSet(blueHome, x) || x == redHome[0]) {
                    continue;
                }
                owner[x] = GameState.Player.BLUE.id;
                GameState probe = position(owner);
                for (GameState.Move m : probe.movesFrom(x)) {
                    if (m.to == blueHome[e]) {
                        emptyIdx = e;
                        from = x;
                        to = m.to;
                        break search;
                    }
                }
            }
        }
        assertTrue("no winning move found", from != -1);
        int[] owner = emptyOwners();
        for (int i = 0; i < BoardGraph.TIP_SIZE; i++) {
            if (i != emptyIdx) {
                owner[blueHome[i]] = GameState.Player.BLUE.id;
            }
        }
        owner[redHome[0]] = GameState.Player.RED.id;
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, to));
        assertEquals(GameState.Player.BLUE, pos.winner());

        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.win.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                BoardGraph.TIP_SIZE - 1));
        // A win is a milestone: it speaks again even within the cooldown.
        assertEquals(Messages.get("banter.win.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                BoardGraph.TIP_SIZE - 1));
    }

    @Test
    public void computerComplimentsAGoodHumanMove() {
        // A human's poor (slow) move earns nothing...
        assertNull(gatedLine(engine, new int[] {-1, 2}));
        // ...but a human stepping a piece into home is praised by the
        // computer opponent.
        GameState game = standardGame();
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] owner = emptyOwners();
        owner[blueHome[0]] = GameState.Player.BLUE.id;
        int target = blueHome[1];
        int from = -1;
        for (int n : board.neighbors(target)) {
            if (!inSet(blueHome, n)) {
                from = n;
                break;
            }
        }
        assertTrue("no piece next to home found", from != -1);
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, target));

        int[] redIsComputer = {-1, 2};
        assertEquals(Messages.get("banter.compliment.2"),
            engine.onMove(pos, GameState.Player.BLUE.id, redIsComputer,
                0));
    }

    @Test
    public void slowStepTriggers() {
        // A blue piece steps to a hole that is not closer to its home.
        Evaluator ev = new Evaluator(board);
        GameState game = standardGame();
        ev.setHome(GameState.Player.BLUE,
            game.homeOf(GameState.Player.BLUE));
        ev.setHome(GameState.Player.RED, game.homeOf(GameState.Player.RED));
        int[] min = ev.minDistances(GameState.Player.BLUE);
        int[] blueHome = game.homeOf(GameState.Player.BLUE);
        int[] redHome = game.homeOf(GameState.Player.RED);
        int from = -1;
        int to = -1;
        for (int h = 0; h < BoardGraph.HOLE_COUNT
                && from == -1; h++) {
            if (inSet(blueHome, h) || inSet(redHome, h)) {
                continue;
            }
            for (int n : board.neighbors(h)) {
                if (min[n] >= min[h]) {
                    from = h;
                    to = n;
                    break;
                }
            }
        }
        assertTrue("no slow step found", from != -1);
        int[] owner = emptyOwners();
        owner[from] = GameState.Player.BLUE.id;
        GameState pos = position(owner);
        assertTrue(pos.play(from, to));

        int[] blueIsComputer = {1, -1};
        assertEquals(Messages.get("banter.slowMove.1"),
            engine.onMove(pos, GameState.Player.BLUE.id, blueIsComputer,
                0));
    }

    @Test
    public void resignationCommentsOnlyWhenTheWinnerIsTheComputer() {
        GameState game = standardGame();
        int[] redIsComputer = {-1, 3};
        game.resign(GameState.Player.BLUE); // red wins
        assertEquals(Messages.get("banter.resign"),
            engine.onResign(game, redIsComputer));

        GameState game2 = standardGame();
        game2.resign(GameState.Player.RED); // blue (human) wins
        assertNull(engine.onResign(game2, redIsComputer));
    }

    @Test
    public void levelChangeIntroducesTheNewPersona() {
        // Blue is to move; switching blue to the computer introduces it.
        assertEquals(Messages.get("banter.greeting.2"),
            engine.onLevelChange(standardGame(),
                GameState.Player.BLUE.id, 2));
        // Switching the side not to move stays silent.
        assertNull(engine.onLevelChange(standardGame(),
            GameState.Player.RED.id, 3));
        // Switching to a human is silent too.
        assertNull(engine.onLevelChange(standardGame(),
            GameState.Player.BLUE.id, -1));
    }

    @Test
    public void messagesResolveInEveryLocale() {
        // Every banter key must exist in all three locales (the key-parity
        // test in MessagesTest covers the sets; this checks a couple of
        // values actually differ, so the translations are real).
        Locale previous = Messages.getLocale();
        try {
            Messages.setLocale(Locale.ENGLISH);
            String en = Messages.get("banter.greeting.3");
            Messages.setLocale(Locale.GERMAN);
            String de = Messages.get("banter.greeting.3");
            Messages.setLocale(Locale.forLanguageTag("hu"));
            String hu = Messages.get("banter.greeting.3");
            assertTrue(en.length() > 0 && de.length() > 0
                && hu.length() > 0);
            assertTrue(!en.equals(de) || !en.equals(hu));
        } finally {
            Messages.setLocale(previous);
        }
    }
}