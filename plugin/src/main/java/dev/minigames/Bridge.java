package dev.minigames;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.*;

/** Two bases joined by a thin bridge. Jump into the other team's goal to score. */
final class Bridge extends Game {
    private static final int F = 84, BASE = 26;
    private final int[] score = new int[2];
    private long lockedUntil;

    Bridge(GameType t) { super(t); oldPvp = true; fallDamage = false; radius = 42; killY = 62; maxY = F + 9; }
    @Override boolean hasTeams() { return true; }
    @Override NamedTextColor color(int t) { return t == 0 ? NamedTextColor.RED : NamedTextColor.BLUE; }

    @Override void build(Build b) {
        Scene d = new Scene(b);
        for (int s = -1; s <= 1; s += 2) {
            Material c = s < 0 ? Material.RED_TERRACOTTA : Material.BLUE_TERRACOTTA;
            b.box(s * BASE, F - 5, -7, s * (BASE + 14), F, 7, c);
            for (int x = 0; x <= 14; x++) for (int z = -7; z <= 7; z++) // team colours around a white court
                b.set(s * (BASE + x), F, z, Math.abs(z) == 7 || x % 14 == 0 ? c : Math.abs(z) < 4 && x > 4 && x < 12 ? (s < 0 ? Material.PINK_TERRACOTTA : Material.LIGHT_BLUE_TERRACOTTA) : x < 5 && z == 0 ? c : Material.WHITE_TERRACOTTA);
            // goal pit, open to the void
            b.box(s * (BASE + 6), F - 5, -2, s * (BASE + 10), F, 2, Material.AIR);
            b.box(s * (BASE + 6), F - 6, -2, s * (BASE + 10), F - 6, 2, s < 0 ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS);
            b.box(s, F - 3, 0, s * (BASE - 1), F, 0, c);
            for (int x = 4; x < BASE; x += 5) b.box(s * x, F - 2, 0, s * x, F - 1, 0, s < 0 ? Material.PINK_TERRACOTTA : Material.LIGHT_BLUE_TERRACOTTA);
            base(d, s);
        }
        b.box(0, F - 3, 0, 0, F, 0, Material.WHITE_TERRACOTTA);
        for (int i = 0; i < 6; i++) { // each half of the sky has its own rocks
            int x = 8 + i % 3 * 16, z = (i < 3 ? -1 : 1) * (48 + U.RND.nextInt(6)), y = F - 12 + U.RND.nextInt(14);
            d.islet(-x, y, z, 3.5 + U.RND.nextDouble() * 2.5, Scene.Theme.CHERRY);
            d.islet(x, y, -z, 3.5 + U.RND.nextDouble() * 2.5, Scene.Theme.SNOW);
        }
        d.done();
    }
    /** Decorates a base: a tapered keel, a lit back wall with a banner of its colour and glowing corners of the goal. */
    private static void base(Scene d, int s) {
        boolean red = s < 0;
        Material c = red ? Material.RED_TERRACOTTA : Material.BLUE_TERRACOTTA, bright = red ? Material.RED_CONCRETE : Material.BLUE_CONCRETE, glass = red ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS;
        for (int q = 1; q <= 6; q++) for (int x = q; x <= 14 - q; x++) for (int z = q - 7; z <= 7 - q; z++) if (Math.abs(x - 8) > 2 || Math.abs(z) > 2) d.set(s * (BASE + x), F - 5 - q, z, q < 3 ? c : Scene.any(Material.STONE, Material.ANDESITE, Material.COBBLESTONE));
        for (int x : new int[]{3, 11}) for (int z : new int[]{-5, 5}) d.chain(s * (BASE + x), F - 7, z, 3, Material.LANTERN);
        int back = s * (BASE + 15);
        for (int z = -7; z <= 7; z++) {
            int h = 6 - Math.abs(z) / 2;
            for (int q = -4; q <= h; q++) d.set(back, F + q, z, Math.abs(z) == 7 || z == 0 && q > 0 ? Material.QUARTZ_PILLAR : q == h ? Material.SMOOTH_QUARTZ : Math.abs(z) < 4 && q > 1 && q < h - 1 ? bright : c);
            d.slab(back, F + h + 1, z, Material.SMOOTH_QUARTZ_SLAB, false);
        }
        for (int z : new int[]{-5, 5}) d.set(back, F + 3, z, Material.SEA_LANTERN);
        for (int x = 5; x <= 11; x += 6) for (int z = -3; z <= 3; z += 6) d.set(s * (BASE + x), F, z, Material.SEA_LANTERN);
        for (int x : new int[]{6, 13}) for (int z : new int[]{-8, 8}) { // lamps beside the platform
            d.box(s * (BASE + x), F - 2, z, s * (BASE + x), F, z, Material.POLISHED_DEEPSLATE);
            d.set(s * (BASE + x), F + 1, z, Material.POLISHED_DEEPSLATE_WALL); d.set(s * (BASE + x), F + 2, z, glass); d.set(s * (BASE + x), F + 3, z, Material.SEA_LANTERN); d.slab(s * (BASE + x), F + 4, z, Material.POLISHED_DEEPSLATE_SLAB, false);
        }
    }
    @Override Location spawn(int s) {
        int sign = s % 2 == 0 ? -1 : 1;
        return facing(sign * (BASE + 12.5) + .5, F + 1, (s / 2 % 4) * 2 - 3 + .5);
    }
    @Override void onStart() {
        // rebalance: seats can be uneven after people left while waiting
        int i = 0;
        for (Player p : players) { seat.put(p, i); team.put(p, i % 2); i++; }
        lock();
    }
    private void lock() {
        lockedUntil = System.currentTimeMillis() + 3000;
        players.forEach(this::respawn);
        for (Player p : players) U.title(p, "<red>" + score[0] + " <gray>- <blue>" + score[1], "<yellow>Go in 3 seconds", 2000);
    }
    private void respawn(Player p) {
        U.reset(p, GameMode.SURVIVAL);
        U.attr(p, org.bukkit.attribute.Attribute.ATTACK_SPEED, 1024);
        p.teleport(spawn(seat.get(p)));
        boolean red = team.get(p) == 0;
        var inv = p.getInventory();
        inv.addItem(U.unbreakable(U.of(Material.IRON_SWORD)), U.unbreakable(U.of(Material.BOW)), U.unbreakable(U.ench(U.of(Material.DIAMOND_PICKAXE), Enchantment.EFFICIENCY, 2)),
                U.of(red ? Material.RED_TERRACOTTA : Material.BLUE_TERRACOTTA, 64), U.of(red ? Material.RED_TERRACOTTA : Material.BLUE_TERRACOTTA, 64), U.of(Material.GOLDEN_APPLE, 8));
        inv.setItem(8, U.of(Material.ARROW));
        inv.setChestplate(dyed(Material.LEATHER_CHESTPLATE, red));
        inv.setLeggings(dyed(Material.LEATHER_LEGGINGS, red));
        inv.setBoots(dyed(Material.LEATHER_BOOTS, red));
        p.updateInventory();
    }
    static ItemStack dyed(Material m, boolean red) {
        ItemStack i = U.unbreakable(new ItemStack(m));
        i.editMeta(LeatherArmorMeta.class, x -> x.setColor(red ? Color.RED : Color.BLUE));
        return i;
    }
    @Override void move(Player p, PlayerMoveEvent e) {
        if (System.currentTimeMillis() < lockedUntil) {
            if (e.hasChangedBlock()) e.setTo(e.getFrom().setDirection(e.getTo().getDirection()));
            return;
        }
        double x = p.getX() - ox, z = p.getZ();
        if (p.getY() > F - 3.5 || p.getY() < F - 8 || Math.abs(z - .5) > 3 || Math.abs(x) < BASE + 5.5 || Math.abs(x) > BASE + 11.5) return;
        int goalOf = x < 0 ? 0 : 1, t = team.get(p);
        if (goalOf == t) { respawn(p); return; }
        score[t]++;
        say(name(p) + " <yellow>scored! <red>" + score[0] + " <gray>- <blue>" + score[1]);
        if (score[t] >= type.opt("goals")) win(players.stream().filter(o -> team.get(o) == t).toList());
        else lock();
    }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        if (killer != null) say(name(p) + " <gray>was killed by " + name(killer));
        respawn(p);
    }
    @Override void onSecond() {
        if (time % 4 == 0) for (Player p : alive) if (!p.getInventory().contains(Material.ARROW)) p.getInventory().addItem(U.of(Material.ARROW));
        if (time >= 900) win(score[0] == score[1] ? List.of() : players.stream().filter(p -> team.get(p) == (score[0] > score[1] ? 0 : 1)).toList());
    }
    private boolean nearBase(Block b) { return Math.abs(b.getX() - ox) > BASE + 4; }
    @Override boolean placeOk(Player p, Block b) { return !nearBase(b); }
    @Override boolean breakOk(Player p, Block b) { return !nearBase(b) && b.getType().name().endsWith("_TERRACOTTA"); }
    @Override List<String> lines(Player p) {
        return List.of("<red>Red: <white>" + score[0] + "/" + type.opt("goals"), "<blue>Blue: <white>" + score[1] + "/" + type.opt("goals"), "<white>Kills: <green>" + kills.getOrDefault(p, 0));
    }
}
