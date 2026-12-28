package dev.minigames;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;

import java.util.*;

import static org.bukkit.Material.*;

/**
 * GommeHD's SpeedUHC in its last state (Minecraft 1.20, 2023): farm in peace, get teleported together, fight inside a closing border, end in a deathmatch arena.
 * Phases, times, border and texts were read off recordings of that version, the rules come from GommeHD's announcements. "Assumed" marks what no source states.
 */
final class SpeedUhc extends Game {
    private static final int SKY = 300, ROOM = 8, CAGE = 3, FARM_BORDER = 450, FIGHT_BORDER = 225, LAST_BORDER = 40, FLOOR = 100, GRAVE_SECONDS = 45, NO_FALL_SECONDS = 60;
    private static final String PREFIX = "<gray>[<green>SpeedUHC<gray>] ";
    private static final NamespacedKey HEAD = new NamespacedKey("minigames", "golden_head");
    private static final NamedTextColor[] COLORS = {NamedTextColor.RED, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.YELLOW, NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.GOLD, NamedTextColor.WHITE};

    private enum Phase {
        CAGE("Startet in", "Die Runde beginnt in"), FARM("Teleport in", "Der Teleport findet in"), PREPARE("Vorbereitungsphase in", "Die Vorbereitungsphase beginnt in"),
        READY("Kampfphase in", "Die Kampfphase beginnt in"), FIGHT("Deathmatch in", "Das Deathmatch beginnt in"), DEATHMATCH("Ende in", "Das Deathmatch endet in");
        final String board, chat;
        Phase(String board, String chat) { this.board = board; this.chat = chat; }
    }
    /**
     * What could be voted for after the 1.20 update. Fireless and Enchantless were seen in recordings of that version, Shieldless was announced with it.
     * Bowless is remembered by a player. Vein Miner, a scenario in 2020, was simply always on until the fight by then, see brokeBlock.
     * NoClean, Diamondless and Rodless are missing on purpose: that update removed them.
     */
    enum Scenario {
        NONE("Kein Szenario", BARRIER, "Eine normale Runde"),
        FIRELESS("Fireless", LAVA_BUCKET, "Man kann keine Art von Feuerschaden kriegen"),
        ENCHANTLESS("Enchantless", ENCHANTING_TABLE, "Items können nicht verzaubert werden"),
        SHIELDLESS("Shieldless", SHIELD, "Schilde können weder hergestellt noch benutzt werden"),
        BOWLESS("Bowless", BOW, "Bögen können weder hergestellt noch benutzt werden");
        final String title, text;
        final Material icon;
        Scenario(String title, Material icon, String text) { this.title = title; this.icon = icon; this.text = text; }
    }
    private record Grave(Block block, BlockData before, Inventory inv, int until) {}

    private final Map<Player, Scenario> votes = new HashMap<>();
    private final Map<Block, Grave> graves = new HashMap<>();
    private final Map<Integer, Double> damage = new HashMap<>();
    private final Map<Integer, Inventory> packs = new HashMap<>();
    private final Set<Chunk> loaded = new HashSet<>();
    private final List<Location> cages = new ArrayList<>();
    private final Map<Player, Integer> built = new HashMap<>(), won = new HashMap<>();
    private final Map<Player, Set<String>> biomes = new HashMap<>();
    private final Map<Player, Location> walkedFrom = new HashMap<>();
    private final World home = Main.get().uhcWorld;
    private final int size, arenaRadius;
    private Scenario scenario = Scenario.NONE;
    private Phase phase = Phase.CAGE;
    private int left, length, held, homeSlot, arenaSlot = -1;
    private double rate;
    private boolean closed, arenaReady, dug, mined, blood, died;

    SpeedUhc(GameType t) {
        super(t, Main.get().uhcWorld);
        size = Math.max(1, t.opt("teamSize"));
        arenaRadius = size > 2 ? 34 : 26; // the arenas for teams of 3 and 4 were bigger
        radius = ROOM; // only the waiting room is loaded up front, the rest follows the players
        border = FARM_BORDER;
        killY = w.getMinHeight() - 16; maxY = w.getMaxHeight();
        hunger = true; regen = false; pvp = false;
    }

    // ---- waiting ----
    @Override boolean slotOk(int cx) {
        int wet = 0;
        for (int i = 0; i < 17; i++) {
            double a = Math.PI * 2 * i / 8, r = i == 16 ? 0 : i < 8 ? 120 : 330;
            String k = w.vanillaBiomeProvider().getBiome(w, cx + (int) (r * Math.cos(a)), 64, (int) (r * Math.sin(a))).getKey().getKey();
            if (k.contains("ocean")) wet++;
        }
        return wet <= 2;
    }
    /** Waiting room in the sky, a golden apple in glass. */
    @Override void build(Build b) {
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 8, leaf = x >= 1 && x <= 4 && z <= -5 && z >= -7 && x + z >= -5 && x + z <= -2, stem = x == 0 && z <= -4 && z >= -7;
            double d = Math.hypot(x * .95, z - 1);
            b.set(x, SKY, z, edge ? GOLD_BLOCK : stem ? BROWN_STAINED_GLASS : leaf ? LIME_STAINED_GLASS : d < 1.2 ? SEA_LANTERN : d <= 5.2 ? (x + z < -2 ? YELLOW_STAINED_GLASS : ORANGE_STAINED_GLASS) : GLASS);
            if (edge) for (int y = 1; y <= 3; y++) b.set(x, SKY + y, z, BARRIER);
        }
    }
    private void clearRoom() { for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = SKY; y <= SKY + 3; y++) home.getBlockAt(homeSlot * 1024 + x, y, z).setType(AIR, false); }
    @Override Location spawn(int s) { return phase == Phase.DEATHMATCH ? ring(s, max, arenaRadius * .65, FLOOR + 1) : ring(s, max, 5, SKY + 1); }

    private int teams() { return Math.max(1, max / size); }
    /** In the middle of a chunk, so that a cage needs only that one: every separate place makes the generator prepare a wide area around it. */
    private Location spot(int i, int n, double r) {
        Location l = ring(i, n, r, 0);
        l.setX((l.getBlockX() & ~15) + 8.5);
        l.setZ((l.getBlockZ() & ~15) + 8.5);
        return l;
    }
    /** Where the cages of the farming phase hang; fight cages are closer together. Both distances are assumed. */
    private static final double SPREAD = .6;

    @Override void onBuilt() {
        homeSlot = slot;
        for (int i = 0; i < teams(); i++) load(spot(i, teams(), FARM_BORDER * SPREAD));
    }
    private void load(Location l) {
        home.getChunkAtAsync(l.getBlockX() >> 4, l.getBlockZ() >> 4).thenAccept(c -> {
            if (closed) return;
            c.addPluginChunkTicket(Main.get());
            loaded.add(c);
            if (!dug && loaded.size() >= teams()) { dug = true; UhcWorld.structures(home, homeSlot * 1024, type.opt("netherStructures"), FARM_BORDER - 20, () -> closed); } // landing places first
        });
    }
    /** Holds the countdown until the terrain is there, but never for more than a minute. */
    @Override void second() {
        if (state == State.STARTING && loaded.size() < teams() && held++ < 60) {
            for (Player p : players) p.sendActionBar(U.t("<yellow>Die Welt wird vorbereitet..."));
            return;
        }
        super.second();
    }

    @Override void onWait(Player p) { p.getInventory().setItem(0, U.item(PAPER, 1, "<yellow>Szenario wählen <gray>(Rechtsklick)")); }
    private void voteMenu(Player p) {
        Menu m = new Menu("Szenarien", 1);
        int slot = 1;
        for (Scenario s : Scenario.values()) {
            long n = players.stream().filter(o -> votes.get(o) == s).count();
            ItemStack i = U.item(s.icon, 1, (s == Scenario.NONE ? "<red>" : "<yellow>") + s.title, s.text, "", "Stimmen: <green>" + n);
            i.setAmount((int) Math.max(1, n));
            m.set(slot++, i, c -> {
                if (state.ordinal() < State.RUNNING.ordinal() && players.contains(p)) { votes.put(p, s); tell(p, "Du hast für <yellow>" + s.title + "</yellow> gestimmt."); }
                p.closeInventory();
            });
        }
        m.open(p);
    }
    /** The scenario with the most votes; the first one in the menu wins a tie, so that the scoreboard never shows another one than is played. */
    private Scenario count() {
        Map<Scenario, Integer> n = new EnumMap<>(Scenario.class);
        votes.forEach((p, s) -> { if (players.contains(p)) n.merge(s, 1, Integer::sum); });
        Scenario best = Scenario.NONE;
        for (Scenario s : n.keySet()) if (n.get(s) > n.getOrDefault(best, 0)) best = s;
        return best;
    }

    // ---- phases ----
    @Override boolean hasTeams() { return size > 1; }
    @Override NamedTextColor color(int t) { return COLORS[t % COLORS.length]; }
    private void info(String s) { say(PREFIX + s); }
    private static void tell(Player p, String s) { U.msg(p, PREFIX + s); }
    private List<Player> mates(int t) { return alive.stream().filter(p -> team.get(p) == t).toList(); }
    private int livingTeams() { return (int) alive.stream().map(team::get).distinct().count(); }
    private boolean caged() { return phase == Phase.CAGE || phase == Phase.PREPARE; }
    private void enter(Phase p, int seconds) { phase = p; left = length = Math.max(1, seconds); }

    @Override void onStart() {
        scenario = count();
        for (Player p : players) { Feats.U_ROUNDS.add(p, 1); Feats.U_ROUNDS2.add(p, 1); }
        if (hasTeams()) fillTeams(Math.max(2, (players.size() + size - 1) / size), size); // full teams, not many lonely players
         else { int i = 0; for (Player p : players) team.put(p, i++); }
        if (Main.get().games.games.stream().noneMatch(g -> g != this && g instanceof SpeedUhc && g.state == State.RUNNING)) { home.setTime(1000); home.setStorm(false); }
        info("<yellow>Alle Spieler werden in die Arena teleportiert!");
        toCages(FARM_BORDER * SPREAD, teams());
        clearRoom();
        for (Player p : players) p.getInventory().addItem(U.ench(U.of(IRON_PICKAXE), org.bukkit.enchantments.Enchantment.EFFICIENCY, 1, org.bukkit.enchantments.Enchantment.UNBREAKING, 1));
        enter(Phase.CAGE, 10);
    }

    /** Every team gets a glass box high above the ground, spread evenly over n places. */
    private void toCages(double r, int n) {
        List<Integer> ids = new ArrayList<>(alive.stream().map(team::get).distinct().toList());
        Collections.shuffle(ids);
        for (int i = 0; i < ids.size(); i++) {
            Location l = spot(i * n / ids.size(), n, r);
            l.setY(Math.min(SKY, home.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) + 90));
            glass(l, GLASS);
            cages.add(l);
            for (Player p : mates(ids.get(i))) {
                p.closeInventory();
                p.leaveVehicle();
                p.eject();
                p.teleport(l.clone().add(0, 1, 0));
                p.setFallDistance(0);
            }
        }
    }
    private void glass(Location l, Material m) {
        for (int x = -CAGE; x <= CAGE; x++) for (int y = 0; y <= CAGE * 2; y++) for (int z = -CAGE; z <= CAGE; z++)
            if (Math.abs(x) == CAGE || Math.abs(z) == CAGE || y == 0 || y == CAGE * 2) home.getBlockAt(l.getBlockX() + x, l.getBlockY() + y, l.getBlockZ() + z).setType(m, false);
    }
    private void openCages() {
        for (Location l : cages) {
            glass(l, AIR);
            home.spawnParticle(Particle.EXPLOSION_EMITTER, l.clone().add(0, 3, 0), 1);
            home.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
        }
        cages.clear();
    }

    @Override void onSecond() {
        for (Grave g : List.copyOf(graves.values())) if (time >= g.until) remove(g);
        if (!caged()) for (Player p : alive) feats(p);
        left--;
        if (left > 0) { announce(); during(); return; }
        switch (phase) {
            case CAGE -> farm();
            case FARM -> {
                if (!fightPlacesLoaded()) { left = 1; return; }
                info("<yellow>Alle Spieler werden teleportiert!");
                fallDamage = false;
                toCages(FIGHT_BORDER * SPREAD, livingTeams());
                for (Player p : alive) for (PotionEffectType t : List.of(PotionEffectType.HASTE, PotionEffectType.RESISTANCE, PotionEffectType.DOLPHINS_GRACE)) p.removePotionEffect(t);
                enter(Phase.PREPARE, 10);
            }
            case PREPARE -> { openCages(); info("<green>Fallschaden wurde deaktiviert!"); enter(Phase.READY, 30); }
            case READY -> fight();
            case FIGHT -> { if (arenaReady) deathmatch(); else left = 1; }
            case DEATHMATCH -> {
                // Whoever dealt the most damage in the deathmatch wins
                double most = damage.values().stream().mapToDouble(d -> d).max().orElse(0);
                List<Integer> best = damage.keySet().stream().filter(t -> damage.get(t) == most && !mates(t).isEmpty()).toList();
                info("<yellow>Die Zeit ist abgelaufen!");
                win(best.size() != 1 ? List.of() : players.stream().filter(p -> best.get(0).equals(team.get(p))).toList());
            }
        }
    }
    private void announce() {
        if (!(left == 60 || left == 40 || left == 30 || left == 20 || left <= 10)) return;
        info(phase.chat + " <yellow>" + left + "</yellow> Sekunde" + (left == 1 ? "" : "n") + (phase == Phase.FARM ? " statt" : ""));
        if (left <= 5) for (Player p : players) { U.title(p, "<red>" + left, "", 800); U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1f); }
    }
    private void during() {
        if (phase == Phase.FARM) {
            if (length - left == NO_FALL_SECONDS) { fallDamage = true; info("<red>Fallschaden ist nun aktiviert!"); }
            if (left == 45) fightPlacesLoaded();
        } else if (phase == Phase.FIGHT && length - left > length / 15) shrink(LAST_BORDER, rate);
        for (Player p : alive) p.sendActionBar(U.t(hasTeams() ? "<red>Teaming mit anderen Teams ist verboten" : "<red>Teaming ist verboten"));
    }

    /** Asks for the terrain below the next cages. The places move when somebody dies, and loading them on the spot would freeze the server. */
    private boolean fightPlacesLoaded() {
        boolean all = true;
        for (int i = 0, n = livingTeams(); i < n; i++) {
            Location l = spot(i, n, FIGHT_BORDER * SPREAD);
            if (loaded.stream().anyMatch(c -> c.getX() == l.getBlockX() >> 4 && c.getZ() == l.getBlockZ() >> 4)) continue;
            all = false;
            load(l);
        }
        return all;
    }
    private void farm() {
        openCages();
        fallDamage = false;
        int minutes = Math.max(1, type.opt("farmMinutes"));
        enter(Phase.FARM, minutes * 60);
        for (Player p : alive) {
            U.title(p, "<gold>Schutzzeit", "<red>" + minutes + " Minute" + (minutes == 1 ? "" : "n"), 2500);
            p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, PotionEffect.INFINITE_DURATION, 0, false, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 2, false, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, PotionEffect.INFINITE_DURATION, 1, false, false, true));
        }
        info("<green>Fallschaden wurde deaktiviert!");
        info("<yellow>Die Schutzzeit hat begonnen!");
        info("Szenario: " + (scenario == Scenario.NONE ? "<red>" : "<yellow><hover:show_text:'" + scenario.text + "'>") + scenario.title);
    }

    private void fight() {
        pvp = true; fallDamage = true;
        info("<yellow>Die Schutzzeit ist vorbei! Lasst die Kämpfe beginnen!");
        info("<red>Fallschaden ist nun aktiviert!");
        info("<yellow>Der Kampf beginnt!");
        for (Player p : players) U.sound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
        // GommeHD said that border and time follow the number of players, but every recording since the end of August 2023 shows 225 blocks and 15 minutes, with 3 to 11 players.
        enter(Phase.FIGHT, Math.max(1, type.opt("fightMinutes")) * 60);
        shrink(FIGHT_BORDER, 10_000);
        rate = (FIGHT_BORDER - LAST_BORDER) / (length * .8); // evenly, from one minute after the start to two minutes before the end of the 15
        arenaSlot = Main.get().games.claimSlot(this);
        Build b = new Build();
        arena(b);
        World aw = Main.get().arenaWorld;
        b.run(aw, arenaSlot * 1024, arenaRadius + Scene.REACH, () -> { if (closed) Build.release(aw, arenaSlot * 1024, arenaRadius + Scene.REACH); else arenaReady = true; });
    }
    /** Once a death leaves two teams, the deathmatch starts within a minute. Seen since October 2023; 0 turns it off. */
    private void soon() {
        int s = type.opt("duelSeconds");
        if (phase == Phase.FIGHT && s > 0 && livingTeams() == 2 && left > s) { left = s; info(phase.chat + " <yellow>" + s + "</yellow> Sekunden"); }
    }

    private void deathmatch() {
        for (Grave g : List.copyOf(graves.values())) remove(g);
        enter(Phase.DEATHMATCH, Math.max(1, type.opt("deathmatchMinutes")) * 60);
        w = Main.get().arenaWorld;
        slot = arenaSlot;
        ox = slot * 1024;
        border = arenaRadius;
        killY = FLOOR - 25; maxY = FLOOR + 40;
        placed.clear();
        List<Integer> ids = new ArrayList<>(alive.stream().map(team::get).distinct().toList());
        Collections.shuffle(ids);
        for (Player p : alive) {
            p.closeInventory();
            p.leaveVehicle();
            p.eject();
            p.teleport(ring(ids.indexOf(team.get(p)), ids.size(), arenaRadius * .65, FLOOR + 1));
            p.setFallDistance(0);
        }
        for (Player p : players) { if (!alive.contains(p)) p.teleport(at(.5, FLOOR + 14, .5)); showBorder(p); }
        for (Player p : specs) { p.teleport(at(.5, FLOOR + 14, .5)); showBorder(p); }
    }

    /** Our own arena in the spirit of GommeHD's "China": timber houses, a big cherry tree and paths. */
    private void arena(Build b) {
        Scene s = new Scene(b);
        Scene.Theme t = Scene.Theme.CHERRY;
        int r = arenaRadius, y = FLOOR + 1;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            boolean path = Math.abs(x + s.noise(x, z, 6, 11) * 4 - 2) < 1.8 || Math.abs(z + s.noise(x, z, 6, 12) * 4 - 2) < 1.8;
            for (int d = 1; d <= 4; d++) s.set(x, FLOOR - d, z, d < 3 ? DIRT : STONE);
            s.set(x, FLOOR, z, path ? Scene.any(DIRT_PATH, DIRT_PATH, COARSE_DIRT, GRAVEL) : GRASS_BLOCK);
        }
        s.disc(0, FLOOR, 0, 4.4, STONE_BRICKS, MOSSY_STONE_BRICKS, POLISHED_ANDESITE);
        s.disc(0, y, 0, 2.3, GRASS_BLOCK);
        s.ring(0, y, 0, 2.3, 3.2, STONE_BRICK_SLAB);
        s.box(0, y + 1, 0, 0, y + 7, 0, CHERRY_LOG);
        s.box(1, y + 1, 0, 1, y + 3, 0, CHERRY_WOOD); s.box(0, y + 1, 1, 0, y + 2, 1, CHERRY_WOOD);
        for (int[] o : new int[][]{{0, 8, 0, 4}, {3, 7, 1, 3}, {-3, 7, -2, 3}, {1, 7, -3, 3}, {-2, 6, 3, 3}}) s.ball(o[0], y + o[1], o[2], o[3], 1.8, CHERRY_LEAVES);
        int c = r - 9;
        s.hut(-c - 6, y, -c - 5, t); s.hut(c - 1, y, -c - 5, t); s.hut(-c - 6, y, c, t); s.hut(c - 1, y, c, t);
        for (int e : new int[]{-1, 1}) {
            s.rock(e * (r - 4), y, e * -4, 1.6, STONE, ANDESITE, MOSSY_COBBLESTONE);
            s.rock(e * 7, y, e * 8, 1.3, STONE, ANDESITE);
            s.lamp(e * 6, y, e * -6, t); s.lamp(e * -6, y, e * -6, t);
            s.torii(0, y, e * (r - 2));
        }
        for (int x = -r + 1; x < r; x++) for (int z = -r + 1; z < r; z++) if (!s.has(x, y, z) && s.has(x, FLOOR, z) && Scene.chance(.06)) {
            if (s.noise(x, z, 6, 11) > .1 && Math.abs(x) > 4 && Math.abs(z) > 4) s.set(x, y, z, Scene.any(SHORT_GRASS, SHORT_GRASS, PINK_PETALS, ALLIUM));
        }
        s.surround(t, r, FLOOR, false);
        s.done();
    }

    // ---- fighting and dying ----
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (caged()) return false;
        if (a != null && a != v && !pvp) return false;
        if (scenario == Scenario.FIRELESS) switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> { v.setFireTicks(0); return false; } default -> {} }
        if (scenario == Scenario.BOWLESS && e instanceof EntityDamageByEntityEvent d && d.getDamager() instanceof AbstractArrow && a != null) return false;
        if (phase == Phase.DEATHMATCH && a != null && a != v) damage.merge(team.get(a), Math.min(v.getHealth(), e.getFinalDamage()), Double::sum);
        return true;
    }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        deathFeats(p, killer == p ? null : killer);
        info(killer == null || killer == p ? name(p) + " ist gestorben" : name(p) + " wurde von " + name(killer) + " getötet");
        info("<yellow>" + (alive.size() - 1) + "</yellow> verbleibende Spieler");
        bury(p);
        eliminate(p);
        soon();
    }
    /** Logging out does not save the loot. */
    @Override void quitAlive(Player p) { bury(p); info("<yellow>" + alive.size() + "</yellow> verbleibende Spieler"); soon(); }

    /** Leaves an indestructible ender chest with everything the player had, and a golden head next to it. */
    private void bury(Player p) {
        Location l = p.getLocation();
        if (l.getY() <= killY || caged()) return;
        ItemStack[] had = Arrays.stream(p.getInventory().getContents()).filter(i -> i != null && !i.isEmpty()).map(ItemStack::clone).toArray(ItemStack[]::new);
        p.getInventory().clear(); // before anything else can drop or keep it
        int xp = Math.min(100, p.getLevel() * 7);
        if (xp > 0) w.spawn(l, ExperienceOrb.class, o -> o.setExperience(xp));
        Inventory inv = Bukkit.createInventory(null, 45, U.t("Kiste von " + p.getName()));
        inv.addItem(had);
        w.dropItem(bury(p, inv).getLocation().add(.5, 1.2, .5), head());
        buryPack(p);
    }
    private Block bury(Player p, Inventory inv) {
        Block b = p.getLocation().getBlock();
        while (b.getY() > w.getMinHeight() + 1 && b.getRelative(0, -1, 0).isPassable() && !b.getRelative(0, -1, 0).isLiquid()) b = b.getRelative(0, -1, 0);
        for (int i = 0; i < 6 && (graves.containsKey(b) || !b.isPassable()); i++) b = b.getRelative(0, 1, 0);
        Grave g = new Grave(b, b.getBlockData(), inv, time + GRAVE_SECONDS);
        b.setType(ENDER_CHEST, false);
        graves.put(b, g);
        return b;
    }
    /** The last one of a team also leaves the team inventory, if there is something in it. */
    private void buryPack(Player p) {
        if (alive.stream().anyMatch(o -> o != p && sameTeam(o, p))) return;
        Inventory pack = packs.remove(team.get(p));
        if (pack == null) return;
        for (HumanEntity h : List.copyOf(pack.getViewers())) h.closeInventory();
        if (!pack.isEmpty()) bury(p, pack);
    }
    /** /bp: 27 slots that a team shares. */
    void backpack(Player p) {
        if (!hasTeams()) { tell(p, "<red>Das Teaminventar gibt es nur in Teamrunden"); return; }
        if (state == State.RUNNING && alive.contains(p)) p.openInventory(packs.computeIfAbsent(team.get(p), t -> Bukkit.createInventory(null, 27, U.t("Teaminventar"))));
    }
    private void remove(Grave g) {
        graves.remove(g.block);
        for (HumanEntity h : List.copyOf(g.inv.getViewers())) h.closeInventory();
        g.block.setBlockData(g.before, false);
        g.block.getWorld().spawnParticle(Particle.POOF, g.block.getLocation().add(.5, .5, .5), 12, .3, .3, .3, 0);
    }

    static ItemStack head() {
        ItemStack i = U.item(GOLDEN_APPLE, 1, "<gold>Golden Head");
        i.editMeta(m -> m.getPersistentDataContainer().set(HEAD, PersistentDataType.BYTE, (byte) 1));
        return i;
    }
    /** Nine seconds of Regeneration II and two absorption hearts; the hearts are those of the apple it is made of. */
    @Override void consume(PlayerItemConsumeEvent e) {
        if (!e.getItem().getPersistentDataContainer().has(HEAD)) return;
        Player p = e.getPlayer();
        U.later(1, () -> { if (alive.contains(p)) p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 180, 1)); });
    }

    // ---- achievements, levels and points ----
    private void feats(Player p) {
        int armor = 0, magic = 0;
        for (ItemStack i : p.getInventory().getArmorContents()) if (i != null) { if (i.getType().name().startsWith("DIAMOND_")) armor++; if (!i.getEnchantments().isEmpty()) magic++; }
        if (armor == 4) Feats.U_DIAMOND.reach(p);
        if (magic == 4) Feats.U_ENCHANTER.reach(p);
        for (ItemStack i : p.getInventory().getContents()) if (i != null && Tag.ITEMS_SWORDS.isTagged(i.getType()) && i.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.SHARPNESS) >= 5) Feats.U_SHARP.reach(p);
        Location l = p.getLocation(), from = walkedFrom.put(p, l);
        if (from != null && from.getWorld() == l.getWorld()) { int d = (int) Math.round(Math.hypot(l.getX() - from.getX(), l.getZ() - from.getZ())); if (d < 40) Feats.U_WALK.add(p, d); } // further is a teleport
        Set<String> seen = biomes.computeIfAbsent(p, k -> new HashSet<>());
        if (w == home && seen.add(l.getBlock().getBiome().getKey().getKey()) && seen.size() == 7) Feats.U_BIOMES.reach(p);
    }
    private void deathFeats(Player p, Player killer) {
        if (!died) { died = true; Feats.U_FIRST_DEATH.reach(p); }
        EntityDamageEvent last = fatal;
        if (last != null && last.getCause() == EntityDamageEvent.DamageCause.FALL) { Feats.U_CREATIVE.reach(p); Feats.U_FALL.reach(p); }
        if (killer == null) {
            Entity by = last == null ? null : last.getDamageSource().getCausingEntity();
            if (by == null || by == p) Feats.U_SUICIDE.reach(p); // assumed: any death that no opponent and no mob is to blame for
            return;
        }
        if (!blood) { blood = true; Feats.U_FIRST_BLOOD.reach(killer); }
        if (kills.getOrDefault(killer, 0) == 5) Feats.U_FIVE.reach(killer);
        Feats.U_KILLS.add(killer, 1);
        if (hasTeams()) for (Player o : players) if (sameTeam(o, killer)) Feats.U_TEAM.add(o, 1);
        Entity with = last == null ? null : last.getDamageSource().getDirectEntity();
        if (with instanceof TNTPrimed) Feats.U_BOOM.reach(killer);
        if (with instanceof AbstractArrow a) {
            if (killer.getWorld() == p.getWorld() && killer.getLocation().distance(p.getLocation()) >= 30) Feats.U_SNIPER.add(killer, 1);
            if (a.getWeapon() != null && a.getWeapon().getType() == CROSSBOW) Feats.U_CROSSBOW.add(killer, 1);
        }
        won.merge(killer, Feats.steal(killer, p), Integer::sum);
        Feats.xp(killer, Feats.Mode.SPEEDUHC, Feats.KILL_XP);
    }
    /** A win pays the points of the round once more, says GommeHD's own guide of 2017. */
    @Override void win(Collection<Player> winners) {
        boolean over = state == State.ENDING;
        super.win(winners);
        if (over) return;
        for (Player p : players) Feats.xp(p, Feats.Mode.SPEEDUHC, Feats.ROUND_XP);
        for (Player p : List.copyOf(winners)) {
            Feats.xp(p, Feats.Mode.SPEEDUHC, Feats.WIN_XP);
            int n = won.getOrDefault(p, 0);
            if (n > 0) { Feats.setPoints(p, Feats.points(p.getUniqueId()) + n); tell(p, "<green>+" + n + " Punkte für den Sieg"); }
            Feats.U_WINS.add(p, 1); Feats.U_WINS2.add(p, 1);
            if (time <= 20 * 60) Feats.U_FAST.reach(p);
        }
    }
    @Override void chat(Player p, String text) { if (state == State.ENDING && text.strip().equalsIgnoreCase("gg")) Feats.U_GG.reach(p); }
    @Override void projectileHit(Player p, ProjectileHitEvent e) { if (e.getEntity() instanceof EnderPearl) Feats.U_PEARL.reach(p); }
    @Override void clickInventory(Player p, InventoryInteractEvent e, Set<Integer> slots) {
        if (!(e.getView() instanceof org.bukkit.inventory.view.AnvilView v) || !(e instanceof InventoryClickEvent) || !slots.contains(2)) return;
        AnvilInventory a = v.getTopInventory();
        if (a.getItem(1) != null && a.getItem(2) != null && !a.getItem(2).isEmpty() && p.getLevel() >= v.getRepairCost()) Feats.U_SMITH.reach(p);
    }
    /** Items whose recipe came with Minecraft 1.20. */
    private static boolean of120(Material m) {
        String n = m.name();
        return n.contains("BAMBOO_") && !n.contains("SHOOT") || n.startsWith("CHERRY_") || n.endsWith("_HANGING_SIGN") || n.endsWith("_SMITHING_TEMPLATE") || m == CHISELED_BOOKSHELF || m == DECORATED_POT || m == BRUSH || m == CALIBRATED_SCULK_SENSOR;
    }

    // ---- blocks ----
    @Override boolean breakOk(Player p, Block b) { return !caged() && !graves.containsKey(b) && (phase != Phase.DEATHMATCH || placed.contains(b)); }
    @Override boolean placeOk(Player p, Block b) { return !caged() && !graves.containsKey(b); }
    @Override void placedBlock(Player p, Block b) {
        if (built.merge(p, 1, Integer::sum) == 200) Feats.U_BUILDER.reach(p);
        if (b.getType() != TNT) { placed.add(b); return; }
        b.setType(AIR); // TNT is lit as soon as it is placed
        w.spawn(b.getLocation().add(.5, 0, .5), TNTPrimed.class, t -> t.setSource(p));
    }
    /** Whole veins break at once until PvP is on; smelted and doubled drops stay for the whole match. */
    @Override void brokeBlock(Player p, Block b, BlockBreak e) {
        if (!mined) { mined = true; Feats.U_BLOCK.reach(p); }
        if (!placed.remove(b) && UhcDrops.broke(p, b, !pvp, o -> !placed.contains(o) && !outside(o.getLocation().add(.5, 0, .5), 0))) e.noDrops();
    }
    @Override void explode(List<Block> blocks) {
        blocks.removeIf(b -> caged() || graves.containsKey(b) || outside(b.getLocation().add(.5, 0, .5), 0) || phase == Phase.DEATHMATCH && !placed.contains(b));
        blocks.removeIf(b -> {
            List<ItemStack> l = placed.contains(b) ? null : UhcDrops.of(b.getType());
            if (l == null) return false;
            b.setType(AIR);
            for (ItemStack i : l) w.dropItemNaturally(b.getLocation(), i);
            return true;
        });
        blocks.forEach(placed::remove);
    }

    // ---- items ----
    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (state.ordinal() < State.RUNNING.ordinal()) { if (e.getAction().isRightClick() && e.getMaterial() == PAPER) { e.setCancelled(true); voteMenu(p); } return; }
        if (state != State.RUNNING || !alive.contains(p) || !e.getAction().isRightClick()) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType() == ENDER_CHEST) {
            e.setCancelled(true);
            Grave g = graves.get(e.getClickedBlock());
            if (g != null && !outside(g.block.getLocation().add(.5, 0, .5), 0)) { p.openInventory(g.inv); p.playSound(p.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 1f, 1f); }
            return;
        }
        Material m = e.getMaterial();
        if (m == ENDER_PEARL && caged() || banned(m)) { e.setCancelled(true); return; }
        if (m == COMPASS && pvp) track(p);
    }
    private boolean banned(Material m) { return scenario == Scenario.SHIELDLESS && m == SHIELD || scenario == Scenario.BOWLESS && (m == BOW || m == CROSSBOW); }
    private void track(Player p) {
        Player best = alive.stream().filter(o -> o != p && !sameTeam(o, p)).min(java.util.Comparator.comparingDouble(o -> o.getLocation().distanceSquared(p.getLocation()))).orElse(null);
        if (best == null) return;
        p.setCompassTarget(best.getLocation());
        tell(p, name(best) + " ist <yellow>" + (int) best.getLocation().distance(p.getLocation()) + "</yellow> Blöcke von dir entfernt");
    }
    @Override void prepareCraft(Player p, PrepareItemCraftEvent e) {
        ItemStack r = e.getInventory().getResult();
        if (r == null) return;
        if (banned(r.getType()) || scenario == Scenario.ENCHANTLESS && UhcDrops.isSharpening(e.getRecipe())) e.getInventory().setResult(null);
        else if (UhcDrops.isSharpening(e.getRecipe())) e.getInventory().setResult(p.getLevel() < 1 ? null : UhcDrops.sharpened(e.getInventory().getMatrix()));
        else e.getInventory().setResult(UhcDrops.tool(r));
    }
    @Override void crafted(Player p, CraftItemEvent e) {
        if (of120(e.getRecipe().getResult().getType())) Feats.U_FUTURE.addNew(p, e.getRecipe().getResult().getType().name());
        if (!UhcDrops.isSharpening(e.getRecipe())) return;
        if (p.getLevel() < 1) e.setCancelled(true); else p.setLevel(p.getLevel() - 1);
    }
    /** Whether items may be enchanted at a table, or in an anvil (which is assumed). */
    boolean enchantOk() { return scenario != Scenario.ENCHANTLESS; }
    static void noEnchanting(Player p) { tell(p, "<red>Du kannst während diesem Szenario keine Items verzaubern!"); }
    /** No level II potions and no strength. */
    @Override boolean brewOk(BrewEvent e) {
        return e.getResults().stream().noneMatch(i -> i != null && i.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta m && m.getBasePotionType() != null
                && (m.getBasePotionType().name().startsWith("STRONG_") || m.getBasePotionType().name().contains("STRENGTH")));
    }
    @Override void mobDeath(EntityDeathEvent e) { UhcDrops.mob(e); }

    // ---- display ----
    @Override List<String> waitingBoard(Player p) {
        List<String> l = new ArrayList<>(List.of("<white>Szenario", colored(count()), "", "<white>Spieler", "<yellow>" + players.size() + "/" + max));
        if (state == State.STARTING) l.addAll(List.of("", "<white>Startet in", "<aqua>%02d:%02d".formatted(countdown / 60, countdown % 60)));
        return l;
    }
    @Override void onTick() {
        if (Bukkit.getCurrentTick() % 10 != 0) return;
        for (Player v : players) Board.fighters(v, alive, p -> hasTeams() ? color(team.get(p)) : NamedTextColor.GREEN, p -> kills.getOrDefault(p, 0));
        for (Player v : specs) Board.fighters(v, alive, p -> hasTeams() ? color(team.get(p)) : NamedTextColor.GREEN, p -> kills.getOrDefault(p, 0));
    }
    @Override List<String> board(Player p) {
        if (state != State.RUNNING) return null;
        List<String> l = new ArrayList<>();
        l.add("<white>Spieler"); l.add("<green>" + alive.size()); l.add("");
        l.add("<white>" + phase.board); l.add("<aqua>%02d:%02d".formatted(left / 60, left % 60)); l.add("");
        if (phase == Phase.FARM || phase == Phase.FIGHT) { int b = (int) Math.ceil(border); l.add("<white>Border"); l.add("<yellow>+" + b + " -" + b); l.add(""); }
        int own = kills.getOrDefault(p, 0);
        if (hasTeams()) { l.add("<white>Kills / Teamkills"); l.add("<green>" + own + " <gray>(" + players.stream().filter(o -> team.containsKey(p) && sameTeam(p, o)).mapToInt(o -> kills.getOrDefault(o, 0)).sum() + ")"); }
        else { l.add("<white>Kills"); l.add("<green>" + own); }
        l.add("");
        l.add("<white>Szenario"); l.add(colored(scenario));
        return l;
    }
    private static String colored(Scenario s) { return (s == Scenario.NONE ? "<red>" : "<yellow>") + s.title; }

    @Override void spectate(Player p) {
        super.spectate(p);
        if (state == State.RUNNING) alive.stream().findFirst().ifPresent(a -> p.teleport(a.getLocation()));
    }
    /** The middle of the map is empty sky, so the dead stay where they fell. */
    @Override void toSpectator(Player p) {
        if (state != State.RUNNING || p.getLocation().getY() >= killY + 5) { Location l = p.getLocation(); U.reset(p, GameMode.SPECTATOR); p.teleport(l); return; }
        U.reset(p, GameMode.SPECTATOR);
        p.teleport(alive.stream().filter(a -> a != p).findFirst().map(Player::getLocation).orElse(at(.5, spawn(0).getY() + 12, .5)));
    }
    @Override void leave(Player p) { Board.noFighters(p); super.leave(p); }
    @Override void close() {
        players.forEach(Board::noFighters);
        specs.forEach(Board::noFighters);
        super.close();
    }
    @Override void freeSlot(int s) {
        closed = true;
        loaded.forEach(c -> c.removePluginChunkTicket(Main.get()));
        loaded.clear();
        graves.clear();
        if (arenaSlot >= 0) { w = Main.get().arenaWorld; radius = arenaRadius; super.freeSlot(arenaSlot); }
        w = home;
        radius = ROOM;
        super.freeSlot(homeSlot > 0 ? homeSlot : s);
    }
}
