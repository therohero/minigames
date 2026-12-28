package dev.minigames;

import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.util.Vector;

import java.io.PrintWriter;
import java.util.*;

/** Shoots at a simulated player from many distances, past the edge of the hitbox and while they run, first as in vanilla and then with Projectiles; see run.sh.
 * The part "arrows" shoots arrows in detail, "thrown" and "shot" all other projectiles at fewer distances. */
class ProjectileTest implements Listener {
    /** @param side how far the shot passes the target's centre: up to 0.6 is a hit; run: blocks per tick towards the shooter, strafe: sideways */
    private record Shot(Class<? extends Projectile> type, String kind, double dist, double side, double run, double strafe, int ping, boolean hit) {}
    private static final List<Shot> shots = new ArrayList<>();
    /** Ticks the target stands still before the shot. */
    private static final int WAIT = 5;
    private static PrintWriter log;
    private static int good, bad;
    private static Player a, b;
    private static Game g;
    private static Projectile arrow;
    /** Where the last fireball exploded, how strongly the last potion hit and what the last hook caught. */
    private static Location blast;
    private static double splash;
    private static Entity hooked;
    private static boolean arrows() { return System.getenv("PART").equals("arrows"); }
    private static Shot now, next;
    private static int hits, wait;
    private static Location target;
    private static void ok(boolean x, String s) { if (x) good++; else bad++; log.println((x ? "ok   " : "FAIL ") + s); log.flush(); }

    /** Players' packets are handled before the scheduler runs, so move them here. */
    @EventHandler public void move(ServerTickStartEvent e) {
        if (next != null && --wait == 0) {
            now = next;
            next = null;
            arrow = a.launchProjectile(now.type, new Vector(3, 0, 0), x -> {
                x.setGravity(false);
                if (x instanceof Explosive f) { f.setYield(0); f.setIsIncendiary(false); }
                if (x instanceof Firework f) { f.setShotAtAngle(true); f.setTicksToDetonate(100); }
                if (x instanceof ThrownPotion t) t.setItem(U.pot(Material.SPLASH_POTION, org.bukkit.potion.PotionType.SWIFTNESS, 1));
            });
            if (!(arrow instanceof AbstractArrow)) arrow.teleport(a.getEyeLocation()); // each kind starts somewhere else
            steady();
            return;
        }
        steady();
        if (now == null || now.run == 0 && now.strafe == 0) return;
        target.add(-now.run, 0, now.strafe);
        b.teleport(target);
    }
    /** Keeps the others as fast as an arrow, or they would not get far enough. */
    private static void steady() { if (now != null && arrow != null && !(arrow instanceof AbstractArrow) && arrow.isValid() && hits == 0) arrow.setVelocity(new Vector(3, 0, 0)); }
    @EventHandler public void blast(ExplosionPrimeEvent e) { if (e.getEntity() == arrow) blast = arrow.getLocation(); }
    @EventHandler public void splash(PotionSplashEvent e) { if (e.getEntity() == arrow) splash = e.getIntensity(b); }
    @EventHandler(priority = EventPriority.HIGHEST) public void hit(ProjectileHitEvent e) { if (e.getEntity() == arrow && e.getHitEntity() == b) hits++; }

    static void run() throws Exception {
        log = new PrintWriter(System.getenv("OUT") + "/" + System.getenv("PART") + ".txt");
        switch (System.getenv("PART")) {
            case "arrows" -> shots(Arrow.class, 1.5);
            case "thrown" -> { for (var c : List.of(Snowball.class, Egg.class, EnderPearl.class, SplashPotion.class, ThrownExpBottle.class)) shots(c, 6); }
            default -> { for (var c : List.of(Trident.class, LargeFireball.class, SmallFireball.class, WindCharge.class, Firework.class, FishHook.class)) shots(c, 6); }
        }
        Bukkit.getPluginManager().registerEvents(new ProjectileTest(), Main.get());
        a = CookiesTest.join("Anna"); b = CookiesTest.join("Ben");
        U.later(20, () -> { for (Player p : List.of(a, b)) Main.get().games.play(p, "soup"); g = Main.get().games.of(a); ready(); });
    }
    private static void shots(Class<? extends Projectile> c, double step) {
        String n = arrows() ? "" : c.getSimpleName() + " ";
        for (double d = 1.5; d <= 30; d += step) {
            shots.add(new Shot(c, n + "centre", d, 0, 0, 0, 0, true));
            shots.add(new Shot(c, n + "edge", d, .55, 0, 0, 0, true));
            shots.add(new Shot(c, n + "past", d, .65, 0, 0, 0, false));
            shots.add(new Shot(c, n + "running", d, 0, .36, 0, 0, true));
            shots.add(new Shot(c, n + "fast", d, .2, .7, 0, 0, true));
        }
        // The target strafes out of the path. With no ping it is hit up to 2 ticks later, with 150 ms up to 3, and never after more than 4. From close by it would have to start outside the path.
        for (double d = 7.5; d <= 25; d += Math.max(3, step)) {
            shots.add(new Shot(c, n + "seen", d, seen(d, 1.5), 0, .28, 0, true));
            if (d > 10) shots.add(new Shot(c, n + "seen150", d, seen(d, 2.5), 0, .28, 150, true));
            shots.add(new Shot(c, n + "dodged", d, seen(d, 2.5), 0, .28, 0, false));
            shots.add(new Shot(c, n + "dodged999", d, seen(d, 4.5), 0, .28, 999, false));
        }
        shots.add(new Shot(c, n + "touching", .3, 0, 0, 0, 0, true));
        shots.add(new Shot(c, n + "behind", -.3, 0, 0, 0, 0, false));
    }
    /** Where to start so that the target left the path so many ticks before the arrow, at 3 blocks per tick, gets there. */
    private static double seen(double dist, double lag) { return .6 + (lag + 1 - Math.ceil((dist - .6) / 3)) * .28; }
    private static void ready() {
        if (g.state == Game.State.BUILDING) { U.later(5, ProjectileTest::ready); return; }
        g.start();
        Bukkit.getServerTickManager().setTickRate(500); // only makes the test shorter
        try {
            for (Player p : List.of(a, b)) { // or they stay invulnerable
                var c = CookiesTest.nms(p);
                c.hasChangedDimension();
                var loaded = c.connection.getClass().getDeclaredMethod("markClientLoaded");
                loaded.setAccessible(true);
                loaded.invoke(c.connection);
            }
        } catch (Exception e) { throw new RuntimeException(e); }
        U.later(5, () -> {
            List<RegisteredListener> own = new ArrayList<>();
            for (HandlerList h : List.of(ProjectileLaunchEvent.getHandlerList(), ProjectileHitEvent.getHandlerList()))
                for (RegisteredListener l : h.getRegisteredListeners()) if (l.getListener() instanceof Projectiles) own.add(l);
            Listener fix = own.getFirst().getListener();
            HandlerList.unregisterAll(fix);
            round(false, () -> { Bukkit.getPluginManager().registerEvents(fix, Main.get()); round(true, arrows() ? ProjectileTest::damage : ProjectileTest::effects); });
        });
    }
    private static void round(boolean fixed, Runnable then) { shoot(0, fixed, new TreeMap<>(), then); }
    private static void shoot(int i, boolean fixed, Map<String, List<String>> wrong, Runnable then) {
        if (i == shots.size()) {
            for (String k : new LinkedHashSet<>(shots.stream().map(Shot::kind).toList())) {
                List<String> w = wrong.getOrDefault(k, List.of());
                String s = k + ": " + w.size() + " of " + shots.stream().filter(x -> x.kind.equals(k)).count() + " wrong " + w;
                if (fixed) ok(w.isEmpty(), s); else log.println("     vanilla " + s);
            }
            now = null;
            then.run();
            return;
        }
        Shot s = shots.get(i);
        now = null;
        b.teleport(g.at(-15, 140, 0)); // a teleport, so that the places of the last shot are forgotten
        U.later(2, () -> { hits = 0; fire(s); });
        U.later(2 + WAIT + (int) (s.dist / 3) + 5, () -> {
            if (hits != (s.hit ? 1 : 0)) wrong.computeIfAbsent(s.kind, k -> new ArrayList<>()).add(s.dist + " (" + hits + " hits)");
            arrow.remove();
            shoot(i + 1, fixed, wrong, then);
        });
    }
    private static void fire(Shot s) {
        now = null;
        ping(s.ping);
        a.teleport(g.at(-15, 120, 0));
        target = a.getLocation().add(s.dist, 0, s.side);
        b.teleport(target);
        for (Player p : List.of(a, b)) { p.setHealth(20); p.setFireTicks(0); }
        a.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.FISHING_ROD)); // or the hook vanishes
        blast = null; hooked = null; splash = -1;
        b.setNoDamageTicks(0);
        next = s;
        wait = WAIT;
    }
    private static void ping(int ms) {
        try {
            var f = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("latency");
            f.setAccessible(true);
            f.setInt(CookiesTest.nms(a).connection, ms);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    private static void damage() {
        fire(new Shot(Arrow.class, "damage", 5.5, .55, 0, 0, 0, true));
        U.later(WAIT + 10, () -> {
            ok(b.getHealth() < 20, "an edge hit does damage: " + b.getHealth());
            b.setNoDamageTicks(0);
            hits = 0;
            fire(new Shot(Arrow.class, "immune", .3, 0, 0, 0, 0, true));
            b.setNoDamageTicks(40);
            b.setLastDamage(1000);
            U.later(WAIT + 60, () -> {
                ok(hits == 1 && b.getHealth() == 20, "an arrow that bounced off does not hit again: " + hits + " hits, " + b.getHealth());
                wall();
            });
        });
    }
    private static void wall() {
        hits = 0;
        g.at(-12, 121, 0).getBlock().setType(Material.STONE);
        fire(new Shot(Arrow.class, "wall", 4.6, 0, 0, 0, 0, false));
        U.later(WAIT + 10, () -> {
            ok(hits == 0, "no hit through a wall");
            end();
        });
    }
    private static void end() {
        log.println("RESULT good " + good + " bad " + bad);
        log.close();
        Bukkit.shutdown();
    }
    /** What a hit in the past does, which is where the plugin moves the projectile itself. */
    private static void effects() {
        boolean thrown = System.getenv("PART").equals("thrown");
        double side = seen(13.5, 1.5);
        fire(new Shot(thrown ? EnderPearl.class : LargeFireball.class, "effect", 13.5, side, 0, .28, 0, true));
        U.later(WAIT + 10, () -> {
            double x = (thrown ? a.getLocation() : blast == null ? a.getLocation() : blast).getX() - g.at(-15, 120, 0).getX();
            // The hit is 0.6 blocks before the target's centre; a pearl takes its thrower to the start of that tick, up to 3 blocks earlier
            ok(hits == 1 && x < 13 && x > (thrown ? 9.8 : 12.7), (thrown ? "the pearl's thrower lands" : "the fireball explodes") + " at the target: " + x);
            if (!thrown) {
                fire(new Shot(FishHook.class, "hook", 13.5, side, 0, .28, 0, true));
                hits = 0;
                U.later(WAIT + 10, () -> { hooked = ((FishHook) arrow).getHookedEntity(); ok(hits == 1 && hooked == b, "the hook holds the target: " + hooked); end(); });
                return;
            }
            // Against a wall next to the target: just as strong as with vanilla's margin for its age
            g.at(-12, 121, 0).getBlock().setType(Material.STONE);
            hits = 0;
            fire(new Shot(SplashPotion.class, "splash", 3, 2, 0, 0, 0, false));
            U.later(WAIT + 10, () -> {
                // It bursts in its first tick at x 3, 1.7 from the hitbox, where vanilla has no margin yet
                double far = b.getBoundingBox().getMinZ() - (a.getEyeLocation().getZ() + .125);
                ok(hits == 0 && splash > 0 && Math.abs(splash - (1 - far / 4)) < .02, "a potion is as strong as in vanilla: " + splash + ", expected " + (1 - far / 4));
                end();
            });
        });
    }
}
