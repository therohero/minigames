package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** A colour is called out; every other floor block vanishes when time runs out. The floor changes pattern and each round is faster. */
final class BlockParty extends Game {
    /** Floor patterns. Tiled ones colour every shape at random, banded ones repeat a few colours in order. */
    enum Form {
        SQUARES(false), DIAMONDS(false), TRIANGLES(false), HEXAGONS(false), BLOBS(false), CIRCLES(false),
        STRIPES(true), DIAGONALS(true), ZIGZAG(true), RINGS(true), FRAMES(true), PIE(true), SPIRAL(true);
        final boolean banded;
        Form(boolean banded) { this.banded = banded; }
    }
    private static final int F = 70, HALF = 24, SIZE = HALF * 2, BANDS = 6;
    private static final int FIRST = 120, FASTEST = 24; // ticks to find the colour
    private static final double SPEEDUP = .9;
    private static final int REACT = 8, TICKS_PER_BLOCK = 4; // reaction time and sprinting speed, to keep rounds possible
    private static final String[] COLORS = {"RED", "BLUE", "LIME", "YELLOW", "PINK", "ORANGE", "CYAN", "PURPLE", "WHITE", "BLACK"};
    private final List<Material> colors = new ArrayList<>();
    private final Material[][] floor = new Material[SIZE][SIZE];
    private Form form;
    private Material target;
    private String targetName;
    private int timer, limit = FIRST, phase, round; // timer and limit in ticks; phase 0 dance, 1 find, 2 dropped

    BlockParty(GameType t) {
        super(t);
        for (String c : COLORS) colors.add(Material.valueOf(c + "_CONCRETE"));
        fallDamage = false; pvp = false; radius = HALF + 3; killY = F - 10;
    }
    @Override void build(Build b) {
        shuffle();
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) b.set(x - HALF, F, z - HALF, floor[x][z]);
        club(b);
    }
    /** A dance hall around the floor: stands, speakers, a DJ on stage and light beams. All of it is outside the border. */
    private void club(Build b) {
        Scene s = new Scene(b);
        Material[] glow = {Material.PEARLESCENT_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.OCHRE_FROGLIGHT, Material.SEA_LANTERN};
        String[] neon = {"MAGENTA", "CYAN", "LIME", "YELLOW", "PINK", "LIGHT_BLUE"};
        int in = radius + 1;
        for (int k = 0; k < 12; k++) for (int side = 0; side < 4; side++) for (int a = -in - k; a <= in + k; a++) { // rising stands
            int d = in + k, x = side < 2 ? a : side == 2 ? d : -d, z = side >= 2 ? a : side == 0 ? d : -d, y = F - 1 + k / 2;
            s.set(x, y - 1, z, Material.BLACK_CONCRETE);
            s.set(x, y, z, k == 0 ? (Math.floorMod(a, 4) == 0 ? glow[side] : Material.POLISHED_BLACKSTONE) : k % 2 == 0 ? (Math.floorMod(a, 6) == 0 ? Material.valueOf(neon[Math.floorMod(a / 6 + k, 6)] + "_CONCRETE") : Material.POLISHED_DEEPSLATE) : Material.GRAY_CONCRETE);
            if (k == 0 && Math.floorMod(a, 4) != 0) s.set(x, y + 1, z, Material.TINTED_GLASS);
            if (k % 4 == 2 && Math.floorMod(a, 3) != 0 && Math.abs(a) > 8) s.stairs(x, y + 1, z, Material.CRIMSON_STAIRS, side == 0 ? org.bukkit.block.BlockFace.SOUTH : side == 1 ? org.bukkit.block.BlockFace.NORTH : side == 2 ? org.bukkit.block.BlockFace.EAST : org.bukkit.block.BlockFace.WEST, false);
            if (k == 11 && Math.floorMod(a, 7) == 0) { int c = Math.floorMod(a / 7 + side, 6); s.box(x, y + 1, z, x, y + 9, z, Material.valueOf(neon[c] + "_STAINED_GLASS")); s.set(x, y + 10, z, glow[c % 4]); s.set(x, y + 1, z, Material.POLISHED_BLACKSTONE); }
        }
        // the stage
        s.box(-9, F - 1, -in - 9, 9, F + 1, -in - 2, Material.BLACK_CONCRETE);
        for (int x = -9; x <= 9; x++) { s.set(x, F + 1, -in - 2, x % 3 == 0 ? Material.PEARLESCENT_FROGLIGHT : Material.POLISHED_BLACKSTONE); for (int z = 3; z <= 9; z++) s.set(x, F + 1, -in - z, (x + z & 1) == 0 ? Material.POLISHED_BLACKSTONE : Material.PURPLE_CONCRETE); }
        for (int x = -3; x <= 3; x++) { s.set(x, F + 2, -in - 4, x % 2 == 0 ? Material.NOTE_BLOCK : Material.POLISHED_DEEPSLATE); if (Math.abs(x) == 2) s.set(x, F + 3, -in - 4, Material.JUKEBOX); }
        for (int side = -1; side <= 1; side += 2) { // towers of speakers
            for (int q = 0; q < 6; q++) for (int x = 6; x <= 8; x++) s.set(side * x, F + 2 + q, -in - 4, x == 7 && q % 3 != 2 ? Material.COAL_BLOCK : Material.GRAY_CONCRETE);
            s.box(side * 9, F + 2, -in - 8, side * 9, F + 10, -in - 8, Material.IRON_BARS);
        }
        for (int x = -9; x <= 9; x++) for (int q = 2; q <= 10; q++) { double d = Math.hypot(x, q - 6); s.set(x, F + q, -in - 9, d < 1.5 ? Material.OCHRE_FROGLIGHT : d < 3 ? Material.MAGENTA_CONCRETE : d < 4.2 ? Material.PURPLE_CONCRETE : (x + q) % 4 == 0 ? Material.BLUE_CONCRETE : Material.BLACK_CONCRETE); }
        for (int x = -9; x <= 9; x++) s.set(x, F + 11, -in - 8, Material.IRON_BARS);
        for (int x = -8; x <= 8; x += 4) s.set(x, F + 10, -in - 8, glow[Math.floorMod(x / 4, 4)]);
        s.done();
    }

    /** Draws a new floor, never with the same pattern twice in a row. */
    private void shuffle() {
        Form old = form;
        do form = Form.values()[U.RND.nextInt(Form.values().length)]; while (form == old);
        Collections.shuffle(colors);
        boolean flip = U.RND.nextBoolean();
        int[][] seeds = new int[70][];
        for (int i = 0; i < seeds.length; i++) seeds[i] = new int[]{U.RND.nextInt(SIZE), U.RND.nextInt(SIZE)};
        Map<Integer, Material> tiles = new HashMap<>();
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
            int shape = shape(form, flip ? z : x, flip ? x : z, seeds);
            floor[x][z] = form.banded ? colors.get(Math.floorMod(shape, BANDS))
                    : tiles.computeIfAbsent(shape, k -> colors.get(U.RND.nextInt(colors.size())));
        }
    }

    /** Number of the shape this floor block belongs to. */
    private static int shape(Form f, int x, int z, int[][] seeds) {
        double cx = x - HALF + .5, cz = z - HALF + .5, r = Math.hypot(cx, cz), turn = Math.atan2(cz, cx) / (2 * Math.PI) + .5;
        return switch (f) {
            case SQUARES -> x / 3 * 100 + z / 3;
            case DIAMONDS -> (x + z) / 6 * 100 + (x - z + SIZE) / 6;
            case TRIANGLES -> (x / 6 * 100 + z / 6) * 2 + (x % 6 > z % 6 ? 1 : 0);
            case HEXAGONS -> hexagon(x, z);
            case BLOBS -> {
                int best = 0;
                for (int i = 1; i < seeds.length; i++)
                    if (Math.hypot(x - seeds[i][0], z - seeds[i][1]) < Math.hypot(x - seeds[best][0], z - seeds[best][1])) best = i;
                yield best;
            }
            case CIRCLES -> Math.hypot(x % 8 - 3.5, z % 8 - 3.5) < 3.7 ? x / 8 * 100 + z / 8 : -1; // -1 is the background
            case STRIPES -> x / 3;
            case DIAGONALS -> (x + z) / 4;
            case ZIGZAG -> (x + Math.abs(z % 12 - 6)) / 3;
            case RINGS -> (int) (r / 3);
            case FRAMES -> (int) (Math.max(Math.abs(cx), Math.abs(cz)) / 3);
            case PIE -> (int) (turn * BANDS * 2);
            case SPIRAL -> (int) Math.floor(r / 3 + turn * BANDS);
        };
    }

    /** Nearest centre of a grid whose odd rows are shifted by half a cell. */
    private static int hexagon(int x, int z) {
        int best = 0;
        double dist = Double.MAX_VALUE;
        for (int row = z / 5 - 1; row <= z / 5 + 1; row++) for (int col = x / 6 - 1; col <= x / 6 + 1; col++) {
            double d = Math.hypot(x - col * 6 - ((row & 1) == 0 ? 0 : 3), z - row * 5);
            if (d < dist) { dist = d; best = (row + 1) * 100 + col + 1; }
        }
        return best;
    }

    private void paint(Material only) {
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
            Material m = floor[x][z];
            w.getBlockAt(ox + x - HALF, F, z - HALF).setType(only == null || m == only ? m : Material.AIR, false);
        }
    }

    /** For each colour on the floor, how far the worst placed player is from it. */
    private Map<Material, Double> distances() {
        Map<Material, Double> worst = new EnumMap<>(Material.class);
        for (Material[] row : floor) for (Material m : row) worst.put(m, 0.0);
        for (Player p : alive) {
            double px = p.getX() - ox + HALF - .5, pz = p.getZ() + HALF - .5;
            Map<Material, Double> near = new EnumMap<>(Material.class);
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) near.merge(floor[x][z], Math.hypot(x - px, z - pz), Math::min);
            near.forEach((m, d) -> worst.merge(m, d, Math::max));
        }
        return worst;
    }

    /** Calls a colour everyone can reach in time. If there is none, the closest one gets the time it needs. */
    private void call() {
        round++;
        limit = Math.max(FASTEST, (int) (FIRST * Math.pow(SPEEDUP, round - 1)));
        Map<Material, Double> far = distances();
        List<Material> ok = far.keySet().stream().filter(m -> need(far.get(m)) <= limit).toList();
        target = ok.isEmpty() ? Collections.min(far.keySet(), Comparator.comparing(far::get)) : ok.get(U.RND.nextInt(ok.size()));
        limit = Math.max(limit, need(far.get(target)));
        targetName = target.name().replace("_CONCRETE", "");
        for (Player p : alive) {
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(target));
            U.title(p, "<white><bold>" + targetName, "", Math.min(900, limit * 40));
        }
        timer = limit;
        phase = 1;
    }
    private static int need(double blocks) { return REACT + (int) Math.ceil(blocks * TICKS_PER_BLOCK); }

    @Override Location spawn(int s) { return ring(s, max, 9, F + 1); }
    @Override void onStart() { timer = 60; phase = 0; }
    @Override void onTick() {
        if (phase == 1) {
            int left = (timer * 10 + limit - 1) / limit, before = ((timer + 1) * 10 + limit - 1) / limit;
            if (left != before || timer == limit) for (Player p : alive) {
                p.sendActionBar(U.t("<white><bold>" + targetName + "  <yellow>" + "■".repeat(left)));
                if (left % 2 == 0) U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 2f - left * .08f); // same beats in less time: speeds up
            }
        }
        if (timer-- > 0) return;
        switch (phase) {
            case 0 -> call();
            case 1 -> { paint(target); timer = Math.max(30, 50 - round * 2); phase = 2; }
            default -> {
                shuffle(); paint(null);
                timer = Math.max(16, 50 - round * 3) + U.RND.nextInt(16);
                phase = 0;
                alive.forEach(p -> p.getInventory().clear());
            }
        }
    }
    @Override List<String> lines(Player p) {
        return List.of("<white>Alive: <green>" + alive.size(), "<white>Round: <yellow>" + round, "<white>Time: <yellow>" + String.format(Locale.ROOT, "%.1fs", limit / 20.0));
    }
}
