package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.*;

/** A big upright grid that both players click from a distance. */
abstract class Wall extends Versus {
    private static final int F = 70;
    final int cols, rows;
    private final int size, step, x0, dist;
    private final Material frame, empty;
    private final Map<Player, Integer> clicked = new HashMap<>();

    Wall(GameType t, int cols, int rows, int size, Material frame, Material empty) {
        super(t);
        this.cols = cols; this.rows = rows; this.size = size; this.frame = frame; this.empty = empty;
        step = size + 1;
        int width = cols * step + 1;
        x0 = -width / 2;
        dist = Math.max(9, width * 7 / 10);
        radius = Math.max(width / 2, dist) + 4;
        killY = F - 5;
    }

    abstract void click(Player p, int c, int r);

    @Override void build(Build b) {
        room(b);
        b.box(x0, F + 1, 0, x0 + cols * step, F + 1 + rows * step, 0, frame);
        for (int c = 0; c < cols; c++) for (int r = 0; r < rows; r++) {
            int x = x0 + 1 + c * step, y = F + 2 + r * step;
            b.box(x, y, 0, x + size - 1, y + size - 1, 0, empty);
        }
    }
    /** A garden court with a framed board; nothing stands between the players and the grid. */
    private void room(Build b) {
        Scene s = new Scene(b);
        Scene.Theme t = new Scene.Theme[]{Scene.Theme.CHERRY, Scene.Theme.BIRCH, Scene.Theme.PINES}[U.RND.nextInt(3)];
        int left = x0 - 1, right = x0 + cols * step + 1, top = F + 2 + rows * step;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            int far = Math.max(Math.abs(x), Math.abs(z));
            s.set(x, F, z, far == radius ? Material.POLISHED_DEEPSLATE : far == radius - 1 ? frame : z == 0 && x >= left && x <= right ? Material.POLISHED_DEEPSLATE
                    : Math.floorMod(x, 5) == 0 && Math.floorMod(z, 5) == 0 ? Material.CHISELED_STONE_BRICKS : (Math.floorDiv(x, 5) + Math.floorDiv(z, 5) & 1) == 0 ? Material.SMOOTH_STONE : Scene.any(Material.POLISHED_ANDESITE, Material.POLISHED_ANDESITE, Material.ANDESITE));
        }
        for (int p = 0; p < 2; p++) s.box(p == 0 ? -3 : 1, F, dist - 1, p == 0 ? -1 : 3, F, dist + 1, p == 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE); // where the players stand
        // the board has a back, a stone frame, buttresses and lamps
        s.box(left, F + 1, -1, right, top, -1, Material.POLISHED_DEEPSLATE);
        for (int x : new int[]{left, right}) {
            s.box(x, F + 1, 0, x, top, 0, Material.POLISHED_DEEPSLATE);
            s.box(x, F + 1, -2, x, F + 1 + rows * step / 2, -2, Material.DEEPSLATE_BRICKS);
            s.set(x, top + 1, 0, Material.SEA_LANTERN); s.slab(x, top + 2, 0, Material.POLISHED_DEEPSLATE_SLAB, false); s.set(x, top + 1, -1, Material.POLISHED_DEEPSLATE);
        }
        for (int x = left + 1; x < right; x++) { s.set(x, top, 0, Material.CHISELED_DEEPSLATE); s.slab(x, top + 1, 0, Material.POLISHED_DEEPSLATE_SLAB, false); s.slab(x, top + 1, -1, Material.POLISHED_DEEPSLATE_SLAB, false); }
        for (int side = -1; side <= 1; side += 2) { // the sides of the court: benches, lamps and planters
            int x = side * (radius - 2);
            for (int z = -radius + 3; z < radius - 3; z += 6) {
                s.lamp(x, F + 1, z, t);
                if (z + 4 < radius - 2) s.bench(x, F + 1, z + 2, t, side < 0 ? org.bukkit.block.BlockFace.WEST : org.bukkit.block.BlockFace.EAST);
            }
        }
        for (int x = -radius + 5; x <= radius - 5; x += 5) { s.set(x, F + 1, -radius + 2, Material.MOSS_BLOCK); s.set(x, F + 2, -radius + 2, Scene.any(Material.AZALEA, Material.FLOWERING_AZALEA)); }
        s.surround(t, radius, F, false);
        s.done();
    }
    void paint(int c, int r, Material m) {
        for (int dx = 0; dx < size; dx++) for (int dy = 0; dy < size; dy++)
            w.getBlockAt(ox + x0 + 1 + c * step + dx, F + 2 + r * step + dy, 0).setType(m, false);
    }
    void clear() { for (int c = 0; c < cols; c++) for (int r = 0; r < rows; r++) paint(c, r, empty); }
    boolean inside(int c, int r) { return c >= 0 && r >= 0 && c < cols && r < rows; }

    @Override Location spawn(int s) {
        Location l = at(s % 2 == 0 ? -1.5 : 2.5, F + 1, dist + .5);
        l.setYaw(180);
        l.setPitch(-20);
        return l;
    }
    // An item in hand is needed because clients do not report right clicks in the air with an empty one.
    @Override void equip(Player p) { p.getInventory().setItem(p.getInventory().getHeldItemSlot(), U.item(Material.BLAZE_ROD, 1, "<gold><bold>Pointer <gray>(aim and click)")); }

    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        e.setCancelled(true);
        if (state != State.RUNNING) return;
        // One physical click can arrive as several events
        int now = Bukkit.getCurrentTick();
        if (now - clicked.getOrDefault(p, -100) < 4) return;
        Block b = p.getTargetBlockExact(80);
        if (b == null || b.getZ() != 0 || b.getY() <= F) return;
        int x = b.getX() - ox - x0, y = b.getY() - F - 1;
        if (x < 0 || x > cols * step || y > rows * step) return;
        clicked.put(p, now);
        click(p, Math.min(cols - 1, x / step), Math.min(rows - 1, y / step));
    }
}
