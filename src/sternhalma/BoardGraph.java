package sternhalma;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Sternhalma board as a graph: 121 holes on a triangular lattice, stored
 * as cube coordinates (x, y, z) with x + y + z = 0. Two holes are adjacent
 * when their coordinates differ by one of the six unit directions below.
 *
 * The graph carries all game logic; screen geometry is a separate concern
 * handled by {@link Layout}. The holes form a central hexagon (61 holes)
 * plus six tip triangles (10 holes each); tips do not share holes with the
 * hexagon, so 61 + 6*10 = 121.
 */
public final class BoardGraph {

    public static final int HOLE_COUNT = 121;
    public static final int TIP_COUNT = 6;
    public static final int TIP_SIZE = 10;

    private static final int[][] DIRECTIONS = {
        { 1, -1,  0}, { 1,  0, -1}, { 0,  1, -1},
        {-1,  1,  0}, {-1,  0,  1}, { 0, -1,  1}
    };

    /** One tip triangle in cube coordinates; the other five are 60-degree rotations of it. */
    private static final int[][] BASE_TIP = {
        { 5, -4, -1}, { 5, -3, -2}, { 5, -2, -3}, { 5, -1, -4},
        { 6, -4, -2}, { 6, -3, -3}, { 6, -2, -4},
        { 7, -4, -3}, { 7, -3, -4},
        { 8, -4, -4}
    };

    private final int[][] holes;
    private final int[][] neighbors;
    private final int[][] tips;
    private final Map<String, Integer> idByCoord;

    public BoardGraph() {
        List<int[]> holeList = new ArrayList<int[]>();
        Map<String, Integer> ids = new HashMap<String, Integer>();

        // Central hexagon: max(|x|, |y|, |z|) <= 4  ->  61 holes.
        for (int x = -4; x <= 4; x++) {
            for (int y = -4; y <= 4; y++) {
                int z = -x - y;
                if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) <= 4) {
                    ids.put(coordKey(x, y, z), holeList.size());
                    holeList.add(new int[] {x, y, z});
                }
            }
        }

        int[][] tipCells = BASE_TIP;
        this.tips = new int[TIP_COUNT][];
        for (int t = 0; t < TIP_COUNT; t++) {
            int[] tipHoles = new int[TIP_SIZE];
            for (int i = 0; i < TIP_SIZE; i++) {
                int[] c = tipCells[i];
                Integer id = ids.get(coordKey(c[0], c[1], c[2]));
                if (id == null) {
                    id = holeList.size();
                    ids.put(coordKey(c[0], c[1], c[2]), id);
                    holeList.add(new int[] {c[0], c[1], c[2]});
                }
                tipHoles[i] = id;
            }
            tips[t] = tipHoles;
            tipCells = rotate60(tipCells);
        }

        if (holeList.size() != HOLE_COUNT) {
            throw new IllegalStateException(
                "expected " + HOLE_COUNT + " holes, got " + holeList.size());
        }
        this.holes = holeList.toArray(new int[HOLE_COUNT][]);
        this.idByCoord = ids;
        this.neighbors = buildNeighbors();
        checkInvariants();
    }

    private int[][] buildNeighbors() {
        int[][] result = new int[HOLE_COUNT][];
        for (int i = 0; i < HOLE_COUNT; i++) {
            int[] c = holes[i];
            int[] found = new int[DIRECTIONS.length];
            int count = 0;
            for (int[] d : DIRECTIONS) {
                Integer n = idByCoord.get(coordKey(c[0] + d[0], c[1] + d[1], c[2] + d[2]));
                if (n != null) {
                    found[count++] = n;
                }
            }
            result[i] = Arrays.copyOf(found, count);
        }
        return result;
    }

    /** Fails fast on a malformed board: tips disjoint, adjacency symmetric. */
    private void checkInvariants() {
        for (int t = 0; t < TIP_COUNT; t++) {
            if (tips[t].length != TIP_SIZE) {
                throw new IllegalStateException("bad tip size at " + t);
            }
            for (int u = t + 1; u < TIP_COUNT; u++) {
                for (int a : tips[t]) {
                    for (int b : tips[u]) {
                        if (a == b) {
                            throw new IllegalStateException("tips " + t + "/" + u + " overlap");
                        }
                    }
                }
            }
        }
        for (int i = 0; i < HOLE_COUNT; i++) {
            int degree = neighbors[i].length;
            if (degree < 2 || degree > 6) {
                throw new IllegalStateException("bad degree " + degree + " at hole " + i);
            }
            for (int j : neighbors[i]) {
                boolean back = false;
                for (int k : neighbors[j]) {
                    back |= (k == i);
                }
                if (!back) {
                    throw new IllegalStateException("asymmetric adjacency " + i + "/" + j);
                }
            }
        }
    }

    public int holeCount() {
        return HOLE_COUNT;
    }

    /** Cube coordinates of the hole; the array must not be modified. */
    public int[] coords(int hole) {
        return holes[hole];
    }

    /** Adjacent hole ids; the array must not be modified. */
    public int[] neighbors(int hole) {
        return neighbors[hole];
    }

    /** Hole ids of one tip triangle; the array must not be modified. */
    public int[] tip(int index) {
        return tips[index];
    }

    /** Hole id of the given coordinate, or -1 when off board. */
    public int holeAt(int x, int y, int z) {
        Integer id = idByCoord.get(coordKey(x, y, z));
        return id == null ? -1 : id;
    }

    private static String coordKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    /** 60-degree rotation: (x, y, z) -> (-z, -x, -y). */
    private static int[][] rotate60(int[][] cells) {
        int[][] out = new int[cells.length][];
        for (int i = 0; i < cells.length; i++) {
            out[i] = new int[] {-cells[i][2], -cells[i][0], -cells[i][1]};
        }
        return out;
    }
}