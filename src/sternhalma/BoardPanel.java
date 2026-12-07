package sternhalma;

import java.awt.BasicStroke;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.RenderingHints;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Canvas-based UI for a two-player game, optionally against the computer
 * (see {@link AiPlayer}). Click one of your pieces to see its legal
 * destinations, hover a destination to preview the route the piece would
 * take, click it to move; the previous move is outlined in green. Moves
 * are animated along their route, which also paces computer-vs-computer
 * games. Press R to start a new game.
 */
public final class BoardPanel extends Canvas {

    private static final long serialVersionUID = 1L;

    /** Sci-fi palette: black space, metallic silver rings, and the red/blue
     *  accent glows of the UFO pieces (matching {@link UfoPiece}). */
    private static final Color BG = Color.BLACK;
    /** Deliberately dim so the pieces and the movement markings stand out. */
    private static final Color HOLE_RIM = new Color(0x33, 0x38, 0x3F);
    private static final Color HOLE_RING = new Color(0x62, 0x6A, 0x74);
    private static final Color TARGET_COLOR = new Color(0xF2, 0xF6, 0xFA);
    private static final Color SILVER = new Color(0xB9, 0xC2, 0xCC);
    private static final Color BLUE_GLOW = new Color(0x59, 0xC8, 0xFF);
    private static final Color RED_GLOW = new Color(0xFF, 0x5A, 0x4A);
    private static final Color TEXT_COLOR = new Color(0xD8, 0xDE, 0xE6);
    /** 2px rings: wide enough to rasterise symmetrically about the hole,
     *  so they read as properly centred (1px strokes do not). */
    private static final BasicStroke RING_STROKE = new BasicStroke(2f);
    private static final BasicStroke PREVIEW_STROKE =
        new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** Animation timing: milliseconds per path segment and the cap on the
     *  total (long hop chains are scaled down to fit). */
    private static final int FAST_MOVE_MS = 110;
    private static final int SLOW_MOVE_MS = 3 * FAST_MOVE_MS;
    private static final int MAX_MOVE_MS = 2000;
    /** Per-segment floor: keeps every segment at several animation frames
     *  even on very long hop chains, instead of scaling them down to
     *  teleport between landings. */
    private static final int MIN_MOVE_MS = 60;
    private static final int FRAME_MS = 15;

    /** Current animation speed; slow (a third of the fast speed) by
     *  default. See {@link #setAnimationSpeed(boolean)}. */
    private int moveMs = SLOW_MOVE_MS;
    private int maxMoveMs = 3 * MAX_MOVE_MS;

    private final BoardGraph board;
    private final Layout layout;
    private GameState game;

    /** Controller per player id: -1 human, 1-3 computer at that level. */
    private int[] aiLevel;
    /** Bumped on every new game; invalidates in-flight computer moves. */
    private int epoch;
    private boolean aiThinking;

    /** False until a game is explicitly started (New game / R); the board
     *  then ignores input and does not let a computer player move. */
    private boolean started;

    /** The move currently being animated: the piece travels along
     *  animPath; the timer redraws until it reaches the last landing. */
    private javax.swing.Timer animTimer;

    /** Slowly scrolling starfield behind the board: fixed stars in
     *  normalized canvas coordinates drifting downwards. A low-rate timer
     *  advances the offset and repaints; it is paused while the window is
     *  iconified. */
    private static final int STAR_COUNT = 140;
    private static final int STAR_TICK_MS = 100;
    private static final double STAR_PX_PER_TICK = 0.7;
    private final double[] starX = new double[STAR_COUNT];
    private final double[] starY = new double[STAR_COUNT];
    private final int[] starSize = new int[STAR_COUNT];
    private final Color[] starColor = new Color[STAR_COUNT];
    private double starOffset;
    private javax.swing.Timer starTimer;
    private int[] animPath;
    private int animOwner;
    private int animSegments;
    private int animSegMs;
    private long animStart;
    private int selected = -1;
    private int hover = -1;
    private final Map<Integer, GameState.Move> movesTo =
        new HashMap<Integer, GameState.Move>();

    /** UFO piece sprites per side, rendered on demand and cached by
     *  (owner, device size); drawing them is just a blit, so the board
     *  keeps animating smoothly. Sprites are rendered at the size they
     *  occupy on screen (board size x boardScale()), so they stay crisp
     *  at any window size; the cache is dropped on resize. */
    private final UfoPiece ufoBlue = new UfoPiece(UfoPiece.Scheme.BLUE);
    private final UfoPiece ufoRed = new UfoPiece(UfoPiece.Scheme.RED);
    private final Map<Integer, BufferedImage> pieceImages =
        new HashMap<Integer, BufferedImage>();

    public BoardPanel(BoardGraph board, Layout layout) {
        this(board, layout, -1, -1);
    }

    /**
     * @param blueLevel controller for blue: -1 for a human player, 1-3 for
     *                  the computer at the matching level
     * @param redLevel  controller for red, same scheme
     */
    public BoardPanel(BoardGraph board, Layout layout, int blueLevel, int redLevel) {
        this.board = board;
        this.layout = layout;
        this.aiLevel = new int[] {blueLevel, redLevel};
        this.game = newGame();
        setBackground(BG);
        setPreferredSize(new Dimension(layout.width(), layout.height()));
        setMinimumSize(new Dimension(layout.width(), layout.height()));

        // Fixed seed: the same starfield every session.
        Random rng = new Random(42);
        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] = rng.nextDouble();
            starY[i] = rng.nextDouble();
            starSize[i] = rng.nextInt(10) < 2 ? 2 : 1;
            int gray = 60 + rng.nextInt(150);
            starColor[i] = new Color(gray, gray, Math.min(255, gray + 12));
        }
        starTimer = new javax.swing.Timer(STAR_TICK_MS, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                starOffset = (starOffset + STAR_PX_PER_TICK) % getHeight();
                render();
            }
        });
        starTimer.start();

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                handleClick(e.getX(), e.getY());
            }

            public void mouseExited(MouseEvent e) {
                if (hover != -1) {
                    hover = -1;
                    if (selected != -1) {
                        render();
                    }
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) {
                handleHover(e.getX(), e.getY());
            }
        });
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_R) {
                    restart();
                }
            }
        });
        // All drawing happens through the BufferStrategy in render(); system
        // paints clear the front buffer in between our frames, which flickers,
        // so the AWT repaint machinery is switched off entirely.
        setIgnoreRepaint(true);
        addComponentListener(new ComponentAdapter() {
            public void componentResized(ComponentEvent e) {
                // A resize changes boardScale(): drop the cached sprites so
                // they are re-rendered at the new device size, then redraw.
                pieceImages.clear();
                render();
            }
        });
        setFocusable(true);
    }

    /** Sets the controller for one player: -1 for a human, 1-3 for the
     *  computer at that level. Takes effect on the next {@link #restart()}. */
    public void setLevel(int playerId, int level) {
        aiLevel[playerId] = level;
    }

    /** Starts a fresh game, discarding any in-flight computer move. */
    public void restart() {
        stopAnimation();
        game = newGame();
        epoch++;
        started = true;
        clearSelection();
        render();
        maybeScheduleAi();
    }

    /** True while the slow animation speed is selected (the default). */
    public boolean isSlowAnimation() {
        return moveMs == SLOW_MOVE_MS;
    }

    /** Sets the move animation speed; slow runs at a third of fast. Takes
     *  effect on the next animated move. */
    public void setAnimationSpeed(boolean slow) {
        moveMs = slow ? SLOW_MOVE_MS : FAST_MOVE_MS;
        maxMoveMs = slow ? 3 * MAX_MOVE_MS : MAX_MOVE_MS;
    }

    /** True while a move animation is running; input and the next computer
     *  move wait for it to finish. */
    private boolean animating() {
        return animPath != null;
    }

    /**
     * Animates the just-applied move: the piece slides along its landing
     * path. Long chains are scaled down towards MAX_MOVE_MS but never below
     * MIN_MOVE_MS per segment, so they stay readable instead of jumping.
     * Input stays blocked while it runs; the next computer move is
     * scheduled when it completes, which also paces computer-vs-computer
     * games.
     */
    private void startAnimation(GameState.Move move, int owner) {
        stopAnimation();
        // Step moves carry a one-element path (just the landing hole);
        // the animation needs the departure hole too, otherwise it would
        // compute zero segments and the piece would teleport to its
        // destination.
        animPath = move.path.length > 1 ? move.path
            : new int[] {move.from, move.to};
        animOwner = owner;
        animSegments = animPath.length - 1;
        animSegMs = Math.max(MIN_MOVE_MS,
            Math.min(moveMs, maxMoveMs / Math.max(1, animSegments)));
        animStart = System.nanoTime();
        animTimer = new javax.swing.Timer(FRAME_MS,
            new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (animPath == null) {
                        return; // stopped meanwhile (new game)
                    }
                    long elapsedMs = (System.nanoTime() - animStart) / 1000000;
                    if (elapsedMs >= (long) animSegMs * animSegments) {
                        stopAnimation();
                        render();
                        maybeScheduleAi();
                    } else {
                        render();
                    }
                }
            });
        animTimer.start();
    }

    private void stopAnimation() {
        if (animTimer != null) {
            animTimer.stop();
            animTimer = null;
        }
        animPath = null;
    }

    /** The side to move resigns; the opponent wins. */
    public void resign() {
        if (!started || game.winner() != null) {
            return;
        }
        game.resign(game.currentTurn());
        clearSelection();
        render();
    }

    private GameState newGame() {
        int blueTip = layout.tipIndexAtTop(board);
        return new GameState(board, blueTip, (blueTip + BoardGraph.TIP_COUNT / 2)
            % BoardGraph.TIP_COUNT);
    }

    private void clearSelection() {
        selected = -1;
        movesTo.clear();
    }

    private void handleClick(int x, int y) {
        requestFocus();
        if (!started || animating() || game.winner() != null
                || isComputerTurn()) {
            return;
        }
        int hole = holeAt(x, y);
        if (hole == -1) {
            clearSelection();
        } else if (game.ownerAt(hole) == game.currentTurn().id) {
            selected = hole;
            movesTo.clear();
            for (GameState.Move m : game.movesFrom(hole)) {
                movesTo.put(m.to, m);
            }
        } else if (selected != -1 && movesTo.containsKey(hole)) {
            int side = game.currentTurn().id;
            GameState.Move mv = movesTo.get(hole);
            game.play(mv.from, mv.to);
            startAnimation(mv, side);
            clearSelection();
        } else {
            clearSelection();
        }
        render();
        if (!animating()) {
            maybeScheduleAi();
        }
    }

    private boolean isComputerTurn() {
        return aiLevel[game.currentTurn().id] > 0;
    }

    /**
     * Starts the computer player on a background thread when it is their
     * turn. The search reads the game state once, at the start; the epoch
     * counter then discards results that belong to an older game (R pressed
     * while the computer was thinking). Applying a move chains into another
     * call, so computer-vs-computer games play themselves out.
     */
    private void maybeScheduleAi() {
        if (aiThinking || game.winner() != null || !isComputerTurn()) {
            return;
        }
        final GameState.Player side = game.currentTurn();
        final int level = aiLevel[side.id];
        final int gameEpoch = epoch;
        final AiPlayer ai = new AiPlayer(board, level);
        aiThinking = true;
        render(); // show the "thinking" status right away
        Thread worker = new Thread(new Runnable() {
            public void run() {
                final int[] move = ai.chooseMove(game);
                EventQueue.invokeLater(new Runnable() {
                    public void run() {
                        aiThinking = false;
                        if (gameEpoch != epoch || move == null
                                || game.winner() != null
                                || game.currentTurn() != side) {
                            return;
                        }
                        game.play(move[0], move[1]);
                        clearSelection();
                        // The animation paces the game; it schedules the
                        // next computer move when it completes.
                        GameState.Move mv = game.lastMove();
                        if (mv != null) {
                            startAnimation(mv, side.id);
                        }
                        render();
                        if (!animating()) {
                            maybeScheduleAi();
                        }
                    }
                });
            }
        }, "sternhalma-ai");
        worker.setDaemon(true);
        worker.start();
    }

    /** Uniform board scale: as large as fits the canvas while keeping the
     *  board's aspect ratio, never below the original size. */
    private double boardScale() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return 1.0;
        }
        return Math.max(1.0, Math.min(w / (double) layout.width(),
            h / (double) layout.height()));
    }

    /** Top-left corner of the scaled board inside the canvas; the board is
     *  centred, so the offsets are negative when the canvas is smaller. */
    private double boardOffsetX() {
        return (getWidth() - layout.width() * boardScale()) / 2.0;
    }

    private double boardOffsetY() {
        return (getHeight() - layout.height() * boardScale()) / 2.0;
    }

    /** Nearest hole within half a spacing, or -1. Canvas coordinates are
     *  converted to the unscaled board space first. */
    private int holeAt(int x, int y) {
        double s = boardScale();
        int rx = (int) Math.round((x - boardOffsetX()) / s);
        int ry = (int) Math.round((y - boardOffsetY()) / s);
        int best = -1;
        int bestDist = (Layout.SPACING / 2) * (Layout.SPACING / 2);
        for (int h = 0; h < board.holeCount(); h++) {
            int dx = layout.x(h) - rx;
            int dy = layout.y(h) - ry;
            int dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = h;
            }
        }
        return best;
    }

    private void handleHover(int x, int y) {
        int h = holeAt(x, y);
        if (h == hover) {
            return;
        }
        hover = h;
        // Only the route preview depends on the hover, and it is shown while
        // a piece is selected; otherwise nothing visual has changed.
        if (selected != -1) {
            render();
        }
    }

    /**
     * Draws the route of a move: a polyline through every landing with an
     * arrowhead per hop, plus a ring around each piece a hop jumps over.
     */
    /** Route preview in the moving side's accent glow: path segments,
     *  arrowheads and the rings around jumped-over holes. */
    private void drawMovePreview(Graphics2D g2, GameState.Move move, int owner) {
        g2.setColor(glowOf(owner));
        // Step moves carry only the landing in their path; add the
        // departure so the preview shows the step too.
        int[] path = move.path.length > 1 ? move.path
            : new int[] {move.from, move.to};
        for (int i = 0; i + 1 < path.length; i++) {
            int ax = layout.x(path[i]);
            int ay = layout.y(path[i]);
            int bx = layout.x(path[i + 1]);
            int by = layout.y(path[i + 1]);
            g2.setStroke(PREVIEW_STROKE);
            g2.drawLine(ax, ay, bx, by);
            drawArrowHead(g2, ax, ay, bx, by);
            int over = jumpedOver(path[i], path[i + 1]);
            if (over != -1) {
                g2.setStroke(RING_STROKE);
                int r = Layout.SPACING / 2;
                g2.drawOval(layout.x(over) - r, layout.y(over) - r, 2 * r, 2 * r);
            }
        }
    }

    /** Filled arrowhead pointing from (ax, ay) toward (bx, by); the tip is
     *  pulled back from the landing so it does not cover the hole. */
    private void drawArrowHead(Graphics2D g2, int ax, int ay, int bx, int by) {
        double dx = bx - ax;
        double dy = by - ay;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len < 1) {
            return;
        }
        double ux = dx / len;
        double uy = dy / len;
        double size = 8;
        double tipX = bx - ux * (Layout.SPACING / 3.0);
        double tipY = by - uy * (Layout.SPACING / 3.0);
        double px = -uy * size * 0.5;
        double py = ux * size * 0.5;
        int[] xs = { (int) Math.round(tipX),
                     (int) Math.round(tipX - ux * size + px),
                     (int) Math.round(tipX - ux * size - px) };
        int[] ys = { (int) Math.round(tipY),
                     (int) Math.round(tipY - uy * size + py),
                     (int) Math.round(tipY - uy * size - py) };
        g2.fillPolygon(xs, ys, 3);
    }

    /** The hole jumped over when {@code a -> b} is a straight two-cell hop,
     *  or -1 when the two holes are adjacent (a plain step). */
    private int jumpedOver(int a, int b) {
        int[] ca = board.coords(a);
        int[] cb = board.coords(b);
        int sx = ca[0] + cb[0];
        int sy = ca[1] + cb[1];
        int sz = ca[2] + cb[2];
        if ((sx & 1) != 0 || (sy & 1) != 0 || (sz & 1) != 0) {
            return -1; // adjacent holes: a step, nothing is jumped over
        }
        return board.holeAt(sx / 2, sy / 2, sz / 2);
    }

    public void addNotify() {
        super.addNotify();
        // With ignoreRepaint the system never paints for us, so frames are
        // drawn explicitly: when the peer appears, when the window is
        // opened, and when it is restored from being iconified — the
        // toolkit may drop the canvas surface while minimized, and nothing
        // else would repaint it (the board would stay blank).
        Window top = topLevelWindow();
        if (top != null) {
            top.addWindowListener(new WindowAdapter() {
                public void windowOpened(WindowEvent e) {
                    render();
                }

                public void windowIconified(WindowEvent e) {
                    starTimer.stop(); // nothing to animate while hidden
                }

                public void windowDeiconified(WindowEvent e) {
                    starTimer.start();
                    render();
                }
            });
        }
        render();
    }

    private Window topLevelWindow() {
        Container parent = getParent();
        while (parent != null) {
            if (parent instanceof Window) {
                return (Window) parent;
            }
            parent = parent.getParent();
        }
        return null;
    }

    private void createStrategy() {
        if (isDisplayable() && getBufferStrategy() == null) {
            createBufferStrategy(2);
        }
    }

    /**
     * Draws one frame into the back buffer and flips it to the screen. This
     * is the only path that paints the board: system repaints are suppressed
     * (ignoreRepaint) because they clear the front buffer in between frames,
     * which flickers while the mouse moves over the board. Public so the
     * menu bar (in {@link Main}) can force a repaint when a popup closes
     * over the canvas: system repaints are suppressed, so nothing else
     * would restore the covered area.
     */
    public void render() {
        if (!isDisplayable()) {
            return;
        }
        createStrategy();
        BufferStrategy strategy = getBufferStrategy();
        if (strategy == null) {
            return;
        }
        do {
            do {
                Graphics drawn = strategy.getDrawGraphics();
                if (drawn != null) {
                    try {
                        paintBoard(drawn);
                    } finally {
                        drawn.dispose();
                    }
                }
            } while (strategy.contentsRestored());
            strategy.show();
        } while (strategy.contentsLost());
    }

    public void paint(Graphics g) {
        // Normally unreachable: ignoreRepaint suppresses system paints.
        // Kept as a fallback so the board still shows if one slips through.
        if (getBufferStrategy() == null) {
            paintBoard(g);
        } else {
            render();
        }
    }

    private void paintBoard(Graphics g) {
        g.setColor(BG);
        g.fillRect(0, 0, getWidth(), getHeight());

        // Everything below is drawn in the unscaled board space; the
        // transform scales and centres it to fill the canvas.
        Graphics2D g2 = (Graphics2D) g;
        // The starfield scrolls in device space, behind the board.
        drawStarfield(g2);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.translate(boardOffsetX(), boardOffsetY());
        g2.scale(boardScale(), boardScale());

        int rHole = Layout.SPACING / 4;
        int rPiece = Layout.SPACING / 2 - 3;

        // Previous move: outline its landing path.
        GameState.Move last = game.lastMove();
        if (last != null) {
            // Step moves carry only the landing; outline the step itself.
            int[] path = last.path.length > 1 ? last.path
                : new int[] {last.from, last.to};
            g2.setColor(SILVER);
            g2.setStroke(RING_STROKE);
            for (int h : path) {
                g2.drawOval(layout.x(h) - rHole - 3, layout.y(h) - rHole - 3,
                    2 * rHole + 6, 2 * rHole + 6);
            }
        }

        for (int h = 0; h < board.holeCount(); h++) {
            // Light grey ring with a slightly darker rim, both centred on
            // the hole.
            g2.setStroke(RING_STROKE);
            g2.setColor(HOLE_RIM);
            g2.drawOval(layout.x(h) - rHole - 1, layout.y(h) - rHole - 1,
                2 * rHole + 2, 2 * rHole + 2);
            g2.setColor(HOLE_RING);
            g2.drawOval(layout.x(h) - rHole, layout.y(h) - rHole,
                2 * rHole, 2 * rHole);
            int owner = game.ownerAt(h);
            // The animated piece is drawn in flight, not at its landing.
            boolean inFlight = animPath != null && owner == animOwner
                && h == animPath[animPath.length - 1];
            if (owner != -1 && !inFlight) {
                drawPiece(g, layout.x(h), layout.y(h), owner, rPiece);
            }
        }

        // The piece in flight, interpolated along its landing path.
        if (animPath != null && animSegments > 0) {
            double seg = (System.nanoTime() - animStart) / 1000000.0
                / animSegMs;
            if (seg > animSegments) {
                seg = animSegments;
            }
            int i = (int) seg;
            if (i > animSegments - 1) {
                i = animSegments - 1;
            }
            double f = seg - i;
            int ax = layout.x(animPath[i]);
            int ay = layout.y(animPath[i]);
            int bx = layout.x(animPath[i + 1]);
            int by = layout.y(animPath[i + 1]);
            drawPiece(g, (int) Math.round(ax + (bx - ax) * f),
                (int) Math.round(ay + (by - ay) * f), animOwner, rPiece);
        }

        // Legal destinations of the selected piece: bright white rings.
        g2.setStroke(RING_STROKE);
        g2.setColor(TARGET_COLOR);
        for (int d : movesTo.keySet()) {
            g2.drawOval(layout.x(d) - rHole - 4, layout.y(d) - rHole - 4,
                2 * rHole + 8, 2 * rHole + 8);
        }
        // The selected piece itself: a ring in its side's accent glow.
        if (selected != -1) {
            g2.setColor(glowOf(game.ownerAt(selected)));
            g2.drawOval(layout.x(selected) - rPiece - 3, layout.y(selected) - rPiece - 3,
                2 * rPiece + 6, 2 * rPiece + 6);
        }

        // Route preview for the legal destination under the cursor.
        if (selected != -1 && hover != -1) {
            GameState.Move preview = movesTo.get(hover);
            if (preview != null) {
                drawMovePreview(g2, preview, game.ownerAt(selected));
            }
        }

        // Status row: a disc in the colour of the side to move (the winner
        // once the game is over), then the status text.
        int statusOwner = game.winner() != null ? game.winner().id
            : game.currentTurn().id;
        int rStatus = 7;
        drawPiece(g, 8 + rStatus, 14, statusOwner, rStatus);
        g2.setColor(TEXT_COLOR);
        g2.drawString(statusText(), 8 + 2 * rStatus + 6, 18);
    }

    /** The owner's UFO piece sprite, centred on (x, y) at the given radius.
     *  The sprite is rendered at the size the piece occupies on screen
     *  (radius x boardScale()), so the blit is close to 1:1 and the piece
     *  stays crisp at any window size. */
    private void drawPiece(Graphics g, int x, int y, int owner, int radius) {
        int size = 2 * radius;
        int deviceSize = Math.max(4, (int) Math.round(size * boardScale()));
        int key = owner * 100000 + deviceSize;
        BufferedImage img = pieceImages.get(key);
        if (img == null) {
            img = (owner == GameState.Player.BLUE.id ? ufoBlue : ufoRed)
                .render(deviceSize);
            pieceImages.put(key, img);
        }
        g.drawImage(img, x - radius, y - radius, size, size, null);
    }

    /** The accent glow colour of a side's UFO pieces. */
    private static Color glowOf(int owner) {
        return owner == GameState.Player.BLUE.id ? BLUE_GLOW : RED_GLOW;
    }

    /** The starfield: fixed stars drifting slowly downwards across the
     *  whole canvas, drawn in device space before the board transform. */
    private void drawStarfield(Graphics2D g2) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        for (int i = 0; i < STAR_COUNT; i++) {
            int x = (int) (starX[i] * w);
            int y = (int) ((starY[i] * h + starOffset) % h);
            g2.setColor(starColor[i]);
            g2.fillRect(x, y, starSize[i], starSize[i]);
        }
    }

    private String statusText() {
        if (!started) {
            return Messages.get("status.notStarted");
        }
        if (game.winner() != null) {
            return Messages.get("status.wins", playerName(game.winner()));
        }
        int level = aiLevel[game.currentTurn().id];
        if (level > 0) {
            return Messages.get("status.thinking",
                playerName(game.currentTurn()), level);
        }
        return Messages.get("status.toMove", playerName(game.currentTurn()));
    }

    private static String playerName(GameState.Player player) {
        return Messages.get(player == GameState.Player.BLUE ? "player.blue"
            : "player.red");
    }
}