package dev.minigames;

import org.bukkit.Material;
import org.bukkit.block.Container;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/**
 * The rules for kits players build themselves: the MCTiers universal rules for Vanilla, and the kit rules from
 * subtiers.net/rankings/<mode>/info for the others. Those have a stricter kit for low tier tests; players here get the HT3+ rules,
 * and the higher totem limit of the low tier kit as long as they stay within that kit.
 */
enum KitRules {
    VANILLA("vanilla", "No beacons, milk, enchanted golden", "apples or Turtle Master", "64 respawn anchors", "24 firework rockets", "4 armor pieces"),
    MINECART("minecart", "1 totem, 4 armor pieces", "64 XP bottles, cobwebs, wind charges", "No Punch II or Knockback II", "No tipped arrows, no Turtle Master,", "debuff or Instant Health potions", "No anchors, crystals, ender chests,",
            "blast-proof or special blocks", "No enchanted golden apples, shields,", "shovels, maces, spears, breeze rods", "or Riptide", "Shulkers: minecarts, rails, blocks,", "golden apples and potions"),
    BED("bed", "6 totems, or 8 without elytra, shield", "and ender chests and with at most", "64 pearls and 3 shulkers", "4 armor pieces, 32 rockets", "No anchors, crystals, enchanted", "golden apples, maces, spears, Riptide", "No Turtle Master or Instant Health",
            "No enchanted elytra"),
    DIA_VANILLA("dia_crystal", "Only items from before 1.16", "8 totems, or 12 with only the", "evaluation kit's items", "4 armor pieces, 16 rockets", "At most one Blast Protection piece", "No Swift Sneak", "No shields, shovels, cobwebs, boats,",
            "minecarts, lava, berries or cacti", "No enchanted golden apples", "No Turtle Master, Poison, Leaping", "or Slow Falling", "Shulkers: potions, crystals, obsidian,", "pearls and XP bottles");

    final String kit;
    /** The rules in short, for the kit room. */
    final String[] text;
    KitRules(String kit, String... text) { this.kit = kit; this.text = text; }

    /** The rules of a kit, or null if players cannot build it themselves. */
    static KitRules of(String kit) {
        for (KitRules r : values()) if (r.kit.equals(kit)) return r;
        return null;
    }

    /** Items without a way to get them in survival. Spawn eggs, infested blocks and command blocks are matched by name. */
    private static final Set<Material> CREATIVE = EnumSet.of(BEDROCK, BARRIER, LIGHT, JIGSAW, STRUCTURE_BLOCK, STRUCTURE_VOID, DEBUG_STICK, KNOWLEDGE_BOOK, END_PORTAL_FRAME,
            SPAWNER, TRIAL_SPAWNER, VAULT, REINFORCED_DEEPSLATE, BUDDING_AMETHYST, CHORUS_PLANT, DIRT_PATH, FARMLAND, FROGSPAWN, PETRIFIED_OAK_SLAB, PLAYER_HEAD,
            SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL, TEST_BLOCK, TEST_INSTANCE_BLOCK);
    /** SubTiers only says "special-function blocks (pistons, ice…)"; this list is a reading of that. */
    private static final Set<Material> SPECIAL = EnumSet.of(PISTON, STICKY_PISTON, ICE, PACKED_ICE, BLUE_ICE, SLIME_BLOCK, HONEY_BLOCK, DISPENSER, DROPPER, CRAFTER, OBSERVER, BEACON, CONDUIT,
            SOUL_SAND, MAGMA_BLOCK);
    private static final Set<Material> BEFORE_1_16 = EnumSet.noneOf(Material.class);
    static {
        try (var in = KitRules.class.getResourceAsStream("/items-1.15.txt")) {
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) if (!l.isBlank()) BEFORE_1_16.add(Material.valueOf(l.trim().toUpperCase(Locale.ROOT)));
        } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    static boolean obtainable(Material m) {
        String n = m.name();
        return !CREATIVE.contains(m) && !n.endsWith("_SPAWN_EGG") && !n.startsWith("INFESTED_") && !n.contains("COMMAND_BLOCK");
    }
    static boolean obtainable(PotionType t) { return t != PotionType.LUCK; }

    private boolean banned(Material m) {
        String n = m.name();
        if (m == ENCHANTED_GOLDEN_APPLE) return true;
        return switch (this) {
            case VANILLA -> m == BEACON || m == MILK_BUCKET;
            case MINECART -> m == TIPPED_ARROW || m == END_CRYSTAL || m == ENDER_CHEST || m == SHIELD || m == MACE || m == BREEZE_ROD || n.endsWith("_SPEAR") || n.endsWith("_SHOVEL")
                    || SPECIAL.contains(m) || m.isBlock() && m.getBlastResistance() >= 600; // includes obsidian and respawn anchors
            case BED -> m == RESPAWN_ANCHOR || m == END_CRYSTAL || m == MACE || n.endsWith("_SPEAR");
            case DIA_VANILLA -> !BEFORE_1_16.contains(m) || m == SHIELD || m == COBWEB || m == LAVA_BUCKET || m == SWEET_BERRIES || m == CACTUS || n.endsWith("MINECART") || n.endsWith("_BOAT") || n.endsWith("_SHOVEL");
        };
    }
    private boolean banned(Material item, PotionType t) {
        String n = t.name();
        if (n.endsWith("TURTLE_MASTER")) return true;
        return switch (this) {
            case VANILLA -> false;
            case MINECART -> n.endsWith("HEALING") || t.getPotionEffects().stream().anyMatch(e -> e.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL);
            case BED -> item != TIPPED_ARROW && n.endsWith("HEALING");
            case DIA_VANILLA -> n.endsWith("POISON") || n.endsWith("LEAPING") || n.endsWith("SLOW_FALLING") || Set.of(PotionType.INFESTED, PotionType.OOZING, PotionType.WEAVING, PotionType.WIND_CHARGED).contains(t);
        };
    }
    /** The highest level of an enchantment an item may have; 0 if it is not allowed at all. */
    int max(Material item, Enchantment e) {
        boolean no = switch (this) {
            case VANILLA -> false;
            case MINECART -> e.equals(RIPTIDE);
            case BED -> e.equals(RIPTIDE) || item == ELYTRA;
            case DIA_VANILLA -> e.equals(SWIFT_SNEAK) || e.equals(SOUL_SPEED);
        };
        return no ? 0 : this == MINECART && (e.equals(PUNCH) || e.equals(KNOCKBACK)) ? 1 : e.getMaxLevel();
    }
    private int rockets() { return switch (this) { case VANILLA -> 24; case MINECART -> Integer.MAX_VALUE; case BED -> 32; case DIA_VANILLA -> 16; }; }
    /** The most of this item one kit may hold, apart from totems. */
    int limit(Material m) {
        if (m == FIREWORK_ROCKET) return rockets();
        if (this == VANILLA && m == RESPAWN_ANCHOR) return 64;
        if (this == MINECART && (m == EXPERIENCE_BOTTLE || m == COBWEB || m == WIND_CHARGE)) return 64;
        return Integer.MAX_VALUE;
    }
    private boolean inShulker(Material m) {
        boolean potion = m == POTION || m == SPLASH_POTION || m == LINGERING_POTION;
        return switch (this) {
            case MINECART -> potion || m == GOLDEN_APPLE || m.isBlock() || m.name().endsWith("MINECART");
            case DIA_VANILLA -> potion || m == END_CRYSTAL || m == OBSIDIAN || m == ENDER_PEARL || m == EXPERIENCE_BOTTLE;
            default -> true;
        };
    }

    /** Whether everything is on the item list of the Diamond Vanilla evaluation kit. */
    private static boolean evaluation(ItemStack i) {
        Material m = i.getType();
        if (m == SPLASH_POTION) return i.getItemMeta() instanceof PotionMeta p && (p.getBasePotionType() == PotionType.STRONG_STRENGTH || p.getBasePotionType() == PotionType.STRONG_SWIFTNESS);
        return Set.of(DIAMOND_HELMET, DIAMOND_CHESTPLATE, DIAMOND_LEGGINGS, DIAMOND_BOOTS, DIAMOND_SWORD, DIAMOND_PICKAXE, END_CRYSTAL, OBSIDIAN, ENDER_PEARL, TOTEM_OF_UNDYING, GOLDEN_APPLE, EXPERIENCE_BOTTLE).contains(m);
    }

    private static boolean armor(Material m) {
        String n = m.name();
        return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
    }
    private static boolean shulker(Material m) { return m.name().endsWith("SHULKER_BOX"); }
    private static String name(Material m) { return m.name().toLowerCase(Locale.ROOT).replace('_', ' '); }

    /** What is wrong with a kit, or null if it is fine. Looks inside shulker boxes and bundles too. */
    String problem(ItemStack... kit) {
        List<ItemStack> all = new ArrayList<>();
        for (ItemStack i : kit) {
            String bad = collect(i, false, all);
            if (bad != null) return bad;
        }
        Map<Material, Integer> count = new EnumMap<>(Material.class);
        int armor = 0, blast = 0, shulkers = 0;
        for (ItemStack i : all) {
            Material m = i.getType();
            String name = name(m);
            if (!obtainable(m)) return name + " cannot be obtained in survival";
            if (banned(m)) return name + (this == DIA_VANILLA && !BEFORE_1_16.contains(m) ? " did not exist before 1.16" : " is not allowed");
            if (i.getAmount() > i.getMaxStackSize()) return name + " is stacked too high";
            if (i.getItemMeta() instanceof PotionMeta p) {
                PotionType t = p.getBasePotionType();
                if (t != null && !obtainable(t)) return "luck potions cannot be obtained in survival";
                if (t != null && banned(m, t)) return name + " of " + t.name().toLowerCase(Locale.ROOT).replace("strong_", "").replace("long_", "").replace('_', ' ') + " is not allowed";
                if (p.hasCustomEffects()) return name + " has effects that cannot be obtained in survival";
            }
            if (i.hasItemMeta() && i.getItemMeta().isUnbreakable()) return name + " cannot be unbreakable";
            for (var e : i.getEnchantments().entrySet()) {
                Enchantment x = e.getKey();
                if (e.getValue() > x.getMaxLevel() || !x.canEnchantItem(i) || conflict(i, x) != null) return name + " has enchantments that cannot be obtained in survival";
                int max = max(m, x);
                if (e.getValue() > max) return x.getKey().getKey().replace('_', ' ') + (max == 0 ? "" : " above level " + max) + " is not allowed on " + name;
            }
            count.merge(m, i.getAmount(), Integer::sum);
            if (armor(m)) {
                armor += i.getAmount();
                if (i.containsEnchantment(BLAST_PROTECTION)) blast += i.getAmount();
            }
            if (shulker(m)) shulkers += i.getAmount();
        }
        for (var e : count.entrySet()) if (e.getValue() > limit(e.getKey())) return "at most " + limit(e.getKey()) + " " + name(e.getKey()) + ", you have " + e.getValue();
        if (armor > 4) return "at most 4 armor pieces, you have " + armor;
        if (this == DIA_VANILLA && blast > 1) return "at most one armor piece with blast protection";

        int totems = count.getOrDefault(TOTEM_OF_UNDYING, 0);
        boolean low = this == DIA_VANILLA ? all.stream().allMatch(KitRules::evaluation)
                : this == BED && !count.containsKey(ELYTRA) && !count.containsKey(SHIELD) && !count.containsKey(ENDER_CHEST) && count.getOrDefault(ENDER_PEARL, 0) <= 64 && shulkers <= 3;
        int most = switch (this) { case VANILLA -> Integer.MAX_VALUE; case MINECART -> 1; case BED -> low ? 8 : 6; case DIA_VANILLA -> low ? 12 : 8; };
        if (totems <= most) return null;
        String why = low || this == MINECART ? "" : this == BED ? " with an elytra, shield, ender chest, over 64 pearls or over 3 shulkers" : " with items that are not in the evaluation kit";
        return "at most " + most + " totem" + (most == 1 ? "" : "s") + why + ", you have " + totems;
    }

    /** The same item with every enchantment these rules forbid lowered or removed. */
    ItemStack fit(ItemStack i) {
        ItemStack out = i.clone();
        i.getEnchantments().forEach((e, level) -> {
            int max = max(i.getType(), e);
            if (max == 0) out.removeEnchantment(e); else if (level > max) out.addUnsafeEnchantment(e, max);
        });
        return out;
    }

    /** An enchantment already on the item that rules this one out. */
    static Enchantment conflict(ItemStack i, Enchantment x) {
        for (Enchantment o : i.getEnchantments().keySet()) if (!o.equals(x) && (o.conflictsWith(x) || x.conflictsWith(o))) return o;
        return null;
    }

    /** Lists an item and everything inside it. Returns what is wrong if something may not be in a shulker box. */
    private String collect(ItemStack i, boolean boxed, List<ItemStack> out) {
        if (i == null || i.isEmpty()) return null;
        if (boxed && !inShulker(i.getType())) return name(i.getType()) + " is not allowed in shulker boxes";
        out.add(i);
        boolean in = boxed || shulker(i.getType());
        List<ItemStack> inside = new ArrayList<>();
        if (i.getItemMeta() instanceof BlockStateMeta b && b.hasBlockState() && b.getBlockState() instanceof Container c) inside.addAll(Arrays.asList(c.getInventory().getContents()));
        if (i.getItemMeta() instanceof BundleMeta b) inside.addAll(b.getItems());
        for (ItemStack x : inside) {
            String bad = collect(x, in, out);
            if (bad != null) return bad;
        }
        return null;
    }
}
