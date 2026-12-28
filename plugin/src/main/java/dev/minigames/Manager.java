package dev.minigames;

import org.bukkit.*;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.*;

/** Knows every game type, running match and duel queue. */
final class Manager {
    final Map<String, GameType> types = new LinkedHashMap<>();
    final List<Game> games = new ArrayList<>();
    private final Map<Integer, Game> slots = new HashMap<>();
    // Never reused while running, so no arena has to be cleaned up. The random start gives Death Swap new terrain after a restart.
    private int nextSlot = 1 + U.RND.nextInt(2000);
    record Queue(String kit, int size) {}
    /** Each entry is a party (or single player) waiting to be matched. */
    final Map<Queue, List<List<Player>>> queues = new LinkedHashMap<>();
    private final Main main;

    Manager(Main m) {
        main = m;
        reg(new GameType("bedwars", "BedWars", Material.RED_BED, "Protect your bed, destroy theirs", 2, 8, BedWars::new,
                "teams", 8, "teamSize", 1, "respawnSeconds", 5, "ironTicks", 20, "goldTicks", 120, "diamondSeconds", 30, "emeraldSeconds", 60));
        reg(new GameType("cookies_solo", "Cookies Solo", Material.COOKIE, "Everyone for themselves: collect cookies until Olli has filled your tower", 2, 8, Cookies::new,
                "teams", 8, "teamSize", 1, "towerCookies", 750, "maxMinutes", 45, "oldCombat", 0));
        // More than two players, so that a party of two is not alone in the match
        reg(new GameType("cookies_duo", "Cookies Duo", Material.COOKIE, "Teams of two: collect cookies until Olli has filled your tower", 4, 16, Cookies::new,
                "teams", 8, "teamSize", 2, "towerCookies", 750, "maxMinutes", 45, "oldCombat", 0));
        reg(new GameType("skywars", "SkyWars", Material.GRASS_BLOCK, "Loot islands, last one standing wins", 2, 10, SkyWars::new,
                "graceSeconds", 40, "refillSeconds", 180, "lootdropSeconds", 240, "shrinkSeconds", 420));
        reg(new GameType("pillars", "Pillars of Fortune", Material.BEDROCK, "A random item every few seconds", 2, 10, Pillars::new,
                "itemSeconds", 5, "shrinkSeconds", 240));
        reg(new GameType("bridge", "The Bridge", Material.BLUE_TERRACOTTA, "Jump into the enemy goal", 2, 2, Bridge::new, "goals", 5));
        reg(new GameType("spleef", "Spleef", Material.DIAMOND_SHOVEL, "Dig the floor from under them", 2, 12, Spleef::new, "layers", 3));
        reg(new GameType("tntrun", "TNT Run", Material.TNT, "The floor falls behind you", 2, 12, TntRun::new, "layers", 3));
        reg(new GameType("tnttag", "TNT Tag", Material.TNT_MINECART, "Pass the TNT before it blows", 2, 16, TntTag::new, "fuseSeconds", 30));
        reg(new GameType("blockparty", "Block Party", Material.PINK_WOOL, "Find the colour in time", 2, 16, BlockParty::new));
        reg(new GameType("deathswap", "Death Swap", Material.ENDER_PEARL, "Trade places, leave a trap behind", 2, 10, DeathSwap::new,
                "swapSeconds", 300, "maxMinutes", 60));
        reg(new GameType("speeduhc_solo", "SpeedUHC Solo", Material.GOLDEN_APPLE, "Farm for 14 minutes, then fight inside a closing border", 2, 16, SpeedUhc::new,
                "farmMinutes", 14, "fightMinutes", 15, "deathmatchMinutes", 11, "duelSeconds", 60, "netherStructures", 24));
        reg(new GameType("speeduhc_duo", "SpeedUHC Duo", Material.GOLDEN_APPLE, "Teams of two: farm for 14 minutes, then fight inside a closing border", 4, 16, SpeedUhc::new,
                "teams", 8, "teamSize", 2, "farmMinutes", 14, "fightMinutes", 15, "deathmatchMinutes", 11, "duelSeconds", 60, "netherStructures", 24));
        reg(new GameType("manhunt", "Manhunt", Material.COMPASS, "Beat the dragon while hunters chase you", 2, 10, Manhunt::new,
                "runners", 1, "headStartSeconds", 30));
        reg(new GameType("oitc", "One in the Chamber", Material.ARROW, "One arrow, one kill", 2, 12, t -> new ArenaFfa(t, false), "killsToWin", 15));
        reg(new GameType("gungame", "Gun Game", Material.GOLDEN_SWORD, "30 kills: lose your weapons, then your armor", 2, 12, t -> new ArenaFfa(t, true)));
        reg(new GameType("survivalgames", "Survival Games", Material.CHEST, "1.8 combat: search chests, last one standing wins", 2, 16, SurvivalGames::new,
                "graceSeconds", 20, "refillSeconds", 240, "shrinkSeconds", 480));
        reg(new GameType("soup", "Soup PvP", Material.MUSHROOM_STEW, "1.8 combat: five kits, soup heals at once", 2, 12, SoupFfa::new, "killsToWin", 20, "maxMinutes", 15));
        reg(new GameType("knockffa", "Knock FFA", Material.FISHING_ROD, "1.8 combat: no damage, knock everyone off", 2, 12, KnockFfa::new, "killsToWin", 20, "maxMinutes", 10));
        reg(new GameType("duels", "Duels", Material.DIAMOND_SWORD, "1v1 and 2v2 in every kit", 2, 2, t -> { throw new IllegalStateException("duels start from the queue"); },
                "firstTo", 1, "maxMinutes", 15));
        // Two player games
        reg(new GameType("connect4", "Connect Four", Material.YELLOW_CONCRETE, "2 players: four in a row", 2, 2, t -> new LineBoard(t, 7, 6, 2, 4, true, Material.BLUE_CONCRETE), "goal", 2, "turnSeconds", 30).pair());
        reg(new GameType("tictactoe", "Tic Tac Toe", Material.OAK_SIGN, "2 players: three in a row", 2, 2, t -> new LineBoard(t, 3, 3, 3, 3, false, Material.OAK_PLANKS), "goal", 3, "turnSeconds", 15, "maxMinutes", 10).pair());
        reg(new GameType("gomoku", "Gomoku", Material.RED_CONCRETE, "2 players: five in a row on a big board", 2, 2, t -> new LineBoard(t, 13, 13, 1, 5, false, Material.BIRCH_PLANKS), "goal", 1, "turnSeconds", 40).pair());
        reg(new GameType("reversi", "Reversi", Material.BLACK_CONCRETE, "2 players: trap discs to flip them", 2, 2, Reversi::new, "turnSeconds", 40).pair());
        reg(new GameType("memory", "Memory", Material.BOOKSHELF, "2 players: find the most pairs", 2, 2, Memory::new, "turnSeconds", 20).pair());
        reg(new GameType("quickhit", "Quick Hit", Material.LIME_CONCRETE, "2 players: click green first, never red", 2, 2, QuickHit::new, "goal", 15, "maxMinutes", 5).pair());
        reg(new GameType("quake", "Quake", Material.IRON_HOE, "2 players: one shot railguns", 2, 2, t -> new Brawl(t, Brawl.Mode.QUAKE), "goal", 15, "maxMinutes", 10).pair());
        reg(new GameType("snowfight", "Snowball Fight", Material.SNOWBALL, "2 players: every hit is a point", 2, 2, t -> new Brawl(t, Brawl.Mode.SNOWBALL), "goal", 20, "maxMinutes", 5).pair());
        reg(new GameType("knockout", "Knockout", Material.STICK, "2 players: knock them off the platform", 2, 2, t -> new Brawl(t, Brawl.Mode.KNOCKOUT), "goal", 5, "maxMinutes", 10).pair());
        reg(new GameType("hill", "King of the Hill", Material.GOLD_BLOCK, "2 players: hold the middle alone", 2, 2, t -> new Brawl(t, Brawl.Mode.HILL), "goal", 60, "maxMinutes", 10).pair());
        reg(new GameType("paint", "Paint Floor", Material.BLUE_CONCRETE, "2 players: paint the most floor", 2, 2, PaintFloor::new, "seconds", 90).pair());
        reg(new GameType("parkour", "Parkour Race", Material.RABBIT_FOOT, "2 players: same course, first to finish", 2, 2, ParkourRace::new, "maxMinutes", 10).pair());
        reg(new GameType("minerace", "Mine Race", Material.DIAMOND_PICKAXE, "2 players: dig to the emerald first", 2, 2, MineRace::new, "depth", 60, "maxMinutes", 10).pair());
        reg(new GameType("targets", "Target Shoot", Material.TARGET, "2 players: hit the targets first", 2, 2, TargetShoot::new, "goal", 15, "maxMinutes", 5).pair());
        reg(new GameType("mlgrush", "MLG Rush", Material.SANDSTONE, "2 players, 1.8 combat: bridge over and break the bed", 2, 2, t -> new BedDuel(t, BedDuel.Mode.MLG), "goal", 5, "maxMinutes", 10).pair());
        reg(new GameType("bedfight", "Bed Fight", Material.WHITE_BED, "2 players, 1.8 combat: break the bed, then the last kill scores", 2, 2, t -> new BedDuel(t, BedDuel.Mode.BEDFIGHT), "goal", 3, "maxMinutes", 15).pair());
        reg(new GameType("fireball", "Fireball Fight", Material.FIRE_CHARGE, "2 players, 1.8 combat: Bed Fight with fireballs and TNT", 2, 2, t -> new BedDuel(t, BedDuel.Mode.FIREBALL), "goal", 3, "maxMinutes", 15).pair());
        FileConfiguration c = main.getConfig();
        for (GameType t : types.values()) {
            t.enabled = c.getBoolean("games." + t.id + ".enabled", true);
            t.opts.replaceAll((k, v) -> c.getInt("games." + t.id + "." + k, v));
        }
        Bukkit.getScheduler().runTaskTimer(m, () -> List.copyOf(games).forEach(Game::tick), 1, 1);
        Bukkit.getScheduler().runTaskTimer(m, () -> {
            List.copyOf(games).forEach(Game::second);
            for (Player p : Bukkit.getOnlinePlayers()) if (of(p) == null) main.lobby.board(p);
        }, 20, 20);
    }

    private void reg(GameType t) { types.put(t.id, t); }

    void saveSettings() {
        for (GameType t : types.values()) {
            main.getConfig().set("games." + t.id + ".enabled", t.enabled);
            t.opts.forEach((k, v) -> main.getConfig().set("games." + t.id + "." + k, v));
        }
        main.saveConfig();
    }

    int claimSlot(Game g) { slots.put(nextSlot, g); return nextSlot++; }
    void releaseSlot(int s) { slots.remove(s); }
    Game at(Location l) {
        for (Game g : games) if (g.owns(l.getWorld())) return g;
        Game g = slots.get(Math.floorDiv(l.getBlockX() + 512, 1024));
        return g != null && g.w == l.getWorld() ? g : null;
    }
    /** The match a player takes part in or watches. */
    Game of(Player p) {
        for (Game g : games) if (g.players.contains(p) || g.specs.contains(p)) return g;
        return null;
    }
    void remove(Game g) { games.remove(g); }
    Game byId(int id) { return games.stream().filter(g -> g.id == id).findFirst().orElse(null); }

    void play(Player p, String id) {
        GameType t = types.get(id);
        if (t == null) { U.msg(p, "<red>Unknown game."); return; }
        if (t.id.equals("duels")) { main.lobby.duelMenu(p); return; }
        if (!t.enabled) { U.msg(p, "<red>" + t.name + " is turned off right now."); return; }
        List<Player> group = group(p);
        if (group == null) return;
        if (group.size() > t.max()) { U.msg(p, "<red>Your party is too big for " + t.name + "."); return; }
        group.forEach(this::detach);
        Game g = games.stream().filter(x -> x.type == t && x.open() && x.players.size() + group.size() <= x.max).findFirst().orElse(null);
        if (g == null) {
            g = t.factory.apply(t);
            int room = g.max;
            if (group.size() > room) { // the chosen map has fewer places than the game's limit
                group.forEach(m -> { main.lobby.send(m); U.msg(m, "<red>Your party is too big for this map, it has room for " + room + "."); });
                return;
            }
            games.add(g);
            g.create();
        }
        for (Player m : group) g.join(m);
    }

    /** Party members to move together, or null if the player may not decide. */
    private List<Player> group(Player p) {
        if (!main.parties.leads(p)) { U.msg(p, "<red>Only your party leader can pick a game. <gray>(/party leave)"); return null; }
        return List.copyOf(main.parties.of(p));
    }

    void queue(Player p, String kit, int size) {
        if (!types.get("duels").enabled) { U.msg(p, "<red>Duels are turned off right now."); return; }
        List<Player> group = group(p);
        if (group == null) return;
        if (group.size() > size) { U.msg(p, "<red>Your party is too big for " + size + "v" + size + "."); return; }
        group.forEach(this::detach);
        group.forEach(m -> { if (m.getWorld() != main.lobbyWorld) main.lobby.send(m); });
        Queue q = new Queue(kit, size);
        List<List<Player>> l = queues.computeIfAbsent(q, k -> new ArrayList<>());
        l.add(group);
        group.forEach(m -> {
            U.msg(m, "<green>Queued for <white>" + main.kits.get(kit).name() + " " + size + "v" + size + "</white>. <click:run_command:/leave><red>[cancel]</click>");
            main.lobby.items(m);
        });
        match(q, l);
    }

    private void match(Queue q, List<List<Player>> l) {
        List<List<Player>> a = fill(l, q.size, List.of());
        List<List<Player>> b = a == null ? null : fill(l, q.size, a);
        if (b == null) return;
        l.removeAll(a);
        l.removeAll(b);
        duel(q.kit, a.stream().flatMap(List::stream).toList(), b.stream().flatMap(List::stream).toList());
    }
    /** Greedily picks waiting groups that add up to exactly one team. */
    private List<List<Player>> fill(List<List<Player>> l, int size, List<List<Player>> not) {
        List<List<Player>> out = new ArrayList<>();
        int n = 0;
        for (List<Player> g : l) if (!not.contains(g) && n + g.size() <= size) { out.add(g); n += g.size(); }
        return n == size ? out : null;
    }

    void duel(String kit, List<Player> a, List<Player> b) {
        a.forEach(this::detach);
        b.forEach(this::detach);
        Duel d = new Duel(types.get("duels"), main.kits.get(kit), a, b);
        games.add(d);
        d.create();
    }

    boolean queued(Player p) { return queues.values().stream().anyMatch(l -> l.stream().anyMatch(g -> g.contains(p))); }

    /** Leaves any game, queue or kit editor. */
    void detach(Player p) {
        main.lobby.editing.remove(p);
        for (List<List<Player>> l : queues.values()) l.removeIf(g -> {
            if (!g.contains(p)) return false;
            for (Player o : g) if (o != p) U.msg(o, "<red>" + p.getName() + " cancelled the queue.");
            return true;
        });
        Game g = of(p);
        if (g != null) g.leave(p);
    }

    void toLobby(Player p) { detach(p); main.lobby.send(p); }

    void spectate(Player p, Game g) { detach(p); g.spectate(p); }

    void closeAll() { List.copyOf(games).forEach(Game::close); }
}
