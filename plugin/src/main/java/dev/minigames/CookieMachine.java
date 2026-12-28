package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

import java.util.*;

import static org.bukkit.Material.*;

/** A machine of Cookies: it puts itself together block by block and then drops cookies (or fences) for anyone to pick up. */
final class CookieMachine {
    /**
     * Prices and limits per team are GommeHD's. How much each machine makes was never published: drill (0.7 a second) and shrine (2 a second) are measured
     * from a recording of May 2024, the others are estimated from them. All pay for themselves within two and a half to five minutes.
     */
    enum Kind {
        PFLANZE("Pflanze", COARSE_DIRT, 30, 15, 160, 1), BRUNNEN("Brunnen", HOPPER, 50, 10, 110, 1), ZAUN("Zaungenerator", CRAFTING_TABLE, 75, 5, 200, 1),
        BAUM("Cookiebaum", OAK_LEAVES, 100, 8, 600, 14), FABRIK("Fabrik", FURNACE, 80, 10, 60, 1), BOHRER("Bohrer", QUARTZ_BLOCK, 150, 8, 30, 1), SCHREIN("Schrein", ENDER_CHEST, 300, 6, 20, 2);
        final String name; final Material icon; final int price, max, ticks, amount;
        Kind(String name, Material icon, int price, int max, int ticks, int amount) { this.name = name; this.icon = icon; this.price = price; this.max = max; this.ticks = ticks; this.amount = amount; }
    }
    private record Part(int x, int y, int z, BlockData d) {}

    final Kind kind; final Cookies.Team team; final Block base;
    private final Queue<Part> parts = new ArrayDeque<>();
    private final Location out;
    private int age;

    /** base is the ground block in the middle; f points from the player to the machine. */
    CookieMachine(Kind kind, Cookies.Team team, Block base, BlockFace f) {
        this.kind = kind; this.team = team; this.base = base;
        double[] o = switch (kind) { case PFLANZE, SCHREIN -> new double[]{1, 1.2}; case BRUNNEN, ZAUN -> new double[]{1, 1.6}; case BAUM -> new double[]{1, 2}; case FABRIK, BOHRER -> new double[]{1.4, 1.2}; };
        out = base.getLocation().add(.5 - f.getModX() * o[0], o[1], .5 - f.getModZ() * o[0]);
        plan(f);
    }
    static boolean fits(Block base) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (!base.getRelative(x, 0, z).getType().isOccluding() || base.getRelative(x, 0, z).getType() == BEDROCK) return false;
            for (int y = 1; y <= 5; y++) { Block b = base.getRelative(x, y, z); if (!b.getType().isAir() && !(y < 3 && (b.isPassable() || b.getType() == JUNGLE_LEAVES) && !b.isLiquid() && b.getType() != TRIPWIRE && b.getType() != STONE_PRESSURE_PLATE)) return false; }
        }
        return true;
    }
    boolean overlaps(Block b) { return Math.abs(b.getX() - base.getX()) <= 4 && Math.abs(b.getZ() - base.getZ()) <= 4; }
    boolean covers(Block b) { return Math.abs(b.getX() - base.getX()) <= 2 && Math.abs(b.getZ() - base.getZ()) <= 2 && b.getY() >= base.getY() && b.getY() <= base.getY() + 6; }

    private void set(int x, int y, int z, Material m) { set(x, y, z, m.createBlockData()); }
    private void set(int x, int y, int z, BlockData d) { parts.add(new Part(x, y, z, d)); }
    private static BlockData top(Material slab) { Slab s = (Slab) slab.createBlockData(); s.setType(Slab.Type.TOP); return s; }
    private static BlockData leaf(Material m) { Leaves l = (Leaves) m.createBlockData(); l.setPersistent(true); return l; }

    private void plan(BlockFace f) {
        Material frame = team.c.of("WOOL");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2) set(x, 0, z, frame);
        int fx = f.getModX(), fz = f.getModZ(), sx = -fz, sz = fx; // f is forward, s sideways
        switch (kind) {
            case PFLANZE -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, FARMLAND.createBlockData(d -> ((org.bukkit.block.data.type.Farmland) d).setMoisture(7)));
                set(0, 0, 0, ROOTED_DIRT);
                set(0, 1, 0, JUNGLE_LOG); set(0, 2, 0, JUNGLE_LOG); set(0, 3, 0, leaf(JUNGLE_LEAVES));
                for (int[] s : new int[][]{{1, 0, 4}, {-1, 0, 8}, {0, 1, 1}, {0, -1, 2}}) {
                    BlockFace back = s[0] > 0 ? BlockFace.WEST : s[0] < 0 ? BlockFace.EAST : s[1] > 0 ? BlockFace.NORTH : BlockFace.SOUTH;
                    set(s[0], 2, s[1], COCOA.createBlockData(d -> { ((Directional) d).setFacing(back); ((Ageable) d).setAge(2); }));
                    set(s[0], 3, s[1], leaf(JUNGLE_LEAVES));
                }
            }
            case BRUNNEN -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, COBBLESTONE);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) set(x, 1, z, x != 0 && z != 0 ? COBBLESTONE_WALL : SANDSTONE);
                set(0, 1, 0, WATER);
                for (int y = 2; y <= 3; y++) for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) set(x, y, z, BIRCH_FENCE);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 4, z, x == 0 && z == 0 ? STONE_BRICKS : STONE_BRICK_SLAB);
            }
            case ZAUN -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, SPRUCE_PLANKS);
                set(0, 1, 0, CRAFTING_TABLE); set(sx, 1, sz, STRIPPED_OAK_LOG); set(-sx, 1, -sz, STRIPPED_OAK_LOG); set(fx, 1, fz, STONECUTTER);
                for (int i = -1; i <= 1; i++) { set(fx + sx * i, 2, fz + sz * i, i == 0 ? OAK_PLANKS : OAK_FENCE); set(fx + sx * i, 3, fz + sz * i, OAK_SLAB); }
                set(fx + sx, 1, fz + sz, OAK_PLANKS); set(fx - sx, 1, fz - sz, OAK_PLANKS);
            }
            case BAUM -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, PODZOL);
                for (int y = 1; y <= 4; y++) set(0, y, 0, OAK_LOG);
                for (int y = 3; y <= 5; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                    int d = Math.abs(x) + Math.abs(z);
                    if (d == 0 && y < 5 || d > (y == 5 ? 1 : 3)) continue;
                    set(x, y, z, d == 2 && y == 4 ? BROWN_MUSHROOM_BLOCK.createBlockData() : leaf(OAK_LEAVES));
                }
            }
            case FABRIK -> {
                for (int i = -1; i <= 1; i++) { set(fx * i, 0, fz * i, POLISHED_ANDESITE); for (int s = -1; s <= 1; s += 2) { set(fx * i + sx * s, 0, fz * i + sz * s, BLACKSTONE); set(fx * i + sx * s, 1, fz * i + sz * s, SMOOTH_SANDSTONE_SLAB); } }
                set(0, 1, 0, SMOOTH_STONE_SLAB); set(-fx, 1, -fz, SMOOTH_STONE_SLAB);
                BlockData oven = FURNACE.createBlockData(d -> { ((Directional) d).setFacing(f.getOppositeFace()); ((Lightable) d).setLit(true); });
                set(fx, 1, fz, oven); set(fx, 2, fz, BRICK_WALL); set(fx, 3, fz, BRICK_WALL);
                set(fx + sx, 2, fz + sz, IRON_BARS); set(fx - sx, 2, fz - sz, IRON_BARS);
            }
            case BOHRER -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, x == 0 && z == 0 ? BLACK_CONCRETE : COBBLED_DEEPSLATE);
                for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 4; y++) set(sx * s, y, sz * s, y == 4 ? QUARTZ_BLOCK : ANDESITE_WALL);
                set(0, 4, 0, QUARTZ_BLOCK); set(0, 5, 0, LIGHTNING_ROD);
                set(0, 3, 0, IRON_BLOCK); set(0, 2, 0, IRON_CHAIN); set(0, 1, 0, POINTED_DRIPSTONE.createBlockData(d -> ((org.bukkit.block.data.type.PointedDripstone) d).setVerticalDirection(BlockFace.DOWN)));
                set(fx, 1, fz, SMOOTH_QUARTZ); set(fx, 2, fz, QUARTZ_SLAB);
            }
            case SCHREIN -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, x == 0 && z == 0 ? GOLD_BLOCK : CHISELED_QUARTZ_BLOCK);
                for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) { set(x, 1, z, QUARTZ_PILLAR); set(x, 2, z, QUARTZ_PILLAR); set(x, 3, z, team.c.of("STAINED_GLASS")); }
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) set(x, 4, z, x == 0 && z == 0 ? SEA_LANTERN.createBlockData() : top(QUARTZ_SLAB));
                set(0, 1, 0, ENDER_CHEST.createBlockData(d -> ((Directional) d).setFacing(f.getOppositeFace())));
                set(0, 5, 0, GOLD_BLOCK);
            }
        }
    }

    /** Runs every second tick. Slow is set once the whole team has left, which halves the output. */
    void tick(boolean slow) {
        if (!parts.isEmpty()) {
            Part p = parts.remove();
            Block b = base.getRelative(p.x, p.y, p.z);
            b.setBlockData(p.d, p.d instanceof MultipleFacing || p.d instanceof org.bukkit.block.data.type.Wall);
            b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getPlaceSound(), .5f, 1);
            if (parts.isEmpty()) b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ANVIL_USE, .6f, 1.4f);
            return;
        }
        age += 2;
        if (age < (slow ? 2 : 1) * kind.ticks * Cookies.QUICK[team.up(CookieShop.Up.QUICKSPAWN)]) return;
        age = 0;
        int lying = 0;
        for (Item i : base.getWorld().getNearbyEntitiesByType(Item.class, out, 2.5)) lying += i.getItemStack().getAmount();
        if (lying >= 96) return; // nobody collects, so do not flood the server
        for (int i = 0; i < kind.amount; i++) {
            Location l = kind.amount > 4 ? base.getLocation().add(.5 + (U.RND.nextDouble() - .5) * 4, 2.4, .5 + (U.RND.nextDouble() - .5) * 4) : out;
            ItemStack drop = kind == Kind.ZAUN ? U.of(U.RND.nextInt(10) == 0 ? OAK_FENCE_GATE : OAK_FENCE) : U.RND.nextInt(10) == 0 ? Cookies.cookieBlock() : null; // about every tenth drop in the recording was a cookie block
            if (drop == null) Cookies.cookies(l, 1); else base.getWorld().dropItem(l, drop);
        }
        base.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, out, 3, .2, .2, .2);
    }
    void warn() { base.getWorld().spawnParticle(Particle.WITCH, base.getLocation().add(.5, 5.5, .5), 6, .6, .3, .6, 0); }
}
