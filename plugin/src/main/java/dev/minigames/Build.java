package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Records blocks relative to an arena centre, then places them a few milliseconds per tick so building never freezes the server. */
final class Build {
    private static final long BUDGET_NANOS = 9_000_000L;
    private record Op(int x, int y, int z, BlockData data) {}
    private final List<Op> ops = new ArrayList<>();
    private final Map<Material, BlockData> cache = new EnumMap<>(Material.class);

    void set(int x, int y, int z, BlockData d) { ops.add(new Op(x, y, z, d)); }
    void set(int x, int y, int z, Material m) { set(x, y, z, cache.computeIfAbsent(m, Material::createBlockData)); }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, m);
    }

    void disc(int cx, int y, int cz, double r, Material... mats) {
        int ri = (int) Math.ceil(r);
        for (int x = -ri; x <= ri; x++)
            for (int z = -ri; z <= ri; z++)
                if (x * x + z * z <= r * r) set(cx + x, y, cz + z, mats[mats.length == 1 ? 0 : U.RND.nextInt(mats.length)]);
    }

    /** Floating island: a top disc with a tapering underside. */
    void island(int cx, int topY, int cz, double r, int depth, Material top, Material fill, Material core) {
        disc(cx, topY, cz, r, top);
        for (int d = 1; d <= depth; d++) disc(cx, topY - d, cz, r * Math.sqrt(1 - (double) d / (depth + 1)), d < 3 ? fill : core);
    }

    void tree(int x, int y, int z, Material log, Material leaves) {
        for (int dy = 3; dy <= 5; dy++) disc(x, y + dy, z, dy == 5 ? 1 : 2.3, leaves);
        box(x, y, z, x, y + 4, z, log);
    }

    void run(World w, int ox, int radius, Runnable done) {
        List<CompletableFuture<?>> loads = new ArrayList<>();
        for (int cx = (ox - radius) >> 4; cx <= (ox + radius) >> 4; cx++)
            for (int cz = -radius >> 4; cz <= radius >> 4; cz++)
                loads.add(w.getChunkAtAsync(cx, cz).thenAccept(c -> c.addPluginChunkTicket(Main.get())));
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).thenRun(() -> new BukkitRunnable() {
            int i = 0;
            @Override public void run() {
                long end = System.nanoTime() + BUDGET_NANOS;
                while (i < ops.size()) {
                    Op o = ops.get(i++);
                    w.getBlockAt(ox + o.x, o.y, o.z).setBlockData(o.data, false);
                    if ((i & 63) == 0 && System.nanoTime() > end) return;
                }
                cancel();
                done.run();
            }
        }.runTaskTimer(Main.get(), 1, 1));
    }

    static void release(World w, int ox, int radius) {
        for (int cx = (ox - radius) >> 4; cx <= (ox + radius) >> 4; cx++)
            for (int cz = -radius >> 4; cz <= radius >> 4; cz++) w.removePluginChunkTicket(cx, cz, Main.get());
    }
}
