package dev.chaossuper.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The animations that come with the mod: at least two for every move, event, ability and emote slot, so there's
 * something to pick (and to learn from: export one and open it in Blockbench). Rotations follow the Bedrock
 * convention: +x raises a limb forward and up (and leans the body back), +z swings the right arm out (the left arm
 * out with -z), "root" moves the whole player.
 */
public final class BuiltinAnims {
    private BuiltinAnims() {}

    /** A small keyframe builder. Values come in groups of four: time, x, y, z. */
    static final class B {
        final CustomAnims.Clip c;
        int mode = 2;

        B(String name, float len, boolean loop) {
            c = new CustomAnims.Clip(name, len, loop);
        }

        B lin() { mode = 0; return this; }
        B step() { mode = 1; return this; }
        B smooth() { mode = 2; return this; }

        private B put(Map<String, TreeMap<Float, float[]>> into, String bone, float... v) {
            TreeMap<Float, float[]> m = into.computeIfAbsent(bone, k -> new TreeMap<>());
            for (int i = 0; i + 3 < v.length; i += 4) m.put(v[i], new float[]{v[i + 1], v[i + 2], v[i + 3], mode});
            return this;
        }

        B r(String bone, float... v) { return put(c.bones, bone, v); }
        B p(String bone, float... v) { return put(c.pos, bone, v); }
        B s(String bone, float... v) { return put(c.scale, bone, v); }
        B snd(float t, String id) { c.sounds.put(t, id); return this; }
        B fx(float t, String id) { c.particles.put(t, id); return this; }
        B blend(float in, float out) { c.blendIn = in; c.blendOut = out; return this; }
        B speed(float s) { c.speed = s; return this; }
    }

    // ------------------------------------------------------------------ reusable moves

    static B spin(String n, float len) {
        return new B(n, len, false).lin().r("root", 0, 0, 0, 0, len, 0, 360, 0).smooth()
            .r("rightarm", 0, 0, 0, 80, len, 0, 0, 80).r("leftarm", 0, 0, 0, -80, len, 0, 0, -80).snd(0, "minecraft:entity.player.attack.sweep");
    }

    static B flip(String n, float len, boolean back) {
        float a = back ? 360 : -360;
        return new B(n, len, false).lin().r("root", 0, 0, 0, 0, len, a, 0, 0).p("root", 0, 0, 0, 0, len * 0.5f, 0, 10, 0, len, 0, 0, 0).smooth()
            .r("rightleg", 0, 0, 0, 0, len * 0.2f, 100, 0, 0, len * 0.8f, 100, 0, 0, len, 0, 0, 0)
            .r("leftleg", 0, 0, 0, 0, len * 0.2f, 100, 0, 0, len * 0.8f, 100, 0, 0, len, 0, 0, 0)
            .r("rightarm", 0, 0, 0, 0, len * 0.2f, 60, 0, 20, len * 0.8f, 60, 0, 20, len, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, len * 0.2f, 60, 0, -20, len * 0.8f, 60, 0, -20, len, 0, 0, 0);
    }

    /** Curled into a ball, rolling (loops). */
    static B ball(String n, float roll) {
        return new B(n, roll, true).lin().r("root", 0, 0, 0, 0, roll, -360, 0, 0).p("root", 0, 0, -4, 0, roll, 0, -4, 0).smooth()
            .r("rightleg", 0, 110, 0, 0).r("leftleg", 0, 110, 0, 0).r("rightarm", 0, 70, 0, 25).r("leftarm", 0, 70, 0, -25).r("head", 0, -40, 0, 0).r("body", 0, -40, 0, 0)
            .s("root", 0, 0.85f, 0.85f, 0.85f);
    }

    static B dashLean(String n) {
        return new B(n, 0.6f, true).r("body", 0, -35, 0, 0).r("head", 0, 25, 0, 0)
            .r("rightarm", 0, -70, 0, 15, 0.3f, -75, 0, 18, 0.6f, -70, 0, 15).r("leftarm", 0, -70, 0, -15, 0.3f, -75, 0, -18, 0.6f, -70, 0, -15)
            .r("rightleg", 0, 40, 0, 0, 0.3f, -40, 0, 0, 0.6f, 40, 0, 0).r("leftleg", 0, -40, 0, 0, 0.3f, 40, 0, 0, 0.6f, -40, 0, 0);
    }

    static B superman(String n) {
        return new B(n, 1f, true).r("root", 0, -70, 0, 0).r("head", 0, 60, 0, 0).r("rightarm", 0, 170, 0, 5).r("leftarm", 0, -20, 0, -20)
            .r("rightleg", 0, -5, 0, 0, 0.5f, 5, 0, 0, 1, -5, 0, 0).r("leftleg", 0, 5, 0, 0, 0.5f, -5, 0, 0, 1, 5, 0, 0);
    }

    static B punch(String n, boolean right) {
        String a = right ? "rightarm" : "leftarm", o = right ? "leftarm" : "rightarm";
        return new B(n, 0.5f, false).r(a, 0, 0, 0, 0, 0.1f, 90, right ? -10 : 10, 0, 0.3f, 90, right ? -10 : 10, 0, 0.5f, 0, 0, 0)
            .r(o, 0, 0, 0, 0, 0.1f, 40, 0, right ? -20 : 20, 0.5f, 0, 0, 0).r("body", 0, 0, 0, 0, 0.1f, 0, right ? 25 : -25, 0, 0.5f, 0, 0, 0)
            .snd(0.1f, "minecraft:entity.player.attack.strong");
    }

    static B flurry(String n) {
        B b = new B(n, 0.8f, false).lin();
        for (int i = 0; i < 4; i++) {
            float t = i * 0.2f;
            b.r(i % 2 == 0 ? "rightarm" : "leftarm", t, 0, 0, 0, t + 0.08f, 90, 0, 0, t + 0.18f, 0, 0, 0);
        }
        return b.smooth().r("body", 0, 0, 20, 0, 0.2f, 0, -20, 0, 0.4f, 0, 20, 0, 0.6f, 0, -20, 0, 0.8f, 0, 0, 0).snd(0, "minecraft:entity.player.attack.sweep");
    }

    static B kick(String n, float high) {
        return new B(n, 0.6f, false).r("rightleg", 0, 0, 0, 0, 0.15f, high, 0, 10, 0.4f, high, 0, 10, 0.6f, 0, 0, 0)
            .r("body", 0, 0, 0, 0, 0.15f, 15, 0, 0, 0.6f, 0, 0, 0).r("rightarm", 0, 0, 0, 0, 0.15f, -30, 0, 40, 0.6f, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, 0.15f, 30, 0, -40, 0.6f, 0, 0, 0).snd(0.15f, "minecraft:entity.player.attack.knockback");
    }

    static B roundhouse(String n) {
        return new B(n, 0.6f, false).lin().r("root", 0, 0, 0, 0, 0.6f, 0, 360, 0).smooth()
            .r("rightleg", 0, 0, 0, 0, 0.15f, 70, 0, 50, 0.45f, 70, 0, 50, 0.6f, 0, 0, 0).r("leftarm", 0, 0, 0, -70).r("rightarm", 0, 0, 0, 70)
            .snd(0.1f, "minecraft:entity.player.attack.sweep");
    }

    static B slam(String n) {
        return new B(n, 0.7f, false).r("rightarm", 0, 0, 0, 0, 0.25f, 170, 0, -10, 0.4f, 40, 0, 0, 0.7f, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, 0.25f, 170, 0, 10, 0.4f, 40, 0, 0, 0.7f, 0, 0, 0).r("body", 0, 0, 0, 0, 0.25f, 15, 0, 0, 0.4f, -30, 0, 0, 0.7f, 0, 0, 0)
            .p("root", 0, 0, 0, 0, 0.25f, 0, 3, 0, 0.4f, 0, -5, 0, 0.7f, 0, 0, 0).snd(0.4f, "minecraft:entity.generic.explode").fx(0.4f, "minecraft:cloud");
    }

    static B stompPose(String n) {
        return new B(n, 0.6f, false).r("rightleg", 0, 0, 0, 0, 0.1f, -10, 0, 5).r("leftleg", 0, 0, 0, 0, 0.1f, -10, 0, -5)
            .r("rightarm", 0, 0, 0, 0, 0.1f, 160, 0, 30).r("leftarm", 0, 0, 0, 0, 0.1f, 160, 0, -30).r("head", 0, 0, 0, 0, 0.1f, -30, 0, 0)
            .s("root", 0, 1, 1, 1, 0.1f, 0.9f, 1.15f, 0.9f, 0.6f, 1, 1, 1);
    }

    static B cast(String n, float len, boolean up) {
        float x = up ? 170 : 90;
        return new B(n, len, false).r("rightarm", 0, 0, 0, 0, 0.2f, x, 0, up ? 15 : -10, len - 0.2f, x, 0, up ? 15 : -10, len, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, 0.2f, x, 0, up ? -15 : 10, len - 0.2f, x, 0, up ? -15 : 10, len, 0, 0, 0)
            .r("head", 0, 0, 0, 0, 0.2f, up ? 25 : 0, 0, 0, len, 0, 0, 0).fx(0.2f, "minecraft:enchant").snd(0.2f, "minecraft:entity.evoker.cast_spell");
    }

    static B hold(String n, boolean up) {
        float x = up ? 170 : 90;
        return new B(n, 1f, true).r("rightarm", 0, x, 0, up ? 15 : -10, 0.5f, x + 5, 0, up ? 18 : -12, 1, x, 0, up ? 15 : -10)
            .r("leftarm", 0, x, 0, up ? -15 : 10, 0.5f, x + 5, 0, up ? -18 : 12, 1, x, 0, up ? -15 : 10).r("head", 0, up ? 20 : 0, 0, 0)
            .p("root", 0, 0, 0, 0, 0.5f, 0, 1, 0, 1, 0, 0, 0);
    }

    static B throwArm(String n, boolean side) {
        return new B(n, 0.6f, false).r("rightarm", 0, 0, 0, 0, 0.2f, side ? 20 : 160, 0, side ? 100 : 20, 0.35f, side ? 80 : 60, side ? -60 : 0, side ? 40 : 0, 0.6f, 0, 0, 0)
            .r("body", 0, 0, 0, 0, 0.2f, 0, -25, 0, 0.35f, 0, 25, 0, 0.6f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.2f, 60, 0, -10, 0.6f, 0, 0, 0)
            .snd(0.35f, "minecraft:entity.snowball.throw");
    }

    static B guard(String n) {
        return new B(n, 0.6f, false).r("rightarm", 0, 0, 0, 0, 0.08f, 110, 45, 0, 0.45f, 110, 45, 0, 0.6f, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, 0.08f, 110, -45, 0, 0.45f, 110, -45, 0, 0.6f, 0, 0, 0).r("body", 0, 0, 0, 0, 0.08f, -10, 0, 0, 0.6f, 0, 0, 0)
            .snd(0.08f, "minecraft:item.shield.block");
    }

    static B swipe(String n) {
        return new B(n, 0.5f, false).r("rightarm", 0, 0, 0, 0, 0.1f, 90, 70, 0, 0.3f, 90, -70, 0, 0.5f, 0, 0, 0)
            .r("body", 0, 0, 30, 0, 0.3f, 0, -30, 0, 0.5f, 0, 0, 0).snd(0.15f, "minecraft:entity.player.attack.sweep");
    }

    static B snap(String n) {
        return new B(n, 0.6f, false).r("rightarm", 0, 0, 0, 0, 0.15f, 120, 0, -20, 0.45f, 120, 0, -20, 0.6f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.15f, 10, -10, 0, 0.6f, 0, 0, 0)
            .snd(0.3f, "minecraft:block.note_block.hat").fx(0.3f, "minecraft:reverse_portal");
    }

    static B point(String n) {
        return new B(n, 0.8f, false).r("rightarm", 0, 0, 0, 0, 0.15f, 90, 0, 0, 0.65f, 90, 0, 0, 0.8f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.15f, 0, 0, -20, 0.8f, 0, 0, 0);
    }

    static B charge(String n) {
        return new B(n, 0.4f, true).r("body", 0, -25, 0, 0).r("rightarm", 0, -50, 0, 25, 0.2f, -45, 0, 30, 0.4f, -50, 0, 25).r("leftarm", 0, -50, 0, -25, 0.2f, -45, 0, -30, 0.4f, -50, 0, -25)
            .r("rightleg", 0, 30, 0, 5).r("leftleg", 0, -30, 0, -5).p("root", 0, 0, -2, 0, 0.1f, 0.3f, -2, 0, 0.2f, -0.3f, -2, 0, 0.4f, 0, -2, 0).fx(0, "minecraft:electric_spark");
    }

    static B rise(String n) {
        return new B(n, 0.9f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 175, 0, 10, 0.9f, 175, 0, 10).r("leftarm", 0, 0, 0, 0, 0.2f, 175, 0, -10, 0.9f, 175, 0, -10)
            .r("rightleg", 0, 0, 0, 0, 0.2f, -10, 0, 0).r("leftleg", 0, 0, 0, 0, 0.2f, -10, 0, 0).s("root", 0, 1, 1, 1, 0.1f, 1.1f, 0.85f, 1.1f, 0.25f, 0.9f, 1.15f, 0.9f, 0.5f, 1, 1, 1);
    }

    static B drill(String n) {
        return new B(n, 0.25f, true).lin().r("root", 0, -70, 0, 0, 0.25f, -70, 360, 0).smooth().r("rightarm", 0, 175, 0, -10).r("leftarm", 0, 175, 0, 10)
            .r("rightleg", 0, 0, 0, 5).r("leftleg", 0, 0, 0, -5);
    }

    static B hammer(String n) {
        return new B(n, 0.8f, false).r("rightarm", 0, 0, 0, 0, 0.3f, 190, 0, 0, 0.45f, 50, 0, 0, 0.8f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.3f, 190, 0, 0, 0.45f, 50, 0, 0, 0.8f, 0, 0, 0)
            .r("body", 0, 0, 0, 0, 0.3f, 20, 0, 0, 0.45f, -35, 0, 0, 0.8f, 0, 0, 0).snd(0.45f, "minecraft:entity.iron_golem.attack").fx(0.45f, "minecraft:explosion");
    }

    static B shieldPose(String n, String fx) {
        return new B(n, 1f, false).r("rightarm", 0, 0, 0, 0, 0.25f, 30, 0, 100, 0.8f, 30, 0, 100, 1, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.25f, 30, 0, -100, 0.8f, 30, 0, -100, 1, 0, 0, 0)
            .r("head", 0, 0, 0, 0, 0.25f, 25, 0, 0, 1, 0, 0, 0).p("root", 0, 0, 0, 0, 0.25f, 0, 2, 0, 1, 0, 0, 0).fx(0.25f, fx).fx(0.5f, fx).snd(0.25f, "minecraft:block.beacon.power_select");
    }

    static B sideHop(String n, float dir) {
        return new B(n, 0.4f, false).p("root", 0, 0, 0, 0, 0.2f, dir * 6, 3, 0, 0.4f, 0, 0, 0).r("root", 0, 0, 0, 0, 0.2f, 0, 0, dir * 15, 0.4f, 0, 0, 0)
            .r("rightleg", 0, 0, 0, 0, 0.2f, 0, 0, 20, 0.4f, 0, 0, 0).r("leftleg", 0, 0, 0, 0, 0.2f, 0, 0, -20, 0.4f, 0, 0, 0);
    }

    static B slide(String n, float lean) {
        return new B(n, 1f, true).r("root", 0, lean, 0, 0).p("root", 0, 0, -9, 0).r("rightleg", 0, 85, 0, 5).r("leftleg", 0, 60, 0, -5)
            .r("rightarm", 0, -20, 0, 70).r("leftarm", 0, 40, 0, -30).r("head", 0, -lean * 0.6f, 0, 0).fx(0, "minecraft:cloud");
    }

    // ------------------------------------------------------------------ the library

    private static final Map<String, List<CustomAnims.Clip>> ALL = new LinkedHashMap<>();
    public static final java.util.Set<String> NAMES = new java.util.HashSet<>();

    private static void add(String slot, B... bs) {
        for (B b : bs) {
            String n = slot + "." + b.c.name;
            CustomAnims.Clip c = new CustomAnims.Clip(n, b.c.length, b.c.loop);
            c.bones.putAll(b.c.bones);
            // the root bone's pitch: these were written as "+x leans back", the renderer's the other way round
            TreeMap<Float, float[]> rt = b.c.bones.get("root");
            if (rt != null) {
                TreeMap<Float, float[]> flipped = new TreeMap<>();
                for (var e : rt.entrySet()) { float[] v = e.getValue().clone(); v[0] = -v[0]; flipped.put(e.getKey(), v); }
                c.bones.put("root", flipped);
            }
            c.pos.putAll(b.c.pos);
            c.scale.putAll(b.c.scale);
            c.sounds.putAll(b.c.sounds);
            c.particles.putAll(b.c.particles);
            c.speed = b.c.speed;
            c.blendIn = b.c.blendIn;
            c.blendOut = b.c.blendOut;
            ALL.computeIfAbsent(slot, k -> new ArrayList<>()).add(c);
            NAMES.add(n);
        }
    }

    private static void ab(Loadout.Ability a, B... bs) {
        add(AnimPlayer.abilitySlot(a), bs);
    }

    public static Map<String, List<CustomAnims.Clip>> all() {
        if (!ALL.isEmpty()) return ALL;
        // moves
        add("idle", new B("breathe", 3f, true).r("body", 0, 0, 0, 0, 1.5f, 2, 0, 0, 3, 0, 0, 0).r("head", 0, 0, 0, 0, 1.5f, 3, 0, 0, 3, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 5, 1.5f, 3, 0, 8, 3, 0, 0, 5).r("leftarm", 0, 0, 0, -5, 1.5f, 3, 0, -8, 3, 0, 0, -5),
            new B("look_around", 4f, true).r("head", 0, 0, 0, 0, 1, 0, 50, 0, 1.6f, 0, 50, 0, 2.4f, 0, -50, 0, 3.2f, 0, -50, 0, 4, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 5).r("leftarm", 0, 0, 0, -5),
            new B("foot_tap", 1.2f, true).r("rightleg", 0, 0, 0, 0, 0.15f, 20, 0, 0, 0.3f, 0, 0, 0, 0.6f, 0, 0, 0, 0.75f, 20, 0, 0, 0.9f, 0, 0, 0)
                .r("rightarm", 0, -30, -30, 30).r("leftarm", 0, -30, 30, -30).r("head", 0, 5, -10, 0));
        add("walk", new B("swagger", 1f, true).r("rightleg", 0, 30, 0, 0, 0.5f, -30, 0, 0, 1, 30, 0, 0).r("leftleg", 0, -30, 0, 0, 0.5f, 30, 0, 0, 1, -30, 0, 0)
                .r("rightarm", 0, -25, 0, 10, 0.5f, 25, 0, 10, 1, -25, 0, 10).r("leftarm", 0, 25, 0, -10, 0.5f, -25, 0, -10, 1, 25, 0, -10)
                .r("body", 0, 0, 8, 0, 0.5f, 0, -8, 0, 1, 0, 8, 0).p("root", 0, 0, 0, 0, 0.25f, 0, 0.6f, 0, 0.5f, 0, 0, 0, 0.75f, 0, 0.6f, 0, 1, 0, 0, 0),
            new B("hands_behind", 1.2f, true).r("rightleg", 0, 25, 0, 0, 0.6f, -25, 0, 0, 1.2f, 25, 0, 0).r("leftleg", 0, -25, 0, 0, 0.6f, 25, 0, 0, 1.2f, -25, 0, 0)
                .r("rightarm", 0, -40, 20, 25).r("leftarm", 0, -40, -20, -25).r("head", 0, -5, 0, 0));
        add("sprint", dashLean("ninja_run"),
            new B("classic_run", 0.5f, true).r("rightleg", 0, 60, 0, 0, 0.25f, -50, 0, 0, 0.5f, 60, 0, 0).r("leftleg", 0, -50, 0, 0, 0.25f, 60, 0, 0, 0.5f, -50, 0, 0)
                .r("rightarm", 0, -60, 0, 5, 0.25f, 60, 0, 5, 0.5f, -60, 0, 5).r("leftarm", 0, 60, 0, -5, 0.25f, -60, 0, -5, 0.5f, 60, 0, -5).r("body", 0, -12, 0, 0));
        add("sneak", new B("tiptoe", 1f, true).r("body", 0, -25, 0, 0).r("rightarm", 0, 50, 0, 20, 0.5f, 55, 0, 25, 1, 50, 0, 20).r("leftarm", 0, 50, 0, -20, 0.5f, 55, 0, -25, 1, 50, 0, -20)
                .r("rightleg", 0, 15, 0, 0, 0.5f, -15, 0, 0, 1, 15, 0, 0).r("leftleg", 0, -15, 0, 0, 0.5f, 15, 0, 0, 1, -15, 0, 0),
            new B("crouch_ready", 1.5f, true).r("body", 0, -30, 0, 0).r("rightarm", 0, -30, 0, 30).r("leftarm", 0, -30, 0, -30).r("head", 0, 25, 0, 0)
                .p("root", 0, 0, -1, 0, 0.75f, 0, -1.4f, 0, 1.5f, 0, -1, 0));
        add("jump", ball("spin_jump", 0.3f),
            new B("arms_up", 1f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 170, 0, 20).r("leftarm", 0, 0, 0, 0, 0.2f, 170, 0, -20)
                .r("rightleg", 0, 0, 0, 0, 0.2f, 30, 0, 0).r("leftleg", 0, 0, 0, 0, 0.2f, -10, 0, 0));
        add("fall", new B("flail", 0.6f, true).r("rightarm", 0, 150, 0, 40, 0.3f, 120, 0, 70, 0.6f, 150, 0, 40).r("leftarm", 0, 120, 0, -70, 0.3f, 150, 0, -40, 0.6f, 120, 0, -70)
                .r("rightleg", 0, 20, 0, 0, 0.3f, -20, 0, 0, 0.6f, 20, 0, 0).r("leftleg", 0, -20, 0, 0, 0.3f, 20, 0, 0, 0.6f, -20, 0, 0),
            new B("skydive", 1f, true).r("root", 0, -60, 0, 0).r("head", 0, 50, 0, 0).r("rightarm", 0, 30, 0, 100).r("leftarm", 0, 30, 0, -100)
                .r("rightleg", 0, -20, 0, 20).r("leftleg", 0, -20, 0, -20));
        add("swim", new B("freestyle", 1f, true).r("root", 0, -80, 0, 0).r("head", 0, 60, 0, 0).lin().r("rightarm", 0, 0, 0, 0, 1, 360, 0, 0).r("leftarm", 0, 180, 0, 0, 1, 540, 0, 0).smooth()
                .r("rightleg", 0, 15, 0, 0, 0.25f, -15, 0, 0, 0.5f, 15, 0, 0, 0.75f, -15, 0, 0, 1, 15, 0, 0).r("leftleg", 0, -15, 0, 0, 0.25f, 15, 0, 0, 0.5f, -15, 0, 0, 0.75f, 15, 0, 0, 1, -15, 0, 0),
            new B("tread", 1.5f, true).r("rightarm", 0, 20, 0, 60, 0.75f, 20, 0, 30, 1.5f, 20, 0, 60).r("leftarm", 0, 20, 0, -60, 0.75f, 20, 0, -30, 1.5f, 20, 0, -60)
                .r("rightleg", 0, 20, 0, 0, 0.75f, -20, 0, 0, 1.5f, 20, 0, 0).r("leftleg", 0, -20, 0, 0, 0.75f, 20, 0, 0, 1.5f, -20, 0, 0));
        add("climb", new B("hand_over_hand", 0.8f, true).r("rightarm", 0, 170, 0, 10, 0.4f, 120, 0, 10, 0.8f, 170, 0, 10).r("leftarm", 0, 120, 0, -10, 0.4f, 170, 0, -10, 0.8f, 120, 0, -10)
                .r("rightleg", 0, 40, 0, 0, 0.4f, 0, 0, 0, 0.8f, 40, 0, 0).r("leftleg", 0, 0, 0, 0, 0.4f, 40, 0, 0, 0.8f, 0, 0, 0),
            new B("scramble", 0.4f, true).r("rightarm", 0, 160, 0, 20, 0.2f, 110, 0, 20, 0.4f, 160, 0, 20).r("leftarm", 0, 110, 0, -20, 0.2f, 160, 0, -20, 0.4f, 110, 0, -20));
        add("ride", new B("relaxed", 2f, true).r("rightarm", 0, -20, 30, 30).r("leftarm", 0, -20, -30, -30).r("head", 0, -10, 0, 0, 1, -10, 20, 0, 2, -10, 0, 0),
            new B("standing", 1f, true).r("rightleg", 0, 0, 0, 10).r("leftleg", 0, 0, 0, -10).r("rightarm", 0, 0, 0, 60).r("leftarm", 0, 0, 0, -60).p("root", 0, 0, 6, 0));
        add("sleep", new B("curled", 4f, true).r("body", 0, -40, 0, 0).r("rightleg", 0, 80, 0, 0).r("leftleg", 0, 80, 0, 0).r("rightarm", 0, 60, 0, 20).r("leftarm", 0, 60, 0, -20)
                .s("body", 0, 1, 1, 1, 2, 1.04f, 1.02f, 1.04f, 4, 1, 1, 1),
            new B("starfish", 4f, true).r("rightarm", 0, 0, 0, 80).r("leftarm", 0, 0, 0, -80).r("rightleg", 0, 0, 0, 25).r("leftleg", 0, 0, 0, -25));
        // events
        add("hurt", new B("recoil", 0.4f, false).blend(0.02f, 0.15f).r("body", 0, 0, 0, 0, 0.08f, 20, 0, 0, 0.4f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.08f, 25, 0, 0, 0.4f, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 0, 0.08f, 30, 0, 50, 0.4f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.08f, 30, 0, -50, 0.4f, 0, 0, 0),
            new B("stagger", 0.6f, false).blend(0.02f, 0.2f).r("root", 0, 0, 0, 0, 0.1f, 0, 0, 12, 0.3f, 0, 0, -8, 0.6f, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 0, 0.1f, 20, 0, 70, 0.6f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.1f, 20, 0, -40, 0.6f, 0, 0, 0));
        add("land", new B("crouch_land", 0.5f, false).blend(0.02f, 0.2f).p("root", 0, 0, -4, 0, 0.5f, 0, 0, 0).r("body", 0, -25, 0, 0, 0.5f, 0, 0, 0)
                .r("rightarm", 0, -30, 0, 40, 0.5f, 0, 0, 0).r("leftarm", 0, -30, 0, -40, 0.5f, 0, 0, 0).fx(0, "minecraft:cloud"),
            new B("hero_land", 0.9f, false).blend(0.02f, 0.25f).p("root", 0, 0, -8, 0, 0.6f, 0, -8, 0, 0.9f, 0, 0, 0).r("leftleg", 0, 80, 0, 0, 0.6f, 80, 0, 0, 0.9f, 0, 0, 0)
                .r("rightleg", 0, -10, 0, 0, 0.9f, 0, 0, 0).r("rightarm", 0, 20, 0, 20, 0.6f, 20, 0, 20, 0.9f, 0, 0, 0).r("leftarm", 0, -30, 0, -60, 0.9f, 0, 0, 0)
                .r("head", 0, -30, 0, 0, 0.6f, -30, 0, 0, 0.9f, 10, 0, 0).snd(0, "minecraft:block.anvil.land"));
        add("attack", swipe("slash"), punch("jab", true),
            new B("uppercut", 0.5f, false).r("rightarm", 0, 0, 0, 0, 0.1f, -20, 0, 10, 0.25f, 170, 0, 0, 0.5f, 0, 0, 0).p("root", 0, 0, -2, 0, 0.25f, 0, 1, 0, 0.5f, 0, 0, 0));
        add("use", new B("inspect", 1f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 70, -20, 0, 0.8f, 70, -20, 0, 1, 0, 0, 0).r("head", 0, 0, 0, 0, 0.2f, -20, -15, 0, 1, 0, 0, 0),
            new B("raise", 0.8f, false).r("rightarm", 0, 0, 0, 0, 0.25f, 160, 0, 0, 0.6f, 160, 0, 0, 0.8f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.25f, 30, 0, 0, 0.8f, 0, 0, 0));
        // abilities
        ab(Loadout.Ability.BOOST, dashLean("ninja_lean"), superman("superman"), ball("spin_ball", 0.25f));
        ab(Loadout.Ability.HOMING, ball("curl", 0.2f), kick("flying_kick", 100));
        ab(Loadout.Ability.STOMP, stompPose("cannonball"), slam("double_slam"));
        ab(Loadout.Ability.CYLOOP, dashLean("trail_run"), superman("blur"));
        ab(Loadout.Ability.PARRY, guard("cross_guard"), swipe("deflect"));
        ab(Loadout.Ability.SONIC_BOOM, kick("crescent_kick", 110), swipe("slash"));
        ab(Loadout.Ability.LIGHT_SPEED, charge("charge_up"), superman("streak"));
        ab(Loadout.Ability.TORNADO, spin("whirl", 0.6f), new B("cyclone", 0.8f, false).lin().r("root", 0, 0, 0, 0, 0.8f, 0, 720, 0).smooth().r("rightarm", 0, 170, 0, 30).r("leftarm", 0, 170, 0, -30));
        ab(Loadout.Ability.DRIFT, new B("drift_lean", 1f, true).r("root", 0, 0, 0, 18).r("body", 0, -20, 0, 0).r("rightarm", 0, -20, 0, 80).r("leftarm", 0, 30, 0, -40).fx(0, "minecraft:electric_spark"),
            new B("hand_down", 1f, true).r("root", 0, 0, 0, 25).p("root", 0, 0, -3, 0).r("leftarm", 0, -10, 0, -50).r("rightarm", 0, 0, 0, 40).r("rightleg", 0, 30, 0, 0));
        ab(Loadout.Ability.DOUBLE_JUMP, flip("front_flip", 0.5f, false), spin("twirl", 0.45f));
        ab(Loadout.Ability.AIR_BOOST, superman("jet"), dashLean("air_dash"));
        ab(Loadout.Ability.QUICK_STEP, sideHop("hop", -1), sideHop("hop_other_way", 1));
        ab(Loadout.Ability.SLIDE, slide("feet_first", -60), slide("baseball", -45));
        ab(Loadout.Ability.BOUNCE, ball("bounce_ball", 0.2f), stompPose("pogo"));
        ab(Loadout.Ability.TRICKS, flip("backflip", 0.5f, true), spin("corkscrew", 0.5f),
            new B("v_pose", 0.7f, false).r("rightarm", 0, 0, 0, 0, 0.15f, 160, 0, 40, 0.55f, 160, 0, 40, 0.7f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.15f, 160, 0, -40, 0.55f, 160, 0, -40, 0.7f, 0, 0, 0)
                .r("rightleg", 0, 0, 0, 0, 0.15f, 0, 0, 30, 0.7f, 0, 0, 0).r("leftleg", 0, 0, 0, 0, 0.15f, 0, 0, -30, 0.7f, 0, 0, 0).snd(0.15f, "minecraft:entity.player.levelup"));
        ab(Loadout.Ability.SPIN_ATTACK, ball("roll", 0.25f), spin("spin", 0.4f));
        ab(Loadout.Ability.INSTA_SHIELD, shieldPose("flash", "minecraft:flash"), guard("guard"));
        ab(Loadout.Ability.FLAME_SHIELD, shieldPose("flare", "minecraft:flame"), cast("summon_fire", 0.8f, true));
        ab(Loadout.Ability.AQUA_SHIELD, shieldPose("bubble", "minecraft:bubble_pop"), cast("summon_water", 0.8f, true));
        ab(Loadout.Ability.THUNDER_SHIELD, shieldPose("spark", "minecraft:electric_spark"), cast("summon_thunder", 0.8f, true));
        ab(Loadout.Ability.RING_TOSS, throwArm("toss", false), throwArm("flick", true));
        ab(Loadout.Ability.CHAOS_SPEAR, throwArm("spear_throw", false), cast("spear_volley", 0.7f, false));
        ab(Loadout.Ability.CHAOS_SNAP, snap("snap"), point("vanish"));
        ab(Loadout.Ability.SPRING_JUMP, rise("spring"), flip("flip_up", 0.6f, true));
        ab(Loadout.Ability.PHANTOM_RUSH, cast("power_up", 1f, true), charge("rush_stance"));
        ab(Loadout.Ability.GRAND_SLAM, hammer("hammer_fist"), slam("meteor"));
        ab(Loadout.Ability.LOOP_KICK, flip("loop_kick", 0.5f, true).r("rightleg", 0.25f, 150, 0, 0), kick("rising_kick", 150));
        ab(Loadout.Ability.SPIN_SLASH, spin("spin_slash", 0.4f).r("rightarm", 0, 90, 0, 0, 0.4f, 90, 0, 0), roundhouse("whirlwind"));
        ab(Loadout.Ability.WILD_RUSH, dashLean("rush"), flurry("flurry"));
        ab(Loadout.Ability.SONIC_WIND, swipe("wind_sweep"), cast("gust", 0.6f, false));
        ab(Loadout.Ability.RING_BURST, cast("burst", 0.8f, true), shieldPose("explode", "minecraft:firework"));
        ab(Loadout.Ability.CYAN_LASER, superman("beam"), point("laser_point"));
        ab(Loadout.Ability.ORANGE_ROCKET, rise("lift_off"), new B("rocket", 1f, false).r("rightarm", 0, 175, 0, 5).r("leftarm", 0, 175, 0, -5).r("rightleg", 0, 0, 0, 3).r("leftleg", 0, 0, 0, -3)
            .fx(0, "minecraft:flame").fx(0.3f, "minecraft:flame").fx(0.6f, "minecraft:flame"));
        ab(Loadout.Ability.YELLOW_DRILL, drill("drill"), ball("burrow", 0.15f));
        ab(Loadout.Ability.PURPLE_FRENZY, charge("frenzy"), flurry("chomp"));
        ab(Loadout.Ability.TIME_BREAK, cast("time_stop", 1f, false), snap("snap_time"));
        ab(Loadout.Ability.PSYCHOKINESIS, hold("lift", false), hold("levitate", true));
        ab(Loadout.Ability.HAMMER_SPIN, spin("hammer_twirl", 0.5f).r("rightarm", 0, 90, 0, 0).r("leftarm", 0, 90, 0, 0), hammer("smash"));
        ab(Loadout.Ability.TAIL_SWIPE, spin("tail_spin", 0.35f), swipe("swat"));
        ab(Loadout.Ability.PINK_SPIKES, guard("spike_curl"), ball("spike_ball", 0.2f));
        ab(Loadout.Ability.REPULSOR, point("palm_blast").r("rightarm", 0.15f, 90, 0, 0, 0.3f, 100, 0, 0, 0.8f, 0, 0, 0), cast("two_hands", 0.6f, false));
        ab(Loadout.Ability.UNIBEAM, new B("chest_out", 1f, false).r("rightarm", 0, 0, 0, 0, 0.2f, -40, 0, 40, 0.8f, -40, 0, 40, 1, 0, 0, 0)
                .r("leftarm", 0, 0, 0, 0, 0.2f, -40, 0, -40, 0.8f, -40, 0, -40, 1, 0, 0, 0).r("body", 0, 0, 0, 0, 0.2f, -15, 0, 0, 1, 0, 0, 0).r("head", 0, 0, 0, 0, 0.2f, -15, 0, 0, 1, 0, 0, 0),
            charge("brace"));
        ab(Loadout.Ability.MICRO_MISSILES, cast("shoulders_up", 0.8f, true), hold("launch_stance", false));
        ab(Loadout.Ability.NANO_BLADE, swipe("blade_slash"), roundhouse("spin_cut"));
        ab(Loadout.Ability.STORM_CALL, cast("call_lightning", 1f, true), point("strike"));
        ab(Loadout.Ability.GRAVITY_WELL, hold("pull", false), cast("crush", 0.8f, false));
        ab(Loadout.Ability.ICE_PRISON, point("freeze"), cast("frost_wave", 0.7f, false));
        ab(Loadout.Ability.ICESHOCK, point("freeze"), cast("frost_wave", 0.7f, false));
        ab(Loadout.Ability.FROST_BARRAGE, point("freeze"), cast("frost_wave", 0.7f, false));
        ab(Loadout.Ability.GLACIER_WALL, cast("frost_wave", 0.7f, false));
        ab(Loadout.Ability.SNOWGRAVE_PLUS, new B("snowgrave_plus", 8f, false)
            .r("rightarm", 0, 0, 0, 0, 0.6f, 150, 0, 45, 4f, 158, 0, 50, 7.5f, 150, 0, 45, 8f, 0, 0, 0)
            .r("leftarm", 0, 0, 0, 0, 0.6f, 150, 0, -45, 4f, 158, 0, -50, 7.5f, 150, 0, -45, 8f, 0, 0, 0)
            .r("head", 0, 0, 0, 0, 0.6f, 20, 0, 0, 7.5f, 20, 0, 0, 8f, 0, 0, 0)
            .r("rightleg", 0, 0, 0, 0, 0.6f, 12, 0, 6, 7.5f, 12, 0, 6, 8f, 0, 0, 0)
            .r("leftleg", 0, 0, 0, 0, 0.6f, 6, 0, -6, 7.5f, 6, 0, -6, 8f, 0, 0, 0)
            .fx(0.6f, "minecraft:snowflake").snd(0.6f, "minecraft:entity.evoker.prepare_summon"));
        ab(Loadout.Ability.SHADOW_STEP, snap("vanish"), swipe("backstab"));
        ab(Loadout.Ability.DROP_DASH, ball("charge_ball", 0.15f), ball("spin_drop", 0.25f));
        ab(Loadout.Ability.PEEL_OUT, dashLean("figure_eight"), charge("rev_up"));
        ab(Loadout.Ability.LIGHT_DASH, superman("light_streak"), dashLean("glide"));
        ab(Loadout.Ability.WALL_JUMP, flip("kick_off", 0.5f, true), sideHop("spring_off", 1));
        ab(Loadout.Ability.FORCE_DOME, shieldPose("dome", "minecraft:end_rod"), guard("barrier"));
        // suit flight, flat out
        add("suit_fly", new B("thrust", 1f, true).r("root", 0, -75, 0, 0).r("head", 0, 65, 0, 0).r("rightarm", 0, 15, 0, 12).r("leftarm", 0, 15, 0, -12)
                .r("rightleg", 0, -3, 0, 2, 0.5f, 3, 0, 2, 1, -3, 0, 2).r("leftleg", 0, 3, 0, -2, 0.5f, -3, 0, -2, 1, 3, 0, -2),
            superman("one_fist"));
        // swinging on a line, and letting go
        add("swing", new B("one_arm", 1.2f, true).r("rightarm", 0, 172, 0, -8).r("leftarm", 0, 30, 0, -45).r("body", 0, -8, 0, 0)
                .r("rightleg", 0, 55, 0, 4, 0.6f, 70, 0, 4, 1.2f, 55, 0, 4).r("leftleg", 0, 15, 0, -4, 0.6f, 5, 0, -4, 1.2f, 15, 0, -4).r("head", 0, 15, 0, 0),
            new B("both_hands", 1.2f, true).r("rightarm", 0, 170, 0, -6).r("leftarm", 0, 170, 0, 6).r("rightleg", 0, 40, 0, 0, 0.6f, 50, 0, 0, 1.2f, 40, 0, 0)
                .r("leftleg", 0, 40, 0, 0, 0.6f, 30, 0, 0, 1.2f, 40, 0, 0),
            new B("superhero", 1f, true).r("rightarm", 0, 175, 0, -5).r("leftarm", 0, -30, 0, -20).r("root", 0, -25, 0, 0).r("head", 0, 30, 0, 0)
                .r("rightleg", 0, -15, 0, 3).r("leftleg", 0, 25, 0, -3));
        add("swing_release", flip("backflip", 0.7f, true), spin("corkscrew", 0.6f),
            new B("starfish", 0.9f, false).r("rightarm", 0, 0, 0, 0, 0.15f, 20, 0, 110, 0.75f, 20, 0, 110, 0.9f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.15f, 20, 0, -110, 0.75f, 20, 0, -110, 0.9f, 0, 0, 0)
                .r("rightleg", 0, 0, 0, 0, 0.15f, 0, 0, 30, 0.75f, 0, 0, 30, 0.9f, 0, 0, 0).r("leftleg", 0, 0, 0, 0, 0.15f, 0, 0, -30, 0.75f, 0, 0, -30, 0.9f, 0, 0, 0));
        // aura poses (loop while you farm)
        add("aura", new B("arms_crossed", 3f, true).r("rightarm", 0, 65, -40, 10).r("leftarm", 0, 70, 40, -10).r("head", 0, -8, 0, 0, 1.5f, -12, 8, 0, 3, -8, 0, 0)
                .r("rightleg", 0, 0, 0, 6).r("leftleg", 0, 0, 0, -6).s("body", 0, 1, 1, 1, 1.5f, 1.03f, 1.01f, 1.03f, 3, 1, 1, 1),
            new B("hands_in_pockets", 3f, true).r("rightarm", 0, -12, 0, 8).r("leftarm", 0, -12, 0, -8).r("root", 0, 0, 0, 4).r("head", 0, 0, 0, -8, 1.5f, -4, -10, -8, 3, 0, 0, -8)
                .r("leftleg", 0, 10, 0, -4),
            new B("power_stance", 1f, true).r("rightleg", 0, 0, 0, 16).r("leftleg", 0, 0, 0, -16).r("rightarm", 0, -10, 0, 28).r("leftarm", 0, -10, 0, -28)
                .r("body", 0, -5, 0, 0).r("head", 0, -12, 0, 0).p("root", 0, 0, -1, 0, 0.05f, 0.15f, -1, 0, 0.1f, -0.15f, -1, 0, 0.15f, 0, -1, 0, 1, 0, -1, 0),
            new B("over_the_shoulder", 4f, true).r("root", 0, 0, 180, 0).r("head", 0, 0, 55, 0, 2, 5, 62, 0, 4, 0, 55, 0).r("rightarm", 0, -12, 0, 6).r("leftarm", 0, -12, 0, -6),
            new B("levitate", 3f, true).p("root", 0, 0, 6, 0, 1.5f, 0, 8, 0, 3, 0, 6, 0).r("rightleg", 0, 85, 25, 0).r("leftleg", 0, 85, -25, 0)
                .r("rightarm", 0, 25, 0, 25).r("leftarm", 0, 25, 0, -25).r("head", 0, -10, 0, 0),
            new B("palm_raised", 3f, true).r("rightarm", 0, 105, -25, -10, 1.5f, 108, -25, -12, 3, 105, -25, -10).r("leftarm", 0, -10, 0, -10)
                .r("head", 0, -6, 0, 10).r("body", 0, 0, -8, 0));
        // emotes
        add("emote1", new B("wave", 1.6f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 170, 0, 30, 0.4f, 170, 0, 50, 0.6f, 170, 0, 30, 0.8f, 170, 0, 50, 1, 170, 0, 30, 1.2f, 170, 0, 50, 1.6f, 0, 0, 0)
                .r("head", 0, 0, 0, 0, 0.3f, 0, -10, 5, 1.6f, 0, 0, 0),
            new B("finger_wag", 1.4f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 100, 0, -10, 1.2f, 100, 0, -10, 1.4f, 0, 0, 0).r("rightarm", 0.4f, 100, 15, -10, 0.6f, 100, -15, -10, 0.8f, 100, 15, -10, 1, 100, -15, -10)
                .r("leftarm", 0, 0, 0, 0, 0.2f, -30, 30, -30, 1.4f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.3f, 5, 0, 10, 1.4f, 0, 0, 0));
        add("emote2", new B("thumbs_up", 1.2f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 90, -20, 0, 1, 90, -20, 0, 1.2f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.2f, 0, 0, -10, 1.2f, 0, 0, 0).snd(0.2f, "minecraft:entity.experience_orb.pickup"),
            new B("salute", 1.4f, false).r("rightarm", 0, 0, 0, 0, 0.25f, 150, -50, 0, 1.1f, 150, -50, 0, 1.4f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.25f, 5, 0, 0, 1.4f, 0, 0, 0));
        add("emote3", new B("dance", 2f, true).r("root", 0, 0, -20, 0, 0.5f, 0, 20, 0, 1, 0, -20, 0, 1.5f, 0, 20, 0, 2, 0, -20, 0)
                .r("rightarm", 0, 150, 0, 30, 0.5f, 60, 0, 60, 1, 150, 0, 30, 1.5f, 60, 0, 60, 2, 150, 0, 30).r("leftarm", 0, 60, 0, -60, 0.5f, 150, 0, -30, 1, 60, 0, -60, 1.5f, 150, 0, -30, 2, 60, 0, -60)
                .p("root", 0, 0, 0, 0, 0.25f, 0, 1, 0, 0.5f, 0, 0, 0, 0.75f, 0, 1, 0, 1, 0, 0, 0, 1.25f, 0, 1, 0, 1.5f, 0, 0, 0, 1.75f, 0, 1, 0, 2, 0, 0, 0),
            new B("breakdance", 1.2f, true).lin().r("root", 0, 0, 0, 180, 1.2f, 0, 360, 180).smooth().p("root", 0, 0, 20, 0).r("rightleg", 0, 0, 0, 40).r("leftleg", 0, 0, 0, -40));
        add("emote4", new B("bow", 1.6f, false).r("body", 0, 0, 0, 0, 0.4f, -60, 0, 0, 1.2f, -60, 0, 0, 1.6f, 0, 0, 0).r("rightarm", 0, 0, 0, 0, 0.4f, 60, 30, 0, 1.6f, 0, 0, 0)
                .r("leftarm", 0, 0, 0, 0, 0.4f, -40, 0, -10, 1.6f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.4f, -20, 0, 0, 1.6f, 0, 0, 0),
            new B("curtsy", 1.6f, false).p("root", 0, 0, 0, 0, 0.5f, 0, -3, 0, 1.1f, 0, -3, 0, 1.6f, 0, 0, 0).r("rightleg", 0, 0, 0, 0, 0.5f, -20, 30, 0, 1.6f, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 0, 0.5f, 0, 0, 30, 1.6f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.5f, 0, 0, -30, 1.6f, 0, 0, 0));
        add("emote5", new B("cheer", 1.5f, false).r("rightarm", 0, 0, 0, 0, 0.2f, 170, 0, 20, 1.3f, 170, 0, 20, 1.5f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.2f, 170, 0, -20, 1.3f, 170, 0, -20, 1.5f, 0, 0, 0)
                .p("root", 0, 0, 0, 0, 0.35f, 0, 4, 0, 0.55f, 0, 0, 0, 0.8f, 0, 4, 0, 1, 0, 0, 0).snd(0.2f, "minecraft:entity.player.levelup").fx(0.35f, "minecraft:happy_villager"),
            new B("clap", 1.2f, false).r("rightarm", 0, 0, 0, 0, 0.15f, 80, 0, -30, 0.3f, 80, 0, 0, 0.45f, 80, 0, -30, 0.6f, 80, 0, 0, 0.75f, 80, 0, -30, 0.9f, 80, 0, 0, 1.2f, 0, 0, 0)
                .r("leftarm", 0, 0, 0, 0, 0.15f, 80, 0, 30, 0.3f, 80, 0, 0, 0.45f, 80, 0, 30, 0.6f, 80, 0, 0, 0.75f, 80, 0, 30, 0.9f, 80, 0, 0, 1.2f, 0, 0, 0)
                .snd(0.3f, "minecraft:block.wool.hit").snd(0.6f, "minecraft:block.wool.hit").snd(0.9f, "minecraft:block.wool.hit"));
        add("emote6", new B("taunt", 1.6f, false).r("leftarm", 0, 0, 0, 0, 0.3f, -40, -60, -40, 1.3f, -40, -60, -40, 1.6f, 0, 0, 0)
                .r("rightarm", 0, 0, 0, 0, 0.3f, 120, 0, -20, 0.5f, 130, 0, -10, 0.7f, 120, 0, -20, 0.9f, 130, 0, -10, 1.3f, 120, 0, -20, 1.6f, 0, 0, 0)
                .r("head", 0, 0, 0, 0, 0.3f, 10, -20, 10, 1.6f, 0, 0, 0).r("rightleg", 0, 0, 0, 0, 0.3f, 0, 0, 15, 1.6f, 0, 0, 0),
            new B("shrug", 1.2f, false).r("rightarm", 0, 0, 0, 0, 0.25f, 20, -40, 60, 0.9f, 20, -40, 60, 1.2f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.25f, 20, 40, -60, 0.9f, 20, 40, -60, 1.2f, 0, 0, 0)
                .r("head", 0, 0, 0, 0, 0.25f, 0, 0, 15, 0.9f, 0, 0, 15, 1.2f, 0, 0, 0).p("body", 0, 0, 0, 0, 0.25f, 0, 0.8f, 0, 0.9f, 0, 0.8f, 0, 1.2f, 0, 0, 0));
        add("emote7", new B("flex", 1.6f, false).r("rightarm", 0, 0, 0, 0, 0.3f, 90, 0, 90, 1.3f, 90, 0, 90, 1.6f, 0, 0, 0).r("leftarm", 0, 0, 0, 0, 0.3f, 90, 0, -90, 1.3f, 90, 0, -90, 1.6f, 0, 0, 0)
                .s("rightarm", 0, 1, 1, 1, 0.3f, 1.2f, 1, 1.2f, 1.3f, 1.2f, 1, 1.2f, 1.6f, 1, 1, 1).s("leftarm", 0, 1, 1, 1, 0.3f, 1.2f, 1, 1.2f, 1.3f, 1.2f, 1, 1.2f, 1.6f, 1, 1, 1),
            new B("facepalm", 1.6f, false).r("rightarm", 0, 0, 0, 0, 0.3f, 130, 40, 0, 1.3f, 130, 40, 0, 1.6f, 0, 0, 0).r("head", 0, 0, 0, 0, 0.3f, -25, 0, 0, 1.3f, -25, 0, 0, 1.6f, 0, 0, 0));
        add("emote8", flip("backflip", 0.7f, true).snd(0, "minecraft:entity.player.attack.sweep"),
            new B("sit", 3f, true).p("root", 0, 0, -10, 0).r("rightleg", 0, 90, 10, 0).r("leftleg", 0, 90, -10, 0).r("rightarm", 0, 30, 0, 10).r("leftarm", 0, 30, 0, -10)
                .r("head", 0, 0, 0, 0, 1.5f, 0, 20, 0, 3, 0, 0, 0));
        return ALL;
    }
}
