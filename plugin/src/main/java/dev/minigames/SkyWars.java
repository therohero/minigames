package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.function.Supplier;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/** Island SkyWars in the GommeHD style: glass cages, starter kits, 1.21 combat, chest refills and a strong middle. */
final class SkyWars extends Game {
    private static final int TOP = 70, ISLAND_CHESTS = 3;
    record SkyKit(String name, Material icon, int price, String desc, Supplier<ItemStack[]> items) {}
    static final List<SkyKit> KITS = List.of(
            new SkyKit("Builder", BRICKS, 0, "64 bricks and a pickaxe", () -> new ItemStack[]{of(BRICKS, 64), of(IRON_PICKAXE)}),
            new SkyKit("Knight", STONE_SWORD, 0, "Stone sword and chain chestplate", () -> new ItemStack[]{of(STONE_SWORD), of(CHAINMAIL_CHESTPLATE)}),
            new SkyKit("Archer", BOW, 150, "Bow and 12 arrows", () -> new ItemStack[]{of(BOW), of(ARROW, 12)}),
            new SkyKit("Pyro", LAVA_BUCKET, 200, "Lava, flint and steel, 4 TNT", () -> new ItemStack[]{of(LAVA_BUCKET), of(FLINT_AND_STEEL), of(TNT, 4)}),
            new SkyKit("Fisher", FISHING_ROD, 200, "Fishing rod and 8 snowballs", () -> new ItemStack[]{of(FISHING_ROD), of(SNOWBALL, 8)}),
            new SkyKit("Healer", SPLASH_POTION, 300, "3 healing potions", () -> new ItemStack[]{pot(SPLASH_POTION, PotionType.STRONG_HEALING, 1), pot(SPLASH_POTION, PotionType.STRONG_HEALING, 1), pot(SPLASH_POTION, PotionType.STRONG_HEALING, 1)}),
            new SkyKit("Spider", COBWEB, 300, "8 cobwebs and a stone axe", () -> new ItemStack[]{of(COBWEB, 8), of(STONE_AXE)}),
            new SkyKit("Enderman", ENDER_PEARL, 500, "1 ender pearl", () -> new ItemStack[]{of(ENDER_PEARL)}));

    private final List<int[]> chests = new ArrayList<>(); // x, y, z, tier
    private final Map<Player, SkyKit> chosen = new HashMap<>();
    private final double ringR;

    SkyWars(GameType t) {
        super(t);
        frozenStart = true; dropsOnDeath = true; hunger = true; // 1.21 combat: attack cooldown, sweeping and shields
        ringR = Math.max(38, max * 24 / (2 * Math.PI));
        radius = (int) ringR + 18;
        killY = 40; maxY = 110;
    }

    @Override void build(Build b) {
        for (int i = 0; i < max; i++) {
            Location l = ring(i, max, ringR, 0);
            int x = l.getBlockX() - ox, z = l.getBlockZ();
            b.island(x, TOP, z, 6, 6, GRASS_BLOCK, DIRT, STONE);
            for (int o = 0; o < 4; o++) b.set(x - 2 + U.RND.nextInt(5), TOP - 3, z - 2 + U.RND.nextInt(5), o == 0 ? DIAMOND_ORE : IRON_ORE);
            b.tree(x + 3, TOP + 1, z + 3, OAK_LOG, OAK_LEAVES);
            chest(b, x - 4, TOP + 1, z, 1);
            chest(b, x, TOP + 1, z - 4, 1);
            chest(b, x - 3, TOP + 1, z + 3, 1);
            // cage above the island
            b.box(x - 1, TOP + 9, z - 1, x + 1, TOP + 13, z + 1, GLASS);
            b.box(x, TOP + 10, z, x, TOP + 12, z, AIR);
        }
        b.island(0, TOP, 0, 15, 9, GRASS_BLOCK, DIRT, STONE);
        b.disc(0, TOP, 0, 6, STONE_BRICKS, MOSSY_STONE_BRICKS, CRACKED_STONE_BRICKS);
        b.box(-3, TOP + 1, -3, 3, TOP + 1, 3, STONE_BRICKS);
        b.set(0, TOP + 2, 0, ENCHANTING_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 3, TOP + 2, s * 3, s * 3, TOP + 5, s * 3, STONE_BRICKS);
            b.box(s * 3, TOP + 2, -s * 3, s * 3, TOP + 5, -s * 3, STONE_BRICKS);
            chest(b, s * 2, TOP + 2, 0, 2);
            chest(b, 0, TOP + 2, s * 2, 2);
            chest(b, s * 9, TOP + 1, s * 5, 2);
            chest(b, -s * 9, TOP + 1, s * 5, 2);
            b.tree(s * 8, TOP + 1, -s * 9, SPRUCE_LOG, SPRUCE_LEAVES);
        }
        b.set(4, TOP + 1, 5, ANVIL);
    }
    private void chest(Build b, int x, int y, int z, int tier) { b.set(x, y, z, CHEST); chests.add(new int[]{x, y, z, tier}); }

    @Override Location spawn(int s) { return ring(s, max, ringR, TOP + 10); }

    @Override void onWait(Player p) { p.getInventory().setItem(0, item(CHEST, 1, "<gold>Choose a kit <gray>(right-click)")); }
    @Override void interact(PlayerInteractEvent e) {
        if (state.ordinal() < State.RUNNING.ordinal() && e.getAction() != Action.PHYSICAL && e.getPlayer().getInventory().getItemInMainHand().getType() == CHEST) { e.setCancelled(true); kitMenu(e.getPlayer()); }
    }
    private void kitMenu(Player p) {
        Stats st = Main.get().stats;
        Menu m = new Menu("SkyWars kits - " + st.get(p.getUniqueId(), "coins") + " coins", 1);
        for (int i = 0; i < KITS.size(); i++) {
            SkyKit k = KITS.get(i);
            boolean own = k.price == 0 || st.has(p, "sw." + k.name);
            m.set(i, item(k.icon, 1, (own ? "<green>" : "<red>") + k.name, k.desc, own ? "<yellow>Click to select" : "<gold>Buy for " + k.price + " coins"), c -> {
                if (!own) {
                    if (st.get(p.getUniqueId(), "coins") < k.price) { msg(p, "<red>You need " + k.price + " coins."); return; }
                    st.add(p, "coins", -k.price);
                    st.unlock(p, "sw." + k.name);
                }
                chosen.put(p, k);
                msg(p, "<green>Kit: <white>" + k.name);
                p.closeInventory();
            });
        }
        m.open(p);
    }

    @Override void onStart() {
        fillChests();
        for (Player p : players) {
            Location l = spawn(seat.get(p));
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 3; y++) for (int z = -1; z <= 1; z++) l.clone().add(x, y, z).getBlock().setType(AIR);
            p.setNoDamageTicks(100);
            give(p, chosen.getOrDefault(p, KITS.get(0)).items.get());
        }
        fallDamage = false;
        U.later(100, () -> fallDamage = true);
    }

    @Override void onSecond() {
        int refill = Math.max(30, type.opt("refillSeconds"));
        if (time % refill == 0) { fillChests(); say("<gold><bold>All chests have been refilled!"); players.forEach(p -> sound(p, Sound.BLOCK_CHEST_OPEN, 1)); }
        if (time == type.opt("shrinkSeconds")) say("<red><bold>Deathmatch! The border is closing.");
        if (time > type.opt("shrinkSeconds")) shrink(12, .5);
    }

    /** Each island's loot is decided as a whole and then spread over its chests, so every start is playable. */
    private void fillChests() {
        List<int[]> middle = chests.stream().filter(c -> c[3] == 2).toList(), outer = chests.stream().filter(c -> c[3] == 1).toList();
        for (int i = 0; i < outer.size(); i += ISLAND_CHESTS) spread(outer.subList(i, i + ISLAND_CHESTS), islandLoot());
        spread(middle, middleLoot(middle.size()));
    }
    private void spread(List<int[]> to, List<ItemStack> loot) {
        List<org.bukkit.inventory.Inventory> invs = new ArrayList<>();
        for (int[] c : to) if (at(c[0], c[1], c[2]).getBlock().getState() instanceof Chest ch) { ch.getBlockInventory().clear(); invs.add(ch.getBlockInventory()); }
        if (invs.isEmpty()) return;
        Collections.shuffle(loot, U.RND);
        for (int i = 0; i < loot.size(); i++) {
            var inv = invs.get(i % invs.size());
            if (inv.firstEmpty() < 0) continue;
            int s; do s = U.RND.nextInt(27); while (inv.getItem(s) != null);
            inv.setItem(s, loot.get(i));
        }
    }

    // GommeHD does not publish its drop table. The split follows what its forum describes: weak islands, and a middle
    // with diamond armour, diamonds, healing, golden apples and cobwebs. The exact chances and amounts are ours.
    private static final String[] ARMOR = {"_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"};
    private static Material pick(Material... m) { return m[U.RND.nextInt(m.length)]; }
    private static boolean chance(int percent) { return U.RND.nextInt(100) < percent; }
    private static int amount(int from, int to) { return from + U.RND.nextInt(to - from + 1); }
    private static ItemStack blocks() { return of(pick(OAK_PLANKS, COBBLESTONE, STONE, BRICKS), amount(24, 48)); }

    /** Loot of one start island: a weapon, one piece for every armour slot, blocks, food, a tool and some extras. */
    static List<ItemStack> islandLoot() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < ISLAND_CHESTS; i++) l.add(blocks());
        ItemStack sword = of(pick(STONE_SWORD, STONE_SWORD, IRON_SWORD));
        l.add(chance(25) ? ench(sword, SHARPNESS, 1) : sword);
        for (String slot : ARMOR) {
            String mat = chance(6) ? "DIAMOND" : new String[]{"LEATHER", "GOLDEN", "CHAINMAIL", "CHAINMAIL", "IRON", "IRON"}[U.RND.nextInt(6)];
            ItemStack a = of(Material.valueOf(mat + slot));
            l.add(chance(20) ? ench(a, PROTECTION, 1) : a);
        }
        l.add(of(pick(COOKED_BEEF, COOKED_CHICKEN, BREAD), amount(4, 8)));
        l.add(of(pick(STONE_PICKAXE, IRON_PICKAXE)));
        l.add(of(pick(STONE_AXE, IRON_AXE)));
        for (int i = 0; i < 6; i++) islandExtra(l);
        return l;
    }
    private static void islandExtra(List<ItemStack> l) {
        switch (U.RND.nextInt(12)) {
            case 0 -> { l.add(of(BOW)); l.add(of(ARROW, amount(6, 12))); }
            case 1, 2 -> l.add(of(pick(SNOWBALL, EGG), amount(8, 16)));
            case 3 -> l.add(of(pick(WATER_BUCKET, LAVA_BUCKET)));
            case 4 -> l.add(of(FISHING_ROD));
            case 5 -> l.add(of(SHIELD));
            case 6 -> { l.add(of(TNT, amount(2, 4))); l.add(of(FLINT_AND_STEEL)); }
            case 7 -> l.add(of(WIND_CHARGE, amount(2, 4)));
            case 8 -> { l.add(of(IRON_INGOT, amount(3, 7))); l.add(of(STICK, 4)); }
            case 9 -> { l.add(of(EXPERIENCE_BOTTLE, amount(8, 16))); l.add(of(LAPIS_LAZULI, amount(3, 6))); }
            case 10 -> l.add(pot(SPLASH_POTION, pick2(PotionType.SWIFTNESS, PotionType.HEALING), 1));
            default -> l.add(chance(40) ? of(GOLDEN_APPLE) : of(COBWEB, 2));
        }
    }

    /** Loot of the whole middle: per chest one piece of good armour, plus weapons, healing and utility. */
    static List<ItemStack> middleLoot(int chests) {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < chests; i++) {
            ItemStack a = of(Material.valueOf((chance(65) ? "DIAMOND" : "IRON") + ARMOR[i % 4]));
            l.add(chance(50) || a.getType().name().startsWith("IRON") ? ench(a, PROTECTION, amount(1, 2)) : a);
            if (i % 2 == 0) l.add(ench(of(pick(DIAMOND_SWORD, DIAMOND_SWORD, IRON_SWORD, DIAMOND_AXE)), SHARPNESS, amount(1, 2)));
            else l.add(blocks());
            for (int k = 0; k < 4; k++) middleExtra(l);
        }
        return l;
    }
    private static void middleExtra(List<ItemStack> l) {
        switch (U.RND.nextInt(14)) {
            case 0, 1 -> l.add(of(GOLDEN_APPLE, amount(1, 3)));
            case 2, 3 -> l.add(pot(SPLASH_POTION, PotionType.STRONG_HEALING, 1));
            case 4 -> l.add(of(DIAMOND, amount(2, 5)));
            case 5 -> l.add(of(COBWEB, amount(3, 6)));
            case 6, 7 -> l.add(of(ENDER_PEARL, amount(1, 2)));
            case 8 -> { l.add(ench(of(BOW), POWER, amount(1, 2))); l.add(of(ARROW, amount(12, 20))); }
            case 9 -> l.add(of(WIND_CHARGE, amount(4, 8)));
            case 10 -> { l.add(of(EXPERIENCE_BOTTLE, amount(16, 32))); l.add(of(LAPIS_LAZULI, amount(6, 12))); }
            case 11 -> l.add(pot(SPLASH_POTION, pick2(PotionType.STRONG_SWIFTNESS, PotionType.REGENERATION), 1));
            case 12 -> l.add(of(pick(WATER_BUCKET, LAVA_BUCKET, SHIELD)));
            default -> l.add(of(TNT, amount(4, 8)));
        }
    }
    private static PotionType pick2(PotionType a, PotionType b) { return U.RND.nextBoolean() ? a : b; }

    @Override boolean breakOk(Player p, Block b) { return true; }
    @Override boolean placeOk(Player p, Block b) { return true; }
    @Override void explode(List<Block> blocks) {}
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        int refill = Math.max(30, type.opt("refillSeconds"));
        l.add("<white>Refill: <yellow>" + clock(refill - time % refill));
        int s = type.opt("shrinkSeconds") - time;
        l.add(s > 0 ? "<white>Deathmatch: <yellow>" + clock(s) : "<red>Deathmatch");
        l.add("<white>Kit: <aqua>" + chosen.getOrDefault(p, KITS.get(0)).name);
        return l;
    }
}
