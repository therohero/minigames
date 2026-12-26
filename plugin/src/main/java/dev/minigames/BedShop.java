package dev.minigames;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

import java.util.*;
import java.util.function.*;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;

/** BedWars item shop and team upgrades. Prices follow Hypixel. */
final class BedShop {
    private record Offer(ItemStack icon, String name, int cost, Material coin, BooleanSupplier buy, String note) {}
    private final BedWars g;
    private static final Map<String, Material> TABS = new LinkedHashMap<>();
    static {
        TABS.put("Quick Buy", NETHER_STAR); TABS.put("Blocks", TERRACOTTA); TABS.put("Melee", GOLDEN_SWORD); TABS.put("Armor", CHAINMAIL_BOOTS); TABS.put("Tools", STONE_PICKAXE);
        TABS.put("Ranged", BOW); TABS.put("Potions", BREWING_STAND); TABS.put("Utility", TNT);
    }
    BedShop(BedWars g) { this.g = g; }

    private static String coin(Material m, int n) {
        return switch (m) { case IRON_INGOT -> "<white>" + n + " Iron"; case GOLD_INGOT -> "<gold>" + n + " Gold"; case DIAMOND -> "<aqua>" + n + " Diamond"; default -> "<dark_green>" + n + " Emerald"; };
    }
    private boolean pay(Player p, Material m, int n) {
        if (!p.getInventory().containsAtLeast(of(m), n)) { msg(p, "<red>You need " + coin(m, n) + "<red>."); sound(p, Sound.ENTITY_VILLAGER_NO, 1); return false; }
        p.getInventory().removeItem(of(m, n));
        return true;
    }

    private Offer item(Player p, ItemStack i, String name, int cost, Material coin) {
        return new Offer(i, name, cost, coin, () -> { give(p, i.clone()); return true; }, null);
    }
    private Offer sword(Player p, ItemStack i, String name, int cost, Material coin) {
        return new Offer(i, name, cost, coin, () -> {
            p.getInventory().remove(WOODEN_SWORD);
            give(p, unbreakable(i.clone()));
            g.enchant(p);
            return true;
        }, null);
    }
    private Offer armor(Player p, int tier, String name, int cost, Material coin) {
        var gear = g.gear.get(p);
        return new Offer(of(Material.valueOf(BedWars.ARMOR[tier] + "_BOOTS")), name, cost, coin, () -> {
            if (gear.armor >= tier) { msg(p, "<red>You already have this or better."); return false; }
            gear.armor = tier; g.armor(p); return true;
        }, "Permanent leggings and boots");
    }
    private Offer tool(Player p, boolean pick) {
        var gear = g.gear.get(p);
        int lvl = pick ? gear.pick : gear.axe, show = Math.min(3, lvl);
        int[] cost = {10, 10, 3, 6};
        return new Offer(ench(of((pick ? BedWars.PICKS : BedWars.AXES)[show]), Enchantment.EFFICIENCY, (pick ? BedWars.PICK_EFF : BedWars.AXE_EFF)[show]),
                (pick ? "Pickaxe" : "Axe") + " tier " + (show + 1), cost[show], show < 2 ? IRON_INGOT : GOLD_INGOT, () -> {
            if (lvl >= 4) { msg(p, "<red>Already at the highest tier."); return false; }
            if (pick) gear.pick++; else gear.axe++;
            g.tools(p); return true;
        }, "Drops one tier when you die");
    }

    private List<Offer> offers(Player p, String tab) {
        BedWars.C c = g.team(p).c;
        Offer wool = item(p, of(c.of("WOOL"), 16), "Wool", 4, IRON_INGOT);
        Offer iron = sword(p, of(IRON_SWORD), "Iron Sword", 7, GOLD_INGOT), stone = sword(p, of(STONE_SWORD), "Stone Sword", 10, IRON_INGOT);
        Offer shears = new Offer(of(SHEARS), "Shears", 20, IRON_INGOT, () -> { var x = g.gear.get(p); if (x.shears) { msg(p, "<red>You already have shears."); return false; } x.shears = true; g.tools(p); return true; }, "Permanent");
        Offer gap = item(p, of(GOLDEN_APPLE), "Golden Apple", 3, GOLD_INGOT), fire = item(p, U.item(FIRE_CHARGE, 1, "<gold>Fireball"), "Fireball", 40, IRON_INGOT), tnt = item(p, of(TNT), "TNT", 4, GOLD_INGOT);
        Offer end = item(p, of(END_STONE, 12), "End Stone", 24, IRON_INGOT), planks = item(p, of(OAK_PLANKS, 16), "Wood", 4, GOLD_INGOT);
        Offer bow = item(p, unbreakable(of(BOW)), "Bow", 12, GOLD_INGOT), arrows = item(p, of(ARROW, 6), "Arrows", 2, GOLD_INGOT);
        Offer pearl = item(p, of(ENDER_PEARL), "Ender Pearl", 4, EMERALD);
        Offer speed = item(p, potFx(POTION, "<aqua>Speed II (45s)", Color.AQUA, new PotionEffect(PotionEffectType.SPEED, 900, 1)), "Speed II (45s)", 1, EMERALD);
        Offer jump = item(p, potFx(POTION, "<green>Jump Boost V (45s)", Color.LIME, new PotionEffect(PotionEffectType.JUMP_BOOST, 900, 4)), "Jump Boost V (45s)", 1, EMERALD);
        Offer invis = item(p, potFx(POTION, "<gray>Invisibility (30s)", Color.SILVER, new PotionEffect(PotionEffectType.INVISIBILITY, 600, 0)), "Invisibility (30s)", 2, EMERALD);
        return switch (tab) {
            case "Blocks" -> List.of(wool, item(p, of(c.of("TERRACOTTA"), 16), "Hardened Clay", 12, IRON_INGOT), item(p, of(c.of("STAINED_GLASS"), 4), "Blast-Proof Glass", 12, IRON_INGOT), end,
                    item(p, of(LADDER, 8), "Ladder", 4, IRON_INGOT), planks, item(p, of(OBSIDIAN, 4), "Obsidian", 4, EMERALD));
            case "Melee" -> List.of(stone, iron, sword(p, of(DIAMOND_SWORD), "Diamond Sword", 4, EMERALD), item(p, ench(of(STICK), Enchantment.KNOCKBACK, 1), "Knockback Stick", 5, GOLD_INGOT));
            case "Armor" -> List.of(armor(p, 1, "Chainmail Armor", 24, IRON_INGOT), armor(p, 2, "Iron Armor", 12, GOLD_INGOT), armor(p, 3, "Diamond Armor", 6, EMERALD));
            case "Tools" -> List.of(shears, tool(p, true), tool(p, false));
            case "Ranged" -> List.of(arrows, bow, item(p, unbreakable(ench(of(BOW), Enchantment.POWER, 1)), "Bow (Power I)", 20, GOLD_INGOT), item(p, unbreakable(ench(of(BOW), Enchantment.POWER, 1, Enchantment.PUNCH, 1)), "Bow (Power I, Punch I)", 6, EMERALD));
            case "Potions" -> List.of(speed, jump, invis);
            case "Utility" -> List.of(gap, item(p, U.item(SNOWBALL, 1, "<yellow>Bedbug"), "Bedbug", 24, IRON_INGOT), item(p, U.item(IRON_GOLEM_SPAWN_EGG, 1, "<white>Dream Defender"), "Dream Defender", 120, IRON_INGOT), fire, tnt, pearl,
                    item(p, of(WATER_BUCKET), "Water Bucket", 3, GOLD_INGOT), item(p, U.item(EGG, 1, "<yellow>Bridge Egg"), "Bridge Egg", 1, EMERALD), item(p, U.item(MILK_BUCKET, 1, "<white>Magic Milk"), "Magic Milk", 4, GOLD_INGOT),
                    item(p, of(SPONGE, 4), "Sponge", 2, GOLD_INGOT), item(p, U.item(CHEST, 1, "<yellow>Pop-up Tower"), "Pop-up Tower", 24, IRON_INGOT));
            default -> List.of(wool, stone, armor(p, 1, "Chainmail Armor", 24, IRON_INGOT), bow, speed, tnt, gap, planks, iron, armor(p, 2, "Iron Armor", 12, GOLD_INGOT), arrows, jump, fire, end, shears, tool(p, true), tool(p, false), invis, pearl);
        };
    }

    void open(Player p, String tab) {
        Menu m = new Menu("Item Shop - " + tab, 6);
        int s = 0;
        for (var e : TABS.entrySet()) m.set(s++, U.item(e.getValue(), 1, (e.getKey().equals(tab) ? "<green>" : "<yellow>") + e.getKey()), c -> open(p, e.getKey()));
        for (int i = 9; i < 18; i++) m.set(i, U.item(i - 9 == List.copyOf(TABS.keySet()).indexOf(tab) ? LIME_STAINED_GLASS_PANE : GRAY_STAINED_GLASS_PANE, 1, " "), null);
        int slot = 19;
        for (Offer o : offers(p, tab)) {
            ItemStack icon = o.icon.clone();
            icon.editMeta(x -> {
                x.displayName(t("<green>" + o.name));
                x.lore((o.note == null ? List.of("<gray>Cost: " + coin(o.coin, o.cost)) : List.of("<gray>" + o.note, "<gray>Cost: " + coin(o.coin, o.cost))).stream().map(U::t).toList());
            });
            m.set(slot, icon, c -> {
                if (!g.alive.contains(p) || p.getGameMode() != GameMode.SURVIVAL) { p.closeInventory(); return; }
                if (!p.getInventory().containsAtLeast(of(o.coin), o.cost)) { pay(p, o.coin, o.cost); return; }
                if (!o.buy.getAsBoolean()) return;
                pay(p, o.coin, o.cost);
                sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1.8f);
                open(p, tab);
            });
            if (++slot % 9 == 8) slot += 2;
        }
        m.open(p);
    }

    void upgrades(Player p) {
        BedWars.Team t = g.team(p);
        Menu m = new Menu("Team Upgrades", 4);
        up(m, 10, p, IRON_SWORD, "Sharpened Swords", t.sharp ? 1 : 0, new int[]{4}, () -> { t.sharp = true; each(t, g::enchant); });
        up(m, 11, p, IRON_CHESTPLATE, "Reinforced Armor", t.prot, new int[]{2, 4, 8, 16}, () -> { t.prot++; each(t, g::armor); });
        up(m, 12, p, GOLDEN_PICKAXE, "Maniac Miner", t.haste, new int[]{2, 4}, () -> { t.haste++; each(t, g::enchant); });
        up(m, 13, p, FURNACE, "Forge", t.forge, new int[]{2, 4, 6, 8}, () -> t.forge++);
        up(m, 14, p, BEACON, "Heal Pool", t.heal ? 1 : 0, new int[]{1}, () -> t.heal = true);
        up(m, 15, p, DIAMOND_BOOTS, "Cushioned Boots", t.cushion, new int[]{1, 2}, () -> { t.cushion++; each(t, g::armor); });
        Object[][] traps = {{"It's a trap!", TRIPWIRE_HOOK, "Blindness and slowness"}, {"Counter-Offensive", FEATHER, "Speed and jump boost for your team"}, {"Alarm", REDSTONE_TORCH, "Reveals invisible players"}, {"Miner Fatigue", IRON_PICKAXE, "Slow mining for 10 seconds"}};
        for (int i = 0; i < traps.length; i++) {
            String name = (String) traps[i][0];
            int cost = 1 << t.traps.size();
            m.set(20 + i, U.item((Material) traps[i][1], 1, "<red>" + name, (String) traps[i][2], t.traps.size() >= 3 ? "<red>Trap queue is full" : "Cost: " + coin(DIAMOND, cost)), c -> {
                if (g.alive.contains(p) && t.traps.size() < 3 && pay(p, DIAMOND, 1 << t.traps.size())) { t.traps.add(name); bought(t, p, name); upgrades(p); }
            });
        }
        m.set(25, U.item(LEATHER, 1, "<gray>Trap queue", t.traps.isEmpty() ? "Empty" : String.join(", ", t.traps)), null);
        m.open(p);
    }
    private void up(Menu m, int slot, Player p, Material icon, String name, int level, int[] costs, Runnable apply) {
        boolean max = level >= costs.length;
        m.set(slot, U.item(icon, 1, (max ? "<green>" : "<yellow>") + name + (costs.length > 1 ? " " + Math.min(level + 1, costs.length) : ""), max ? "<green>Unlocked" : "Cost: " + coin(DIAMOND, costs[level])), c -> {
            if (max || !g.alive.contains(p) || !pay(p, DIAMOND, costs[level])) return;
            apply.run();
            bought(g.team(p), p, name);
            upgrades(p);
        });
    }
    private void bought(BedWars.Team t, Player p, String what) { each(t, o -> { msg(o, "<green>" + p.getName() + " bought <gold>" + what); sound(o, Sound.BLOCK_NOTE_BLOCK_PLING, 1.8f); }); }
    private void each(BedWars.Team t, Consumer<Player> c) {
        for (Player o : g.alive) if (g.team.get(o) == t.idx && o.getGameMode() == GameMode.SURVIVAL) c.accept(o);
    }
}
