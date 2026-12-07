package sternhalma;

/**
 * Maps board-graph holes to screen pixels. Positions are computed once, at
 * construction, from the same cube coordinates as {@link BoardGraph}, so the
 * rendered board can never drift from the logic graph.
 *
 * The lattice is oriented with one tip pointing straight up (tip 0), matching
 * the classic two-player layout: blue starts there, red on the opposite tip.
 */
public final class Layout {

    /** Pixel distance between two adjacent holes. */
    public static final int SPACING = 34;

    private static final int MARGIN = SPACING;
    private static final int STATUS_BAR = 28;
    /** Height of the strip reserved below the board for computer banter
     *  bubbles, so speech never occludes the board. */
    private static final int BANTER_STRIP = 64;

    private static final double COS30 = 0.8660254037844386;

    private final int[] px;
    private final int[] py;
    private final int width;
    private final int height;

    public Layout(BoardGraph board) {
        int n = board.holeCount();
        double[] fx = new double[n];
        double[] fy = new double[n];
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;

        // Lattice basis e1 = (1,-1,0), e2 = (1,0,-1) gives cell = (a+b, -a, -b),
        // i.e. a = -y, b = -z. Screen basis chosen so e1+e2 points straight up.
        for (int i = 0; i < n; i++) {
            int[] c = board.coords(i);
            int a = -c[1];
            int b = -c[2];
            fx[i] = SPACING * 0.5 * (b - a);
            fy[i] = -SPACING * COS30 * (a + b);
            if (fx[i] < minX) minX = fx[i];
            if (fx[i] > maxX) maxX = fx[i];
            if (fy[i] < minY) minY = fy[i];
            if (fy[i] > maxY) maxY = fy[i];
        }

        px = new int[n];
        py = new int[n];
        for (int i = 0; i < n; i++) {
            px[i] = MARGIN + (int) Math.round(fx[i] - minX);
            py[i] = MARGIN + STATUS_BAR + (int) Math.round(fy[i] - minY);
        }
        width = (int) Math.round(maxX - minX) + 2 * MARGIN;
        height = (int) Math.round(maxY - minY) + 2 * MARGIN + STATUS_BAR
            + BANTER_STRIP;
    }

    public int x(int hole) {
        return px[hole];
    }

    public int y(int hole) {
        return py[hole];
    }

    public int statusBarHeight() {
        return STATUS_BAR;
    }

    /** Height of the banter strip reserved below the board. */
    public int banterStripHeight() {
        return BANTER_STRIP;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Index of the tip triangle pointing straight up (the smallest y). */
    public int tipIndexAtTop(BoardGraph board) {
        int best = -1;
        int bestY = Integer.MAX_VALUE;
        for (int t = 0; t < BoardGraph.TIP_COUNT; t++) {
            for (int h : board.tip(t)) {
                if (py[h] < bestY) {
                    bestY = py[h];
                    best = t;
                }
            }
        }
        return best;
    }
}