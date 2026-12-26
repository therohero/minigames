package dev.minigames;

import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.generator.*;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class Main extends JavaPlugin {
    private static Main instance;
    World lobbyWorld, arenaWorld, swapWorld;
    Manager games;
    Kits kits;
    Stats stats;
    Lobby lobby;
    Parties parties;
    private Control control;

    static Main get() { return instance; }

    @Override public void onEnable() {
        instance = this;
        lobbyWorld = voidWorld("mg_lobby");
        Manhunt.cleanUp(lobbyWorld.getWorldFolder().getParentFile());
        arenaWorld = voidWorld("mg_arena");
        arenaWorld.setAutoSave(false);
        swapWorld = survivalWorld("mg_swap");
        swapWorld.setAutoSave(false);
        stats = new Stats(this);
        kits = new Kits(this);
        parties = new Parties();
        games = new Manager(this);
        lobby = new Lobby(lobbyWorld);
        getServer().getPluginManager().registerEvents(new Events(this), this);
        getServer().getPluginManager().registerEvents(new Menu.Clicks(), this);
        getServer().getPluginManager().registerEvents(new KitRoom.Clicks(), this);
        Commands cmd = new Commands(this);
        for (String c : getDescription().getCommands().keySet()) {
            getCommand(c).setExecutor(cmd);
            getCommand(c).setTabCompleter(cmd);
        }
        control = Control.startIfConfigured(this);
        Bukkit.getOnlinePlayers().forEach(lobby::send);
        getLogger().info("Ready: " + games.types.size() + " games, " + kits.all().size() + " duel kits.");
    }

    @Override public void onDisable() {
        if (control != null) control.stop();
        if (games != null) games.closeAll();
        if (stats != null) stats.save();
        if (arenaWorld != null) Bukkit.unloadWorld(arenaWorld, false); // arenas are rebuilt every match, never kept
        if (swapWorld != null) Bukkit.unloadWorld(swapWorld, false);
    }

    private World voidWorld(String name) {
        World w = new WorldCreator(name).generator(new ChunkGenerator() {}).biomeProvider(new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo i, int x, int y, int z) { return Biome.PLAINS; }
            @Override public List<Biome> getBiomes(WorldInfo i) { return List.of(Biome.PLAINS); }
        }).generateStructures(false).createWorld();
        rules(w);
        w.setGameRule(GameRules.ADVANCE_TIME, false);
        w.setGameRule(GameRules.ADVANCE_WEATHER, false);
        w.setGameRule(GameRules.SPAWN_MOBS, false);
        w.setDifficulty(Difficulty.HARD);
        w.setTime(6000);
        return w;
    }

    /** Normal terrain with mobs, day and night, for Death Swap. */
    private World survivalWorld(String name) {
        World w = new WorldCreator(name).createWorld();
        rules(w);
        w.setDifficulty(Difficulty.NORMAL);
        return w;
    }

    static void rules(World w) {
        w.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRules.KEEP_INVENTORY, true);
        w.setGameRule(GameRules.SHOW_DEATH_MESSAGES, false);
        w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        w.setGameRule(GameRules.LOCATOR_BAR, false);
        w.setGameRule(GameRules.PVP, true);
    }
}
