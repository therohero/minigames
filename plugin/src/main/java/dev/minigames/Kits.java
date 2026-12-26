package dev.minigames;

import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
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
    enum Flag { BUILD, NO_REGEN, OLD_PVP, SUMO, BOXING, BEDS, BIG, COMBO, HUNGER }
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

    /** Gives the kit in the player's saved layout, if that layout still holds the same items. */
    void apply(Player p, Kit k) {
        ItemStack[] base = items(k), use = base;
        if (Main.get().stats.raw(p.getUniqueId(), "layout." + k.id) instanceof List<?> l && l.size() == SIZE) {
            ItemStack[] saved = l.toArray(new ItemStack[SIZE]);
            if (same(saved, base)) use = saved;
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
        B fill(ItemStack i) { for (int s = 0; s < 36; s++) if (it[s] == null) it[s] = i.clone(); return this; }
        B off(ItemStack i) { it[40] = i; return this; }
        B armor(String mat, Object... e) {
            String[] parts = {"_BOOTS", "_LEGGINGS", "_CHESTPLATE", "_HELMET"};
            for (int i = 0; i < 4; i++) it[36 + i] = ench(of(Material.valueOf(mat + parts[i])), e);
            return this;
        }
        B boots(Object... e) { ench(it[36], e); return this; }
        B legs(Object... e) { ench(it[37], e); return this; }
        void done() { kits.put(id, new Kit(id, name, icon, group, flags, it, List.copyOf(fx))); }
    }

    private static ItemStack sword(Material m, int sharp) { return ench(of(m), SHARPNESS, sharp, UNBREAKING, 3); }
    private static ItemStack splash(PotionType t) { return pot(SPLASH_POTION, t, 1); }
    private static ItemStack drink(PotionType t) { return pot(POTION, t, 1); }

    private void define() {
        // ---- MCTiers ----
        new B("vanilla", "Vanilla (Crystal)", END_CRYSTAL, MAIN).flags(Flag.BUILD, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .add(ench(sword(NETHERITE_SWORD, 5), KNOCKBACK, 1), of(ENDER_PEARL, 16), of(OBSIDIAN, 64), of(END_CRYSTAL, 64), of(RESPAWN_ANCHOR, 64), of(GLOWSTONE, 64),
                        of(GOLDEN_APPLE, 64), of(TOTEM_OF_UNDYING), ench(of(NETHERITE_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3),
                        ench(of(CROSSBOW), QUICK_CHARGE, 3, PIERCING, 4), pot(TIPPED_ARROW, SLOW_FALLING, 64), of(SHIELD), of(OBSIDIAN, 64), of(END_CRYSTAL, 64),
                        of(EXPERIENCE_BOTTLE, 64), of(EXPERIENCE_BOTTLE, 64))
                .add(3, of(ENDER_PEARL, 16)).add(3, splash(STRONG_STRENGTH)).add(3, splash(STRONG_SWIFTNESS)).fill(of(TOTEM_OF_UNDYING))
                .off(of(TOTEM_OF_UNDYING)).done();
        new B("uhc", "UHC", LAVA_BUCKET, MAIN).flags(Flag.BUILD, Flag.NO_REGEN)
                .armor("DIAMOND", PROTECTION, 3)
                .add(ench(of(DIAMOND_SWORD), SHARPNESS, 4), ench(of(DIAMOND_AXE), SHARPNESS, 1), ench(of(BOW), POWER, 1), ench(of(CROSSBOW), PIERCING, 1), of(WATER_BUCKET), of(LAVA_BUCKET),
                        of(COBWEB, 8), of(OAK_PLANKS, 64), of(GOLDEN_APPLE, 13), ench(of(DIAMOND_PICKAXE), EFFICIENCY, 3), of(COBBLESTONE, 64), of(WATER_BUCKET), of(LAVA_BUCKET), of(ARROW, 16))
                .off(of(SHIELD)).done();
        new B("pot", "Pot", SPLASH_POTION, MAIN).flags(Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3)
                .add(sword(DIAMOND_SWORD, 5)).add(2, drink(STRONG_SWIFTNESS)).add(2, drink(STRONG_STRENGTH)).add(splash(STRONG_REGENERATION))
                .add(2, drink(STRONG_SWIFTNESS)).add(2, drink(STRONG_STRENGTH)).fill(splash(STRONG_HEALING)).off(of(COOKED_BEEF, 32)).done();
        new B("nethop", "NethOP", NETHERITE_HELMET, MAIN).flags(Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1)
                .add(ench(sword(NETHERITE_SWORD, 5), FIRE_ASPECT, 2), of(TOTEM_OF_UNDYING), of(GOLDEN_APPLE, 64), of(EXPERIENCE_BOTTLE, 64), of(EXPERIENCE_BOTTLE, 64))
                .add(3, drink(STRONG_SWIFTNESS)).add(3, drink(STRONG_STRENGTH)).add(2, of(TOTEM_OF_UNDYING)).fill(splash(STRONG_HEALING)).off(of(TOTEM_OF_UNDYING)).done();
        smp("smp", "SMP", NETHERITE_SWORD, MAIN, "NETHERITE");
        new B("sword", "Sword", DIAMOND_SWORD, MAIN).armor("DIAMOND", PROTECTION, 3).add(of(DIAMOND_SWORD)).done();
        new B("axe", "Axe", DIAMOND_AXE, MAIN).armor("DIAMOND")
                .add(of(DIAMOND_AXE), of(DIAMOND_SWORD), of(CROSSBOW), of(BOW), of(ARROW, 6)).off(of(SHIELD)).done();
        new B("mace", "Mace", MACE, MAIN).flags(Flag.HUNGER, Flag.BUILD)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .add(sword(NETHERITE_SWORD, 5), ench(sword(NETHERITE_AXE, 5)), ench(of(MACE), DENSITY, 5, WIND_BURST, 1, UNBREAKING, 3), ench(of(MACE), BREACH, 4, UNBREAKING, 3),
                        of(WIND_CHARGE, 64), of(ENDER_PEARL, 16), of(GOLDEN_APPLE, 64), ench(of(ELYTRA), UNBREAKING, 3), of(SHIELD), of(WIND_CHARGE, 64), of(WIND_CHARGE, 64), of(EXPERIENCE_BOTTLE, 64))
                .add(3, of(ENDER_PEARL, 16)).add(4, splash(STRONG_STRENGTH)).add(4, splash(STRONG_SWIFTNESS)).add(3, of(TOTEM_OF_UNDYING)).off(of(TOTEM_OF_UNDYING)).done();

        // ---- SubTiers ----
        new B("trident", "Trident", TRIDENT, SUB).armor("DIAMOND", PROTECTION, 3)
                .add(ench(of(TRIDENT), LOYALTY, 3, IMPALING, 5, UNBREAKING, 3), ench(of(TRIDENT), RIPTIDE, 3, UNBREAKING, 3), of(WATER_BUCKET), of(GOLDEN_APPLE, 8)).flags(Flag.BUILD).off(of(SHIELD)).done();
        new B("bed", "Bed", RED_BED, SUB).flags(Flag.BUILD, Flag.BEDS, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).legs(BLAST_PROTECTION, 4)
                .add(sword(NETHERITE_SWORD, 5), of(ENDER_PEARL, 16), of(OBSIDIAN, 64), of(GOLDEN_APPLE, 64), ench(of(NETHERITE_PICKAXE), EFFICIENCY, 5), of(EXPERIENCE_BOTTLE, 64))
                .add(2, splash(STRONG_STRENGTH)).add(2, splash(STRONG_SWIFTNESS)).add(6, of(TOTEM_OF_UNDYING)).fill(of(RED_BED)).off(of(TOTEM_OF_UNDYING)).done();
        new B("minecart", "Minecart", TNT_MINECART, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3).legs(BLAST_PROTECTION, 4)
                .add(sword(NETHERITE_SWORD, 5), sword(NETHERITE_AXE, 5), ench(of(BOW), POWER, 5, FLAME, 1, INFINITY, 1), of(RAIL, 64), of(TNT_MINECART), of(GOLDEN_APPLE, 64), of(ENDER_PEARL, 16),
                        of(COBWEB, 32), of(FLINT_AND_STEEL), of(ARROW, 16), ench(of(CROSSBOW), QUICK_CHARGE, 3))
                .add(5, of(TOTEM_OF_UNDYING)).add(2, splash(STRONG_STRENGTH)).add(2, splash(STRONG_SWIFTNESS)).fill(of(TNT_MINECART)).off(of(SHIELD)).done();
        new B("creeper", "Creeper", CREEPER_SPAWN_EGG, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 3, UNBREAKING, 3).legs(BLAST_PROTECTION, 3)
                .add(sword(DIAMOND_SWORD, 3), of(CREEPER_SPAWN_EGG, 64), of(FLINT_AND_STEEL), of(GOLDEN_APPLE, 16), of(ENDER_PEARL, 8), of(COBBLESTONE, 64), of(DIAMOND_PICKAXE), of(CREEPER_SPAWN_EGG, 64)).off(of(SHIELD)).done();
        smp("dia_smp", "Diamond SMP", DIAMOND_CHESTPLATE, SUB, "DIAMOND");
        new B("dia_crystal", "Diamond Vanilla", DIAMOND, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .add(ench(sword(DIAMOND_SWORD, 5), KNOCKBACK, 1), of(ENDER_PEARL, 16), of(OBSIDIAN, 64), of(END_CRYSTAL, 64), of(RESPAWN_ANCHOR, 64), of(GLOWSTONE, 64), of(GOLDEN_APPLE, 64), of(TOTEM_OF_UNDYING),
                        ench(of(DIAMOND_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3), of(EXPERIENCE_BOTTLE, 64), of(EXPERIENCE_BOTTLE, 64), of(END_CRYSTAL, 64), of(OBSIDIAN, 64))
                .add(3, of(ENDER_PEARL, 16)).add(3, splash(STRONG_STRENGTH)).add(3, splash(STRONG_SWIFTNESS)).fill(of(TOTEM_OF_UNDYING)).off(of(TOTEM_OF_UNDYING)).done();
        new B("elytra", "Elytra", ELYTRA, SUB).flags(Flag.BIG, Flag.HUNGER)
                .armor("NETHERITE", PROTECTION, 4, UNBREAKING, 3).boots(FEATHER_FALLING, 4)
                .add(sword(NETHERITE_SWORD, 5), of(FIREWORK_ROCKET, 64), ench(of(BOW), POWER, 5, INFINITY, 1), of(GOLDEN_APPLE, 32), of(NETHERITE_CHESTPLATE), of(ENDER_PEARL, 16), of(FIREWORK_ROCKET, 64), of(FIREWORK_ROCKET, 64), of(ARROW, 1), of(TOTEM_OF_UNDYING))
                .off(of(TOTEM_OF_UNDYING)).done();
        kits.get("elytra").items[38] = ench(of(ELYTRA), UNBREAKING, 3);
        new B("manhunt", "Manhunt", COMPASS, SUB).flags(Flag.BUILD, Flag.HUNGER, Flag.NO_REGEN)
                .armor("IRON").add(of(IRON_SWORD), of(IRON_AXE), of(BOW), of(WATER_BUCKET), of(LAVA_BUCKET), of(COBBLESTONE, 64), of(COOKED_BEEF, 16), of(GOLDEN_APPLE, 3), of(ENDER_PEARL, 4),
                        of(IRON_PICKAXE), of(ARROW, 24), of(TNT, 8), of(FLINT_AND_STEEL), of(OAK_BOAT), of(OAK_PLANKS, 64)).off(of(SHIELD)).done();
        new B("og_vanilla", "OG Vanilla", ENCHANTED_GOLDEN_APPLE, SUB).flags(Flag.BUILD, Flag.HUNGER)
                .armor("DIAMOND", PROTECTION, 4, UNBREAKING, 3, MENDING, 1).legs(BLAST_PROTECTION, 4)
                .add(sword(DIAMOND_SWORD, 5), of(ENDER_PEARL, 16), of(OBSIDIAN, 64), of(END_CRYSTAL, 64), of(ENCHANTED_GOLDEN_APPLE, 64), ench(of(DIAMOND_PICKAXE), EFFICIENCY, 5, UNBREAKING, 3), of(EXPERIENCE_BOTTLE, 64), of(COBWEB, 16), of(OBSIDIAN, 64), of(END_CRYSTAL, 64), of(EXPERIENCE_BOTTLE, 64))
                .add(2, drink(STRONG_STRENGTH)).add(2, drink(STRONG_SWIFTNESS)).fill(of(TOTEM_OF_UNDYING)).off(of(TOTEM_OF_UNDYING)).done();
        new B("speed", "Speed", SUGAR, SUB).fx(PotionEffectType.SPEED, 1).armor("DIAMOND", PROTECTION, 2, UNBREAKING, 3)
                .add(ench(of(DIAMOND_SWORD), SHARPNESS, 2), of(GOLDEN_APPLE, 8)).done();
        new B("bow", "Bow", BOW, SUB).armor("DIAMOND", PROTECTION, 2)
                .add(ench(of(BOW), POWER, 2, INFINITY, 1), ench(of(CROSSBOW), QUICK_CHARGE, 1), of(GOLDEN_APPLE, 5), of(ARROW, 64)).done();
        new B("debuff", "DeBuff", FERMENTED_SPIDER_EYE, SUB).flags(Flag.HUNGER).armor("DIAMOND", PROTECTION, 3, UNBREAKING, 3)
                .add(sword(DIAMOND_SWORD, 4), of(ENDER_PEARL, 16)).add(3, splash(STRONG_POISON)).add(3, splash(LONG_SLOWNESS)).add(2, splash(LONG_WEAKNESS))
                .add(3, drink(STRONG_SWIFTNESS)).add(2, of(MILK_BUCKET)).fill(splash(STRONG_HEALING)).off(of(COOKED_BEEF, 32)).done();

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

    private void smp(String id, String name, Material icon, String group, String mat) {
        new B(id, name, icon, group).flags(Flag.BUILD, Flag.HUNGER)
                .armor(mat, PROTECTION, 4, UNBREAKING, 3, MENDING, 1).boots(FEATHER_FALLING, 4)
                .add(ench(sword(Material.valueOf(mat + "_SWORD"), 5), FIRE_ASPECT, 2), sword(Material.valueOf(mat + "_AXE"), 5), of(ENDER_PEARL, 16), of(GOLDEN_APPLE, 64), of(COBWEB, 16), of(TOTEM_OF_UNDYING),
                        of(EXPERIENCE_BOTTLE, 64), of(EXPERIENCE_BOTTLE, 64), of(WATER_BUCKET), of(ENDER_PEARL, 16))
                .add(3, splash(STRONG_STRENGTH)).add(3, splash(STRONG_SWIFTNESS)).add(2, splash(LONG_FIRE_RESISTANCE)).off(of(SHIELD)).done();
    }
}
