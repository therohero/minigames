package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.util.*;

/**
 * A SkyWars map from a structure file in plugins/Minigames/skywars, centred on the arena.
 * A structure void marks where a player starts; the chests, barrels and ores follow from the distance to those and to the middle.
 */
final class SkyMap {
    private static final int BOTTOM = 44, START = 13, MIDDLE = 14;
    record Part(int x, int y, int z, BlockData data) {}
    /** island: the start island (seat), or -1. */
    record Box(int x, int y, int z, int tier, int island) {}
    record Spot(int x, int y, int z) {}

    final String name;
    final List<Part> parts = new ArrayList<>();
    final List<Spot> seats = new ArrayList<>();
    final List<Box> boxes = new ArrayList<>();
    /** Rock that is covered on all sides, where ores can hide: one list per start island, then between, then middle. */
    final List<List<Spot>> rock = new ArrayList<>();
    /** Open ground in the middle where the lootdrop can land. */
    final List<Spot> drops = new ArrayList<>();
    final int radius, height;
    /** Whether the builder already placed ores of this kind. */
    final boolean diamonds, iron;

    private static List<SkyMap> all;
    private static SkyMap last;
    /** A random map with a start for at least this many players, or null if there is none. */
    static SkyMap random(int players) {
        if (all == null) {
            all = new ArrayList<>();
            File[] files = new File(Main.get().getDataFolder(), "skywars").listFiles((d, n) -> n.endsWith(".nbt"));
            if (files != null) for (File f : files) {
                try {
                    SkyMap m = new SkyMap(f);
                    if (m.seats.size() < 2) throw new IllegalArgumentException("it needs a structure void at every start, at least 2");
                    if (m.drops.isEmpty()) throw new IllegalArgumentException("it has no chest or open ground in the middle");
                    all.add(m);
                } catch (Exception e) { Main.get().getLogger().warning("SkyWars map " + f.getName() + " not loaded: " + e.getMessage()); }
            }
        }
        List<SkyMap> fit = all.stream().filter(m -> m.seats.size() >= players).toList();
        if (fit.isEmpty()) return null;
        SkyMap m;
        do m = fit.get(U.RND.nextInt(fit.size())); while (m == last && fit.size() > 1); // not the same map twice in a row
        return last = m;
    }

    private SkyMap(File f) throws java.io.IOException {
        String n = f.getName().replace(".nbt", "").replace('_', ' ');
        name = n.substring(0, 1).toUpperCase() + n.substring(1);
        var s = Bukkit.getStructureManager().loadStructure(f);
        BlockVector size = s.getSize();
        int cx = size.getBlockX() / 2, cz = size.getBlockZ() / 2;
        radius = Math.max(cx, cz) + 8;
        height = BOTTOM + size.getBlockY();
        for (var b : s.getPalettes().getFirst().getBlocks()) {
            int x = b.getX() - cx, y = b.getY() + BOTTOM, z = b.getZ() - cz;
            BlockData d = b.getBlockData();
            if (d.getMaterial() == Material.STRUCTURE_VOID) { seats.add(new Spot(x, y, z)); continue; }
            if (d.getMaterial().isAir()) continue;
            if (d instanceof Leaves l) l.setPersistent(true); // or trees without a trunk would decay
            parts.add(new Part(x, y, z, d));
        }
        seats.sort(Comparator.comparingDouble(p -> Math.atan2(p.z, p.x))); // neighbours next to each other
        for (int i = 0; i < seats.size() + 2; i++) rock.add(new ArrayList<>());

        diamonds = parts.stream().anyMatch(p -> p.data.getMaterial() == Material.DIAMOND_ORE);
        iron = parts.stream().anyMatch(p -> p.data.getMaterial() == Material.IRON_ORE);

        Set<Spot> solid = new HashSet<>();
        Map<Long, Integer> top = new HashMap<>();
        for (Part p : parts) {
            if (p.data.getMaterial().isOccluding()) solid.add(new Spot(p.x, p.y, p.z));
            top.merge(column(p.x, p.z), p.y, Math::max);
        }
        int floor = Integer.MAX_VALUE;
        for (Part p : parts) {
            int area = area(p.x, p.z);
            Material m = p.data.getMaterial();
            if (m == Material.CHEST || m == Material.BARREL) {
                int tier = area < seats.size() ? 1 : area - seats.size() + 2;
                boxes.add(new Box(p.x, p.y, p.z, tier, tier == 1 ? area : -1));
                if (tier == 3) floor = Math.min(floor, p.y - 1);
            } else if (m.isOccluding() && Tag.MINEABLE_PICKAXE.isTagged(m) && covered(solid, p)) rock.get(area).add(new Spot(p.x, p.y, p.z));
        }
        for (Part p : parts)
            if (p.x * p.x + p.z * p.z <= 100 && Math.abs(p.y - floor) <= 2 && top.get(column(p.x, p.z)) == p.y && p.data.getMaterial().isOccluding()) drops.add(new Spot(p.x, p.y, p.z));
    }
    private static long column(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }
    private static boolean covered(Set<Spot> solid, Part p) {
        for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) if (!solid.contains(new Spot(p.x + d[0], p.y + d[1], p.z + d[2]))) return false;
        return true;
    }
    /** Index into rock: the start island this belongs to, or between, or middle. */
    private int area(int x, int z) {
        int near = 0;
        double best = START + 1;
        for (int i = 0; i < seats.size(); i++) {
            double d = Math.hypot(x - seats.get(i).x, z - seats.get(i).z);
            if (d < best) { best = d; near = i; }
        }
        if (best <= START) return near;
        return Math.max(Math.abs(x), Math.abs(z)) <= MIDDLE ? seats.size() + 1 : seats.size();
    }
}
