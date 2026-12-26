package dev.minigames.panel;

import com.google.gson.*;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Installs Paper, runs it as a child process and talks to the Minigames plugin. */
final class Server {
    static final String MC = "26.3";
    enum Status { STOPPED, INSTALLING, STARTING, RUNNING, STOPPING }

    private final Settings settings;
    private final Consumer<String> log;
    private final Consumer<Status> onStatus;
    private volatile Status status = Status.STOPPED;
    private volatile Process process;
    private volatile boolean wantStop;
    private volatile int port;
    private volatile String token;
    private long lastStart;

    Server(Settings s, Consumer<String> log, Consumer<Status> onStatus) { settings = s; this.log = log; this.onStatus = onStatus; }
    Status status() { return status; }
    private void set(Status s) { status = s; onStatus.accept(s); }

    static boolean eulaAccepted() {
        try { return Files.readString(Settings.SERVER.resolve("eula.txt")).contains("eula=true"); } catch (IOException e) { return false; }
    }
    static void acceptEula() throws IOException {
        Files.createDirectories(Settings.SERVER);
        Files.writeString(Settings.SERVER.resolve("eula.txt"), "# Accepted in the Minigames panel: https://aka.ms/MinecraftEULA\neula=true\n");
    }

    synchronized void start() {
        if (status != Status.STOPPED) return;
        wantStop = false;
        set(Status.INSTALLING);
        Thread.ofVirtual().start(() -> {
            try { install(); launch(); }
            catch (Exception e) { log.accept("[Panel] Could not start: " + e.getMessage()); set(Status.STOPPED); }
        });
    }

    private void install() throws Exception {
        Path s = Settings.SERVER, plugins = s.resolve("plugins");
        Files.createDirectories(plugins);
        if (!Files.exists(s.resolve("server.properties"))) {
            Properties p = new Properties();
            p.putAll(Map.of("motd", "\u00a76\u00a7lMinigames \u00a78| \u00a77BedWars, SkyWars, Duels and more", "server-ip", "127.0.0.1", "server-port", "25565", "level-type", "minecraft:flat",
                    "generate-structures", "false", "spawn-protection", "0", "allow-flight", "true", "max-players", "50", "view-distance", "8"));
            p.put("simulation-distance", "5");
            p.put("allow-nether", "false");
            p.put("white-list", "false"); // new servers start with it on, which would lock everyone out
            p.put("enforce-whitelist", "false");
            Props.save(p);
        }
        // Tunnel players all arrive from 127.0.0.1, so the per-address join throttle would lock them out.
        if (!Files.exists(s.resolve("bukkit.yml"))) Files.writeString(s.resolve("bukkit.yml"), "settings:\n  allow-end: false\n  connection-throttle: -1\n");
        if (!Files.exists(s.resolve("paper.jar"))) {
            log.accept("[Panel] Downloading Paper " + MC + "...");
            JsonObject b = Net.json("https://fill.papermc.io/v3/projects/paper/versions/" + MC + "/builds/latest").getAsJsonObject().getAsJsonObject("downloads").getAsJsonObject("server:default");
            Net.download(b.get("url").getAsString(), b.getAsJsonObject("checksums").get("sha256").getAsString(), s.resolve("paper.jar"), m -> log.accept("[Panel] " + m));
        }
        for (String via : List.of("ViaVersion", "ViaBackwards")) {
            Path on = plugins.resolve(via + ".jar"), off = plugins.resolve(via + ".jar.disabled");
            if (!settings.otherVersions) { if (Files.exists(on)) Files.move(on, off, StandardCopyOption.REPLACE_EXISTING); continue; }
            if (Files.exists(off) && !Files.exists(on)) Files.move(off, on);
            if (Files.exists(on)) continue;
            try {
                JsonObject d = Net.json("https://hangar.papermc.io/api/v1/projects/" + via + "/versions?limit=1&channel=Release").getAsJsonObject().getAsJsonArray("result").get(0).getAsJsonObject().getAsJsonObject("downloads").getAsJsonObject("PAPER");
                Net.download(d.get("downloadUrl").getAsString(), d.getAsJsonObject("fileInfo").get("sha256Hash").getAsString(), on, m -> log.accept("[Panel] " + m));
            } catch (IOException | RuntimeException e) { log.accept("[Panel] " + via + " was skipped, only " + MC + " clients can join: " + e.getMessage()); }
        }
        try (InputStream in = Server.class.getResourceAsStream("/bundled/Minigames.jar")) {
            if (in == null) throw new IOException("The game plugin is missing from the panel jar");
            Files.copy(in, plugins.resolve("Minigames.jar"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void launch() throws IOException {
        if (wantStop) { set(Status.STOPPED); return; }
        try (ServerSocket t = new ServerSocket()) { t.bind(new InetSocketAddress("127.0.0.1", Props.port())); }
        catch (BindException e) { throw new IOException("port " + Props.port() + " is already in use by another program"); }
        try (ServerSocket t = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) { port = t.getLocalPort(); }
        byte[] r = new byte[24];
        new SecureRandom().nextBytes(r);
        token = HexFormat.of().formatHex(r);
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        ProcessBuilder pb = new ProcessBuilder(java, "-Xms" + Math.min(1024, settings.ramMb) + "M", "-Xmx" + settings.ramMb + "M", "-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled", "-XX:MaxGCPauseMillis=50",
                "-XX:+UseCompactObjectHeaders", "-XX:+DisableExplicitGC", "-Dterminal.ansi=false", "-Dterminal.jline=false", "-jar", "paper.jar", "--nogui");
        pb.directory(Settings.SERVER.toFile()).redirectErrorStream(true);
        pb.environment().put("MINIGAMES_PORT", String.valueOf(port));
        pb.environment().put("MINIGAMES_TOKEN", token);
        set(Status.STARTING);
        lastStart = System.currentTimeMillis();
        Process p = process = pb.start();
        Thread.ofVirtual().start(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                for (String l; (l = in.readLine()) != null; ) {
                    log.accept(l.replaceAll("\u001B\\[[;\\d]*m", ""));
                    if (status == Status.STARTING && l.contains("Done (")) set(Status.RUNNING);
                }
            } catch (IOException ignored) {}
            int code = -1;
            try { code = p.waitFor(); } catch (InterruptedException ignored) {}
            log.accept("[Panel] Server stopped (code " + code + ").");
            process = null;
            set(Status.STOPPED);
            if (!wantStop && settings.autoRestart) {
                if (System.currentTimeMillis() - lastStart < 60_000) log.accept("[Panel] It stopped within a minute of starting, so it is not restarted automatically. Check the lines above.");
                else { log.accept("[Panel] Restarting after an unexpected stop."); start(); }
            }
        });
    }

    void command(String c) {
        Process p = process;
        if (p == null) { log.accept("[Panel] The server is not running."); return; }
        try { p.getOutputStream().write((c + "\n").getBytes(StandardCharsets.UTF_8)); p.getOutputStream().flush(); }
        catch (IOException e) { log.accept("[Panel] Could not send the command: " + e.getMessage()); }
    }

    void stop() {
        wantStop = true;
        if (process == null) return;
        set(Status.STOPPING);
        command("stop");
    }
    void restart() {
        Process p = process;
        if (p == null) { start(); return; }
        stop();
        p.onExit().thenRunAsync(() -> { while (status != Status.STOPPED) Thread.onSpinWait(); start(); });
    }
    /** Used when the panel closes: waits for a clean save, then gives up. */
    void stopAndWait() {
        Process p = process;
        if (p == null) { wantStop = true; return; }
        stop();
        try { if (!p.waitFor(40, TimeUnit.SECONDS)) p.destroyForcibly(); } catch (InterruptedException e) { p.destroy(); }
    }

    private HttpRequest.Builder req(String path) { return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("Authorization", "Bearer " + token).timeout(Duration.ofSeconds(6)); }
    JsonObject state() {
        if (status != Status.RUNNING) return null;
        try {
            var r = Net.HTTP.send(req("/state").build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200 ? JsonParser.parseString(r.body()).getAsJsonObject() : null;
        } catch (IOException | InterruptedException | JsonParseException e) { return null; }
    }
    /** Returns an error message, or null when it worked. */
    String action(JsonObject o) {
        if (status != Status.RUNNING) return "The server is not running.";
        try {
            var r = Net.HTTP.send(req("/action").POST(HttpRequest.BodyPublishers.ofString(o.toString())).build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200 ? null : r.body();
        } catch (IOException | InterruptedException e) { return "No answer from the server: " + e.getMessage(); }
    }
}
