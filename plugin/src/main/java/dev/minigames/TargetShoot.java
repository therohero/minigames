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
        // a fairground booth; its roof starts behind the counter, so it is never in the way of a shot
        Scene s = new Scene(b);
        for (int x = -7; x <= 7; x++) for (int z = 14; z <= 20; z++) s.set(x, F, z, x == 0 ? Material.STRIPPED_DARK_OAK_WOOD : z % 2 == 0 ? Material.SPRUCE_PLANKS : Material.OAK_PLANKS);
        s.box(-3, F, 17, -2, F, 17, Material.RED_CONCRETE); s.box(3, F, 17, 4, F, 17, Material.BLUE_CONCRETE);
        for (int x = -7; x <= 7; x++) {
            s.slab(x, F + 1, 14, Material.SPRUCE_SLAB, false);
            s.set(x, F - 1, 14, x % 2 == 0 ? Material.RED_WOOL : Material.WHITE_WOOL);
            for (int z = 17; z <= 21; z++) s.set(x, F + 7 - Math.abs(z - 19) / 2, z, Math.floorMod(x, 4) < 2 ? Material.RED_WOOL : Material.WHITE_WOOL);
            for (int q = 1; q <= 5; q++) s.set(x, F + q, 21, x % 7 == 0 ? Material.SPRUCE_LOG : q == 1 ? Material.SPRUCE_PLANKS : q == 3 && x % 7 != 0 && x % 2 == 0 ? Material.BOOKSHELF : Material.STRIPPED_SPRUCE_WOOD);
            s.set(x, F, 21, Material.SPRUCE_PLANKS);
        }
        for (int x : new int[]{-7, 7}) { s.box(x, F + 1, 18, x, F + 6, 18, Material.SPRUCE_FENCE); s.set(x, F + 1, 20, Material.HAY_BLOCK); s.set(x, F + 1, 19, Material.HAY_BLOCK); s.set(x, F + 2, 20, Material.PUMPKIN); }
        for (int x : new int[]{-4, 0, 4}) s.hang(x, F + 6, 19, Material.LANTERN);
        for (int d = 1; d <= 4; d++) s.box(-7 + d, F - d, 14 + d / 2, 7 - d, F - d, 21 - d, d < 3 ? Material.DIRT : Material.STONE, d < 3 ? Material.ROOTED_DIRT : Material.ANDESITE);
        s.surround(Scene.Theme.MEADOW, radius + 1, F - 6, false, false);
        s.done();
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
