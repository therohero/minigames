package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;

/** Get enough in a row: Connect Four (with gravity), Tic Tac Toe and Gomoku. */
final class LineBoard extends Turns {
    private static final Material[] PIECE = {Material.RED_CONCRETE, Material.YELLOW_CONCRETE};
    private final int need;
    private final boolean gravity;
    private final int[][] cell; // 0 empty, otherwise side + 1

    LineBoard(GameType t, int cols, int rows, int size, int need, boolean gravity, Material frame) {
        super(t, cols, rows, size, frame, Material.LIGHT_GRAY_CONCRETE);
        this.need = need; this.gravity = gravity;
        cell = new int[cols][rows];
    }
    @Override void reset() { for (int[] c : cell) Arrays.fill(c, 0); }
    @Override void play(int c, int r) {
        if (gravity) { r = 0; while (r < rows && cell[c][r] != 0) r++; }
        if (r >= rows || cell[c][r] != 0) { current().sendActionBar(U.t("<red>That spot is taken.")); return; }
        cell[c][r] = turn + 1;
        paint(c, r, PIECE[turn]);
        for (Player p : players) U.sound(p, Sound.BLOCK_STONE_PLACE, 1f);
        List<int[]> line = line(c, r);
        if (line != null) {
            for (int[] at : line) paint(at[0], at[1], Material.SEA_LANTERN);
            roundOver(current());
        } else if (Arrays.stream(cell).flatMapToInt(Arrays::stream).allMatch(v -> v != 0)) roundOver(null);
        else next();
    }
    /** The winning line through this cell, or null. */
    private List<int[]> line(int c, int r) {
        for (int[] d : new int[][]{{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
            List<int[]> l = new ArrayList<>(List.of(new int[]{c, r}));
            for (int s = -1; s <= 1; s += 2)
                for (int x = c + s * d[0], y = r + s * d[1]; inside(x, y) && cell[x][y] == cell[c][r]; x += s * d[0], y += s * d[1]) l.add(new int[]{x, y});
            if (l.size() >= need) return l;
        }
        return null;
    }
}
