package dev.minigames;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** One running match. Subclasses describe the map and the rules; this class owns the lifecycle. */
abstract class Game {
    enum State { BUILDING, WAITING, STARTING, RUNNING, ENDING }
    private static int nextId = 1;

    final int id = nextId++;
    final GameType type;
    /** Player limit when the match was made; panel changes only affect new matches. */
    final int max;
    /** The main world of the match; Manhunt creates its own after construction. */
    World w;
    State state = State.BUILDING;
    /** Everyone taking part, including eliminated players who are still watching. */
    final List<Player> players = new ArrayList<>();
    final Set<Player> alive = new LinkedHashSet<>();
    final Set<Player> specs = new LinkedHashSet<>();
    final Map<Player, Integer> team = new HashMap<>(), kills = new HashMap<>(), seat = new HashMap<>();
    final Map<Player, Player> lastHit = new HashMap<>();
    final Map<Player, Long> lastHitAt = new HashMap<>();
    final Set<Block> placed = new HashSet<>();
    int slot, ox, countdown, time, radius = 60, killY = 40, maxY = 120;
    double border;
    private WorldBorder wb;
    private boolean solo;
    private int endIn;
    /** The hit that is killing a player, while {@link #death} runs; null for falling out of the map and /kill. */
    EntityDamageEvent fatal;

    // Rules, set by subclasses
    boolean frozenStart = false, dropsOnDeath = false, hunger = false, oldPvp = false, pvp = true, fallDamage = true, regen = true, itemDrops = true;
    /** Fishing rods, snowballs and eggs knock players back, as they did in 1.8. */
    boolean oldRods = false;

    Game(GameType t) { this(t, Main.get().arenaWorld); }
    Game(GameType t, World world) { this(t, world, t.max()); }
    Game(GameType t, World world, int max) { type = t; this.max = max; w = world; }

    abstract void build(Build b);
    abstract Location spawn(int seat);
    abstract void onStart();
    void onSecond() {}
    void onTick() {}
    void onWait(Player p) {}
    boolean breakOk(Player p, Block b) { return false; }
    boolean placeOk(Player p, Block b) { return false; }
    void placedBlock(Player p, Block b) {}
    void brokeBlock(Player p, Block b, BlockBreak e) {}
    interface BlockBreak { void noDrops(); }
    void interact(PlayerInteractEvent e) {}
    void interactEntity(PlayerInteractEntityEvent e) {}
    /** A player hits something that is not a player, invulnerable or not. */
    void attackEntity(Player p, Entity e) {}
    void openInventory(Player p, Inventory top) {}
    void closeInventory(Player p, Inventory top) {}
    /** A click or drag while a container is open; slots are raw slots. */
    void clickInventory(Player p, InventoryInteractEvent e, Set<Integer> slots) {}
    void move(Player p, PlayerMoveEvent e) {}
    void projectileHit(Player shooter, ProjectileHitEvent e) {}
    boolean damage(Player victim, Player attacker, EntityDamageEvent e) { return pvp || attacker == null; }
    void explode(List<Block> blocks) { blocks.clear(); }
    void quitAlive(Player p) {}
    /** Something other than a player died inside this match. */
    void mobDeath(EntityDeathEvent e) {}
    void prepareCraft(Player p, PrepareItemCraftEvent e) {}
    void crafted(Player p, CraftItemEvent e) {}
    void consume(PlayerItemConsumeEvent e) {}
    void chat(Player p, String text) {}
    boolean brewOk(BrewEvent e) { return true; }
    List<String> lines(Player p) { return List.of("<white>Alive: <green>" + alive.size(), "<white>Kills: <green>" + kills.getOrDefault(p, 0)); }
    /** The whole sidebar of a running match, or null for the usual clock followed by {@link #lines}. */
    List<String> board(Player p) { return null; }
    /** Like board, but before the match starts. */
    List<String> waitingBoard(Player p) { return null; }
    String label() { return type.name; }

    Location at(double x, double y, double z) { return new Location(w, ox + x, y, z); }
    /** A location that looks at the arena centre. */
    Location facing(double x, double y, double z) {
        Location l = at(x, y, z);
        l.setYaw((float) Math.toDegrees(Math.atan2(x, -z)));
        return l;
    }
    /** Seat position on a circle, centred on its block. */
    Location ring(int i, int n, double r, double y) {
        double a = 2 * Math.PI * i / n;
        return facing(Math.floor(r * Math.cos(a)) + .5, y, Math.floor(r * Math.sin(a)) + .5);
    }

    /** Whether the terrain around this x suits the game. Always true in the empty arena world. */
    boolean slotOk(int centreX) { return true; }

    /** Whether this match has the whole world to itself. */
    boolean owns(World world) { return false; }

    void create(Runnable built) {
        slot = Main.get().games.claimSlot(this);
        for (int i = 0; i < 60 && !slotOk(slot * 1024); i++) {
            Main.get().games.releaseSlot(slot);
            slot = Main.get().games.claimSlot(this);
        }
        ox = slot * 1024;
        Build b = new Build();
        build(b);
        if (border <= 0) border = radius;
        int s = slot;
        b.run(w, ox, radius + Scene.REACH, () -> {
            if (!Main.get().games.games.contains(this)) { Build.release(w, s * 1024, radius + Scene.REACH); return; } // closed while building
            built.run();
        });
    }
    void create() {
        create(() -> {
            if (state != State.BUILDING) return;
            state = State.WAITING;
            onBuilt();
            for (Player p : List.copyOf(players)) toWait(p);
        });
    }
    void onBuilt() {}

    boolean open() { return state.ordinal() < State.RUNNING.ordinal() && players.size() < max; }

    void join(Player p) {
        players.add(p);
        alive.add(p);
        int s = 0;
        while (seat.containsValue(s)) s++;
        seat.put(p, s);
        if (state == State.BUILDING) p.sendActionBar(U.t("<yellow>Preparing the map..."));
        else toWait(p);
        say("<gray>" + p.getName() + " joined <dark_gray>(" + players.size() + "/" + max + ")");
    }

    void toWait(Player p) {
        U.reset(p, GameMode.ADVENTURE);
        p.teleport(spawn(seat.get(p)));
        showBorder(p);
        p.getInventory().setItem(8, U.item(Material.RED_BED, 1, "<red>Leave"));
        onWait(p);
    }

    void showBorder(Player p) {
        if (wb == null) {
            wb = Bukkit.createWorldBorder();
            wb.setWarningDistance(3);
            wb.setDamageAmount(0);
        }
        wb.setCenter(ox + .5, .5);
        wb.setSize(border * 2 + 1);
        p.setWorldBorder(wb);
    }

    void spectate(Player p) {
        specs.add(p);
        toSpectator(p);
        p.teleport(at(.5, spawn(0).getY() + 12, .5));
        showBorder(p);
        U.msg(p, "<gray>Spectating " + label() + ". Use <white>/leave</white> to go back.");
    }

    void toSpectator(Player p) {
        Location l = p.getLocation();
        U.reset(p, GameMode.SPECTATOR);
        if (l.getY() < killY + 5) p.teleport(at(.5, spawn(0).getY() + 12, .5));
    }

    /** Removes the player from the match without sending them anywhere. */
    void leave(Player p) {
        specs.remove(p);
        if (!players.remove(p)) return;
        boolean wasAlive = alive.remove(p);
        if (state == State.RUNNING && wasAlive) {
            say("<gray>" + p.getName() + " left the game.");
            Main.get().stats.add(p, "losses", 1);
            quitAlive(p);
            checkEnd();
        } else if (state.ordinal() < State.RUNNING.ordinal()) say("<gray>" + p.getName() + " left <dark_gray>(" + players.size() + "/" + max + ")");
        seat.remove(p); // after quitAlive, which may still need it
        team.remove(p);
        if (players.isEmpty() && state != State.ENDING) close();
    }

    void start() {
        if (state == State.RUNNING || state == State.ENDING || state == State.BUILDING) return;
        state = State.RUNNING;
        time = 0;
        solo = players.size() == 1;
        for (Player p : players) {
            U.reset(p, GameMode.SURVIVAL);
            if (oldPvp) U.attr(p, Attribute.ATTACK_SPEED, 1024);
            U.title(p, "<green><bold>GO!", "", 700);
            U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
        }
        onStart();
        if (hasTeams()) refreshColors();
    }

    boolean hasTeams() { return false; }
    /** Puts everyone into one of n teams: parties stay together, everyone else fills the emptiest team. */
    int[] fillTeams(int n) { return fillTeams(n, max / n); }
    int[] fillTeams(int n, int size) {
        int[] count = new int[n];
        Set<Player> done = new HashSet<>();
        List<Player> order = new ArrayList<>(players);
        order.sort(Comparator.comparingInt(p -> -Main.get().parties.of(p).size())); // while there is still a free team for them
        for (Player p : order) {
            if (done.contains(p)) continue;
            List<Player> group = Main.get().parties.of(p).stream().filter(players::contains).filter(o -> !done.contains(o)).toList();
            for (Player m : group) {
                int best = done.contains(p) && count[team.get(p)] < size ? team.get(p) : -1;
                if (best < 0) for (int i = 0; i < count.length; i++) if (count[i] < size && (best < 0 || count[i] < count[best])) best = i;
                team.put(m, best);
                count[best]++;
                done.add(m);
            }
        }
        return count;
    }
    NamedTextColor color(int t) { return NamedTextColor.WHITE; }
    void refreshColors() {
        Map<Player, NamedTextColor> m = new LinkedHashMap<>();
        for (Player p : players) if (team.containsKey(p)) m.put(p, color(team.get(p)));
        for (Player p : players) { drawBoard(p); Board.colors(p, m); }
    }

    void tick() { if (state == State.RUNNING) onTick(); }

    void second() {
        switch (state) {
            case WAITING -> {
                if (players.size() >= type.min()) { state = State.STARTING; countdown = type.opt("countdown"); }
                else for (Player p : players) p.sendActionBar(U.t("<yellow>Waiting for players <white>" + players.size() + "/" + type.min()));
            }
            case STARTING -> {
                if (players.size() < type.min() && countdown > 0) { state = State.WAITING; say("<red>Not enough players, countdown stopped."); break; }
                if (players.size() >= max) countdown = Math.min(countdown, 5);
                if (countdown <= 0) { start(); break; }
                for (Player p : players) {
                    p.setLevel(countdown);
                    if (countdown <= 5) { U.title(p, "<gold><bold>" + countdown, "<gray>" + label(), 800); U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1f); }
                    else p.sendActionBar(U.t("<yellow>Starting in <white>" + countdown + "s"));
                }
                countdown--;
            }
            case RUNNING -> {
                time++;
                for (Player p : List.copyOf(alive))
                    if (p.getGameMode() != GameMode.SPECTATOR && outside(p.getLocation(), 1.5)) p.damage(2);
                if (state == State.RUNNING) onSecond();
            }
            case ENDING -> { if (--endIn <= 0) { close(); return; } }
            default -> {}
        }
        for (Player p : players) drawBoard(p);
        for (Player p : specs) drawBoard(p);
    }

    private void drawBoard(Player p) {
        List<String> own = state.ordinal() < State.RUNNING.ordinal() ? waitingBoard(p) : board(p);
        if (own != null) { Board.update(p, "<gradient:#ffb347:#ff5e62><bold>" + label().toUpperCase(), own); return; }
        List<String> l = new ArrayList<>();
        l.add("<dark_gray>" + (state == State.RUNNING ? U.clock(time) : state.name().toLowerCase()) + " #" + id);
        l.add("");
        if (state.ordinal() < State.RUNNING.ordinal()) {
            l.add("<white>Players: <green>" + players.size() + "/" + max);
            l.add(state == State.STARTING ? "<white>Starting in <green>" + countdown + "s" : "<gray>Waiting...");
        } else l.addAll(lines(p));
        Board.update(p, "<gradient:#ffb347:#ff5e62><bold>" + label().toUpperCase(), l);
    }

    boolean outside(Location l, double slack) {
        return Math.abs(l.getX() - ox - .5) > border + .5 + slack || Math.abs(l.getZ() - .5) > border + .5 + slack;
    }
    void shrink(double to, double perSecond) {
        if (border <= to) return;
        border = Math.max(to, border - perSecond);
        wb.setSize(border * 2 + 1);
    }

    boolean sameTeam(Player a, Player b) { return team.containsKey(a) && team.get(a).equals(team.get(b)); }

    Player killer(Player victim) {
        Player k = lastHit.get(victim);
        return k != null && players.contains(k) && System.currentTimeMillis() - lastHitAt.get(victim) < 10_000 ? k : null;
    }
    void hit(Player victim, Player by) { lastHit.put(victim, by); lastHitAt.put(victim, System.currentTimeMillis()); }

    void creditKill(Player p, Player killer) {
        Main.get().stats.add(p, "deaths", 1);
        lastHit.remove(p);
        if (killer == null || killer == p) return;
        kills.merge(killer, 1, Integer::sum);
        Main.get().stats.add(killer, "kills", 1);
        Main.get().stats.add(killer, "coins", 5);
        U.sound(killer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.6f);
    }

    String name(Player p) { return team.containsKey(p) && hasTeams() ? "<" + color(team.get(p)) + ">" + p.getName() + "</" + color(team.get(p)) + ">" : "<white>" + p.getName() + "</white>"; }

    /** Called instead of a vanilla death. */
    void death(Player p, Player killer) {
        creditKill(p, killer);
        say(killer == null ? name(p) + " <gray>died." : name(p) + " <gray>was killed by " + name(killer) + "<gray>.");
        if (dropsOnDeath && p.getLocation().getY() > killY)
            for (ItemStack i : p.getInventory().getContents()) if (i != null && !i.isEmpty() && !i.containsEnchantment(Enchantment.VANISHING_CURSE)) p.getWorld().dropItemNaturally(p.getLocation(), i);
        eliminate(p);
    }

    void eliminate(Player p) {
        if (!alive.remove(p)) return;
        p.getWorld().strikeLightningEffect(p.getLocation());
        toSpectator(p);
        Main.get().stats.add(p, "losses", 1);
        U.title(p, "<red><bold>ELIMINATED", "<gray>Place #" + (alive.size() + 1), 1800);
        U.msg(p, "<gray>You can keep watching, or <click:run_command:/leave><red>[leave]</click> <click:run_command:/play " + type.id + "><green>[play again]</click>");
        checkEnd();
    }

    void checkEnd() {
        if (state != State.RUNNING) return;
        if (solo) { if (alive.isEmpty()) win(List.of()); return; }
        if (hasTeams()) {
            if (alive.stream().map(team::get).distinct().count() <= 1) win(alive.isEmpty() ? List.of() : players.stream().filter(p -> sameTeam(p, alive.iterator().next())).toList());
        } else if (alive.size() <= 1) win(List.copyOf(alive));
    }

    void win(Collection<Player> winners) {
        if (state == State.ENDING) return;
        state = State.ENDING;
        endIn = 7;
        Set<Player> won = new LinkedHashSet<>(winners);
        String names = String.join(", ", won.stream().map(Player::getName).toList());
        say(won.isEmpty() ? "<yellow><bold>Draw!" : "<yellow><bold>Winner: <white>" + names);
        for (Player p : players) {
            p.setFireTicks(0);
            boolean me = won.contains(p);
            U.title(p, me ? "<gold><bold>VICTORY" : "<red><bold>GAME OVER", won.isEmpty() ? "<gray>Nobody won" : "<gray>" + names, 3500);
            U.sound(p, me ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_VILLAGER_NO, 1f);
            if (me && !solo) {
                Main.get().stats.add(p, "wins." + type.id, 1);
                Main.get().stats.add(p, "wins.total", 1);
                Main.get().stats.add(p, "coins", 50);
                U.msg(p, "<gold>+50 coins");
                Firework f = p.getWorld().spawn(p.getLocation(), Firework.class, x -> {
                    var m = x.getFireworkMeta();
                    m.addEffect(FireworkEffect.builder().withColor(Color.ORANGE, Color.YELLOW).with(FireworkEffect.Type.BALL_LARGE).build());
                    x.setFireworkMeta(m);
                });
                f.setTicksToDetonate(15);
            }
        }
    }

    /** Ends the match now and returns everyone to the lobby. */
    void close() {
        state = State.ENDING;
        List<Player> all = new ArrayList<>(players);
        all.addAll(specs);
        players.clear(); alive.clear(); specs.clear();
        for (Player p : all) Main.get().games.toLobby(p);
        Main.get().games.remove(this);
        freeSlot(slot);
    }

    void freeSlot(int s) {
        int x = s * 1024;
        w.getNearbyEntities(new Location(w, x, 100, 0), radius + 40, 400, radius + 40, e -> !(e instanceof Player)).forEach(Entity::remove);
        Build.release(w, x, radius + Scene.REACH);
        Main.get().games.releaseSlot(s);
        placed.clear();
    }

    void say(String s) {
        var c = U.t(s);
        players.forEach(p -> p.sendMessage(c));
        specs.forEach(p -> p.sendMessage(c));
    }
}
