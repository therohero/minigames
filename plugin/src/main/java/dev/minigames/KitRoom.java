package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionType;

import java.util.*;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;
import static org.bukkit.enchantments.Enchantment.*;

/** Item menus for players who build their own kit. */
final class KitRoom {
    private enum Tab {
        GEAR("Gear", NETHERITE_CHESTPLATE), SUPPLIES("Supplies", END_CRYSTAL), DRINK("Potions", POTION), SPLASH("Splash potions", SPLASH_POTION),
        LINGER("Lingering potions", LINGERING_POTION), ARROWS("Arrows", TIPPED_ARROW), ALL("All items", CHEST);
        final String name; final Material icon;
        Tab(String n, Material i) { name = n; icon = i; }
    }
    private static final int PAGE = 36;
    private static final Map<KitRules, Map<Tab, List<ItemStack>>> ITEMS = new EnumMap<>(KitRules.class);

    static void open(Player p) { open(p, Tab.GEAR, 0); }

    private static void open(Player p, Tab tab, int page) {
        KitRules rules = Main.get().lobby.rules(p);
        List<ItemStack> l = ITEMS.computeIfAbsent(rules, r -> new EnumMap<>(Tab.class)).computeIfAbsent(tab, t -> items(t).stream().map(rules::fit).distinct().filter(i -> rules.problem(i) == null).toList());
        int pages = Math.max(1, (l.size() + PAGE - 1) / PAGE);
        Menu m = new Menu("Kit room: " + tab.name + (pages > 1 ? " " + (page + 1) + "/" + pages : ""), 6);
        for (Tab t : Tab.values()) m.set(t.ordinal(), item(t.icon, 1, (t == tab ? "<green><bold>" : "<yellow>") + t.name), c -> open(p, t, 0));
        for (int i = 0; i < PAGE && page * PAGE + i < l.size(); i++) {
            ItemStack x = l.get(page * PAGE + i);
            m.set(9 + i, x.clone(), c -> take(p, x, c.isRightClick()));
        }
        if (page > 0) m.set(45, item(ARROW, 1, "<yellow>Previous page"), c -> open(p, tab, page - 1));
        if (page + 1 < pages) m.set(53, item(ARROW, 1, "<yellow>Next page"), c -> open(p, tab, page + 1));
        m.set(46, item(BOOK, 1, "<white>How it works", "Left-click: full stack", "Right-click: one item", "Drop an item to throw it away", "Armor: shift-click it in your inventory"), null);
        m.set(47, item(PAPER, 1, "<white>Rules", rules.text), null);
        m.set(48, item(ENCHANTING_TABLE, 1, "<light_purple>Enchant", "Changes the item in your hand"), c -> enchant(p));
        m.set(49, item(SHULKER_BOX, 1, "<light_purple>Fill shulker box", "Opens the shulker box in your hand"), c -> fill(p));
        m.set(50, item(LAVA_BUCKET, 1, "<red>Clear inventory", "Shift-click"), c -> { if (c.isShiftClick()) p.getInventory().clear(); });
        m.set(51, item(LIME_DYE, 1, "<green><bold>Save"), c -> Main.get().lobby.saveEdit(p));
        m.open(p);
    }

    private static void take(Player p, ItemStack x, boolean one) {
        KitRules rules = Main.get().lobby.rules(p);
        int slot = -1;
        for (int s = 0; s < 36 && slot < 0; s++) { ItemStack i = p.getInventory().getItem(s); if (i == null || i.isEmpty()) slot = s; }
        if (slot < 0) { msg(p, "<red>Your inventory is full."); return; }
        p.getInventory().setItem(slot, x.asQuantity(one ? 1 : Math.min(x.getMaxStackSize(), rules.limit(x.getType()))));
        String bad = rules.problem(Kits.snapshot(p));
        if (bad == null) return;
        p.getInventory().setItem(slot, null);
        msg(p, "<red>Not added: " + bad + ".");
    }

    private static void enchant(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        KitRules rules = Main.get().lobby.rules(p);
        List<Enchantment> l = held.isEmpty() ? List.of() : Registry.ENCHANTMENT.stream().filter(e -> e.canEnchantItem(held) && rules.max(held.getType(), e) > 0).sorted(Comparator.comparing(e -> e.getKey().getKey())).toList();
        if (l.isEmpty()) { msg(p, "<red>Hold the item you want to enchant, then open this again."); return; }
        Menu m = new Menu("Enchant: left +1, right removes", 6);
        for (int i = 0; i < l.size() && i < 45; i++) {
            Enchantment e = l.get(i);
            int level = held.getEnchantmentLevel(e), max = rules.max(held.getType(), e);
            Enchantment no = KitRules.conflict(held, e);
            String name = e.getKey().getKey().replace('_', ' ');
            m.set(i, item(level > 0 ? ENCHANTED_BOOK : BOOK, Math.max(1, level), (level > 0 ? "<green>" : no != null ? "<red>" : "<gray>") + name, no != null ? "Conflicts with " + no.getKey().getKey().replace('_', ' ') : "Level " + level + " of " + max), c -> {
                ItemStack now = p.getInventory().getItemInMainHand();
                if (!now.isSimilar(held)) { enchant(p); return; } // switched to another item
                if (c.isRightClick()) now.removeEnchantment(e);
                else if (no == null && level < max) now.addUnsafeEnchantment(e, level + 1);
                p.getInventory().setItemInMainHand(now);
                enchant(p);
            });
        }
        m.set(45, item(ARROW, 1, "<yellow>Back"), c -> open(p));
        m.open(p);
    }

    /** An open shulker box. The item itself is out of the inventory until the box closes. */
    private static final class Box implements InventoryHolder {
        final ItemStack item; final int slot;
        final Inventory inv = Bukkit.createInventory(this, 27, t("Shulker box"));
        Box(ItemStack i, int s) { item = i; slot = s; }
        @Override public Inventory getInventory() { return inv; }
    }
    private static boolean shulker(ItemStack i) { return i != null && i.getType().name().endsWith("SHULKER_BOX"); }

    private static void fill(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand().clone();
        if (!shulker(held)) { msg(p, "<red>Hold the shulker box you want to fill, then open this again."); return; }
        Box b = new Box(held, p.getInventory().getHeldItemSlot());
        if (held.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox s) b.inv.setContents(s.getInventory().getContents());
        p.getInventory().setItem(b.slot, null);
        p.openInventory(b.inv);
    }

    static final class Clicks implements Listener {
        @EventHandler public void click(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder() instanceof Box) || !(e.getWhoClicked() instanceof Player p)) return;
            ItemStack key = e.getClick() == ClickType.SWAP_OFFHAND ? p.getInventory().getItemInOffHand() : e.getHotbarButton() >= 0 ? p.getInventory().getItem(e.getHotbarButton()) : null;
            if (shulker(e.getCurrentItem()) || shulker(e.getCursor()) || shulker(key)) e.setCancelled(true); // boxes do not nest
        }
        @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Box && shulker(e.getOldCursor())) e.setCancelled(true); }
        @EventHandler public void close(InventoryCloseEvent e) {
            if (!(e.getInventory().getHolder() instanceof Box b)) return;
            b.item.editMeta(BlockStateMeta.class, m -> {
                ShulkerBox s = (ShulkerBox) m.getBlockState();
                s.getInventory().setContents(b.inv.getContents());
                m.setBlockState(s);
            });
            var inv = e.getPlayer().getInventory();
            ItemStack there = inv.getItem(b.slot);
            inv.setItem(b.slot, b.item);
            if (there != null && !there.isEmpty() && !inv.addItem(there).isEmpty()) e.getPlayer().sendMessage(t("<red>Your inventory is full, so one item was thrown away."));
        }
    }

    private static List<ItemStack> items(Tab tab) {
        List<ItemStack> l = new ArrayList<>();
        switch (tab) {
            case GEAR -> {
                for (String m : List.of("NETHERITE", "DIAMOND")) {
                    l.add(gear(m + "_HELMET", PROTECTION, 4, RESPIRATION, 3, AQUA_AFFINITY, 1));
                    l.add(gear(m + "_CHESTPLATE", PROTECTION, 4));
                    l.add(gear(m + "_LEGGINGS", PROTECTION, 4, SWIFT_SNEAK, 3));
                    l.add(gear(m + "_LEGGINGS", BLAST_PROTECTION, 4, SWIFT_SNEAK, 3));
                    l.add(gear(m + "_BOOTS", PROTECTION, 4, FEATHER_FALLING, 4, DEPTH_STRIDER, 3, SOUL_SPEED, 3));
                    l.add(gear(m + "_BOOTS", BLAST_PROTECTION, 4, FEATHER_FALLING, 4, DEPTH_STRIDER, 3, SOUL_SPEED, 3));
                    l.add(gear(m + "_SWORD", SHARPNESS, 5, SWEEPING_EDGE, 3));
                    l.add(gear(m + "_SWORD", SHARPNESS, 5, SWEEPING_EDGE, 3, KNOCKBACK, 1));
                    l.add(gear(m + "_SWORD", SHARPNESS, 5, SWEEPING_EDGE, 3, FIRE_ASPECT, 2));
                    l.add(gear(m + "_AXE", SHARPNESS, 5, EFFICIENCY, 5));
                    l.add(gear(m + "_PICKAXE", EFFICIENCY, 5));
                    l.add(gear(m + "_SPEAR", SHARPNESS, 5, LUNGE, 3));
                }
                l.add(gear("MACE", DENSITY, 5, WIND_BURST, 1));
                l.add(gear("MACE", DENSITY, 5, WIND_BURST, 3));
                l.add(gear("MACE", BREACH, 4, WIND_BURST, 1));
                l.add(gear("MACE", BREACH, 4));
                l.add(gear("SHIELD"));
                l.add(gear("ELYTRA"));
                l.add(gear("BOW", POWER, 5, PUNCH, 2, FLAME, 1));
                l.add(gear("CROSSBOW", QUICK_CHARGE, 3, MULTISHOT, 1));
                l.add(gear("CROSSBOW", QUICK_CHARGE, 3, PIERCING, 4));
                l.add(gear("TRIDENT", RIPTIDE, 3, IMPALING, 5));
                l.add(gear("TRIDENT", LOYALTY, 3, IMPALING, 5, CHANNELING, 1));
                l.add(gear("FISHING_ROD"));
            }
            case SUPPLIES -> {
                for (Material m : List.of(TOTEM_OF_UNDYING, GOLDEN_APPLE, ENDER_PEARL, END_CRYSTAL, OBSIDIAN, RESPAWN_ANCHOR, GLOWSTONE, EXPERIENCE_BOTTLE, WIND_CHARGE)) l.add(of(m));
                for (int power = 1; power <= 3; power++) l.add(rocket(power, 0));
                l.add(rocket(1, 7));
                for (Material m : List.of(SHULKER_BOX, ENDER_CHEST, COBWEB, WATER_BUCKET, LAVA_BUCKET, POWDER_SNOW_BUCKET, TNT, TNT_MINECART, RAIL, POWERED_RAIL, FLINT_AND_STEEL, RED_BED,
                        COOKED_BEEF, GOLDEN_CARROT, CHORUS_FRUIT, SNOWBALL, OAK_BOAT, OAK_PLANKS, COBBLESTONE, LADDER, SCAFFOLDING, SLIME_BLOCK, HONEY_BLOCK)) l.add(of(m));
            }
            case DRINK -> potions(POTION, l);
            case SPLASH -> potions(SPLASH_POTION, l);
            case LINGER -> potions(LINGERING_POTION, l);
            case ARROWS -> { l.add(of(ARROW)); l.add(of(SPECTRAL_ARROW)); potions(TIPPED_ARROW, l); }
            case ALL -> {
                // These only make sense with contents; potions, arrows and enchanting have their own pages.
                Set<Material> empty = EnumSet.of(POTION, SPLASH_POTION, LINGERING_POTION, TIPPED_ARROW, ENCHANTED_BOOK, FILLED_MAP, WRITTEN_BOOK);
                for (Material m : Material.values()) if (!m.isLegacy() && m.isItem() && !m.isAir() && !empty.contains(m) && KitRules.obtainable(m)) l.add(of(m));
            }
        }
        return l;
    }
    private static ItemStack gear(String m, Object... e) {
        return ench(ench(of(Material.valueOf(m)), UNBREAKING, 3, MENDING, 1), e);
    }
    private static void potions(Material m, List<ItemStack> l) {
        for (PotionType t : PotionType.values()) if (!t.getPotionEffects().isEmpty() && KitRules.obtainable(t)) l.add(pot(m, t, 1));
    }
    private static ItemStack rocket(int power, int stars) {
        ItemStack i = of(FIREWORK_ROCKET);
        i.editMeta(FireworkMeta.class, m -> {
            m.setPower(power);
            for (int s = 0; s < stars; s++) m.addEffect(FireworkEffect.builder().withColor(Color.RED).with(FireworkEffect.Type.BALL).build());
        });
        return i;
    }

    private KitRoom() {}
}
