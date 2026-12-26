package dev.minigames.panel;

import com.google.gson.*;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;

/** Panel preferences, stored in panel.json next to the server folder. */
final class Settings {
    static final Path ROOT = Path.of(System.getProperty("minigames.home", ".")).toAbsolutePath().normalize();
    static final Path SERVER = ROOT.resolve("server");
    private static final Path FILE = ROOT.resolve("panel.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    int ramMb = 3072;
    boolean autoRestart = true;
    boolean startTunnelWithServer = false;
    boolean otherVersions = true;
    /** "e4mc" gives a plain address; "cloudflare" needs a join file. */
    String shareWith = "e4mc";
    /** Set only when the user has their own Cloudflare tunnel. */
    String tunnelToken = "", tunnelHostname = "";

    static Settings load() {
        try { if (Files.exists(FILE)) { Settings s = GSON.fromJson(Files.readString(FILE), Settings.class); if (s != null) return s; } }
        catch (IOException | JsonParseException e) { System.err.println("panel.json could not be read, using defaults: " + e.getMessage()); }
        return new Settings();
    }
    void save() {
        try {
            if (!Files.exists(FILE)) Files.createFile(FILE);
            try { Files.setPosixFilePermissions(FILE, PosixFilePermissions.fromString("rw-------")); } catch (UnsupportedOperationException ignored) {} // holds the tunnel token
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) { System.err.println("Could not save panel.json: " + e.getMessage()); }
    }
}
