package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Everyone stands on a bedrock pillar and gets a random item every few seconds. */
final class Pillars extends Game {
    private static final int TOP = 80;
    private static final List<Material> POOL = new ArrayList<>();
    private int next;

    static {
        Set<String> no = Set.of("BARRIER", "BEDROCK", "LIGHT", "STRUCTURE_VOID", "STRUCTURE_BLOCK", "JIGSAW", "DEBUG_STICK", "KNOWLEDGE_BOOK", "END_PORTAL_FRAME", "TEST_BLOCK", "TEST_INSTANCE_BLOCK",
                "ENDER_DRAGON_SPAWN_EGG", "WITHER_SPAWN_EGG", "SPAWNER", "TRIAL_SPAWNER", "VAULT", "REINFORCED_DEEPSLATE");
        for (Material m : Material.values())
            if (!m.isLegacy() && m.isItem() && !m.isAir() && !no.contains(m.name()) && !m.name().contains("COMMAND_BLOCK")) POOL.add(m);
    }

    Pillars(GameType t) {
        super(t);
        frozenStart = true; dropsOnDeath = true; hunger = false;
        radius = (int) ringRadius() + 14;
        killY = 45; maxY = 125;
    }
    private double ringRadius() { return Math.max(9, max * 9 / (2 * Math.PI)); }

    @Override void build(Build b) {
        for (int i = 0; i < max; i++) {
            Location l = ring(i, max, ringRadius(), 0);
            b.box(l.getBlockX() - ox, 50, l.getBlockZ(), l.getBlockX() - ox, TOP, l.getBlockZ(), Material.BEDROCK);
        }
    }
    @Override Location spawn(int s) { return ring(s, max, ringRadius(), TOP + 1); }
    @Override void onStart() { next = 2; }

    @Override void onSecond() {
        if (--next <= 0) {
            next = Math.max(1, type.opt("itemSeconds"));
            for (Player p : alive) {
                Material m = POOL.get(U.RND.nextInt(POOL.size()));
                int n = m.isBlock() ? Math.min(m.getMaxStackSize(), 1 + U.RND.nextInt(8)) : m == Material.ARROW || m == Material.SNOWBALL || m == Material.WIND_CHARGE ? 8 : 1;
                U.give(p, new ItemStack(m, n));
                U.sound(p, Sound.ENTITY_ITEM_PICKUP, 1.2f);
            }
        }
        for (Player p : alive) p.sendActionBar(U.t("<gold>Next item in <white>" + next + "s"));
        if (time == type.opt("shrinkSeconds")) say("<red><bold>The border is closing in!");
        if (time > type.opt("shrinkSeconds")) shrink(4, .5);
    }
    @Override boolean breakOk(Player p, Block b) { return b.getType() != Material.BEDROCK; }
    @Override boolean placeOk(Player p, Block b) { return true; }
    @Override void explode(List<Block> blocks) { blocks.removeIf(b -> b.getType() == Material.BEDROCK); }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        int s = type.opt("shrinkSeconds") - time;
        l.add(s > 0 ? "<white>Border in: <yellow>" + U.clock(s) : "<red>Border closing");
        return l;
    }
}
