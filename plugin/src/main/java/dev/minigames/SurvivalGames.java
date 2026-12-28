package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Ladder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.function.Supplier;

import static org.bukkit.Material.*;

/** Survival Games with 1.8 combat: run from the middle, search chests, and be the last one alive. */
final class SurvivalGames extends Game {
    private static final int F = 70, R = 56, RING = 15, END = 14;
    private record Pad(int x, int z, int y) {}
    /** x, y, z and tier; tier 2 is in the middle and on the towers. */
    private final List<int[]> chests = new ArrayList<>();
    private final List<Pad> pads = new ArrayList<>();

    SurvivalGames(GameType t) { super(t); oldPvp = true; oldRods = true; hunger = true; dropsOnDeath = true; frozenStart = true; radius = R; }

    // ---- map ----
    /** Hills that are flat in the middle and level out towards the border. */
    private static double hill(Scene s, int x, int z) {
        double out = Math.clamp((Math.hypot(x, z) - 20) / 14, 0, 1), edge = Math.clamp((R - Math.max(Math.abs(x), Math.abs(z))) / 10., 0, 1);
        return s.noise(x, z, 15, 30) * 8 * out * edge;
    }
    private int ground(Scene s, int x, int z) {
        double h = hill(s, x, z);
        for (Pad p : pads) { // level ground for a building, which runs out into the hills
            double d = Math.hypot(x - p.x, z - p.z);
            if (d < 13) h += (p.y - F - h) * Math.clamp((13 - d) / 6, 0, 1);
        }
        return F + (int) Math.round(h);
    }
    private static Scene.Theme theme(Scene s, int x, int z) {
        double a = x + s.noise(x, z, 6, 31) * 8 - 4, c = z + s.noise(x, z, 6, 32) * 8 - 4;
        return a < 0 ? c < 0 ? Scene.Theme.MEADOW : Scene.Theme.SNOW : c < 0 ? Scene.Theme.BIRCH : Scene.Theme.DESERT;
    }
    @Override void build(Build b) {
        Scene s = new Scene(b);
        for (int i = 0; i < 12; i++) { // eight around the middle, four in the corners
            double a = Math.PI * (i < 8 ? i + .5 : (i - 8) * 2 + 1) / 4, d = i < 8 ? 35 : 58;
            int x = (int) Math.round(d * Math.cos(a)), z = (int) Math.round(d * Math.sin(a));
            pads.add(new Pad(x, z, F + (int) Math.round(hill(s, x, z))));
        }
        int[][] ground = new int[2 * R + 1][2 * R + 1];
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            int h = ground[x + R][z + R] = ground(s, x, z);
            double d = Math.hypot(x, z);
            Scene.Theme t = theme(s, x, z);
            boolean path = d > RING + 1.5 && d < 46 && Math.min(Math.abs(x), Math.abs(z)) < 2;
            for (int y = F - 3; y < h; y++) s.set(x, y, z, y > h - 3 ? Scene.any(t.under) : Scene.any(t.core));
            s.set(x, h, z, d < RING + 1.5 ? (d < 7 ? Scene.any(STONE_BRICKS, STONE_BRICKS, CRACKED_STONE_BRICKS) : Math.abs(d - 10.5) < .6 ? POLISHED_ANDESITE : Scene.any(GRASS_BLOCK, GRASS_BLOCK, COARSE_DIRT)) : path ? Scene.any(GRAVEL, COARSE_DIRT, COBBLESTONE) : Scene.any(t.top));
        }
        middle(s);
        for (int i = 0; i < pads.size(); i++) {
            Pad p = pads.get(i);
            Scene.Theme t = theme(s, p.x, p.z);
            int y = p.y + 1;
            if (i % 2 == 0) {
                s.hut(p.x - 3, y, p.z - 2, t);
                s.set(p.x, y, p.z + 2, AIR); s.set(p.x, y + 1, p.z + 2, AIR); // a way in
                chest(s, p.x - 2, y, p.z - 1, 1); chest(s, p.x + 2, y, p.z - 1, 1);
                s.set(p.x - 2, y, p.z + 1, CRAFTING_TABLE);
            } else {
                int h = 6;
                s.tower(p.x, y, p.z, h, t);
                for (int q = 0; q <= h; q++) { Ladder l = (Ladder) LADDER.createBlockData(); l.setFacing(BlockFace.NORTH); s.set(p.x + 2, y + q, p.z + 1, l); }
                chest(s, p.x - 2, y + h + 1, p.z, 2);
                chest(s, p.x, y, p.z, 1);
            }
        }
        List<int[]> used = new ArrayList<>();
        for (int i = 0; i < 700 && used.size() < 78; i++) { // chests in the open first, then trees and rocks
            int x = U.RND.nextInt(2 * R - 7) - R + 4, z = U.RND.nextInt(2 * R - 7) - R + 4;
            if (Math.hypot(x, z) < 23 || Math.min(Math.abs(x), Math.abs(z)) < 4 || pads.stream().anyMatch(p -> Math.hypot(p.x - x, p.z - z) < 9) || used.stream().anyMatch(o -> Math.hypot(o[0] - x, o[1] - z) < 5)) continue;
            int y = ground[x + R][z + R] + 1;
            Scene.Theme t = theme(s, x, z);
            if (used.size() < 20) chest(s, x, y, z, 1);
            else switch (U.RND.nextInt(8)) {
                case 0 -> s.rock(x, y, z, 1.6, t.core);
                case 1 -> s.lamp(x, y, z, t);
                default -> s.tree(x, y, z, t);
            }
            used.add(new int[]{x, z});
        }
        for (int[] c : chests) { s.set(c[0], c[1], c[2], CHEST); if (c[3] == 1 && pads.stream().noneMatch(p -> Math.hypot(p.x - c[0], p.z - c[2]) < 9)) for (int q = 1; q < 3; q++) s.set(c[0], c[1] + q, c[2], AIR); } // whatever grew over them
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            Scene.Theme t = theme(s, x, z);
            int px = x, pz = z;
            if (Math.hypot(x, z) > RING + 2 && Math.min(Math.abs(x), Math.abs(z)) > 2 && Scene.chance(t.dry() ? .05 : .3) && pads.stream().noneMatch(p -> Math.hypot(p.x - px, p.z - pz) < 7)) s.free(x, ground[x + R][z + R] + 1, z, Scene.any(t.flora));
        }
        s.surround(Scene.Theme.PINES, R, F, false);
        s.done();
    }
    /** The cornucopia: a pavilion with the best chests. */
    private void middle(Scene s) {
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-5, 5}) { s.box(x, F + 1, z, x, F + 5, z, STONE_BRICKS); s.set(x, F + 1, z, CHISELED_STONE_BRICKS); s.hang(x - Integer.signum(x), F + 5, z, LANTERN); }
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            int d = Math.max(Math.abs(x), Math.abs(z));
            if (d > 4) s.slab(x, F + 6, z, STONE_BRICK_SLAB, false); else if (d > 2) s.slab(x, F + 6, z, STONE_BRICK_SLAB, true); else if (d == 2) s.set(x, F + 7, z, GOLD_BLOCK);
        }
        s.box(-1, F + 1, -1, 1, F + 1, 1, GOLD_BLOCK);
        s.set(0, F + 2, 0, OCHRE_FROGLIGHT);
        for (int[] c : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) chest(s, c[0], F + 1, c[1], 2);
        for (int i = -1; i <= 1; i += 2) s.set(i * 5, F + 1, 0, CRAFTING_TABLE);
        for (int i = 0; i < max; i++) { Location l = ring(i, max, RING, F); s.set(l.getBlockX() - ox, F, l.getBlockZ(), SMOOTH_STONE); }
    }
    private void chest(Scene s, int x, int y, int z, int tier) { s.set(x, y, z, CHEST); chests.add(new int[]{x, y, z, tier}); }
    @Override Location spawn(int s) { return ring(s, max, RING, F + 1); }

    // ---- match ----
    @Override void onStart() {
        fillChests();
        pvp = grace() <= 0;
        if (!pvp) say("<green><bold>PvP is off for " + grace() + " seconds.</bold> <gray>Search the chests!");
    }
    private int grace() { return type.opt("graceSeconds"); }
    private static boolean soon(int left) { return left == 30 || left == 10 || left > 0 && left <= 5; }
    @Override void onSecond() {
        if (!pvp) {
            int left = grace() - time;
            if (left <= 0) {
                pvp = true;
                say("<red><bold>PvP is now on!");
                for (Player p : players) { U.title(p, "<red><bold>PvP ON", "<gray>Fight!", 1200); U.sound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f); }
            } else if (soon(left)) say("<yellow>PvP turns on in <white>" + left + "s");
        }
        if (time == type.opt("refillSeconds")) {
            fillChests();
            say("<gold><bold>All chests have been refilled!");
            players.forEach(p -> U.sound(p, Sound.BLOCK_CHEST_OPEN, 1));
        }
        int close = type.opt("shrinkSeconds");
        if (soon(close - time)) say("<red>The border closes in <white>" + (close - time) + "s");
        if (time == close) say("<red><bold>Deathmatch! The border is closing on the middle.");
        if (time > close) shrink(END, (R - END) / 90.);
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        int refill = type.opt("refillSeconds") - time, close = type.opt("shrinkSeconds") - time;
        if (!pvp) l.add("<white>PvP in: <green>" + U.clock(grace() - time));
        if (refill > 0) l.add("<white>Refill: <green>" + U.clock(refill));
        l.add(close > 0 ? "<white>Deathmatch: <green>" + U.clock(close) : "<red>Deathmatch");
        return l;
    }

    // ---- loot ----
    private record Drop(int weight, Supplier<ItemStack> item) {}
    private static Drop d(int weight, Material... m) { return new Drop(weight, () -> U.of(Scene.any(m))); }
    private static Drop d(int weight, Material m, int from, int to) { return new Drop(weight, () -> U.of(m, from + U.RND.nextInt(to - from + 1))); }
    private static final List<Drop> COMMON = List.of(
            d(8, WOODEN_SWORD, WOODEN_AXE, STONE_AXE), d(6, STONE_SWORD), d(5, FISHING_ROD), d(5, BOW), d(8, ARROW, 3, 7), d(12, LEATHER_HELMET, LEATHER_CHESTPLATE, LEATHER_LEGGINGS, LEATHER_BOOTS),
            d(8, GOLDEN_HELMET, GOLDEN_CHESTPLATE, GOLDEN_LEGGINGS, GOLDEN_BOOTS), d(7, CHAINMAIL_HELMET, CHAINMAIL_CHESTPLATE, CHAINMAIL_LEGGINGS, CHAINMAIL_BOOTS),
            d(8, BREAD, 1, 3), d(6, APPLE, 1, 3), d(6, COOKED_BEEF, 1, 2), d(4, PUMPKIN_PIE, 1, 2), d(5, SNOWBALL, 4, 8), d(5, EGG, 4, 8), d(6, STICK, 1, 2), d(4, IRON_INGOT), d(4, GOLD_INGOT, 2, 4));
    private static final List<Drop> RARE = List.of(
            d(8, STONE_SWORD), d(6, IRON_SWORD), d(6, IRON_AXE), d(12, IRON_HELMET, IRON_CHESTPLATE, IRON_LEGGINGS, IRON_BOOTS), d(8, CHAINMAIL_HELMET, CHAINMAIL_CHESTPLATE, CHAINMAIL_LEGGINGS, CHAINMAIL_BOOTS),
            d(6, BOW), d(8, ARROW, 6, 12), d(5, FISHING_ROD), d(6, GOLDEN_APPLE), d(3, ENDER_PEARL), d(4, DIAMOND), d(6, IRON_INGOT, 1, 2), d(4, STICK, 1, 2), d(7, COOKED_BEEF, 2, 4),
            new Drop(4, () -> U.pot(SPLASH_POTION, PotionType.HEALING, 1)), new Drop(4, () -> U.pot(POTION, PotionType.SWIFTNESS, 1)));
    private static ItemStack roll(List<Drop> table) {
        int r = U.RND.nextInt(table.stream().mapToInt(Drop::weight).sum());
        for (Drop d : table) if ((r -= d.weight) < 0) return d.item.get();
        throw new IllegalStateException();
    }
    private void fillChests() {
        for (int[] c : chests) {
            if (!(at(c[0], c[1], c[2]).getBlock().getState() instanceof Chest box)) continue;
            Inventory inv = box.getBlockInventory();
            inv.clear();
            for (int n = 4 + U.RND.nextInt(3); n > 0; n--) {
                int slot; do slot = U.RND.nextInt(27); while (inv.getItem(slot) != null);
                inv.setItem(slot, roll(c[3] == 2 ? RARE : COMMON));
            }
        }
    }
}
