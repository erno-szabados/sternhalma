package sternhalma;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

/**
 * Simplified sci-fi UFO board-game piece, drawn with java.awt.
 * Designed to render cleanly at 28x28 pixels.
 * Two color schemes: BLUE (blue/silver) and RED (red/silver).
 */
public class UfoPiece {

    public enum Scheme { BLUE, RED }

    private final Color rimDark;    // dark outline
    private final Color silver;     // silver metal
    private final Color silverHi;   // silver highlight
    private final Color hull;       // main disc color (red or blue)
    private final Color glow;       // bright accent lights
    private final Color core;       // very bright core

    public UfoPiece(Scheme scheme) {
        rimDark  = new Color(0x23, 0x28, 0x30);
        silver   = new Color(0xB9, 0xC2, 0xCC);
        silverHi = new Color(0xE8, 0xEE, 0xF4);
        if (scheme == Scheme.RED) {
            hull = new Color(0x9E, 0x1B, 0x1B);   // deep red
            glow = new Color(0xFF, 0x5A, 0x4A);   // hot red-orange light
            core = new Color(0xFF, 0xD8, 0xC8);   // near-white warm core
        } else {
            hull = new Color(0x1E, 0x5E, 0xA8);   // deep blue
            glow = new Color(0x59, 0xC8, 0xFF);   // bright cyan-blue light
            core = new Color(0xDD, 0xF4, 0xFF);   // near-white cool core
        }
    }

    /** Render the piece into a transparent-background image. */
    public BufferedImage render(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Scale all drawing from a 28x28 design grid to any size.
        double s = size / 28.0;
        g.scale(s, s);

        // 1) Dark outline disc + silver rim
        g.setColor(rimDark);
        g.fillOval(0, 0, 28, 28);
        g.setColor(silver);
        g.fillOval(1, 1, 26, 26);

        // 2) Main hull disc (red or blue)
        g.setColor(hull);
        g.fillOval(3, 3, 22, 22);
        // small hull highlight, upper-left
        g.setColor(new Color(255, 255, 255, 60));
        g.fillOval(5, 5, 10, 10);

        // 3) Four silver arms (cross layout), rounded
        g.setColor(rimDark);
        g.fillRoundRect(10, 0, 8, 28, 5, 5);   // vertical
        g.fillRoundRect(0, 10, 28, 8, 5, 5);   // horizontal
        g.setColor(silver);
        g.fillRoundRect(11, 1, 6, 26, 4, 4);
        g.fillRoundRect(1, 11, 26, 6, 4, 4);
        // arm highlight stripe
        g.setColor(silverHi);
        g.fillRect(12, 2, 1, 24);
        g.fillRect(2, 12, 24, 1);

        // 4) Glowing tips at the ends of the arms
        g.setColor(glow);
        g.fillRect(12, 2, 4, 3);    // top
        g.fillRect(12, 23, 4, 3);   // bottom
        g.fillRect(2, 12, 3, 4);    // left
        g.fillRect(23, 12, 3, 4);   // right

        // 5) Small accent lights on diagonals
        g.fillOval(7, 7, 2, 2);
        g.fillOval(19, 7, 2, 2);
        g.fillOval(7, 19, 2, 2);
        g.fillOval(19, 19, 2, 2);

        // 6) Central hub: silver ring, glowing ring, bright core
        g.setColor(rimDark);
        g.fillOval(8, 8, 12, 12);
        g.setColor(silver);
        g.fillOval(9, 9, 10, 10);
        g.setColor(glow);
        g.fillOval(10, 10, 8, 8);
        g.setColor(core);
        g.fillOval(12, 12, 4, 4);

        g.dispose();
        return img;
    }
}
