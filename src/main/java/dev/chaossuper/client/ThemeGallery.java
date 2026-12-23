package dev.chaossuper.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The online Super theme gallery: themes.json next to the animation gallery's index. Browse, listen, download and
 * upload, all in game; uploads go through the same relay as animations and appear after the gallery's check.
 */
public final class ThemeGallery {
    private ThemeGallery() {}

    /** Biggest theme you can share (the relay's limit is a little higher). */
    public static final long MAX_BYTES = 8L * 1024 * 1024;
    /** Size of each upload piece (the free relay allows 2 MB per file). */
    private static final int PART = 1_900_000;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL).build();

    public record Entry(String name, String author, String tags, String description, String file, long size) {
        public String stem() {
            String f = file.substring(file.lastIndexOf('/') + 1);
            return f.endsWith(".ogg") ? f.substring(0, f.length() - 4) : f;
        }

        public boolean matches(String q) {
            return q == null || q.isBlank() || (name + " " + author + " " + tags + " " + description).toLowerCase(Locale.ROOT)
                .contains(q.toLowerCase(Locale.ROOT));
        }
    }

    private static volatile List<Entry> entries = List.of();
    public static volatile String status = "Not loaded yet";
    private static CompletableFuture<Void> loading;

    public static List<Entry> entries() {
        return entries;
    }

    private static HttpRequest.Builder req(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).header("User-Agent", "ChaosSuper-mod");
    }

    public static synchronized CompletableFuture<Void> refresh() {
        if (loading != null && !loading.isDone()) return loading;
        status = "Loading...";
        String url = AnimGallery.base() + "themes.json?t=" + System.currentTimeMillis() / 30000;
        loading = HTTP.sendAsync(req(url).GET().build(), HttpResponse.BodyHandlers.ofString()).thenAccept(r -> {
            if (r.statusCode() == 404) { entries = List.of(); status = "No themes shared yet - be the first!"; return; }
            if (r.statusCode() / 100 != 2) { status = "Couldn't load the gallery (HTTP " + r.statusCode() + ")"; return; }
            List<Entry> out = new ArrayList<>();
            JsonArray a = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("themes");
            for (JsonElement el : a) {
                JsonObject o = el.getAsJsonObject();
                out.add(new Entry(s(o, "name"), s(o, "author"), s(o, "tags"), s(o, "description"), s(o, "file"),
                    o.has("size") ? o.get("size").getAsLong() : 0));
            }
            entries = out;
            status = out.size() + " theme" + (out.size() == 1 ? "" : "s") + " online";
        }).exceptionally(e -> { status = "Couldn't reach the gallery"; return null; });
        return loading;
    }

    public static CompletableFuture<Void> refreshIfEmpty() {
        return entries.isEmpty() ? refresh() : CompletableFuture.completedFuture(null);
    }

    private static String s(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    public static boolean downloaded(Entry e) {
        return CustomThemes.has(e.stem());
    }

    /** Saves a gallery theme into your themes folder (as its gallery name, so everyone's copies match). */
    public static CompletableFuture<Boolean> download(Entry e) {
        if (downloaded(e)) return CompletableFuture.completedFuture(true);
        if (!e.file().matches("themes/[a-z0-9_]+\\.ogg")) return CompletableFuture.completedFuture(false);
        return HTTP.sendAsync(req(AnimGallery.base() + e.file()).GET().build(), HttpResponse.BodyHandlers.ofByteArray()).thenApply(r -> {
            byte[] b = r.body();
            if (r.statusCode() / 100 != 2 || b.length < 4 || b.length > MAX_BYTES + 1024 * 1024 || b[0] != 'O' || b[1] != 'g' || b[2] != 'g' || b[3] != 'S') return false;
            try {
                Files.createDirectories(CustomThemes.folder());
                Path tmp = CustomThemes.folder().resolve(e.stem() + ".part");
                Files.write(tmp, b);
                Files.move(tmp, CustomThemes.file(e.stem()), StandardCopyOption.REPLACE_EXISTING);
                return true;
            } catch (Exception ex) {
                return false;
            }
        }).exceptionally(ex -> false);
    }

    /** Sends one of your theme files to the gallery, straight from the game, under your Minecraft name. */
    public static CompletableFuture<String> share(String file, String name, String tags, String description) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        String author = mc.getSession() != null ? mc.getSession().getUsername() : "player";
        return CompletableFuture.supplyAsync(() -> {
            try {
                Path p = CustomThemes.file(file);
                long size = Files.size(p);
                if (size > MAX_BYTES) return "That file is too big to share (8 MB max). Try a lower quality .ogg.";
                byte[] head = new byte[4];
                try (var in = Files.newInputStream(p)) { in.read(head); }
                if (!new String(head, StandardCharsets.US_ASCII).equals("OggS")) return "Only .ogg (Ogg Vorbis) files can be shared.";
                JsonObject o = new JsonObject();
                o.addProperty("kind", "theme");
                o.addProperty("name", CustomThemes.clean(name));
                o.addProperty("author", author);
                o.addProperty("tags", tags == null ? "" : tags);
                o.addProperty("description", description == null ? "" : description);
                o.addProperty("rights", true);
                // the free relay takes files up to 2 MB, so bigger themes go up in pieces the gallery check joins back together
                byte[] all = Files.readAllBytes(p);
                int n = (int) Math.max(1, (all.length + PART - 1) / PART);
                String id = Long.toHexString(new java.util.Random().nextLong() & 0xFFFFFFFFFFFFL);
                for (int i = 0; i < n; i++) {
                    JsonObject part = o.deepCopy();
                    part.addProperty("id", id);
                    part.addProperty("i", i);
                    part.addProperty("n", n);
                    String meta = Base64.getEncoder().encodeToString(part.toString().getBytes(StandardCharsets.UTF_8));
                    byte[] chunk = java.util.Arrays.copyOfRange(all, i * PART, Math.min(all.length, (i + 1) * PART));
                    HttpRequest r = req(ClientConfig.v.galleryUploadUrl).timeout(Duration.ofSeconds(120))
                        .header("Filename", CustomThemes.clean(name) + ".part" + i).header("Title", "theme " + CustomThemes.clean(name) + " " + (i + 1) + "/" + n)
                        .header("Message", "themepart:" + meta)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(chunk)).build();
                    HttpResponse<String> resp = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
                    if (resp.statusCode() == 413) return "Upload failed: the relay's limit for now is reached (about 20 MB per 3 hours). Try again later.";
                    if (resp.statusCode() == 429) return "Upload failed: too many uploads right now. Try again in a few minutes.";
                    if (resp.statusCode() / 100 != 2) return "Upload failed (HTTP " + resp.statusCode() + ") on part " + (i + 1) + " of " + n + ". Try again later.";
                }
                return "Sent! If it passes the checks it'll be in the gallery in about 5 minutes.";
            } catch (Exception e) {
                return "Upload failed: " + e.getMessage();
            }
        });
    }
}
