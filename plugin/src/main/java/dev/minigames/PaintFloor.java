package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.*;

import java.util.*;

/** Everything you walk over turns your colour. Most floor at the end wins. */
final class PaintFloor extends Versus {
    private static final int F = 70, R = 15;
    private static final Material[] PAINT = {Material.RED_CONCRETE, Material.BLUE_CONCRETE};
    private final int[][] owner = new int[R * 2 + 1][R * 2 + 1]; // 0 nobody, otherwise side + 1

    PaintFloor(GameType t) { super(t); radius = R; killY = F - 5; }
    private int left() { return Math.max(10, type.opt("seconds")) - time; }

    @Override void build(Build b) { b.box(-R, F, -R, R, F, R, Material.WHITE_CONCRETE); }
    @Override Location spawn(int s) { return ring(s % 2, 2, 12, F + 1); }
    @Override void equip(Player p) { p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 2, false, false)); }
    @Override void onTick() {
        for (Player p : alive) {
            Location l = p.getLocation();
            if (l.getY() > F + 1.3) continue; // no painting in mid-air
            int x = l.getBlockX() - ox, z = l.getBlockZ();
            for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) paint(p, x + d[0], z + d[1]);
        }
    }
    private void paint(Player p, int x, int z) {
        if (Math.abs(x) > R || Math.abs(z) > R) return;
        int s = side(p), was = owner[x + R][z + R];
        if (was == s + 1) return;
        owner[x + R][z + R] = s + 1;
        addPoints(p, 1);
        if (was != 0 && other(p) != null) addPoints(other(p), -1);
        w.getBlockAt(ox + x, F, z).setType(PAINT[s], false);
    }
    @Override void onSecond() {
        if (left() <= 5) for (Player p : players) U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f);
        if (left() <= 0) winByPoints();
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(List.of("<white>Time left: <yellow>" + U.clock(left()), ""));
        for (Player o : players) l.add((side(o) == 0 ? "<red>" : "<blue>") + o.getName() + " <white>" + points(o) * 100 / (owner.length * owner.length) + "%");
        return l;
    }
}
