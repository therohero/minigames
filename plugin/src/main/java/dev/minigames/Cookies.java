package dev.minigames;

import dev.minigames.CookieShop.Up;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

import java.util.*;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;

/**
 * GommeHD's Cookies: collect cookies, build machines, buy upgrades and pay Ollis Papa until Olli has filled your tower. Texts are the German originals.
 * The rules follow the mode's last state (Minecraft 1.20, 2023 and 2024). What no source states is marked with "assumed".
 */
final class Cookies extends Game {
    static final int TOP = 70;
    /** The tower is 5 x 5 x 6 blocks. */
    static final int SIDE = 5, TALL = 6, CELLS = SIDE * SIDE * TALL;
    /** Tower blocks one TNT destroys at most, worth 80 cookies; assumed, as no source gives a number. */
    private static final int BLAST = 16;
    private static final int POOL = 21, DEEP = 3; // the sunken middle
    /** What Quick Spawn leaves of the waiting time of machines and cookie blocks. */
    static final double[] QUICK = {1, .8, .7};
    static final Material COOKIE_BLOCK = BRICKS; // what GommeHD uses too; its resource pack draws a cookie on it
    static final NamespacedKey KEY = new NamespacedKey("minigames", "cookies");
    private static final BedWars.C[] COLORS = {BedWars.C.YELLOW, BedWars.C.RED, BedWars.C.GREEN, BedWars.C.AQUA, BedWars.C.BLUE, BedWars.C.PINK, BedWars.C.WHITE, BedWars.C.GRAY};
    private static final String[] NAMES = {"Gelb", "Rot", "Grün", "Türkis", "Blau", "Pink", "Weiß", "Grau"};

    enum Goal {
        MITTE(false, "Ab zur Mitte", 10, "Hole mindestens einen Cookie aus der Mitte"), BANKIER(false, "Bankier", 30, "Zahle Cookies beim Bankier ein"),
        BAU(true, "Beginne den Bau", 15, "Gib Ollis Papa Cookies"), INDUSTRIE(true, "Industrialisierung", 30, "Kaufe und platziere eine Maschine"),
        UPGRADE(true, "Upgrade", 50, "Kaufe ein Upgrade"), SCHWERTKAMPF(false, "Schwertkampf", 5, "Kaufe ein Schwert"),
        MOERDERISCH(false, "Mörderisch", 10, "Töte einen Gegner"), SPAWNER(false, "Cookie-Spawner", 30, "Platziere 3 Cookie-Blöcke"),
        FARMER(false, "Cookie-Farmer", 25, "Zerstöre 20 Cookie-Blöcke"), MARATHON(false, "Marathonläufer", 30, "Laufe 100 Blöcke");
        final boolean team; final String name, text; final int reward;
        Goal(boolean team, String name, int reward, String text) { this.team = team; this.name = name; this.reward = reward; this.text = text; }
    }

    static final class Team {
        final int idx; final BedWars.C c; final String name;
        int x, z, fx, fz; // centre of the base, and the way out of the map from there
        int bank, olli, built, buildIn, alarmAt = -99, bought; boolean gone, hurt;
        final boolean[] cell = new boolean[CELLS];
        final Map<Up, Integer> ups = new EnumMap<>(Up.class);
        final Set<Goal> goals = EnumSet.noneOf(Goal.class);
        final List<CookieMachine> machines = new ArrayList<>();
        Villager son; TextDisplay plate;
        Team(int i) { idx = i; c = COLORS[i]; name = NAMES[i]; }
        int up(Up u) { return ups.getOrDefault(u, 0); }
        int percent() { return built * 100 / CELLS; }
        String label() { return "<" + c.text + ">" + name + "</" + c.text + ">"; }
    }
    /** A cookie block a player has put down; it grows back after being mined. */
    private static final class Spawner { final Team t; final BlockData ground; int back; Spawner(Team t, BlockData ground) { this.t = t; this.ground = ground; } }

    /** What a player has done in this match, for the statistics at the end and the achievements. */
    private static final class Round { int got, middle, rain, breaker, tnt, fed, machines, deaths, bath; final Set<String> items = new HashSet<>(); }
    /** Cookies somebody lost by dying. */
    private static final class Loot { final Player from, by; int taken; Loot(Player from, Player by) { this.from = from; this.by = by; } }

    final List<Team> teams = new ArrayList<>();
    private final Map<Player, Round> rounds = new HashMap<>();
    private final Map<UUID, Loot> loot = new HashMap<>();
    private boolean blood;
    private long startedAt;
    private final Map<Player, Integer> account = new HashMap<>(), placedCount = new HashMap<>(), minedCount = new HashMap<>(), jumpAt = new HashMap<>(), channelEnd = new HashMap<>();
    private final Map<Player, Double> walked = new HashMap<>();
    private final Map<Player, Set<Goal>> goals = new HashMap<>();
    private final Map<Player, Location> channel = new HashMap<>();
    private final Map<Block, Spawner> spawners = new HashMap<>();
    private final Map<Block, Team> traps = new HashMap<>(), mines = new HashMap<>();
    private Team blasting; // whose mine is exploding right now
    private final Map<Block, Integer> clouds = new HashMap<>();
    private final List<int[]> gold = new ArrayList<>();
    private final CookieShop shop = new CookieShop(this);
    private final int ringR, perBlock;
    private int ticks, eventAt = 180 + RND.nextInt(60);

    Cookies(GameType t) {
        super(t);
        t.opts.put("teams", Math.clamp(t.opt("teams"), 2, 8));
        t.opts.put("teamSize", Math.clamp(t.opt("teamSize"), 1, 4));
        for (int i = 0; i < t.opt("teams"); i++) teams.add(new Team(i));
        ringR = Math.max(44, teams.size() * 9);
        radius = ringR + 24;
        perBlock = Math.max(1, Math.round(t.opt("towerCookies") / (float) CELLS));
        killY = TOP - 30; maxY = TOP + 24;
        oldPvp = t.opt("oldCombat") > 0; // GommeHD had 1.8 combat until the 1.20 update
        for (Team x : teams) {
            double a = 2 * Math.PI * x.idx / teams.size();
            x.x = (int) Math.round(ringR * Math.cos(a)); x.z = (int) Math.round(ringR * Math.sin(a));
            if (Math.abs(x.x) >= Math.abs(x.z)) x.fx = x.x > 0 ? 1 : -1; else x.fz = x.z > 0 ? 1 : -1;
        }
    }
    @Override boolean hasTeams() { return true; }
    @Override NamedTextColor color(int t) { return teams.get(t).c.text; }
    Team team(Player p) { return teams.get(team.get(p)); }
    int size(Team t) { return (int) players.stream().filter(p -> Objects.equals(team.get(p), t.idx)).count(); }
    private List<Player> mates(Team t) { return alive.stream().filter(p -> team.get(p) == t.idx).toList(); }
    static void tell(Player p, String s) { msg(p, "<gray>[<gold>Cookies<gray>] " + s); }
    private void tell(Team t, String s) { mates(t).forEach(p -> tell(p, s)); }
    private void tellAll(String s) { say("<gray>[<gold>Cookies<gray>] " + s); }
    static ItemStack named(Material m, String id, String name) {
        ItemStack i = item(m, 1, name);
        i.editMeta(x -> x.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id));
        return i;
    }
    private static String id(ItemStack i) { return i == null || !i.hasItemMeta() ? "" : i.getItemMeta().getPersistentDataContainer().getOrDefault(KEY, PersistentDataType.STRING, ""); }
    static ItemStack cookieBlock() { return named(COOKIE_BLOCK, "block", "<gold>Cookie-Block"); }

    // ---- map ----
    /** Base position: a blocks out of the map and s sideways. The hut is at negative s, the tower at positive s. */
    private int[] off(Team t, int a, int s) { return new int[]{t.x + t.fx * a - t.fz * s, t.z + t.fz * a + t.fx * s}; }
    private Location spot(Team t, int a, int s, double y) { int[] o = off(t, a, s); Location l = at(o[0] + .5, y, o[1] + .5); l.setDirection(new Vector(-t.fx, 0, -t.fz)); return l; }
    private int[] cell(Team t, int i) { int[] o = off(t, 4 + i % SIDE, 4 + i / SIDE % SIDE); return new int[]{o[0], TOP + 2 + i / (SIDE * SIDE), o[1]}; }
    private Block cellBlock(Team t, int i) { int[] c = cell(t, i); return at(c[0], c[1], c[2]).getBlock(); }
    /** Position relative to the base as {out, side}. */
    private int[] local(Team t, Location l) { int x = l.getBlockX() - ox - t.x, z = l.getBlockZ() - t.z; return new int[]{x * t.fx + z * t.fz, -x * t.fz + z * t.fx}; }
    /** As far around the tower as a player can reach its blocks from; the original's distance is not known. */
    private boolean atTower(Team t, Location l) { int[] o = local(t, l); return o[0] >= -1 && o[0] <= 13 && o[1] >= -1 && o[1] <= 13 && l.getY() > TOP - 1; }
    private boolean inBase(Team t, Location l) { int[] o = local(t, l); return Math.abs(o[1]) <= 14 && o[0] >= -6 && o[0] <= 16; }

    @Override void build(Build b) {
        Scene s = new Scene(b);
        int edge = radius - 1;
        for (int x = -radius - 1; x <= radius + 1; x++) for (int z = -radius - 1; z <= radius + 1; z++) {
            double d = Math.hypot(x, z), n = s.noise(x, z, 6, 1);
            boolean low = d < POOL;
            int y = low ? TOP - DEEP : TOP;
            Material top = n > .72 ? Scene.any(COARSE_DIRT, ROOTED_DIRT, COARSE_DIRT) : n < .2 ? MOSS_BLOCK : n < .27 ? Scene.any(PODZOL, GRASS_BLOCK) : GRASS_BLOCK;
            s.set(x, y, z, top); s.set(x, y - 1, z, DIRT); s.set(x, y - 2, z, STONE); s.set(x, y - 3, z, STONE);
            if (!low && d < POOL + 1.5) for (int q = TOP - DEEP - 1; q < TOP; q++) s.set(x, q, z, q == TOP - 1 ? TERRACOTTA : Scene.any(STONE, ANDESITE, COBBLESTONE)); // rim of the middle
            double cliff = d - edge + 5 + s.noise(x, z, 9, 2) * 6;
            if (cliff > 3) { // jungle cliffs along the border, too high to climb and hollow where nobody can look
                int h = (int) Math.min(26, 9 + cliff * 2.2 + s.noise(x, z, 5, 3) * 7);
                for (int q = cliff > 9 ? h - 7 : 1; q <= h; q++) s.set(x, TOP + q, z, q == h ? Scene.any(GRASS_BLOCK, MOSS_BLOCK) : s.noise(x + q, z + q * 2, 4, 4) > .6 ? Scene.any(MOSSY_COBBLESTONE, ANDESITE) : STONE);
                if (Scene.chance(.02) && Math.max(Math.abs(x), Math.abs(z)) < radius - 3) { s.box(x, TOP + h + 1, z, x, TOP + h + 5, z, JUNGLE_LOG); s.ball(x, TOP + h + 6, z, 3, 1.8, JUNGLE_LEAVES); }
            }
        }
        middle(s);
        for (Team t : teams) path(s, t);
        for (Team t : teams) base(s, t);
        for (int x = -edge; x <= edge; x++) for (int z = -edge; z <= edge; z++) { // plants between the bases
            double d = Math.hypot(x, z);
            if (d > POOL + 3 && d < edge && s.noise(x, z, 5, 7) > .55 && Scene.chance(.35) && s.has(x, TOP, z) && !s.has(x, TOP + 1, z) && !near(x, z)) plant(s, x, z);
        }
        for (int i = 0; i < teams.size(); i++) { // a grove between every two bases
            double a = 2 * Math.PI * (i + .5) / teams.size();
            for (int k = 0; k < 4; k++) {
                double r = POOL + 9 + k * 7, w = a + (k % 2 == 0 ? .05 : -.05);
                int x = (int) Math.round(r * Math.cos(w)), z = (int) Math.round(r * Math.sin(w));
                if (r > edge - 7 || near(x, z)) continue;
                s.box(x, TOP + 1, z, x, TOP + 6, z, k % 2 == 0 ? ACACIA_LOG : JUNGLE_LOG);
                s.ball(x, TOP + 7, z, 3.4, 1.6, k % 2 == 0 ? ACACIA_LEAVES : JUNGLE_LEAVES); s.ball(x + 1.5, TOP + 8.5, z - 1, 2, 1.2, k % 2 == 0 ? ACACIA_LEAVES : JUNGLE_LEAVES);
            }
        }
        s.done();
    }
    private boolean near(int x, int z) { return teams.stream().anyMatch(t -> { int[] o = local(t, at(x, TOP, z)); return Math.abs(o[1]) <= 15 && o[0] >= -8 && o[0] <= 18; }); }
    private static void plant(Scene s, int x, int z) {
        if (Scene.chance(.12)) { s.box(x, TOP + 1, z, x, TOP + 1 + Scene.r(2), z, JUNGLE_LEAVES); return; }
        if (Scene.chance(.12)) {
            for (Bisected.Half h : Bisected.Half.values()) s.set(x, TOP + (h == Bisected.Half.BOTTOM ? 1 : 2), z, LILAC.createBlockData(d -> ((Bisected) d).setHalf(h)));
            s.set(x, TOP, z, GRASS_BLOCK);
            return;
        }
        s.set(x, TOP, z, GRASS_BLOCK);
        s.set(x, TOP + 1, z, Scene.any(SHORT_GRASS, SHORT_GRASS, FERN, FERN, ALLIUM, AZURE_BLUET));
    }

    /** The big tree with gold blocks set into a wooden walk around it. */
    private void middle(Scene s) {
        int y = TOP - DEEP;
        s.ring(0, y, 0, 6.5, 13.5, SPRUCE_PLANKS, SPRUCE_PLANKS, DARK_OAK_PLANKS);
        s.ring(0, y, 0, 13.5, 14.5, STRIPPED_SPRUCE_LOG);
        s.disc(0, y, 0, 6.5, ROOTED_DIRT, COARSE_DIRT, PODZOL);
        for (int q = 1; q <= 13; q++) { double r = q < 3 ? 3.4 - q * .5 : q < 9 ? 1.6 : 1.2; s.disc(q > 7 ? 1 : 0, y + q, 0, r, DARK_OAK_WOOD); }
        for (int i = 0; i < 6; i++) { // roots and branches
            double a = Math.PI / 3 * i + .3;
            for (double r = 2; r < 5.5; r += .5) { int x = (int) Math.round(r * Math.cos(a)), z = (int) Math.round(r * Math.sin(a)); s.box(x, y + 1, z, x, y + Math.max(1, (int) (4 - r * .7)), z, DARK_OAK_WOOD); }
            for (double r = 1; r < 7; r += .5) s.set(1 + (int) Math.round(r * Math.cos(a)), y + 10 + (int) (r * .55) + i % 2, (int) Math.round(r * Math.sin(a)), DARK_OAK_WOOD);
            double x = 1 + 7 * Math.cos(a), z = 7 * Math.sin(a);
            for (int px = -4; px <= 4; px++) for (int pz = -4; pz <= 4; pz++) { double d = Math.hypot(px, pz); if (d < 4.2) { s.free((int) Math.round(x) + px, y + 14 + i % 2, (int) Math.round(z) + pz, OAK_LEAVES); if (d < 2.6) s.free((int) Math.round(x) + px, y + 15 + i % 2, (int) Math.round(z) + pz, OAK_LEAVES); } }
        }
        s.ball(1, y + 16, 0, 5, 2.2, OAK_LEAVES);
        int n = Math.max(6, teams.size() * 2);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * (i + .5) / n;
            int[] g = {(int) Math.round(10 * Math.cos(a)), (int) Math.round(10 * Math.sin(a))};
            gold.add(g);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) s.set(g[0] + dx, y, g[1] + dz, dx == 0 && dz == 0 ? GOLD_BLOCK : STRIPPED_SPRUCE_LOG);
        }
        for (int i = 0; i < 40; i++) { double a = RND.nextDouble() * 7, r = 15.5 + RND.nextDouble() * 4; int x = (int) Math.round(r * Math.cos(a)), z = (int) Math.round(r * Math.sin(a)); s.set(x, y, z, GRASS_BLOCK); s.set(x, y + 1, z, Scene.any(FERN, SHORT_GRASS, FERN, OXEYE_DAISY)); }
    }
    /** A wooden path from the base into the middle, with steps down the rim. */
    private void path(Scene s, Team t) {
        double len = Math.hypot(t.x, t.z), dx = t.x / len, dz = t.z / len;
        for (double r = 13; r < len - 3; r += .4) for (double q = -2.4; q <= 2.4; q += .4) {
            int x = (int) Math.round(dx * r - dz * q), z = (int) Math.round(dz * r + dx * q);
            double d = Math.hypot(x, z);
            int y = d < POOL - 3 ? TOP - DEEP : d < POOL - 1.5 ? TOP - 2 : d < POOL ? TOP - 1 : TOP;
            for (int c = 1; c <= 4; c++) if (s.has(x, y + c, z)) s.set(x, y + c, z, AIR);
            for (int c = TOP - DEEP; c < y; c++) s.set(x, c, z, SPRUCE_PLANKS);
            s.set(x, y, z, Math.abs(q) > 2 ? STRIPPED_SPRUCE_LOG : Scene.any(SPRUCE_PLANKS, SPRUCE_PLANKS, SPRUCE_PLANKS, DARK_OAK_PLANKS));
        }
    }
    private void base(Scene s, Team t) {
        Material wool = t.c.of("WOOL"), clay = t.c.of("TERRACOTTA"), glass = t.c.of("STAINED_GLASS");
        for (int a = -7; a <= 13; a++) for (int c = -13; c <= 13; c++) { // clear and flatten
            int[] o = off(t, a, c);
            for (int y = TOP + 1; y <= TOP + 24; y++) if (s.has(o[0], y, o[1])) s.set(o[0], y, o[1], AIR);
            if (s.noise(o[0], o[1], 3, 9) > .62) s.set(o[0], TOP, o[1], Scene.any(COARSE_DIRT, GRAVEL, ROOTED_DIRT, ANDESITE));
        }
        for (int a = -4; a <= 3; a++) for (int c = -8; c <= -4; c++) { int[] o = off(t, a, c); s.set(o[0], TOP, o[1], Scene.any(SPRUCE_PLANKS, SPRUCE_PLANKS, DARK_OAK_PLANKS)); }
        // the hut: open to the middle, wool in the team colour between trunks, a pointed roof
        for (int a = 3; a <= 11; a++) for (int c = -11; c <= -1; c++) {
            int[] o = off(t, a, c);
            boolean wall = a == 11 || c == -11 || c == -1 || a == 3 && Math.abs(c + 6) > 2, post = (a == 3 || a == 11) && (c == -11 || c == -1) || a == 3 && Math.abs(c + 6) == 3;
            s.set(o[0], TOP, o[1], wall ? DARK_OAK_PLANKS : SPRUCE_PLANKS);
            if (wall) for (int y = 1; y <= 5; y++) s.set(o[0], TOP + y, o[1], post ? DARK_OAK_LOG : y == 1 ? SPRUCE_PLANKS : y == 3 && (a == 7 || c == -6) ? glass : wool);
            else if (a == 3) s.set(o[0], TOP + 5, o[1], DARK_OAK_PLANKS);
        }
        for (int k = 0; k <= 5; k++) for (int a = 2 + k; a <= 12 - k; a++) for (int c = -12 + k; c <= -k; c++) {
            boolean rim = a == 2 + k || a == 12 - k || c == -12 + k || c == -k;
            if (!rim) continue;
            int[] o = off(t, a, c);
            s.set(o[0], TOP + 6 + 2 * k, o[1], k % 2 == 0 ? DARK_OAK_PLANKS : clay);
            s.set(o[0], TOP + 7 + 2 * k, o[1], k % 2 == 0 ? wool : DARK_OAK_PLANKS);
        }
        int[] tip = off(t, 7, -6);
        s.box(tip[0], TOP + 16, tip[1], tip[0], TOP + 19, tip[1], DARK_OAK_FENCE); s.set(tip[0], TOP + 20, tip[1], LANTERN);
        s.hang(off(t, 7, -6)[0], TOP + 6, off(t, 7, -6)[1], LANTERN);
        for (int c : new int[]{-9, -6, -3}) { int[] o = off(t, c == -6 ? 9 : 7, c); s.set(o[0], TOP, o[1], t.c.of("CONCRETE")); }
        // the tower: a wooden platform, four pillars, glass at the corners and a ring on top
        for (int a = 2; a <= 10; a++) for (int c = 2; c <= 10; c++) {
            int[] o = off(t, a, c);
            boolean inside = a >= 3 && a <= 9 && c >= 3 && c <= 9, corner = (a == 3 || a == 9) && (c == 3 || c == 9), side = !corner && inside && (a == 3 || a == 9 || c == 3 || c == 9);
            s.set(o[0], TOP, o[1], DARK_OAK_PLANKS);
            if (!inside) { s.slab(o[0], TOP + 1, o[1], DARK_OAK_SLAB, false); continue; }
            s.set(o[0], TOP + 1, o[1], SPRUCE_PLANKS);
            if (corner) { s.box(o[0], TOP + 2, o[1], o[0], TOP + 9, o[1], TERRACOTTA); s.set(o[0], TOP + 10, o[1], clay); s.set(o[0], TOP + 11, o[1], wool); s.slab(o[0], TOP + 12, o[1], DARK_OAK_SLAB, false); }
            else if (side) {
                boolean pane = a == 4 || a == 8 || c == 4 || c == 8;
                if (pane) s.box(o[0], TOP + 2, o[1], o[0], TOP + 7, o[1], glass);
                s.set(o[0], TOP + 8, o[1], pane ? glass : TERRACOTTA); s.set(o[0], TOP + 9, o[1], TERRACOTTA);
            }
        }
        for (int c : new int[]{4, 7}) { int[] o = off(t, 0, c); s.set(o[0], TOP, o[1], t.c.of("CONCRETE")); }
        for (int c : new int[]{-12, 12}) { int[] o = off(t, -5, c); s.lamp(o[0], TOP + 1, o[1], Scene.Theme.MEADOW); }
    }

    @Override Location spawn(int i) {
        if (state.ordinal() < State.RUNNING.ordinal()) return ring(i, Math.max(8, max), 7, TOP - DEEP + 1);
        return home(teams.get(i % teams.size()));
    }
    private Location home(Team t) { return spot(t, 5, -6, TOP + 1); }

    // ---- start ----
    @Override void onStart() {
        fillTeams(teams.size());
        startedAt = System.currentTimeMillis();
        for (Team t : teams) {
            npc(Villager.class, spot(t, 7, -9, TOP + 1), "Bankier", "Cookies aufs Teamkonto einzahlen", "bank", t);
            npc(Witch.class, spot(t, 7, -3, TOP + 1), "Upgrades", "Für dein Team, Olli und Maschinen", "hexe", t);
            npc(Villager.class, spot(t, 9, -6, TOP + 1), "Händler", "Maschinen, Items, Tools", "items", t);
            npc(Villager.class, spot(t, 0, 4, TOP + 1), "Ollis Papa", "Gib mir Cookies, damit Olli den Turm weiterbaut", "papa", t);
            t.son = npc(Villager.class, spot(t, 0, 7, TOP + 1), "Olli", null, "olli", t);
            t.son.setBaby(); t.son.setAgeLock(true);
            t.gone = size(t) == 0;
            at(off(t, 0, 10)[0], TOP + 1, off(t, 0, 10)[1]).getBlock().setType(LIGHT_WEIGHTED_PRESSURE_PLATE, false);
            t.plate = w.spawn(spot(t, 0, 10, TOP + 2.6), TextDisplay.class, d -> { d.setBillboard(Display.Billboard.CENTER); d.text(t("<gold>Teleporter</gold>\n<red>Noch nicht freigeschaltet")); });
        }
        for (Player p : players) {
            account.put(p, 0);
            goals.put(p, EnumSet.noneOf(Goal.class));
            p.teleport(home(team(p)));
            equip(p);
            tell(p, "<yellow>Das Spiel beginnt");
            tell(p, "<green>Du bist nun in Team " + team(p).label() + ".");
        }
    }
    private <T extends Mob> T npc(Class<T> type, Location l, String name, String text, String tag, Team t) {
        if (text != null) w.spawn(l.clone().add(0, 2.35, 0), TextDisplay.class, d -> { d.text(t("<green>" + name + "</green>\n<gray>" + text)); d.setBillboard(Display.Billboard.CENTER); d.setLineWidth(400); });
        return w.spawn(l, type, v -> {
            v.setAI(false); v.setInvulnerable(true); v.setSilent(true); v.setPersistent(true); v.setRemoveWhenFarAway(false); v.setCollidable(false);
            v.addScoreboardTag(tag); v.addScoreboardTag("team" + t.idx);
            if (v instanceof Villager x) x.setProfession(tag.equals("bank") ? Villager.Profession.LIBRARIAN : Villager.Profession.NONE);
        });
    }
    private void equip(Player p) {
        Team t = team(p);
        p.getInventory().setItem(0, pick(t));
        p.getInventory().setItem(8, item(NETHER_STAR, 1, "<gold>Spielfortschritt <gray>(Rechtsklick)"));
        armor(p);
        effects(p);
    }
    private static ItemStack pick(Team t) {
        ItemStack i = unbreakable(of(IRON_PICKAXE));
        return t.up(Up.EFFIZIENZ) > 0 ? ench(i, Enchantment.EFFICIENCY, t.up(Up.EFFIZIENZ)) : i;
    }
    private void armor(Player p) {
        Team t = team(p);
        PlayerInventory inv = p.getInventory();
        if (inv.getChestplate() == null || inv.getChestplate().getType() != CHAINMAIL_CHESTPLATE) inv.setChestplate(leather(LEATHER_CHESTPLATE, t));
        if (t.up(Up.RUESTUNG) == 0) return;
        inv.setHelmet(leather(LEATHER_HELMET, t)); inv.setLeggings(leather(LEATHER_LEGGINGS, t)); inv.setBoots(leather(LEATHER_BOOTS, t));
    }
    private static ItemStack leather(Material m, Team t) { ItemStack i = unbreakable(of(m)); i.editMeta(LeatherArmorMeta.class, x -> x.setColor(t.c.dye)); return i; }
    private void effects(Player p) { int l = team(p).up(Up.SCHNELLIGKEIT); if (l > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, l - 1, false, false)); }

    void upgraded(Team t, Up u, int level) {
        tell(t, "<green>Dein Team hat das Upgrade <blue>" + u.label(level) + "</blue> freigeschaltet");
        for (Player p : mates(t)) switch (u) {
            case EFFIZIENZ -> { for (ItemStack i : p.getInventory().getContents()) if (i != null && i.getType() == IRON_PICKAXE) ench(i, Enchantment.EFFICIENCY, level); }
            case RUESTUNG -> armor(p);
            case SCHNELLIGKEIT -> effects(p);
            default -> {}
        }
        if (u == Up.TELEPORT) t.plate.text(t("<gold>Teleporter</gold>\n<green>Bereit"));
        if (Arrays.stream(Up.values()).allMatch(x -> t.up(x) == x.price.length)) mates(t).forEach(Feats.C_UPGRADES::reach);
        if (List.of(Up.HEILUNG, Up.STAERKE, Up.LANGSAMKEIT, Up.SCHWAECHE).stream().allMatch(x -> t.up(x) > 0)) mates(t).forEach(Feats.C_ALCHEMIST::reach);
        Player any = mates(t).stream().findFirst().orElse(null);
        if (any != null) progress(any, Goal.UPGRADE);
    }

    // ---- accounts ----
    int account(Player p) { return account.getOrDefault(p, 0); }
    private Round round(Player p) { return rounds.computeIfAbsent(p, k -> new Round()); }
    void earn(Player p, int n) {
        account.merge(p, n, Integer::sum);
        if ((round(p).got += n) >= 1000) Feats.C_RUSH.reach(p);
        Feats.C_FARMER.add(p, n);
    }
    void fed(Player p, int n) {
        if ((round(p).fed += n) >= 1000) Feats.C_GENEROUS.reach(p);
        Feats.C_WORKER.add(p, n);
    }
    void bought(Player p, String what) {
        if (Arrays.stream(CookieMachine.Kind.values()).anyMatch(k -> k.name.equals(what))) {
            if (what.equals(CookieMachine.Kind.SCHREIN.name)) Feats.C_SHRINE.reach(p);
            if (++team(p).bought >= 10) mates(team(p)).forEach(Feats.C_BUSINESS::reach);
            return;
        }
        if (what.equals("Eisenschwert")) Feats.C_SWORD.reach(p);
        round(p).items.add(what);
        if (round(p).items.size() == 15) Feats.C_EVERYTHING.reach(p); // everything the trader sells except the machines, assumed
    }
    void deposit(Player p, int n) {
        n = Math.min(n, account(p));
        if (n <= 0) { tell(p, "<red>Du hast nicht genug Cookies."); return; }
        account.merge(p, -n, Integer::sum);
        team(p).bank += n;
        sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f);
        progress(p, Goal.BANKIER);
    }
    /** The own account pays if it can cover everything, otherwise the team account pays everything. */
    boolean pay(Player p, int n) {
        if (account(p) >= n) account.merge(p, -n, Integer::sum);
        else if (team(p).bank >= n) team(p).bank -= n;
        else { tell(p, "<red>Du hast nicht genug Cookies."); sound(p, Sound.ENTITY_VILLAGER_NO, 1); return false; }
        return true;
    }
    int takeBlocks(Player p, int most) {
        int n = 0;
        for (ItemStack i : p.getInventory().getContents()) if (id(i).equals("block")) { int k = Math.min(most - n, i.getAmount()); i.subtract(k); n += k; if (n >= most) break; }
        return n;
    }
    boolean reached(Player p, Goal q) { return q.team ? team(p).goals.contains(q) : goals.get(p).contains(q); }
    void progress(Player p, Goal q) {
        Team t = team(p);
        if (!(q.team ? t.goals : goals.get(p)).add(q)) return;
        if (q.team) { t.bank += q.reward; tell(t, "<gray>Dein Team hat den Fortschritt <white>„" + q.name + "“</white> erzielt. <gold>+" + q.reward + " Cookies"); }
        else { earn(p, q.reward); tell(p, "<gray>Du hast den Fortschritt <white>„" + q.name + "“</white> erzielt. <gold>+" + q.reward + " Cookies"); }
        sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.2f);
    }
    /** Drops n cookies one by one, so they do not count until somebody walks over them. */
    static void cookies(Location l, int n) { cookies(l, n, null); }
    private static void cookies(Location l, int n, String tag) {
        for (int i = 0; i < n; i++) {
            Item c = l.getWorld().dropItem(l, of(COOKIE));
            c.setCanPlayerPickup(false); c.setCanMobPickup(false);
            if (tag != null) c.addScoreboardTag(tag);
            c.setVelocity(new Vector((RND.nextDouble() - .5) * .16, .2, (RND.nextDouble() - .5) * .16));
        }
    }

    // ---- time ----
    @Override void onTick() {
        ticks++;
        if (ticks % 2 != 0) return;
        for (Player p : alive) for (Item i : w.getNearbyEntitiesByType(Item.class, p.getLocation().add(0, .8, 0), 1.4, 1.3, 1.4)) {
            if (i.getItemStack().getType() != COOKIE || i.getTicksLived() < 6) continue;
            int n = i.getItemStack().getAmount();
            Loot from = loot.remove(i.getUniqueId());
            if (from != null && from.from == p) account.merge(p, n, Integer::sum); else earn(p, n);
            if (from != null && from.by == p && (from.taken += n) >= 200) Feats.C_THIEF.reach(p);
            boolean rain = i.getScoreboardTags().contains("rain");
            if (rain && (round(p).rain += n) > 700) Feats.C_RAIN.reach(p);
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, .4f, 1.6f);
            i.remove();
            if (Math.hypot(i.getX() - ox, i.getZ()) < POOL) { progress(p, Goal.MITTE); if (!rain && (round(p).middle += n) >= 50) Feats.C_MIDDLE.reach(p); }
        }
        for (Team t : teams) {
            boolean slow = size(t) == 0;
            t.machines.forEach(m -> m.tick(slow));
            olli(t);
            if (state != State.RUNNING) return;
        }
        if (ticks % 10 == 0) {
            spawners.forEach((b, s) -> { if (s.back > 0 && ticks >= s.back && b.getWorld().getNearbyEntities(b.getBoundingBox().shift(b.getX(), b.getY(), b.getZ()).expand(.5), e -> e instanceof Player).isEmpty()) { b.setType(COOKIE_BLOCK, false); s.back = 0; } });
            clouds.entrySet().removeIf(e -> { if (ticks < e.getValue()) return false; placed.remove(e.getKey()); if (e.getKey().getType() == SNOW_BLOCK) e.getKey().setType(AIR); return true; });
            for (Player p : alive) { p.sendActionBar(t("<" + team(p).c.text + ">Team " + team(p).name)); around(p); }
        }
    }
    /** Olli lays a block every 1.4 seconds as long as he has cookies left; in a recording of May 2024 he filled half a percent of the tower a second. */
    private void olli(Team t) {
        if (t.olli < perBlock || (t.buildIn -= 2) > 0 || t.gone) return;
        int i = 0;
        while (i < CELLS && t.cell[i]) i++;
        if (i == CELLS) return;
        if (RND.nextInt(10) >= t.up(Up.SPARSAMKEIT)) t.olli -= perBlock;
        t.buildIn = (int) (28 / (1 + .1 * t.up(Up.TEMPO)));
        t.cell[i] = true;
        t.built++;
        Block b = cellBlock(t, i);
        b.setType(COOKIE_BLOCK, false);
        w.playSound(b.getLocation(), Sound.BLOCK_STONE_PLACE, .8f, 1);
        if (t.son != null) { t.son.swingMainHand(); t.son.setRotation(t.son.getYaw() + 40, 0); }
        if (t.built == CELLS) win(players.stream().filter(p -> team.get(p) == t.idx).toList());
    }
    @Override void win(Collection<Player> winners) {
        boolean over = state == State.ENDING;
        super.win(winners);
        if (over || winners.isEmpty()) return;
        Team t = team(winners.iterator().next());
        for (Player p : players) title(p, "<" + t.c.text + ">Team " + t.name, "<gray>hat die Runde gewonnen", 4000);
        long ms = System.currentTimeMillis() - startedAt;
        for (Player p : players) {
            Round r = round(p);
            boolean won = team.get(p) == t.idx;
            for (String s : List.of("Kills: <yellow>" + kills.getOrDefault(p, 0), "Cookies: <yellow>" + String.format(Locale.GERMANY, "%,d", r.got), "Platzierte Maschinen: <yellow>" + r.machines, "",
                    "Gewonnen: " + (won ? "<green>✔" : "<red>✘"), "Dauer: <yellow>" + String.format("%d:%02d:%02d.%03d", ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000))) msg(p, "<gray>" + s);
            if (!won) continue;
            Feats.C_WINS.add(p, 1);
            if (teams.stream().anyMatch(o -> o != t && o.percent() >= 99)) Feats.C_CLOSE.reach(p);
            if (r.deaths == 0) Feats.C_DEATHLESS.reach(p);
            if (time <= 10 * 60) Feats.C_FAST.reach(p);
            if (t.up(Up.TEMPO) == 0) Feats.C_CALM.reach(p);
            if (account(p) >= 3000) Feats.C_MISER.reach(p);
            if (t.machines.isEmpty()) Feats.C_MANUAL.reach(p);
            if (!t.hurt) Feats.C_UNTOUCHED.reach(p);
        }
    }
    /** Upgrades that work on whoever is close: base effects, the guard, tower protection and machine security. Runs twice a second. */
    private void around(Player p) {
        Location l = p.getLocation();
        for (Team t : teams) {
            boolean own = team.get(p) == t.idx, base = inBase(t, l), tower = atTower(t, l);
            if (own) { if (base && t.up(Up.HEILUNG) > 0 && ticks % 80 == 0 && p.getHealth() < 20) p.heal(1); continue; }
            if (t.gone) continue;
            if (base && t.up(Up.LANGSAMKEIT) > 0) fx(p, PotionEffectType.SLOWNESS, 0);
            if (base && t.up(Up.SCHWAECHE) > 0) fx(p, PotionEffectType.WEAKNESS, 0);
            if (tower) {
                if (t.up(Up.RESISTENZ) > 0) fx(p, PotionEffectType.MINING_FATIGUE, t.up(Up.RESISTENZ) - 1);
                if (t.up(Up.WAECHTER) > 1) { fx(p, PotionEffectType.GLOWING, 0); p.removePotionEffect(PotionEffectType.INVISIBILITY); }
                if (t.up(Up.WAECHTER) > 0 && time - t.alarmAt > 10) {
                    t.alarmAt = time;
                    tell(t, "<red>In der Nähe deines Turms befinden sich Gegner!");
                    mates(t).forEach(o -> sound(o, Sound.BLOCK_NOTE_BLOCK_BELL, .7f));
                }
            }
            if (t.up(Up.SICHERHEIT) > 0) for (CookieMachine m : t.machines) if (m.base.getLocation().distanceSquared(l) < 20) { p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0, false, false)); break; }
        }
        PotionEffect weak = p.getPotionEffect(PotionEffectType.WEAKNESS);
        soften(p, weak != null && weak.getDuration() > 10);
    }
    private static void fx(Player p, PotionEffectType e, int level) { p.addPotionEffect(new PotionEffect(e, 30, level, false, false)); }

    @Override void chat(Player p, String text) { if (state == State.ENDING && text.strip().equalsIgnoreCase("gg")) Feats.C_GG.reach(p); }
    @Override void onSecond() {
        for (Player p : alive) {
            Block b = p.getLocation().getBlock();
            boolean well = b.getType() == WATER && teams.stream().anyMatch(t -> t.machines.stream().anyMatch(m -> m.kind == CookieMachine.Kind.BRUNNEN && m.covers(b)));
            round(p).bath = well ? round(p).bath + 1 : 0;
            if (round(p).bath == 15) Feats.C_BATH.reach(p);
        }
        for (Player p : List.copyOf(channel.keySet())) { // Teleporter: three seconds without moving
            if (!alive.contains(p)) { channel.remove(p); continue; }
            if (time < channelEnd.get(p)) continue;
            channel.remove(p);
            p.teleport(home(team(p)));
            sound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1);
        }
        for (Team t : teams) if (t.up(Up.SICHERHEIT) > 0) t.machines.forEach(CookieMachine::warn);
        if (time >= eventAt) { eventAt = time + 110 + RND.nextInt(130); if (RND.nextInt(5) > 0) rain(); else crate(); } // all five events in recordings of 2024 were rain, two to four minutes apart
        if (time >= type.opt("maxMinutes") * 60) { tellAll("<yellow>Die Zeit ist abgelaufen. Unentschieden!"); win(List.of()); }
    }
    private void rain() {
        tellAll("<green>Ein Keksregen ist irgendwo aufgetaucht! Holt sie euch alle!");
        Location l = clearing();
        for (int i = 0; i < 150; i++) later(3 * i, () -> { // the amount is assumed; there was an achievement for more than 700 in a round
            if (state != State.RUNNING) return;
            double a = RND.nextDouble() * 2 * Math.PI, r = RND.nextDouble() * 4;
            cookies(l.clone().add(r * Math.cos(a), 7, r * Math.sin(a)), 1, "rain");
        });
    }
    /** A random place outside the bases with nothing above it. */
    private Location clearing() {
        for (int i = 0; i < 200; i++) {
            double a = RND.nextDouble() * 2 * Math.PI, r = POOL + 4 + RND.nextDouble() * (ringR - POOL - 4);
            int x = (int) (r * Math.cos(a)), z = (int) (r * Math.sin(a));
            if (near(x, z)) continue;
            Location c = at(x + .5, TOP + 1, z + .5);
            if (c.getBlock().isPassable() && c.clone().add(0, 8, 0).getBlock().isEmpty() && w.getHighestBlockYAt(c) <= TOP + 1) return c;
        }
        return at(.5, TOP - DEEP + 1, 11.5);
    }
    /** A crate falls from the sky somewhere outside the bases: 100-150 cookies for single players, 150-250 for pairs, 150-350 for bigger teams. */
    private void crate() {
        int[] n = switch (type.opt("teamSize")) { case 1 -> new int[]{100, 150}; case 2 -> new int[]{150, 250}; default -> new int[]{150, 350}; };
        int amount = n[0] + RND.nextInt(n[1] - n[0] + 1);
        Location to = clearing();
        tellAll("<gold><bold>Lieferung! <yellow>Irgendwo auf der Map landet eine Kiste voller Cookies.");
        w.spawn(to, Firework.class, f -> { var m = f.getFireworkMeta(); m.addEffect(FireworkEffect.builder().withColor(Color.WHITE).with(FireworkEffect.Type.BALL_LARGE).build()); m.setPower(1); f.setFireworkMeta(m); });
        BlockDisplay box = w.spawn(to.clone().add(-.5, 30, -.5), BlockDisplay.class, d -> { d.setBlock(BARREL.createBlockData()); d.setTeleportDuration(59); });
        later(3, () -> box.teleport(to.clone().add(-.5, 0, -.5)));
        later(65, () -> {
            box.remove();
            if (state != State.RUNNING) return;
            w.playSound(to, Sound.BLOCK_WOOD_BREAK, 2, .7f);
            for (int left = amount; left > 0; ) { // stacks of up to four keep the number of items low
                int k = Math.min(left, 4); left -= k;
                Item c = w.dropItem(to, of(COOKIE, k));
                c.setCanPlayerPickup(false); c.setCanMobPickup(false);
                double a = RND.nextDouble() * 2 * Math.PI, v = .1 + RND.nextDouble() * .25;
                c.setVelocity(new Vector(v * Math.cos(a), .3, v * Math.sin(a)));
            }
        });
    }

    // ---- blocks ----
    private boolean isGold(Block b) { return b.getY() == TOP - DEEP && gold.stream().anyMatch(g -> b.getX() == ox + g[0] && b.getZ() == g[1]); }
    private boolean mined(Player p) { return minedCount.merge(p, 1, Integer::sum) >= 20; }
    @Override boolean breakOk(Player p, Block b) {
        Team mine = team(p);
        if (isGold(b)) { // stays where it is, so it can be mined again at once
            Location l = b.getLocation().add(.5, 1.1, .5);
            int r = RND.nextInt(10), bonus = new int[]{0, 10, 15, 20}[mine.up(Up.DROPBONUS)];
            cookies(l, (r < 7 ? 1 : r < 9 ? 2 : 3) + (RND.nextInt(100) < bonus ? 2 : 0));
            if (RND.nextInt(100) < 4 + bonus / 2) w.dropItem(l, cookieBlock());
            w.playSound(l, Sound.BLOCK_METAL_BREAK, .8f, 1);
            w.spawnParticle(Particle.FLAME, l, 6, .3, .2, .3, .02);
            return false;
        }
        for (Team t : teams) if (atTower(t, b.getLocation())) for (int i = 0; i < CELLS; i++) if (t.cell[i] && cellBlock(t, i).equals(b)) {
            if (t == mine) { tell(p, "<red>Du kannst deinen eigenen Turm nicht abbauen."); return false; }
            crumble(t, i);
            t.hurt = true;
            if (mined(p)) progress(p, Goal.FARMER);
            return false;
        }
        Spawner s = spawners.get(b);
        if (s != null) {
            if (s.back > 0) return false;
            s.back = ticks + (int) (300 * QUICK[s.t.up(Up.QUICKSPAWN)]); // 15 seconds, assumed
            b.setType(AIR, false);
            Location l = b.getLocation().add(.5, .3, .5);
            cookies(l, 1);
            if (RND.nextInt(20) == 0) w.dropItem(l, cookieBlock());
            w.playSound(l, Sound.BLOCK_STONE_BREAK, .8f, 1);
            if (mined(p)) progress(p, Goal.FARMER);
            return false;
        }
        return placed.contains(b);
    }
    private void crumble(Team t, int i) {
        t.cell[i] = false;
        t.built--;
        Block b = cellBlock(t, i);
        w.spawnParticle(Particle.BLOCK, b.getLocation().add(.5, .5, .5), 20, .3, .3, .3, b.getBlockData());
        w.playSound(b.getLocation(), Sound.BLOCK_STONE_BREAK, 1, 1);
        b.setType(AIR, false);
    }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) {
        placed.remove(b);
        if (traps.remove(b) != null | mines.remove(b) != null | clouds.remove(b) != null) e.noDrops();
    }
    @Override boolean placeOk(Player p, Block b) {
        if (Math.hypot(b.getX() - ox, b.getZ()) < 14.5) { tell(p, "<red>Du kannst hier nichts platzieren."); return false; }
        for (Team t : teams) {
            int[] o = local(t, b.getLocation());
            boolean hut = o[0] >= 1 && o[0] <= 12 && o[1] >= -12 && o[1] <= 0, tower = o[0] >= -1 && o[0] <= 10 && o[1] >= 2 && o[1] <= 10;
            if ((hut || tower) && b.getY() <= TOP + 13 || t.machines.stream().anyMatch(m -> m.covers(b))) { tell(p, "<red>Du kannst hier nichts platzieren."); return false; }
        }
        if (b.getType() == COOKIE_BLOCK && (!b.getRelative(BlockFace.DOWN).getType().isOccluding() || placed.contains(b.getRelative(BlockFace.DOWN)) || spawners.containsKey(b.getRelative(BlockFace.DOWN)))) { tell(p, "<red>Cookie-Blöcke müssen auf dem Boden stehen."); return false; }
        return true;
    }
    @Override void placedBlock(Player p, Block b) {
        Team t = team(p);
        switch (b.getType()) {
            case TNT -> { if (++round(p).tnt == 10) Feats.C_TNT.reach(p); later(1, () -> b.setType(AIR)); w.spawn(b.getLocation().add(.5, 0, .5), TNTPrimed.class, x -> { x.setSource(p); x.setFuseTicks(60); }); return; }
            case BRICKS -> {
                Block ground = b.getRelative(BlockFace.DOWN);
                spawners.put(b, new Spawner(t, ground.getBlockData()));
                ground.setType(BEDROCK, false);
                if (placedCount.merge(p, 1, Integer::sum) >= 3) progress(p, Goal.SPAWNER);
                return;
            }
            case SNOW_BLOCK -> clouds.put(b, ticks + 100); // 5 seconds, assumed from the same item in BedWars
            case STONE_PRESSURE_PLATE -> mines.put(b, t);
            case TRIPWIRE -> traps.put(b, t);
            default -> {}
        }
        placed.add(b);
    }
    /** TNT breaks towers, fences and sandstone. Resistenz saves a quarter of the tower blocks per level, as an early forum post says. */
    @Override void explode(List<Block> blocks) {
        for (Team t : teams) {
            List<Integer> hit = new ArrayList<>();
            for (int i = 0; i < CELLS; i++) if (t.cell[i] && blocks.contains(cellBlock(t, i))) hit.add(i);
            Collections.shuffle(hit, RND);
            int n = Math.round(Math.min(BLAST, hit.size()) * (1 - .25f * t.up(Up.RESISTENZ)));
            for (int i : hit.subList(0, n)) { crumble(t, i); t.hurt = true; }
        }
        blocks.removeIf(b -> !placed.contains(b));
        blocks.forEach(b -> { placed.remove(b); traps.remove(b); mines.remove(b); clouds.remove(b); });
    }

    int owned(Team t, CookieMachine.Kind k) {
        int n = (int) t.machines.stream().filter(m -> m.kind == k).count();
        for (Player p : mates(t)) for (ItemStack i : p.getInventory().getContents()) if (id(i).equals("maschine_" + k.name())) n += i.getAmount();
        return n;
    }
    private void machine(Player p, Block ground, ItemStack hand, CookieMachine.Kind k) {
        Team t = team(p);
        int[] o = local(t, ground.getLocation());
        boolean ok = ground.getY() == TOP && o[0] >= -16 && Math.abs(o[1]) <= 26 && Math.hypot(ground.getX() - ox, ground.getZ()) > POOL + 5 && !outside(ground.getLocation(), -4) && CookieMachine.fits(ground);
        for (int x = -2; ok && x <= 2; x++) for (int z = -2; z <= 2; z++) {
            Block b = ground.getRelative(x, 1, z);
            for (Team q : teams) { int[] c = local(q, b.getLocation()); if (c[0] >= -1 && c[0] <= 12 && c[1] >= -12 && c[1] <= 11 || q != t && inBase(q, b.getLocation())) ok = false; }
        }
        if (ok) for (Team q : teams) if (q.machines.stream().anyMatch(m -> m.overlaps(ground))) ok = false;
        if (!ok || t.machines.stream().filter(m -> m.kind == k).count() >= k.max) { tell(p, "<red>Du kannst diese Maschine hier nicht platzieren."); return; }
        hand.subtract();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 2; y >= 1; y--) if (!ground.getRelative(x, y, z).getType().isAir()) ground.getRelative(x, y, z).setType(AIR, false);
        t.machines.add(new CookieMachine(k, t, ground, p.getFacing()));
        progress(p, Goal.INDUSTRIE);
        round(p).machines++;
        Feats.C_MACHINES.add(p, 1);
        if (k == CookieMachine.Kind.BAUM && t.machines.stream().filter(m -> m.kind == k).count() == k.max) Feats.C_TREES.reach(p);
    }

    // ---- items and villagers ----
    private boolean ownNpc(Player p, Entity e) {
        if (e.getScoreboardTags().contains("team" + team.get(p))) return true;
        tell(p, "<red>Das ist nicht deine Basis.");
        return false;
    }
    @Override void interactEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        Set<String> tags = e.getRightClicked().getScoreboardTags();
        if (tags.stream().noneMatch(s -> s.startsWith("team"))) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND || state != State.RUNNING || !alive.contains(p) || !ownNpc(p, e.getRightClicked())) return;
        if (tags.contains("bank")) shop.bank(p);
        else if (tags.contains("hexe")) shop.witch(p);
        else if (tags.contains("items")) shop.items(p);
        else shop.papa(p);
    }
    /** Einfaches einzahlen: hitting the banker pays everything in. */
    @Override void attackEntity(Player p, Entity e) {
        if (e.getScoreboardTags().contains("bank") && team(p).up(Up.EINZAHLEN) > 0 && ownNpc(p, e)) deposit(p, account(p));
    }
    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (state != State.RUNNING) return;
        if (e.getAction() == Action.PHYSICAL) { if (e.getClickedBlock().getType() != LIGHT_WEIGHTED_PRESSURE_PLATE) e.setCancelled(true); return; }
        ItemStack i = e.getItem();
        if (i == null) return;
        Block b = e.getClickedBlock();
        String id = id(i);
        if (id.equals("breaker")) {
            e.setCancelled(true);
            Spawner s = b == null ? null : spawners.get(b);
            if (e.getAction() != Action.LEFT_CLICK_BLOCK || s == null) return;
            spawners.remove(b);
            b.setType(AIR, false);
            b.getRelative(BlockFace.DOWN).setBlockData(s.ground, false);
            w.playSound(b.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, .5f, 1.6f);
            if (RND.nextInt(4) == 0) cookies(b.getLocation().add(.5, .3, .5), 3);
            i.subtract();
            if (++round(p).breaker == 30) Feats.C_BREAKER.reach(p);
            return;
        }
        if (!e.getAction().isRightClick()) return;
        if (i.getType() == NETHER_STAR) { e.setCancelled(true); shop.goals(p); }
        else if (id.equals("teleporter")) {
            e.setCancelled(true);
            if (channel.containsKey(p)) return;
            i.subtract();
            channel.put(p, p.getLocation());
            channelEnd.put(p, time + 3);
            tell(p, "<gray>Du wirst in <gold>3 Sekunden</gold> teleportiert. Bewege dich nicht!");
        } else if (id.startsWith("maschine_")) {
            e.setCancelled(true);
            if (b == null || e.getBlockFace() != BlockFace.UP) return;
            machine(p, b.isPassable() ? b.getRelative(BlockFace.DOWN) : b, i, CookieMachine.Kind.valueOf(id.substring(9)));
        }
    }
    @Override void move(Player p, PlayerMoveEvent e) {
        Location a = e.getFrom(), b = e.getTo();
        double d = Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
        if (d == 0) return;
        if (channel.containsKey(p) && channel.get(p).distanceSquared(b) > .1) { channel.remove(p); tell(p, "<red>Teleport abgebrochen."); }
        if (d < 2) { double far = walked.merge(p, d, Double::sum); if (far >= 100) progress(p, Goal.MARATHON); if (far > 2000 && far - d <= 2000) Feats.C_MARATHON.reach(p); }
        Block at = b.getBlock();
        Team t = team(p), trap = traps.get(at), mine = mines.get(at);
        if (trap != null && trap != t) {
            traps.remove(at); placed.remove(at); at.setType(AIR);
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 180, 2)); p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 180, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 180, 1));
            tell(trap, "<red>" + p.getName() + " ist in eure Falle gelaufen!");
            mates(trap).forEach(o -> sound(o, Sound.BLOCK_NOTE_BLOCK_BELL, .7f));
        }
        if (mine != null && mine != t) {
            mines.remove(at); placed.remove(at); at.setType(AIR);
            blasting = mine;
            w.createExplosion(at.getLocation().add(.5, .2, .5), 2.2f, false, false);
            blasting = null;
        }
        int level = t.up(Up.TELEPORT);
        if (at.getType() == LIGHT_WEIGHTED_PRESSURE_PLATE && Arrays.equals(local(t, at.getLocation()), new int[]{0, 10})) {
            if (level == 0) { if (!a.getBlock().equals(at)) tell(p, "<red>Das Upgrade für den Teleporter wurde noch nicht freigeschaltet"); return; }
            int ready = jumpAt.getOrDefault(p, 0);
            if (time < ready) { p.sendActionBar(t("<red>Noch " + (ready - time) + " Sekunden")); return; }
            jumpAt.put(p, time + new int[]{30, 20, 10}[level - 1]);
            later(1, () -> { if (alive.contains(p)) { p.teleport(spot(t, 3, 6, TOP + 10)); sound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1.3f); } });
        }
    }

    // ---- fighting ----
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (blasting != null && team(v) == blasting) return false; // a mine does not hurt the team that laid it
        if (a != null && a != v && team(a).up(Up.STAERKE) > 0 && inBase(team(a), a.getLocation())) e.setDamage(e.getDamage() * 1.5);
        if (a != null && a != v && e.getDamageSource().getDirectEntity() instanceof AbstractArrow && a.getLocation().distance(v.getLocation()) >= 30) Feats.C_SNIPER.reach(a);
        return true;
    }
    /** Half of the own account is dropped, as three recordings show; then the player is back in the base at once. */
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        boolean by = killer != null && killer != p;
        for (Player o : players) if (o != p) tell(o, by ? name(p) + " <gray>wurde von " + name(killer) + " <gray>getötet" : name(p) + " <gray>ist gestorben");
        tell(p, by ? "<red>Du wurdest von " + name(killer) + " <red>getötet" : "<red>Du bist gestorben");
        int lost = account(p) / 2;
        account.merge(p, -lost, Integer::sum);
        round(p).deaths++;
        if (by) { progress(killer, Goal.MOERDERISCH); if (!blood) { blood = true; Feats.C_FIRST_BLOOD.reach(killer); } }
        if (lost > 0 && p.getY() > TOP - DEEP) {
            Loot from = new Loot(p, by ? killer : null);
            for (int left = lost; left > 0; left -= 64) { Item k = w.dropItem(p.getLocation().add(0, .5, 0), of(COOKIE, Math.min(left, 64))); k.setCanPlayerPickup(false); k.setCanMobPickup(false); loot.put(k.getUniqueId(), from); }
        }
        channel.remove(p);
        Team t = team(p);
        reset(p, GameMode.SURVIVAL);
        if (oldPvp) attr(p, org.bukkit.attribute.Attribute.ATTACK_SPEED, 1024);
        p.teleport(home(t));
        equip(p);
        p.setNoDamageTicks(40);
    }
    @Override void quitAlive(Player p) {
        Team t = team(p);
        channel.remove(p);
        int left = mates(t).size();
        if (left > 0) { tellAll("Team " + t.label() + " <gray>hat noch " + left + " Spieler."); return; }
        t.gone = true;
        tellAll("<red>Team " + t.label() + " <red>wurde vernichtet!");
    }

    // ---- scoreboard ----
    @Override List<String> board(Player p) {
        if (!team.containsKey(p)) { List<String> l = new ArrayList<>(); l.add(""); teams.stream().filter(t -> !t.gone).forEach(t -> l.add(t.label() + "<gray>: <green>" + t.percent() + "%")); return l; }
        Team t = team(p);
        List<String> l = new ArrayList<>(List.of("", "<white>Dein Konto:", "<gold>" + account(p) + " Cookies", " ", "<white>Teamkonto:", "<yellow>" + t.bank + " Cookies", "  ", "<white>Turm:", "<green>" + t.percent() + "%"));
        if (t.up(Up.AUGE) > 0) { l.add("   "); String s = ""; int n = 0; for (Team o : teams) if (o != t && !o.gone) { s += (s.isEmpty() ? "" : "  ") + "<" + o.c.text + ">" + o.name + " " + o.percent() + "%"; if (++n % 2 == 0) { l.add(s); s = ""; } } if (!s.isEmpty()) l.add(s); }
        return l;
    }
}
