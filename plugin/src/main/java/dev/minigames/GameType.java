package dev.minigames;

import org.bukkit.Material;

import java.util.*;
import java.util.function.Function;

/** A playable game and its settings, which the control panel can change live. */
final class GameType {
    final String id, name, desc;
    final Material icon;
    final Function<GameType, Game> factory;
    final Map<String, Integer> opts = new LinkedHashMap<>();
    boolean enabled = true;
    private boolean pair;

    GameType(String id, String name, Material icon, String desc, int min, int max, Function<GameType, Game> factory, Object... options) {
        this.id = id; this.name = name; this.icon = icon; this.desc = desc; this.factory = factory;
        opts.put("minPlayers", min);
        opts.put("maxPlayers", max);
        opts.put("countdown", 15);
        for (int i = 0; i < options.length; i += 2) opts.put((String) options[i], (Integer) options[i + 1]);
        if (opts.containsKey("teams")) opts.remove("maxPlayers"); // follows from teams x teamSize
        if (id.equals("duels")) opts.keySet().removeAll(List.of("minPlayers", "maxPlayers", "countdown"));
    }
    /** Fixes the game at exactly two players. */
    GameType pair() { pair = true; opts.keySet().removeAll(List.of("minPlayers", "maxPlayers")); return this; }
    boolean isPair() { return pair; }
    int opt(String k) { return opts.getOrDefault(k, 0); }
    int min() { return pair ? 2 : Math.max(1, opt("minPlayers")); }
    int max() { return pair ? 2 : Math.max(min(), opts.containsKey("teamSize") && opts.containsKey("teams") ? opt("teams") * opt("teamSize") : opts.getOrDefault("maxPlayers", 2)); }
}
