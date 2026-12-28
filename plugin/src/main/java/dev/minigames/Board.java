package dev.minigames;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.*;
import java.util.function.*;

/** One sidebar per player, plus coloured name tags for team games. */
final class Board {
    static void update(Player p, String title, List<String> lines) {
        Scoreboard sb = p.getScoreboard();
        if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) p.setScoreboard(sb = Bukkit.getScoreboardManager().getNewScoreboard());
        Objective o = sb.getObjective("mg");
        if (o == null) {
            o = sb.registerNewObjective("mg", Criteria.DUMMY, U.t(title));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            o.numberFormat(NumberFormat.blank());
        }
        o.displayName(U.t(title));
        for (int i = 0; i < 15; i++) {
            if (i >= lines.size()) { sb.resetScores("l" + i); continue; }
            Score s = o.getScore("l" + i);
            s.setScore(15 - i);
            s.customName(U.t(lines.get(i)));
        }
    }

    /** Hearts below every name and kills behind it. */
    static void fighters(Player viewer, Collection<Player> alive, Function<Player, NamedTextColor> color, ToIntFunction<Player> kills) {
        Scoreboard sb = viewer.getScoreboard();
        if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) return;
        Objective o = sb.getObjective("hp");
        if (o == null) { o = sb.registerNewObjective("hp", Criteria.DUMMY, U.t("<red>\u2764")); o.setDisplaySlot(DisplaySlot.BELOW_NAME); }
        for (Player p : alive) {
            o.getScore(p.getName()).setScore((int) Math.ceil(p.getHealth()));
            Team t = sb.getTeam("u_" + p.getName());
            if (t == null) t = sb.registerNewTeam("u_" + p.getName());
            if (!t.hasEntry(p.getName())) t.addEntry(p.getName());
            t.color(color.apply(p));
            t.suffix(U.t(" <white>" + kills.applyAsInt(p)));
        }
    }
    static void noFighters(Player viewer) {
        Scoreboard sb = viewer.getScoreboard();
        if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) return;
        if (sb.getObjective("hp") != null) sb.getObjective("hp").unregister();
        for (Team t : Set.copyOf(sb.getTeams())) if (t.getName().startsWith("u_")) t.unregister();
    }

    static void colors(Player viewer, Map<Player, NamedTextColor> colors) {
        Scoreboard sb = viewer.getScoreboard();
        if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) return;
        for (Team t : Set.copyOf(sb.getTeams())) t.unregister();
        colors.forEach((p, c) -> {
            Team t = sb.getTeam("c_" + c);
            if (t == null) { t = sb.registerNewTeam("c_" + c); t.color(c); }
            t.addEntry(p.getName());
        });
    }
}
