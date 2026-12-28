package dev.minigames;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import org.bukkit.*;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.*;

/** Loopback-only API for the desktop panel. Runs only when the panel passes a port and token. */
final class Control {
    private final Main main;
    private final HttpServer http;
    private final byte[] token;

    static Control startIfConfigured(Main m) {
        String port = System.getenv("MINIGAMES_PORT"), token = System.getenv("MINIGAMES_TOKEN");
        if (port == null || token == null || token.length() < 16) return null;
        try { return new Control(m, Integer.parseInt(port), token); }
        catch (IOException | NumberFormatException e) { m.getLogger().warning("Panel connection unavailable: " + e.getMessage()); return null; }
    }
    private Control(Main m, int port, String token) throws IOException {
        main = m;
        this.token = ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
        http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        http.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        http.createContext("/state", x -> handle(x, false));
        http.createContext("/action", x -> handle(x, true));
        http.start();
    }
    void stop() { http.stop(0); }

    private void handle(HttpExchange x, boolean action) throws IOException {
        int code = 200;
        String out;
        try (x) {
            String auth = x.getRequestHeaders().getFirst("Authorization");
            if (auth == null || !MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8), token)) { x.sendResponseHeaders(401, -1); return; }
            try {
                JsonObject in = action ? JsonParser.parseString(new String(x.getRequestBody().readNBytes(65536), StandardCharsets.UTF_8)).getAsJsonObject() : null;
                out = Bukkit.getScheduler().callSyncMethod(main, () -> action ? act(in) : state().toString()).get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                Throwable c = e instanceof ExecutionException ? e.getCause() : e;
                code = 400;
                out = c.getMessage() == null ? c.getClass().getSimpleName() : c.getMessage();
            }
            byte[] b = out.getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(code, b.length == 0 ? -1 : b.length);
            if (b.length > 0) x.getResponseBody().write(b);
        }
    }

    private JsonObject state() {
        JsonObject o = new JsonObject();
        o.addProperty("tps", Math.min(20, Bukkit.getTPS()[0]));
        o.addProperty("mspt", Bukkit.getAverageTickTime());
        Runtime r = Runtime.getRuntime();
        o.addProperty("memUsed", (r.totalMemory() - r.freeMemory()) >> 20);
        o.addProperty("memMax", r.maxMemory() >> 20);
        o.addProperty("maxPlayers", Bukkit.getMaxPlayers());
        o.addProperty("version", Bukkit.getMinecraftVersion());
        o.addProperty("whitelist", Bukkit.hasWhitelist());
        JsonArray players = new JsonArray();
        for (Player p : Bukkit.getOnlinePlayers()) {
            JsonObject j = new JsonObject();
            Game g = main.games.of(p);
            j.addProperty("name", p.getName());
            j.addProperty("ping", p.getPing());
            j.addProperty("where", g != null ? g.label() + " #" + g.id : main.games.queued(p) ? "Duel queue" : "Lobby");
            j.addProperty("health", Math.round(p.getHealth()));
            j.addProperty("mode", p.getGameMode().name().toLowerCase());
            j.addProperty("op", p.isOp());
            j.addProperty("wins", main.stats.get(p.getUniqueId(), "wins.total"));
            j.addProperty("coins", main.stats.get(p.getUniqueId(), "coins"));
            players.add(j);
        }
        o.add("players", players);
        JsonArray games = new JsonArray();
        for (Game g : main.games.games) {
            JsonObject j = new JsonObject();
            j.addProperty("id", g.id);
            j.addProperty("name", g.label());
            j.addProperty("state", g.state.name().toLowerCase());
            j.addProperty("time", g.time);
            j.addProperty("alive", g.alive.size());
            j.addProperty("players", String.join(", ", g.players.stream().map(Player::getName).toList()));
            games.add(j);
        }
        o.add("games", games);
        JsonArray types = new JsonArray();
        for (GameType t : main.games.types.values()) {
            JsonObject j = new JsonObject(), opts = new JsonObject();
            j.addProperty("id", t.id);
            j.addProperty("name", t.name);
            j.addProperty("desc", t.desc);
            j.addProperty("enabled", t.enabled);
            t.opts.forEach(opts::addProperty);
            j.add("opts", opts);
            types.add(j);
        }
        o.add("types", types);
        JsonArray banned = new JsonArray();
        Bukkit.getBannedPlayers().forEach(b -> banned.add(b.getName() == null ? b.getUniqueId().toString() : b.getName()));
        o.add("banned", banned);
        JsonArray white = new JsonArray();
        Bukkit.getWhitelistedPlayers().forEach(b -> white.add(b.getName() == null ? b.getUniqueId().toString() : b.getName()));
        o.add("whitelisted", white);
        return o;
    }

    private static String str(JsonObject j, String k) {
        if (!j.has(k)) throw new IllegalArgumentException("Missing " + k);
        return j.get(k).getAsString();
    }
    private Player player(JsonObject j) {
        Player p = Bukkit.getPlayerExact(str(j, "player"));
        if (p == null) throw new IllegalArgumentException("That player is not online");
        return p;
    }
    private Game game(JsonObject j) {
        Game g = main.games.byId(j.get("game").getAsInt());
        if (g == null) throw new IllegalArgumentException("That game is over");
        return g;
    }
    private GameType type(JsonObject j) {
        GameType t = main.games.types.get(str(j, "type"));
        if (t == null) throw new IllegalArgumentException("Unknown game");
        return t;
    }

    private String act(JsonObject j) {
        switch (str(j, "do")) {
            case "kick" -> player(j).kick(U.t("<red>Kicked by an admin"));
            case "lobby" -> main.games.toLobby(player(j));
            case "heal" -> { Player p = player(j); p.setHealth(20); p.setFoodLevel(20); }
            case "op" -> { Player p = player(j); p.setOp(!p.isOp()); }
            case "gamemode" -> player(j).setGameMode(GameMode.valueOf(str(j, "value").toUpperCase()));
            case "send" -> main.games.play(player(j), type(j).id);
            case "coins" -> main.stats.add(player(j), "coins", j.get("value").getAsInt());
            case "broadcast" -> Bukkit.broadcast(U.t("<gold><bold>Announcement</bold> <white>").append(net.kyori.adventure.text.Component.text(str(j, "value"))));
            case "start" -> {
                Game g = game(j);
                if (g.state != Game.State.WAITING && g.state != Game.State.STARTING) throw new IllegalArgumentException("This game can't be started now");
                g.start();
            }
            case "stop" -> game(j).close();
            case "stopall" -> main.games.closeAll();
            case "toggle" -> { GameType t = type(j); t.enabled = !t.enabled; main.games.saveSettings(); }
            case "option" -> {
                GameType t = type(j);
                String k = str(j, "key");
                int v = j.get("value").getAsInt();
                if (!t.opts.containsKey(k)) throw new IllegalArgumentException("Unknown setting");
                if (v < 0 || v > 100_000 || k.endsWith("Players") && (v < 1 || v > 32) || k.equals("teams") && (v < 2 || v > 8) || k.equals("teamSize") && (v < 1 || v > 4) || k.equals("swapSeconds") && v < 15 || (k.endsWith("Minutes") || k.equals("runners")) && v < 1 || k.equals("netherStructures") && v > 40 || k.equals("layers") && (v < 1 || v > 5) || k.equals("towerCookies") && v < 1 || k.equals("oldCombat") && v > 1
                        || (k.endsWith("Ticks") || k.equals("diamondSeconds") || k.equals("emeraldSeconds")) && v < 1) throw new IllegalArgumentException(v + " is out of range for " + k);
                t.opts.put(k, v);
                main.games.saveSettings();
            }
            default -> throw new IllegalArgumentException("Unknown action");
        }
        return "";
    }
}
