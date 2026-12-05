package sternhalma;

import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Entry point: opens the hot-seat two-player Sternhalma window. */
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
        frame.add(new BoardPanel(board, layout));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}