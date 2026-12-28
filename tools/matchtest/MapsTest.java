package dev.minigames;

import org.bukkit.Bukkit;

import java.io.PrintWriter;
import java.util.*;

/** Loads every built-in SkyWars map in the real plugin and checks starts and chests; see run.sh. */
class MapsTest {
    @SuppressWarnings("unchecked") static void run() throws Exception {
        int good = 0, bad = 0;
        try (PrintWriter log = new PrintWriter(System.getenv("OUT") + "/maps.txt")) {
            long start = System.nanoTime();
            SkyMap.random(2);
            log.println("loading took " + (System.nanoTime() - start) / 1_000_000 + " ms");
            var f = SkyMap.class.getDeclaredField("all");
            f.setAccessible(true);
            var all = (List<SkyMap>) f.get(null);
            boolean seven = all.size() == 7;
            log.println((seven ? "ok   " : "FAIL ") + all.size() + " maps loaded");
            if (seven) good++; else bad++;
            for (SkyMap m : all) {
                Set<SkyMap.Spot> solid = new HashSet<>();
                for (var p : m.parts) if (p.data().getMaterial().isSolid()) solid.add(new SkyMap.Spot(p.x(), p.y(), p.z()));
                long blocked = m.seats.stream().filter(s -> solid.contains(s) || solid.contains(new SkyMap.Spot(s.x(), s.y() + 1, s.z())) || !solid.contains(new SkyMap.Spot(s.x(), s.y() - 1, s.z()))).count();
                boolean chests = true;
                for (int i = 0; i < m.seats.size(); i++) { int seat = i; chests &= m.boxes.stream().filter(b -> b.island() == seat).count() == 3; }
                boolean ok = m.seats.size() == 8 && blocked == 0 && chests && !m.drops.isEmpty();
                if (ok) good++; else bad++;
                log.println((ok ? "ok   " : "FAIL ") + m.name + ": " + m.parts.size() + " blocks, " + m.seats.size() + " starts, " + blocked + " blocked, " + m.boxes.size() + " chests, three per start " + chests + ", " + m.drops.size() + " lootdrop spots");
            }
            log.println("RESULT good " + good + " bad " + bad);
        }
        Bukkit.shutdown();
    }
}
