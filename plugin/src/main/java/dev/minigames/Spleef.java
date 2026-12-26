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
    @Override void build(Build b) { for (int l = 0; l < Math.max(1, type.opt("layers")); l++) b.disc(0, TOP - l * GAP, 0, 20 - l, Material.SNOW_BLOCK); }
    @Override Location spawn(int s) { return ring(s, max, 14, TOP + 1); }
    @Override void onStart() {
        for (Player p : players) p.getInventory().addItem(U.unbreakable(U.ench(new ItemStack(Material.DIAMOND_SHOVEL), Enchantment.EFFICIENCY, 5)));
    }
    @Override boolean breakOk(Player p, Block b) { return time >= 3; }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) { e.noDrops(); p.getInventory().addItem(new ItemStack(Material.SNOWBALL)); }
}
