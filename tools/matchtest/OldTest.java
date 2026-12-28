package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;

import java.io.*;
import java.util.*;

/** Checks the arenas of the 1.8 modes and plays each of them with simulated players; see run.sh. DUMP=1 also writes the arenas to OUT. */
class OldTest implements Listener {
    private static final boolean DUELS = "old_duels".equals(System.getenv("PART"));
    private static final List<String> IDS = DUELS ? List.of("mlgrush", "bedfight", "fireball") : List.of("knockffa", "soup", "survivalgames");
    private static PrintWriter log;
    private static int good, bad;
    private static void ok(boolean b, String s) { if (b) good++; else bad++; log.println((b ? "ok   " : "FAIL ") + s); log.flush(); }

    private interface Step { void run() throws Exception; }
    private record At(int ticks, Step step) {}
    private static final List<At> steps = new ArrayList<>();
    private static void at(int ticks, Step s) { steps.add(new At(ticks, s)); }
    private static int waited;
    private static void next(int i) {
        if (g != null && g.state == Game.State.BUILDING && waited++ < 120) { U.later(5, () -> next(i)); return; } // at most half a minute
        waited = 0;
        if (i == steps.size()) { log.println("RESULT good " + good + " bad " + bad); log.close(); Bukkit.shutdown(); return; }
        U.later(steps.get(i).ticks, () -> {
            try { steps.get(i).step.run(); } catch (Throwable e) { ok(false, "threw " + e); e.printStackTrace(log); }
            next(i + 1);
        });
    }

    /** Pushes that were sent to a player, because the server does not move simulated ones. */
    private static final Map<Player, org.bukkit.util.Vector> pushed = new HashMap<>();
    @EventHandler public void velocity(PlayerVelocityEvent e) { pushed.put(e.getPlayer(), e.getVelocity()); }

    private static Player a, b;
    private static Game g;
    private static Object mem;

    static void run() throws Exception {
        log = new PrintWriter(System.getenv("OUT") + "/" + System.getenv("PART") + ".txt");
        Bukkit.getPluginManager().registerEvents(new OldTest(), Main.get());
        for (String id : IDS) arena(id);
        a = CookiesTest.join("Anna"); b = CookiesTest.join("Ben");
        menu();
        if (DUELS) { mlg(); bedFight(); fireball(); } else { knock(); soup(); survival(); }
        next(0);
    }

    // ---- arenas ----
    private static void arena(String id) throws Exception {
        GameType t = Main.get().games.types.get(id);
        int outside = 0, blocked = 0, ops = 0, lids = 0, chests = 0;
        for (int k = 0; k < 8; k++) {
            Game m = t.factory.apply(t);
            Build build = new Build();
            m.build(build);
            Map<Long, BlockData> blocks = new HashMap<>();
            List<?> l = CookiesTest.get(build, "ops");
            ops = l.size();
            for (Object o : l) {
                int x = CookiesTest.get(o, "x"), y = CookiesTest.get(o, "y"), z = CookiesTest.get(o, "z");
                if (Math.max(Math.abs(x), Math.abs(z)) > m.radius + Scene.REACH) outside++;
                blocks.put(CookiesTest.key(x, y, z), CookiesTest.get(o, "data"));
            }
            for (int s = 0; s < m.max; s++) {
                Location p = m.spawn(s);
                if (!solid(blocks, p, -1) || solid(blocks, p, 0) || solid(blocks, p, 1)) blocked++;
            }
            if (m instanceof SurvivalGames) for (int[] c : CookiesTest.<List<int[]>>get(m, "chests")) {
                chests++;
                BlockData d = blocks.get(CookiesTest.key(c[0], c[1], c[2])), up = blocks.get(CookiesTest.key(c[0], c[1] + 1, c[2]));
                if (d == null || d.getMaterial() != Material.CHEST || up != null && up.getMaterial().isOccluding()) lids++;
            }
            if (k == 0 && System.getenv("DUMP") != null) try (PrintWriter p = new PrintWriter(new java.util.zip.GZIPOutputStream(new FileOutputStream(System.getenv("OUT") + "/" + id + ".txt.gz")))) {
                blocks.forEach((q, d) -> { if (!d.getMaterial().isAir()) p.println(((q >> 24) - 2048) + " " + ((q & 4095) - 64) + " " + ((q >> 12 & 4095) - 2048) + " " + d.getAsString().substring(10)); });
            }
        }
        ok(outside == 0 && blocked == 0 && lids == 0, id + " arena: " + ops + " blocks, " + outside + " outside, " + blocked + " blocked spawns, " + chests / 8 + " chests, " + lids + " blocked");
    }
    private static boolean solid(Map<Long, BlockData> m, Location l, int dy) {
        BlockData d = m.get(CookiesTest.key(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ()));
        return d != null && d.getMaterial().isSolid();
    }
    private static void menu() {
        at(20, () -> {
            Main.get().lobby.gameMenu(a);
            Inventory i = a.getOpenInventory().getTopInventory();
            ok(Arrays.stream(i.getContents()).filter(Objects::nonNull).count() == Main.get().games.types.size(), "the menu shows all " + Main.get().games.types.size() + " games");
            a.closeInventory();
        });
    }

    // ---- helpers ----
    private static void play(String id) {
        at(5, () -> {
            for (Player p : List.of(a, b)) Main.get().games.play(p, id);
            g = Main.get().games.of(a);
            ok(g != null && g.type.id.equals(id) && g == Main.get().games.of(b), "both join " + id);
        });
        at(5, () -> {
            ok(g.state != Game.State.BUILDING, id + " is built");
            if (g instanceof SurvivalGames) {
                Location from = a.getLocation();
                PlayerMoveEvent e = new PlayerMoveEvent(a, from, from.clone().add(1, 0, 0));
                e.callEvent();
                ok(e.getTo().getX() == from.getX(), "players are held at the start");
            }
            g.start();
            for (Player p : List.of(a, b)) { // or they stay invulnerable
                var c = CookiesTest.nms(p);
                c.hasChangedDimension();
                var loaded = c.connection.getClass().getDeclaredMethod("markClientLoaded");
                loaded.setAccessible(true);
                loaded.invoke(c.connection);
            }
            ok(a.getAttribute(org.bukkit.attribute.Attribute.ATTACK_SPEED).getBaseValue() == 1024, id + " has no attack cooldown");
        });
    }
    private static void end(String id) {
        at(1, () -> ok(g.state == Game.State.ENDING, id + " has a winner"));
        at(5, () -> { g.close(); ok(Main.get().games.games.isEmpty() && a.getWorld() == Main.get().lobbyWorld, id + " is closed"); });
    }
    /** Something players can do with the item in their hand. */
    private static PlayerInteractEvent use(Player p, Material m) {
        int slot = p.getInventory().first(m);
        p.getInventory().setHeldItemSlot(slot);
        PlayerInteractEvent e = new PlayerInteractEvent(p, Action.RIGHT_CLICK_AIR, p.getInventory().getItem(slot), null, BlockFace.SELF, EquipmentSlot.HAND);
        e.callEvent();
        return e;
    }
    private static void hit(Player by, Player v) throws Exception { v.setNoDamageTicks(0); CookiesTest.nms(by).attack(CookiesTest.nms(v)); }
    private static void fall(Player p) { CookiesTest.step(p, g.at(p.getX() - g.ox, g.killY - 2, p.getZ())); }
    private static Block bed(int side) throws Exception { return (Block) CookiesTest.call(g, "bedBlock", side, 0); }
    private static int points(Player p) { return ((Versus) g).points(p); }
    private static int count(Player p, Material m) { return p.getInventory().all(m).values().stream().mapToInt(ItemStack::getAmount).sum(); }
    private static void clearLock() throws Exception { CookiesTest.set(g, "lockedUntil", 0L); }

    // ---- matches ----
    private static void mlg() {
        play("mlgrush");
        at(2, () -> {
            clearLock();
            Block ground = g.at(-13, 70, 2).getBlock();
            CookiesTest.place(a, new ItemStack(Material.SANDSTONE, 10), ground);
            mem = ground.getRelative(0, 1, 0);
            ok(((Block) mem).getType() == Material.SANDSTONE, "block placed");
            CookiesTest.mine(a, g.at(-13, 70, 0).getBlock());
            ok(!g.at(-13, 70, 0).getBlock().isEmpty(), "the base cannot be broken");
            CookiesTest.mine(a, bed(0));
            ok(bed(0).getType() == Material.RED_BED, "own bed is safe");
            b.teleport(g.at(0, 75, 0)); a.teleport(g.at(1, 75, 0));
            pushed.clear();
            a.getInventory().setHeldItemSlot(0);
            hit(a, b);
            ok(b.getHealth() == 20, "hits do no damage");
        });
        at(3, () -> { ok(pushed.containsKey(b), "but push: " + pushed.get(b)); fall(b); ok(b.getX() > g.ox && g.kills.get(a) == 1, "falling respawns at once and counts as a kill"); });
        at(1, () -> { a.teleport(bed(1).getLocation().add(0, 2, 0)); CookiesTest.mine(a, bed(1)); });
        at(3, () -> { ok(points(a) == 1, "enemy bed is a point"); ok(bed(1).getType() == Material.BLUE_BED && ((Block) mem).isEmpty(), "the map is restored"); ok(a.getX() < g.ox, "back at the start"); });
        for (int i = 0; i < 4; i++) at(4, () -> { clearLock(); a.teleport(bed(1).getLocation().add(0, 2, 0)); CookiesTest.mine(a, bed(1)); });
        at(3, () -> ok(points(a) == 5, "five points: " + points(a)));
        end("mlgrush");
    }
    private static void bedFight() {
        play("bedfight");
        at(2, () -> {
            ok(bed(0).getRelative(0, 1, 0).getType() == Material.OAK_PLANKS && bed(0).getRelative(0, 2, 0).getType() == Material.RED_WOOL, "bed is covered twice");
            PlayerMoveEvent e = new PlayerMoveEvent(a, a.getLocation(), a.getLocation().add(1, 0, 0));
            e.callEvent();
            ok(e.getTo().getBlockX() == a.getLocation().getBlockX(), "held for three seconds");
            clearLock();
            b.setNoDamageTicks(0);
            b.damage(100, a);
            ok(b.getGameMode() == GameMode.SPECTATOR && points(a) == 0, "death with a bed is no point");
        });
        at(65, () -> {
            ok(b.getGameMode() == GameMode.SURVIVAL && b.getInventory().contains(Material.STONE_SWORD), "back after three seconds");
            Block cover = bed(1).getRelative(0, 2, 0);
            a.teleport(cover.getLocation().add(.5, 1, .5));
            CookiesTest.mine(a, cover);
            ok(cover.isEmpty(), "cover can be broken");
            CookiesTest.mine(a, bed(1));
            ok(bed(1).isEmpty() && points(a) == 0, "bed gone, no point yet");
            b.setNoDamageTicks(0);
            b.damage(100, a);
            ok(points(a) == 1 && bed(1).getType() == Material.BLUE_BED && bed(1).getRelative(0, 2, 0).getType() == Material.BLUE_WOOL, "last kill scores and starts a new round");
        });
        for (int i = 0; i < 2; i++) at(4, () -> { clearLock(); CookiesTest.mine(b, bed(0)); fall(a); });
        at(2, () -> { ok(points(b) == 2, "falling without a bed scores for the other: " + points(b)); clearLock(); CookiesTest.mine(b, bed(0)); fall(a); });
        end("bedfight");
    }
    private static void fireball() {
        play("fireball");
        at(2, () -> {
            clearLock();
            int n = count(a, Material.FIRE_CHARGE);
            Location l = a.getLocation();
            l.setPitch(90);
            a.teleport(l);
            pushed.clear();
            a.setNoDamageTicks(0);
            use(a, Material.FIRE_CHARGE);
            ok(count(a, Material.FIRE_CHARGE) == n - 1, "fireball thrown");
        });
        at(8, () -> {
            ok(pushed.get(a) != null && pushed.get(a).getY() > .8, "fireball jump: " + pushed.get(a));
            ok(a.getHealth() > 14, "it hurts little: " + a.getHealth());
            a.teleport(g.at(-22.5, 80, .5));
            Block cover = bed(1).getRelative(0, 2, 0);
            g.w.createExplosion(cover.getLocation().add(.5, 1.5, .5), 2.2f, false, true, a);
            ok(cover.isEmpty() && bed(1).getType() == Material.BLUE_BED && !g.at(20, 70, 0).getBlock().isEmpty(), "explosions open the cover but spare bed and base");
            CookiesTest.place(a, new ItemStack(Material.TNT, 1), g.at(-19, 70, 3).getBlock());
            ok(!g.w.getNearbyEntitiesByType(TNTPrimed.class, g.at(-19, 71, 3), 3).isEmpty(), "TNT is lit when placed");
        });
        at(1, () -> { for (int i = 0; i < 3; i++) { clearLock(); CookiesTest.mine(a, bed(1)); fall(b); } });
        end("fireball");
    }
    private static void knock() {
        play("knockffa");
        at(2, () -> {
            pushed.clear();
            hit(a, b);
            a.getInventory().setHeldItemSlot(0);
        });
        at(3, () -> {
            ok(!pushed.containsKey(b), "no fighting on the safe platform");
            a.teleport(g.at(.5, 71, 9.5)); b.teleport(g.at(1.5, 71, 9.5));
            hit(a, b);
            ok(b.getHealth() == 20, "no damage below either");
        });
        at(3, () -> {
            ok(pushed.containsKey(b), "but a push: " + pushed.get(b));
            pushed.clear();
            b.teleport(g.at(6, 71, 9.5)); // at 5.5 a tick ends just in front of the player, and Minecraft lets such a hook pass through
            Location l = a.getLocation(); l.setYaw(-90); l.setPitch(5); a.teleport(l);
            b.setNoDamageTicks(0);
            a.getInventory().setHeldItemSlot(a.getInventory().first(Material.FISHING_ROD)); // or the hook disappears
            a.launchProjectile(FishHook.class, new org.bukkit.util.Vector(1.2, .05, 0));
        });
        at(12, () -> {
            ok(pushed.containsKey(b) && pushed.get(b).getX() > 0, "fishing rod pushes away: " + pushed.get(b));
            fall(b);
            ok(g.kills.getOrDefault(a, 0) == 1 && b.getY() > 84, "fall counts for the last to hit");
            ok(count(a, Material.ENDER_PEARL) == 2, "a kill gives a pearl");
            CookiesTest.place(a, new ItemStack(Material.SANDSTONE, 10), g.at(-9, 70, -9).getBlock());
            mem = g.at(-9, 71, -9).getBlock();
            ok(((Block) mem).getType() == Material.SANDSTONE, "block placed");
        });
        at(70, () -> ok(((Block) mem).getType() == Material.RED_SANDSTONE, "block turns red"));
        at(40, () -> { ok(((Block) mem).isEmpty(), "and vanishes"); g.time = 10 * 60; });
        at(25, () -> ok(g.state == Game.State.ENDING, "time is up"));
        end("knockffa");
    }
    private static void soup() {
        play("soup");
        at(2, () -> {
            ok(count(a, Material.MUSHROOM_STEW) == 25, "stews: " + count(a, Material.MUSHROOM_STEW));
            a.setHealth(5);
            use(a, Material.MUSHROOM_STEW);
            ok(a.getHealth() == 12 && count(a, Material.MUSHROOM_STEW) == 24, "stew heals at once: " + a.getHealth());
            CookiesTest.<Map<Player, SoupFfa.Kit>>get(g, "chosen").put(b, SoupFfa.Kit.KANGAROO);
            ok(use(a, Material.NETHER_STAR).useItemInHand() == Event.Result.DENY && a.getOpenInventory().getTopInventory().getHolder() instanceof Menu, "kit menu opens");
            a.closeInventory();
            b.setNoDamageTicks(0);
            b.damage(100, a);
            ok(count(a, Material.MUSHROOM_STEW) == 25 && g.kills.get(a) == 1, "a kill refills the stews");
            ok(b.getInventory().contains(Material.FIREWORK_ROCKET), "new kit in the next life");
            pushed.clear();
            use(b, Material.FIREWORK_ROCKET);
        });
        at(3, () -> { ok(pushed.containsKey(b) && b.hasCooldown(Material.FIREWORK_ROCKET), "leap: " + pushed.get(b)); g.kills.put(a, 19); b.setNoDamageTicks(0); b.damage(100, a); });
        end("soup");
    }
    private static void survival() {
        play("survivalgames");
        at(2, () -> {
            int full = 0;
            List<int[]> chests = CookiesTest.get(g, "chests");
            for (int[] c : chests) if (g.at(c[0], c[1], c[2]).getBlock().getState() instanceof Chest s && !s.getBlockInventory().isEmpty()) full++;
            ok(full == chests.size(), full + " of " + chests.size() + " chests are filled");
            b.setNoDamageTicks(0);
            b.damage(5, a);
            ok(b.getHealth() == 20, "no PvP at first");
            g.time = g.type.opt("graceSeconds");
        });
        at(25, () -> {
            b.setNoDamageTicks(0);
            b.damage(5, a);
            ok(b.getHealth() < 20, "then PvP is on");
            CookiesTest.mine(a, g.at(20, 70, 20).getBlock());
            g.time = g.type.opt("shrinkSeconds");
            mem = g.border;
        });
        at(60, () -> {
            ok(g.border < (double) mem, "border closes: " + g.border);
            b.getInventory().addItem(new ItemStack(Material.DIAMOND));
            b.setNoDamageTicks(0);
            b.damage(100, a);
            ok(g.w.getNearbyEntitiesByType(Item.class, b.getLocation(), 6).stream().anyMatch(i -> i.getItemStack().getType() == Material.DIAMOND), "the loser's items drop");
        });
        end("survivalgames");
    }
}
