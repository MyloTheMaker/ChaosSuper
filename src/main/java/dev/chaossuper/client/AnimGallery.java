package dev.chaossuper.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chaossuper.ChaosSuper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The online animation gallery: the "animations" branch of the public ChaosSuper repo, with an index.json and
 * the animation files. Browsing and downloading need no account; sharing opens a pre-filled GitHub issue in your
 * browser (the gallery's checks add it once it's approved).
 */
public final class AnimGallery {
    private AnimGallery() {}

    /** Where the gallery is: set in the client config (galleryRepo / galleryBranch, or galleryIndexUrl for any other host). */
    static String repo() {
        String r = ClientConfig.v.galleryRepo;
        return r == null || r.isBlank() ? "MyloTheMaker/ChaosSuper" : r.trim();
    }

    /** "gitlab:owner/project" means a GitLab project; anything else is a GitHub repo. */
    static boolean gitlab() {
        return repo().startsWith("gitlab:");
    }

    static String project() {
        return gitlab() ? repo().substring("gitlab:".length()) : repo();
    }

    static String branch() {
        return ClientConfig.v.galleryBranch == null || ClientConfig.v.galleryBranch.isBlank() ? "animations" : ClientConfig.v.galleryBranch.trim();
    }

    /** The folder the index and files are read from (ends with /). */
    static String base() {
        String u = ClientConfig.v.galleryIndexUrl;
        if (u != null && !u.isBlank()) return u.trim().substring(0, u.trim().lastIndexOf('/') + 1);
        if (gitlab()) return "https://gitlab.com/" + project() + "/-/raw/" + branch() + "/";
        return "https://raw.githubusercontent.com/" + project() + "/" + branch() + "/";
    }

    static String indexUrl() {
        String u = ClientConfig.v.galleryIndexUrl;
        return u != null && !u.isBlank() ? u.trim() : base() + "index.json";
    }
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL).build();

    public record Entry(String name, String slot, String author, String tags, String file, String description) {
        public boolean matches(String query, String slotFilter) {
            if (slotFilter != null && !slotFilter.isEmpty() && !slot.equals(slotFilter)) return false;
            if (query == null || query.isBlank()) return true;
            String q = query.toLowerCase(Locale.ROOT);
            return (name + " " + author + " " + tags + " " + description).toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public static volatile List<Entry> entries = List.of();
    public static volatile String status = "Not loaded yet";
    public static volatile boolean loading;

    private static String get(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
            .header("User-Agent", "ChaosSuper-mod").GET().build();
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new Exception("HTTP " + r.statusCode());
        return r.body();
    }

    /** Fetches the gallery's list (in the background). */
    public static CompletableFuture<Void> refresh() {
        loading = true;
        status = "Loading...";
        return CompletableFuture.runAsync(() -> {
            try {
                JsonObject root = JsonParser.parseString(get(indexUrl() + (indexUrl().contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis() / 30000)).getAsJsonObject();
                List<Entry> out = new ArrayList<>();
                for (var e : root.getAsJsonArray("animations")) {
                    JsonObject o = e.getAsJsonObject();
                    out.add(new Entry(s(o, "name"), s(o, "slot"), s(o, "author"), s(o, "tags"), s(o, "file"), s(o, "description")));
                }
                entries = out;
                status = out.size() + " animations online";
            } catch (Exception e) {
                status = "Couldn't reach the gallery (" + e.getMessage() + ")";
                ChaosSuper.LOGGER.info("Animation gallery unavailable: {}", e.toString());
            } finally {
                loading = false;
            }
        });
    }

    private static String s(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    /** Downloads one animation's file (in the background) and returns its text. */
    public static CompletableFuture<String> fetch(Entry e) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String path = e.file().startsWith("http") ? e.file() : base() + e.file();
                return get(path);
            } catch (Exception x) {
                throw new RuntimeException(x);
            }
        });
    }

    /** Saves a downloaded animation into your animations folder. */
    public static Path save(Entry e, String text) throws Exception {
        String safe = (e.name() + "_by_" + e.author()).replaceAll("[^A-Za-z0-9._-]+", "_");
        Path out = CustomAnims.folder().resolve(safe + ".animation.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, text);
        CustomAnims.reload();
        return out;
    }

    /**
     * Sharing, straight from the game: sends the animation (with your name, slot, tags and description) to the
     * gallery's upload relay. The gallery checks it and adds it within about 10-15 minutes. No account, no browser.
     * (If galleryShareUrl is set, that page is opened instead.)
     */
    public static CompletableFuture<String> share(CustomAnims.Clip clip, String slot, String tags, String description) {
        String custom = ClientConfig.v.galleryShareUrl;
        if (custom != null && !custom.isBlank()) {
            net.minecraft.util.Util.getOperatingSystem().open(custom.trim());
            return CompletableFuture.completedFuture("Opened the share page in your browser.");
        }
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        String author = mc.getSession() != null ? mc.getSession().getUsername() : "player";
        JsonObject o = new JsonObject();
        o.addProperty("name", clip.name);
        o.addProperty("slot", slot);
        o.addProperty("author", author);
        o.addProperty("tags", tags == null ? "" : tags);
        o.addProperty("description", description == null ? "" : description);
        o.add("animation", JsonParser.parseString(clip.toJson()));
        String body = o.toString();
        String url = ClientConfig.v.galleryUploadUrl;
        return CompletableFuture.supplyAsync(() -> {
            if (body.length() > 24000) return "That animation is too big to share (24 KB max).";
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "ChaosSuper-mod").header("Title", "animation " + clip.name)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
                HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() / 100 != 2) return "Upload failed (HTTP " + r.statusCode() + "). Try again later.";
                return "Sent! If it passes the checks it'll be in the gallery in about 15 minutes.";
            } catch (Exception e) {
                return "Upload failed: " + e.getMessage();
            }
        });
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
