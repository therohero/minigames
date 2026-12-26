package dev.minigames.panel;

import com.google.gson.*;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Consumer;

/** Downloads with checksum verification. */
final class Net {
    static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
    private static final String UA = "minigames-panel/1.0";

    static JsonElement json(String url) throws IOException, InterruptedException {
        var r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", UA).timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " from " + url);
        return JsonParser.parseString(r.body());
    }

    static void download(String url, String sha256, Path to, Consumer<String> log) throws IOException, InterruptedException {
        var r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", UA).build(), HttpResponse.BodyHandlers.ofInputStream());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " from " + url);
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        Path tmp = to.resolveSibling(to.getFileName() + ".part");
        try (InputStream in = new DigestInputStream(r.body(), md)) { Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING); }
        String got = HexFormat.of().formatHex(md.digest());
        if (!got.equalsIgnoreCase(sha256)) { Files.delete(tmp); throw new IOException("Checksum mismatch for " + to.getFileName()); }
        Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
        log.accept("Downloaded " + to.getFileName());
    }
}
