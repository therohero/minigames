package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** A colour is called out; every other floor block vanishes when time runs out. */
final class BlockParty extends Game {
    private static final int F = 70, HALF = 24;
    private static final String[] COLORS = {"RED", "BLUE", "LIME", "YELLOW", "PINK", "ORANGE", "CYAN", "PURPLE", "WHITE", "BLACK"};
    private final Map<String, Material> wool = new LinkedHashMap<>();
    private final Material[][] floor = new Material[HALF * 2 / 3][HALF * 2 / 3];
    private Material target;
    private String targetName;
    private int timer, phase, round; // phase 0 dance, 1 find, 2 dropped

    BlockParty(GameType t) {
        super(t);
        for (String c : COLORS) wool.put(c, Material.valueOf(c + "_CONCRETE"));
        fallDamage = false; pvp = false; radius = HALF + 3; killY = F - 10;
    }
    @Override void build(Build b) {
        shuffle();
        for (int x = 0; x < HALF * 2; x++) for (int z = 0; z < HALF * 2; z++) b.set(x - HALF, F, z - HALF, floor[x / 3][z / 3]);
    }
    private void shuffle() {
        Material[] c = wool.values().toArray(Material[]::new);
        for (Material[] row : floor) for (int i = 0; i < row.length; i++) row[i] = c[U.RND.nextInt(c.length)];
    }
    private void paint(Material only) {
        for (int x = 0; x < HALF * 2; x++) for (int z = 0; z < HALF * 2; z++) {
            Material m = floor[x / 3][z / 3];
            w.getBlockAt(ox + x - HALF, F, z - HALF).setType(only == null || m == only ? m : Material.AIR, false);
        }
    }
    @Override Location spawn(int s) { return ring(s, max, 9, F + 1); }
    @Override void onStart() { timer = 4; phase = 0; }
    @Override void onSecond() {
        timer--;
        if (phase == 1) for (Player p : alive) { p.sendActionBar(U.t("<white><bold>" + targetName + "  <yellow>" + "■".repeat(Math.max(0, timer)))); U.sound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f); }
        if (timer > 0) return;
        switch (phase) {
            case 0 -> {
                round++;
                Material[] present = Arrays.stream(floor).flatMap(Arrays::stream).distinct().toArray(Material[]::new);
                target = present[U.RND.nextInt(present.length)];
                targetName = target.name().replace("_CONCRETE", "");
                for (Player p : alive) {
                    for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(target));
                    U.title(p, "<white><bold>" + targetName, "", 900);
                }
                timer = Math.max(2, 7 - round / 3);
                phase = 1;
            }
            case 1 -> { paint(target); timer = 3; phase = 2; }
            default -> {
                shuffle(); paint(null); timer = 2 + U.RND.nextInt(3); phase = 0;
                alive.forEach(p -> p.getInventory().clear());
            }
        }
    }
    @Override List<String> lines(Player p) { return List.of("<white>Alive: <green>" + alive.size(), "<white>Round: <yellow>" + round); }
}
