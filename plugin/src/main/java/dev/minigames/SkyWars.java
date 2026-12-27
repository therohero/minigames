package dev.minigames;

import io.papermc.paper.potion.SuspiciousEffectEntry;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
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
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.Comparator;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/** Island SkyWars in the GommeHD style: starter kits, a peaceful start, 1.21 combat, three chest tiers, refills and a lootdrop. */
final class SkyWars extends Game {
    private static final int TOP = 70, MIDDLE = 15;
    record SkyKit(String name, Material icon, int price, String desc, Supplier<ItemStack[]> items) {}
    /** The original GommeHD kits as listed on its forum, at a hundredth of the original price. Slime's potion and boot levels and Knight's horse gear are ours. */
    static final List<SkyKit> KITS = List.of(
            new SkyKit("Starter", IRON_PICKAXE, 0, "Iron sword, pickaxe and axe", () -> new ItemStack[]{of(IRON_SWORD), of(IRON_PICKAXE), of(IRON_AXE)}),
            new SkyKit("Maurer", BRICKS, 180, "192 bricks and a gold helmet", () -> new ItemStack[]{of(BRICKS, 64), of(BRICKS, 64), of(BRICKS, 64), ench(of(GOLDEN_HELMET), PROTECTION, 2, UNBREAKING, 10)}),
            new SkyKit("Grillmeister", COOKED_BEEF, 180, "Meat, 12 furnaces and a lighter", () -> new ItemStack[]{of(COOKED_BEEF, 32), of(COOKED_CHICKEN, 32), of(FURNACE, 12), ench(of(FLINT_AND_STEEL), UNBREAKING, 10)}),
            new SkyKit("Crafter", CRAFTING_TABLE, 180, "Crafting tables, anvils, sticks and a few materials", () -> new ItemStack[]{of(CRAFTING_TABLE, 32), of(ANVIL, 32), of(STICK, 64), of(IRON_INGOT), of(DIAMOND), of(COAL)}),
            new SkyKit("Wolfsjunge", BONE, 180, "6 wolves, 32 bones and a leather helmet", () -> new ItemStack[]{of(BONE, 32), of(WOLF_SPAWN_EGG, 6), ench(of(LEATHER_HELMET), PROTECTION, 3)}),
            new SkyKit("Zauberer", ENCHANTING_TABLE, 350, "Enchanting table and 32 XP bottles", () -> new ItemStack[]{of(EXPERIENCE_BOTTLE, 32), of(ENCHANTING_TABLE)}),
            new SkyKit("Pirat", DISPENSER, 350, "Gold sword, 3 dispensers and 32 fire charges", () -> new ItemStack[]{ench(of(GOLDEN_SWORD), SHARPNESS, 3), of(DISPENSER, 3), of(FIRE_CHARGE, 32), of(LEVER, 3), of(LEATHER_HELMET)}),
            new SkyKit("Bauer", HAY_BLOCK, 350, "Hay, a sharp hoe, torches and bread", () -> new ItemStack[]{of(HAY_BLOCK, 64), ench(of(IRON_HOE), SHARPNESS, 2, UNBREAKING, 10), of(TORCH, 32), of(BREAD, 16)}),
            new SkyKit("Slime", SLIME_BLOCK, 500, "32 slime blocks, jump potions and leather armor", () -> new ItemStack[]{of(SLIME_BLOCK, 32), pot(POTION, PotionType.LEAPING, 1), pot(POTION, PotionType.LEAPING, 1), of(LEATHER_HELMET), of(LEATHER_CHESTPLATE), of(LEATHER_LEGGINGS), ench(of(LEATHER_BOOTS), FEATHER_FALLING, 4)}),
            new SkyKit("Creeper", CREEPER_SPAWN_EGG, 700, "6 creepers, 16 TNT and a blast proof chestplate", () -> new ItemStack[]{of(CREEPER_SPAWN_EGG, 6), of(TNT, 16), of(REDSTONE_TORCH, 8), ench(of(LEATHER_CHESTPLATE), BLAST_PROTECTION, 10)}),
            new SkyKit("Miner", DIAMOND_PICKAXE, 700, "Efficiency X pickaxe and an iron helmet", () -> new ItemStack[]{ench(of(DIAMOND_PICKAXE), EFFICIENCY, 10, UNBREAKING, 10), ench(of(IRON_HELMET), PROTECTION, 2, UNBREAKING, 10)}),
            new SkyKit("Ritter", IRON_HORSE_ARMOR, 700, "Iron sword, chain armor and a horse", () -> new ItemStack[]{ench(of(IRON_SWORD), SHARPNESS, 1), ench(of(CHAINMAIL_HELMET), UNBREAKING, 10), ench(of(CHAINMAIL_CHESTPLATE), UNBREAKING, 10), ench(of(CHAINMAIL_LEGGINGS), UNBREAKING, 10), ench(of(CHAINMAIL_BOOTS), UNBREAKING, 10), of(HORSE_SPAWN_EGG), of(SADDLE), of(IRON_HORSE_ARMOR)}),
            new SkyKit("Tank", IRON_CHESTPLATE, 800, "Full iron armor and fire resistance", () -> new ItemStack[]{ench(of(IRON_HELMET), UNBREAKING, 10), ench(of(IRON_CHESTPLATE), UNBREAKING, 10), ench(of(IRON_LEGGINGS), UNBREAKING, 10), ench(of(IRON_BOOTS), UNBREAKING, 10), pot(POTION, PotionType.FIRE_RESISTANCE, 1)}),
            new SkyKit("Attent\u00e4ter", DIAMOND_SWORD, 800, "Diamond sword and feather falling boots", () -> new ItemStack[]{ench(of(DIAMOND_SWORD), SHARPNESS, 1, UNBREAKING, 10), ench(of(DIAMOND_BOOTS), FEATHER_FALLING, 3, UNBREAKING, 10)}),
            new SkyKit("Enderman", ENDER_PEARL, 800, "Ender pearl and a leather chestplate", () -> new ItemStack[]{of(ENDER_PEARL), ench(of(LEATHER_CHESTPLATE), PROTECTION, 2)}),
            new SkyKit("Hexe", SPLASH_POTION, 800, "Poison to throw and 3 regeneration potions", () -> new ItemStack[]{pot(SPLASH_POTION, PotionType.POISON, 1), pot(POTION, PotionType.REGENERATION, 1), pot(POTION, PotionType.REGENERATION, 1), pot(POTION, PotionType.REGENERATION, 1)}),
            new SkyKit("Angler", FISHING_ROD, 800, "Strong fishing rod and 20 cooked fish", () -> new ItemStack[]{ench(of(FISHING_ROD), UNBREAKING, 10, LUCK_OF_THE_SEA, 1), of(COOKED_COD, 20)}),
            new SkyKit("Schneemann", SNOW_BLOCK, 800, "Everything for a snowman", () -> new ItemStack[]{of(SNOW_BLOCK, 3), of(CARROT), of(COAL, 5), ench(of(IRON_SHOVEL), UNBREAKING, 10)}),
            new SkyKit("Pyro", LAVA_BUCKET, 1000, "Burning gold sword, lighter and 2 lava buckets", () -> new ItemStack[]{ench(of(GOLDEN_SWORD), SHARPNESS, 2, FIRE_ASPECT, 2), ench(of(FLINT_AND_STEEL), UNBREAKING, 10), of(LAVA_BUCKET), of(LAVA_BUCKET), pot(POTION, PotionType.FIRE_RESISTANCE, 1)}));

    private final List<int[]> chests = new ArrayList<>(); // chests and barrels: x, y, z, tier (1 start island, 2 between, 3 middle), start island
    private final Map<Player, SkyKit> chosen = new HashMap<>();
    private final double ringR;
    private final SkyMap map; // null: the generated islands

    SkyWars(GameType t) {
        this(t, SkyMap.random(t.min()));
    }
    private SkyWars(GameType t, SkyMap map) {
        super(t, Main.get().arenaWorld, map == null ? t.max() : Math.min(t.max(), map.seats.size()));
        this.map = map;
        frozenStart = true; dropsOnDeath = true; hunger = true; // 1.21 combat: attack cooldown, sweeping and shields
        ringR = Math.max(38, max * 24 / (2 * Math.PI));
        radius = map == null ? (int) ringR + 18 : map.radius;
        killY = 40; maxY = map == null ? 110 : Math.max(110, map.height + 15);
    }

    @Override void build(Build b) {
        if (map != null) { buildMap(b); return; }
        for (int i = 0; i < max; i++) {
            Location l = ring(i, max, ringR, 0);
            int x = l.getBlockX() - ox, z = l.getBlockZ();
            b.island(x, TOP, z, 6, 6, GRASS_BLOCK, DIRT, STONE);
            ores(b, x, z, 2, 2, 6);
            b.tree(x + 3, TOP + 1, z + 3, OAK_LOG, OAK_LEAVES);
            chest(b, x - 4, TOP + 1, z, 1, i);
            chest(b, x, TOP + 1, z - 4, 1, i);
            chest(b, x - 3, TOP + 1, z + 3, 1, i);
        }
        // tier 2 islands, halfway to the middle and between the start islands
        int between = Math.max(4, max);
        for (int i = 0; i < between; i++) {
            double a = 2 * Math.PI * (i + .5) / between, r = (MIDDLE + ringR - 6) / 2;
            int x = (int) Math.floor(r * Math.cos(a)), z = (int) Math.floor(r * Math.sin(a));
            b.island(x, TOP, z, 3.5, 4, GRASS_BLOCK, DIRT, STONE);
            ores(b, x, z, 1, 1, 3);
            for (int s = -1; s <= 1; s += 2) chest(b, x + 2 * s, TOP + 1, z, 2, -1);
        }
        b.island(0, TOP, 0, MIDDLE, 9, GRASS_BLOCK, DIRT, STONE);
        ores(b, 0, 0, 9, 8, 20);
        b.disc(0, TOP, 0, 6, STONE_BRICKS, MOSSY_STONE_BRICKS, CRACKED_STONE_BRICKS);
        b.box(-3, TOP + 1, -3, 3, TOP + 1, 3, STONE_BRICKS);
        b.set(0, TOP + 2, 0, ENCHANTING_TABLE);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 3, TOP + 2, s * 3, s * 3, TOP + 5, s * 3, STONE_BRICKS);
            b.box(s * 3, TOP + 2, -s * 3, s * 3, TOP + 5, -s * 3, STONE_BRICKS);
            chest(b, s * 2, TOP + 2, 0, 3, -1);
            chest(b, 0, TOP + 2, s * 2, 3, -1);
            chest(b, s * 9, TOP + 1, s * 5, 3, -1);
            chest(b, -s * 9, TOP + 1, s * 5, 3, -1);
            b.tree(s * 8, TOP + 1, -s * 9, SPRUCE_LOG, SPRUCE_LEAVES);
        }
        b.set(4, TOP + 1, 5, ANVIL);
        b.set(-4, TOP + 1, 5, SMITHING_TABLE);
    }
    private void buildMap(Build b) {
        for (SkyMap.Part p : map.parts) b.set(p.x(), p.y(), p.z(), p.data());
        for (SkyMap.Box c : map.boxes) chests.add(new int[]{c.x(), c.y(), c.z(), c.tier(), c.island()});
        int starts = map.seats.size();
        for (int i = 0; i < starts + 2; i++) {
            List<SkyMap.Spot> rock = new ArrayList<>(map.rock.get(i));
            Collections.shuffle(rock, U.RND);
            int diamonds = map.diamonds ? 0 : i < starts ? 2 : 10, iron = map.iron ? 0 : i < starts ? 6 : 30;
            for (int k = 0; k < Math.min(diamonds + iron, rock.size()); k++) b.set(rock.get(k).x(), rock.get(k).y(), rock.get(k).z(), k < diamonds ? DIAMOND_ORE : IRON_ORE);
        }
    }
    /** Buries ores two and three blocks under the grass, each in its own spot. */
    private static void ores(Build b, int x, int z, int r, int diamonds, int iron) {
        List<int[]> spots = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int d = 2; d <= 3; d++) spots.add(new int[]{dx, d, dz});
        Collections.shuffle(spots, U.RND);
        for (int i = 0; i < diamonds + iron; i++) b.set(x + spots.get(i)[0], TOP - spots.get(i)[1], z + spots.get(i)[2], i < diamonds ? DIAMOND_ORE : IRON_ORE);
    }
    private void chest(Build b, int x, int y, int z, int tier, int island) { b.set(x, y, z, pick(CHEST, BARREL)); chests.add(new int[]{x, y, z, tier, island}); }

    @Override Location spawn(int s) {
        if (map == null) return ring(s, max, ringR, TOP + 1);
        SkyMap.Spot p = map.seats.get(s * map.seats.size() / max); // spread out when fewer may join
        return facing(p.x() + .5, p.y(), p.z() + .5);
    }

    @Override void onWait(Player p) {
        attr(p, Attribute.JUMP_STRENGTH, 0); // held in place until the start
        p.getInventory().setItem(0, item(CHEST, 1, "<gold>Choose a kit <gray>(right-click)"));
    }
    @Override void interact(PlayerInteractEvent e) {
        if (state == State.RUNNING) { if (e.getAction().isRightClick() && "fireball".equals(special(e.getItem()))) throwFireball(e); return; }
        if (state.ordinal() < State.RUNNING.ordinal() && e.getAction() != Action.PHYSICAL && e.getPlayer().getInventory().getItemInMainHand().getType() == CHEST) { e.setCancelled(true); kitMenu(e.getPlayer()); }
    }
    private void kitMenu(Player p) {
        Stats st = Main.get().stats;
        Menu m = new Menu("SkyWars kits - " + st.get(p.getUniqueId(), "coins") + " coins", 3);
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
        for (Player p : players) give(p, chosen.getOrDefault(p, KITS.get(0)).items.get());
        pvp = grace() <= 0;
        if (!pvp) say("<green><bold>PvP is off for " + grace() + " seconds.</bold> <gray>Loot your island!");
    }
    private int grace() { return type.opt("graceSeconds"); }
    private int refillEvery() { return Math.max(30, type.opt("refillSeconds")); }
    /** Whether to announce something this many seconds ahead. */
    private static boolean soon(int left) { return left == 30 || left == 10 || left > 0 && left <= 5; }

    @Override void onSecond() {
        track();
        if (!pvp) {
            int left = grace() - time;
            if (left <= 0) {
                pvp = true;
                say("<red><bold>PvP is now on!");
                for (Player p : players) { title(p, "<red><bold>PvP ON", "<gray>Fight!", 1200); sound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f); }
            } else if (soon(left)) { say("<yellow>PvP turns on in <white>" + left + "s"); players.forEach(p -> sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1)); }
        }
        int refill = refillEvery();
        if (time % refill == 0) {
            fillChests();
            say("<gold><bold>All chests have been refilled!");
            for (Player p : players) { title(p, "", "<gold>Chests refilled", 1200); sound(p, Sound.BLOCK_CHEST_OPEN, 1); }
        } else if (refill - time % refill == 30 || refill - time % refill == 10) say("<gold>Chests refill in <white>" + (refill - time % refill) + "s");
        int drop = type.opt("lootdropSeconds"); // 0 turns it off
        if (drop > 0 && time == drop - 30) say("<light_purple><bold>A lootdrop lands in the middle in 30 seconds!");
        if (drop > 0 && time == drop) startDrop();
        if (time == type.opt("shrinkSeconds")) say("<red><bold>Deathmatch! The border is closing.");
        if (time > type.opt("shrinkSeconds")) shrink(12, (radius - 12) / 90.); // closed after a minute and a half on any map
    }

    // ---- lootdrop ----
    private BlockDisplay falling;
    private int dropFloor;
    private void startDrop() {
        int[] c = new int[][]{{10, TOP, 0}, {-10, TOP, 0}, {0, TOP, 10}, {0, TOP, -10}}[U.RND.nextInt(4)];
        if (map != null) { SkyMap.Spot s = map.drops.get(U.RND.nextInt(map.drops.size())); c = new int[]{s.x(), s.y(), s.z()}; }
        dropFloor = c[1];
        falling = w.spawn(at(c[0], dropFloor + 41, c[2]), BlockDisplay.class, d -> { d.setBlock(CHEST.createBlockData()); d.setGlowing(true); d.setTeleportDuration(1); });
        say("<light_purple><bold>The lootdrop is falling!");
        players.forEach(p -> sound(p, Sound.ENTITY_ENDER_DRAGON_FLAP, .8f));
    }
    @Override void onTick() {
        if (falling == null) return;
        Location l = falling.getLocation().subtract(0, .4, 0);
        int ground = Math.max(dropFloor, w.getHighestBlockYAt(l)) + 1; // players may have built or dug there
        if (l.getY() > ground) {
            falling.teleport(l);
            w.spawnParticle(Particle.CLOUD, l.clone().add(.5, 1.5, .5), 3, .2, .2, .2, 0);
            return;
        }
        falling.remove();
        falling = null;
        l.setY(ground);
        l.getBlock().setType(CHEST);
        if (l.getBlock().getState() instanceof Chest ch) fill(ch.getBlockInventory(), dropLoot());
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
        Entity by = e.getDamageSource().getCausingEntity() != null ? e.getDamageSource().getCausingEntity() : e.getDamageSource().getDirectEntity();
        if (!pvp && by != null && by != victim) return false; // also their wolves, creepers and TNT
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
    /** Pure luck: every start island gets good or bad fortune, and every chest rolls on its own. */
    private void fillChests() {
        Map<Integer, Integer> luck = new HashMap<>();
        for (int[] c : chests) refill(c, loot(c[3], c[3] == 1 ? luck.computeIfAbsent(c[4], i -> U.RND.nextInt(4)) : U.RND.nextInt(4)));
    }
    private void refill(int[] c, List<ItemStack> loot) {
        if (!(at(c[0], c[1], c[2]).getBlock().getState() instanceof Container box)) return;
        Inventory inv = box instanceof Chest ch ? ch.getBlockInventory() : box.getInventory();
        inv.clear();
        fill(inv, loot);
    }
    private static void fill(Inventory inv, List<ItemStack> loot) {
        for (ItemStack i : loot) {
            if (inv.firstEmpty() < 0) return;
            int s; do s = U.RND.nextInt(27); while (inv.getItem(s) != null);
            inv.setItem(s, i);
        }
    }

    private static final String[] ARMOR = {"_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS"};
    @SafeVarargs private static <T> T pick(T... m) { return m[U.RND.nextInt(m.length)]; }
    private static boolean chance(int percent) { return U.RND.nextInt(100) < percent; }
    private static int amount(int from, int to) { return from + U.RND.nextInt(to - from + 1); }
    private static ItemStack blocks() { int r = U.RND.nextInt(65); return of(r < 20 ? BRAIN_CORAL_BLOCK : r < 37 ? STONE : r < 52 ? OAK_PLANKS : r < 61 ? POLISHED_DEEPSLATE : RESIN_BLOCK, amount(3, 63)); }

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
        else { // armour
            main = pick(PROTECTION, PROTECTION, PROJECTILE_PROTECTION, FIRE_PROTECTION, BLAST_PROTECTION); side = n.endsWith("_BOOTS") ? FEATHER_FALLING : pick(THORNS, UNBREAKING);
        }
        ench(i, main, amount(1, Math.min(maxLevel, main.getMaxLevel())));
        if (side != main && chance(30)) ench(i, side, 1);
        return i;
    }
    /** Gear with the enchantments it has on GommeHD; what is plain there gets a random one now and then. */
    private static ItemStack original(Material m) {
        ItemStack i = of(m);
        return switch (m) {
            case IRON_SWORD -> ench(i, SHARPNESS, 4);
            case DIAMOND_SWORD -> chance(85) ? ench(i, SHARPNESS, 2, VANISHING_CURSE, 1) : ench(i, SHARPNESS, 2);
            case NETHERITE_SWORD -> ench(i, SHARPNESS, 1, VANISHING_CURSE, 1);
            case IRON_PICKAXE, DIAMOND_PICKAXE, NETHERITE_PICKAXE -> ench(i, EFFICIENCY, 2);
            case IRON_HELMET, IRON_BOOTS -> ench(i, PROTECTION, 1, UNBREAKING, 1);
            case IRON_CHESTPLATE, IRON_LEGGINGS -> ench(i, PROTECTION, 2, UNBREAKING, 1);
            case DIAMOND_HELMET, DIAMOND_LEGGINGS, DIAMOND_BOOTS -> ench(i, PROTECTION, 1, UNBREAKING, 2);
            case DIAMOND_CHESTPLATE -> ench(i, PROTECTION, 1, VANISHING_CURSE, 1);
            case NETHERITE_HELMET, NETHERITE_CHESTPLATE, NETHERITE_LEGGINGS, NETHERITE_BOOTS -> ench(i, PROTECTION, 2, VANISHING_CURSE, 1);
            default -> gear(m, 15, 2);
        };
    }
    private static Material metal(int tier, String piece) {
        int r = U.RND.nextInt(100), netherite = new int[]{1, 3, 8}[tier - 1], iron = new int[]{50, 30, 12}[tier - 1];
        return Material.valueOf((r < netherite ? "NETHERITE" : r < netherite + iron ? "IRON" : "DIAMOND") + piece);
    }
    private static ItemStack stew() {
        ItemStack i = of(SUSPICIOUS_STEW);
        PotionEffectType t = pick(PotionEffectType.REGENERATION, PotionEffectType.ABSORPTION, PotionEffectType.SPEED, PotionEffectType.JUMP_BOOST, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.POISON);
        i.editMeta(SuspiciousStewMeta.class, m -> m.addCustomEffect(SuspiciousEffectEntry.create(t, 160), true));
        return i;
    }
    /** One chest. Luck from 0 to 3 decides how full it is; nothing is guaranteed. */
    static List<ItemStack> loot(int tier, int luck) {
        List<ItemStack> l = new ArrayList<>();
        for (int i = amount(2, 6) + 2 * tier + luck; i > 0; i--) l.add(roll(tier));
        if (chance(65)) l.add(special(item(COMPASS, 1, "<gold>Tracker", "Points to the nearest enemy"), "tracker"));
        return l;
    }
    /** The weights are how often each item was found in 27 opened GommeHD chests; the tiers and the pufferfish are ours. */
    private record Drop(int weight, IntFunction<ItemStack> item) {}
    private static final List<Drop> LOOT = List.of(
            new Drop(59, t -> original(metal(t, pick(ARMOR)))),
            new Drop(65, t -> blocks()),
            new Drop(29, t -> original(metal(t, "_SWORD"))),
            new Drop(13, t -> original(chance(30 + 10 * t) ? DIAMOND_AXE : IRON_AXE)),
            new Drop(13, t -> original(pick(IRON_PICKAXE, DIAMOND_PICKAXE, NETHERITE_PICKAXE))),
            new Drop(12, t -> of(chance(58) ? WATER_BUCKET : LAVA_BUCKET)),
            new Drop(4, t -> of(PUFFERFISH_BUCKET)),
            new Drop(11, t -> of(SCAFFOLDING, amount(3, 31))),
            new Drop(11, t -> original(FLINT_AND_STEEL)),
            new Drop(10, t -> of(TNT, amount(1, 3))),
            new Drop(10, t -> of(IRON_INGOT, amount(1, 8))),
            new Drop(8, t -> of(DIAMOND, amount(1, 3 * t))),
            new Drop(2, t -> of(NETHERITE_INGOT)),
            new Drop(9, t -> original(SHIELD)),
            new Drop(8, t -> stew()),
            new Drop(7, t -> { ItemStack i = original(CROSSBOW); i.editMeta(Damageable.class, m -> m.setDamage(262)); return i; }),
            new Drop(4, t -> of(ARROW, amount(4, 16))),
            new Drop(7, t -> of(COOKED_BEEF, amount(4, 31))),
            new Drop(2, t -> of(GOLDEN_CARROT, amount(3, 8))),
            new Drop(5, t -> of(EXPERIENCE_BOTTLE, amount(2, 7))),
            new Drop(3, t -> of(SPONGE, amount(2, 4))),
            new Drop(3, t -> pot(SPLASH_POTION, chance(67) ? PotionType.STRONG_HEALING : PotionType.FIRE_RESISTANCE, 1)),
            new Drop(2, t -> of(GOLDEN_APPLE)),
            new Drop(1, t -> of(COBWEB)),
            new Drop(1, t -> of(WIND_CHARGE, 3)),
            new Drop(1, t -> of(ENDER_PEARL)));
    private static final int WEIGHTS = LOOT.stream().mapToInt(Drop::weight).sum();
    private static ItemStack roll(int tier) {
        int r = U.RND.nextInt(WEIGHTS);
        for (Drop d : LOOT) if ((r -= d.weight) < 0) return d.item.apply(tier);
        throw new IllegalStateException();
    }

    /** Points every compass to the nearest enemy; whoever holds a tracker also sees the distance. */
    private void track() {
        for (Player p : alive) {
            Player to = alive.stream().filter(o -> o != p && o.getWorld() == p.getWorld()).min(Comparator.comparingDouble(o -> o.getLocation().distanceSquared(p.getLocation()))).orElse(null);
            if (to == null) continue;
            p.setCompassTarget(to.getLocation());
            if ("tracker".equals(special(p.getInventory().getItemInMainHand()))) p.sendActionBar(U.t("<gold>" + to.getName() + " <gray>is <white>" + (int) to.getLocation().distance(p.getLocation()) + "</white> blocks away"));
        }
    }

    @Override boolean breakOk(Player p, Block b) { return true; }
    @Override boolean placeOk(Player p, Block b) { return true; }
    @Override void explode(List<Block> blocks) {}
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        if (!pvp) l.add("<white>PvP in: <green>" + clock(grace() - time));
        int refill = refillEvery();
        l.add("<white>Refill: <yellow>" + clock(refill - time % refill));
        int drop = type.opt("lootdropSeconds") - time;
        if (drop > 0) l.add("<white>Lootdrop: <yellow>" + clock(drop));
        int s = type.opt("shrinkSeconds") - time;
        l.add(s > 0 ? "<white>Deathmatch: <yellow>" + clock(s) : "<red>Deathmatch");
        if (map != null) l.add("<white>Map: <aqua>" + map.name);
        l.add("<white>Kit: <aqua>" + chosen.getOrDefault(p, KITS.get(0)).name);
        return l;
    }
}
