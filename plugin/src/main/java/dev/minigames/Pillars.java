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
        // Everything here lies below the height where players die or outside the border, so it is no use to anyone.
        Scene s = new Scene(b);
        int floor = killY - 8, r = radius + 8;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.hypot(x, z), n = s.noise(x, z, 6, 1);
            if (d > r - n * 6) continue;
            s.set(x, floor, z, n > .72 ? Material.MAGMA_BLOCK : n > .62 ? Material.BASALT : n < .2 ? Material.CRYING_OBSIDIAN : Scene.any(Material.BLACKSTONE, Material.BLACKSTONE, Material.DEEPSLATE, Material.GILDED_BLACKSTONE));
            s.set(x, floor - 1, z, Material.BLACKSTONE);
            if (n < .5 && Scene.chance(.02)) s.box(x, floor + 1, z, x, floor + 1 + Scene.r(5), z, Material.BASALT, Material.POLISHED_BASALT);
        }
        for (int i = 0; i < max; i++) { // broken bases of the pillars
            Location l = ring(i, max, ringRadius(), 0);
            int x = l.getBlockX() - ox, z = l.getBlockZ();
            s.box(x - 1, floor + 1, z - 1, x + 1, floor + 2, z + 1, Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS);
            s.box(x, floor + 3, z, x, killY - 2, z, Material.CHISELED_DEEPSLATE);
            s.set(x - 1, floor + 3, z - 1, Material.SOUL_LANTERN); s.set(x + 1, floor + 3, z + 1, Material.SOUL_LANTERN);
        }
        s.islets(Scene.Theme.VOLCANO, 9, radius + 10, radius + 13, 62, TOP + 6);
        s.done();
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
    @Override void explode(List<Block> blocks) { blocks.removeIf(b -> b.getType() == Material.BEDROCK || b.getY() < killY || outside(b.getLocation().add(.5, 0, .5), 0)); }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        int s = type.opt("shrinkSeconds") - time;
        l.add(s > 0 ? "<white>Border in: <yellow>" + U.clock(s) : "<red>Border closing");
        return l;
    }
}
