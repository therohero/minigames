package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.*;

import java.util.*;
import java.util.function.Predicate;

import static org.bukkit.Material.*;

/** What makes SpeedUHC fast: smelted and doubled ores, falling trees, cooked meat and better tools. GommeHD never published the chances: those of apples and the experience are worked out from recordings of 2023 and 2024, the rest is assumed. */
final class UhcDrops {
    private static final NamespacedKey SHARPEN = new NamespacedKey("minigames", "uhc_sharpness"), POWER = new NamespacedKey("minigames", "uhc_power"), BOOKS = new NamespacedKey("minigames", "uhc_book");
    /** Per leaf. Two recorded inventories held 115 apples and 11 golden ones from about 850 logs, mostly dark oak with some four leaves per log. */
    private static final double APPLE = .036, GOLDEN_APPLE_CHANCE = .0035, WHEAT_CHANCE = .15;
    private static final int[][] NEAR = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** Drops that replace the vanilla ones, or null. */
    static List<ItemStack> of(Material m) {
        return switch (m) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> List.of(U.of(IRON_INGOT, 2));
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> List.of(U.of(GOLD_INGOT, 2));
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> List.of(U.of(COPPER_INGOT, 2));
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> List.of(U.of(DIAMOND, 2));
            case COAL_ORE, DEEPSLATE_COAL_ORE -> List.of(U.of(TORCH, 2));
            case SAND, RED_SAND -> List.of(U.of(GLASS, 2));
            case GRAVEL -> List.of(U.of(FLINT));
            default -> null;
        };
    }
    /** Worked out from the level bar in recordings: a diamond gives far more than everything else. */
    private static int xp(Material m) {
        return switch (kind(m)) {
            case "COAL_ORE", "IRON_ORE", "COPPER_ORE" -> 1;
            case "GOLD_ORE" -> 2;
            case "DIAMOND_ORE" -> 10 + U.RND.nextInt(7);
            default -> 0;
        };
    }
    private static String kind(Material m) { return m.name().replace("DEEPSLATE_", ""); }

    /** Handles a natural block that a player breaks. Everything goes straight into the inventory. Returns whether vanilla drops are replaced. */
    static boolean broke(Player p, Block b, boolean veins, Predicate<Block> natural) {
        Material m = b.getType();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (Tag.LOGS_THAT_BURN.isTagged(m)) return tree(p, b, natural);
        if (Tag.LEAVES.isTagged(m)) { fruit(p, 1); return false; }
        if (m == SHORT_GRASS || m == TALL_GRASS || m == FERN) { if (U.RND.nextDouble() < WHEAT_CHANCE) U.give(p, U.of(WHEAT)); return false; }
        if (m == SUGAR_CANE) { U.give(p, U.of(SUGAR_CANE)); return false; }
        boolean ore = m.name().endsWith("_ORE");
        if (ore && b.getDrops(tool, p).isEmpty()) return false; // wrong tool
        List<ItemStack> own = of(m);
        if (!ore) { if (own != null) give(p, own); return own != null; }
        for (Block o : veins && !m.name().contains("REDSTONE") && !m.name().contains("EMERALD") ? vein(b, natural) : List.of(b)) {
            give(p, own != null ? own : o.getDrops(tool, p));
            if (kind(m).equals("DIAMOND_ORE")) Feats.U_GEMS.add(p, 2);
            int xp = xp(m);
            if (xp > 0) p.giveExp(xp);
            if (!o.equals(b)) o.setType(AIR);
        }
        return true;
    }
    private static void give(Player p, Collection<ItemStack> l) { for (ItemStack i : l) U.give(p, i.clone()); }

    private static List<Block> vein(Block b, Predicate<Block> natural) {
        String kind = kind(b.getType());
        return around(b, 64, o -> kind(o.getType()).equals(kind) && natural.test(o));
    }
    /** Everything that touches b, corners included, and passes the test. */
    private static List<Block> around(Block b, int most, Predicate<Block> ok) {
        Set<Block> seen = new LinkedHashSet<>(List.of(b));
        Deque<Block> open = new ArrayDeque<>(seen);
        while (!open.isEmpty() && seen.size() < most) {
            Block c = open.poll();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                Block o = c.getRelative(x, y, z);
                if (seen.size() < most && !seen.contains(o) && ok.test(o)) { seen.add(o); open.add(o); }
            }
        }
        return List.copyOf(seen);
    }

    /** The whole tree comes down as oak, and its leaves drop apples. Logs without leaves are part of a building. */
    private static boolean tree(Player p, Block b, Predicate<Block> natural) {
        List<Block> logs = around(b, 256, o -> Tag.LOGS_THAT_BURN.isTagged(o.getType()) && natural.test(o));
        Map<Block, Integer> leaves = new LinkedHashMap<>();
        Deque<Block> open = new ArrayDeque<>(logs);
        while (!open.isEmpty()) {
            Block c = open.poll();
            int d = leaves.getOrDefault(c, 0) + 1;
            if (d > 6) continue;
            for (int[] n : NEAR) {
                Block o = c.getRelative(n[0], n[1], n[2]);
                // a smaller distance than ours means that another tree holds this leaf
                if (leaves.containsKey(o) || !(o.getBlockData() instanceof Leaves l) || l.isPersistent() || l.getDistance() < d || !natural.test(o)) continue;
                leaves.put(o, d);
                open.add(o);
            }
        }
        if (leaves.size() < 5) return false;
        for (Block o : logs) if (!o.equals(b)) o.setType(AIR);
        for (Block o : leaves.keySet()) o.setType(AIR);
        U.give(p, U.of(OAK_LOG, Math.min(64, logs.size())));
        if (logs.size() > 64) for (int n = logs.size() - 64; n > 0; n -= 64) U.give(p, U.of(OAK_LOG, Math.min(64, n)));
        fruit(p, Math.min(120, leaves.size())); // giant trees would drop far too much
        Feats.U_TREES.add(p, 1);
        return true;
    }
    private static void fruit(Player p, int leaves) {
        int red = 0, gold = 0;
        for (int i = 0; i < leaves; i++) { double r = U.RND.nextDouble(); if (r < GOLDEN_APPLE_CHANCE) gold++; else if (r < GOLDEN_APPLE_CHANCE + APPLE) red++; }
        if (red > 0) U.give(p, U.of(Material.APPLE, red));
        if (gold > 0) { U.give(p, U.of(GOLDEN_APPLE, gold)); Feats.U_APPLES.add(p, gold); }
    }

    static void mob(EntityDeathEvent e) {
        List<ItemStack> l = e.getDrops();
        if (e.getEntity() instanceof Ageable a && !a.isAdult() && !(a instanceof Zombie)) return;
        int n = 1 + U.RND.nextInt(3), some = 1 + U.RND.nextInt(2);
        switch (e.getEntityType()) {
            case COW, MOOSHROOM, PIG, HORSE, DONKEY, LLAMA, GOAT -> { l.clear(); l.add(U.of(COOKED_BEEF, n)); l.add(U.of(LEATHER, some)); }
            case SHEEP -> { l.clear(); l.add(U.of(COOKED_BEEF, n)); l.add(U.of(LEATHER, some)); l.add(U.of(STRING, some)); }
            case RABBIT -> { l.clear(); l.add(U.of(COOKED_BEEF)); l.add(U.of(LEATHER)); }
            case CHICKEN -> { l.clear(); l.add(U.of(COOKED_CHICKEN)); l.add(U.of(FEATHER, some)); l.add(U.of(ARROW, n)); }
            case CREEPER -> l.add(U.of(TNT));
            case ZOMBIE, ZOMBIE_VILLAGER, HUSK, DROWNED -> {
                l.removeIf(i -> i.getType() == ROTTEN_FLESH);
                if (U.RND.nextDouble() < .5) l.add(switch (U.RND.nextInt(8)) { case 0, 1, 2 -> U.of(IRON_INGOT); case 3, 4 -> U.of(GOLD_INGOT); case 5 -> U.of(GOLDEN_APPLE); default -> U.of(CARROT, 2); });
            }
            default -> {}
        }
    }

    /** Wooden tools come out as iron ones. */
    static ItemStack tool(ItemStack r) {
        Material m = switch (r.getType()) { case WOODEN_PICKAXE -> IRON_PICKAXE; case WOODEN_AXE -> IRON_AXE; case WOODEN_SHOVEL -> IRON_SHOVEL; case WOODEN_HOE -> IRON_HOE; default -> null; };
        return m == null ? r : U.ench(U.of(m), Enchantment.EFFICIENCY, 1, Enchantment.UNBREAKING, 1);
    }

    // ---- a diamond sword or bow alone in the crafting grid gets its first enchantment for one level ----
    static void register() {
        recipe(SHARPEN, DIAMOND_SWORD, Enchantment.SHARPNESS);
        recipe(POWER, BOW, Enchantment.POWER);
        Bukkit.removeRecipe(BOOKS);
        Bukkit.addRecipe(new ShapelessRecipe(BOOKS, U.of(BOOK)).addIngredient(2, ENCHANTED_BOOK)); // two enchanted books make a plain one
    }
    private static void recipe(NamespacedKey k, Material m, Enchantment e) {
        Bukkit.removeRecipe(k);
        Bukkit.addRecipe(new ShapelessRecipe(k, U.ench(U.of(m), e, 1)).addIngredient(m));
    }
    static boolean isSharpening(Recipe r) { return r instanceof ShapelessRecipe s && (s.getKey().equals(SHARPEN) || s.getKey().equals(POWER)); }
    /** Recipes that exist only in SpeedUHC. */
    static boolean isOwn(Recipe r) { return isSharpening(r) || r instanceof ShapelessRecipe s && s.getKey().equals(BOOKS); }
    static ItemStack sharpened(ItemStack[] grid) {
        for (ItemStack i : grid) if (i != null && !i.isEmpty()) {
            Enchantment e = i.getType() == BOW ? Enchantment.POWER : Enchantment.SHARPNESS;
            return i.containsEnchantment(e) ? null : U.ench(i.asOne(), e, 1);
        }
        return null;
    }

    private UhcDrops() {}
}
