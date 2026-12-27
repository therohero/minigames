package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;

import java.util.*;

/** Dig down your own shaft with the right tools. First to break the emerald block at the bottom wins. */
final class MineRace extends Versus {
    private static final int BOTTOM = 50, X = 6;
    private static final Material GOAL = Material.EMERALD_BLOCK;
    private static final List<Material> LAYERS = List.of(Material.STONE, Material.DIRT, Material.OAK_PLANKS, Material.DEEPSLATE, Material.CLAY, Material.OAK_LOG, Material.NETHERRACK, Material.COARSE_DIRT, Material.END_STONE);
    private final int top;

    MineRace(GameType t) {
        super(t);
        radius = 14;
        killY = BOTTOM - 5;
        top = BOTTOM + Math.clamp(t.opt("depth"), 5, 150);
        maxY = top + 10;
    }
    @Override void build(Build b) {
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * X - 2, BOTTOM - 1, -2, s * X + 2, top + 4, 2, s < 0 ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS);
            b.box(s * X - 1, top + 1, -1, s * X + 1, top + 4, 1, Material.AIR);
            b.box(s * X - 1, BOTTOM, -1, s * X + 1, BOTTOM, 1, GOAL);
        }
        for (int y = BOTTOM + 1; y <= top; y++) {
            Material m = LAYERS.get(U.RND.nextInt(LAYERS.size())); // the same for both, so the race is fair
            for (int s = -1; s <= 1; s += 2) b.box(s * X - 1, y, -1, s * X + 1, y, 1, m);
        }
        mine(b);
    }
    /** A cavern around the shafts with ores and galleries, and a winding tower over each of them. */
    private void mine(Build b) {
        Scene s = new Scene(b);
        Material[] ore = {Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.GOLD_ORE, Material.REDSTONE_ORE, Material.LAPIS_ORE, Material.DIAMOND_ORE, Material.EMERALD_ORE};
        int out = radius + 4;
        for (int x = -out - 4; x <= out + 4; x++) for (int z = -out - 4; z <= out + 4; z++) {
            double d = Math.hypot(x, z);
            for (int y = BOTTOM - 3; y <= top; y++) {
                double edge = out + 2.6 * s.noise(x * 1.3 + z, y, 6, 1) - 1;
                if (d < edge && y > BOTTOM - 3 || d > edge + 2.2 && y > BOTTOM - 3 || d > out + 4) continue;
                boolean deep = y < BOTTOM + (top - BOTTOM) / 2;
                double v = s.noise(x * 1.7 - z, y * 1.3, 5, 2);
                Material m = Scene.chance(.02) ? ore[Scene.r(ore.length)] : deep ? (v > .6 ? Material.TUFF : Material.DEEPSLATE) : v > .7 ? Material.GRANITE : v < .3 ? Material.ANDESITE : Material.STONE;
                s.set(x, y, z, deep && m.name().endsWith("_ORE") ? Material.valueOf("DEEPSLATE_" + m.name()) : m);
            }
        }
        for (int y = BOTTOM + 6; y < top - 4; y += 12) for (int side = -1; side <= 1; side += 2) { // galleries along the walls
            for (int x = -8; x <= 8; x++) for (int k = 0; k < 2; k++) {
                int z = side * (radius + 1 + k);
                s.set(x, y, z, Material.SPRUCE_PLANKS);
                if (k == 0) s.set(x, y + 1, z, Material.SPRUCE_FENCE);
                if (Math.abs(x) % 4 == 0) { s.box(x, y + 1, z, x, y + 3, z, k == 0 ? Material.SPRUCE_FENCE : Material.SPRUCE_LOG); s.set(x, y + 4, z, Material.SPRUCE_PLANKS); if (k == 0 && x % 8 == 0) s.hang(x, y - 1, z, Material.LANTERN); }
            }
            s.crates(5, y + 1, side < 0 ? -radius - 3 : radius + 2, Scene.Theme.PINES);
        }
        for (int side = -1; side <= 1; side += 2) { // winding towers and corner posts
            int c = side * X;
            for (int x = c - 3; x <= c + 3; x += 6) for (int z = -3; z <= 3; z += 6) {
                for (int y = BOTTOM - 2; y <= top + 9; y++) s.set(x, y, z, (y - BOTTOM) % 8 == 0 ? Material.CHISELED_DEEPSLATE : y > top ? Material.SPRUCE_LOG : Material.STRIPPED_SPRUCE_LOG);
                s.set(x, top + 7, z + (z < 0 ? 1 : -1), Material.SPRUCE_PLANKS);
            }
            s.box(c - 3, top + 10, -3, c + 3, top + 10, 3, Material.SPRUCE_PLANKS); s.box(c - 2, top + 10, -2, c + 2, top + 10, 2, Material.DARK_OAK_PLANKS); s.box(c - 1, top + 10, -1, c + 1, top + 10, 1, Material.AIR);
            for (int i = 0; i < 16; i++) s.set(c + (int) Math.round(2.6 * Math.cos(i * Math.PI / 8)), top + 13 + (int) Math.round(2.6 * Math.sin(i * Math.PI / 8)), 0, side < 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE);
            s.set(c, top + 13, 0, Material.IRON_BLOCK); s.box(c, top + 8, 0, c, top + 12, 0, Material.IRON_CHAIN); s.hang(c, top + 7, 0, Material.LANTERN);
            for (int y = BOTTOM + 4; y < top; y += 8) for (int z = -3; z <= 3; z += 6) s.box(c - 2, y, z, c + 2, y, z, Material.SPRUCE_FENCE);
        }
        s.done();
    }
    @Override Location spawn(int s) { return at((s % 2 == 0 ? -X : X) + .5, top + 1, .5); }
    @Override void equip(Player p) {
        for (Material m : List.of(Material.DIAMOND_PICKAXE, Material.DIAMOND_SHOVEL, Material.DIAMOND_AXE)) p.getInventory().addItem(U.unbreakable(U.ench(U.of(m), Enchantment.EFFICIENCY, 2)));
    }
    @Override boolean breakOk(Player p, Block b) { return b.getType() == GOAL || LAYERS.contains(b.getType()); }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) {
        e.noDrops();
        if (b.getType() == GOAL) win(List.of(p));
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        for (Player o : players) l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <green>" + Math.max(0, o.getLocation().getBlockY() - BOTTOM - 1) + " <gray>to go");
        return l;
    }
}
