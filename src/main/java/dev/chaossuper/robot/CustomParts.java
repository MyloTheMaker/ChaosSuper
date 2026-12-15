package dev.chaossuper.robot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Custom robot parts: Blockbench models (.bbmodel) imported at a Robot Workshop, stored on the server in
 * config/chaossuper/robot_parts/&lt;slot&gt;/&lt;name&gt;.json, and sent to players when their game needs to draw one.
 * Server owners can also drop .bbmodel files straight into those folders (then /chaossuper parts reload).
 */
public final class CustomParts {
    private CustomParts() {}

    public static final String[] SLOTS = RobotDesign.CUSTOM_SLOTS;

    /** A part as listed to clients. */
    public record Info(String id, String name, int slot, boolean tint, String owner, int hash) {}

    private record Stored(Info info, byte[] gz) {}

    private static final Map<String, Stored> PARTS = new LinkedHashMap<>();
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static MinecraftServer server;

    private static final class Upload {
        String name;
        int slot, total;
        boolean tint;
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        int next;
    }

    // ------------------------------------------------------------------ payloads

    /** S2C: every part on the server. */
    public record IndexPayload(List<Info> parts, boolean canImport) implements CustomPayload {
        public static final Id<IndexPayload> ID = new Id<>(ChaosSuper.id("part_index"));
        public static final PacketCodec<RegistryByteBuf, IndexPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.parts().size());
            for (Info i : p.parts()) {
                b.writeString(i.id());
                b.writeString(i.name());
                b.writeVarInt(i.slot());
                b.writeBoolean(i.tint());
                b.writeString(i.owner());
                b.writeInt(i.hash());
            }
            b.writeBoolean(p.canImport());
        }, b -> {
            int n = Math.min(b.readVarInt(), 4096);
            List<Info> l = new ArrayList<>();
            for (int k = 0; k < n; k++) l.add(new Info(b.readString(), b.readString(), b.readVarInt(), b.readBoolean(), b.readString(), b.readInt()));
            return new IndexPayload(l, b.readBoolean());
        });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: please send me this part. */
    public record RequestPayload(String id) implements CustomPayload {
        public static final Id<RequestPayload> ID = new Id<>(ChaosSuper.id("part_request"));
        public static final PacketCodec<RegistryByteBuf, RequestPayload> CODEC = PacketCodec.of((p, b) -> b.writeString(p.id()), b -> new RequestPayload(b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: a part's model (gzipped .bbmodel JSON). */
    public record DataPayload(String id, byte[] gz) implements CustomPayload {
        public static final Id<DataPayload> ID = new Id<>(ChaosSuper.id("part_data"));
        public static final PacketCodec<RegistryByteBuf, DataPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeString(p.id()); b.writeByteArray(p.gz()); }, b -> new DataPayload(b.readString(), b.readByteArray(1 << 20)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: one piece of an import (they're split to fit the client's packet size limit). */
    public record UploadPayload(String name, int slot, boolean tint, int index, int total, byte[] chunk) implements CustomPayload {
        public static final Id<UploadPayload> ID = new Id<>(ChaosSuper.id("part_upload"));
        public static final PacketCodec<RegistryByteBuf, UploadPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeString(p.name()); b.writeVarInt(p.slot()); b.writeBoolean(p.tint()); b.writeVarInt(p.index()); b.writeVarInt(p.total());
            b.writeByteArray(p.chunk());
        }, b -> new UploadPayload(b.readString(64), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readByteArray(30000)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static final int CHUNK = 28000;

    // ------------------------------------------------------------------ storage

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("chaossuper").resolve("robot_parts");
    }

    public static String clean(String name) {
        String s = name.toLowerCase(java.util.Locale.ROOT).replaceAll("\\.bbmodel$", "").replaceAll("[^a-z0-9_]", "_").replaceAll("_+", "_");
        s = s.replaceAll("^_|_$", "");
        if (s.length() > 32) s = s.substring(0, 32);
        return s.isEmpty() ? "part" : s;
    }

    public static boolean exists(String id) {
        return PARTS.containsKey(id);
    }

    /** Parts packed into the mod itself (the repo's bundled_parts folder): always there, can't be deleted in game. */
    private static void loadBundled() {
        String base = "/assets/chaossuper/bundled_parts/";
        try (var in = CustomParts.class.getResourceAsStream(base + "index.json")) {
            if (in == null) return;
            for (JsonElement e : JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonArray()) {
                String path = e.getAsString();
                int cut = path.indexOf('/');
                if (cut < 0) continue;
                int slot = java.util.Arrays.asList(SLOTS).indexOf(path.substring(0, cut));
                if (slot < 0) continue;
                try (var f = CustomParts.class.getResourceAsStream(base + path)) {
                    if (f == null) continue;
                    JsonObject model = JsonParser.parseString(new String(f.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                    String err = validate(model);
                    if (err != null) {
                        ChaosSuper.LOGGER.warn("Skipping bundled robot part {}: {}", path, err);
                        continue;
                    }
                    String name = clean(path.substring(cut + 1));
                    String id = SLOTS[slot] + "/" + name;
                    byte[] gz = gzip(model.toString().getBytes(StandardCharsets.UTF_8));
                    PARTS.put(id, new Stored(new Info(id, name, slot, greyscale(model), BUNDLED, java.util.Arrays.hashCode(gz)), gz));
                } catch (Exception ex) {
                    ChaosSuper.LOGGER.warn("Couldn't read bundled robot part {}", path, ex);
                }
            }
        } catch (Exception ex) {
            ChaosSuper.LOGGER.warn("Couldn't read the bundled robot part list", ex);
        }
    }

    /** Owner name for parts packed into the mod. */
    public static final String BUNDLED = "(built in)";

    /** A part whose first texture is all greys takes the robot's paint colours. */
    static boolean greyscale(JsonObject model) {
        try {
            String src = model.getAsJsonArray("textures").get(0).getAsJsonObject().get("source").getAsString();
            byte[] png = java.util.Base64.getDecoder().decode(src.substring(src.indexOf(',') + 1));
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new ByteArrayInputStream(png));
            if (img == null) return false;
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int c = img.getRGB(x, y);
                    if ((c >>> 24) < 16) continue;
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                    if (Math.abs(r - g) > 6 || Math.abs(g - b) > 6) return false;
                }
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /** Loads every stored part (and any .bbmodel dropped into the folders). */
    public static void reload() {
        PARTS.clear();
        loadBundled();
        for (int slot = 0; slot < SLOTS.length; slot++) {
            Path d = dir().resolve(SLOTS[slot]);
            if (!Files.isDirectory(d)) continue;
            try (var files = Files.list(d)) {
                for (Path f : files.sorted().toList()) {
                    String fn = f.getFileName().toString();
                    if (!fn.endsWith(".json") && !fn.endsWith(".bbmodel")) continue;
                    try {
                        String text = Files.readString(f, StandardCharsets.UTF_8);
                        JsonObject root = JsonParser.parseString(text).getAsJsonObject();
                        boolean wrapped = root.has("bbmodel");
                        JsonObject model = wrapped ? root.getAsJsonObject("bbmodel") : root;
                        String name = clean(fn.replaceAll("\\.(json|bbmodel)$", ""));
                        String id = SLOTS[slot] + "/" + name;
                        boolean tint = wrapped && root.has("tint") && root.get("tint").getAsBoolean();
                        String owner = wrapped && root.has("owner") ? root.get("owner").getAsString() : "";
                        String err = validate(model);
                        if (err != null) {
                            ChaosSuper.LOGGER.warn("Skipping robot part {}: {}", f, err);
                            continue;
                        }
                        byte[] gz = gzip(model.toString().getBytes(StandardCharsets.UTF_8));
                        PARTS.put(id, new Stored(new Info(id, name, slot, tint, owner, java.util.Arrays.hashCode(gz)), gz));
                    } catch (Exception ex) {
                        ChaosSuper.LOGGER.warn("Couldn't read robot part {}", f, ex);
                    }
                }
            } catch (IOException ex) {
                ChaosSuper.LOGGER.warn("Couldn't list robot parts in {}", d, ex);
            }
        }
        ChaosSuper.LOGGER.info("[ChaosSuper] {} custom robot part(s) loaded", PARTS.size());
    }

    /** Null if this looks like a usable Blockbench model, else what's wrong. */
    static String validate(JsonObject m) {
        if (!m.has("elements") || !m.get("elements").isJsonArray()) return "no cubes (is it a .bbmodel?)";
        int cubes = 0;
        for (JsonElement e : m.getAsJsonArray("elements")) {
            if (e.isJsonObject() && (!e.getAsJsonObject().has("type") || "cube".equals(e.getAsJsonObject().get("type").getAsString()))) cubes++;
        }
        if (cubes == 0) return "no cubes";
        if (cubes > 1024) return "too many cubes (" + cubes + ", the most is 1024)";
        if (!m.has("textures") || m.getAsJsonArray("textures").isEmpty()) return "no texture (save it with the texture embedded)";
        for (JsonElement t : m.getAsJsonArray("textures")) {
            JsonObject o = t.getAsJsonObject();
            if (!o.has("source") || !o.get("source").getAsString().startsWith("data:image/png;base64,")) {
                return "a texture isn't embedded (in Blockbench, the texture must be saved inside the model)";
            }
        }
        return null;
    }

    static byte[] gzip(byte[] raw) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(o)) {
            z.write(raw);
        }
        return o.toByteArray();
    }

    public static byte[] gunzip(byte[] gz, int limit) throws IOException {
        try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(gz))) {
            byte[] out = z.readNBytes(limit + 1);
            if (out.length > limit) throw new IOException("part too big");
            return out;
        }
    }

    // ------------------------------------------------------------------ server side

    private static boolean canImport(ServerPlayerEntity p) {
        Config.Robots c = Config.get().robots;
        return c.enabled && c.customParts && p.hasPermissionLevel(c.importPermissionLevel);
    }

    public static void sendIndex(ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, IndexPayload.ID)) return;
        List<Info> l = new ArrayList<>();
        if (Config.get().robots.customParts) for (Stored s : PARTS.values()) l.add(s.info());
        ServerPlayNetworking.send(p, new IndexPayload(l, canImport(p)));
    }

    public static void broadcastIndex() {
        if (server == null) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) sendIndex(p);
    }

    private static void request(ServerPlayerEntity p, String id) {
        Stored s = PARTS.get(id);
        if (s != null && Config.get().robots.customParts) ServerPlayNetworking.send(p, new DataPayload(id, s.gz()));
    }

    private static void upload(ServerPlayerEntity p, UploadPayload msg) {
        if (!canImport(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.part.no_permission").formatted(Formatting.RED), false);
            return;
        }
        Config.Robots c = Config.get().robots;
        int limit = Math.max(16, c.maxPartKilobytes) * 1024;
        if (msg.slot() < 0 || msg.slot() >= SLOTS.length || msg.total() <= 0 || (long) msg.total() * CHUNK > limit + CHUNK) {
            p.sendMessage(Text.translatable("message.chaossuper.part.too_big", c.maxPartKilobytes).formatted(Formatting.RED), false);
            UPLOADS.remove(p.getUuid());
            return;
        }
        Upload u = UPLOADS.get(p.getUuid());
        if (msg.index() == 0 || u == null) {
            u = new Upload();
            u.name = clean(msg.name());
            u.slot = msg.slot();
            u.tint = msg.tint();
            u.total = msg.total();
            UPLOADS.put(p.getUuid(), u);
        }
        if (msg.index() != u.next) {
            UPLOADS.remove(p.getUuid());
            return;
        }
        u.data.writeBytes(msg.chunk());
        u.next++;
        if (u.data.size() > limit) {
            UPLOADS.remove(p.getUuid());
            p.sendMessage(Text.translatable("message.chaossuper.part.too_big", c.maxPartKilobytes).formatted(Formatting.RED), false);
            return;
        }
        if (u.next < u.total) return;
        UPLOADS.remove(p.getUuid());
        finish(p, u);
    }

    private static void finish(ServerPlayerEntity p, Upload u) {
        Config.Robots c = Config.get().robots;
        String id = SLOTS[u.slot] + "/" + u.name;
        try {
            byte[] raw = gunzip(u.data.toByteArray(), Math.max(16, c.maxPartKilobytes) * 1024 * 4);
            JsonObject model = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
            String err = validate(model);
            if (err != null) {
                p.sendMessage(Text.translatable("message.chaossuper.part.invalid", err).formatted(Formatting.RED), false);
                return;
            }
            Stored old = PARTS.get(id);
            String me = p.getGameProfile().getName();
            if (old != null && BUNDLED.equals(old.info().owner())) {
                p.sendMessage(Text.translatable("message.chaossuper.part.taken", id).formatted(Formatting.RED), false);
                return;
            }
            if (old != null && !old.info().owner().equals(me) && !p.hasPermissionLevel(2)) {
                p.sendMessage(Text.translatable("message.chaossuper.part.taken", id).formatted(Formatting.RED), false);
                return;
            }
            if (old == null) {
                long mine = PARTS.values().stream().filter(s -> s.info().owner().equals(me)).count();
                if (PARTS.size() >= c.maxParts || mine >= c.maxPartsPerPlayer && !p.hasPermissionLevel(2)) {
                    p.sendMessage(Text.translatable("message.chaossuper.part.full").formatted(Formatting.RED), false);
                    return;
                }
            }
            JsonObject wrap = new JsonObject();
            wrap.addProperty("owner", me);
            wrap.addProperty("tint", u.tint);
            wrap.add("bbmodel", model);
            Path d = dir().resolve(SLOTS[u.slot]);
            Files.createDirectories(d);
            Files.writeString(d.resolve(u.name + ".json"), wrap.toString(), StandardCharsets.UTF_8);
            Path raw2 = d.resolve(u.name + ".bbmodel");
            Files.deleteIfExists(raw2);
            byte[] gz = gzip(model.toString().getBytes(StandardCharsets.UTF_8));
            PARTS.put(id, new Stored(new Info(id, u.name, u.slot, u.tint, me, java.util.Arrays.hashCode(gz)), gz));
            p.sendMessage(Text.translatable("message.chaossuper.part.imported", id).formatted(Formatting.GREEN), false);
            ChaosSuper.LOGGER.info("[ChaosSuper] {} imported robot part {}", me, id);
            broadcastIndex();
        } catch (Exception ex) {
            p.sendMessage(Text.translatable("message.chaossuper.part.invalid", ex.getMessage() == null ? "unreadable" : ex.getMessage())
                .formatted(Formatting.RED), false);
        }
    }

    /** /chaossuper parts delete: removes a part (its owner or an operator). */
    public static boolean delete(String id, ServerPlayerEntity by) {
        Stored s = PARTS.get(id);
        if (s == null || BUNDLED.equals(s.info().owner())) return false;
        if (by != null && !by.hasPermissionLevel(2) && !s.info().owner().equals(by.getGameProfile().getName())) return false;
        PARTS.remove(id);
        Path d = dir().resolve(SLOTS[s.info().slot()]);
        try {
            Files.deleteIfExists(d.resolve(s.info().name() + ".json"));
            Files.deleteIfExists(d.resolve(s.info().name() + ".bbmodel"));
        } catch (IOException ex) {
            ChaosSuper.LOGGER.warn("Couldn't delete robot part file for {}", id, ex);
        }
        broadcastIndex();
        return true;
    }

    public static List<String> ids() {
        return new ArrayList<>(PARTS.keySet());
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(IndexPayload.ID, IndexPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DataPayload.ID, DataPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(UploadPayload.ID, UploadPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (msg, ctx) -> request(ctx.player(), msg.id()));
        ServerPlayNetworking.registerGlobalReceiver(UploadPayload.ID, (msg, ctx) -> upload(ctx.player(), msg));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            reload();
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, srv) -> sendIndex(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> UPLOADS.remove(h.player.getUuid()));
    }
}
