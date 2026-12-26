package dev.minigames;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.*;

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
