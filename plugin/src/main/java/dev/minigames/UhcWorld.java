package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.generator.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import static org.bukkit.Material.*;

/** The world of SpeedUHC: normal terrain with far more ore, sugar cane and animals, and pieces of the Nether below the ground. Amounts are assumed. */
final class UhcWorld extends BlockPopulator {
    /** Veins per chunk on top of the vanilla ones, at every height. */
    private static final Map<Material, Integer> VEINS = Map.of(COAL_ORE, 8, IRON_ORE, 14, GOLD_ORE, 9, DIAMOND_ORE, 5, LAPIS_ORE, 4, REDSTONE_ORE, 3);

    @Override public void populate(WorldInfo info, Random rnd, int cx, int cz, LimitedRegion r) {
        int bx = cx << 4, bz = cz << 4, bottom = info.getMinHeight() + 5;
        VEINS.forEach((ore, n) -> {
            Material deep = Material.valueOf("DEEPSLATE_" + ore);
            for (int i = 0; i < n; i++) {
                int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16), top = r.getHighestBlockYAt(x, z);
                if (top <= bottom) continue;
                int y = bottom + rnd.nextInt(top - bottom);
                for (int k = ore == DIAMOND_ORE ? 4 : 6; k > 0; k--) {
                    if (r.isInRegion(x, y, z) && y > bottom) {
                        Material m = r.getType(x, y, z);
                        if (m == DEEPSLATE || m == TUFF) r.setType(x, y, z, deep);
                        else if (m == STONE || m == ANDESITE || m == DIORITE || m == GRANITE) r.setType(x, y, z, ore);
                    }
                    switch (rnd.nextInt(6)) { case 0 -> x++; case 1 -> x--; case 2 -> y++; case 3 -> y--; case 4 -> z++; default -> z--; }
                }
            }
        });
        for (int i = 0; i < 40; i++) {
            int x = bx + rnd.nextInt(16), z = bz + rnd.nextInt(16), y = r.getHighestBlockYAt(x, z);
            Material on = r.getType(x, y, z);
            if (on != GRASS_BLOCK && on != SAND && on != DIRT || !r.getType(x, y + 1, z).isAir()) continue;
            if (r.getType(x + 1, y, z) != WATER && r.getType(x - 1, y, z) != WATER && r.getType(x, y, z + 1) != WATER && r.getType(x, y, z - 1) != WATER) continue;
            for (int h = 1; h <= 2 + rnd.nextInt(2); h++) r.setType(x, y + h, z, SUGAR_CANE);
        }
        if (rnd.nextInt(7) == 0) {
            EntityType t = switch (rnd.nextInt(4)) { case 0 -> EntityType.COW; case 1 -> EntityType.SHEEP; case 2 -> EntityType.PIG; default -> EntityType.CHICKEN; };
            for (int i = 0; i < 3; i++) {
                int x = bx + 5 + rnd.nextInt(6), z = bz + 5 + rnd.nextInt(6), y = r.getHighestBlockYAt(x, z);
                if (r.getType(x, y, z) == GRASS_BLOCK && r.getType(x, y + 1, z).isAir()) r.spawnEntity(new Location(null, x + .5, y + 1, z + .5), t);
            }
        }
    }

    // ---- nether structures ----
    /** One for every Nether biome and a fortress: GommeHD had six. */
    private enum Kind {
        WASTES(NETHERRACK, NETHERRACK, GLOWSTONE), CRIMSON(CRIMSON_NYLIUM, NETHERRACK, SHROOMLIGHT), WARPED(WARPED_NYLIUM, NETHERRACK, SHROOMLIGHT),
        SOUL(SOUL_SOIL, BONE_BLOCK, GLOWSTONE), DELTA(BASALT, BLACKSTONE, MAGMA_BLOCK), FORTRESS(NETHER_BRICKS, NETHER_BRICKS, GLOWSTONE);
        final Material floor, wall, light;
        Kind(Material floor, Material wall, Material light) { this.floor = floor; this.wall = wall; this.light = light; }
    }
    private static final int R = 8, H = 5;

    /** Places n structures at random spots below the ground around ox, one after the other as their chunks load. */
    static void structures(World w, int ox, int n, int reach, BooleanSupplier stop) {
        if (n <= 0 || stop.getAsBoolean()) return;
        int x = ox - reach + U.RND.nextInt(reach * 2), z = -reach + U.RND.nextInt(reach * 2);
        List<CompletableFuture<Chunk>> l = new ArrayList<>();
        for (int cx = (x - R) >> 4; cx <= (x + R) >> 4; cx++) for (int cz = (z - R) >> 4; cz <= (z + R) >> 4; cz++) l.add(w.getChunkAtAsync(cx, cz));
        CompletableFuture.allOf(l.toArray(CompletableFuture[]::new)).thenRun(() -> {
            if (stop.getAsBoolean()) return;
            int top = Math.min(w.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR), 80) - H - 8, low = -30;
            place(w, x, low + U.RND.nextInt(Math.max(1, top - low)), z, Kind.values()[n % Kind.values().length]);
            U.later(2, () -> structures(w, ox, n - 1, reach, stop));
        });
    }
    private static void place(World w, int cx, int cy, int cz, Kind k) {
        for (int x = -R; x <= R; x++) for (int y = -H; y <= H; y++) for (int z = -R; z <= R; z++) {
            double d = Math.sqrt((x * x + z * z) / (double) (R * R) + y * y / (double) (H * H));
            if (d > 1) continue;
            Block b = w.getBlockAt(cx + x, cy + y, cz + z);
            if (b.getState(false) instanceof Container) continue;
            boolean floor = y == -2;
            Material m = floor ? k.floor : y < -2 || d > .8 ? k.wall : AIR;
            if (m != AIR && !floor) { double r = U.RND.nextDouble(); if (r < .09) m = NETHER_QUARTZ_ORE; else if (r < .13) m = k.light; }
            b.setType(m, false);
        }
        // a patch of nether wart
        for (int x = 1; x <= 3; x++) for (int z = -1; z <= 1; z++) {
            w.getBlockAt(cx + x, cy - 2, cz + z).setType(SOUL_SAND, false);
            Ageable wart = (Ageable) NETHER_WART.createBlockData();
            wart.setAge(1 + U.RND.nextInt(3));
            w.getBlockAt(cx + x, cy - 1, cz + z).setBlockData(wart, false);
        }
        Material stem = switch (k) { case CRIMSON -> CRIMSON_STEM; case WARPED -> WARPED_STEM; case SOUL -> BONE_BLOCK; case DELTA -> POLISHED_BASALT; case FORTRESS -> NETHER_BRICK_FENCE; default -> null; };
        if (stem != null) for (int[] o : new int[][]{{-1, 4}, {-2, -4}}) for (int y = -1; y <= 2; y++) w.getBlockAt(cx + o[0], cy + y, cz + o[1]).setType(stem, false);
        if (k == Kind.WASTES || k == Kind.DELTA) { // fire on the floor and a small basin of lava
            w.getBlockAt(cx + 5, cy - 2, cz + 3).setType(LAVA, false);
            for (int[] o : new int[][]{{5, -3}, {0, 5}, {-1, -5}}) { w.getBlockAt(cx + o[0], cy - 2, cz + o[1]).setType(NETHERRACK, false); w.getBlockAt(cx + o[0], cy - 1, cz + o[1]).setType(FIRE, false); }
        }
        for (int i = 0; i < 2; i++) { // two, as in the recording
            Block b = w.getBlockAt(cx - 4, cy - 1, cz - 1 + i * 2);
            b.setType(CHEST, false);
            Inventory inv = ((Chest) b.getState(false)).getBlockInventory();
            for (ItemStack s : loot()) { int slot; do slot = U.RND.nextInt(27); while (inv.getItem(slot) != null); inv.setItem(slot, s); }
        }
    }
    /**
     * Two chests in a recording of August 2023 held a golden apple, a gold ingot, 24 and 21 bottles, 11 and 15 slices of melon and a book each (Schutz II and I).
     * The splash potion instead of the book and netherite were announced. Blazes were removed, so rods are assumed to come from here.
     */
    static List<ItemStack> loot() {
        List<ItemStack> l = new ArrayList<>();
        if (U.RND.nextInt(3) > 0) {
            Object[][] books = {{Enchantment.PROTECTION, 1}, {Enchantment.PROTECTION, 1}, {Enchantment.PROTECTION, 2}, {Enchantment.PROTECTION, 2}, {Enchantment.SHARPNESS, 1}, {Enchantment.SHARPNESS, 2}, {Enchantment.POWER, 1}, {Enchantment.POWER, 2}, {Enchantment.PROJECTILE_PROTECTION, 2}, {Enchantment.FEATHER_FALLING, 2}, {Enchantment.UNBREAKING, 2}};
            Object[] pick = books[U.RND.nextInt(books.length)];
            ItemStack b = U.of(ENCHANTED_BOOK);
            b.editMeta(EnchantmentStorageMeta.class, m -> m.addStoredEnchant((Enchantment) pick[0], (Integer) pick[1], true));
            l.add(b);
        } else l.add(U.pot(SPLASH_POTION, List.of(PotionType.HEALING, PotionType.SWIFTNESS, PotionType.POISON, PotionType.SLOWNESS).get(U.RND.nextInt(4)), 1));
        l.add(U.of(GOLDEN_APPLE));
        l.add(U.of(GOLD_INGOT));
        l.add(U.of(EXPERIENCE_BOTTLE, 18 + U.RND.nextInt(10)));
        l.add(U.of(MELON_SLICE, 9 + U.RND.nextInt(8)));
        if (U.RND.nextInt(3) == 0) l.add(U.of(BLAZE_ROD, 1 + U.RND.nextInt(2)));
        if (U.RND.nextInt(6) == 0) { l.add(U.of(NETHERITE_INGOT)); l.add(U.of(NETHERITE_UPGRADE_SMITHING_TEMPLATE)); } // the template did not exist before 1.20
        return l;
    }
}
