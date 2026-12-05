package sternhalma;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Canvas-based UI for a hot-seat two-player game. Click one of your pieces to
 * see its legal destinations, click a destination to move; the previous move
 * is outlined in green. Press R to start a new game.
 */
public final class BoardPanel extends Canvas {

    private static final long serialVersionUID = 1L;

    private static final Color BG = new Color(245, 222, 176);
    private static final Color HOLE_COLOR = new Color(150, 110, 65);
    private static final Color MOVE_COLOR = new Color(40, 150, 40);
    private static final Color BLUE = new Color(30, 100, 210);
    private static final Color RED = new Color(200, 40, 40);

    private final BoardGraph board;
    private final Layout layout;
    private GameState game;

    private int selected = -1;
    private final Set<Integer> destinations = new HashSet<Integer>();

    public BoardPanel(BoardGraph board, Layout layout) {
        this.board = board;
        this.layout = layout;
        this.game = newGame();
        setPreferredSize(new Dimension(layout.width(), layout.height()));

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                handleClick(e.getX(), e.getY());
            }
        });
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_R) {
                    game = newGame();
                    clearSelection();
                    repaint();
                }
            }
        });
        setFocusable(true);
    }

    private GameState newGame() {
        int blueTip = layout.tipIndexAtTop(board);
        return new GameState(board, blueTip, (blueTip + BoardGraph.TIP_COUNT / 2)
            % BoardGraph.TIP_COUNT);
    }

    private void clearSelection() {
        selected = -1;
        destinations.clear();
    }

    private void handleClick(int x, int y) {
        requestFocus();
        if (game.winner() != null) {
            return;
        }
        int hole = holeAt(x, y);
        if (hole == -1) {
            clearSelection();
        } else if (game.ownerAt(hole) == game.currentTurn().id) {
            selected = hole;
            destinations.clear();
            for (GameState.Move m : game.movesFrom(hole)) {
                destinations.add(m.to);
            }
        } else if (selected != -1 && destinations.contains(hole)) {
            game.play(selected, hole);
            clearSelection();
        } else {
            clearSelection();
        }
        repaint();
    }

    /** Nearest hole within half a spacing, or -1. */
    private int holeAt(int x, int y) {
        int best = -1;
        int bestDist = (Layout.SPACING / 2) * (Layout.SPACING / 2);
        for (int h = 0; h < board.holeCount(); h++) {
            int dx = layout.x(h) - x;
            int dy = layout.y(h) - y;
            int dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = h;
            }
        }
        return best;
    }

    public void paint(Graphics g) {
        g.setColor(BG);
        g.fillRect(0, 0, getWidth(), getHeight());

        int rHole = Layout.SPACING / 4;
        int rPiece = Layout.SPACING / 2 - 3;

        // Previous move: outline its landing path.
        GameState.Move last = game.lastMove();
        if (last != null) {
            g.setColor(MOVE_COLOR);
            for (int h : last.path) {
                g.drawOval(layout.x(h) - rHole - 3, layout.y(h) - rHole - 3,
                    2 * rHole + 6, 2 * rHole + 6);
            }
        }

        for (int h = 0; h < board.holeCount(); h++) {
            g.setColor(HOLE_COLOR);
            g.fillOval(layout.x(h) - rHole, layout.y(h) - rHole,
                2 * rHole, 2 * rHole);
            int owner = game.ownerAt(h);
            if (owner != -1) {
                g.setColor(owner == GameState.Player.BLUE.id ? BLUE : RED);
                g.fillOval(layout.x(h) - rPiece, layout.y(h) - rPiece,
                    2 * rPiece, 2 * rPiece);
                g.setColor(Color.BLACK);
                g.drawOval(layout.x(h) - rPiece, layout.y(h) - rPiece,
                    2 * rPiece, 2 * rPiece);
            }
        }

        // Legal destinations of the selected piece.
        g.setColor(MOVE_COLOR);
        for (int d : destinations) {
            g.drawOval(layout.x(d) - rHole - 4, layout.y(d) - rHole - 4,
                2 * rHole + 8, 2 * rHole + 8);
        }
        if (selected != -1) {
            g.drawOval(layout.x(selected) - rPiece - 3, layout.y(selected) - rPiece - 3,
                2 * rPiece + 6, 2 * rPiece + 6);
        }

        g.setColor(Color.BLACK);
        g.drawString(statusText(), 8, 18);
    }

    private String statusText() {
        if (game.winner() != null) {
            return game.winner().name() + " wins - press R for a new game";
        }
        return game.currentTurn().name() + " to move";
    }
}