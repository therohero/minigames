package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Dig snow away under other players. Broken snow gives snowballs, which also break snow. */
final class Spleef extends Game {
    private static final int TOP = 90, GAP = 8;
    Spleef(GameType t) { super(t); fallDamage = false; pvp = false; radius = 24; killY = TOP - Math.max(1, t.opt("layers")) * GAP; maxY = 110; }
    @Override void build(Build b) {
        int layers = Math.max(1, type.opt("layers"));
        Scene s = new Scene(b);
        for (int l = 0; l < layers; l++) { // every floor has its own rings; clay is as quick to dig as snow
            int y = TOP - l * GAP, r = 20 - l;
            s.disc(0, y, 0, r, Material.SNOW_BLOCK);
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                double d = Math.hypot(x, z), a = Math.atan2(z, x) * 3 / Math.PI;
                if (d <= r && (d > r - 1 || l % 3 == 0 && d < 7 && d > 1.5 && Math.abs(a - Math.rint(a)) * d < .55 || l % 3 == 1 && (int) d % 5 == 0 || l % 3 == 2 && Math.floorMod(x + z, 6) == 0)) s.set(x, y, z, Material.CLAY);
            }
        }
        // a frozen hollow around it, outside the border
        s.surround(Scene.Theme.SNOW, 26, TOP + 1, true);
        for (int i = 0; i < 26; i++) { // icicles and ledges down the sides
            double a = 2 * Math.PI * i / 26;
            int x = (int) Math.round(28 * Math.cos(a)), z = (int) Math.round(28 * Math.sin(a)), n = 4 + Scene.r(4 + layers * GAP);
            for (int q = 0; q < n; q++) s.disc(x, TOP - q, z, Math.max(.5, 2.2 * (1 - (double) q / n)), i % 3 == 0 ? Material.BLUE_ICE : Material.PACKED_ICE, Material.PACKED_ICE, i % 3 == 0 ? Material.PACKED_ICE : Material.STONE);
        }
        s.done();
    }
    @Override Location spawn(int s) { return ring(s, max, 14, TOP + 1); }
    @Override void onStart() {
        for (Player p : players) p.getInventory().addItem(U.unbreakable(U.ench(new ItemStack(Material.DIAMOND_SHOVEL), Enchantment.EFFICIENCY, 5)));
    }
    static boolean floor(Block b) { return b.getType() == Material.SNOW_BLOCK || b.getType() == Material.CLAY; }
    @Override boolean breakOk(Player p, Block b) { return time >= 3 && floor(b); }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) { e.noDrops(); p.getInventory().addItem(new ItemStack(Material.SNOWBALL)); }
}
