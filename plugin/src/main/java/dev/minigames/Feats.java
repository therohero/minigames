package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * GommeHD's achievements for SpeedUHC and Cookies and the levels and ranking points of SpeedUHC, kept in stats.yml.
 * Names and conditions of the achievements are those of the fan guide gommeachievements.de. Tiers and what gives experience come from GommeHD's news,
 * the 15 and 30 experience from the SkyWars changelog, whose level system SpeedUHC took over. "Assumed" marks what no source states.
 */
enum Feats {
    // ---- SpeedUHC ----
    U_BLOCK("Erster Block", "Baue den ersten Block in einer Runde ab"), U_SMITH("Schmied", "Kombiniere zwei Items im Amboss"),
    U_CREATIVE("Kreativmodus – nur ein Traum!", "Stirb an Fallschaden"), U_FALL("Autsch, das tut weh!", "Stirb an Fallschaden"), // the guide has the same text for both
    U_ENCHANTER("Zauberer", "Verzaubere jedes Teil deiner Rüstung"), U_DIAMOND("Nur das Beste", "Rüste dich mit einer vollständigen Diamantrüstung aus"),
    U_SUICIDE("Lebe wohl", "Töte dich selbst in einer Runde"), U_PEARL("Enderman", "Wirf eine Enderperle"),
    U_TREES("Ich und mein Holz", "Fälle 30 Bäume", 30), U_BUILDER("Bob der Baumeister", "Platziere mindestens 200 Blöcke in einer Runde"),
    U_FIVE("Terminator", "Töte 5 Spieler in einer Runde"), U_FIRST_DEATH("First Death", "Stirb in einer Runde als erster Spieler"),
    U_GG("FairPlay", "Schreibe am Ende einer Runde „GG“ in den Chat"), U_FIRST_BLOOD("Erstes Blut", "Töte in einer Runde als Erster einen Gegner"),
    U_SHARP("Oh Gott, ist das scharf", "Besitze ein Schwert mit Schärfe V"), U_BOOM("Und BOOM!", "Töte 1 Spieler mit TNT"),
    U_SNIPER("Sniper", "Töte 3 Spieler aus einer Entfernung von 30 Blöcken mit einem Bogen oder einer Armbrust", 3),
    U_FAST("Speedrunner", "Gewinne eine Runde innerhalb von 20 Minuten"), U_CROSSBOW("Schützen", "Töte 3 Spieler mit einer Armbrust", 3),
    U_FUTURE("Willkommen, in der Zukunft", "Nutze insgesamt 10 neue Crafting-Rezepte aus der 1.20", 10), U_BIOMES("Entdecker", "Betritt 7 unterschiedliche Biome in einer Runde"),
    U_TEAM("Teamspieler", "Sammle 250 Teamkills", 250), U_GEMS("Das funkelt so schön", "Sammle 350 Diamanten", 350),
    U_APPLES("Goldenes Leben", "Erhalte 1.500 Goldene Äpfel durch Bäume", 1500), U_KILLS("Serienmörder", "Erreiche insgesamt 200 Kills", 200),
    U_WINS("Zielstrebig", "Gewinne insgesamt 150 Runden", 150), U_ROUNDS2("Langzeitspieler", "Spiele insgesamt 1.000 Runden", 1000),
    U_WALK("In Topform", "Laufe insgesamt 10.000 Blöcke weit", 10_000), U_ROUNDS("Ja, kein Leben", "Spiele insgesamt 500 Runden", 500),
    U_WINS2("Siegessicher", "Gewinne insgesamt 400 Runden", 400), U_ALL("Meilenstein", "Schließe alle aktuellen Erfolge ab"),
    // ---- Cookies; nobody has published the solution of the four riddles, so they cannot be earned ----
    C_RUSH("Cookierausch", "Sammle 1.000 Cookies in einer einzigen Runde"), C_SWORD("Eisenschwert", "Kaufe ein Eisenschwert"),
    C_THIEF("Dieb", "Erbeute in einer einzigen Runde 200 Cookies durch das Töten eines Gegners"), C_CLOSE("Das war knapp", "Gewinne eine Runde, in der der Turm eines Gegners zu 99% gefüllt ist"),
    C_FIRST_BLOOD("Erstes Blut", "Töte in einer Runde als Erster einen Gegner"), C_SNIPER("Sniper", "Triff einen Spieler aus 30 Blöcken Entfernung"),
    C_GG("FairPlay", "Schreibe am Ende einer Runde „GG“ in den Chat"), C_TNT("Sprengmeister", "Zünde 10 TNT in einer einzigen Runde"), C_SHRINE("Nur das Beste", "Kaufe einen Schrein"),
    C_UPGRADES("Fortschrittlich", "Aktiviert in eurem Team alle Upgrades in einer einzigen Runde"), C_BUSINESS("Geschäftsmann", "Kauft in eurem Team 10 Maschinen in einer einzigen Runde"),
    C_DEATHLESS("Übermenschlich", "Gewinne eine Runde, ohne ein einziges Mal zu sterben"), C_MIDDLE("Immer im Zentrum", "Hole dir in einer einzigen Runde 50 Cookies aus der Mitte"),
    C_MARATHON("Marathon", "Laufe in einer einzigen Runde mehr als 2.000 Blöcke"), C_FAST("Das ging aber schnell", "Gewinne ein Spiel innerhalb von 10 Minuten"),
    C_SNAIL("Schnecke", "Rätsel: Probiers mal mit Gemütlichkeit", -1), C_BREAKER("Cookiestealer", "Zerstöre in einer Runde 30 Cookieblöcke mit dem Cookiebreaker"),
    C_ALCHEMIST("Alchemist", "Aktiviert in eurem Team alle Trank-Upgrades"), C_COLLECTOR("Sammler", "Rätsel: Manchmal sollte man sich nicht nur auf eine Sache konzentrieren", -1),
    C_TREES("Förster", "Platziere die maximale Anzahl an Cookiebäumen in einer Runde"), C_CALM("Nur mit der Ruhe", "Gewinne eine Runde, ohne das Turm-Upgrade Geschwindigkeit zu kaufen"),
    C_MISER("Geizhals", "Gewinne eine Runde und habe am Ende der Runde 3.000 Cookies auf deinem Konto"), C_RAIN("Regnerisch", "Sammle in einer Runde mehr als 700 Cookies über Keksregen"),
    C_MANUAL("Wer braucht das schon", "Gewinne eine Runde, ohne eine Maschine genutzt zu haben"), C_WINS("Zielstrebig", "Gewinne insgesamt 250 Runden", 250),
    C_FARMER("Farmer", "Sammle insgesamt 250.000 Cookies", 250_000), C_WORKER("Bauarbeiter", "Gib Olli insgesamt 75.000 Cookies", 75_000),
    C_BATH("Abkühlung", "Halte dich für 15 Sekunden in einem Brunnen auf"), C_EVERYTHING("Abwechslungsreich", "Kaufe dir jedes Item in einer Runde"),
    C_TOUR("Erkundungstour", "Rätsel: Ich wollte nur mal kurz Hallo sagen", -1), C_UNTOUCHED("Unaufhaltbar", "Gewinne eine Runde, ohne dass ein Gegner deinen Turm schwächt"),
    C_GENEROUS("Der macht das schon", "Gib Ollis Vater in einer einzigen Runde 1.000 Cookies"), C_CAUGHT("Ertappt!", "Rätsel: Wen haben wir denn da?", -1),
    C_MACHINES("Maschine!", "Platziere insgesamt 500 Maschinen", 500);

    enum Mode { SPEEDUHC("SpeedUHC", "<gray>[<green>SpeedUHC<gray>] "), COOKIES("Cookies", "<gray>[<gold>Cookies<gray>] "); final String name, prefix; Mode(String name, String prefix) { this.name = name; this.prefix = prefix; } }

    static final int KILL_XP = 15, WIN_XP = 30, ROUND_XP = 5 /* assumed */, FEAT_XP = 50 /* assumed */, START_POINTS = 200;
    final String title, text;
    /** How often something has to happen over all rounds; 0 for something done at once, -1 if nobody knows how. */
    final int goal;
    Feats(String title, String text) { this(title, text, 0); }
    Feats(String title, String text, int goal) { this.title = title; this.text = text; this.goal = goal; }
    Mode mode() { return name().startsWith("U_") ? Mode.SPEEDUHC : Mode.COOKIES; }
    static List<Feats> of(Mode m) { return Arrays.stream(values()).filter(f -> f.mode() == m).toList(); }

    private static Stats stats() { return Main.get().stats; }
    private static String key(Mode m, String k) { return m.name().toLowerCase() + "." + k; }

    // ---- achievements ----
    static List<String> done(UUID id, Mode m) { return stats().raw(id, key(m, "feats")) instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of(); }
    boolean has(Player p) { return done(p.getUniqueId(), mode()).contains(name()); }
    void reach(Player p) {
        if (goal < 0 || has(p)) return;
        List<String> l = new ArrayList<>(done(p.getUniqueId(), mode()));
        l.add(name());
        stats().raw(p.getUniqueId(), key(mode(), "feats"), l);
        U.msg(p, mode().prefix + "<gray>Du hast den Erfolg <hover:show_text:'<gray>" + text + "'><yellow>„" + title + "“</yellow></hover> erreicht!");
        U.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        xp(p, mode(), FEAT_XP);
        if (mode() == Mode.SPEEDUHC && of(Mode.SPEEDUHC).stream().allMatch(f -> f == U_ALL || l.contains(f.name()))) U_ALL.reach(p);
    }
    /** Counts towards an achievement that spans rounds. */
    void add(Player p, int n) {
        if (n <= 0) return;
        String k = key(mode(), "count." + name());
        stats().add(p, k, n);
        if (stats().get(p.getUniqueId(), k) >= goal) reach(p);
    }
    /** Like add, but the same thing counts only once. */
    void addNew(Player p, String what) {
        String k = key(mode(), "seen." + name());
        List<String> l = new ArrayList<>(stats().raw(p.getUniqueId(), k) instanceof List<?> old ? old.stream().map(String::valueOf).toList() : List.of());
        if (l.contains(what)) return;
        l.add(what);
        stats().raw(p.getUniqueId(), k, l);
        add(p, 1);
    }

    // ---- levels, SpeedUHC only ----
    /** Experience from this level to the next. GommeHD only says that it grows with the level; the numbers are assumed. */
    static int need(int level) { return 100 + 10 * level; }
    /** {level, experience within it} */
    static int[] level(UUID id, Mode m) {
        int xp = stats().get(id, key(m, "xp")), l = 0;
        while (xp >= need(l)) xp -= need(l++);
        return new int[]{l, xp};
    }
    static String colored(int level) {
        String[] tier = {"#cd7f32", "#d9764a", "#c0c8d0", "#ffd700", "#2ecc71", "#5ee7ec", "#a873e8"};
        String c = tier[Math.min(6, level / 20)];
        return "<" + c + ">" + level + "</" + c + ">";
    }
    static String tier(int level) { return List.of("Bronze", "Kupfer", "Silber", "Gold", "Smaragd", "Diamant", "Amethyst").get(Math.min(6, level / 20)); }
    static void xp(Player p, Mode m, int n) {
        if (m != Mode.SPEEDUHC) return;
        int before = level(p.getUniqueId(), m)[0];
        stats().add(p, key(m, "xp"), n);
        int now = level(p.getUniqueId(), m)[0];
        U.msg(p, m.prefix + "<green>+" + n + " Erfahrung");
        if (now == before) return;
        U.msg(p, m.prefix + "<yellow>Du bist nun Level " + colored(now) + "</yellow> <gray>(" + tier(now) + ")");
        U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1f);
    }

    // ---- ranking points, SpeedUHC only ----
    static int points(UUID id) { return stats().raw(id, key(Mode.SPEEDUHC, "points")) instanceof Number n ? n.intValue() : START_POINTS; }
    /** The dead player loses a fortieth of their points to the killer. Returns how many. */
    static int steal(Player killer, Player dead) {
        int n = Math.round(points(dead.getUniqueId()) / 40f);
        setPoints(dead, points(dead.getUniqueId()) - n);
        setPoints(killer, points(killer.getUniqueId()) + n);
        U.msg(killer, Mode.SPEEDUHC.prefix + "<green>+" + n + " Punkte");
        U.msg(dead, Mode.SPEEDUHC.prefix + "<red>-" + n + " Punkte");
        return n;
    }
    static void setPoints(Player p, int n) { stats().raw(p.getUniqueId(), key(Mode.SPEEDUHC, "points"), n); }

    // ---- commands ----
    static void show(Player to, OfflinePlayer of) {
        String name = of.getName() == null ? "?" : of.getName();
        for (Mode m : Mode.values()) {
            int[] l = level(of.getUniqueId(), m);
            U.msg(to, "<yellow>" + m.name + " <gray>" + name + ": " + (m == Mode.SPEEDUHC ? "Level " + colored(l[0]) + " (" + tier(l[0]) + ") <gray>" + l[1] + "/" + need(l[0]) + " Erfahrung, <white>" + points(of.getUniqueId()) + "</white> Punkte, " : "")
                    + "<white>" + done(of.getUniqueId(), m).size() + "</white>/" + of(m).size() + " Erfolge");
        }
        if (to.getUniqueId().equals(of.getUniqueId())) U.msg(to, "<click:run_command:/achievements><green>[Erfolge ansehen]</click>");
    }
    static void menu(Player p, Mode m) {
        Menu menu = new Menu(m.name + " Erfolge", 6);
        int i = 0;
        for (Feats f : of(m)) {
            boolean has = f.has(p);
            List<String> lore = new ArrayList<>(List.of(f.text));
            if (f.goal > 0 && !has) lore.add("<yellow>" + stats().get(p.getUniqueId(), key(m, "count." + f.name())) + "/" + f.goal);
            if (f.goal < 0) lore.add("<red>Die Lösung ist nicht bekannt");
            ItemStack it = U.item(has ? Material.LIME_DYE : f.goal < 0 ? Material.PAPER : Material.GRAY_DYE, 1, (has ? "<green>" : "<white>") + f.title, lore.toArray(String[]::new));
            menu.set(i++, it, null);
        }
        Mode other = m == Mode.SPEEDUHC ? Mode.COOKIES : Mode.SPEEDUHC;
        menu.set(49, U.item(other == Mode.COOKIES ? Material.COOKIE : Material.GOLDEN_APPLE, 1, "<yellow>" + other.name + " Erfolge"), c -> menu(p, other));
        menu.open(p);
    }
}
