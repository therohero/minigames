package dev.minigames;

import org.bukkit.Bukkit;

import java.io.PrintWriter;
import java.util.*;

/** Checks how SkyWars chooses a map, then loads every built-in one in the real plugin and checks starts and chests; see run.sh. */
class MapsTest {
    private static PrintWriter log;
    private static int good, bad;
    private static void ok(boolean b, String s) { if (b) good++; else bad++; log.println((b ? "ok   " : "FAIL ") + s); log.flush(); }

    @SuppressWarnings("unchecked") static void run() throws Exception {
        log = new PrintWriter(System.getenv("OUT") + "/maps.txt");
        var f = SkyMap.class.getDeclaredField("loaded");
        f.setAccessible(true);
        SkyMap first = SkyMap.random(2);
        ok(((Map<String, SkyMap>) f.get(null)).size() == 1, "the first match loads only its own map, " + first.name);
        ok(SkyMap.names().size() == 7, SkyMap.names().size() + " maps to choose from");
        next(List.copyOf(SkyMap.names()), 0);
    }
    /** One map every second, so that the server is not blocked for long. */
    private static void next(List<String> names, int i) {
        Bukkit.getScheduler().runTaskLater(Main.get(), () -> {
            try { if (i < names.size()) { check(names.get(i)); next(names, i + 1); return; } choose(); }
            catch (Throwable e) { ok(false, "threw " + e); e.printStackTrace(log); }
            log.println("RESULT good " + good + " bad " + bad);
            log.close();
            Bukkit.shutdown();
        }, 20);
    }
    private static void check(String name) {
        long start = System.nanoTime();
        SkyMap m = SkyMap.load(name);
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (m == null) { ok(false, name + " did not load"); return; }
        Set<SkyMap.Spot> solid = new HashSet<>();
        for (var p : m.parts) if (p.data().getMaterial().isSolid()) solid.add(new SkyMap.Spot(p.x(), p.y(), p.z()));
        long blocked = m.seats.stream().filter(s -> solid.contains(s) || solid.contains(new SkyMap.Spot(s.x(), s.y() + 1, s.z())) || !solid.contains(new SkyMap.Spot(s.x(), s.y() - 1, s.z()))).count();
        boolean chests = true;
        for (int i = 0; i < m.seats.size(); i++) { int seat = i; chests &= m.boxes.stream().filter(b -> b.island() == seat).count() == 3; }
        ok(m.seats.size() == 8 && blocked == 0 && chests && !m.drops.isEmpty(), m.name + " in " + ms + " ms: " + m.parts.size() + " blocks, " + m.seats.size() + " starts, " + blocked + " blocked, " + m.boxes.size() + " chests, three per start " + chests + ", " + m.drops.size() + " lootdrop spots");
    }
    private static void choose() {
        SkyMap before = null;
        Set<SkyMap> seen = new HashSet<>();
        boolean repeated = false;
        for (int i = 0; i < 200; i++) { SkyMap m = SkyMap.random(8); repeated |= m == before; seen.add(before = m); }
        ok(!repeated && seen.size() == 7, "every map comes up, none twice in a row");
        ok(SkyMap.random(9) == null, "no map for nine players");
        ok(SkyMap.load("missing") == null && SkyMap.names().size() == 7, "a missing map is skipped");
    }
}
