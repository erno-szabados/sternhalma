package sternhalma;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.ButtonGroup;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

/**
 * Entry point: opens the game window with a menu bar for new games, the
 * per-side controllers (human or computer, levels 1-3), resign and exit.
 * Changing a side's controller only configures it; the game itself starts
 * on Game > New game (or the R key).
 */
public final class Main {

    public static void main(String[] args) {
        final BoardGraph board = new BoardGraph();
        final Layout layout = new Layout(board);
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                JFrame frame = new JFrame("Sternhalma");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                BoardPanel panel = new BoardPanel(board, layout, -1, -1);
                frame.setJMenuBar(buildMenuBar(frame, panel));
                frame.getContentPane().add(panel, BorderLayout.CENTER);
                frame.pack();
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
                // Never allow a window smaller than the original board:
                // content size plus window decorations and the menu bar.
                java.awt.Insets ins = frame.getInsets();
                JMenuBar bar = frame.getJMenuBar();
                int menuHeight = bar.getHeight() > 0 ? bar.getHeight()
                    : bar.getPreferredSize().height;
                frame.setMinimumSize(new java.awt.Dimension(
                    panel.getPreferredSize().width + ins.left + ins.right,
                    panel.getPreferredSize().height + ins.top + ins.bottom
                        + menuHeight));
            }
        });
    }

    private static JMenuBar buildMenuBar(final JFrame frame,
            final BoardPanel panel) {
        JMenuBar bar = new JMenuBar();

        JMenu game = new JMenu("Game");
        JMenuItem newGame = new JMenuItem("New game");
        newGame.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.restart();
            }
        });
        JMenuItem resign = new JMenuItem("Resign");
        resign.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.resign();
            }
        });
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                frame.dispose();
                System.exit(0);
            }
        });
        game.add(newGame);
        game.addSeparator();
        game.add(resign);
        game.add(exit);
        redrawWhenClosed(game, panel);
        bar.add(game);

        JMenu player1 = playerMenu("Player 1", panel, GameState.Player.BLUE.id);
        redrawWhenClosed(player1, panel);
        JMenu player2 = playerMenu("Player 2", panel, GameState.Player.RED.id);
        redrawWhenClosed(player2, panel);
        bar.add(player1);
        bar.add(player2);

        JMenu animation = new JMenu("Animation");
        ButtonGroup speed = new ButtonGroup();
        JRadioButtonMenuItem fast = new JRadioButtonMenuItem("Fast");
        JRadioButtonMenuItem slow = new JRadioButtonMenuItem("Slow", true);
        speed.add(fast);
        speed.add(slow);
        fast.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.setAnimationSpeed(false);
            }
        });
        slow.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.setAnimationSpeed(true);
            }
        });
        animation.add(fast);
        animation.add(slow);
        redrawWhenClosed(animation, panel);
        bar.add(animation);
        return bar;
    }

    /** Menu with the controller choices for one side; picking one sets the
     *  controller and takes effect when a new game is started. */
    private static JMenu playerMenu(String title, final BoardPanel panel,
            final int playerId) {
        JMenu menu = new JMenu(title);
        ButtonGroup group = new ButtonGroup();
        JRadioButtonMenuItem human = new JRadioButtonMenuItem("Human", true);
        human.addActionListener(levelListener(panel, playerId, -1));
        group.add(human);
        menu.add(human);
        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL;
                level++) {
            JRadioButtonMenuItem item =
                new JRadioButtonMenuItem("Computer " + level);
            item.addActionListener(levelListener(panel, playerId, level));
            group.add(item);
            menu.add(item);
        }
        return menu;
    }

    /**
     * Repaints the board whenever a menu closes or is cancelled. The board
     * canvas suppresses system repaints, so the area covered by the popup
     * would otherwise stay blank until the next render.
     */
    private static void redrawWhenClosed(final JMenu menu,
            final BoardPanel panel) {
        menu.addMenuListener(new MenuListener() {
            public void menuSelected(MenuEvent e) {
                panel.render();
            }

            public void menuDeselected(MenuEvent e) {
                panel.render();
            }

            public void menuCanceled(MenuEvent e) {
                panel.render();
            }
        });
    }

    private static ActionListener levelListener(final BoardPanel panel,
            final int playerId, final int level) {
        return new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.setLevel(playerId, level);
            }
        };
    }
}