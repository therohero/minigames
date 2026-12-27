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

    @Override void build(Build b) { // a studio: the floor is the canvas, everything else is around it
        b.box(-R, F, -R, R, F, R, Material.WHITE_CONCRETE);
        Scene s = new Scene(b);
        s.surround(Scene.Theme.MEADOW, R + 3, F, false, false);
        String[] c = {"RED", "ORANGE", "YELLOW", "LIME", "LIGHT_BLUE", "BLUE", "PURPLE", "PINK"};
        for (int d = 1; d <= 4; d++) s.frame(R + d, F, d == 1 ? Material.STRIPPED_DARK_OAK_WOOD : d == 4 ? Material.DARK_OAK_PLANKS : Material.SPRUCE_PLANKS);
        for (int side = 0; side < 4; side++) for (int i = 0; i < 4; i++) {
            int a = -12 + i * 8, x = side < 2 ? a : (side == 2 ? 1 : -1) * (R + 3), z = side >= 2 ? a : (side == 0 ? 1 : -1) * (R + 3), k = (i + side * 2) % 8;
            if ((i + side) % 2 == 0) { // a pot of paint, some of it spilled
                s.box(x, F + 1, z, x, F + 2, z, Material.valueOf(c[k] + "_CONCRETE")); s.set(x, F + 3, z, Material.valueOf(c[k] + "_CARPET"));
                for (int q = 0; q < 6; q++) { int px = x + Scene.r(5) - 2, pz = z + Scene.r(3) - 1; if (Math.max(Math.abs(px), Math.abs(pz)) > R + 1 && Math.max(Math.abs(px), Math.abs(pz)) < R + 5) s.set(px, F, pz, Material.valueOf(c[k] + "_CONCRETE")); }
            } else for (int q = 0; q < 4; q++) for (int e = -1; e <= 1; e++) s.set(side < 2 ? x + e : x, F + 1 + q, side < 2 ? z : z + e, q == 0 ? (e == 0 ? Material.AIR : Material.SPRUCE_FENCE) : q == 2 && e == 0 ? Material.valueOf(c[(k + 3) % 8] + "_GLAZED_TERRACOTTA") : Material.valueOf(c[(k + q + e + 8) % 8] + "_WOOL")); // a picture on an easel
        }
        for (int x : new int[]{-R - 4, R + 4}) for (int z : new int[]{-R - 4, R + 4}) { s.box(x, F + 1, z, x, F + 4, z, Material.STRIPPED_DARK_OAK_LOG); s.set(x, F + 5, z, Material.SHROOMLIGHT); s.slab(x, F + 6, z, Material.DARK_OAK_SLAB, false); }
        s.done();
    }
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
