package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.util.*;

/** Shoot the floating targets before the other player does. */
final class TargetShoot extends Versus {
    private static final int F = 70;
    private final Set<Block> targets = new HashSet<>();

    TargetShoot(GameType t) { super(t); radius = 24; killY = F - 10; }
    @Override void build(Build b) {
        b.box(-7, F, 14, 7, F, 20, Material.SPRUCE_PLANKS);
        b.box(-7, F + 1, 14, 7, F + 1, 14, Material.SPRUCE_SLAB);
    }
    @Override Location spawn(int s) {
        Location l = at(s % 2 == 0 ? -2.5 : 3.5, F + 1, 17.5);
        l.setYaw(180);
        return l;
    }
    @Override void equip(Player p) {
        p.getInventory().setItem(0, U.unbreakable(U.ench(U.of(Material.BOW), Enchantment.INFINITY, 1)));
        p.getInventory().setItem(9, U.of(Material.ARROW));
    }
    @Override void onStart() {
        super.onStart();
        for (int i = 0; i < 3; i++) add();
    }
    private void add() {
        Block b;
        do b = w.getBlockAt(ox + U.RND.nextInt(27) - 13, F + U.RND.nextInt(13), U.RND.nextInt(22) - 18); while (!b.getType().isAir());
        b.setType(Material.TARGET, false);
        targets.add(b);
    }
    @Override void projectileHit(Player p, ProjectileHitEvent e) {
        Block b = e.getHitBlock();
        e.getEntity().remove();
        if (b == null || !targets.remove(b)) return;
        b.setType(Material.AIR, false);
        w.spawnParticle(Particle.FIREWORK, b.getLocation().add(.5, .5, .5), 20, .2, .2, .2, .1);
        add();
        point(p);
    }
}
