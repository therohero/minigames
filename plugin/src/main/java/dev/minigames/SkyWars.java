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

/** Island SkyWars in the GommeHD style: glass cages, starter kits, chest refills and a strong middle. */
final class SkyWars extends Game {
    private static final int TOP = 70;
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
        frozenStart = true; dropsOnDeath = true; hunger = true; oldPvp = true;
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

    private void fillChests() {
        for (int[] c : chests) {
            if (!(at(c[0], c[1], c[2]).getBlock().getState() instanceof Chest ch)) continue;
            var inv = ch.getBlockInventory();
            inv.clear();
            List<ItemStack> loot = new ArrayList<>();
            boolean mid = c[3] == 2;
            int n = mid ? 7 : 6;
            loot.add(of(pick(OAK_PLANKS, COBBLESTONE, STONE_BRICKS, BRICKS), 16 + U.RND.nextInt(33)));
            for (int i = 0; i < n; i++) loot.add(roll(mid));
            for (ItemStack i : loot) { int s; do s = U.RND.nextInt(27); while (inv.getItem(s) != null); inv.setItem(s, i); }
        }
    }
    private static Material pick(Material... m) { return m[U.RND.nextInt(m.length)]; }

    private static ItemStack roll(boolean mid) {
        int r = U.RND.nextInt(100);
        if (r < 38) { // armour
            String mat = mid ? (U.RND.nextInt(3) == 0 ? "IRON" : "DIAMOND") : new String[]{"LEATHER", "CHAINMAIL", "GOLDEN", "IRON", "IRON"}[U.RND.nextInt(5)];
            ItemStack a = of(Material.valueOf(mat + new String[]{"_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"}[U.RND.nextInt(4)]));
            return U.RND.nextInt(mid ? 2 : 4) == 0 ? ench(a, PROTECTION, 1 + U.RND.nextInt(mid ? 3 : 1)) : a;
        }
        if (r < 52) {
            ItemStack s = of(mid ? pick(DIAMOND_SWORD, IRON_SWORD, DIAMOND_AXE) : pick(WOODEN_SWORD, STONE_SWORD, STONE_SWORD, IRON_SWORD, IRON_AXE));
            return U.RND.nextInt(mid ? 2 : 5) == 0 ? ench(s, U.RND.nextInt(4) == 0 ? FIRE_ASPECT : SHARPNESS, 1) : s;
        }
        if (r < 58) return mid ? ench(of(BOW), POWER, 1 + U.RND.nextInt(2)) : of(BOW);
        if (r < 65) return of(ARROW, 6 + U.RND.nextInt(11));
        if (r < 72) return of(pick(SNOWBALL, EGG), 8 + U.RND.nextInt(9));
        if (r < 78) return mid ? of(GOLDEN_APPLE, 1 + U.RND.nextInt(3)) : of(COOKED_BEEF, 4 + U.RND.nextInt(5));
        if (r < 82) return of(pick(IRON_PICKAXE, DIAMOND_PICKAXE, IRON_AXE));
        if (r < 86) return of(pick(WATER_BUCKET, LAVA_BUCKET));
        if (r < 89) return of(pick(FISHING_ROD, FLINT_AND_STEEL, SHIELD));
        if (r < 92) return of(TNT, 2 + U.RND.nextInt(4));
        if (r < 95) return of(mid ? ENDER_PEARL : COBWEB, mid ? 1 : 4);
        if (r < 98) return pot(SPLASH_POTION, mid ? PotionType.STRONG_HEALING : PotionType.SWIFTNESS, 1);
        return of(EXPERIENCE_BOTTLE, 16);
    }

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
