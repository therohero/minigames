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
        Material[] top = {Material.SAND, Material.RED_SAND, Material.GRAVEL};
        for (int l = 0; l < Math.max(1, type.opt("layers")); l++) {
            b.disc(0, TOP - l * GAP - 1, 0, 23, Material.TNT);
            b.disc(0, TOP - l * GAP, 0, 23, top[l % 3]);
        }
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
