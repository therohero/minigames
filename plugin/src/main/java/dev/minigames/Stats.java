package dev.minigames;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Wins, kills, coins, unlocks and saved kit layouts, kept in stats.yml. */
final class Stats {
    private final File file;
    private final YamlConfiguration y;
    private boolean dirty;

    Stats(Main m) {
        m.getDataFolder().mkdirs();
        file = new File(m.getDataFolder(), "stats.yml");
        y = YamlConfiguration.loadConfiguration(file);
        m.getServer().getScheduler().runTaskTimer(m, () -> { if (dirty) save(); }, 1200, 1200);
    }

    private String k(UUID id, String key) { return id + "." + key; }
    int get(UUID id, String key) { return y.getInt(k(id, key)); }
    void add(Player p, String key, int n) {
        y.set(k(p.getUniqueId(), "name"), p.getName());
        y.set(k(p.getUniqueId(), key), get(p.getUniqueId(), key) + n);
        dirty = true;
    }
    boolean has(Player p, String unlock) { return y.getStringList(k(p.getUniqueId(), "unlocks")).contains(unlock); }
    void unlock(Player p, String unlock) {
        List<String> l = y.getStringList(k(p.getUniqueId(), "unlocks"));
        l.add(unlock);
        y.set(k(p.getUniqueId(), "unlocks"), l);
        dirty = true;
    }
    Object raw(UUID id, String key) { return y.get(k(id, key)); }
    void raw(UUID id, String key, Object v) { y.set(k(id, key), v); dirty = true; }

    List<Map.Entry<String, Integer>> top(String key, int n) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>();
        for (String id : y.getKeys(false)) {
            int v = y.getInt(id + "." + key);
            if (v > 0) l.add(Map.entry(y.getString(id + ".name", "?"), v));
        }
        l.sort((a, b) -> b.getValue() - a.getValue());
        return l.subList(0, Math.min(n, l.size()));
    }

    void save() {
        try { y.save(file); dirty = false; }
        catch (IOException e) { Main.get().getLogger().warning("Could not save stats: " + e.getMessage()); }
    }
}
