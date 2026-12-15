package dev.chaossuper.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.robot.CustomParts;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Custom robot parts on the client: the server's list, and each part's model, fetched when first needed and turned
 * into ready-to-draw quads (Blockbench's y-up pixels converted into the robot model's space) with their textures.
 */
public final class ClientParts {
    private ClientParts() {}

    /** One textured quad: 4 corners (model space, blocks) and their UVs (0..1). */
    public record Quad(float[] pos, float[] uv, float nx, float ny, float nz, int texture) {}

    /** A loaded part: quads plus one texture per Blockbench texture (some of them glow). */
    public record Part(List<Quad> quads, Identifier[] textures, boolean[] glow) {}

    public static final Map<String, CustomParts.Info> INDEX = new HashMap<>();
    public static boolean canImport;
    private static final Map<String, Part> LOADED = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();
    private static final List<Identifier> REGISTERED = new ArrayList<>();

    /** The part (or null while it's on its way / if it doesn't exist). */
    public static Part get(String id) {
        if (id == null || id.isEmpty() || !INDEX.containsKey(id)) return null;
        Part p = LOADED.get(id);
        if (p == null && ASKED.add(id)) ClientPlayNetworking.send(new CustomParts.RequestPayload(id));
        return p;
    }

    public static List<CustomParts.Info> forSlot(int slot) {
        List<CustomParts.Info> l = new ArrayList<>();
        for (CustomParts.Info i : INDEX.values()) if (i.slot() == slot) l.add(i);
        l.sort((a, b) -> a.name().compareTo(b.name()));
        return l;
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CustomParts.IndexPayload.ID, (msg, ctx) -> {
            Map<String, Integer> old = new HashMap<>();
            for (var e : INDEX.entrySet()) old.put(e.getKey(), e.getValue().hash());
            INDEX.clear();
            for (CustomParts.Info i : msg.parts()) INDEX.put(i.id(), i);
            canImport = msg.canImport();
            // anything that changed is fetched again
            for (String id : new ArrayList<>(LOADED.keySet())) {
                CustomParts.Info now = INDEX.get(id);
                if (now == null || !Integer.valueOf(now.hash()).equals(old.get(id))) {
                    LOADED.remove(id);
                    ASKED.remove(id);
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(CustomParts.DataPayload.ID, (msg, ctx) -> {
            try {
                byte[] raw = CustomParts.gunzip(msg.gz(), 16 << 20);
                LOADED.put(msg.id(), parse(msg.id(), JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject()));
            } catch (Exception ex) {
                ChaosSuper.LOGGER.warn("Couldn't load robot part {}", msg.id(), ex);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
            INDEX.clear();
            LOADED.clear();
            ASKED.clear();
            for (Identifier id : REGISTERED) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
            REGISTERED.clear();
        }));
    }

    // ------------------------------------------------------------------ Blockbench model -> quads

    private static float f(JsonArray a, int i) {
        return a != null && a.size() > i ? a.get(i).getAsFloat() : 0f;
    }

    /** Rotation about an origin, Blockbench style (Euler order ZYX, degrees), in Blockbench space. */
    private static Matrix4f rot(JsonArray origin, JsonArray rotation) {
        Matrix4f m = new Matrix4f();
        if (rotation == null) return m;
        float ox = f(origin, 0), oy = f(origin, 1), oz = f(origin, 2);
        m.translate(ox, oy, oz);
        m.rotateZ((float) Math.toRadians(f(rotation, 2)));
        m.rotateY((float) Math.toRadians(f(rotation, 1)));
        m.rotateX((float) Math.toRadians(f(rotation, 0)));
        m.translate(-ox, -oy, -oz);
        return m;
    }

    private static Part parse(String id, JsonObject m) {
        // textures (embedded PNGs)
        JsonArray texs = m.getAsJsonArray("textures");
        int n = Math.min(texs.size(), 8);
        Identifier[] ids = new Identifier[n];
        boolean[] glow = new boolean[n];
        for (int i = 0; i < n; i++) {
            JsonObject t = texs.get(i).getAsJsonObject();
            String src = t.get("source").getAsString();
            byte[] png = Base64.getDecoder().decode(src.substring(src.indexOf(',') + 1));
            try {
                NativeImage img = NativeImage.read(png);
                if (img.getWidth() > 1024 || img.getHeight() > 1024) {
                    img.close();
                    throw new IllegalArgumentException("texture too big");
                }
                Identifier tid = ChaosSuper.id("robot_part/" + id.replace('/', '_') + "_" + i + "_" + Integer.toHexString(src.hashCode()));
                MinecraftClient.getInstance().getTextureManager().registerTexture(tid, new NativeImageBackedTexture(img));
                REGISTERED.add(tid);
                ids[i] = tid;
            } catch (Exception ex) {
                ChaosSuper.LOGGER.warn("Bad texture in robot part {}", id, ex);
                ids[i] = ChaosSuper.id("textures/entity/comet_robot.png");
            }
            String name = t.has("name") ? t.get("name").getAsString().toLowerCase(java.util.Locale.ROOT) : "";
            glow[i] = name.contains("glow") || name.contains("emissive");
        }
        float uw = 16, uh = 16;
        if (m.has("resolution")) {
            uw = m.getAsJsonObject("resolution").get("width").getAsFloat();
            uh = m.getAsJsonObject("resolution").get("height").getAsFloat();
        }
        // group transforms (the outliner), so rotated groups come out right
        Map<String, Matrix4f> groupOf = new HashMap<>();
        if (m.has("outliner")) for (JsonElement g : m.getAsJsonArray("outliner")) walk(g, new Matrix4f(), groupOf);
        List<Quad> quads = new ArrayList<>();
        for (JsonElement ee : m.getAsJsonArray("elements")) {
            JsonObject e = ee.getAsJsonObject();
            if (e.has("type") && !"cube".equals(e.get("type").getAsString())) continue;
            if (e.has("visibility") && !e.get("visibility").getAsBoolean()) continue;
            float inf = e.has("inflate") ? e.get("inflate").getAsFloat() : 0f;
            JsonArray from = e.getAsJsonArray("from"), to = e.getAsJsonArray("to");
            float x0 = Math.min(f(from, 0), f(to, 0)) - inf, x1 = Math.max(f(from, 0), f(to, 0)) + inf;
            float y0 = Math.min(f(from, 1), f(to, 1)) - inf, y1 = Math.max(f(from, 1), f(to, 1)) + inf;
            float z0 = Math.min(f(from, 2), f(to, 2)) - inf, z1 = Math.max(f(from, 2), f(to, 2)) + inf;
            Matrix4f mat = new Matrix4f();
            String uuid = e.has("uuid") ? e.get("uuid").getAsString() : "";
            if (groupOf.containsKey(uuid)) mat.set(groupOf.get(uuid));
            mat.mul(rot(e.getAsJsonArray("origin"), e.getAsJsonArray("rotation")));
            JsonObject faces = e.getAsJsonObject("faces");
            if (faces == null) continue;
            float[][][] corners = {
                {{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}}, // north
                {{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}}, // south
                {{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}}, // east
                {{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}}, // west
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, // up
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}}, // down
            };
            String[] names = {"north", "south", "east", "west", "up", "down"};
            for (int fi = 0; fi < 6; fi++) {
                JsonObject face = faces.getAsJsonObject(names[fi]);
                if (face == null || !face.has("uv") || face.get("texture") == null || face.get("texture").isJsonNull()) continue;
                int tex = face.get("texture").getAsInt();
                if (tex < 0 || tex >= n) continue;
                JsonArray uv = face.getAsJsonArray("uv");
                float u1 = f(uv, 0) / uw, v1 = f(uv, 1) / uh, u2 = f(uv, 2) / uw, v2 = f(uv, 3) / uh;
                float[][] uvs = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
                int r = face.has("rotation") ? Math.floorMod(face.get("rotation").getAsInt() / 90, 4) : 0;
                float[] pos = new float[12], tx = new float[8];
                Vector3f[] w = new Vector3f[4];
                for (int k = 0; k < 4; k++) {
                    float[] c = corners[fi][k];
                    Vector3f v = mat.transformPosition(new Vector3f(c[0], c[1], c[2]));
                    // Blockbench (y up, pixels) -> model space (y down, x mirrored, blocks)
                    w[k] = new Vector3f(-v.x / 16f, -v.y / 16f, v.z / 16f);
                    pos[k * 3] = w[k].x;
                    pos[k * 3 + 1] = w[k].y;
                    pos[k * 3 + 2] = w[k].z;
                    float[] t = uvs[(k + 4 - r) % 4];
                    tx[k * 2] = t[0];
                    tx[k * 2 + 1] = t[1];
                }
                Vector3f nrm = new Vector3f(w[1]).sub(w[0]).cross(new Vector3f(w[3]).sub(w[0]));
                if (nrm.lengthSquared() > 1e-12) nrm.normalize();
                quads.add(new Quad(pos, tx, nrm.x, nrm.y, nrm.z, tex));
            }
        }
        return new Part(quads, ids, glow);
    }

    private static void walk(JsonElement node, Matrix4f parent, Map<String, Matrix4f> out) {
        if (node.isJsonPrimitive()) {
            out.put(node.getAsString(), new Matrix4f(parent));
            return;
        }
        JsonObject g = node.getAsJsonObject();
        Matrix4f m = new Matrix4f(parent).mul(rot(g.getAsJsonArray("origin"), g.getAsJsonArray("rotation")));
        if (g.has("children")) for (JsonElement c : g.getAsJsonArray("children")) walk(c, m, out);
    }
}
