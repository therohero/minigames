package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** Survival in real terrain. Every few minutes players trade places, so the way to win is to leave a trap behind. */
final class DeathSwap extends Game {
    private static final int SKY = 300, SCATTER = 250, TRAP_SECONDS = 30;
    private record Trap(Player by, int until) {}
    private final Map<Player, Trap> traps = new HashMap<>();
    private final Set<Player> landed = new HashSet<>();
    private final Set<Chunk> loaded = new HashSet<>();
    private boolean platform = true, closed;
    private int next, swaps, held;

    DeathSwap(GameType t) {
        super(t, Main.get().swapWorld);
        radius = 32; // only the middle is loaded up front, the rest follows the players
        border = 380;
        killY = w.getMinHeight() - 16; maxY = w.getMaxHeight();
        dropsOnDeath = true; hunger = true;
    }
    private int interval() { return Math.max(15, type.opt("swapSeconds")); }

    /** Keeps matches out of the sea. */
    @Override boolean slotOk(int cx) {
        int wet = 0;
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * 2 * i / 8, r = i == 8 ? 0 : SCATTER;
            Biome b = w.vanillaBiomeProvider().getBiome(w, cx + (int) (r * Math.cos(a)), 64, (int) (r * Math.sin(a)));
            String k = b.getKey().getKey();
            if (k.contains("ocean") || k.contains("river")) wet++;
        }
        return wet <= 1;
    }

    /** Waiting room in the sky; it disappears once everyone is on the ground. */
    @Override void build(Build b) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) { // half purple, half green: a swirl like an ender pearl
            double d = Math.hypot(x, z), a = Math.atan2(z, x) + d * .45;
            b.set(x, SKY, z, Math.max(Math.abs(x), Math.abs(z)) == 7 ? Material.CRYING_OBSIDIAN : d < 1.5 ? Material.SEA_LANTERN : d >= 6.5 ? Material.GLASS : Math.sin(a) > 0 ? Material.PURPLE_STAINED_GLASS : Material.CYAN_STAINED_GLASS);
        }
        for (int s : new int[]{-7, 7}) {
            b.box(s, SKY + 1, -7, s, SKY + 3, 7, Material.BARRIER);
            b.box(-7, SKY + 1, s, 7, SKY + 3, s, Material.BARRIER);
            for (int o : new int[]{-7, 7}) { b.box(s, SKY + 1, o, s, SKY + 2, o, Material.PURPUR_PILLAR); b.set(s, SKY + 3, o, Material.PEARLESCENT_FROGLIGHT); }
        }
    }
    @Override Location spawn(int s) { return ring(s, max, 4, SKY + 1); }
    private Location area(int s) { return ring(s, max, SCATTER, 0); }

    @Override void onBuilt() {
        // Load terrain while people wait: every landing spot first, then what surrounds it.
        for (int i = 0; i < max; i++) load(i, 0, 0);
        for (int i = 0; i < max; i++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) load(i, x, z);
    }
    private void load(int seat, int dx, int dz) {
        w.getChunkAtAsync((area(seat).getBlockX() >> 4) + dx, (area(seat).getBlockZ() >> 4) + dz).thenAccept(c -> {
            if (closed) return;
            c.addPluginChunkTicket(Main.get());
            loaded.add(c);
        });
    }

    /** Holds the countdown until the terrain is there, but never for more than half a minute. */
    @Override void second() {
        if (state == State.STARTING && loaded.size() < max * 9 && held++ < 30) {
            for (Player p : players) p.sendActionBar(U.t("<yellow>Preparing the terrain..."));
            return;
        }
        super.second();
    }

    @Override void onStart() {
        next = interval();
        // Seats are spread evenly over the players who are really here.
        List<Integer> spots = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) spots.add(i * max / players.size());
        Collections.shuffle(spots);
        if (Main.get().games.games.stream().noneMatch(g -> g != this && g instanceof DeathSwap && g.state == State.RUNNING)) { w.setTime(1000); w.setStorm(false); }
        int i = 0;
        for (Player p : players) {
            w.getChunkAtAsyncUrgently(area(spots.get(i++))).thenAccept(c -> {
                if (state != State.RUNNING || !alive.contains(p)) return;
                p.teleport(ground(c));
                p.setFallDistance(0);
                landed.add(p);
            });
            U.msg(p, "<gold><bold>Death Swap</bold> <gray>Gather, craft and set traps. Every <white>" + U.clock(interval()) + "</white> you trade places with another player. Last one alive wins.");
        }
    }

    static Location ground(Chunk c) {
        World w = c.getWorld();
        Block best = null;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            Block b = w.getHighestBlockAt((c.getX() << 4) + x, (c.getZ() << 4) + z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!b.isSolid() || Tag.LOGS.isTagged(b.getType()) || b.getType() == Material.CACTUS || b.getType() == Material.MAGMA_BLOCK
                    || !b.getRelative(0, 1, 0).isPassable() || !b.getRelative(0, 2, 0).isPassable()) continue;
            if (best == null || Math.abs((b.getX() & 15) - 8) + Math.abs((b.getZ() & 15) - 8) < Math.abs((best.getX() & 15) - 8) + Math.abs((best.getZ() & 15) - 8)) best = b;
        }
        if (best == null) { // open water: leave something to stand on
            best = w.getHighestBlockAt((c.getX() << 4) + 8, (c.getZ() << 4) + 8);
            best.setType(Material.OAK_PLANKS);
        }
        return best.getLocation().add(.5, 1, .5);
    }

    @Override void onSecond() {
        if (platform && landed.containsAll(alive)) {
            platform = false;
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = SKY; y <= SKY + 3; y++) w.getBlockAt(ox + x, y, z).setType(Material.AIR, false);
        }
        if (time >= Math.max(1, type.opt("maxMinutes")) * 60) { say("<yellow>Time is up."); win(List.of()); return; }
        next--;
        if (next <= 0) { swap(); next = interval(); return; }
        for (Player p : alive) {
            if (next <= 10) {
                U.title(p, "<light_purple><bold>" + next, "<gray>Swapping soon", 800);
                U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1f);
            } else p.sendActionBar(U.t("<light_purple>Swap in <white>" + U.clock(next)));
        }
    }

    /** Moves everyone one step round a random circle, so nobody keeps their own place. */
    private void swap() {
        List<Player> l = new ArrayList<>(alive);
        l.removeIf(p -> !landed.contains(p));
        if (l.size() < 2) return;
        Collections.shuffle(l);
        List<Location> to = l.stream().map(Player::getLocation).toList();
        swaps++;
        for (int i = 0; i < l.size(); i++) {
            Player p = l.get(i), from = l.get((i + 1) % l.size());
            p.closeInventory();
            p.leaveVehicle();
            p.eject();
            p.teleport(to.get((i + 1) % l.size()));
            p.setFallDistance(0);
            traps.put(p, new Trap(from, time + TRAP_SECONDS));
            U.title(p, "<light_purple><bold>SWAP!", "<gray>You are where " + from.getName() + " was", 1500);
            U.sound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1f);
        }
        say("<light_purple>Swap #" + swaps + "!");
    }

    /** Dying shortly after a swap counts for whoever stood there before. */
    @Override Player killer(Player v) {
        Player k = super.killer(v);
        if (k != null && k != v) return k;
        Trap t = traps.get(v);
        return t != null && time <= t.until && players.contains(t.by) ? t.by : null;
    }

    /** Traps such as TNT hurt, direct hits and arrows do not. */
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (!landed.contains(v)) return false;
        Entity direct = e.getDamageSource().getDirectEntity();
        return a == null || a == v || !(direct instanceof Player || direct instanceof Projectile);
    }
    @Override boolean breakOk(Player p, Block b) { return landed.contains(p); }
    @Override boolean placeOk(Player p, Block b) { return landed.contains(p); }
    @Override void explode(List<Block> blocks) { blocks.removeIf(b -> outside(b.getLocation().add(.5, 0, .5), 0)); }

    /** The middle of the map is empty sky, so watch from next to a player instead. */
    @Override void spectate(Player p) {
        super.spectate(p);
        if (state == State.RUNNING) alive.stream().filter(landed::contains).findFirst().ifPresent(a -> p.teleport(a.getLocation()));
    }
    @Override void freeSlot(int s) {
        closed = true;
        loaded.forEach(c -> c.removePluginChunkTicket(Main.get()));
        loaded.clear();
        super.freeSlot(s);
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        l.add("<white>Next swap: <light_purple>" + U.clock(next));
        l.add("<white>Swaps: <light_purple>" + swaps);
        return l;
    }
}
