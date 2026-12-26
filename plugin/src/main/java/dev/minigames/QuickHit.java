package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;

/** Click the green square before the other player does. Red costs a point. */
final class QuickHit extends Wall {
    private static final Material OFF = Material.GRAY_CONCRETE;
    private final Set<Integer> red = new HashSet<>();
    private int green = -1, wait = 40;

    QuickHit(GameType t) { super(t, 5, 5, 2, Material.BLACK_CONCRETE, OFF); }

    @Override void onTick() {
        if (green >= 0 || --wait > 0) return;
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < cols * rows; i++) all.add(i);
        Collections.shuffle(all);
        green = all.getFirst();
        red.addAll(all.subList(1, 1 + U.RND.nextInt(4)));
        for (int i : red) paint(i % cols, i / cols, Material.RED_CONCRETE);
        paint(green % cols, green / cols, Material.LIME_CONCRETE);
    }
    @Override void click(Player p, int c, int r) {
        int i = r * cols + c;
        if (i == green) {
            green = -1;
            red.clear();
            wait = 15 + U.RND.nextInt(45);
            clear();
            point(p);
        } else if (red.contains(i)) {
            addPoints(p, -1);
            U.sound(p, Sound.ENTITY_VILLAGER_NO, 1f);
        }
    }
}
