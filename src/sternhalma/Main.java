package sternhalma;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;
import java.util.prefs.Preferences;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

/**
 * Entry point: opens the game window with a menu bar for new games, the
 * per-side controllers (human or computer, levels 1-3), resign, exit and
 * the UI language. Changing a side's controller only configures it; the
 * game itself starts on Game > New game (or the R key).
 *
 * The language choice is remembered in {@link Preferences} and applied to
 * {@link Messages} before the UI is built; switching it rebuilds the menu
 * bar.
 */
public final class Main {

    /** Game version, shown in Help > About and stamped into the jar name
     *  and manifest by build.xml (keep the two in sync). */
    public static final String VERSION = "1.1";

    private static final Preferences PREFS =
        Preferences.userRoot().node("sternhalma");

    public static void main(String[] args) {
        Messages.setLocale(savedLocale());
        final BoardGraph board = new BoardGraph();
        final Layout layout = new Layout(board);
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                JFrame frame = new JFrame("Sternhalma");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                BoardPanel panel = new BoardPanel(board, layout, -1, -1);
                panel.setBanterEnabled(
                    PREFS.get("banter", "true").equals("true"));
                panel.setPlayerName(GameState.Player.BLUE.id,
                    PREFS.get("name.blue", ""));
                panel.setPlayerName(GameState.Player.RED.id,
                    PREFS.get("name.red", ""));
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

    /** The language saved in the preferences, English when unset. */
    private static Locale savedLocale() {
        return localeFromCode(PREFS.get("language", "en"));
    }

    private static Locale localeFromCode(String code) {
        if ("hu".equals(code)) {
            return Locale.forLanguageTag("hu");
        }
        if ("de".equals(code)) {
            return Locale.GERMAN;
        }
        return Locale.ENGLISH;
    }

    private static JMenuBar buildMenuBar(final JFrame frame,
            final BoardPanel panel) {
        JMenuBar bar = new JMenuBar();

        JMenu game = new JMenu(Messages.get("menu.game"));
        JMenuItem newGame = new JMenuItem(Messages.get("menu.newGame"));
        newGame.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.restart();
            }
        });
        JMenuItem resign = new JMenuItem(Messages.get("menu.resign"));
        resign.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.resign();
            }
        });
        final JCheckBoxMenuItem banter = new JCheckBoxMenuItem(
            Messages.get("menu.banter"),
            PREFS.get("banter", "true").equals("true"));
        banter.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                panel.setBanterEnabled(banter.isSelected());
                PREFS.put("banter",
                    String.valueOf(banter.isSelected()));
            }
        });
        JMenuItem exit = new JMenuItem(Messages.get("menu.exit"));
        exit.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                frame.dispose();
                System.exit(0);
            }
        });
        game.add(newGame);
        game.addSeparator();
        game.add(resign);
        game.add(banter);
        game.add(exit);
        redrawWhenClosed(game, panel);
        bar.add(game);

        JMenu player1 = playerMenu("player1", panel,
            GameState.Player.BLUE.id);
        redrawWhenClosed(player1, panel);
        JMenu player2 = playerMenu("player2", panel,
            GameState.Player.RED.id);
        redrawWhenClosed(player2, panel);
        bar.add(player1);
        bar.add(player2);

        JMenu animation = new JMenu(Messages.get("menu.animation"));
        ButtonGroup speed = new ButtonGroup();
        JRadioButtonMenuItem fast = new JRadioButtonMenuItem(
            Messages.get("menu.fast"), !panel.isSlowAnimation());
        JRadioButtonMenuItem slow = new JRadioButtonMenuItem(
            Messages.get("menu.slow"), panel.isSlowAnimation());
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

        JMenu language = languageMenu(frame, panel);
        redrawWhenClosed(language, panel);
        bar.add(language);

        JMenu help = new JMenu(Messages.get("menu.help"));
        JMenuItem about = new JMenuItem(Messages.get("menu.about"));
        about.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                JOptionPane.showMessageDialog(frame,
                    Messages.get("about.message", VERSION),
                    Messages.get("about.title"),
                    JOptionPane.INFORMATION_MESSAGE);
            }
        });
        help.add(about);
        redrawWhenClosed(help, panel);
        bar.add(help);
        return bar;
    }

    /** Menu with the controller choices for one side; picking one sets the
     *  controller and takes effect when a new game is started. Also offers
     *  naming the side: the name shows up in the status bar and in the
     *  computer's banter ("Jane" against C.A.D.E.T). */
    private static JMenu playerMenu(String titleKey, final BoardPanel panel,
            final int playerId) {
        JMenu menu = new JMenu(Messages.get("menu." + titleKey));
        ButtonGroup group = new ButtonGroup();
        JRadioButtonMenuItem human =
            new JRadioButtonMenuItem(Messages.get("menu.human"), true);
        human.addActionListener(levelListener(panel, playerId, -1));
        group.add(human);
        menu.add(human);
        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL;
                level++) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                Messages.get("menu.computer",
                    BanterEngine.personaName(level), level));
            item.addActionListener(levelListener(panel, playerId, level));
            group.add(item);
            menu.add(item);
        }
        menu.addSeparator();
        JMenuItem name = new JMenuItem(Messages.get("menu.name"));
        name.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                String value = (String) JOptionPane.showInputDialog(null,
                    Messages.get("menu.name.prompt"),
                    Messages.get("menu." + titleKey),
                    JOptionPane.PLAIN_MESSAGE);
                if (value != null) {
                    value = value.trim();
                    panel.setPlayerName(playerId, value);
                    PREFS.put(playerId == GameState.Player.BLUE.id
                        ? "name.blue" : "name.red", value);
                }
            }
        });
        menu.add(name);
        return menu;
    }

    /** Language menu with endonyms; picking one switches the UI language
     *  immediately, remembers it in the preferences and rebuilds the menu
     *  bar so all labels follow. */
    private static JMenu languageMenu(final JFrame frame,
            final BoardPanel panel) {
        JMenu menu = new JMenu(Messages.get("menu.language"));
        ButtonGroup group = new ButtonGroup();
        Locale current = Messages.getLocale();
        addLanguageItem(menu, group, Messages.get("menu.english"),
            Locale.ENGLISH, "en", current, frame, panel);
        addLanguageItem(menu, group, Messages.get("menu.hungarian"),
            Locale.forLanguageTag("hu"), "hu", current, frame, panel);
        addLanguageItem(menu, group, Messages.get("menu.german"),
            Locale.GERMAN, "de", current, frame, panel);
        return menu;
    }

    private static void addLanguageItem(JMenu menu, ButtonGroup group,
            String label, final Locale locale, final String code,
            Locale current, final JFrame frame, final BoardPanel panel) {
        JRadioButtonMenuItem item = new JRadioButtonMenuItem(label,
            locale.getLanguage().equals(current.getLanguage()));
        item.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                Messages.setLocale(locale);
                PREFS.put("language", code);
                frame.setJMenuBar(buildMenuBar(frame, panel));
                frame.validate();
            }
        });
        group.add(item);
        menu.add(item);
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