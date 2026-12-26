package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;

/** Trap the other colour between yours to flip it. Most discs at the end wins. */
final class Reversi extends Turns {
    private static final Material[] DISC = {Material.BLACK_CONCRETE, Material.WHITE_CONCRETE};
    private final int[][] cell = new int[8][8];

    Reversi(GameType t) { super(t, 8, 8, 2, Material.GREEN_TERRACOTTA, Material.LIME_CONCRETE); }

    @Override void reset() {
        for (int[] c : cell) Arrays.fill(c, 0);
        put(3, 3, 0); put(4, 4, 0); put(3, 4, 1); put(4, 3, 1);
    }
    private void put(int c, int r, int side) { cell[c][r] = side + 1; paint(c, r, DISC[side]); }

    private List<int[]> flips(int c, int r, int side) {
        List<int[]> out = new ArrayList<>();
        if (cell[c][r] != 0) return out;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
            if (dx == 0 && dy == 0) continue;
            List<int[]> run = new ArrayList<>();
            int x = c + dx, y = r + dy;
            for (; inside(x, y) && cell[x][y] == 2 - side; x += dx, y += dy) run.add(new int[]{x, y});
            if (inside(x, y) && cell[x][y] == side + 1) out.addAll(run);
        }
        return out;
    }
    private boolean canMove(int side) {
        for (int c = 0; c < 8; c++) for (int r = 0; r < 8; r++) if (!flips(c, r, side).isEmpty()) return true;
        return false;
    }
    private int count(int side) { return (int) Arrays.stream(cell).flatMapToInt(Arrays::stream).filter(v -> v == side + 1).count(); }

    @Override void play(int c, int r) {
        List<int[]> f = flips(c, r, turn);
        if (f.isEmpty()) { current().sendActionBar(U.t("<red>You must trap at least one disc.")); return; }
        put(c, r, turn);
        for (int[] at : f) put(at[0], at[1], turn);
        for (Player p : players) U.sound(p, Sound.BLOCK_STONE_PLACE, 1f);
        next();
    }
    @Override void next() {
        if (canMove(1 - turn)) { super.next(); return; }
        if (canMove(turn)) { say("<gray>No move possible, " + current().getName() + " goes again."); announce(); return; }
        int a = count(0), b = count(1);
        say("<yellow>Black " + a + " <gray>- <white>White " + b);
        win(a == b ? List.of() : List.of(players.get(Math.min(a > b ? 0 : 1, players.size() - 1))));
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        for (Player o : players) l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <gray>(" + (side(o) == 0 ? "black" : "white") + ") <green>" + count(side(o)));
        l.add("");
        l.add("<white>Turn: <yellow>" + current().getName());
        return l;
    }
}
