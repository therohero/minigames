package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.function.Supplier;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/** Island SkyWars in the GommeHD style: glass cages, starter kits, 1.21 combat, three chest tiers, refills and a lootdrop. */
final class SkyWars extends Game {
    private static final int TOP = 70, ISLAND_CHESTS = 3, MIDDLE = 15;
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

    private final List<int[]> chests = new ArrayList<>(); // chests and barrels: x, y, z, tier: 1 start island, 2 between, 3 middle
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
            ores(b, x, z, 2, 2, 6);
            b.tree(x + 3, TOP + 1, z + 3, OAK_LOG, OAK_LEAVES);
            chest(b, x - 4, TOP + 1, z, 1);
            chest(b, x, TOP + 1, z - 4, 1);
            chest(b, x - 3, TOP + 1, z + 3, 1);
            // cage above the island
            b.box(x - 1, TOP + 9, z - 1, x + 1, TOP + 13, z + 1, GLASS);
            b.box(x, TOP + 10, z, x, TOP + 12, z, AIR);
        }
        // tier 2 islands, halfway to the middle and between the start islands
        int between = Math.max(4, max);
        for (int i = 0; i < between; i++) {
            double a = 2 * Math.PI * (i + .5) / between, r = (MIDDLE + ringR - 6) / 2;
            int x = (int) Math.floor(r * Math.cos(a)), z = (int) Math.floor(r * Math.sin(a));
            b.island(x, TOP, z, 3.5, 4, GRASS_BLOCK, DIRT, STONE);
            ores(b, x, z, 1, 1, 3);
            for (int s = -1; s <= 1; s += 2) chest(b, x + 2 * s, TOP + 1, z, 2);
        }
        b.island(0, TOP, 0, MIDDLE, 9, GRASS_BLOCK, DIRT, STONE);
        ores(b, 0, 0, 9, 8, 20);
        b.disc(0, TOP, 0, 6, STONE_BRICKS, MOSSY_STONE_BRICKS, CRACKED_STONE_BRICKS);
        b.box(-3, TOP + 1, -3, 3, TOP + 1, 3, STONE_BRICKS);
        b.set(0, TOP + 2, 0, ENCHANTING_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 3, TOP + 2, s * 3, s * 3, TOP + 5, s * 3, STONE_BRICKS);
            b.box(s * 3, TOP + 2, -s * 3, s * 3, TOP + 5, -s * 3, STONE_BRICKS);
            chest(b, s * 2, TOP + 2, 0, 3);
            chest(b, 0, TOP + 2, s * 2, 3);
            chest(b, s * 9, TOP + 1, s * 5, 3);
            chest(b, -s * 9, TOP + 1, s * 5, 3);
            b.tree(s * 8, TOP + 1, -s * 9, SPRUCE_LOG, SPRUCE_LEAVES);
        }
        b.set(4, TOP + 1, 5, ANVIL);
        b.set(-4, TOP + 1, 5, SMITHING_TABLE);
    }
    /** Buries ores two and three blocks under the grass, each in its own spot. */
    private static void ores(Build b, int x, int z, int r, int diamonds, int iron) {
        List<int[]> spots = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int d = 2; d <= 3; d++) spots.add(new int[]{dx, d, dz});
        Collections.shuffle(spots, U.RND);
        for (int i = 0; i < diamonds + iron; i++) b.set(x + spots.get(i)[0], TOP - spots.get(i)[1], z + spots.get(i)[2], i < diamonds ? DIAMOND_ORE : IRON_ORE);
    }
    private void chest(Build b, int x, int y, int z, int tier) { b.set(x, y, z, pick(CHEST, BARREL)); chests.add(new int[]{x, y, z, tier}); }

    @Override Location spawn(int s) { return ring(s, max, ringR, TOP + 10); }

    @Override void onWait(Player p) { p.getInventory().setItem(0, item(CHEST, 1, "<gold>Choose a kit <gray>(right-click)")); }
    @Override void interact(PlayerInteractEvent e) {
        if (state == State.RUNNING) { if (e.getAction().isRightClick() && "fireball".equals(special(e.getItem()))) throwFireball(e); return; }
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
        int drop = type.opt("lootdropSeconds"); // 0 turns it off
        if (drop > 0 && time == drop - 30) say("<light_purple><bold>A lootdrop lands in the middle in 30 seconds!");
        if (drop > 0 && time == drop) startDrop();
        if (time == type.opt("shrinkSeconds")) say("<red><bold>Deathmatch! The border is closing.");
        if (time > type.opt("shrinkSeconds")) shrink(12, .5);
    }

    // ---- lootdrop ----
    private BlockDisplay falling;
    private void startDrop() {
        int[] c = new int[][]{{10, 0}, {-10, 0}, {0, 10}, {0, -10}}[U.RND.nextInt(4)];
        falling = w.spawn(at(c[0], TOP + 41, c[1]), BlockDisplay.class, d -> { d.setBlock(CHEST.createBlockData()); d.setGlowing(true); d.setTeleportDuration(1); });
        say("<light_purple><bold>The lootdrop is falling!");
        players.forEach(p -> sound(p, Sound.ENTITY_ENDER_DRAGON_FLAP, .8f));
    }
    @Override void onTick() {
        if (falling == null) return;
        Location l = falling.getLocation().subtract(0, .4, 0);
        int ground = Math.max(TOP, w.getHighestBlockYAt(l)) + 1; // players may have built or dug there
        if (l.getY() > ground) {
            falling.teleport(l);
            w.spawnParticle(Particle.CLOUD, l.clone().add(.5, 1.5, .5), 3, .2, .2, .2, 0);
            return;
        }
        falling.remove();
        falling = null;
        l.setY(ground);
        l.getBlock().setType(CHEST);
        if (l.getBlock().getState() instanceof Chest ch) fill(List.of(ch.getBlockInventory()), dropLoot());
        w.strikeLightningEffect(l);
        say("<light_purple><bold>The lootdrop has landed in the middle!");
    }

    private static final NamespacedKey SPECIAL = new NamespacedKey("minigames", "skywars_special");
    private static ItemStack special(ItemStack i, String id) { i.editPersistentDataContainer(c -> c.set(SPECIAL, PersistentDataType.STRING, id)); return i; }
    private static String special(ItemStack i) { return i == null || i.isEmpty() ? null : i.getPersistentDataContainer().get(SPECIAL, PersistentDataType.STRING); }

    /** One special item per round, plus netherite and healing. */
    static List<ItemStack> dropLoot() {
        List<ItemStack> l = new ArrayList<>();
        l.add(switch (U.RND.nextInt(4)) {
            case 0 -> special(ench(item(NETHERITE_AXE, 1, "<light_purple>Shieldbreaker", "Destroys a shield that blocks its hit"), SHARPNESS, 1), "shieldbreaker");
            case 1 -> special(item(FIRE_CHARGE, 4, "<gold>Fireball", "Right-click to throw"), "fireball");
            case 2 -> of(ENCHANTED_GOLDEN_APPLE);
            default -> of(TOTEM_OF_UNDYING);
        });
        l.add(gear(pick(NETHERITE_SWORD, NETHERITE_AXE), 100, 2));
        l.add(gear(Material.valueOf("NETHERITE" + ARMOR[U.RND.nextInt(4)]), 100, 2));
        l.add(of(GOLDEN_APPLE, amount(3, 5)));
        l.add(of(DIAMOND, amount(4, 8)));
        l.add(of(ENDER_PEARL, 2));
        l.add(of(NETHERITE_INGOT, amount(1, 2)));
        return l;
    }
    private void throwFireball(PlayerInteractEvent e) {
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.hasCooldown(FIRE_CHARGE)) return;
        p.setCooldown(FIRE_CHARGE, 10);
        e.getItem().subtract();
        p.launchProjectile(Fireball.class, p.getLocation().getDirection().multiply(1.2), f -> { f.setYield(2.4f); f.setIsIncendiary(false); });
    }
    @Override boolean damage(Player victim, Player attacker, EntityDamageEvent e) {
        if (attacker != null && e.getDamageSource().getDirectEntity() == attacker && victim.isBlocking() && e.getFinalDamage() <= 0
                && "shieldbreaker".equals(special(attacker.getInventory().getItemInMainHand()))) {
            var hand = victim.getActiveItemHand();
            U.later(1, () -> { // the server still uses the shield during this hit
                if (!alive.contains(victim) || victim.getInventory().getItem(hand).getType() != SHIELD) return;
                victim.getInventory().setItem(hand, null);
                w.playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1, 1);
            });
        }
        return super.damage(victim, attacker, e);
    }

    /** Iron ore gives ingots, because there is no time to smelt. */
    @Override void brokeBlock(Player p, Block b, BlockBreak e) {
        if (b.getType() != IRON_ORE || !b.isPreferredTool(p.getInventory().getItemInMainHand())) return;
        e.noDrops();
        w.dropItemNaturally(b.getLocation(), of(IRON_INGOT));
    }

    // ---- smithing tables: the upgrade template is always there and belongs to the table ----
    private static final int TEMPLATE = 0;
    @Override void openInventory(Player p, Inventory top) { if (top instanceof SmithingInventory) top.setItem(TEMPLATE, of(NETHERITE_UPGRADE_SMITHING_TEMPLATE)); }
    @Override void closeInventory(Player p, Inventory top) { if (top instanceof SmithingInventory) top.setItem(TEMPLATE, null); } // or the player would get it
    @Override void clickInventory(Player p, InventoryInteractEvent e, Set<Integer> slots) {
        if (!(e.getInventory() instanceof SmithingInventory)) return;
        if (slots.contains(TEMPLATE)) { e.setCancelled(true); return; }
        U.later(1, () -> { // crafting used it up
            Inventory top = p.getOpenInventory().getTopInventory();
            if (alive.contains(p) && top instanceof SmithingInventory && top.getItem(TEMPLATE) == null) openInventory(p, top);
        });
    }

    // ---- chests ----
    /** The loot of an island is decided as a whole and then spread over its chests, so every start is playable. */
    private void fillChests() {
        List<int[]> start = tier(1), between = tier(2), middle = tier(3);
        for (int i = 0; i < start.size(); i += ISLAND_CHESTS) spread(start.subList(i, i + ISLAND_CHESTS), islandLoot());
        for (int i = 0; i < between.size(); i += 2) spread(between.subList(i, i + 2), betweenLoot());
        spread(middle, middleLoot(middle.size()));
    }
    private List<int[]> tier(int t) { return chests.stream().filter(c -> c[3] == t).toList(); }
    private void spread(List<int[]> to, List<ItemStack> loot) {
        List<Inventory> invs = new ArrayList<>();
        for (int[] c : to) if (at(c[0], c[1], c[2]).getBlock().getState() instanceof Container c1) { Inventory inv = c1 instanceof Chest ch ? ch.getBlockInventory() : c1.getInventory(); inv.clear(); invs.add(inv); }
        if (!invs.isEmpty()) fill(invs, loot);
    }
    private static void fill(List<Inventory> invs, List<ItemStack> loot) {
        Collections.shuffle(loot, U.RND);
        for (int i = 0; i < loot.size(); i++) {
            Inventory inv = invs.get(i % invs.size());
            if (inv.firstEmpty() < 0) continue;
            int s; do s = U.RND.nextInt(27); while (inv.getItem(s) != null);
            inv.setItem(s, loot.get(i));
        }
    }

    // GommeHD does not publish its drop table: the tiers and item types follow the original, the chances and amounts are ours.
    private static final String[] ARMOR = {"_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"};
    @SafeVarargs private static <T> T pick(T... m) { return m[U.RND.nextInt(m.length)]; }
    private static boolean chance(int percent) { return U.RND.nextInt(100) < percent; }
    private static int amount(int from, int to) { return from + U.RND.nextInt(to - from + 1); }
    private static ItemStack blocks() { return of(pick(RESIN_BLOCK, OAK_PLANKS, BRAIN_CORAL_BLOCK), amount(24, 48)); }

    /** A weapon, tool or armour piece that is enchanted with the given chance. */
    private static ItemStack gear(Material m, int percent, int maxLevel) {
        ItemStack i = of(m);
        if (!chance(percent)) return i;
        String n = m.name();
        Enchantment main, side = UNBREAKING;
        if (n.endsWith("_SWORD")) { main = SHARPNESS; side = pick(FIRE_ASPECT, KNOCKBACK, SWEEPING_EDGE, UNBREAKING); }
        else if (n.endsWith("_PICKAXE")) { main = EFFICIENCY; side = pick(FORTUNE, UNBREAKING); }
        else if (n.endsWith("_AXE")) { main = pick(SHARPNESS, EFFICIENCY); }
        else if (m == BOW) { main = pick(POWER, PUNCH); side = pick(FLAME, UNBREAKING); }
        else if (m == CROSSBOW) { main = pick(QUICK_CHARGE, PIERCING); }
        else if (m == SHIELD || m == FLINT_AND_STEEL) main = UNBREAKING;
        else { main = pick(PROTECTION, PROTECTION, PROJECTILE_PROTECTION, FIRE_PROTECTION, BLAST_PROTECTION); side = n.endsWith("_BOOTS") ? FEATHER_FALLING : pick(THORNS, UNBREAKING); }
        ench(i, main, amount(1, Math.min(maxLevel, main.getMaxLevel())));
        if (side != main && chance(30)) ench(i, side, 1);
        return i;
    }
    private static ItemStack armor(int slot, String... mats) { return gear(Material.valueOf(pick(mats) + ARMOR[slot]), 35, 2); }

    /** Tier 1, one start island: a weapon, most of an outfit, blocks, food, iron, a few diamonds and some extras. */
    static List<ItemStack> islandLoot() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < ISLAND_CHESTS; i++) l.add(blocks());
        boolean axe = chance(35); // a sword or an axe to fight with
        l.add(axe ? gear(chance(10) ? DIAMOND_AXE : IRON_AXE, 50, 2) : gear(chance(10) ? DIAMOND_SWORD : IRON_SWORD, 35, 1));
        int missing = chance(50) ? U.RND.nextInt(4) : -1; // half of the islands lack one armour piece
        for (int i = 0; i < 4; i++) if (i != missing) l.add(chance(8) ? gear(Material.valueOf("DIAMOND" + ARMOR[i]), 20, 1) : armor(i, "GOLDEN", "CHAINMAIL", "IRON", "IRON"));
        l.add(of(pick(COOKED_BEEF, COOKED_CHICKEN, BREAD), amount(4, 8)));
        l.add(gear(IRON_PICKAXE, 40, 2));
        l.add(of(IRON_INGOT, amount(4, 8)));
        l.add(of(DIAMOND, amount(1, 3)));
        fireAndWater(l, 1);
        for (int i = amount(4, 8); i > 0; i--) extra(l, 1);
        return l;
    }
    /** Tier 2, one island between the start islands and the middle: iron and diamond gear. */
    static List<ItemStack> betweenLoot() {
        List<ItemStack> l = new ArrayList<>(List.of(blocks(), of(IRON_INGOT, amount(6, 12)), of(DIAMOND, amount(2, 4))));
        for (int i = 0; i < 3; i++) l.add(chance(4) ? gear(Material.valueOf("NETHERITE" + ARMOR[U.RND.nextInt(4)]), 20, 1) : armor(U.RND.nextInt(4), "IRON", "DIAMOND"));
        l.add(gear(pick(IRON_SWORD, DIAMOND_SWORD, DIAMOND_AXE, DIAMOND_PICKAXE), 50, 2));
        fireAndWater(l, 2);
        if (chance(20)) l.add(of(NETHERITE_INGOT));
        for (int i = 0; i < 5; i++) extra(l, 2);
        return l;
    }
    /** Tier 3, the whole middle: diamond and netherite gear, healing and utility. */
    static List<ItemStack> middleLoot(int chests) {
        List<ItemStack> l = new ArrayList<>();
        fireAndWater(l, 3);
        for (int i = 0; i < chests; i++) {
            l.add(gear(Material.valueOf((chance(20) ? "NETHERITE" : "DIAMOND") + ARMOR[i % 4]), 65, 3));
            if (i % 2 == 0) l.add(gear(chance(20) ? pick(NETHERITE_SWORD, NETHERITE_AXE) : pick(DIAMOND_SWORD, DIAMOND_AXE), 70, 3));
            else { l.add(blocks()); l.add(i % 4 == 1 ? of(DIAMOND, amount(3, 6)) : of(IRON_INGOT, amount(8, 16))); }
            if (chance(25)) l.add(of(NETHERITE_INGOT, amount(1, 2)));
            for (int k = 0; k < 4; k++) extra(l, 3);
        }
        return l;
    }
    /** Every island has these, whatever else it rolls. */
    private static void fireAndWater(List<ItemStack> l, int tier) { l.add(of(WATER_BUCKET)); l.add(of(LAVA_BUCKET)); l.add(gear(FLINT_AND_STEEL, 20, tier)); }
    /** One random useful item; higher tiers get more and better ones. */
    private static void extra(List<ItemStack> l, int tier) {
        switch (U.RND.nextInt(12)) {
            case 0 -> { l.add(gear(pick(BOW, BOW, CROSSBOW), 20 + 20 * tier, tier)); l.add(of(ARROW, amount(4 * tier, 8 * tier))); }
            case 1 -> l.add(tier == 3 ? of(ENDER_PEARL, amount(1, 2)) : of(pick(SNOWBALL, EGG), amount(8, 16)));
            case 2 -> l.add(of(pick(WATER_BUCKET, LAVA_BUCKET)));
            case 3 -> l.add(gear(SHIELD, 30, tier));
            case 4 -> { l.add(of(TNT, amount(2, 2 + 2 * tier))); l.add(gear(FLINT_AND_STEEL, 20, tier)); }
            case 5 -> l.add(of(WIND_CHARGE, amount(2 * tier, 3 * tier)));
            case 6 -> { l.add(of(EXPERIENCE_BOTTLE, amount(8 * tier, 12 * tier))); l.add(of(LAPIS_LAZULI, amount(3 * tier, 5 * tier))); }
            case 7 -> l.add(pot(SPLASH_POTION, tier == 1 ? PotionType.SWIFTNESS : PotionType.STRONG_SWIFTNESS, 1));
            case 8 -> l.add(pot(SPLASH_POTION, tier == 1 ? PotionType.HEALING : PotionType.STRONG_HEALING, 1));
            case 9 -> l.add(of(COBWEB, amount(tier, 2 * tier)));
            case 10 -> l.add(tier == 1 ? of(IRON_INGOT, amount(3, 6)) : of(ENDER_PEARL));
            default -> { if (tier > 1 || chance(40)) l.add(of(GOLDEN_APPLE, amount(1, tier))); else l.add(blocks()); }
        }
    }

    @Override boolean breakOk(Player p, Block b) { return true; }
    @Override boolean placeOk(Player p, Block b) { return true; }
    @Override void explode(List<Block> blocks) {}
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        int refill = Math.max(30, type.opt("refillSeconds"));
        l.add("<white>Refill: <yellow>" + clock(refill - time % refill));
        int drop = type.opt("lootdropSeconds") - time;
        if (drop > 0) l.add("<white>Lootdrop: <yellow>" + clock(drop));
        int s = type.opt("shrinkSeconds") - time;
        l.add(s > 0 ? "<white>Deathmatch: <yellow>" + clock(s) : "<red>Deathmatch");
        l.add("<white>Kit: <aqua>" + chosen.getOrDefault(p, KITS.get(0)).name);
        return l;
    }
}
