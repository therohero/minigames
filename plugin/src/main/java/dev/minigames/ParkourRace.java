package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.*;

/** Two identical random courses side by side. First to the end wins. */
final class ParkourRace extends Versus {
    private static final int F = 85, LANE = 9, START = -152;
    /** One landing spot; half is 0 for a single block and 1 or 2 for a 3x3 checkpoint or 5x5 platform. */
    private record Step(int x, int y, int z, int half) {}
    private final List<Step> steps = new ArrayList<>();
    private final Map<Player, Integer> reached = new HashMap<>(), checkpoint = new HashMap<>();

    ParkourRace(GameType t) {
        super(t);
        frozenStart = true;
        radius = 160;
        killY = F - 12;
        steps.add(new Step(0, F, START, 2));
        int x = 0, y = F, edge = START + 2;
        for (int i = 1; edge < 146; i++) {
            int half = i % 6 == 0 ? 1 : 0, up = U.RND.nextInt(3) - 1;
            if (y + up > F + 5 || y + up < F - 5) up = 0;
            int gap = up > 0 ? 3 : 3 + U.RND.nextInt(2);
            int z = edge + gap + half;
            x = Math.clamp(x + U.RND.nextInt(3) - 1, -4, 4);
            y += up;
            steps.add(new Step(x, y, z, half));
            edge = z + half;
        }
        steps.add(new Step(x, y, edge + 5, 2));
    }
    private int lane(int side) { return side == 0 ? -LANE : LANE; }
    private Location on(int side, Step s) {
        Location l = at(lane(side) + s.x + .5, s.y + 1, s.z + .5);
        l.setYaw(0); // the course runs towards positive z
        return l;
    }
    @Override void build(Build b) {
        Scene d = new Scene(b);
        for (int side = 0; side < 2; side++) for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            int x = lane(side) + s.x;
            Material m = i == steps.size() - 1 ? Material.GOLD_BLOCK : s.half > 0 ? Material.EMERALD_BLOCK : side == 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE;
            b.box(x - s.half, s.y, s.z - s.half, x + s.half, s.y, s.z + s.half, m);
            under(d, s, x, side, i);
        }
        for (int i = 0; START - 2 + i * 11 <= radius; i++) { // rocks and clouds beside and below the course, too low to land on
            d.islet((i % 2 == 0 ? -1 : 1) * (28 + Scene.r(10)), F - 16 + Scene.r(14), START - 2 + i * 11, 3.5 + U.RND.nextDouble() * 3, i % 4 < 2 ? Scene.Theme.CHERRY : Scene.Theme.MEADOW);
            d.cloud(Scene.r(50) - 25, F - 24 - Scene.r(6), START - 2 + i * 11);
        }
        d.done();
    }
    /** Decoration that hangs below a step or stands behind the ends, so it changes no jump. */
    private void under(Scene d, Step s, int x, int side, int i) {
        Material c = side == 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE, glass = side == 0 ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS;
        if (s.half == 0) { d.set(x, s.y - 1, s.z, i % 2 == 0 ? glass : Material.QUARTZ_BLOCK); if (i % 2 == 0) d.chain(x, s.y - 1, s.z, 1 + i % 3, Material.LANTERN); return; }
        for (int q = 1; q <= s.half + 1; q++) d.box(x - s.half + q - 1, s.y - q, s.z - s.half + q - 1, x + s.half - q + 1, s.y - q, s.z + s.half - q + 1, q == 1 ? Material.SMOOTH_QUARTZ : c);
        d.chain(x, s.y - s.half - 1, s.z, 2, Material.LANTERN);
        if (s.half < 2) return;
        boolean end = i > 0;
        int z = s.z + (end ? 3 : -3); // a gate behind the start and behind the finish
        for (int a = -3; a <= 3; a++) for (int q = -1; q <= 6; q++) {
            if (Math.abs(a) == 3) d.set(x + a, s.y + q, z, q == 6 ? Material.SEA_LANTERN : Material.QUARTZ_PILLAR);
            else if (q > 4) d.set(x + a, s.y + q, z, end ? ((a + q & 1) == 0 ? Material.BLACK_CONCRETE : Material.WHITE_CONCRETE) : c);
        }
    }
    @Override Location spawn(int s) { return on(s % 2, steps.getFirst()); }
    @Override Location home(Player p) { return on(seat.get(p) % 2, steps.get(checkpoint.getOrDefault(p, 0))); }
    @Override void onTick() {
        for (Player p : List.copyOf(alive)) {
            if (!((Entity) p).isOnGround()) continue;
            Location l = p.getLocation();
            double x = l.getX() - ox - lane(seat.get(p) % 2) - .5, z = l.getZ() - .5;
            for (int i = reached.getOrDefault(p, 0) + 1; i < steps.size(); i++) {
                Step s = steps.get(i);
                if (Math.abs(x - s.x) > s.half + .8 || Math.abs(z - s.z) > s.half + .8 || Math.abs(l.getY() - s.y - 1) > .1) continue;
                reached.put(p, i);
                if (i == steps.size() - 1) { win(List.of(p)); return; }
                if (s.half > 0) { checkpoint.put(p, i); U.sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f); p.sendActionBar(U.t("<green>Checkpoint!")); }
                break;
            }
        }
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        for (Player o : players) l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <green>" + reached.getOrDefault(o, 0) * 100 / (steps.size() - 1) + "%");
        return l;
    }
}
