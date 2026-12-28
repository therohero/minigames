package dev.minigames;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

import java.util.*;

/** Base for the 1.8 free for alls: instant respawns, first to a number of kills or the most when time runs out. */
abstract class OldFfa extends Game {
    OldFfa(GameType t) { super(t); oldPvp = true; oldRods = true; fallDamage = false; itemDrops = false; }

    abstract void equip(Player p);
    abstract Location respawnAt(Player p);
    /** What a kill gives besides the point. */
    abstract void reward(Player killer);

    private int goal() { return Math.max(1, type.opt("killsToWin")); }
    private int kills(Player p) { return kills.getOrDefault(p, 0); }

    @Override void onStart() { players.forEach(this::ready); }
    private void ready(Player p) {
        U.attr(p, Attribute.ATTACK_SPEED, 1024);
        equip(p);
        p.updateInventory(); // clients can miss armour that is cleared and set in one tick
    }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        boolean kill = killer != null && killer != p;
        say(kill ? name(killer) + " <gray>killed " + name(p) : name(p) + " <gray>died.");
        if (kill) {
            if (kills(killer) >= goal()) { win(List.of(killer)); return; }
            reward(killer);
        }
        U.reset(p, GameMode.SURVIVAL);
        p.teleport(respawnAt(p));
        p.setNoDamageTicks(30);
        ready(p);
    }
    @Override void onSecond() {
        if (time < type.opt("maxMinutes") * 60) return;
        int best = alive.stream().mapToInt(this::kills).max().orElse(0);
        List<Player> top = alive.stream().filter(p -> kills(p) == best).toList();
        win(top.size() == 1 ? top : List.of());
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        l.add("<white>First to <green>" + goal());
        l.add("<white>Time left: <green>" + U.clock(type.opt("maxMinutes") * 60 - time));
        alive.stream().sorted(Comparator.comparingInt(o -> -kills(o))).limit(8).forEach(o -> l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <green>" + kills(o)));
        return l;
    }
}
