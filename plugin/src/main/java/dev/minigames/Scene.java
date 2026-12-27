package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.*;

import java.util.*;

import static org.bukkit.Material.*;

/**
 * Decoration for an arena: shaped blocks, small builds and themed land. Everything outside the border is only scenery, because nobody can reach or change it there.
 * Blocks are kept until {@link #done()}, which joins fences and walls and hands them to the Build.
 */
final class Scene {
    /** How far scenery may reach past the border; Game loads the chunks for it. */
    static final int REACH = 18;
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    enum Theme {
        MEADOW(of(GRASS_BLOCK), of(DIRT), of(STONE, ANDESITE, STONE), OAK_LOG, OAK_LEAVES, "COBBLESTONE", "OAK", SHORT_GRASS, SHORT_GRASS, SHORT_GRASS, FERN, POPPY, DANDELION, OXEYE_DAISY, CORNFLOWER),
        BIRCH(of(GRASS_BLOCK, GRASS_BLOCK, PODZOL), of(DIRT, ROOTED_DIRT), of(STONE, GRANITE, STONE), BIRCH_LOG, BIRCH_LEAVES, "STONE_BRICK", "BIRCH", SHORT_GRASS, SHORT_GRASS, LEAF_LITTER, LEAF_LITTER, ORANGE_TULIP, AZURE_BLUET),
        CHERRY(of(GRASS_BLOCK), of(DIRT), of(STONE, DIORITE, STONE), CHERRY_LOG, CHERRY_LEAVES, "STONE_BRICK", "CHERRY", SHORT_GRASS, SHORT_GRASS, PINK_PETALS, PINK_PETALS, ALLIUM, PINK_TULIP),
        PINES(of(GRASS_BLOCK, PODZOL, GRASS_BLOCK, COARSE_DIRT), of(DIRT, COARSE_DIRT), of(STONE, ANDESITE), SPRUCE_LOG, SPRUCE_LEAVES, "MOSSY_COBBLESTONE", "SPRUCE", FERN, FERN, SHORT_GRASS, BROWN_MUSHROOM, SWEET_BERRY_BUSH, FIREFLY_BUSH),
        SNOW(of(SNOW_BLOCK), of(SNOW_BLOCK, DIRT), of(STONE, PACKED_ICE, STONE), SPRUCE_LOG, SPRUCE_LEAVES, "STONE_BRICK", "SPRUCE", Material.SNOW, Material.SNOW, Material.SNOW),
        DESERT(of(SAND), of(SANDSTONE), of(SANDSTONE, SMOOTH_SANDSTONE, SANDSTONE), JUNGLE_LOG, JUNGLE_LEAVES, "SANDSTONE", "ACACIA", DEAD_BUSH, SHORT_DRY_GRASS, SHORT_DRY_GRASS),
        BADLANDS(of(RED_SAND, RED_SAND, ORANGE_TERRACOTTA), of(ORANGE_TERRACOTTA, TERRACOTTA), of(TERRACOTTA, RED_TERRACOTTA, WHITE_TERRACOTTA, BROWN_TERRACOTTA), ACACIA_LOG, ACACIA_LEAVES, "RED_SANDSTONE", "ACACIA", DEAD_BUSH, DEAD_BUSH, SHORT_DRY_GRASS),
        END(of(END_STONE), of(END_STONE), of(END_STONE, END_STONE_BRICKS), PURPUR_PILLAR, MAGENTA_STAINED_GLASS, "END_STONE_BRICK", "CRIMSON"),
        VOLCANO(of(BLACKSTONE, BASALT, BLACKSTONE, SMOOTH_BASALT), of(BLACKSTONE, MAGMA_BLOCK), of(BLACKSTONE, BASALT, MAGMA_BLOCK), POLISHED_BASALT, SHROOMLIGHT, "POLISHED_BLACKSTONE_BRICK", "CRIMSON");

        final Material[] top, under, core, flora;
        final Material log, leaves;
        final String stone, wood;
        Theme(Material[] top, Material[] under, Material[] core, Material log, Material leaves, String stone, String wood, Material... flora) {
            this.top = top; this.under = under; this.core = core; this.log = log; this.leaves = leaves; this.stone = stone; this.wood = wood; this.flora = flora;
        }
        private static Material[] of(Material... m) { return m; }
        /** A shape in the stone or wood of this theme, for example stone("WALL"). */
        Material stone(String shape) { return Material.valueOf(stone + "_" + shape); }
        Material wood(String shape) { return Material.valueOf(wood + "_" + shape); }
        Material block() { Material m = Material.getMaterial(stone + "S"); return m != null ? m : Material.valueOf(stone); }
        boolean dry() { return this == DESERT || this == BADLANDS; }
        boolean dead() { return this == END || this == VOLCANO; }
    }

    private final Build b;
    private final Map<Long, BlockData> blocks = new LinkedHashMap<>();
    private final Map<Material, BlockData> plain = new EnumMap<>(Material.class);
    private final int seed = U.RND.nextInt(1 << 20);

    Scene(Build b) { this.b = b; }

    // ---- single blocks ----
    private static long key(int x, int y, int z) { return (x + 2048L) << 24 | (z + 2048L) << 12 | y + 64L; }
    static Material any(Material... m) { return m[m.length == 1 ? 0 : U.RND.nextInt(m.length)]; }
    static boolean chance(double p) { return U.RND.nextDouble() < p; }
    static int r(int n) { return U.RND.nextInt(n); }

    void set(int x, int y, int z, BlockData d) { blocks.put(key(x, y, z), d); }
    void set(int x, int y, int z, Material m) { set(x, y, z, plain.computeIfAbsent(m, Material::createBlockData)); }
    void free(int x, int y, int z, Material m) { if (!has(x, y, z)) set(x, y, z, m); }
    boolean has(int x, int y, int z) { return blocks.containsKey(key(x, y, z)); }
    void box(int x1, int y1, int z1, int x2, int y2, int z2, Material... m) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, any(m));
    }
    /** The outline of a square. */
    void frame(int r, int y, Material... m) { for (int i = -r; i <= r; i++) { set(i, y, -r, any(m)); set(i, y, r, any(m)); set(-r, y, i, any(m)); set(r, y, i, any(m)); } }
    void disc(int cx, int y, int cz, double r, Material... m) { ring(cx, y, cz, -1, r, m); }
    void ring(int cx, int y, int cz, double from, double to, Material... m) {
        int n = (int) Math.ceil(to);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) { double d = Math.hypot(x, z); if (d > from && d <= to) set(cx + x, y, cz + z, any(m)); }
    }
    void ball(double cx, double cy, double cz, double rx, double ry, Material... m) {
        for (int x = (int) Math.floor(cx - rx); x <= Math.ceil(cx + rx); x++) for (int y = (int) Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) for (int z = (int) Math.floor(cz - rx); z <= Math.ceil(cz + rx); z++)
            if (Math.pow((x - cx) / rx, 2) + Math.pow((y - cy) / ry, 2) + Math.pow((z - cz) / rx, 2) <= 1) set(x, y, z, any(m));
    }
    void slab(int x, int y, int z, Material m, boolean top) { Slab d = (Slab) m.createBlockData(); d.setType(top ? Slab.Type.TOP : Slab.Type.BOTTOM); set(x, y, z, d); }
    /** Stairs whose high side is towards f. */
    void stairs(int x, int y, int z, Material m, BlockFace f, boolean upsideDown) { Stairs d = (Stairs) m.createBlockData(); d.setFacing(f); d.setHalf(upsideDown ? Bisected.Half.TOP : Bisected.Half.BOTTOM); set(x, y, z, d); }
    void facing(int x, int y, int z, Material m, BlockFace f) { Directional d = (Directional) m.createBlockData(); d.setFacing(f); set(x, y, z, (BlockData) d); }
    void axis(int x, int y, int z, Material m, Axis a) { Orientable d = (Orientable) m.createBlockData(); d.setAxis(a); set(x, y, z, d); }
    /** An open trapdoor that covers the side f of the block next to it. */
    void flap(int x, int y, int z, Material m, BlockFace f) { TrapDoor d = (TrapDoor) m.createBlockData(); d.setFacing(f); d.setOpen(true); set(x, y, z, d); }
    void hang(int x, int y, int z, Material lantern) { Lantern d = (Lantern) lantern.createBlockData(); d.setHanging(true); set(x, y, z, d); }
    /** A lantern on a chain that starts below y. */
    void chain(int x, int y, int z, int n, Material lantern) { for (int i = 1; i <= n; i++) set(x, y - i, z, IRON_CHAIN); hang(x, y - n - 1, z, lantern); }

    double noise(double x, double z, double scale, int salt) {
        x /= scale; z /= scale;
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double u = x - ix, v = z - iz;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return (hash(ix, iz, salt) * (1 - u) + hash(ix + 1, iz, salt) * u) * (1 - v) + (hash(ix, iz + 1, salt) * (1 - u) + hash(ix + 1, iz + 1, salt) * u) * v;
    }
    private double hash(int x, int z, int salt) { 
        long h = x * 341873128712L ^ z * 132897987541L ^ (salt * 7919L + seed) * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1p-53;
    }

    /** Joins fences, panes and walls, keeps leaves alive and passes everything on. */
    void done() {
        blocks.forEach((k, d) -> {
            int x = (int) (k >> 24) - 2048, z = (int) (k >> 12 & 4095) - 2048, y = (int) (k & 4095) - 64;
            if (d instanceof Leaves) { Leaves l = (Leaves) d.clone(); l.setPersistent(true); d = l; }
            else if (d instanceof Fence || d instanceof GlassPane || d instanceof org.bukkit.block.data.type.Wall) {
                d = d.clone();
                boolean straight = false;
                for (BlockFace f : SIDES) {
                    BlockData o = blocks.get(key(x + f.getModX(), y, z + f.getModZ()));
                    boolean join = o != null && (o.getMaterial().isOccluding() || (d instanceof org.bukkit.block.data.type.Wall ? o instanceof org.bukkit.block.data.type.Wall : d instanceof Fence == o instanceof Fence && o instanceof MultipleFacing && (o instanceof Fence || o instanceof GlassPane)));
                    if (d instanceof org.bukkit.block.data.type.Wall w) w.setHeight(f, join ? org.bukkit.block.data.type.Wall.Height.LOW : org.bukkit.block.data.type.Wall.Height.NONE); else ((MultipleFacing) d).setFace(f, join);
                }
            }
            b.set(x, y, z, d);
        });
    }

    // ---- small builds; y is the first block above the ground ----
    void tree(int x, int y, int z, Theme t) {
        switch (t) {
            case PINES, SNOW -> fir(x, y, z, 8 + r(6), t);
            case DESERT -> palm(x, y, z, 6 + r(3));
            case BADLANDS -> { // bent and bare
                int h = 4 + r(3), sx = r(2) * 2 - 1;
                box(x, y, z, x, y + h, z, ACACIA_LOG);
                for (int i = 1; i <= 3; i++) { set(x + sx * i, y + h - 1 + i, z, ACACIA_LOG); if (i < 3) set(x - sx * i, y + h - 2 + i, z, STRIPPED_ACACIA_LOG); }
                ring(x + sx * 3, y + h + 3, z, -1, 2.4, ACACIA_LEAVES);
            }
            case END -> { // purpur spire with a crystal
                int h = 5 + r(7);
                box(x, y, z, x, y + h, z, PURPUR_PILLAR);
                for (BlockFace f : SIDES) { box(x + f.getModX(), y, z + f.getModZ(), x + f.getModX(), y + h / 3, z + f.getModZ(), PURPUR_BLOCK); stairs(x + f.getModX(), y + h / 3 + 1, z + f.getModZ(), PURPUR_STAIRS, f.getOppositeFace(), false); }
                box(x, y + h + 1, z, x, y + h + 2, z, MAGENTA_STAINED_GLASS); set(x, y + h + 3, z, END_ROD);
            }
            case VOLCANO -> { // basalt columns
                for (int i = 0; i < 5; i++) { int a = x + r(3) - 1, c = z + r(3) - 1, h = 2 + r(7); box(a, y, c, a, y + h, c, chance(.5) ? BASALT : POLISHED_BASALT); if (chance(.3)) set(a, y + h, c, MAGMA_BLOCK); }
            }
            default -> {
                int h = 4 + r(3);
                double s = 2.2 + U.RND.nextDouble();
                ball(x, y + h + 1, z, s, s * .75, t.leaves);
                for (int i = 0; i < 3; i++) ball(x + (r(3) - 1) * 1.8, y + h + r(3) - .5, z + (r(3) - 1) * 1.8, s * .72, s * .5, t.leaves);
                box(x, y, z, x, y + h, z, t.log);
                for (BlockFace f : SIDES) if (chance(.4)) set(x + f.getModX(), y, z + f.getModZ(), t.wood("WOOD"));
                if (chance(.35)) { set(x + 1, y + h - 1, z, t.wood("FENCE")); hang(x + 1, y + h - 2, z, LANTERN); }
            }
        }
    }
    private void fir(int x, int y, int z, int h, Theme t) {
        for (int q = 2; q <= h + 1; q++) {
            double w = Math.max(.5, (h + 1.5 - q) * .32 * (q % 2 == 0 ? 1 : .6) + .3);
            int n = (int) Math.ceil(w);
            for (int a = -n; a <= n; a++) for (int c = -n; c <= n; c++) if (Math.hypot(a, c) <= w + (U.RND.nextDouble() - .5) * .5) {
                set(x + a, y + q, z + c, SPRUCE_LEAVES);
                if (t == Theme.SNOW && chance(.7)) free(x + a, y + q + 1, z + c, Material.SNOW);
            }
        }
        box(x, y, z, x, y + h, z, SPRUCE_LOG);
        set(x, y + h + 1, z, SPRUCE_LEAVES);
    }
    void palm(int x, int y, int z, int h) {
        int sx = r(3) - 1, sz = r(3) - 1;
        for (int i = 0; i <= h; i++) set(x + sx * (i * 2 / h), y + i, z + sz * (i * 2 / h), JUNGLE_LOG);
        x += sx * 2; z += sz * 2; y += h + 1;
        set(x, y, z, JUNGLE_LEAVES);
        for (int i = 0; i < 8; i++) for (int k = 1; k <= 3 + (i % 2); k++) free(x + (int) Math.round(k * Math.cos(i * Math.PI / 4)), y - Math.max(0, k - 2), z + (int) Math.round(k * Math.sin(i * Math.PI / 4)), JUNGLE_LEAVES);
        set(x + 1, y - 1, z, COCOA.createBlockData(d -> ((Directional) d).setFacing(BlockFace.WEST)));
    }
    void rock(int x, int y, int z, double s, Material... m) { ball(x, y, z, s, s * .8, m); }
    void lamp(int x, int y, int z, Theme t) {
        set(x, y, z, t.stone("WALL"));
        box(x, y + 1, z, x, y + 2, z, t.dead() ? NETHER_BRICK_FENCE : t.wood("FENCE"));
        set(x, y + 3, z, t.dead() ? SOUL_LANTERN : LANTERN);
    }
    void bench(int x, int y, int z, Theme t, BlockFace back) {
        boolean alongX = back.getModX() == 0;
        for (int i = 0; i < 3; i++) stairs(x + (alongX ? i : 0), y, z + (alongX ? 0 : i), t.wood("STAIRS"), back, false);
        flap(x - (alongX ? 1 : 0), y, z - (alongX ? 0 : 1), t.wood("TRAPDOOR"), alongX ? BlockFace.WEST : BlockFace.NORTH);
        flap(x + (alongX ? 3 : 0), y, z + (alongX ? 0 : 3), t.wood("TRAPDOOR"), alongX ? BlockFace.EAST : BlockFace.SOUTH);
    }
    /** Boxes, hay and pots. */
    void crates(int x, int y, int z, Theme t) {
        box(x, y, z, x + 1, y, z, t.wood("PLANKS")); set(x, y + 1, z, any(BARREL, t.wood("PLANKS"))); slab(x + 1, y + 1, z, t.wood("SLAB"), false);
        set(x, y, z + 1, any(HAY_BLOCK, COMPOSTER, MELON)); set(x + 1, y, z + 1, DECORATED_POT);
        flap(x - 1, y, z, t.wood("TRAPDOOR"), BlockFace.WEST);
    }
    void campfire(int x, int y, int z, Theme t) {
        set(x, y, z, t.dead() || t == Theme.SNOW ? SOUL_CAMPFIRE : CAMPFIRE);
        Material log = t.dead() ? POLISHED_BASALT : t.log;
        for (int i = 0; i < 2; i++) { axis(x + i, y, z + 2, log, Axis.X); axis(x + i, y, z - 2, log, Axis.X); axis(x + 2, y, z - i, log, Axis.Z); }
    }
    /** A ridge tent along x. */
    void tent(int x, int y, int z, Material wool) {
        for (int i = 0; i < 5; i++) {
            Material m = i % 2 == 0 ? wool : WHITE_WOOL;
            set(x + i, y, z - 2, m); set(x + i, y, z + 2, m); set(x + i, y + 1, z - 1, m); set(x + i, y + 1, z + 1, m); set(x + i, y + 2, z, m);
        }
        for (int i : new int[]{0, 4}) box(x + i, y, z, x + i, y + 1, z, SPRUCE_FENCE);
        set(x + 2, y, z, HAY_BLOCK); hang(x + 2, y + 1, z, LANTERN);
    }
    /** A small house, 7 deep and 5 wide, with a gabled roof. */
    void hut(int x, int y, int z, Theme t) {
        Material log = t.dead() ? POLISHED_BASALT : t.log, wall = t.dead() || t.dry() ? t.block() : t.wood("PLANKS");
        for (int a = 0; a < 7; a++) for (int c = 0; c < 5; c++) {
            box(x + a, y - 4, z + c, x + a, y - 1, z + c, t.block());
            if (a > 0 && a < 6 && c > 0 && c < 4) continue;
            boolean post = (a == 0 || a == 6) && (c == 0 || c == 4);
            for (int q = 0; q < 4; q++) set(x + a, y + q, z + c, post ? log : q == 0 ? t.block() : q == 2 && (a % 2 == 1 && a != 3 || a == 0 || a == 6) && (a % 6 != 0 || c == 2) ? GLASS_PANE : wall);
        }
        Material st = t.dead() ? POLISHED_BLACKSTONE_BRICK_STAIRS : t.dry() ? t.stone("STAIRS") : t == Theme.MEADOW ? SPRUCE_STAIRS : DARK_OAK_STAIRS;
        for (int k = 0; k < 3; k++) for (int a = -1; a < 8; a++) {
            stairs(x + a, y + 3 + k, z - 1 + k, st, BlockFace.SOUTH, false); stairs(x + a, y + 3 + k, z + 5 - k, st, BlockFace.NORTH, false);
            if (k == 2) { set(x + a, y + 5, z + 2, log); slab(x + a, y + 6, z + 2, Material.valueOf(st.name().replace("STAIRS", "SLAB")), false); }
        }
        for (int a : new int[]{0, 6}) box(x + a, y + 4, z + 1, x + a, y + 4, z + 3, wall);
        for (int q = 0; q < 2; q++) set(x + 3, y + q, z, q == 0 ? BARREL : wall);
        box(x + 5, y, z + 5, x + 5, y + 7, z + 5, t.block()); set(x + 5, y + 8, z + 5, CAMPFIRE);
        set(x + 2, y, z - 1, t.dead() ? CRYING_OBSIDIAN : COMPOSTER);
        hang(x - 1, y + 2, z + 2, LANTERN); set(x - 1, y + 3, z + 2, t.wood("FENCE"));
    }
    /** A watchtower on four legs. */
    void tower(int x, int y, int z, int h, Theme t) {
        Material log = t.dead() ? POLISHED_BASALT : t.log, planks = t.dead() ? POLISHED_BLACKSTONE_BRICKS : t.wood("PLANKS"), fence = t.dead() ? NETHER_BRICK_FENCE : t.wood("FENCE");
        for (int a = -2; a <= 2; a += 4) for (int c = -2; c <= 2; c += 4) { box(x + a, y - 3, z + c, x + a, y + h + 3, z + c, log); stairs(x + a / 2, y + h - 1, z + c, t.stone("STAIRS"), a > 0 ? BlockFace.EAST : BlockFace.WEST, true); }
        box(x - 2, y + h / 2, z - 1, x - 2, y + h / 2, z + 1, fence); box(x + 2, y + h / 2, z - 1, x + 2, y + h / 2, z + 1, fence);
        for (int a = -3; a <= 3; a++) for (int c = -3; c <= 3; c++) {
            set(x + a, y + h, z + c, planks);
            if (Math.max(Math.abs(a), Math.abs(c)) == 3) { set(x + a, y + h + 1, z + c, fence); slab(x + a, y + h + 4, z + c, t.stone("SLAB"), false); }
            else if (Math.max(Math.abs(a), Math.abs(c)) == 2) set(x + a, y + h + 4, z + c, t.block());
            else if (Math.abs(a) + Math.abs(c) > 0) slab(x + a, y + h + 5, z + c, t.stone("SLAB"), false);
        }
        set(x, y + h + 4, z, planks); set(x, y + h + 5, z, t.block()); hang(x, y + h + 3, z, t.dead() ? SOUL_LANTERN : LANTERN);
        set(x, y + h + 6, z, fence); for (int i = 1; i <= 3; i++) set(x + i, y + h + 6, z, any(RED_WOOL, YELLOW_WOOL, WHITE_WOOL));
    }
    /** A broken arch across x. */
    void arch(int x, int y, int z, Theme t) {
        for (int s = -3; s <= 3; s += 6) { box(x + s, y - 2, z, x + s, y + 4 + (s > 0 ? 0 : -1), z + 1, t.block()); slab(x + s, y, z - 1, t.stone("SLAB"), false); }
        for (int a = -3; a <= 1; a++) { set(x + 3 - (a + 3), y + 5, z, t.block()); slab(x + 3 - (a + 3), y + 6, z, t.stone("SLAB"), false); }
        stairs(x + 2, y + 4, z, t.stone("STAIRS"), BlockFace.EAST, true);
        chain(x, y + 5, z, 1, t.dead() ? SOUL_LANTERN : LANTERN);
        set(x - 1, y, z - 1, t.block()); slab(x - 2, y, z + 2, t.stone("SLAB"), false);
    }
    void snowman(int x, int y, int z) { ball(x, y + .6, z, 1.6, 1.4, SNOW_BLOCK); set(x, y + 2, z, SNOW_BLOCK); facing(x, y + 3, z, CARVED_PUMPKIN, SIDES[r(4)]); set(x + 1, y + 2, z, OAK_FENCE); set(x - 1, y + 2, z, OAK_FENCE); }
    void igloo(int x, int y, int z) {
        for (int a = -4; a <= 4; a++) for (int c = -4; c <= 4; c++) for (int q = 0; q <= 4; q++) { double d = Math.sqrt(a * a + c * c + q * q); if (d <= 4.3 && d > 3.2) set(x + a, y + q, z + c, any(SNOW_BLOCK, SNOW_BLOCK, PACKED_ICE)); }
        for (int q = 0; q < 2; q++) set(x - 4, y + q, z, AIR);
        box(x - 5, y, z - 1, x - 5, y + 2, z - 1, SNOW_BLOCK); box(x - 5, y, z + 1, x - 5, y + 2, z + 1, SNOW_BLOCK); set(x - 5, y + 2, z, SNOW_BLOCK);
    }
    /** A torii gate across x. */
    void torii(int x, int y, int z) {
        for (int s = -3; s <= 3; s += 6) { box(x + s, y - 2, z, x + s, y + 5, z, MANGROVE_LOG); set(x + s, y, z, POLISHED_BLACKSTONE); }
        box(x - 3, y + 4, z, x + 3, y + 4, z, MANGROVE_PLANKS);
        for (int a = -5; a <= 5; a++) { set(x + a, y + 6, z, RED_CONCRETE); slab(x + a, y + 7, z, DARK_OAK_SLAB, false); }
        stairs(x - 5, y + 7, z, DARK_OAK_STAIRS, BlockFace.WEST, false); stairs(x + 5, y + 7, z, DARK_OAK_STAIRS, BlockFace.EAST, false);
        set(x, y + 5, z, RED_CONCRETE); hang(x - 2, y + 3, z, LANTERN); hang(x + 2, y + 3, z, LANTERN);
    }

    // ---- land ----
    /** A floating rock with a tree or a ruin on it. */
    void islet(int x, int y, int z, double r, Theme t) {
        for (int d = 0; d <= r * 1.6; d++) disc(x, y - d, z, r * Math.sqrt(1 - d / (r * 1.6 + 1)) + (d > 2 ? U.RND.nextDouble() - .5 : 0), d == 0 ? t.top : d < 3 ? t.under : t.core);
        flora(x, y, z, r, t);
        tree(x, y + 1, z, t);
        if (r > 3.5) rock(x + (int) (r / 2), y + 1, z - (int) (r / 2), 1.2, t.core);
        if (r > 4) lamp(x - (int) (r / 2), y + 1, z + (int) (r / 2), t);
        for (int i = 0; i < r / 2; i++) { int a = x + r(3) - 1, c = z + r(3) - 1; chain(a, y - (int) (r * 1.6), c, 1 + r(4), t.dead() ? SOUL_LANTERN : LANTERN); }
    }
    private void flora(int x, int y, int z, double r, Theme t) {
        int n = (int) r;
        if (t.flora.length > 0) for (int a = -n; a <= n; a++) for (int c = -n; c <= n; c++) if (Math.hypot(a, c) < r - 1 && chance(.4)) plant(x + a, y + 1, z + c, t);
    }
    private void plant(int x, int y, int z, Theme t) {
        BlockData on = blocks.get(key(x, y - 1, z));
        if (on != null && !has(x, y, z) && (on.getMaterial() != COARSE_DIRT || t.dry()) && Arrays.asList(t.top).contains(on.getMaterial())) set(x, y, z, any(t.flora));
    }

    /** Rolling land around the arena, from the border outwards, with trees, small buildings and a low wall along the edge. y is the arena floor. */
    void surround(Theme t, int in, int y, boolean round) { surround(t, in, y, round, true); }
    void surround(Theme t, int in, int y, boolean round, boolean wall) {
        int w = REACH - 3, n = in + w;
        Map<Long, Integer> ground = new HashMap<>();
        List<int[]> spots = new ArrayList<>();
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double far = Math.max(Math.abs(x), Math.abs(z)), d = round ? Math.hypot(x, z) : far + Math.max(0, Math.min(Math.abs(x), Math.abs(z)) - in) * .45;
            if (round ? d <= in + .5 : far <= in) continue;
            double k = (d - in) / (w * (.68 + .32 * noise(x, z, 7, 1)));
            if (k > 1) continue;
            int h = y + (int) Math.round(noise(x, z, 8, 2) * 6 * Math.min(1, k * 1.6) - (k > .85 ? 1 : 0)), low = h - 2 - (int) Math.round(6 * Math.sqrt(1 - k) * noise(x, z, 4, 3) + 3 * (1 - k));
            for (int q = low; q <= h; q++) set(x, q, z, q == h ? t.top[(int) (noise(x, z, 5, 4) * .999 * t.top.length)] : q > h - 3 ? any(t.under) : t.core[(int) (noise(x + q, z + q * 3, 4, 5) * .999 * t.core.length)]);
            ground.put(key(x, 0, z), h);
            if (k < .8 && d > in + 5) spots.add(new int[]{x, z});
        }
        Collections.shuffle(spots);
        List<int[]> used = new ArrayList<>();
        int big = Math.max(4, in / 9), i = 0;
        for (int[] p : spots) {
            int space = i < big ? 9 : 5;
            if (used.stream().anyMatch(o -> Math.hypot(o[0] - p[0], o[1] - p[1]) < Math.max(space, o[2]))) continue;
            int x = p[0], z = p[1], g = ground.get(key(x, 0, z)) + 1;
            boolean room = Math.max(Math.abs(x), Math.abs(z)) > in + 8 || round && Math.hypot(x, z) > in + 8;
            if (i < big) {
                if (!room) continue;
                switch ((i + seed) % 4) {
                    case 0 -> { if (t == Theme.SNOW) igloo(x, g, z); else hut(x - 3, g, z - 2, t); }
                    case 1 -> tower(x, g, z, 5 + r(4), t);
                    case 2 -> { if (t == Theme.CHERRY) torii(x, g, z); else arch(x, g, z, t); }
                    default -> { if (t.dead()) rock(x, g + 1, z, 3.2, t.core); else tent(x - 2, g, z, any(RED_WOOL, BLUE_WOOL, ORANGE_WOOL, GREEN_WOOL)); }
                }
            } else switch (r(9)) {
                case 0 -> rock(x, g, z, 1.3 + U.RND.nextDouble() * 1.3, t.core);
                case 1 -> campfire(x, g, z, t);
                case 2 -> crates(x, g, z, t);
                case 3 -> { if (t == Theme.SNOW) snowman(x, g, z); else lamp(x, g, z, t); }
                default -> tree(x, g, z, t);
            }
            used.add(new int[]{x, z, i < big ? 8 : 5});
            if (++i > big + in * 1.6) break;
        }
        if (t.flora.length > 0) ground.forEach((k, h) -> { if (chance(t.dry() ? .1 : .38)) plant((int) (k >> 24) - 2048, h + 1, (int) (k >> 12 & 4095) - 2048, t); });
        for (int[] p : spots) if (chance(.03)) { // lights and roots below
            int x = p[0], z = p[1], q = y;
            while (has(x, q, z)) q--;
            chain(x, q + 1, z, 1 + r(4), t.dead() ? SOUL_LANTERN : LANTERN);
        }
        if (wall && !round) for (int s = 0; s < 4; s++) for (int a = -in - 1; a <= in + 1; a++) {
            int x = s < 2 ? a : s == 2 ? in + 1 : -in - 1, z = s >= 2 ? a : s == 0 ? in + 1 : -in - 1;
            int q = ground.getOrDefault(key(x, 0, z), y);
            for (int e = 1; e < 8; e++) blocks.remove(key(x, q + e, z));
            if (Math.floorMod(a, 9) == 0 || Math.abs(a) == in + 1) { set(x, q + 1, z, t.block()); set(x, q + 2, z, t.stone("WALL")); set(x, q + 3, z, t.dead() ? SOUL_LANTERN : LANTERN); }
            else if (noise(a, s * 50, 5, 9) > .22) set(x, q + 1, z, t.stone("WALL"));
            else if (chance(.5)) slab(x, q + 1, z, t.stone("SLAB"), false);
        }
    }
    /** A few floating rocks around a round arena or below a course. */
    void islets(Theme t, int n, double from, double to, int low, int high) {
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * (i + U.RND.nextDouble() * .5) / n, d = from + (to - from) * U.RND.nextDouble();
            islet((int) Math.round(d * Math.cos(a)), low + r(Math.max(1, high - low)), (int) Math.round(d * Math.sin(a)), 3 + U.RND.nextDouble() * 2.5, t);
        }
    }
    void cloud(int x, int y, int z) { for (int i = 0; i < 4; i++) ball(x + r(9) - 4, y + r(2), z + r(5) - 2, 2.5 + r(2), 1.3, WHITE_STAINED_GLASS, WHITE_CONCRETE, WHITE_CONCRETE); }
}
