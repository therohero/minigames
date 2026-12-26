package dev.minigames.panel;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.function.Consumer;
import java.util.regex.*;

/** Runs cloudflared, either as a free quick tunnel or with the user's own tunnel token. */
final class Tunnel implements Link {
    private static final Pattern URL = Pattern.compile("https://([a-z0-9-]+\\.trycloudflare\\.com)");
    static final Pattern HOST = Pattern.compile("[A-Za-z0-9]([A-Za-z0-9.-]{0,250}[A-Za-z0-9])?");
    private final Settings settings;
    private final Consumer<String> log;
    private final Runnable changed;
    private volatile Process process;
    private volatile String host;
    private volatile boolean connected;

    Tunnel(Settings s, Consumer<String> log, Runnable changed) { settings = s; this.log = log; this.changed = changed; }
    @Override public boolean running() { return process != null; }
    @Override public boolean connected() { return connected; }
    /** Public hostname, or null until cloudflared reports one. */
    @Override public String host() { return host; }

    @Override public synchronized void start() {
        if (process != null) return;
        boolean own = !settings.tunnelToken.isBlank();
        if (own && !HOST.matcher(settings.tunnelHostname).matches()) { log.accept("Enter the public hostname of your tunnel first."); return; }
        ProcessBuilder pb = own ? new ProcessBuilder("cloudflared", "tunnel", "--no-autoupdate", "run")
                : new ProcessBuilder("cloudflared", "tunnel", "--no-autoupdate", "--url", "tcp://127.0.0.1:" + Props.port());
        if (own) pb.environment().put("TUNNEL_TOKEN", settings.tunnelToken); // keeps it out of the process list
        pb.redirectErrorStream(true);
        try { process = pb.start(); }
        catch (IOException e) { log.accept("cloudflared could not be started. Is it installed? " + e.getMessage()); return; }
        host = own ? settings.tunnelHostname : null;
        connected = false;
        changed.run();
        Process p = process;
        Thread.ofVirtual().start(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                for (String l; (l = in.readLine()) != null; ) {
                    log.accept(l);
                    Matcher m = URL.matcher(l);
                    if (!own && m.find() && !m.group(1).equals("api.trycloudflare.com")) { host = m.group(1); changed.run(); }
                    if (l.contains("Registered tunnel connection")) { connected = true; changed.run(); }
                }
            } catch (IOException ignored) {}
            log.accept("Tunnel closed.");
            process = null; host = null; connected = false;
            changed.run();
        });
    }
    @Override public void stop() { Process p = process; if (p != null) p.destroy(); }

    /** Writes join scripts for Windows, macOS and Linux that friends can run without installing anything. */
    static void writeJoinScripts(Path dir, String host) throws IOException {
        if (!HOST.matcher(host).matches()) throw new IOException("Invalid hostname");
        Files.createDirectories(dir);
        String base = "https://github.com/cloudflare/cloudflared/releases/latest/download/";
        Files.writeString(dir.resolve("join-windows.bat"), String.join("\r\n",
                "@echo off", "title Join Minigames", "cd /d \"%~dp0\"", "set CF=cloudflared", "where cloudflared >nul 2>nul && goto run", "set CF=\"%~dp0cloudflared.exe\"",
                "if exist %CF% goto run", "echo Downloading cloudflared from Cloudflare...", "curl -fL -o cloudflared.exe " + base + "cloudflared-windows-amd64.exe", "if errorlevel 1 (echo Download failed & pause & exit /b 1)",
                ":run", "echo.", "echo  Open Minecraft and join:  localhost:25570", "echo  Keep this window open while you play.", "echo.",
                "%CF% access tcp --hostname " + host + " --url 127.0.0.1:25570", "pause", ""));
        Path sh = dir.resolve("join-mac-linux.sh");
        Files.writeString(sh, """
                #!/bin/sh
                # Connects this computer to the Minigames server.
                cd "$(dirname "$0")" || exit 1
                CF=cloudflared
                if ! command -v cloudflared >/dev/null 2>&1; then
                  CF=./cloudflared
                  if [ ! -x "$CF" ]; then
                    case "$(uname -m)" in x86_64|amd64) A=amd64 ;; *) A=arm64 ;; esac
                    echo "Downloading cloudflared from Cloudflare..."
                    if [ "$(uname -s)" = Darwin ]; then
                      curl -fL "%1$scloudflared-darwin-$A.tgz" | tar xz || exit 1
                    else
                      curl -fL -o cloudflared "%1$scloudflared-linux-$A" || exit 1
                    fi
                    chmod +x cloudflared
                  fi
                fi
                echo
                echo " Open Minecraft and join:  localhost:25570"
                echo " Keep this window open while you play."
                echo
                exec "$CF" access tcp --hostname %2$s --url 127.0.0.1:25570
                """.formatted(base, host));
        sh.toFile().setExecutable(true);
    }
}
