package sternhalma;

import java.awt.BorderLayout;
import java.awt.Button;
import java.awt.Choice;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.Label;
import java.awt.Panel;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Entry point: asks for the player setup (human or computer per side) in a
 * modal dialog, then opens the game window.
 */
public final class Main {

    public static void main(String[] args) {
        BoardGraph board = new BoardGraph();
        Layout layout = new Layout(board);

        Frame frame = new Frame("Sternhalma");
        frame.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                frame.dispose();
                System.exit(0);
            }
        });

        int[] levels = askSetup(frame);
        if (levels == null) {
            System.exit(0);
        }
        frame.add(new BoardPanel(board, layout, levels[0], levels[1]));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /**
     * Modal setup dialog: picks the controller (human or computer at level
     * 1-3) for each side. Blocks the calling thread until the dialog closes;
     * returns {blueLevel, redLevel} (-1 = human) or null when cancelled.
     */
    private static int[] askSetup(final Frame parent) {
        final int[] levels = new int[] {-1, -1};
        final boolean[] done = new boolean[1];
        final boolean[] accepted = new boolean[1];
        final Object lock = new Object();

        final Dialog dialog = new Dialog(parent, "Sternhalma", true);
        dialog.setLayout(new BorderLayout(0, 8));

        Panel rows = new Panel(new GridLayout(0, 2, 12, 6));
        final Choice blue = addPlayerRow(rows, "Blue player:");
        final Choice red = addPlayerRow(rows, "Red player:");
        dialog.add(rows, BorderLayout.CENTER);

        Panel buttons = new Panel(new FlowLayout(FlowLayout.CENTER, 12, 6));
        Button start = new Button("Start game");
        Button quit = new Button("Quit");
        buttons.add(start);
        buttons.add(quit);
        dialog.add(buttons, BorderLayout.SOUTH);

        start.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                levels[0] = choiceToLevel(blue);
                levels[1] = choiceToLevel(red);
                accepted[0] = true;
                done[0] = true;
                synchronized (lock) {
                    lock.notify();
                }
                dialog.dispose();
            }
        });
        quit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                done[0] = true;
                synchronized (lock) {
                    lock.notify();
                }
                dialog.dispose();
            }
        });
        dialog.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                done[0] = true;
                synchronized (lock) {
                    lock.notify();
                }
                dialog.dispose();
            }
        });

        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
        synchronized (lock) {
            while (!done[0]) {
                try {
                    lock.wait();
                } catch (InterruptedException ignored) {
                    // keep waiting
                }
            }
        }
        return accepted[0] ? levels : null;
    }

    private static Choice addPlayerRow(Panel rows, String label) {
        rows.add(new Label(label));
        Choice choice = new Choice();
        choice.addItem("Human");
        for (int level = AiPlayer.MIN_LEVEL; level <= AiPlayer.MAX_LEVEL; level++) {
            choice.addItem("Computer, level " + level);
        }
        rows.add(choice);
        return choice;
    }

    /** Choice item 0 is "Human" (-1); item i (i >= 1) is level i. */
    private static int choiceToLevel(Choice choice) {
        int selected = choice.getSelectedIndex();
        return selected == 0 ? -1 : selected;
    }
}