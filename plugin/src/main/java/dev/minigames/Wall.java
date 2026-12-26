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
        b.box(-radius, F, -radius, radius, F, radius, Material.SMOOTH_STONE);
        b.box(x0, F + 1, 0, x0 + cols * step, F + 1 + rows * step, 0, frame);
        for (int c = 0; c < cols; c++) for (int r = 0; r < rows; r++) {
            int x = x0 + 1 + c * step, y = F + 2 + r * step;
            b.box(x, y, 0, x + size - 1, y + size - 1, 0, empty);
        }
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
