package dev.chaossuper.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chaossuper.sonic.Style;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Style presets: your whole look (colours, trail, extras, animations, form name, and Super themes per form) as one
 * thing you can save, swap, share as a short code (CS1-...), or put in the online preset gallery.
 */
public final class Presets {
    private Presets() {}

    public record Preset(String name, Style.Data data, Map<String, String> themes, Map<String, String> picked) {}

    public record Entry(String name, String author, String tags, String description, String code) {
        public boolean matches(String q) {
            return q == null || q.isBlank() || (name + " " + author + " " + tags + " " + description).toLowerCase(Locale.ROOT)
                .contains(q.toLowerCase(Locale.ROOT));
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static volatile List<Entry> online = List.of();
    public static volatile String status = "Not loaded yet";

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("chaossuper").resolve("presets");
    }

    // ------------------------------------------------------------------ what's in a preset

    public static Preset current(String name) {
        return new Preset(name, StyleClient.editing, new java.util.TreeMap<>(ClientConfig.v.formThemes), new java.util.TreeMap<>(CustomAnims.PICKED));
    }

    static JsonObject toJson(Preset p) {
        Style.Data d = p.data();
        JsonObject o = new JsonObject();
        o.addProperty("v", 1);
        o.addProperty("name", p.name());
        JsonObject s = new JsonObject();
        s.addProperty("aura", d.aura()); s.addProperty("trail", d.trail()); s.addProperty("trailColor", d.trailColor());
        s.addProperty("formName", d.formName()); s.addProperty("spinColor", d.spinColor()); s.addProperty("pose", d.pose());
        s.addProperty("transform", d.transformAnim()); s.addProperty("homing", d.homingAnim()); s.addProperty("fly", d.flyAnim());
        s.addProperty("run", d.runAnim()); s.addProperty("revert", d.revertAnim()); s.addProperty("extra", d.extra()); s.addProperty("trailSpec", d.trailSpec());
        o.add("style", s);
        JsonObject t = new JsonObject();
        p.themes().forEach(t::addProperty);
        o.add("themes", t);
        JsonObject k = new JsonObject();
        p.picked().forEach(k::addProperty);
        o.add("anims", k);
        return o;
    }

    static Preset fromJson(JsonObject o) {
        JsonObject s = o.getAsJsonObject("style");
        Style.Data def = Style.Data.DEFAULT;
        Style.Data d = new Style.Data(i(s, "aura", def.aura()), i(s, "trail", def.trail()), i(s, "trailColor", def.trailColor()),
            s.has("formName") ? s.get("formName").getAsString() : "", i(s, "spinColor", def.spinColor()), i(s, "pose", def.pose()),
            i(s, "transform", 0), i(s, "homing", 0), i(s, "fly", 0), i(s, "run", 0), i(s, "revert", 0), i(s, "extra", def.extra()),
            s.has("trailSpec") ? s.get("trailSpec").getAsString() : "").clean();
        Map<String, String> themes = new java.util.TreeMap<>(), picked = new java.util.TreeMap<>();
        if (o.has("themes")) o.getAsJsonObject("themes").entrySet().forEach(e -> themes.put(e.getKey(), e.getValue().getAsString()));
        if (o.has("anims")) o.getAsJsonObject("anims").entrySet().forEach(e -> picked.put(e.getKey(), e.getValue().getAsString()));
        return new Preset(o.has("name") ? o.get("name").getAsString() : "Preset", d, themes, picked);
    }

    private static int i(JsonObject o, String k, int d) {
        return o.has(k) ? o.get(k).getAsInt() : d;
    }

    /** Puts a preset into the Style menu (press Save there to keep it) and sets its Super themes. */
    public static void apply(Preset p) {
        StyleClient.editing = p.data();
        CustomAnims.PICKED.clear();
        CustomAnims.PICKED.putAll(p.picked());
        if (!p.themes().isEmpty()) {
            ClientConfig.v.formThemes.clear();
            p.themes().forEach((k, v) -> { if (v.length() <= 100) ClientConfig.v.formThemes.put(k, v); });
            ClientConfig.save();
            ThemeClient.sendPrefs();
        }
    }

    // ------------------------------------------------------------------ share codes

    public static String code(Preset p) {
        byte[] raw = toJson(p).toString().getBytes(StandardCharsets.UTF_8);
        Deflater def = new Deflater(Deflater.BEST_COMPRESSION);
        def.setInput(raw);
        def.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        while (!def.finished()) out.write(buf, 0, def.deflate(buf));
        def.end();
        return "CS1-" + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** Reads a share code (or null if it isn't one). */
    public static Preset parse(String code) {
        try {
            code = code.trim();
            if (!code.startsWith("CS1-") || code.length() > 6000) return null;
            byte[] z = Base64.getUrlDecoder().decode(code.substring(4));
            Inflater inf = new Inflater();
            inf.setInput(z);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                out.write(buf, 0, n);
                if (out.size() > 20000) return null;
            }
            inf.end();
            return fromJson(JsonParser.parseString(out.toString(StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ saved presets

    public static List<Preset> saved() {
        List<Preset> out = new ArrayList<>();
        try {
            Files.createDirectories(folder());
            try (Stream<Path> s = Files.list(folder())) {
                s.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
                    try { out.add(fromJson(JsonParser.parseString(Files.readString(p)).getAsJsonObject())); } catch (Exception ignored) {}
                });
            }
        } catch (Exception ignored) {}
        return out;
    }

    static String fileName(String name) {
        String f = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        return (f.isEmpty() ? "preset" : f) + ".json";
    }

    public static void save(Preset p) {
        try {
            Files.createDirectories(folder());
            Files.writeString(folder().resolve(fileName(p.name())), toJson(p).toString());
        } catch (Exception ignored) {}
    }

    public static void delete(Preset p) {
        try { Files.deleteIfExists(folder().resolve(fileName(p.name()))); } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------------ online gallery

    public static List<Entry> online() {
        return online;
    }

    public static CompletableFuture<Void> refresh() {
        status = "Loading...";
        String url = AnimGallery.base() + "presets.json?t=" + System.currentTimeMillis() / 30000;
        return HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "ChaosSuper-mod").GET().build(),
            HttpResponse.BodyHandlers.ofString()).thenAccept(r -> {
                if (r.statusCode() == 404) { online = List.of(); status = "No presets shared yet - be the first!"; return; }
                if (r.statusCode() / 100 != 2) { status = "Couldn't load presets (HTTP " + r.statusCode() + ")"; return; }
                List<Entry> out = new ArrayList<>();
                for (var el : JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("presets")) {
                    JsonObject o = el.getAsJsonObject();
                    out.add(new Entry(str(o, "name"), str(o, "author"), str(o, "tags"), str(o, "description"), str(o, "code")));
                }
                online = out;
                status = out.size() + " preset" + (out.size() == 1 ? "" : "s") + " online";
            }).exceptionally(e -> { status = "Couldn't reach the gallery"; return null; });
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    /** Shares a preset to the gallery straight from the game, under your Minecraft name. */
    public static CompletableFuture<String> share(Preset p) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        String author = mc.getSession() != null ? mc.getSession().getUsername() : "player";
        JsonObject o = new JsonObject();
        o.addProperty("kind", "preset");
        o.addProperty("name", p.name());
        o.addProperty("author", author);
        o.addProperty("code", code(p));
        String body = o.toString();
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(ClientConfig.v.galleryUploadUrl)).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "ChaosSuper-mod").header("Title", "preset " + p.name())
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() / 100 != 2) return "Upload failed (HTTP " + r.statusCode() + "). Try again later.";
                return "Sent! If it passes the checks it'll be online in about 15 minutes.";
            } catch (Exception e) {
                return "Upload failed: " + e.getMessage();
            }
        });
    }
}
