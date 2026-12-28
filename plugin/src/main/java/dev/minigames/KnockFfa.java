package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;

/** Nobody takes damage: knock the others off. Players jump down from a safe platform, and placed blocks vanish again. */
final class KnockFfa extends OldFfa {
    private static final int F = 70, SAFE = F + 14, ARROWS = 3;

    KnockFfa(GameType t) { super(t); radius = 30; killY = F - 14; maxY = F + 8; }

    @Override void build(Build b) {
        Scene s = new Scene(b);
        for (int d = 1; d <= 9; d++) s.disc(0, F - d, 0, 15.4 - d * d * .17, d < 3 ? Material.SANDSTONE : Material.STONE, d < 3 ? Material.SMOOTH_SANDSTONE : Material.ANDESITE);
        s.disc(0, F, 0, 15.4, Material.SMOOTH_SANDSTONE, Material.SMOOTH_SANDSTONE, Material.SANDSTONE);
        s.ring(0, F, 0, 14.3, 15.4, Material.ORANGE_TERRACOTTA);
        s.ring(0, F, 0, 5.4, 6.4, Material.CYAN_TERRACOTTA);
        s.disc(0, F, 0, 1.5, Material.CHISELED_SANDSTONE);
        for (int i = 0; i < 6; i++) { // low steps to fight on, and rocks that only blocks and pearls reach
            double a = Math.PI * i / 3;
            int x = (int) Math.round(10 * Math.cos(a)), z = (int) Math.round(10 * Math.sin(a));
            s.disc(x, F + 1, z, 1.5, Material.CUT_SANDSTONE);
            if (i % 2 == 0) s.set(x, F + 2, z, Material.CHISELED_SANDSTONE);
            a += Math.PI / 6;
            x = (int) Math.round(22 * Math.cos(a)); z = (int) Math.round(22 * Math.sin(a));
            int y = F + i % 3;
            for (int d = 0; d <= 4; d++) s.disc(x, y - d, z, 3.2 - d * .7, d == 0 ? Material.SAND : Material.SANDSTONE);
            s.chain(x, y - 4, z, 2, Material.LANTERN);
        }
        s.disc(0, SAFE, 0, 5.3, Material.LIME_STAINED_GLASS);
        s.ring(0, SAFE, 0, 4.3, 5.3, Material.LIME_CONCRETE);
        s.set(0, SAFE, 0, Material.SEA_LANTERN);
        for (int k = 0; k < 8; k++) {
            int along = (k / 4 * 2 - 1) * 15 + U.RND.nextInt(9) - 4, out = (k % 2 == 0 ? 1 : -1) * (radius + 7 + U.RND.nextInt(4)), y = F - 10 + U.RND.nextInt(14);
            s.islet(k % 4 < 2 ? along : out, y, k % 4 < 2 ? out : along, 3 + U.RND.nextDouble() * 2.5, Scene.Theme.DESERT);
        }
        s.done();
    }
    @Override Location spawn(int s) { return ring(s, max, 3, SAFE + 1); }
    @Override Location respawnAt(Player p) { return spawn(seat.get(p)); }

    @Override void equip(Player p) {
        p.getInventory().addItem(U.ench(U.of(Material.STICK), Enchantment.KNOCKBACK, 2), U.unbreakable(U.of(Material.FISHING_ROD)), U.unbreakable(U.ench(U.of(Material.BOW), Enchantment.PUNCH, 1)),
                U.of(Material.SANDSTONE, 32), U.of(Material.ENDER_PEARL));
        p.getInventory().setItem(8, U.of(Material.ARROW, ARROWS));
    }
    @Override void reward(Player k) {
        if (!k.getInventory().contains(Material.ENDER_PEARL, 2)) k.getInventory().addItem(U.of(Material.ENDER_PEARL));
        fill(k, Material.ARROW, ARROWS);
    }
    private static void fill(Player p, Material m, int to) {
        int n = p.getInventory().all(m).values().stream().mapToInt(ItemStack::getAmount).sum();
        if (n < to) p.getInventory().addItem(U.of(m, to - n));
    }
    @Override void onSecond() {
        for (Player p : alive) {
            fill(p, Material.SANDSTONE, 32);
            if (time % 6 == 0 && !p.getInventory().contains(Material.ARROW, ARROWS)) p.getInventory().addItem(U.of(Material.ARROW));
        }
        super.onSecond();
    }
    private static boolean safe(Player p) { return p.getY() > SAFE - 1; }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (a == null) return true;
        if (safe(v) || safe(a)) return false;
        e.setDamage(0);
        return true;
    }
    /** Pearls must not bring anyone back to safety. */
    @Override void projectileHit(Player p, ProjectileHitEvent e) {
        if (e.getEntity() instanceof EnderPearl && e.getEntity().getY() > SAFE - 2) { e.setCancelled(true); e.getEntity().remove(); }
    }
    @Override boolean placeOk(Player p, Block b) { return true; }
    @Override boolean breakOk(Player p, Block b) { return placed.contains(b); }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) { placed.remove(b); e.noDrops(); }
    @Override void placedBlock(Player p, Block b) {
        placed.add(b);
        U.later(60, () -> { if (placed.contains(b) && b.getType() == Material.SANDSTONE) b.setType(Material.RED_SANDSTONE, false); });
        U.later(100, () -> { if (placed.contains(b) && b.getType() == Material.RED_SANDSTONE && placed.remove(b)) b.setType(Material.AIR, false); });
    }
}
