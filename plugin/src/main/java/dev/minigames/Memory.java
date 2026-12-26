package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;

/** Turn over two cards; a pair scores and gives another turn. */
final class Memory extends Turns {
    private static final Material HIDDEN = Material.BOOKSHELF;
    private static final List<Material> FACES = List.of(Material.DIAMOND_BLOCK, Material.GOLD_BLOCK, Material.EMERALD_BLOCK, Material.REDSTONE_BLOCK, Material.LAPIS_BLOCK, Material.COAL_BLOCK,
            Material.PUMPKIN, Material.MELON, Material.TNT, Material.SLIME_BLOCK, Material.PINK_WOOL, Material.SEA_LANTERN);
    private final Material[][] face = new Material[6][4];
    private final boolean[][] open = new boolean[6][4];
    private int[] first;
    private int left;

    Memory(GameType t) { super(t, 6, 4, 2, Material.DARK_OAK_PLANKS, HIDDEN); }

    @Override void reset() {
        List<Material> deck = new ArrayList<>(FACES);
        deck.addAll(FACES);
        Collections.shuffle(deck);
        for (int i = 0; i < 24; i++) { face[i % 6][i / 6] = deck.get(i); open[i % 6][i / 6] = false; }
        left = 12;
        first = null;
    }
    @Override void play(int c, int r) {
        if (open[c][r]) return;
        open[c][r] = true;
        paint(c, r, face[c][r]);
        for (Player p : players) U.sound(p, Sound.ITEM_BOOK_PAGE_TURN, 1f);
        if (first == null) { first = new int[]{c, r}; return; }
        int[] a = first;
        first = null;
        if (face[a[0]][a[1]] == face[c][r]) {
            addPoints(current(), 1);
            U.sound(current(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.4f);
            if (--left == 0) winByPoints(); else announce();
            return;
        }
        busy = true;
        U.later(30, () -> {
            if (state != State.RUNNING) return;
            hide(a[0], a[1]);
            hide(c, r);
            busy = false;
            next();
        });
    }
    private void hide(int c, int r) { open[c][r] = false; paint(c, r, HIDDEN); }
    @Override void next() {
        if (first != null) { hide(first[0], first[1]); first = null; } // ran out of time after one card
        super.next();
    }
}
