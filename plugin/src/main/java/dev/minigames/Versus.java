package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** Base for the two player games: points, instant respawns and an optional time limit. */
abstract class Versus extends Game {
    private final Map<Player, Integer> points = new HashMap<>();
    Versus(GameType t) { super(t); fallDamage = false; itemDrops = false; pvp = false; }

    int goal() { return Math.max(1, type.opt("goal")); }
    int points(Player p) { return points.getOrDefault(p, 0); }
    void addPoints(Player p, int n) { points.put(p, Math.max(0, points(p) + n)); }
    /** Scores one point, and wins when that reaches the goal. */
    void point(Player p) {
        if (p == null || state != State.RUNNING) return;
        addPoints(p, 1);
        U.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.4f);
        if (points(p) >= goal()) win(List.of(p));
    }
    /** Ends the match in favour of whoever leads; equal points is a draw. */
    void winByPoints() {
        int best = players.stream().mapToInt(this::points).max().orElse(0);
        List<Player> top = players.stream().filter(p -> points(p) == best).toList();
        win(top.size() == 1 ? top : List.of());
    }
    /** 0 for the first player, 1 for the second. */
    int side(Player p) { return players.indexOf(p) == 0 ? 0 : 1; }
    /** The opponent, or null when an admin started the match alone. */
    Player other(Player p) { return players.stream().filter(o -> o != p).findFirst().orElse(null); }

    void equip(Player p) {}
    Location home(Player p) { return spawn(seat.get(p)); }
    void respawn(Player p) {
        U.reset(p, GameMode.SURVIVAL);
        p.teleport(home(p));
        p.setNoDamageTicks(30);
        equip(p);
        p.updateInventory();
    }
    void died(Player p, Player killer) {}

    @Override void onStart() { players.forEach(this::respawn); }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        died(p, killer);
        if (state == State.RUNNING) respawn(p);
    }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) { return pvp || a == null; }
    @Override void second() {
        super.second();
        int limit = type.opt("maxMinutes") * 60;
        if (state == State.RUNNING && limit > 0 && time >= limit) winByPoints();
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        if (type.opts.containsKey("goal")) l.add("<white>First to <green>" + goal());
        for (Player o : players) l.add((o == p ? "<yellow>" : "<white>") + o.getName() + " <green>" + points(o));
        return l;
    }
}
