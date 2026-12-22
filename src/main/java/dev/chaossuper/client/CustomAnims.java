package dev.chaossuper.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.sonic.Style;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Custom animations made in Blockbench. Put a Blockbench project (.bbmodel) or a Bedrock animation file
 * (.animation.json) in config/chaossuper/animations. Each animation named after a slot shows up in the Style menu
 * for that slot: transform.*, homing.*, fly.*, run.*, revert.* or victory.* (e.g. "victory.backflip").
 * Animations without a slot prefix are offered for every slot. Bones: head, body, rightArm, leftArm, rightLeg, leftLeg
 * (rotation only). Saved choices are sent to the server, so everyone sees them.
 * The template (Style > Animations > Export template) has the player model with every built-in animation in it.
 */
public final class CustomAnims {
    private CustomAnims() {}

    public static final String[] SLOTS = {"transform", "homing", "fly", "run", "revert", "victory"};
    private static final String[] BONES = {"head", "body", "rightarm", "leftarm", "rightleg", "leftleg"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** One animation: per bone, rotation keyframes (seconds -> degrees, Bedrock convention). */
    public static final class Clip {
        public final String name;
        public final float length;
        public final boolean loop;
        final Map<String, TreeMap<Float, float[]>> bones = new HashMap<>();

        Clip(String name, float length, boolean loop) {
            this.name = name;
            this.length = Math.max(0.05f, length);
            this.loop = loop;
        }

        float[] at(String bone, float time) {
            TreeMap<Float, float[]> k = bones.get(bone);
            if (k == null || k.isEmpty()) return null;
            var lo = k.floorEntry(time);
            var hi = k.ceilingEntry(time);
            if (lo == null) return hi.getValue();
            if (hi == null || hi.getKey().equals(lo.getKey())) return lo.getValue();
            float f = (time - lo.getKey()) / (hi.getKey() - lo.getKey());
            float[] a = lo.getValue(), b = hi.getValue();
            return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
        }

        /** Poses the model at {@code seconds} into the animation (looping or holding at the end). */
        public void apply(BipedEntityModel<?> m, float seconds, float weight) {
            float t = loop ? seconds % length : Math.min(seconds, length);
            part(m.head, at("head", t), weight);
            part(m.body, at("body", t), weight);
            part(m.rightArm, at("rightarm", t), weight);
            part(m.leftArm, at("leftarm", t), weight);
            part(m.rightLeg, at("rightleg", t), weight);
            part(m.leftLeg, at("leftleg", t), weight);
        }

        private static void part(ModelPart p, float[] r, float w) {
            if (r == null) return;
            // Bedrock/Blockbench to Java: x and y flip sign
            float pitch = (float) Math.toRadians(-r[0]), yaw = (float) Math.toRadians(-r[1]), roll = (float) Math.toRadians(r[2]);
            p.pitch += (pitch - p.pitch) * w;
            p.yaw += (yaw - p.yaw) * w;
            p.roll += (roll - p.roll) * w;
        }

        /** As a compact Bedrock-style animation, for sending to the server. */
        public String toJson() {
            JsonObject a = new JsonObject();
            a.addProperty("name", name);
            a.addProperty("loop", loop);
            a.addProperty("animation_length", length);
            JsonObject bs = new JsonObject();
            for (var e : bones.entrySet()) {
                JsonObject rot = new JsonObject();
                for (var k : e.getValue().entrySet()) {
                    JsonArray v = new JsonArray();
                    for (float f : k.getValue()) v.add(Math.round(f * 100) / 100f);
                    rot.add(String.valueOf(k.getKey()), v);
                }
                JsonObject b = new JsonObject();
                b.add("rotation", rot);
                bs.add(e.getKey(), b);
            }
            a.add("bones", bs);
            return a.toString();
        }
    }

    /** What this player has in their animations folder: slot -> clips. */
    public static final Map<String, List<Clip>> LOCAL = new LinkedHashMap<>();
    /** Other players' chosen custom animations: entity id -> slot -> clip. */
    public static final Map<Integer, Map<String, Clip>> REMOTE = new HashMap<>();
    /** Which local clip is picked for each slot (by name). */
    public static final Map<String, String> PICKED = new HashMap<>();
    public static String lastError = "";
    /** An animation being previewed from the online gallery (not downloaded yet). */
    public static Clip previewClip;

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve(ChaosSuper.MOD_ID).resolve("animations");
    }

    private static String bone(String raw) {
        String b = raw.toLowerCase().replace("_", "").replace(" ", "");
        return switch (b) {
            case "armright" -> "rightarm";
            case "armleft" -> "leftarm";
            case "legright" -> "rightleg";
            case "legleft" -> "leftleg";
            case "torso", "chest" -> "body";
            default -> b;
        };
    }

    private static float num(JsonElement e) {
        try {
            return e.getAsFloat();
        } catch (Exception x) {
            try { return Float.parseFloat(e.getAsString().trim()); } catch (Exception y) { return 0; }
        }
    }

    private static float[] vec(JsonElement e) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("post")) return vec(o.get("post"));
            if (o.has("pre")) return vec(o.get("pre"));
            if (o.has("x")) return new float[]{num(o.get("x")), num(o.get("y")), num(o.get("z"))};
            return new float[3];
        }
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            if (a.size() >= 3) return new float[]{num(a.get(0)), num(a.get(1)), num(a.get(2))};
        }
        float f = num(e);
        return new float[]{f, f, f};
    }

    /** One Bedrock-style animation object ({loop, animation_length, bones:{bone:{rotation:...}}}). */
    static Clip bedrock(String name, JsonObject a) {
        boolean loop = a.has("loop") && (a.get("loop").isJsonPrimitive() && (a.get("loop").getAsJsonPrimitive().isBoolean()
            ? a.get("loop").getAsBoolean() : "true".equals(a.get("loop").getAsString())));
        float len = a.has("animation_length") ? num(a.get("animation_length")) : 1f;
        Clip c = new Clip(name, len, loop);
        if (a.has("bones")) for (var be : a.getAsJsonObject("bones").entrySet()) {
            if (!be.getValue().isJsonObject() || !be.getValue().getAsJsonObject().has("rotation")) continue;
            JsonElement rot = be.getValue().getAsJsonObject().get("rotation");
            TreeMap<Float, float[]> keys = new TreeMap<>();
            if (rot.isJsonObject() && !rot.getAsJsonObject().has("post") && !rot.getAsJsonObject().has("x")) {
                for (var k : rot.getAsJsonObject().entrySet()) {
                    try { keys.put(Float.parseFloat(k.getKey()), vec(k.getValue())); } catch (NumberFormatException ignored) {}
                }
            } else keys.put(0f, vec(rot));
            if (!keys.isEmpty()) c.bones.put(bone(be.getKey()), keys);
        }
        if (!a.has("animation_length")) {
            float last = 0;
            for (var k : c.bones.values()) last = Math.max(last, k.lastKey());
            return rebuild(c, last > 0 ? last : 1f);
        }
        return c;
    }

    private static Clip rebuild(Clip c, float len) {
        Clip n = new Clip(c.name, len, c.loop);
        n.bones.putAll(c.bones);
        return n;
    }

    public static Clip parseOne(String json) {
        JsonObject a = JsonParser.parseString(json).getAsJsonObject();
        return bedrock(a.has("name") ? a.get("name").getAsString() : "custom", a);
    }

    /** Every animation in a file (.animation.json or .bbmodel). */
    static List<Clip> parseFile(Path p) throws Exception {
        List<Clip> out = new ArrayList<>();
        JsonObject root = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        if (root.has("animations") && root.get("animations").isJsonObject()) { // Bedrock animation file
            for (var e : root.getAsJsonObject("animations").entrySet())
                out.add(bedrock(e.getKey().replaceFirst("^animation\\.[^.]*\\.", ""), e.getValue().getAsJsonObject()));
        } else if (root.has("animations") && root.get("animations").isJsonArray()) { // Blockbench project
            for (JsonElement ae : root.getAsJsonArray("animations")) {
                JsonObject a = ae.getAsJsonObject();
                String name = a.get("name").getAsString().replaceFirst("^animation\\.[^.]*\\.", "");
                Clip c = new Clip(name, a.has("length") ? num(a.get("length")) : 1f, a.has("loop") && "loop".equals(a.get("loop").getAsString()));
                if (a.has("animators")) for (var an : a.getAsJsonObject("animators").entrySet()) {
                    JsonObject o = an.getValue().getAsJsonObject();
                    if (!o.has("name") || !o.has("keyframes")) continue;
                    TreeMap<Float, float[]> keys = new TreeMap<>();
                    for (JsonElement ke : o.getAsJsonArray("keyframes")) {
                        JsonObject k = ke.getAsJsonObject();
                        if (!"rotation".equals(k.get("channel").getAsString())) continue;
                        keys.put(num(k.get("time")), vec(k.getAsJsonArray("data_points").get(0)));
                    }
                    if (!keys.isEmpty()) c.bones.put(bone(o.get("name").getAsString()), keys);
                }
                out.add(c);
            }
        }
        return out;
    }

    /** (Re)reads the animations folder. */
    public static void reload() {
        LOCAL.clear();
        lastError = "";
        for (String s : SLOTS) LOCAL.put(s, new ArrayList<>());
        Path dir = folder();
        try {
            Files.createDirectories(dir);
            try (var files = Files.list(dir)) {
                for (Path p : files.toList()) {
                    String f = p.getFileName().toString().toLowerCase();
                    if (!f.endsWith(".json") && !f.endsWith(".bbmodel")) continue;
                    if (f.startsWith("chaossuper_template")) continue; // the reference, not a custom set
                    try {
                        for (Clip c : parseFile(p)) {
                            String slot = c.name.contains(".") ? c.name.substring(0, c.name.indexOf('.')) : "";
                            boolean any = false;
                            for (String s : SLOTS) if (s.equals(slot) || slot.isEmpty()) { LOCAL.get(s).add(c); any = true; }
                            if (!any) for (String s : SLOTS) LOCAL.get(s).add(c);
                        }
                    } catch (Exception e) {
                        lastError = p.getFileName() + ": " + e.getMessage();
                        ChaosSuper.LOGGER.warn("Couldn't read custom animation {}", p, e);
                    }
                }
            }
        } catch (Exception e) {
            lastError = e.getMessage();
        }
    }

    public static Clip local(String slot, String name) {
        for (Clip c : LOCAL.getOrDefault(slot, List.of())) if (c.name.equals(name)) return c;
        return null;
    }

    /** The custom clip to play for this player in this slot (your own picks while editing, or what the server sent). */
    public static Clip forPlayer(PlayerEntity p, String slot) {
        if (p == net.minecraft.client.MinecraftClient.getInstance().player) {
            String n = PICKED.get(slot);
            if (n != null) {
                Clip c = local(slot, n);
                if (c != null) return c;
            }
        }
        var m = REMOTE.get(p.getId());
        return m == null ? null : m.get(slot);
    }

    // ------------------------------------------------------------------ the template

    /**
     * Writes a Blockbench project with the player model (bones named as above) and every built-in animation,
     * sampled from the game, as a starting point and reference.
     */
    public static Path exportTemplate() throws Exception {
        Path out = folder().resolve("chaossuper_template.bbmodel");
        Files.createDirectories(out.getParent());
        PlayerEntityModel<?> m = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(Dilation.NONE, false), 64, 64).createModel(), false);
        JsonObject root = new JsonObject();
        JsonObject meta = new JsonObject();
        meta.addProperty("format_version", "4.10");
        meta.addProperty("model_format", "bedrock");
        meta.addProperty("box_uv", true);
        root.add("meta", meta);
        root.addProperty("name", "chaossuper_template");
        root.addProperty("model_identifier", "chaossuper_player");
        JsonObject res = new JsonObject();
        res.addProperty("width", 64);
        res.addProperty("height", 64);
        root.add("resolution", res);
        // bones: name, pivot, cube from, cube to, uv (Blockbench's own axes: +x is the model's left)
        Object[][] bones = {
            {"body", new float[]{0, 24, 0}, new float[]{-4, 12, -2}, new float[]{4, 24, 2}, new int[]{16, 16}},
            {"head", new float[]{0, 24, 0}, new float[]{-4, 24, -4}, new float[]{4, 32, 4}, new int[]{0, 0}},
            {"rightArm", new float[]{5, 22, 0}, new float[]{4, 12, -2}, new float[]{8, 24, 2}, new int[]{40, 16}},
            {"leftArm", new float[]{-5, 22, 0}, new float[]{-8, 12, -2}, new float[]{-4, 24, 2}, new int[]{32, 48}},
            {"rightLeg", new float[]{1.9f, 12, 0}, new float[]{-0.1f, 0, -2}, new float[]{3.9f, 12, 2}, new int[]{0, 16}},
            {"leftLeg", new float[]{-1.9f, 12, 0}, new float[]{-3.9f, 0, -2}, new float[]{0.1f, 12, 2}, new int[]{16, 48}},
        };
        JsonArray elements = new JsonArray(), outliner = new JsonArray();
        Map<String, String> groupIds = new LinkedHashMap<>();
        for (Object[] b : bones) {
            String cube = UUID.randomUUID().toString(), group = UUID.randomUUID().toString();
            groupIds.put((String) b[0], group);
            JsonObject el = new JsonObject();
            el.addProperty("name", (String) b[0]);
            el.addProperty("box_uv", true);
            el.addProperty("type", "cube");
            el.add("from", arr((float[]) b[2]));
            el.add("to", arr((float[]) b[3]));
            el.add("origin", arr((float[]) b[1]));
            JsonArray uv = new JsonArray();
            uv.add(((int[]) b[4])[0]);
            uv.add(((int[]) b[4])[1]);
            el.add("uv_offset", uv);
            el.addProperty("uuid", cube);
            elements.add(el);
            JsonObject g = new JsonObject();
            g.addProperty("name", (String) b[0]);
            g.add("origin", arr((float[]) b[1]));
            g.addProperty("uuid", group);
            g.addProperty("export", true);
            g.addProperty("isOpen", false);
            JsonArray kids = new JsonArray();
            kids.add(cube);
            g.add("children", kids);
            outliner.add(g);
        }
        root.add("elements", elements);
        root.add("outliner", outliner);
        root.add("textures", new JsonArray());
        JsonArray anims = new JsonArray();
        String[][] names = {Style.TRANSFORM_ANIMS, Style.HOMING_ANIMS, Style.FLY_ANIMS, Style.RUN_ANIMS, Style.REVERT_ANIMS, Style.POSES};
        for (int kind = 1; kind <= 6; kind++) {
            String[] list = names[kind - 1];
            for (int v = 0; v < list.length; v++) {
                if (kind == 6 && v == 0) continue; // "none"
                boolean loop = kind == 3 || kind == 4;
                float len = 3f;
                JsonObject a = new JsonObject();
                a.addProperty("uuid", UUID.randomUUID().toString());
                a.addProperty("name", SLOTS[kind - 1] + "." + list[v].replaceAll("[^a-z0-9]+", "_"));
                a.addProperty("loop", loop ? "loop" : "once");
                a.addProperty("length", len);
                a.addProperty("snapping", 20);
                JsonObject animators = new JsonObject();
                Map<String, JsonArray> keys = new LinkedHashMap<>();
                for (String bn : groupIds.keySet()) keys.put(bn, new JsonArray());
                for (int f = 0; f <= 30; f++) {
                    float time = len * f / 30f, t = f / 30f;
                    for (ModelPart part : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) { part.pitch = 0; part.yaw = 0; part.roll = 0; }
                    SuperPoses.sample(m, kind, v, t, time * 20f);
                    ModelPart[] parts = {m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
                    int i = 0;
                    for (String bn : groupIds.keySet()) {
                        ModelPart part = parts[i++];
                        JsonObject k = new JsonObject();
                        k.addProperty("channel", "rotation");
                        JsonArray dp = new JsonArray();
                        JsonObject xyz = new JsonObject();
                        xyz.addProperty("x", round(-Math.toDegrees(part.pitch)));
                        xyz.addProperty("y", round(-Math.toDegrees(part.yaw)));
                        xyz.addProperty("z", round(Math.toDegrees(part.roll)));
                        dp.add(xyz);
                        k.add("data_points", dp);
                        k.addProperty("uuid", UUID.randomUUID().toString());
                        k.addProperty("time", Math.round(time * 100) / 100f);
                        k.addProperty("interpolation", "linear");
                        keys.get(bn).add(k);
                    }
                }
                for (var e : groupIds.entrySet()) {
                    JsonObject an = new JsonObject();
                    an.addProperty("name", e.getKey());
                    an.addProperty("type", "bone");
                    an.add("keyframes", keys.get(e.getKey()));
                    animators.add(e.getValue(), an);
                }
                a.add("animators", animators);
                anims.add(a);
            }
        }
        root.add("animations", anims);
        Files.writeString(out, GSON.toJson(root));
        return out;
    }

    private static float round(double d) {
        return Math.round(d * 10) / 10f;
    }

    private static JsonArray arr(float[] v) {
        JsonArray a = new JsonArray();
        for (float f : v) a.add(f);
        return a;
    }
}
