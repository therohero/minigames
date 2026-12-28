package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Makes arrows and tridents hit reliably. Since 1.21.6 Minecraft misses in two cases (MC-299117, closed as intended):
 * the margin of 0.3 around a hitbox only grows to its full size in an arrow's first 8 ticks, so close shots at the edge pass by;
 * and an arrow whose tick begins inside a player, who ran into it or stands at the bow, flies on through.
 * Besides, clients draw other players a few ticks late, more so with an unsteady high ping, so an arrow can fly through the player
 * the shooter sees. An arrow of a player therefore also hits where the target was up to {@link #rewind} ticks ago.
 */
final class Arrows implements Listener {
    /** The margin is (age - 2) / 20, at most 0.3. */
    private static final int FULL_MARGIN_AGE = 8;
    private static final double MARGIN = .3;
    private static final int MAX_REWIND = 4;
    /** Further than this in one tick is a teleport, and nobody is hit where they were before it. */
    private static final double TELEPORT = 3;
    /** Arrows that have not hit anything yet. */
    private final Set<AbstractArrow> flying = new HashSet<>();
    private record Past(World world, BoundingBox box) {}
    /** Where players were in the last ticks, the current one first. */
    private final Map<Player, ArrayDeque<Past>> past = new HashMap<>();

    /** The scheduler runs after the players' movements and before the arrows move. */
    Arrows(Main m) { Bukkit.getScheduler().runTaskTimer(m, this::tick, 1, 1); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void launch(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow a)) return;
        a.setTicksLived(FULL_MARGIN_AGE);
        flying.add(a);
    }
    /** One hit is all an arrow gets, or one that bounced off would hit again. Piercing arrows remember themselves whom they hit. */
    @EventHandler(priority = EventPriority.MONITOR) public void hit(ProjectileHitEvent e) {
        if (e.getEntity() instanceof AbstractArrow a && (e.getHitBlock() != null || a.getPierceLevel() == 0)) flying.remove(a);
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
        flying.removeIf(a -> !a.isValid() || a.isInBlock());
        for (AbstractArrow a : List.copyOf(flying)) {
            Vector at = a.getLocation().toVector();
            for (Entity v : a.getWorld().getNearbyEntities(BoundingBox.of(at, MARGIN, MARGIN, MARGIN), n -> n instanceof Player))
                if (flying.contains(a) && a.isValid() && a.canHitEntity(v) && enters(a, at, v.getBoundingBox())) a.hitEntity(v, at);
            if (flying.contains(a) && a.isValid() && a.getShooter() instanceof Player p) rewound(a, p, at);
        }
    }
    /** Hits the first player whose recent place the arrow crosses in this tick, unless Minecraft is about to hit somebody anyway. */
    private void rewound(AbstractArrow a, Player shooter, Vector at) {
        Game g = Main.get().games.of(shooter);
        int ticks = rewind(shooter);
        Vector v = a.getVelocity();
        double length = v.length();
        if (length < 1e-6) return;
        var wall = a.getWorld().rayTraceBlocks(at.toLocation(a.getWorld()), v, length, FluidCollisionMode.NEVER, true);
        double best = wall == null ? length : wall.getHitPosition().distance(at);
        Player hit = null;
        for (var e : past.entrySet()) {
            Player t = e.getKey();
            if (t.getWorld() != a.getWorld() || !a.canHitEntity(t) || g != null && t != shooter && g.sameTeam(shooter, t)) continue;
            int age = 0;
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
        if (hit != null) a.hitEntity(hit, at.clone().add(v.multiply(best / length)));
    }
    /** Whether an arrow in or right next to a hitbox flies into it rather than away, with no block in between. */
    private static boolean enters(AbstractArrow a, Vector at, BoundingBox b) {
        Vector v = a.getVelocity();
        double y = (v.getY() < 0 ? b.getMinY() : b.getMaxY()) - at.getY();
        if (v.dot(new Vector(b.getCenterX() - at.getX(), y, b.getCenterZ() - at.getZ())) <= 0) return false;
        Vector to = Vector.getMaximum(b.getMin(), Vector.getMinimum(b.getMax(), at)).subtract(at);
        double d = to.length();
        return d < 1e-6 || a.getWorld().rayTraceBlocks(at.toLocation(a.getWorld()), to, d, FluidCollisionMode.NEVER, true) == null;
    }
}
