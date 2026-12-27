package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.*;

/** Every block you touch disappears shortly after. */
final class TntRun extends Game {
    private static final int TOP = 100, GAP = 10;
    private final Set<Block> falling = new HashSet<>();
    TntRun(GameType t) { super(t); fallDamage = false; pvp = false; radius = 27; killY = TOP - Math.max(1, t.opt("layers")) * GAP; maxY = 115; }
    @Override void build(Build b) {
        Material[] top = {Material.SAND, Material.RED_SAND, Material.GRAVEL}, inlay = {Material.ORANGE_TERRACOTTA, Material.WHITE_TERRACOTTA, Material.ANDESITE};
        Scene s = new Scene(b);
        for (int l = 0; l < Math.max(1, type.opt("layers")); l++) {
            b.disc(0, TOP - l * GAP - 1, 0, 23, Material.TNT);
            for (int x = -23; x <= 23; x++) for (int z = -23; z <= 23; z++) { // a big target, a spiral or a checkerboard
                double d = Math.hypot(x, z);
                if (d > 23) continue;
                boolean line = d > 22 || switch (l % 3) { case 0 -> (int) d % 6 == 5; case 1 -> Math.floorMod((int) Math.floor(d / 2 + Math.atan2(z, x) * 3 / Math.PI), 6) == 0; default -> Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0; };
                s.set(x, TOP - l * GAP, z, line ? inlay[l % 3] : top[l % 3]);
            }
        }
        // a quarry around it, outside the border
        s.surround(Scene.Theme.BADLANDS, radius + 1, TOP + 1, true);
        for (int i = 0; i < 6; i++) { // cranes that hold a load of TNT over the edge
            double a = Math.PI * (i + .5) / 3;
            int x = (int) Math.round(33 * Math.cos(a)), z = (int) Math.round(33 * Math.sin(a)), n = (int) Math.round(29 * Math.cos(a)), k = (int) Math.round(29 * Math.sin(a));
            s.box(x, TOP - 2, z, x, TOP + 12, z, Material.STRIPPED_SPRUCE_LOG);
            for (int q = 0; q <= 8; q++) s.set(x + (n - x) * q / 8, TOP + 12, z + (k - z) * q / 8, Material.SPRUCE_PLANKS);
            s.box(n, TOP + 8, k, n, TOP + 11, k, Material.IRON_CHAIN);
            s.box(n, TOP + 6, k, n, TOP + 7, k, Material.TNT); s.set(x, TOP + 13, z, Material.LANTERN);
        }
        s.done();
    }
    @Override Location spawn(int s) { return ring(s, max, 14, TOP + 1); }
    @Override void onStart() { say("<yellow>Run! The floor starts falling in 3 seconds."); }
    @Override void onTick() {
        if (time < 3) return;
        for (Player p : alive) {
            Location l = p.getLocation();
            // check the corners of the hitbox, so standing on an edge is not safe
            for (double dx : new double[]{-.3, .3}) for (double dz : new double[]{-.3, .3}) {
                Block b = l.clone().add(dx, -.2, dz).getBlock();
                if (b.getType().isAir() || !falling.add(b)) continue;
                U.later(8, () -> { b.setType(Material.AIR, false); b.getRelative(0, -1, 0).setType(Material.AIR, false); falling.remove(b); });
            }
        }
    }
}
