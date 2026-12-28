package dev.minigames;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.*;

/** Runners try to beat the Ender Dragon, hunters track them down. Every match has its own Overworld, Nether and End, deleted afterwards. */
final class Manhunt extends Game {
    static final String PREFIX = "mg_hunt_";
    private static final int RUNNER = 0, HUNTER = 1, SKY = 300, RESPAWN_SECONDS = 3;
    private static final World.Environment[] DIMENSIONS = {World.Environment.NORMAL, World.Environment.NETHER, World.Environment.THE_END};
    private static final NamespacedKey TRACKER = new NamespacedKey("minigames", "tracker");
    private final Map<World.Environment, World> worlds = new EnumMap<>(World.Environment.class);
    /** Where each runner was last seen in every dimension, so compasses can lead to the portal they took. */
    private final Map<Player, Map<World, Location>> seen = new HashMap<>();
    private final long seed = U.RND.nextLong();
    private Location ground;
    private boolean closed, hunted;

    Manhunt(GameType t) {
        super(t, null); // the worlds follow in create
        killY = -80; maxY = 320;
        dropsOnDeath = true; hunger = true;
    }

    // ---- worlds ----
    @Override void build(Build b) {}
    @Override void create(Runnable built) { U.later(1, () -> makeWorld(0, built)); }

    /** One dimension per step, so the server can breathe in between. */
    private void makeWorld(int i, Runnable built) {
        if (closed) return;
        if (i == DIMENSIONS.length) { prepareSpawn(built); return; }
        World n = null;
        try { n = new WorldCreator(PREFIX + id + "_" + DIMENSIONS[i].name().toLowerCase()).environment(DIMENSIONS[i]).seed(seed).createWorld(); }
        catch (RuntimeException e) { Main.get().getLogger().log(java.util.logging.Level.SEVERE, "Could not create a Manhunt world", e); }
        if (closed) { if (n != null) { World late = n; U.later(2, () -> destroy(late)); } return; } // everyone left while it was being created
        if (n == null) { say("<red>The world could not be created."); close(); return; }
        Main.rules(n);
        n.setDifficulty(Difficulty.NORMAL);
        worlds.put(DIMENSIONS[i], n);
        if (i == 0) w = n;
        U.later(5, () -> makeWorld(i + 1, built));
    }
    private void prepareSpawn(Runnable built) {
        int cx = w.getSpawnLocation().getBlockX() >> 4, cz = w.getSpawnLocation().getBlockZ() >> 4;
        int[] left = {9};
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.getChunkAtAsync(cx + x, cz + z).thenAccept(c -> {
            if (closed || --left[0] > 0) return;
            ground = DeathSwap.ground(w.getChunkAt(cx, cz));
            w.setSpawnLocation(ground);
            platform(Material.GLASS, Material.BARRIER);
            built.run();
        });
    }
    /** Waiting room in the sky above the starting point. */
    private void platform(Material floor, Material wall) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            Block b = at(x, SKY, z).getBlock();
            b.setType(floor, false);
            if (Math.abs(x) == 7 || Math.abs(z) == 7) for (int y = 1; y <= 3; y++) b.getRelative(0, y, 0).setType(wall, false);
        }
    }

    @Override boolean owns(World world) { return worlds.containsValue(world); }
    @Override Location at(double x, double y, double z) { return new Location(w, ground.getBlockX() + x, y, ground.getBlockZ() + z); }
    @Override Location spawn(int s) { return ring(s, max, 4, SKY + 1); }
    @Override void showBorder(Player p) { p.setWorldBorder(null); }
    @Override boolean outside(Location l, double slack) { return false; }

    @Override void freeSlot(int s) {
        closed = true;
        for (World x : worlds.values()) if (Main.get().isEnabled()) U.later(2, () -> destroy(x)); else destroy(x);
    }
    private static void destroy(World x) {
        File dir = x.getWorldFolder();
        if (Bukkit.unloadWorld(x, false)) {
            if (Main.get().isEnabled()) Bukkit.getScheduler().runTaskAsynchronously(Main.get(), () -> delete(dir)); else delete(dir);
        } else if (Main.get().isEnabled()) U.later(20, () -> destroy(x)); // someone is still on their way out
    }
    private static void delete(File f) {
        File[] l = java.nio.file.Files.isSymbolicLink(f.toPath()) ? null : f.listFiles();
        if (l != null) for (File c : l) delete(c);
        f.delete();
    }
    /** Removes worlds that a crash left behind. */
    static void cleanUp(File dimensions, String prefix) {
        File[] l = dimensions.listFiles((d, n) -> n.startsWith(prefix));
        if (l != null) for (File f : l) delete(f);
    }

    // ---- roles ----
    @Override boolean hasTeams() { return true; }
    @Override NamedTextColor color(int t) { return t == RUNNER ? NamedTextColor.GREEN : NamedTextColor.RED; }
    private boolean is(Player p, int role) { return team.getOrDefault(p, -1) == role; }
    private List<Player> living(int role) { return alive.stream().filter(p -> is(p, role)).toList(); }
    private List<Player> all(int role) { return players.stream().filter(p -> is(p, role)).toList(); }
    private int headStart() { return type.opt("headStartSeconds"); }
    private boolean frozen(Player p) { return is(p, HUNTER) && time < headStart(); }

    @Override void onStart() {
        List<Player> l = new ArrayList<>(players);
        Collections.shuffle(l);
        int runners = Math.max(1, Math.min(type.opt("runners"), l.size() - 1));
        for (int i = 0; i < l.size(); i++) team.put(l.get(i), i < runners ? RUNNER : HUNTER);
        hunted = l.size() > runners;
        String names = String.join(", ", all(RUNNER).stream().map(Player::getName).toList());
        w.setTime(1000);
        for (Player p : players) {
            p.setRespawnLocation(null, true); // a bed from an earlier match
            p.teleport(ground);
            p.setFallDistance(0);
            if (is(p, RUNNER)) {
                U.title(p, "<green><bold>RUNNER", "<gray>Beat the Ender Dragon", 3000);
                U.msg(p, "<gold><bold>Manhunt</bold> <gray>Beat the <white>Ender Dragon</white> without dying. You have one life and a head start of <white>" + U.clock(headStart()) + "</white>.");
            } else {
                U.title(p, "<red><bold>HUNTER", "<gray>Stop " + names, 3000);
                U.msg(p, "<gold><bold>Manhunt</bold> <gray>Kill <white>" + names + "</white> before the Ender Dragon dies. Your compass points to them, and you respawn when you die.");
                p.getInventory().addItem(tracker());
            }
        }
        platform(Material.AIR, Material.AIR);
        look();
    }

    @Override void onSecond() {
        look();
        int left = headStart() - time;
        if (left == 0 && hunted) {
            say("<red><bold>The hunters are free!");
            for (Player p : alive) U.sound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
        }
        for (Player p : alive) {
            if (left > 0 && hunted) p.sendActionBar(U.t(is(p, RUNNER) ? "<green>Hunters start in <white>" + left + "s" : "<red>You can move in <white>" + left + "s"));
            else if (is(p, HUNTER) && p.getGameMode() != GameMode.SPECTATOR) track(p);
        }
    }

    // ---- compass ----
    private static ItemStack tracker() {
        ItemStack i = U.item(Material.COMPASS, 1, "<red><bold>Tracker", "Points to the nearest runner");
        i.editMeta(m -> m.getPersistentDataContainer().set(TRACKER, PersistentDataType.BYTE, (byte) 1));
        return i;
    }
    static boolean isTracker(ItemStack i) { return i != null && i.getType() == Material.COMPASS && i.getPersistentDataContainer().has(TRACKER); }
    private void look() { for (Player r : living(RUNNER)) seen.computeIfAbsent(r, k -> new HashMap<>()).put(r.getWorld(), r.getLocation()); }

    private void track(Player p) {
        Player best = null;
        double dist = Double.MAX_VALUE;
        for (Player r : living(RUNNER)) {
            double d = r.getWorld() == p.getWorld() ? r.getLocation().distanceSquared(p.getLocation()) : Double.MAX_VALUE;
            if (best == null || d < dist) { best = r; dist = d; }
        }
        if (best == null) return;
        Location to = seen.get(best).get(p.getWorld());
        String where = best.getWorld() == p.getWorld() ? "" : " <gray>is in " + dimension(best) + (to == null ? "" : ", tracking their last position here");
        p.sendActionBar(U.t("<red>Tracking <white>" + best.getName() + "</white>" + where));
        if (to == null) return;
        // A plain compass spins outside the Overworld, a lodestone compass does not.
        boolean plain = p.getWorld().getEnvironment() == World.Environment.NORMAL;
        if (plain) p.setCompassTarget(to);
        for (ItemStack i : p.getInventory().getContents()) {
            if (!isTracker(i)) continue;
            CompassMeta m = (CompassMeta) i.getItemMeta();
            if (plain) {
                if (!m.isLodestoneCompass()) continue;
                m.clearLodestone();
            } else {
                if (m.hasLodestone() && to.getBlock().equals(m.getLodestone().getBlock())) continue;
                m.setLodestone(to.toBlockLocation());
                m.setLodestoneTracked(false);
            }
            i.setItemMeta(m);
        }
    }
    private static String dimension(Player p) {
        return switch (p.getWorld().getEnvironment()) { case NETHER -> "the Nether"; case THE_END -> "the End"; default -> "the Overworld"; };
    }

    // ---- portals ----
    /** Where a Nether portal in one of our worlds leads. */
    World throughNether(World from) { return worlds.get(from.getEnvironment() == World.Environment.NETHER ? World.Environment.NORMAL : World.Environment.NETHER); }

    /** The server only knows its own End, so this one is entered by hand. */
    void enterEnd(Player p) {
        World end = worlds.get(World.Environment.THE_END);
        if (p.getWorld() == end) return;
        end.getChunkAtAsyncUrgently(100 >> 4, 0).thenAccept(c -> U.later(1, () -> {
            if (closed || state != State.RUNNING || !alive.contains(p) || p.getGameMode() == GameMode.SPECTATOR || p.getWorld() == end) return;
            for (int x = 98; x <= 102; x++) for (int z = -2; z <= 2; z++) for (int y = 48; y <= 51; y++) end.getBlockAt(x, y, z).setType(y == 48 ? Material.OBSIDIAN : Material.AIR);
            p.leaveVehicle();
            p.teleport(new Location(end, 100.5, 49, .5, 90, 0), PlayerTeleportEvent.TeleportCause.END_PORTAL);
            p.setFallDistance(0);
        }));
    }

    // ---- rules ----
    @Override void move(Player p, PlayerMoveEvent e) {
        if (!frozen(p) || e.getTo().getX() == e.getFrom().getX() && e.getTo().getZ() == e.getFrom().getZ()) return;
        Location l = e.getFrom().clone();
        l.setDirection(e.getTo().getDirection());
        e.setTo(l);
    }
    @Override void interact(PlayerInteractEvent e) { if (frozen(e.getPlayer())) e.setCancelled(true); }
    @Override void interactEntity(PlayerInteractEntityEvent e) { if (frozen(e.getPlayer())) e.setCancelled(true); }
    @Override boolean breakOk(Player p, Block b) { return !frozen(p); }
    @Override boolean placeOk(Player p, Block b) { return !frozen(p); }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) { return !frozen(v) && (a == null || !frozen(a)); }
    @Override void explode(List<Block> blocks) {}

    void dragonDied() {
        if (state != State.RUNNING) return;
        say("<light_purple><bold>The Ender Dragon is dead!");
        for (Player p : all(HUNTER)) Main.get().stats.add(p, "losses", 1);
        win(all(RUNNER));
    }

    /** Runners are out, hunters come back. */
    @Override void death(Player p, Player killer) {
        if (!is(p, HUNTER)) { super.death(p, killer); return; }
        creditKill(p, killer);
        say(name(p) + (killer == null ? " <gray>died." : " <gray>was killed by " + name(killer) + "<gray>."));
        if (p.getLocation().getY() > killY)
            for (ItemStack i : p.getInventory().getContents()) if (i != null && !i.isEmpty() && !isTracker(i)) p.getWorld().dropItemNaturally(p.getLocation(), i);
        U.reset(p, GameMode.SPECTATOR);
        U.title(p, "<red><bold>YOU DIED", "<gray>Back in " + RESPAWN_SECONDS + " seconds", 1800);
        U.later(RESPAWN_SECONDS * 20, () -> respawn(p));
    }
    private void respawn(Player p) {
        if (closed || state != State.RUNNING || !alive.contains(p)) return;
        Location bed = p.getRespawnLocation();
        U.reset(p, GameMode.SURVIVAL);
        p.teleport(bed != null && owns(bed.getWorld()) ? bed : ground);
        p.setFallDistance(0);
        p.getInventory().addItem(tracker());
    }

    @Override void checkEnd() {
        if (state != State.RUNNING) return;
        if (living(RUNNER).isEmpty()) win(all(HUNTER));
        else if (hunted && living(HUNTER).isEmpty()) win(all(RUNNER));
    }

    @Override void spectate(Player p) {
        super.spectate(p);
        living(RUNNER).stream().findFirst().ifPresent(r -> p.teleport(r.getLocation()));
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        if (team.containsKey(p)) l.add("<white>You: " + (is(p, RUNNER) ? "<green>Runner" : "<red>Hunter"));
        l.add("<white>Runners: <green>" + living(RUNNER).size());
        l.add("<white>Hunters: <red>" + living(HUNTER).size());
        l.add("<white>Kills: <green>" + kills.getOrDefault(p, 0));
        return l;
    }
}
