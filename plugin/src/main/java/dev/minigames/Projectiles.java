package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Makes everything that is shot or thrown hit reliably. Since 1.21.6 Minecraft misses in two cases (MC-299117, closed as intended):
 * the margin of 0.3 around a hitbox only grows to its full size in a projectile's first 8 ticks, so close shots at the edge pass by;
 * and a projectile whose tick begins inside a player, who ran into it or stands at the bow, flies on through.
 * Besides, clients draw other players a few ticks late, more so with an unsteady high ping, so a projectile can fly through the player
 * the shooter sees. One of a player therefore also hits where the target was up to {@link #rewind} ticks ago.
 */
final class Projectiles implements Listener {
    /** The margin is (age - 2) / 20, at most 0.3. */
    private static final int FULL_MARGIN_AGE = 8;
    private static final double MARGIN = .3;
    private static final int MAX_REWIND = 4;
    /** Further than this in one tick is a teleport, and nobody is hit where they were before it. */
    private static final double TELEPORT = 3;
    /** Projectiles that have not hit anything yet, with the tick they were launched in. */
    private final Map<Projectile, Integer> flying = new HashMap<>();
    private record Past(World world, BoundingBox box) {}
    /** Where players were in the last ticks, the current one first. */
    private final Map<Player, ArrayDeque<Past>> past = new HashMap<>();

    /** The scheduler runs after the players' movements and before the projectiles move. */
    Projectiles(Main m) { Bukkit.getScheduler().runTaskTimer(m, this::tick, 1, 1); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void launch(ProjectileLaunchEvent e) {
        Projectile a = e.getEntity();
        if (a instanceof Firework f && !f.isShotAtAngle()) return; // set off by hand or as decoration, not shot at anybody
        a.setTicksLived(FULL_MARGIN_AGE);
        flying.put(a, Bukkit.getCurrentTick());
    }
    /** One hit is all a projectile gets, or an arrow that bounced off would hit again. Piercing arrows remember themselves whom they hit. */
    @EventHandler(priority = EventPriority.MONITOR) public void hit(ProjectileHitEvent e) {
        Projectile a = e.getEntity();
        if (e.getHitBlock() == null && a instanceof AbstractArrow b && b.getPierceLevel() > 0) return;
        Integer since = flying.remove(a);
        // The margin also makes splash potions stronger, which should stay as in vanilla
        if (since != null && a instanceof ThrownPotion) a.setTicksLived(Math.max(1, Bukkit.getCurrentTick() - since + 1));
    }

    /** Two ticks for the client's smoothing and one per 100 ms of ping. Capped, or players would be hit well behind cover. */
    private static int rewind(Player shooter) { return Math.min(MAX_REWIND, 2 + shooter.getPing() / 100); }

    private void remember() {
        past.keySet().removeIf(p -> !p.isOnline() || p.isDead() || p.getGameMode() == GameMode.SPECTATOR);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) continue;
            ArrayDeque<Past> l = past.computeIfAbsent(p, k -> new ArrayDeque<>());
            BoundingBox now = p.getBoundingBox();
            if (!l.isEmpty() && (l.getFirst().world != p.getWorld() || l.getFirst().box.getCenter().distance(now.getCenter()) > TELEPORT)) l.clear();
            l.addFirst(new Past(p.getWorld(), now));
            if (l.size() > MAX_REWIND + 1) l.removeLast();
        }
    }

    private void tick() {
        remember();
        flying.keySet().removeIf(a -> !a.isValid() || landed(a));
        for (Projectile a : List.copyOf(flying.keySet())) {
            Vector at = a.getLocation().toVector();
            for (Entity v : a.getWorld().getNearbyEntities(BoundingBox.of(at, MARGIN, MARGIN, MARGIN), n -> n instanceof Player))
                if (flies(a) && a.canHitEntity(v) && enters(a, at, v.getBoundingBox())) strike(a, v, at, at);
            // Not getShooter, which stays the same when somebody hits a fireball back
            if (flies(a) && a.getOwnerUniqueId() instanceof UUID id && Bukkit.getPlayer(id) instanceof Player p) rewound(a, p, at);
        }
    }
    private boolean flies(Projectile a) { return flying.containsKey(a) && a.isValid(); }
    private static boolean landed(Projectile a) {
        return a instanceof AbstractArrow b && b.isInBlock() || a instanceof FishHook h && (h.isOnGround() || h.getHookedEntity() != null || h.getState() != FishHook.HookState.UNHOOKED);
    }
    /** Explosions, splashes and drops happen where the projectile is, so it has to be there first. An ender pearl takes its thrower to where its tick began. */
    private static void strike(Projectile a, Entity v, Vector at, Vector to) {
        if (!(a instanceof AbstractArrow || a instanceof FishHook)) {
            Vector speed = a.getVelocity();
            Location l = a.getLocation();
            Vector place = a instanceof EnderPearl ? at : to;
            a.teleport(new Location(l.getWorld(), place.getX(), place.getY(), place.getZ(), l.getYaw(), l.getPitch()));
            a.setVelocity(speed); // the knockback follows it
        }
        a.hitEntity(v, to);
    }
    /** How far the projectile moves in the coming tick: some change their speed before they move, the others after it. */
    private static Vector step(Projectile a) {
        Vector v = a.getVelocity();
        if (a instanceof ThrowableProjectile) {
            if (a.hasGravity()) v.setY(v.getY() - (a instanceof ThrownPotion ? .05 : a instanceof ThrownExpBottle ? .07 : .03));
            return v.multiply(a.isInWater() ? .8 : .99);
        }
        if (a instanceof Fireball && !(a instanceof AbstractWindCharge) && !v.isZero()) return v.add(v.clone().normalize().multiply(.1)).multiply(a.isInWater() ? .8 : .95);
        return v;
    }
    /** Hits the first player whose recent place the projectile crosses in this tick, unless Minecraft is about to hit somebody anyway. */
    private void rewound(Projectile a, Player shooter, Vector at) {
        Game g = Main.get().games.of(shooter);
        int rewind = rewind(shooter);
        Vector v = step(a);
        double length = v.length();
        if (length < 1e-6) return;
        var wall = a.getWorld().rayTraceBlocks(at.toLocation(a.getWorld()), v, length, FluidCollisionMode.NEVER, true);
        double best = wall == null ? length : wall.getHitPosition().distance(at);
        Player hit = null;
        for (var e : past.entrySet()) {
            Player t = e.getKey();
            if (t.getWorld() != a.getWorld() || !a.canHitEntity(t) || g != null && t != shooter && g.sameTeam(shooter, t)) continue;
            int age = 0, ticks = t == shooter ? 0 : rewind; // players see themselves without delay
            for (Past q : e.getValue()) {
                if (age > ticks) break;
                var ray = q.box.clone().expand(MARGIN).rayTrace(at, v, best);
                if (ray != null && !q.box.clone().expand(MARGIN).contains(at)) {
                    if (age == 0) return;
                    best = ray.getHitPosition().distance(at);
                    hit = t;
                }
                age++;
            }
        }
        if (hit != null) strike(a, hit, at, at.clone().add(v.multiply(best / length)));
    }
    /** Whether a projectile in or right next to a hitbox flies into it rather than away, with no block in between. */
    private static boolean enters(Projectile a, Vector at, BoundingBox b) {
        Vector v = a.getVelocity();
        double y = (v.getY() < 0 ? b.getMinY() : b.getMaxY()) - at.getY();
        if (v.dot(new Vector(b.getCenterX() - at.getX(), y, b.getCenterZ() - at.getZ())) <= 0) return false;
        Vector to = Vector.getMaximum(b.getMin(), Vector.getMinimum(b.getMax(), at)).subtract(at);
        double d = to.length();
        return d < 1e-6 || a.getWorld().rayTraceBlocks(at.toLocation(a.getWorld()), to, d, FluidCollisionMode.NEVER, true) == null;
    }
}
