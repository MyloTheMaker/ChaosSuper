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
 * The template (Style > Animations > Export template) has the player model with every built-in animation in it,
 * all inside a "root" bone that moves the whole player (in every slot, the Super ones too).
 */
public final class CustomAnims {
    private CustomAnims() {}

    public static final String[] SLOTS = {"transform", "homing", "fly", "run", "revert", "victory"};
    /** Every slot: the six above, then moves, events, one per ability, and eight emotes (see {@link AnimPlayer}). */
    public static final List<String> ALL = new ArrayList<>();
    static {
        ALL.addAll(List.of(SLOTS));
        ALL.addAll(List.of(AnimPlayer.MOVES));
        ALL.addAll(List.of(AnimPlayer.EVENTS));
        for (var a : Loadout.Ability.values()) ALL.add(AnimPlayer.abilitySlot(a));
        for (int i = 1; i <= 8; i++) ALL.add("emote" + i);
        ALL.add("aura");
        ALL.add("swing");
        ALL.add("swing_release");
        ALL.add("suit_fly");
    }
    private static final String[] BONES = {"head", "body", "rightarm", "leftarm", "rightleg", "leftleg"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * One animation. Per bone (head, body, rightarm, leftarm, rightleg, leftleg, and "root" for the whole player):
     * rotation (degrees), position (pixels) and scale keyframes, each linear, smooth (catmullrom/bezier) or step.
     * Plus sound and particle keyframes, and options: speed, blend in/out.
     */
    public static final class Clip {
        public final String name;
        public final float length;
        public final boolean loop;
        /** Rotation keys: bone -> time -> {x, y, z, mode} (mode 0 linear, 1 step, 2 smooth). */
        final Map<String, TreeMap<Float, float[]>> bones = new HashMap<>();
        final Map<String, TreeMap<Float, float[]>> pos = new HashMap<>();
        final Map<String, TreeMap<Float, float[]>> scale = new HashMap<>();
        /** time -> sound id / particle id. */
        final TreeMap<Float, String> sounds = new TreeMap<>(), particles = new TreeMap<>();
        public float speed = 1f, blendIn = 0.1f, blendOut = 0.15f;

        public Clip(String name, float length, boolean loop) {
            this.name = name;
            this.length = Math.max(0.05f, length);
            this.loop = loop;
        }

        static float[] sample(TreeMap<Float, float[]> k, float time) {
            if (k == null || k.isEmpty()) return null;
            var lo = k.floorEntry(time);
            var hi = k.ceilingEntry(time);
            if (lo == null) return hi.getValue();
            if (hi == null || hi.getKey().equals(lo.getKey())) return lo.getValue();
            float[] a = lo.getValue(), b = hi.getValue();
            int mode = (int) (a.length > 3 ? a[3] : 0);
            if (mode == 1) return a;
            float f = (time - lo.getKey()) / (hi.getKey() - lo.getKey());
            if (mode == 2) { // catmull-rom through the neighbouring keys
                var before = k.lowerEntry(lo.getKey());
                var after = k.higherEntry(hi.getKey());
                float[] p0 = before == null ? a : before.getValue(), p3 = after == null ? b : after.getValue();
                float[] r = new float[3];
                float f2 = f * f, f3 = f2 * f;
                for (int i = 0; i < 3; i++)
                    r[i] = 0.5f * (2 * a[i] + (-p0[i] + b[i]) * f + (2 * p0[i] - 5 * a[i] + 4 * b[i] - p3[i]) * f2 + (-p0[i] + 3 * a[i] - 3 * b[i] + p3[i]) * f3);
                return r;
            }
            return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
        }

        float[] at(String bone, float time) {
            return sample(bones.get(bone), time);
        }

        /** The clip's own time at {@code seconds} of playback (speed, looping or holding at the end). */
        public float time(float seconds) {
            float t = seconds * speed;
            return loop ? t % length : Math.min(t, length);
        }

        /** Poses the model at {@code seconds} into the animation (looping or holding at the end). */
        public void apply(BipedEntityModel<?> m, float seconds, float weight) {
            float t = time(seconds);
            part(m.head, "head", t, weight);
            part(m.body, "body", t, weight);
            part(m.rightArm, "rightarm", t, weight);
            part(m.leftArm, "leftarm", t, weight);
            part(m.rightLeg, "rightleg", t, weight);
            part(m.leftLeg, "leftleg", t, weight);
        }

        private void part(ModelPart p, String bone, float t, float w) {
            float[] r = at(bone, t);
            if (r != null) {
                // Bedrock/Blockbench to Java: x and y flip sign
                float pitch = (float) Math.toRadians(-r[0]), yaw = (float) Math.toRadians(-r[1]), roll = (float) Math.toRadians(r[2]);
                p.pitch += (pitch - p.pitch) * w;
                p.yaw += (yaw - p.yaw) * w;
                p.roll += (roll - p.roll) * w;
            }
            float[] o = sample(pos.get(bone), t);
            if (o != null) {
                var d = p.getDefaultTransform();
                p.pivotX += (d.pivotX - o[0] - p.pivotX) * w;
                p.pivotY += (d.pivotY - o[1] - p.pivotY) * w;
                p.pivotZ += (d.pivotZ + o[2] - p.pivotZ) * w;
            }
            float[] sc = sample(scale.get(bone), t);
            if (sc != null) {
                p.xScale += (sc[0] - p.xScale) * w;
                p.yScale += (sc[1] - p.yScale) * w;
                p.zScale += (sc[2] - p.zScale) * w;
            }
        }

        /** The whole-player ("root") transform: moves, turns and scales the entire body. */
        public void root(net.minecraft.client.util.math.MatrixStack ms, float seconds, float w, float height) {
            float t = time(seconds);
            float[] o = sample(pos.get("root"), t), r = at("root", t), sc = sample(scale.get("root"), t);
            if (o == null && r == null && sc == null) return;
            if (o != null) ms.translate(-o[0] / 16f * w, o[1] / 16f * w, o[2] / 16f * w);
            ms.translate(0, height / 2, 0);
            if (r != null) {
                ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(-r[1] * w));
                ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-r[0] * w));
                ms.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(r[2] * w));
            }
            if (sc != null) ms.scale(1 + (sc[0] - 1) * w, 1 + (sc[1] - 1) * w, 1 + (sc[2] - 1) * w);
            ms.translate(0, -height / 2, 0);
        }

        boolean hasRoot() {
            return bones.containsKey("root") || pos.containsKey("root") || scale.containsKey("root");
        }

        /** As a compact Bedrock-style animation, for sending to the server. */
        public String toJson() {
            JsonObject a = new JsonObject();
            a.addProperty("name", name);
            a.addProperty("loop", loop);
            a.addProperty("animation_length", length);
            JsonObject opt = new JsonObject();
            opt.addProperty("speed", speed);
            opt.addProperty("blend_in", blendIn);
            opt.addProperty("blend_out", blendOut);
            a.add("chaossuper", opt);
            JsonObject bs = new JsonObject();
            java.util.Set<String> names = new java.util.TreeSet<>();
            names.addAll(bones.keySet());
            names.addAll(pos.keySet());
            names.addAll(scale.keySet());
            for (String bone : names) {
                JsonObject b = new JsonObject();
                channel(b, "rotation", bones.get(bone));
                channel(b, "position", pos.get(bone));
                channel(b, "scale", scale.get(bone));
                bs.add(bone, b);
            }
            a.add("bones", bs);
            events(a, "sound_effects", sounds);
            events(a, "particle_effects", particles);
            return a.toString();
        }

        private static void channel(JsonObject b, String name, TreeMap<Float, float[]> keys) {
            if (keys == null || keys.isEmpty()) return;
            JsonObject ch = new JsonObject();
            for (var k : keys.entrySet()) {
                JsonArray v = new JsonArray();
                for (int i = 0; i < 3; i++) v.add(Math.round(k.getValue()[i] * 100) / 100f);
                int mode = (int) (k.getValue().length > 3 ? k.getValue()[3] : 0);
                if (mode == 0) ch.add(String.valueOf(k.getKey()), v);
                else {
                    JsonObject o = new JsonObject();
                    o.add("post", v);
                    o.addProperty("lerp_mode", mode == 1 ? "step" : "catmullrom");
                    ch.add(String.valueOf(k.getKey()), o);
                }
            }
            b.add(name, ch);
        }

        private static void events(JsonObject a, String name, TreeMap<Float, String> ev) {
            if (ev.isEmpty()) return;
            JsonObject o = new JsonObject();
            for (var e : ev.entrySet()) {
                JsonObject x = new JsonObject();
                x.addProperty("effect", e.getValue());
                o.add(String.valueOf(e.getKey()), x);
            }
            a.add(name, o);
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

    /** Writes ANIMATION_SLOTS.txt into the folder: every slot and every feature of the format. */
    public static void writeGuide() {
        StringBuilder b = new StringBuilder();
        b.append("ChaosSuper custom animations\n============================\n\n");
        b.append("Put Blockbench projects (.bbmodel) or Bedrock animation files (.animation.json) in this folder.\n");
        b.append("Name an animation after its slot to offer it only there (\"ab_boost.myboost\", \"emote1.wave\", \"idle.breathe\");\n");
        b.append("unprefixed animations are offered for every slot. Pick them in Menu > Look > Animation slots (and the Super\n");
        b.append("slots in the Style screen). Saved picks are sent to the server, so everyone sees them.\n\n");
        b.append("BONES: head, body, rightArm, leftArm, rightLeg, leftLeg, and root (the whole player: flips, spins, hovering).\n");
        b.append("CHANNELS: rotation (degrees), position (pixels), scale. Keyframes: linear, smooth (catmullrom/bezier) or step.\n");
        b.append("EFFECTS: sound and particle keyframes (Blockbench effects, or Bedrock sound_effects / particle_effects) with\n");
        b.append("  ids like minecraft:entity.player.levelup or minecraft:flame.\n");
        b.append("OPTIONS (Bedrock files): \"chaossuper\": {\"speed\": 1.5, \"blend_in\": 0.1, \"blend_out\": 0.2}. loop: true/false.\n\n");
        b.append("SLOTS\n-----\n");
        b.append("Super (Style screen): transform, homing, fly, run, revert, victory\n");
        b.append("Moves (loop while doing them): ").append(String.join(", ", AnimPlayer.MOVES)).append("\n");
        b.append("Events (play once): ").append(String.join(", ", AnimPlayer.EVENTS)).append("\n");
        b.append("Emotes (emote menu, key O): emote1 ... emote8\n");
        b.append("Abilities (play when used; held abilities loop while held):\n");
        for (var a : Loadout.Ability.values()) b.append("  ").append(AnimPlayer.abilitySlot(a)).append("  (").append(a.title).append(a.hold ? ", held" : "").append(")\n");
        try {
            Files.createDirectories(folder());
            Files.writeString(folder().resolve("ANIMATION_SLOTS.txt"), b.toString());
        } catch (Exception ignored) {}
    }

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
            case "player", "whole", "all", "everything" -> "root";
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
            int mode = !o.has("lerp_mode") ? 0 : switch (o.get("lerp_mode").getAsString()) { case "step" -> 1; case "catmullrom", "smooth", "bezier" -> 2; default -> 0; };
            if (o.has("post") || o.has("pre")) {
                float[] v = vec(o.get(o.has("post") ? "post" : "pre"));
                return new float[]{v[0], v[1], v[2], mode};
            }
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
            if (!be.getValue().isJsonObject()) continue;
            JsonObject bo = be.getValue().getAsJsonObject();
            String bn = bone(be.getKey());
            for (String chName : new String[]{"rotation", "position", "scale"}) {
                if (!bo.has(chName)) continue;
                JsonElement rot = bo.get(chName);
                TreeMap<Float, float[]> keys = new TreeMap<>();
                if (rot.isJsonObject() && !rot.getAsJsonObject().has("post") && !rot.getAsJsonObject().has("x")) {
                    for (var k : rot.getAsJsonObject().entrySet()) {
                        try { keys.put(Float.parseFloat(k.getKey()), vec(k.getValue())); } catch (NumberFormatException ignored) {}
                    }
                } else keys.put(0f, vec(rot));
                if (keys.isEmpty()) continue;
                (chName.equals("rotation") ? c.bones : chName.equals("position") ? c.pos : c.scale).put(bn, keys);
            }
        }
        readEvents(a, "sound_effects", c.sounds);
        readEvents(a, "particle_effects", c.particles);
        options(a, c);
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
        n.pos.putAll(c.pos);
        n.scale.putAll(c.scale);
        n.sounds.putAll(c.sounds);
        n.particles.putAll(c.particles);
        n.speed = c.speed;
        n.blendIn = c.blendIn;
        n.blendOut = c.blendOut;
        return n;
    }

    private static void readEvents(JsonObject a, String key, TreeMap<Float, String> into) {
        if (!a.has(key) || !a.get(key).isJsonObject()) return;
        for (var e : a.getAsJsonObject(key).entrySet()) {
            try {
                JsonElement v = e.getValue();
                if (v.isJsonArray() && !v.getAsJsonArray().isEmpty()) v = v.getAsJsonArray().get(0);
                String eff = v.isJsonObject() && v.getAsJsonObject().has("effect") ? v.getAsJsonObject().get("effect").getAsString() : v.getAsString();
                into.put(Float.parseFloat(e.getKey()), eff);
            } catch (Exception ignored) {}
        }
    }

    /** "chaossuper": {speed, blend_in, blend_out} (also read from a Blockbench animation's own fields). */
    private static void options(JsonObject a, Clip c) {
        JsonObject o = a.has("chaossuper") && a.get("chaossuper").isJsonObject() ? a.getAsJsonObject("chaossuper") : null;
        if (o == null) return;
        if (o.has("speed")) c.speed = Math.max(0.05f, Math.min(10f, num(o.get("speed"))));
        if (o.has("blend_in")) c.blendIn = Math.max(0, Math.min(2f, num(o.get("blend_in"))));
        if (o.has("blend_out")) c.blendOut = Math.max(0, Math.min(2f, num(o.get("blend_out"))));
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
                    if (!o.has("keyframes")) continue;
                    boolean effects = an.getKey().equals("effects") || o.has("type") && "effect".equals(o.get("type").getAsString());
                    String bn = o.has("name") ? bone(o.get("name").getAsString()) : "";
                    for (JsonElement ke : o.getAsJsonArray("keyframes")) {
                        JsonObject k = ke.getAsJsonObject();
                        String ch = k.get("channel").getAsString();
                        float time = num(k.get("time"));
                        JsonObject dp = k.getAsJsonArray("data_points").get(0).getAsJsonObject();
                        if (effects || ch.equals("sound") || ch.equals("particle")) {
                            String eff = dp.has("effect") ? dp.get("effect").getAsString() : "";
                            if (!eff.isEmpty()) (ch.equals("sound") ? c.sounds : c.particles).put(time, eff);
                            continue;
                        }
                        String interp = k.has("interpolation") ? k.get("interpolation").getAsString() : "linear";
                        float[] v = vec(dp);
                        float[] key = {v[0], v[1], v[2], interp.equals("step") ? 1 : interp.equals("catmullrom") || interp.equals("bezier") ? 2 : 0};
                        var map = ch.equals("rotation") ? c.bones : ch.equals("position") ? c.pos : ch.equals("scale") ? c.scale : null;
                        if (map != null && !bn.isEmpty()) map.computeIfAbsent(bn, x -> new TreeMap<>()).put(time, key);
                    }
                }
                options(a, c);
                out.add(c);
            }
        }
        return out;
    }

    /** (Re)reads the animations folder. */
    public static void reload() {
        writeGuide();
        LOCAL.clear();
        lastError = "";
        for (String s : ALL) LOCAL.put(s, new ArrayList<>());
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
                            for (String s : ALL) if (s.equals(slot) || slot.isEmpty()) { LOCAL.get(s).add(c); any = true; }
                            if (!any) for (String s : ALL) LOCAL.get(s).add(c);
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
        // the built-in animations, first in each slot's list
        for (var e : BuiltinAnims.all().entrySet()) {
            List<Clip> l = LOCAL.get(e.getKey());
            if (l != null) l.addAll(0, e.getValue());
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
        // everything sits inside "root": rotate, move or scale it to move the whole player. Its pivot is where the
        // game turns the player (halfway up), so what you see in Blockbench is what you get in game.
        JsonObject rootGroup = new JsonObject();
        rootGroup.addProperty("name", "root");
        rootGroup.add("origin", arr(new float[]{0, 14.4f, 0}));
        rootGroup.addProperty("uuid", UUID.randomUUID().toString());
        rootGroup.addProperty("export", true);
        rootGroup.addProperty("isOpen", true);
        rootGroup.add("children", outliner);
        JsonArray top = new JsonArray();
        top.add(rootGroup);
        root.add("elements", elements);
        root.add("outliner", top);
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
