package dev.minigames;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

/** Small shared helpers for text, items and player state. */
final class U {
    static final MiniMessage MM = MiniMessage.miniMessage();
    static final Random RND = new Random();

    static Component t(String s) {
        return MM.deserialize(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    static ItemStack of(Material m) { return new ItemStack(m); }
    static ItemStack of(Material m, int n) { return new ItemStack(m, n); }

    static ItemStack item(Material m, int n, String name, String... lore) {
        ItemStack i = new ItemStack(m, n);
        i.editMeta(meta -> {
            meta.displayName(t(name));
            if (lore.length > 0) meta.lore(Arrays.stream(lore).map(l -> t("<gray>" + l)).toList());
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        });
        return i;
    }

    /** ench(item, SHARPNESS, 5, UNBREAKING, 3) */
    static ItemStack ench(ItemStack i, Object... pairs) {
        for (int k = 0; k < pairs.length; k += 2) i.addUnsafeEnchantment((Enchantment) pairs[k], (Integer) pairs[k + 1]);
        return i;
    }

    static ItemStack unbreakable(ItemStack i) {
        i.editMeta(m -> m.setUnbreakable(true));
        return i;
    }

    static ItemStack pot(Material m, PotionType type, int n) {
        ItemStack i = new ItemStack(m, n);
        i.editMeta(PotionMeta.class, meta -> meta.setBasePotionType(type));
        return i;
    }

    static ItemStack potFx(Material m, String name, Color c, PotionEffect... fx) {
        ItemStack i = item(m, 1, name);
        i.editMeta(PotionMeta.class, meta -> {
            meta.setColor(c);
            for (PotionEffect f : fx) meta.addCustomEffect(f, true);
        });
        return i;
    }

    static void give(Player p, ItemStack... items) {
        for (ItemStack rest : p.getInventory().addItem(items).values()) p.getWorld().dropItem(p.getLocation(), rest);
    }

    static void title(Player p, String title, String sub, int stayMs) {
        p.showTitle(Title.title(t(title), t(sub), Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(stayMs), Duration.ofMillis(300))));
    }

    static void msg(Player p, String s) { p.sendMessage(t(s)); }
    static void sound(Player p, Sound s, float pitch) { p.playSound(p.getLocation(), s, 1f, pitch); }

    static BukkitTask later(int ticks, Runnable r) { return Bukkit.getScheduler().runTaskLater(Main.get(), r, ticks); }

    static String clock(int s) { return "%d:%02d".formatted(Math.max(0, s) / 60, Math.max(0, s) % 60); }

    private static final NamespacedKey SOFT = new NamespacedKey("minigames", "soft_weakness");
    /** Weakness in Cookies takes 3 damage instead of vanilla's 4 (assumed): this gives one back while the effect lasts. */
    static void soften(Player p, boolean on) {
        var inst = p.getAttribute(Attribute.ATTACK_DAMAGE);
        if (inst == null || on == (inst.getModifier(SOFT) != null)) return;
        if (on) inst.addTransientModifier(new org.bukkit.attribute.AttributeModifier(SOFT, 1, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER)); else inst.removeModifier(SOFT);
    }
    static void attr(Player p, Attribute a, double v) {
        var inst = p.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    /** Puts a player back to a clean vanilla state. */
    static void reset(Player p, GameMode mode) {
        p.closeInventory();
        p.leaveVehicle();
        p.setItemOnCursor(null);
        p.getInventory().clear();
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        attr(p, Attribute.MAX_HEALTH, 20);
        attr(p, Attribute.ATTACK_SPEED, 4);
        soften(p, false);
        attr(p, Attribute.JUMP_STRENGTH, .42);
        p.setAbsorptionAmount(0);
        p.setHealth(20);
        p.setFoodLevel(20);
        p.setSaturation(5);
        p.setExhaustion(0);
        p.setFireTicks(0);
        p.setFreezeTicks(0);
        p.setFallDistance(0);
        p.setLevel(0);
        p.setExp(0);
        p.setMaximumNoDamageTicks(20);
        p.setNoDamageTicks(0);
        p.setArrowsInBody(0);
        p.setGliding(false);
        p.setGlowing(false);
        p.setGameMode(mode);
        p.setAllowFlight(mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR);
        p.setWalkSpeed(0.2f);
        p.setVelocity(new org.bukkit.util.Vector());
    }

    private U() {}
}
