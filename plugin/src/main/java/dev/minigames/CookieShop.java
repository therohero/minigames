package dev.minigames;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

import java.util.*;
import java.util.function.Supplier;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;

/**
 * The menus of Cookies. Layout, icons, texts and prices are those of GommeHD's last version (1.20, 2023), read from videos and the forum;
 * where a price was changed more than once, the newest one counts.
 */
final class CookieShop {
    /** One line of the witch's shop. Prices and effects are per level. */
    enum Up {
        SPARSAMKEIT(0, 2, GOLD_NUGGET, "Sparsamkeit", new int[]{30, 75, 120}, "Olli spart zu <blue>10%</blue> einen Block ein.", "Olli spart zu <blue>20%</blue> einen Block ein.", "Olli spart zu <blue>30%</blue> einen Block ein."),
        TEMPO(0, 3, VILLAGER_SPAWN_EGG, "Geschwindigkeit", new int[]{20, 50, 100, 150}, "Olli baut <blue>10%</blue> schneller.", "Olli baut <blue>20%</blue> schneller.", "Olli baut <blue>30%</blue> schneller.", "Olli baut <blue>40%</blue> schneller."),
        RESISTENZ(0, 4, OBSIDIAN, "Resistenz", new int[]{200, 350}, "Gegner erhalten beim Abbauen Abbaulähmung I. TNT zerstört <blue>25%</blue> weniger am Turm.", "Gegner erhalten beim Abbauen Abbaulähmung II. TNT zerstört <blue>50%</blue> weniger am Turm."),
        TELEPORT(0, 5, LIGHT_WEIGHTED_PRESSURE_PLATE, "Tower-Teleport", new int[]{75, 100, 120}, "Teleportiert euch alle <blue>30</blue> Sekunden auf den Turm.", "Teleportiert euch alle <blue>20</blue> Sekunden auf den Turm.", "Teleportiert euch alle <blue>10</blue> Sekunden auf den Turm."),
        EFFIZIENZ(1, 2, IRON_PICKAXE, "Effizienz", new int[]{15, 50, 150}, "Dein Team erhält auf ihre Spitzhacken <blue>Effizienz I</blue>.", "Dein Team erhält auf ihre Spitzhacken <blue>Effizienz II</blue>.", "Dein Team erhält auf ihre Spitzhacken <blue>Effizienz III</blue>."),
        SCHNELLIGKEIT(1, 3, SUGAR, "Schnelligkeit", new int[]{150, 350}, "Dein Team erhält den Effekt <blue>Schnelligkeit I</blue>.", "Dein Team erhält den Effekt <blue>Schnelligkeit II</blue>."),
        RUESTUNG(1, 4, LEATHER_CHESTPLATE, "Rüstung", new int[]{150}, "Dein Team erhält eine komplette Lederrüstung"),
        WAECHTER(1, 5, NOTE_BLOCK, "Wächter", new int[]{150, 250}, "Dein Team wird benachrichtigt, wenn ein Gegner im Turmbereich ist.", "Gegner im Turmbereich leuchten und sind nicht mehr unsichtbar."),
        AUGE(1, 6, ENDER_EYE, "Spion", new int[]{350}, "Zeigt dir den genauen Turmfortschritt deiner Gegner."),
        DROPBONUS(2, 2, COOKIE, "Dropbonus", new int[]{50, 85, 160}, "Dein Team hat eine <blue>10%</blue> Chance auf mehr Drops.", "Dein Team hat eine <blue>15%</blue> Chance auf mehr Drops.", "Dein Team hat eine <blue>20%</blue> Chance auf mehr Drops."),
        QUICKSPAWN(2, 3, CLOCK, "Quick Spawn", new int[]{75, 125}, "Deine Maschinen produzieren <blue>20%</blue> schneller und deine Cookie-Blöcke respawnen <blue>20%</blue> schneller.", "Deine Maschinen produzieren <blue>30%</blue> schneller und deine Cookie-Blöcke respawnen <blue>30%</blue> schneller."),
        SICHERHEIT(2, 4, BEDROCK, "Sicherheit", new int[]{120}, "Gegner im Bereich eurer Maschinen werden blind."),
        RABATT(2, 5, CHEST, "Rabatt", new int[]{150, 200}, "Reduziert die Kosten beim Dorfbewohner um <blue>30%</blue>.", "Reduziert die Kosten bei der Hexe um <blue>30%</blue>."),
        EINZAHLEN(3, 2, PAPER, "Einfaches einzahlen", new int[]{60}, "Mit einem Linksklick auf den Bankier alle deine Cookies einzahlen"),
        HEILUNG(3, 3, POTION, "Heilung <green>[Verbündete]</green>", new int[]{120}, "Verbündete regenerieren in der Basis"),
        STAERKE(3, 4, POTION, "Stärke <green>[Verbündete]</green>", new int[]{200}, "Verbündete verursachen in der Basis <blue>50%</blue> mehr Schaden"),
        LANGSAMKEIT(3, 5, POTION, "Langsamkeit <red>[Gegner]</red>", new int[]{120}, "Gegner erhalten einen Langsamkeiteffekt"),
        SCHWAECHE(3, 6, POTION, "Schwäche <red>[Gegner]</red>", new int[]{120}, "Gegner erhalten einen Schwächeeffekt");

        final int row, col; final Material icon; final String name; final int[] price; final String[] text;
        Up(int row, int col, Material icon, String name, int[] price, String... text) { this.row = row; this.col = col; this.icon = icon; this.name = name; this.price = price; this.text = text; }
        String label(int level) { return price.length == 1 ? name : name + " " + "I".repeat(level).replace("IIII", "IV"); }
    }

    private static final Color[] POTIONS = {Color.fromRGB(0xF82423), Color.fromRGB(0x932423), Color.fromRGB(0x5A6C81), Color.fromRGB(0x484D48)};
    private final Cookies g;
    CookieShop(Cookies g) { this.g = g; }

    private static ItemStack icon(ItemStack i, String name, String... lore) {
        i.editMeta(m -> {
            m.displayName(t(name));
            m.lore(Arrays.stream(lore).map(U::t).toList());
            m.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        });
        return i;
    }
    private static ItemStack pane(Material m) { return item(m, 1, " "); }
    private boolean gone(Player p) { if (g.alive.contains(p) && g.state == Game.State.RUNNING) return false; p.closeInventory(); return true; }

    // ---- Hexe ----
    int price(Cookies.Team t, Up u, int level) {
        int c = u.price[level - 1], more = Math.max(0, g.size(t) - 1);
        if (u == Up.RABATT) c += 100 * more;
        if (u == Up.RESISTENZ) c += 50 * more;
        return t.up(Up.RABATT) > 1 && u != Up.RABATT ? Math.round(c * .7f) : c;
    }
    void witch(Player p) {
        Cookies.Team t = g.team(p);
        Menu m = new Menu("Upgrade-Shop", 4);
        for (int r = 0; r < 4; r++) for (int c = 1; c < 9; c++) m.set(r * 9 + c, pane(c == 1 ? t.c.of("STAINED_GLASS_PANE") : GRAY_STAINED_GLASS_PANE), null);
        m.set(0, icon(of(BRICKS), "<blue>Turmupgrades"), null).set(9, icon(of(PLAYER_HEAD), "<blue>Allgemeine Upgrades"), null)
                .set(18, icon(of(EMERALD), "<blue>Wirtschaftliche Upgrades"), null).set(27, icon(of(BEACON), "<blue>Basisupgrades"), null);
        for (Up u : Up.values()) {
            int have = t.up(u), next = Math.min(have + 1, u.price.length);
            boolean max = have >= u.price.length;
            ItemStack i = of(u.icon, max ? u.price.length : next);
            if (u.icon == POTION) i.editMeta(org.bukkit.inventory.meta.PotionMeta.class, x -> x.setColor(POTIONS[u.col - 3]));
            if (max) ench(i, Enchantment.UNBREAKING, 1);
            List<String> lore = new ArrayList<>(List.of("<dark_aqua>" + u.text[next - 1], ""));
            lore.add(max ? "<green>Freigeschaltet" : "<gray>Preis: <gold>" + price(t, u, next));
            if (!max && have > 0) lore.addAll(List.of("", "<yellow>Benötigt: <blue>" + u.label(have) + " <green>✔"));
            m.set(u.row * 9 + u.col, icon(i, "<blue>" + u.label(next), lore.toArray(String[]::new)), c -> {
                if (gone(p) || max) return;
                if (t.up(u) != have) { witch(p); return; } // a team mate was faster
                if (!g.pay(p, price(t, u, next))) return;
                t.ups.put(u, next);
                g.upgraded(t, u, next);
                sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
                witch(p);
            });
        }
        m.open(p);
    }

    // ---- Dorfbewohner ----
    private void sell(Menu m, int slot, Player p, int price, String name, ItemStack icon, Supplier<ItemStack> goods, Runnable after) {
        int cost = g.team(p).up(Up.RABATT) > 0 ? Math.max(1, Math.round(price * .7f)) : price;
        m.set(slot, icon(icon, "<gold>" + name, "", "<gray>Preis: <gold>" + cost), c -> {
            if (gone(p)) return;
            ItemStack i = goods.get();
            if (i == null) return;
            if (!g.pay(p, cost)) return;
            give(p, i);
            g.bought(p, name);
            sound(p, Sound.ENTITY_ITEM_PICKUP, 1f);
            if (after != null) after.run();
        });
    }
    private void sell(Menu m, int slot, Player p, int price, String name, ItemStack i) { sell(m, slot, p, price, name, i.clone(), i::clone, null); }

    void items(Player p) {
        Cookies.Team t = g.team(p);
        Menu m = new Menu("Item-Shop", 4);
        for (int r = 0; r < 4; r++) m.set(r * 9 + 1, pane(t.c.of("STAINED_GLASS_PANE")), null);
        m.set(0, icon(of(IRON_AXE), "<gold>Ausrüstung"), null).set(9, icon(of(ANVIL), "<gold>Maschinen"), null).set(18, icon(of(FEATHER), "<gold>Hilfsmittel"), null).set(27, icon(of(BREWING_STAND), "<gold>Spezial"), null);
        Runnable sword = () -> g.progress(p, Cookies.Goal.SCHWERTKAMPF);
        sell(m, 2, p, 40, "Steinschwert", of(STONE_SWORD), () -> unbreakable(of(STONE_SWORD)), sword);
        sell(m, 3, p, 75, "Eisenschwert", of(IRON_SWORD), () -> unbreakable(of(IRON_SWORD)), sword);
        sell(m, 4, p, 30, "Bogen", unbreakable(of(BOW)));
        sell(m, 5, p, 2, "Pfeil", of(SPECTRAL_ARROW));
        m.set(6, icon(of(CHAINMAIL_CHESTPLATE), "<gold>Kettenhemd", "", "<gray>Preis: <gold>" + (t.up(Up.RABATT) > 0 ? 28 : 40)), c -> {
            if (gone(p)) return;
            ItemStack worn = p.getInventory().getChestplate();
            if (worn != null && worn.getType() == CHAINMAIL_CHESTPLATE) { Cookies.tell(p, "<red>Du trägst bereits ein Kettenhemd."); return; }
            if (!g.pay(p, t.up(Up.RABATT) > 0 ? 28 : 40)) return;
            p.getInventory().setChestplate(unbreakable(of(CHAINMAIL_CHESTPLATE)));
            g.bought(p, "Kettenhemd");
            sound(p, Sound.ITEM_ARMOR_EQUIP_CHAIN, 1f);
        });
        sell(m, 7, p, 30, "Goldaxt", unbreakable(of(GOLDEN_AXE)));
        sell(m, 8, p, 15, "Falle", Cookies.named(STRING, "falle", "<gold>Falle"));
        int s = 11;
        for (CookieMachine.Kind k : CookieMachine.Kind.values())
            sell(m, s++, p, k.price, k.name, of(k.icon), () -> {
                if (g.owned(t, k) < k.max) return Cookies.named(k.icon, "maschine_" + k.name(), "<gold>" + k.name);
                Cookies.tell(p, "<red>Dein Team hat bereits die maximale Anzahl dieser Maschine.");
                return null;
            }, null);
        sell(m, 20, p, 20, "Teleporter", Cookies.named(EXPERIENCE_BOTTLE, "teleporter", "<gold>Teleporter"));
        sell(m, 21, p, 50, "TNT", of(TNT));
        sell(m, 22, p, 2, "Sandstein", of(SANDSTONE, 2));
        sell(m, 23, p, 15, "Mine", Cookies.named(STONE_PRESSURE_PLATE, "mine", "<gold>Mine"));
        sell(m, 24, p, 3, "Wolkenblock", Cookies.named(SNOW_BLOCK, "wolke", "<gold>Wolkenblock"));
        m.set(25, icon(of(COOKIE, 2), "<gold>Cookie-Block verkaufen", "<gray>Tausche einen Cookie-Block", "<gray>gegen <gold>2 Cookies<gray>.", "", "<yellow>Shift-Klick: alle"), c -> {
            if (gone(p)) return;
            int n = g.takeBlocks(p, c.isShiftClick() ? Integer.MAX_VALUE : 1);
            if (n == 0) { Cookies.tell(p, "<red>Du hast keine Cookie-Blöcke."); return; }
            g.earn(p, 2 * n);
        });
        sell(m, 29, p, 30, "Goldapfel", of(GOLDEN_APPLE));
        sell(m, 30, p, 30, "Unsichtbarkeitstrank", potFx(POTION, "<gold>Unsichtbarkeitstrank", Color.SILVER, new PotionEffect(PotionEffectType.INVISIBILITY, 600, 0)));
        sell(m, 31, p, 35, "Cookiebreaker", Cookies.named(REDSTONE_TORCH, "breaker", "<gold>Cookiebreaker"));
        m.open(p);
    }

    // ---- Bankier and Ollis Papa ----
    private Menu yellow(Player p, String title) {
        Menu m = new Menu(title, 3);
        for (int i = 0; i < 27; i++) m.set(i, pane(g.team(p).c.of("STAINED_GLASS_PANE")), null);
        return m;
    }
    void bank(Player p) {
        Menu m = yellow(p, "Bankier");
        int[] n = {2, 8, 32, 64};
        for (int i = 0; i < 4; i++) {
            int amount = n[i];
            m.set(10 + i, icon(of(COOKIE, amount), "<gold>Klicke, um " + amount + " Cookies einzuzahlen", "", "<gray>Teamkonto: <gold>" + g.team(p).bank), c -> { if (!gone(p)) { g.deposit(p, amount); bank(p); } });
        }
        m.set(15, icon(of(LIME_DYE), "<gold>Alles einzahlen", "", "<gray>Dein Konto: <gold>" + g.account(p)), c -> { if (!gone(p)) { g.deposit(p, g.account(p)); bank(p); } });
        m.set(16, icon(of(BRICKS), "<gold>Cookie-Blöcke einzahlen", "<gray>Jeder Block bringt <gold>2 Cookies<gray>."), c -> {
            if (gone(p)) return;
            int k = g.takeBlocks(p, Integer.MAX_VALUE);
            if (k == 0) { Cookies.tell(p, "<red>Du hast keine Cookie-Blöcke."); return; }
            g.earn(p, 2 * k);
            g.deposit(p, 2 * k);
            bank(p);
        });
        m.open(p);
    }
    void papa(Player p) {
        Cookies.Team t = g.team(p);
        Menu m = yellow(p, "Ollis Papa");
        int[] n = {2, 8, 32, 64};
        for (int i = 0; i < 4; i++) {
            int amount = n[i];
            m.set(10 + 2 * i, icon(of(COOKIE, amount), "<gold>Klicke, um " + amount + " Cookies einzuzahlen", "", "<gray>Ollis Guthaben: <gold>" + t.olli), c -> {
                if (gone(p) || !g.pay(p, amount)) return;
                t.olli += amount;
                g.fed(p, amount);
                g.progress(p, Cookies.Goal.BAU);
                sound(p, Sound.ENTITY_VILLAGER_YES, 1f);
                papa(p);
            });
        }
        m.open(p);
    }

    // ---- Netherstern ----
    void goals(Player p) {
        Menu m = new Menu("Spielfortschritt", 2);
        for (Cookies.Goal q : Cookies.Goal.values()) {
            boolean done = g.reached(p, q);
            m.set(q.ordinal(), icon(of(done ? LIME_DYE : GRAY_DYE), (q.team ? "<yellow>Team: " : "") + "<white>" + q.name + (done ? " <green>✔" : ""), "<gray>" + q.text, "", "<gray>Belohnung: <gold>" + q.reward + " Cookies"), null);
        }
        m.open(p);
    }
}
