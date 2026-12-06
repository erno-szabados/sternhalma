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
        bar.add(game);

        bar.add(playerMenu("Player 1", panel, GameState.Player.BLUE.id));
        bar.add(playerMenu("Player 2", panel, GameState.Player.RED.id));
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

    private static ActionListener levelListener(final BoardPanel panel,
            final int playerId, final int level) {
        return new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.setLevel(playerId, level);
            }
        };
    }
}