package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;

import java.util.*;

/** 1.8 kit PvP: health only comes back from mushroom stew, which heals at once on a right-click. */
final class SoupFfa extends OldFfa {
    private static final int F = 70, R = 28, RING = 22, HEAL = 7;
    enum Kit {
        WARRIOR("Warrior", Material.DIAMOND_SWORD, "Iron armor and a diamond sword"),
        ARCHER("Archer", Material.BOW, "Chain armor, a stone sword and a strong bow"),
        TANK("Tank", Material.DIAMOND_CHESTPLATE, "Diamond chestplate and leggings, but slow"),
        VIPER("Viper", Material.SPIDER_EYE, "Chain armor, every fourth hit poisons"),
        KANGAROO("Kangaroo", Material.FIREWORK_ROCKET, "Light armor and a leap every 8 seconds");
        final String title, desc; final Material icon;
        Kit(String title, Material icon, String desc) { this.title = title; this.icon = icon; this.desc = desc; }
    }
    private final Map<Player, Kit> chosen = new HashMap<>(), wearing = new HashMap<>();

    SoupFfa(GameType t) { super(t); radius = R; regen = false; killY = F - 6; }

    @Override void build(Build b) {
        Scene s = new Scene(b);
        Scene.Theme t = Scene.Theme.MEADOW;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.hypot(x, z);
            boolean path = Math.min(Math.abs(x), Math.abs(z)) < 2 || Math.abs(d - RING) < 1.3 || d < 8;
            s.set(x, F, z, path ? Scene.any(Material.STONE_BRICKS, Material.COBBLESTONE, Material.ANDESITE, Material.MOSSY_COBBLESTONE) : s.noise(x, z, 5, 20) > .72 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK);
            s.set(x, F - 1, z, Material.DIRT);
            s.set(x, F - 2, z, Material.STONE);
        }
        // A stepped plaza with a well
        s.box(-4, F + 1, -4, 4, F + 1, 4, Material.STONE_BRICKS, Material.STONE_BRICKS, Material.CRACKED_STONE_BRICKS);
        for (int i = -4; i <= 4; i++) {
            s.stairs(i, F + 1, -5, Material.STONE_BRICK_STAIRS, BlockFace.SOUTH, false); s.stairs(i, F + 1, 5, Material.STONE_BRICK_STAIRS, BlockFace.NORTH, false);
            s.stairs(-5, F + 1, i, Material.STONE_BRICK_STAIRS, BlockFace.EAST, false); s.stairs(5, F + 1, i, Material.STONE_BRICK_STAIRS, BlockFace.WEST, false);
        }
        s.frame(1, F + 2, Material.POLISHED_ANDESITE);
        s.set(0, F + 1, 0, Material.WATER); s.set(0, F + 2, 0, Material.AIR);
        for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1}) s.box(x, F + 3, z, x, F + 4, z, Material.SPRUCE_FENCE);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) s.slab(x, F + 5, z, Material.SPRUCE_SLAB, false);
        for (int i = 0; i < 12; i++) { // cover between the paths, clear of the spawn circle
            double a = Math.PI * (i + .5) / 6;
            int x = (int) Math.round(14 * Math.cos(a)), z = (int) Math.round(14 * Math.sin(a));
            switch (i % 4) {
                case 0 -> s.tree(x, F + 1, z, t);
                case 1 -> s.rock(x, F + 1, z, 1.8, Material.STONE, Material.ANDESITE, Material.MOSSY_COBBLESTONE);
                case 2 -> s.crates(x, F + 1, z, t);
                default -> { s.box(x - 1, F + 1, z, x + 1, F + 2, z, Material.MOSSY_STONE_BRICKS, Material.STONE_BRICKS); s.set(x, F + 3, z, Material.STONE_BRICK_WALL); }
            }
        }
        s.surround(t, R, F, false);
        s.done();
    }
    @Override Location spawn(int s) { return ring(s, max, RING, F + 1); }
    @Override Location respawnAt(Player p) { // as far from the others as possible
        return java.util.stream.IntStream.range(0, 12).mapToObj(i -> ring(i, 12, RING, F + 1))
                .max(Comparator.comparingDouble(l -> alive.stream().filter(o -> o != p).mapToDouble(o -> o.getLocation().distanceSquared(l)).min().orElse(1))).orElseThrow();
    }

    // ---- kits ----
    private Kit kit(Player p) { return chosen.getOrDefault(p, Kit.WARRIOR); }
    private static ItemStack picker() { return U.item(Material.NETHER_STAR, 1, "<gold>Choose a kit <gray>(right-click)"); }
    @Override void onWait(Player p) { p.getInventory().setItem(0, picker()); }
    private void menu(Player p) {
        Menu m = new Menu("Choose a kit", 3);
        for (Kit k : Kit.values()) m.set(11 + k.ordinal(), U.item(k.icon, 1, (k == kit(p) ? "<green>" : "<gold>") + k.title, k.desc), c -> {
            chosen.put(p, k);
            p.closeInventory();
            U.msg(p, "<green>Kit: <white>" + k.title + (state == State.RUNNING ? " <gray>(from your next life)" : ""));
        });
        m.open(p);
    }
    @Override void equip(Player p) {
        Kit k = kit(p);
        wearing.put(p, k);
        PlayerInventory inv = p.getInventory();
        switch (k) {
            case WARRIOR -> { armor(inv, "IRON", "IRON", "IRON", "IRON"); inv.addItem(gear(Material.DIAMOND_SWORD)); }
            case ARCHER -> {
                armor(inv, "CHAINMAIL", "CHAINMAIL", "CHAINMAIL", "CHAINMAIL");
                inv.addItem(gear(Material.STONE_SWORD), U.ench(gear(Material.BOW), Enchantment.POWER, 2, Enchantment.INFINITY, 1));
                inv.setItem(35, U.of(Material.ARROW));
            }
            case TANK -> {
                armor(inv, "IRON", "DIAMOND", "DIAMOND", "IRON");
                inv.addItem(gear(Material.STONE_SWORD));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, PotionEffect.INFINITE_DURATION, 0, false, false));
            }
            case VIPER -> { armor(inv, "CHAINMAIL", "CHAINMAIL", "CHAINMAIL", "CHAINMAIL"); inv.addItem(gear(Material.IRON_SWORD)); }
            case KANGAROO -> { armor(inv, "LEATHER", "LEATHER", "IRON", "LEATHER"); inv.addItem(gear(Material.IRON_SWORD), U.item(Material.FIREWORK_ROCKET, 1, "<gold>Leap <gray>(right-click)")); }
        }
        inv.setItem(8, picker());
        soups(p);
    }
    private static ItemStack gear(Material m) { return U.unbreakable(U.of(m)); }
    private static void armor(PlayerInventory inv, String boots, String legs, String chest, String helmet) {
        inv.setArmorContents(new ItemStack[]{gear(Material.valueOf(boots + "_BOOTS")), gear(Material.valueOf(legs + "_LEGGINGS")), gear(Material.valueOf(chest + "_CHESTPLATE")), gear(Material.valueOf(helmet + "_HELMET"))});
    }
    /** Stew in every free slot of the hotbar and the two rows from the top. */
    private static void soups(Player p) {
        for (int i = 0; i < 27; i++) { ItemStack s = p.getInventory().getItem(i); if (s == null || s.isEmpty()) p.getInventory().setItem(i, U.of(Material.MUSHROOM_STEW)); }
    }
    @Override void reward(Player k) { soups(k); }

    // ---- rules ----
    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!e.getAction().isRightClick()) return;
        switch (e.getMaterial()) {
            case NETHER_STAR -> { e.setCancelled(true); menu(p); }
            case MUSHROOM_STEW -> {
                e.setCancelled(true);
                if (state != State.RUNNING || p.getHealth() >= 20) return;
                p.setHealth(Math.min(20, p.getHealth() + HEAL));
                p.getInventory().setItem(e.getHand(), null);
                U.sound(p, Sound.ENTITY_GENERIC_DRINK, 1.2f);
            }
            case FIREWORK_ROCKET -> {
                e.setCancelled(true);
                if (state != State.RUNNING || p.hasCooldown(Material.FIREWORK_ROCKET)) return;
                p.setCooldown(Material.FIREWORK_ROCKET, 160);
                p.setVelocity(p.getLocation().getDirection().setY(0).multiply(1.3).setY(.8));
                w.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1, 1);
            }
            default -> {}
        }
    }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (a != null && a != v && wearing.get(a) == Kit.VIPER && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK && Scene.chance(.25)) v.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0));
        return true;
    }
}
