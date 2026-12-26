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
