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
                JsonObject root = JsonParser.parseString(get(indexUrl())).getAsJsonObject();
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
     * Sharing: copies the animation to the clipboard and opens the gallery's submission form in the browser
     * (name and slot filled in; the animation too, if it's short enough to fit in a link).
     */
    public static void share(CustomAnims.Clip clip, String slot) {
        String json = clip.toJson();
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        mc.keyboard.setClipboard(json);
        String custom = ClientConfig.v.galleryShareUrl;
        if (custom != null && !custom.isBlank()) { net.minecraft.util.Util.getOperatingSystem().open(custom.trim()); return; }
        if (gitlab()) { // a GitLab issue with the details filled in, in the layout the gallery's import job reads
            String desc = "Name: " + clip.name + "\nSlot: " + slot + "\nTags: \nDescription: \n\n```json\n" + json + "\n```\n";
            String gl = "https://gitlab.com/" + project() + "/-/issues/new?issue[title]=" + enc("[Animation] " + clip.name)
                + "&issue[description]=" + enc(desc);
            if (gl.length() > 7000) gl = "https://gitlab.com/" + project() + "/-/issues/new?issue[title]=" + enc("[Animation] " + clip.name)
                + "&issue[description]=" + enc("Name: " + clip.name + "\nSlot: " + slot + "\nTags: \nDescription: \n\n(paste the animation from your clipboard here, inside ```json ... ```)\n");
            net.minecraft.util.Util.getOperatingSystem().open(gl);
            return;
        }
        String base = "https://github.com/" + repo() + "/issues/new?template=submit.yml"
            + "&title=" + enc("[Animation] " + clip.name)
            + "&anim_name=" + enc(clip.name) + "&slot=" + enc(slot);
        String url = base + "&animation=" + enc(json);
        if (url.length() > 7000) url = base; // too long for a link: it's on the clipboard to paste
        net.minecraft.util.Util.getOperatingSystem().open(url);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
