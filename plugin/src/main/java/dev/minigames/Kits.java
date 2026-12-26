package dev.minigames;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.UseCooldown;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.*;

import java.io.File;
import java.io.IOException;
import java.util.*;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;
import static org.bukkit.potion.PotionType.*;

/** Duel kits. Admins can replace any of them in game with /mg setkit; players can save their own layout. */
final class Kits {
    enum Flag { BUILD, NO_REGEN, OLD_PVP, SUMO, BOXING, BEDS, BIG, COMBO, HUNGER, CUSTOM }
    record Kit(String id, String name, Material icon, String group, Set<Flag> flags, ItemStack[] items, List<PotionEffect> fx) {
        boolean has(Flag f) { return flags.contains(f); }
    }
    static final int SIZE = 41; // 0-35 storage, 36-39 boots to helmet, 40 offhand
    static final String MAIN = "MCTiers", SUB = "SubTiers", MORE = "More";

    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private final File file;
    private final YamlConfiguration custom;

    Kits(Main m) {
        file = new File(m.getDataFolder(), "kits.yml");
        custom = YamlConfiguration.loadConfiguration(file);
        define();
    }

    Collection<Kit> all() { return kits.values(); }
    Kit get(String id) { return kits.get(id); }

    ItemStack[] items(Kit k) {
        List<?> l = custom.getList(k.id);
        return l == null ? k.items : l.toArray(new ItemStack[SIZE]);
    }
    void override(String id, Player p) {
        custom.set(id, p == null ? null : Arrays.asList(snapshot(p)));
        try { custom.save(file); } catch (IOException e) { Main.get().getLogger().warning("Could not save kits: " + e.getMessage()); }
    }

    static ItemStack[] snapshot(Player p) {
        ItemStack[] out = new ItemStack[SIZE];
        for (int i = 0; i < SIZE; i++) {
            ItemStack s = p.getInventory().getItem(i);
            out[i] = s == null || s.isEmpty() ? null : s.clone();
        }
        return out;
    }

    /** Gives the kit in the player's saved layout, if that still holds the same items or, for a kit of their own, follows the rules. */
    void apply(Player p, Kit k) {
        ItemStack[] base = items(k), use = base;
        if (Main.get().stats.raw(p.getUniqueId(), "layout." + k.id) instanceof List<?> l && l.size() == SIZE) {
            ItemStack[] saved = l.toArray(new ItemStack[SIZE]);
            if (k.has(Flag.CUSTOM) ? KitRules.of(k.id).problem(saved) == null : same(saved, base)) use = saved;
        }
        for (int i = 0; i < SIZE; i++) p.getInventory().setItem(i, use[i] == null ? null : use[i].clone());
        for (PotionEffect e : k.fx) p.addPotionEffect(e);
        p.updateInventory();
    }

    static boolean same(ItemStack[] a, ItemStack[] b) { return count(a).equals(count(b)); }
    private static Map<ItemStack, Integer> count(ItemStack[] a) {
        Map<ItemStack, Integer> m = new HashMap<>();
        for (ItemStack i : a) if (i != null) m.merge(i.asOne(), i.getAmount(), Integer::sum);
        return m;
    }

    private final class B {
        final String id, name, group; final Material icon;
        final ItemStack[] it = new ItemStack[SIZE];
        final Set<Flag> flags = EnumSet.noneOf(Flag.class);
        final List<PotionEffect> fx = new ArrayList<>();
        B(String id, String name, Material icon, String group) { this.id = id; this.name = name; this.icon = icon; this.group = group; }
        B flags(Flag... f) { flags.addAll(List.of(f)); return this; }
        B fx(PotionEffectType t, int amp) { fx.add(new PotionEffect(t, PotionEffect.INFINITE_DURATION, amp, false, false)); return this; }
        B add(ItemStack... items) {
            for (ItemStack i : items) for (int s = 0; s < 36; s++) if (it[s] == null) { it[s] = i; break; }
            return this;
        }
        B add(int times, ItemStack i) { for (int k = 0; k < times; k++) add(i.clone()); return this; }
        /** Puts items in consecutive slots: 0-8 is the hotbar, 9-35 the rows above it from the top. */
        B set(int slot, ItemStack... items) { for (ItemStack i : items) it[slot++] = i; return this; }
        B times(int slot, int n, ItemStack i) { for (int k = 0; k < n; k++) it[slot + k] = i.clone(); return this; }
        /** Repeats the same items on several rows. */
        B rows(int n, int slot, ItemStack... items) { for (int r = 0; r < n; r++) for (int k = 0; k < items.length; k++) it[slot + r * 9 + k] = items[k].clone(); return this; }
        B fill(ItemStack i) { for (int s = 0; s < 36; s++) if (it[s] == null) it[s] = i.clone(); return this; }
        B off(ItemStack i) { it[40] = i; return this; }
        B armor(String mat, Object... e) {
            String[] parts = {"_BOOTS", "_LEGGINGS", "_CHESTPLATE", "_HELMET"};
            for (int i = 0; i < 4; i++) it[36 + i] = ench(of(Material.valueOf(mat + parts[i])), e);
            return this;
        }
        B boots(Object... e) { ench(it[36], e); return this; }
        B helmet(Object... e) { ench(it[39], e); return this; }
        B legs(Object... e) { ench(it[37], e); return this; }
        void done() { kits.put(id, new Kit(id, name, icon, group, flags, it, List.copyOf(fx))); }
    }

    private static ItemStack sword(Material m, int sharp) { return ench(of(m), SHARPNESS, sharp, UNBREAKING, 3); }
    private static ItemStack splash(PotionType t) { return pot(SPLASH_POTION, t, 1); }
    private static ItemStack drink(PotionType t) { return pot(POTION, t, 1); }

    private static ItemStack loaded(ItemStack crossbow) { return loaded(crossbow, of(ARROW)); }
    private static ItemStack loaded(ItemStack crossbow, ItemStack... shots) {
        crossbow.editMeta(CrossbowMeta.class, m -> m.setChargedProjectiles(List.of(shots)));
        return crossbow;
    }
    private static ItemStack rockets(int n, int flight) {
        ItemStack i = of(FIREWORK_ROCKET, n);
        i.editMeta(FireworkMeta.class, m -> m.setPower(flight));
        return i;
    }
    /** A shulker box full of splash potions: some strength, the rest speed. */
    private static ItemStack refill(int strength) {
        ItemStack[] l = new ItemStack[strength + 1];
        Arrays.fill(l, splash(STRONG_STRENGTH));
        l[strength] = splash(STRONG_SWIFTNESS);
        return box(SHULKER_BOX, l);
    }
    /** A shulker box with these items; the last one fills the remaining slots. */
    private static ItemStack box(Material type, ItemStack... items) {
        ItemStack i = of(type);
        i.editMeta(BlockStateMeta.class, m -> {
            ShulkerBox box = (ShulkerBox) m.getBlockState();
            for (int s = 0; s < 27; s++) box.getInventory().setItem(s, items[Math.min(s, items.length - 1)]);
            m.setBlockState(box);
        });
        return i;
    }

    /** MCTiers golden head: 5s Regeneration III, 2m Absorption I, eaten in 1s with a 10s cooldown. Not a head item, because that would be placed as a block. */
    @SuppressWarnings("UnstableApiUsage")
    private static ItemStack goldenHead(int n) {
        ItemStack i = item(POPPED_CHORUS_FRUIT, n, "<gold>Golden Head", "Hold right-click to eat");
        i.editMeta(m -> m.setItemModel(NamespacedKey.minecraft("gold_block")));
        i.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(1f).animation(ItemUseAnimation.EAT)
                .addEffect(ConsumeEffect.applyStatusEffects(List.of(new PotionEffect(PotionEffectType.REGENERATION, 100, 2), new PotionEffect(PotionEffectType.ABSORPTION, 2400, 0)), 1f)).build());
        i.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(10f).cooldownGroup(new NamespacedKey("minigames", "golden_head")).build());
        return i;
    }

    private void define() {
        // ---- MCTiers ----
        // Contents follow the testing kits posted in the MCTiers Discord servers. Slots follow the kit images mctiers.com
        // published in 2025 where they still fit.
        // MCTiers has no fixed Vanilla kit ("Bring Your Own"); players build their own in the kit room. The default is the example mctiers.io published.
        new B("vanilla", "Vanilla (Crystal)", END_CRYSTAL, MAIN).flags(Flag.BUILD, Flag.HUNGER, Flag.CUSTOM)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).helmet(AQUA_AFFINITY, 1, RESPIRATION, 3)
                .boots(SOUL_SPEED, 3, DEPTH_STRIDER, 3, FEATHER_FALLING, 4)
                .set(37, ench(of(NETHERITE_LEGGINGS), BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1, SWIFT_SNEAK, 3))
                .set(0, ench(sword(NETHERITE_SWORD, 5), SWEEPING_EDGE, 3, KNOCKBACK, 1), of(OBSIDIAN, 64), of(END_CRYSTAL, 64), of(RESPAWN_ANCHOR, 64), of(GLOWSTONE, 64), of(TOTEM_OF_UNDYING),
                        ench(of(NETHERITE_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3), of(GOLDEN_APPLE, 64), of(ENDER_PEARL, 16))
                .set(9, pot(TIPPED_ARROW, SLOW_FALLING, 64), splash(STRONG_STRENGTH)).set(15, ench(of(CROSSBOW), MULTISHOT, 1, QUICK_CHARGE, 3, UNBREAKING, 3), of(FIREWORK_ROCKET, 24), of(ENDER_PEARL, 16))
                .set(18, of(END_CRYSTAL, 64), splash(STRONG_SWIFTNESS)).set(24, ench(of(SHIELD), UNBREAKING, 3, MENDING, 1), ench(of(ELYTRA), UNBREAKING, 3, MENDING, 1), of(ENDER_PEARL, 16))
                .set(27, of(OBSIDIAN, 64), of(EXPERIENCE_BOTTLE, 64)).set(33, sword(NETHERITE_AXE, 5), ench(of(MACE), DENSITY, 5, WIND_BURST, 1, UNBREAKING, 3), of(ENDER_PEARL, 16))
                .fill(of(TOTEM_OF_UNDYING)).off(of(TOTEM_OF_UNDYING)).done();
        new B("uhc", "UHC", LAVA_BUCKET, MAIN).flags(Flag.BUILD, Flag.NO_REGEN)
                .armor("DIAMOND", PROTECTION, 3).set(37, ench(of(DIAMOND_LEGGINGS), PROTECTION, 2), ench(of(DIAMOND_CHESTPLATE), PROTECTION, 2))
                .set(0, ench(of(DIAMOND_SWORD), SHARPNESS, 3), ench(of(DIAMOND_AXE), EFFICIENCY, 3), goldenHead(2), of(GOLDEN_APPLE, 8), of(WATER_BUCKET), of(LAVA_BUCKET),
                        loaded(ench(of(CROSSBOW), PIERCING, 1)), of(OAK_PLANKS, 64), of(COBWEB, 8))
                .set(12, of(WATER_BUCKET), of(WATER_BUCKET), of(WATER_BUCKET)).set(17, of(ARROW, 10))
                .set(22, of(LAVA_BUCKET)).set(26, ench(of(BOW), POWER, 1))
                .set(31, ench(of(DIAMOND_PICKAXE), EFFICIENCY, 3)).set(35, of(OAK_PLANKS, 64)).off(of(SHIELD)).done();
        new B("pot", "Pot", SPLASH_POTION, MAIN).flags(Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3).set(0, ench(sword(DIAMOND_SWORD, 5), SWEEPING_EDGE, 3))
                .rows(3, 15, splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), splash(LONG_REGENERATION))
                .fill(splash(STRONG_HEALING)).off(of(COOKED_BEEF, 5)).done();
        new B("nethop", "NethPot", NETHERITE_HELMET, MAIN).flags(Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1)
                .set(0, ench(sword(NETHERITE_SWORD, 5), SWEEPING_EDGE, 3)).set(5, of(TOTEM_OF_UNDYING), splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH))
                .rows(2, 9, of(EXPERIENCE_BOTTLE, 64)).rows(2, 14, splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH))
                .times(27, 2, of(TOTEM_OF_UNDYING)).set(34, splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH))
                .fill(splash(STRONG_HEALING)).off(of(GOLDEN_APPLE, 64)).done();
        new B("smp", "SMP", NETHERITE_SWORD, MAIN).flags(Flag.BUILD, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).legs(SWIFT_SNEAK, 3).boots(FEATHER_FALLING, 4)
                .set(0, ench(of(NETHERITE_SWORD), SHARPNESS, 5, FIRE_ASPECT, 2, SWEEPING_EDGE, 3), of(GOLDEN_APPLE, 64), of(ENDER_PEARL, 16), ench(of(NETHERITE_AXE), SHARPNESS, 5), of(EXPERIENCE_BOTTLE, 64),
                        splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), splash(LONG_FIRE_RESISTANCE), of(TOTEM_OF_UNDYING))
                .times(9, 9, splash(STRONG_STRENGTH)).times(18, 9, splash(STRONG_SWIFTNESS))
                .set(27, ench(of(NETHERITE_SWORD), SHARPNESS, 5, FIRE_ASPECT, 2, SWEEPING_EDGE, 3, KNOCKBACK, 1), of(GOLDEN_APPLE, 64), of(ENDER_PEARL, 16))
                .times(30, 2, splash(STRONG_STRENGTH)).times(32, 2, splash(STRONG_SWIFTNESS)).times(34, 2, splash(LONG_FIRE_RESISTANCE))
                .off(ench(of(SHIELD), UNBREAKING, 3, MENDING, 1)).done();
        new B("sword", "Sword", DIAMOND_SWORD, MAIN).armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3)
                .set(36, ench(of(DIAMOND_BOOTS), PROTECTION, 3, UNBREAKING, 3), ench(of(DIAMOND_LEGGINGS), PROTECTION, 3, UNBREAKING, 3))
                .set(0, ench(of(DIAMOND_SWORD), UNBREAKING, 3)).done();
        new B("axe", "Axe", DIAMOND_AXE, MAIN).armor("DIAMOND")
                .set(0, of(DIAMOND_SWORD), of(DIAMOND_AXE), of(BOW), of(CROSSBOW)).set(8, of(ARROW, 6)).off(of(SHIELD)).done();
        ItemStack elytra = of(ELYTRA);
        elytra.editMeta(Damageable.class, m -> m.setDamage(ELYTRA.getMaxDurability() - 150)); // 150 durability left
        new B("mace", "Mace", MACE, MAIN).flags(Flag.HUNGER, Flag.BUILD)
                .armor("NETHERITE", PROTECTION, 4).boots(FEATHER_FALLING, 4)
                .set(0, sword(NETHERITE_SWORD, 5), sword(NETHERITE_AXE, 5), of(ENDER_PEARL, 16), of(GOLDEN_APPLE, 64), elytra, of(WIND_CHARGE, 64),
                        ench(of(MACE), DENSITY, 5, WIND_BURST, 1, UNBREAKING, 3), ench(of(MACE), BREACH, 4, UNBREAKING, 3), ench(of(SHIELD), UNBREAKING, 3, MENDING, 1))
                .rows(2, 9, of(ENDER_PEARL, 16)).times(10, 7, splash(STRONG_STRENGTH)).set(17, refill(13))
                .times(19, 7, splash(STRONG_SWIFTNESS)).set(26, of(GOLDEN_APPLE, 64))
                .times(27, 4, splash(STRONG_STRENGTH)).times(31, 3, splash(STRONG_SWIFTNESS)).set(34, of(WIND_CHARGE, 64), of(TOTEM_OF_UNDYING))
                .off(of(TOTEM_OF_UNDYING)).done();
        new B("spear_mace", "Spear Mace", NETHERITE_SPEAR, MAIN).flags(Flag.HUNGER, Flag.BUILD)
                .armor("NETHERITE", PROTECTION, 4).boots(FEATHER_FALLING, 4)
                .set(0, sword(NETHERITE_SWORD, 5), sword(NETHERITE_AXE, 5), ench(sword(NETHERITE_SPEAR, 5), LUNGE, 3), ench(of(MACE), DENSITY, 5, WIND_BURST, 1, UNBREAKING, 3),
                        of(ENDER_PEARL, 16), of(WIND_CHARGE, 64), of(GOLDEN_APPLE, 64), of(COOKED_BEEF, 64), ench(of(SHIELD), UNBREAKING, 3))
                .rows(3, 9, of(ENDER_PEARL, 16)).times(10, 7, splash(STRONG_STRENGTH)).set(17, refill(14))
                .times(19, 7, splash(STRONG_SWIFTNESS)).set(26, of(WIND_CHARGE, 64))
                .times(28, 3, splash(STRONG_STRENGTH)).times(31, 3, splash(STRONG_SWIFTNESS)).set(34, of(WIND_CHARGE, 64), of(TOTEM_OF_UNDYING))
                .off(of(TOTEM_OF_UNDYING)).done();

        // ---- SubTiers ----
        // Contents and slots follow the kit lists and images on subtiers.net/rankings/<mode>/info. Minecart, Diamond Vanilla
        // and Bed have rules there instead of a fixed kit; what the site leaves open is noted on each of them.
        new B("trident", "Trident", TRIDENT, SUB).flags(Flag.BUILD)
                .armor("GOLDEN", PROTECTION, 4, UNBREAKING, 3).boots(DEPTH_STRIDER, 3).set(39, of(TURTLE_HELMET))
                .set(0, ench(of(TRIDENT), LOYALTY, 1, UNBREAKING, 3), ench(of(GOLDEN_HOE), EFFICIENCY, 5, KNOCKBACK, 2), ench(of(TRIDENT), RIPTIDE, 3, UNBREAKING, 3), of(GOLDEN_APPLE, 6), of(COBWEB, 8),
                        of(PUFFERFISH_BUCKET), of(WATER_BUCKET), of(COBBLESTONE, 64), of(SPONGE, 6))
                .set(12, of(TOTEM_OF_UNDYING), of(WATER_BUCKET), of(PUFFERFISH_BUCKET))
                .set(21, ench(of(SHEARS), EFFICIENCY, 5, UNBREAKING, 3), of(WATER_BUCKET), of(PUFFERFISH_BUCKET))
                .set(30, ench(of(GOLDEN_PICKAXE), EFFICIENCY, 2, UNBREAKING, 3), of(WATER_BUCKET)).off(of(TOTEM_OF_UNDYING)).done();
        // No kit is published, only rules. This one is made up to fit the evaluation rules: 4 stacks of pearls, 8 totems, no elytra or shield.
        new B("bed", "Bed", RED_BED, SUB).flags(Flag.CUSTOM, Flag.BUILD, Flag.BEDS, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .set(37, ench(of(NETHERITE_LEGGINGS), BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1))
                .add(sword(NETHERITE_SWORD, 5), of(ENDER_PEARL, 16), of(OBSIDIAN, 64), of(RED_BED), of(GOLDEN_APPLE, 64), ench(of(NETHERITE_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3), of(EXPERIENCE_BOTTLE, 64))
                .add(3, of(ENDER_PEARL, 16)).add(2, splash(STRONG_STRENGTH)).add(2, splash(STRONG_SWIFTNESS)).add(7, of(TOTEM_OF_UNDYING)).fill(of(RED_BED)).off(of(TOTEM_OF_UNDYING)).done();
        // The example evaluation kit (below HT3). The site does not show the enchantments, potion levels or shulker contents.
        ItemStack carts = box(RED_SHULKER_BOX, of(RAIL, 64), of(CHERRY_PLANKS, 64), of(GOLDEN_APPLE, 64), splash(STRONG_STRENGTH), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), splash(STRONG_SWIFTNESS), of(TNT_MINECART));
        new B("minecart", "Minecart", TNT_MINECART, SUB).flags(Flag.CUSTOM, Flag.BUILD, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .set(37, ench(of(NETHERITE_LEGGINGS), BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1))
                .set(0, of(TNT_MINECART), of(RAIL, 64), sword(NETHERITE_SWORD, 5), of(ENDER_PEARL, 16), ench(of(BOW), POWER, 5, FLAME, 1, UNBREAKING, 3), sword(NETHERITE_AXE, 5), of(CHERRY_PLANKS, 64), of(COBWEB, 64), of(GOLDEN_APPLE, 64))
                .set(9, of(ARROW, 63), of(ENDER_PEARL, 16)).times(11, 4, of(TNT_MINECART)).set(15, of(EXPERIENCE_BOTTLE, 64), splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH))
                .set(18, carts, of(ENDER_PEARL, 16)).times(20, 4, of(TNT_MINECART))
                .set(27, carts.clone(), of(ENDER_PEARL, 16), ench(of(NETHERITE_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3)).times(30, 2, of(TNT_MINECART)).set(32, of(GOLDEN_APPLE, 64))
                .rows(2, 24, splash(LONG_FIRE_RESISTANCE), splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH)).off(of(TOTEM_OF_UNDYING)).done();
        new B("creeper", "Creeper", CREEPER_SPAWN_EGG, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("CHAINMAIL", PROTECTION, 3).boots(FEATHER_FALLING, 4)
                .set(0, ench(sword(STONE_SWORD, 5), FIRE_ASPECT, 2, KNOCKBACK, 2), of(CREEPER_SPAWN_EGG, 64), of(COBBLESTONE, 64), of(GOLDEN_APPLE, 64), of(ENDER_PEARL, 16), ench(of(CROSSBOW), QUICK_CHARGE, 1),
                        of(TNT, 32), of(SHIELD), ench(of(BOW), POWER, 1, PUNCH, 2))
                .set(9, pot(TIPPED_ARROW, STRONG_SLOWNESS, 10), of(CREEPER_SPAWN_EGG, 64)).set(13, of(TOTEM_OF_UNDYING))
                .set(18, pot(TIPPED_ARROW, STRONG_HARMING, 10), of(CREEPER_SPAWN_EGG, 64)).set(22, ench(of(GOLDEN_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3))
                .set(27, of(WATER_BUCKET), of(CREEPER_SPAWN_EGG, 64), of(COBBLESTONE, 64), ench(sword(STONE_AXE, 5), EFFICIENCY, 5), of(ENDER_PEARL, 16), of(COBWEB, 32))
                .fill(splash(WIND_CHARGED)).off(of(TOTEM_OF_UNDYING)).done();
        diamondSmp();
        // The example evaluation kit (LT3 and below). The site does not show the enchantments.
        new B("dia_crystal", "Diamond Vanilla", DIAMOND, SUB).flags(Flag.CUSTOM, Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .set(37, ench(of(DIAMOND_LEGGINGS), BLAST_PROTECTION, 4, UNBREAKING, 3, MENDING, 1))
                .set(0, of(END_CRYSTAL, 64), of(OBSIDIAN, 64), splash(STRONG_SWIFTNESS), ench(sword(DIAMOND_SWORD, 5), KNOCKBACK, 1), of(ENDER_PEARL, 16), ench(of(DIAMOND_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3),
                        splash(STRONG_STRENGTH), of(TOTEM_OF_UNDYING), of(GOLDEN_APPLE, 64))
                .rows(2, 9, of(ENDER_PEARL, 16), of(ENDER_PEARL, 16), of(EXPERIENCE_BOTTLE, 64)).set(27, of(END_CRYSTAL, 64), of(OBSIDIAN, 64), of(EXPERIENCE_BOTTLE, 64))
                .set(16, splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS)).set(24, splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS))
                .set(33, splash(STRONG_STRENGTH), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS)).fill(of(TOTEM_OF_UNDYING)).off(of(TOTEM_OF_UNDYING)).done();
        // The image shows both crossbows loaded, but not with what: Harming is an assumption.
        ItemStack harming = pot(TIPPED_ARROW, STRONG_HARMING, 1);
        new B("elytra", "Elytra", ELYTRA, SUB).flags(Flag.BIG, Flag.BUILD, Flag.HUNGER)
                .set(38, unbreakable(of(ELYTRA)))
                .set(0, ench(sword(NETHERITE_SWORD, 5), LOOTING, 3, FIRE_ASPECT, 2, MENDING, 1), loaded(ench(of(CROSSBOW), PIERCING, 4, QUICK_CHARGE, 3, UNBREAKING, 3, MENDING, 1), harming), of(GOLDEN_APPLE, 64),
                        ench(of(BOW), POWER, 5, FLAME, 1, PUNCH, 2, UNBREAKING, 3, INFINITY, 1), rockets(24, 1), of(ENDER_PEARL, 16),
                        loaded(ench(of(CROSSBOW), MULTISHOT, 1, QUICK_CHARGE, 3, UNBREAKING, 3, MENDING, 1), harming, harming, harming), ench(of(SHIELD), UNBREAKING, 3, MENDING, 1), splash(STRONG_STRENGTH))
                .set(9, pot(TIPPED_ARROW, STRONG_HARMING, 64), of(ARROW)).times(12, 3, of(TOTEM_OF_UNDYING)).set(22, rockets(12, 3), of(COBWEB, 64))
                .set(27, ench(sword(NETHERITE_AXE, 5), EFFICIENCY, 5, MENDING, 1)).set(30, of(WIND_CHARGE, 64), rockets(16, 2), of(OAK_PLANKS, 64))
                .rows(3, 15, splash(STRONG_STRENGTH), splash(STRONG_STRENGTH), splash(STRONG_STRENGTH)).off(of(TOTEM_OF_UNDYING)).done();
        new B("manhunt", "Manhunt", COMPASS, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .set(36, ench(of(IRON_BOOTS), PROTECTION, 2), ench(of(DIAMOND_LEGGINGS), BLAST_PROTECTION, 1), ench(of(DIAMOND_CHESTPLATE), PROTECTION, 1), ench(of(IRON_HELMET), PROTECTION, 2))
                .set(0, ench(of(IRON_AXE), EFFICIENCY, 1), ench(of(IRON_SWORD), SHARPNESS, 1), of(LAVA_BUCKET), of(CROSSBOW), of(COBWEB, 16), of(WATER_BUCKET), of(COOKED_PORKCHOP, 28), of(ENDER_PEARL, 4), of(COBBLESTONE, 64))
                .set(9, ench(of(GOLDEN_SWORD), KNOCKBACK, 2), of(SHEARS), ench(of(IRON_SHOVEL), EFFICIENCY, 1)).set(13, of(PUFFERFISH_BUCKET)).set(15, of(REDSTONE_BLOCK, 16), of(TNT, 24), of(SLIME_BLOCK, 32))
                .set(18, of(FISHING_ROD)).set(20, of(BOW)).set(24, of(SPONGE, 7)).set(26, of(POINTED_DRIPSTONE, 18))
                .set(27, of(FLINT_AND_STEEL), of(ARROW, 8), ench(of(DIAMOND_PICKAXE), EFFICIENCY, 1)).set(33, of(GOLDEN_APPLE, 3), of(OAK_LOG, 48), of(OAK_PLANKS, 64)).off(of(SHIELD)).done();
        B og = new B("og_vanilla", "OG Vanilla", GOLDEN_APPLE, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3).helmet(RESPIRATION, 3, AQUA_AFFINITY, 1).boots(DEPTH_STRIDER, 3, FEATHER_FALLING, 4);
        og.set(0, ench(sword(DIAMOND_SWORD, 5), FIRE_ASPECT, 2, SWEEPING_EDGE, 3), ench(of(BOW), POWER, 5, FLAME, 1, PUNCH, 2, INFINITY, 1), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), of(ENDER_PEARL, 16),
                        splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS), splash(STRONG_STRENGTH), splash(STRONG_SWIFTNESS))
                .set(9, og.it[39].clone(), og.it[38].clone(), og.it[37].clone(), og.it[36].clone(), ench(of(DIAMOND_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3, SILK_TOUCH, 1), of(ARROW), of(GOLDEN_APPLE, 64))
                .times(16, 2, splash(LONG_FIRE_RESISTANCE)).rows(2, 18, of(ENDER_PEARL, 16), of(ENDER_PEARL, 16)).times(20, 7, splash(STRONG_STRENGTH)).times(29, 7, splash(STRONG_SWIFTNESS))
                .off(of(GOLDEN_APPLE, 64)).done();
        new B("speed", "Speed", SUGAR, SUB).fx(PotionEffectType.SPEED, 1).armor("DIAMOND", PROTECTION, 3).set(37, ench(of(IRON_LEGGINGS), PROTECTION, 3))
                .set(0, of(DIAMOND_SWORD)).done();
        new B("bow", "Bow", BOW, SUB).flags(Flag.NO_REGEN).armor("IRON", PROJECTILE_PROTECTION, 1, UNBREAKING, 3)
                .set(0, ench(of(BOW), INFINITY, 1, UNBREAKING, 3)).set(17, of(ARROW)).done();
        new B("debuff", "DeBuff", FERMENTED_SPIDER_EYE, SUB).flags(Flag.HUNGER).armor("LEATHER", PROTECTION, 2).boots(FEATHER_FALLING, 4)
                .set(0, of(WOODEN_SWORD), of(CROSSBOW), drink(STRONG_SWIFTNESS), splash(STRONG_SLOWNESS), splash(STRONG_POISON), of(ENDER_PEARL, 16))
                .rows(3, 9, drink(STRONG_HEALING), splash(STRONG_REGENERATION), drink(LONG_REGENERATION), splash(STRONG_SLOWNESS), splash(STRONG_POISON))
                .set(12, of(ARROW, 8), splash(LONG_POISON)).set(29, drink(STRONG_SWIFTNESS))
                .fill(splash(STRONG_HARMING)).off(of(GOLDEN_CARROT, 5)).done();

        // ---- More ----
        new B("sumo", "Sumo", SLIME_BALL, MORE).flags(Flag.SUMO, Flag.OLD_PVP).done();
        new B("boxing", "Boxing", IRON_SWORD, MORE).flags(Flag.BOXING, Flag.OLD_PVP).fx(PotionEffectType.SPEED, 1).add(unbreakable(of(DIAMOND_SWORD))).done();
        new B("nodebuff", "NoDebuff 1.8", POTION, MORE).flags(Flag.OLD_PVP, Flag.HUNGER).armor("DIAMOND", PROTECTION, 2, UNBREAKING, 3)
                .add(ench(of(DIAMOND_SWORD), SHARPNESS, 3, FIRE_ASPECT, 2, UNBREAKING, 3), of(ENDER_PEARL, 16)).add(3, drink(STRONG_SWIFTNESS)).add(drink(LONG_FIRE_RESISTANCE)).fill(splash(STRONG_HEALING)).off(of(COOKED_BEEF, 64)).done();
        new B("builduhc", "BuildUHC 1.8", OAK_PLANKS, MORE).flags(Flag.OLD_PVP, Flag.BUILD, Flag.NO_REGEN).armor("DIAMOND", PROTECTION, 2)
                .add(ench(of(DIAMOND_SWORD), SHARPNESS, 3), of(FISHING_ROD), ench(of(BOW), POWER, 3), of(WATER_BUCKET), of(LAVA_BUCKET), of(GOLDEN_APPLE, 6), of(OAK_PLANKS, 64), of(COBBLESTONE, 64), of(DIAMOND_PICKAXE), of(ARROW, 20), of(WATER_BUCKET), of(LAVA_BUCKET)).done();
        new B("classic", "Classic", IRON_CHESTPLATE, MORE).flags(Flag.OLD_PVP).armor("IRON").add(of(IRON_SWORD), of(FISHING_ROD), of(BOW), of(FLINT_AND_STEEL), of(ARROW, 5)).done();
        new B("gapple", "Gapple", GOLDEN_APPLE, MORE).flags(Flag.OLD_PVP).fx(PotionEffectType.SPEED, 1).fx(PotionEffectType.STRENGTH, 0).armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3)
                .add(sword(DIAMOND_SWORD, 5), of(ENCHANTED_GOLDEN_APPLE, 32)).done();
        new B("combo", "Combo", FEATHER, MORE).flags(Flag.OLD_PVP, Flag.COMBO).fx(PotionEffectType.SPEED, 1).armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3)
                .add(sword(DIAMOND_SWORD, 3), of(ENCHANTED_GOLDEN_APPLE, 32)).done();
        new B("spear", "Spear", DIAMOND_SPEAR, MORE).armor("DIAMOND", PROTECTION, 3)
                .add(ench(of(DIAMOND_SPEAR), LUNGE, 3, UNBREAKING, 3), of(DIAMOND_AXE), of(GOLDEN_APPLE, 8)).off(of(SHIELD)).done();
    }

    private void diamondSmp() {
        ItemStack s = splash(STRONG_STRENGTH), v = splash(LONG_SWIFTNESS), f = splash(LONG_FIRE_RESISTANCE);
        new B("dia_smp", "Diamond SMP", DIAMOND_CHESTPLATE, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4, DEPTH_STRIDER, 3).legs(SWIFT_SNEAK, 3)
                .set(0, ench(sword(DIAMOND_SWORD, 5), FIRE_ASPECT, 2), sword(DIAMOND_AXE, 5), of(ENDER_PEARL, 12), of(GOLDEN_APPLE, 64), of(COBWEB, 48), of(TOTEM_OF_UNDYING), s.clone(), v.clone(), f.clone())
                .set(9, ench(of(NETHERITE_PICKAXE), SILK_TOUCH, 1, EFFICIENCY, 5, UNBREAKING, 3, MENDING, 1), of(OAK_LOG, 64)).times(11, 4, of(WATER_BUCKET))
                .set(27, of(EXPERIENCE_BOTTLE, 64), of(CHORUS_FRUIT, 3)).set(30, of(GOLDEN_APPLE, 64))
                .rows(2, 25, v, f).fill(s).off(ench(of(SHIELD), UNBREAKING, 3, MENDING, 1)).done();
    }
}
