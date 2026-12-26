package dev.minigames.panel;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.*;
import java.util.Properties;

/** server.properties access. */
final class Props {
    private static final Path FILE = Settings.SERVER.resolve("server.properties");
    static Properties load() {
        Properties p = new Properties();
        if (Files.exists(FILE)) try (Reader r = Files.newBufferedReader(FILE)) { p.load(r); } catch (IOException e) { System.err.println(e.getMessage()); }
        return p;
    }
    static void save(Properties p) throws IOException { try (Writer w = Files.newBufferedWriter(FILE)) { p.store(w, "Minecraft server properties"); } }
    static int port() { try { return Integer.parseInt(load().getProperty("server-port", "25565").trim()); } catch (NumberFormatException e) { return 25565; } }
}
