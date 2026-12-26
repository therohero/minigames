package dev.minigames;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Free for all with instant respawns: One in the Chamber, or Gun Game when gun is set. */
final class ArenaFfa extends Game {
    private static final int F = 70;
    /** Gun Game weapons from best to worst. Armour only starts to go once the stick is reached. */
    private static final Material[] LADDER = {Material.NETHERITE_SWORD, Material.NETHERITE_AXE, Material.DIAMOND_SWORD, Material.DIAMOND_AXE, Material.DIAMOND_SPEAR, Material.TRIDENT,
            Material.IRON_SWORD, Material.IRON_AXE, Material.IRON_SPEAR, Material.BOW, Material.CROSSBOW, Material.COPPER_SWORD, Material.COPPER_AXE, Material.STONE_SWORD, Material.STONE_AXE, Material.STONE_SPEAR,
            Material.GOLDEN_SWORD, Material.GOLDEN_AXE, Material.WOODEN_SWORD, Material.WOODEN_AXE, Material.WOODEN_SHOVEL, Material.STICK};
    /** Boots, leggings, chestplate, helmet, best first; null is no armour. */
    private static final Material[][] ARMOR = {
            {Material.IRON_BOOTS, Material.LEATHER_BOOTS, null}, {Material.IRON_LEGGINGS, Material.LEATHER_LEGGINGS, null},
            {Material.IRON_CHESTPLATE, Material.LEATHER_CHESTPLATE, null}, {Material.IRON_HELMET, Material.LEATHER_HELMET, null}};
    /** 22 weapons, then 8 armour steps: the last kill is made with a stick and no armour. */
    private static final int GUN_KILLS = LADDER.length + 8;
    private final boolean gun;
    ArenaFfa(GameType t, boolean gun) { super(t); this.gun = gun; radius = 24; fallDamage = false; itemDrops = false; killY = F - 5; }
    private int goal() { return gun ? GUN_KILLS : Math.max(1, type.opt("killsToWin")); }

    @Override void build(Build b) {
        b.box(-24, F, -24, 24, F, 24, Material.SMOOTH_SANDSTONE);
        for (int i = 0; i < 26; i++) {
            int x = U.RND.nextInt(42) - 21, z = U.RND.nextInt(42) - 21, h = 2 + U.RND.nextInt(3);
            if (Math.abs(Math.hypot(x, z) - 18) < 3) continue;
            b.box(x, F + 1, z, x + (i % 2 == 0 ? 3 : 0), F + h, z + (i % 2 == 0 ? 0 : 3), i % 3 == 0 ? Material.CUT_RED_SANDSTONE : Material.CHISELED_SANDSTONE);
        }
        b.box(-3, F + 1, -3, 3, F + 2, 3, Material.CUT_SANDSTONE);
        b.box(-4, F + 1, -1, -4, F + 1, 1, Material.CUT_SANDSTONE);
        b.box(4, F + 1, -1, 4, F + 1, 1, Material.CUT_SANDSTONE);
    }
    @Override Location spawn(int s) { return ring(s, max, 18, F + 1); }
    @Override void onStart() { players.forEach(this::equip); }

    private void equip(Player p) {
        p.setItemOnCursor(null);
        p.getInventory().clear();
        if (gun) {
            int level = kills.getOrDefault(p, 0), lost = Math.max(0, level - LADDER.length + 1);
            Material m = LADDER[Math.min(LADDER.length - 1, level)];
            for (Trident t : w.getEntitiesByClass(Trident.class)) if (t.getShooter() == p) t.remove(); // or it would fly back later
            ItemStack weapon = U.unbreakable(new ItemStack(m));
            p.getInventory().setItem(0, m == Material.TRIDENT ? U.ench(weapon, Enchantment.LOYALTY, 3) : weapon);
            if (m == Material.BOW || m == Material.CROSSBOW) p.getInventory().setItem(9, new ItemStack(Material.ARROW, 64));
            ItemStack[] armor = new ItemStack[4];
            for (int i = 0; i < 4; i++) { // every piece turns to leather first, then they disappear one by one
                Material a = ARMOR[i][lost / 4 + (i < lost % 4 ? 1 : 0)];
                if (a != null) armor[i] = U.unbreakable(new ItemStack(a));
            }
            p.getInventory().setArmorContents(armor);
        } else p.getInventory().addItem(U.unbreakable(new ItemStack(Material.STONE_SWORD)), U.unbreakable(new ItemStack(Material.BOW)), new ItemStack(Material.ARROW));
        p.updateInventory(); // clients can miss armour that is cleared and set in one tick
    }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (!gun && a != null && e instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof AbstractArrow arrow) { e.setDamage(1000); arrow.remove(); }
        // A plain stick does 1 damage, which armour and healing would cancel out
        if (gun && a != null && e.getDamageSource().getDirectEntity() == a && a.getInventory().getItemInMainHand().getType() == Material.STICK) e.setDamage(e.getDamage() * 4);
        return true;
    }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        say(killer == null ? "<white>" + p.getName() + " <gray>died." : "<white>" + killer.getName() + " <gray>killed <white>" + p.getName());
        if (killer != null && killer != p) {
            if (kills.get(killer) >= goal()) { win(List.of(killer)); return; }
            killer.setHealth(20);
            if (gun) equip(killer); else killer.getInventory().addItem(new ItemStack(Material.ARROW));
        }
        Location best = null; // spawn as far from the others as possible
        double far = -1;
        for (int i = 0; i < 12; i++) {
            Location l = ring(i, 12, 18, F + 1);
            double d = alive.stream().filter(o -> o != p).mapToDouble(o -> o.getLocation().distanceSquared(l)).min().orElse(1);
            if (d > far) { far = d; best = l; }
        }
        U.reset(p, GameMode.SURVIVAL);
        p.teleport(best);
        p.setNoDamageTicks(30);
        equip(p);
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        l.add("<white>First to <green>" + goal());
        alive.stream().sorted(Comparator.comparingInt(o -> -kills.getOrDefault(o, 0))).limit(8).forEach(o -> l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <green>" + kills.getOrDefault(o, 0)));
        return l;
    }
}
