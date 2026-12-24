package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * Super's animations, for every player you can see:
 * <ul>
 *   <li>Flight blends with speed: a relaxed hover, the one-arm-forward cruise, and the streamlined boost (both arms
 *   back), while the whole body leans into the direction of travel.</li>
 *   <li>Running fast: arms swept back, legs a blur, a forward lean.</li>
 *   <li>Transformation: curl up tight while the emeralds spin in, then burst open, spinning faster and faster.</li>
 *   <li>Chaos Control raises an emerald overhead; Chaos Blast curls and explodes outward; the homing attack is a
 *   spinning ball; Warp, Time Warp and the Phantom Ruby are a two-handed cast; reverting is a tired slump.</li>
 * </ul>
 * Limb angles are blended onto the vanilla pose, so walking/attacking still read through when it makes sense.
 */
public final class SuperPoses {
    private SuperPoses() {}

    private static final float PI = (float) Math.PI;

    /** How fast a player is moving (blocks per tick), worked out from their last two positions (works for everyone). */
    /**
     * How the entity is moving, smoothed over real time. Movement only changes once a game tick, so reading it raw made
     * the flight lean and poses snap from angle to angle twenty times a second (jittery at high framerates); this eases
     * between them every frame instead.
     */
    public static Vec3d motion(LivingEntity e) {
        Vec3d raw = new Vec3d(e.getX() - e.prevX, e.getY() - e.prevY, e.getZ() - e.prevZ);
        long now = System.nanoTime();
        Smoothed sm = SMOOTH.get(e.getId());
        if (sm == null || now - sm.at > 500_000_000L) {
            SMOOTH.put(e.getId(), new Smoothed(raw, now));
            if (SMOOTH.size() > 256) SMOOTH.clear();
            return raw;
        }
        double dt = Math.min(0.1, (now - sm.at) / 1e9);
        Vec3d v = sm.v.add(raw.subtract(sm.v).multiply(1 - Math.exp(-dt * 14)));
        SMOOTH.put(e.getId(), new Smoothed(v, now));
        return v;
    }

    private record Smoothed(Vec3d v, long at) {}
    private static final java.util.Map<Integer, Smoothed> SMOOTH = new java.util.HashMap<>();

    /** A machine flying on its engine: posed like Super flight. */
    static boolean engineFlying(LivingEntity e) {
        return e instanceof PlayerEntity p && MachineClient.engined(p.getUuid()) && flying(e) && (p != MinecraftClient.getInstance().player || p.getAbilities().flying);
    }

    /** On a rail: knees bent, arms out for balance (wobbling), head turned to look along the rail. */
    private static void grind(BipedEntityModel<?> m, LivingEntity e, float age) {
        float w = MathHelper.sin(age * 0.35f) * 0.12f;
        m.head.yaw += 1.05f;
        m.hat.yaw = m.head.yaw;
        m.rightArm.pitch = -0.2f;
        m.rightArm.yaw = 0;
        m.rightArm.roll = 1.25f + w;
        m.leftArm.pitch = -0.2f;
        m.leftArm.yaw = 0;
        m.leftArm.roll = -1.25f + w;
        m.rightLeg.pitch = -0.45f;
        m.leftLeg.pitch = 0.35f;
        m.rightLeg.roll = 0.08f;
        m.leftLeg.roll = -0.08f;
        if (GrindClient.hop(e, age - (float) Math.floor(age)) > 0) {
            m.rightArm.roll = 2.6f;
            m.leftArm.roll = -2.6f;
            m.rightLeg.pitch = -0.9f;
            m.leftLeg.pitch = -0.9f;
        }
    }

    /** Standing on the side of a Gravity Core planet: the whole body turns so its feet point "down" the field. */
    public static boolean flying(LivingEntity e) {
        if (e instanceof PlayerEntity p && p == MinecraftClient.getInstance().player) return p.getAbilities().flying;
        return !e.isOnGround() && !e.isTouchingWater() && !e.hasVehicle() && !PoseTracker.onWater(e);
    }

    /** On the ground, or running across water (which should look like running, not walking or flying). */
    private static boolean grounded(LivingEntity e) {
        return e.isOnGround() || PoseTracker.onWater(e);
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Ease in and back out across an action's life. */
    private static float pulse(float p) {
        return MathHelper.sin(MathHelper.clamp(p, 0f, 1f) * PI);
    }

    /**
     * A custom (Blockbench) animation picked for this slot: plays it and returns true. Slots: 0 transform, 1 homing,
     * 2 fly, 3 run, 4 revert, 5 victory. {@code t} is 0..1 for one-shot moves; looping ones run on the clock.
     */
    private static boolean custom(BipedEntityModel<?> m, int slot, int style, float t) {
        if (style != dev.chaossuper.sonic.Style.CUSTOM || current == null) return false;
        var clip = CustomAnims.forPlayer(current, CustomAnims.SLOTS[slot]);
        if (clip == null) return false;
        float w = slot == 2 || slot == 3 ? 1f : Math.min(1f, Math.min(t * 8f, (1f - t) * 8f + (slot == 0 ? 1f : 0f)));
        float secs = slot == 2 || slot == 3 ? currentAge / 20f : t * clip.length;
        clip.apply(m, secs, w);
        // the whole body (its "root" bone): remembered for body(), which runs before the limbs next frame
        if (clip.hasRoot()) ROOTS.put(current.getId(), new Object[]{clip, secs, w, System.currentTimeMillis(), slot});
        else ROOTS.remove(current.getId());
        return true;
    }

    /** Super-slot custom animations moving the whole body: entity id -> {clip, seconds, weight, when, slot}. */
    private static final java.util.Map<Integer, Object[]> ROOTS = new java.util.HashMap<>();

    /** Applies a Super-slot custom animation's root bone (rotate, move, scale the whole player). Returns its slot, or -1. */
    private static int superRoot(LivingEntity e, MatrixStack ms) {
        Object[] r = ROOTS.get(e.getId());
        if (r == null) return -1;
        if (System.currentTimeMillis() - (long) r[3] > 250) { ROOTS.remove(e.getId()); return -1; }
        ((CustomAnims.Clip) r[0]).root(ms, (float) r[1], (float) r[2], e.getHeight());
        return (int) r[4];
    }

    /** For the template: pose the model as built-in animation {@code variant} of {@code kind} (1..6) at progress t. */
    public static void sample(BipedEntityModel<?> m, int kind, int variant, float t, float age) {
        current = null;
        switch (kind) {
            case 1 -> transform(m, t, age, variant);
            case 2 -> homing(m, t, variant);
            case 3 -> fly(m, age, 0.8f, variant);
            case 4 -> run(m, age * 0.9f, 1f, 1f, variant);
            case 5 -> revert(m, t, variant);
            default -> victory(m, variant, t, age);
        }
    }

    private static dev.chaossuper.sonic.Style.Data style(LivingEntity e) {
        return e instanceof net.minecraft.entity.player.PlayerEntity p ? StyleClient.of(p) : dev.chaossuper.sonic.Style.Data.DEFAULT;
    }

    /** The Style screen's preview: play the chosen animation on your own model, on a loop. */
    private static boolean preview(BipedEntityModel<?> m, net.minecraft.entity.player.PlayerEntity p, float age) {
        if (StyleClient.editing == null || StyleClient.previewAnim == 0 || p != net.minecraft.client.MinecraftClient.getInstance().player) return false;
        var s = StyleClient.editing;
        float t = ((StyleClient.ticks() - StyleClient.previewStart + (age - (float) Math.floor(age))) % 60f) / 60f;
        if (CustomAnims.previewClip != null) { // from the online gallery
            var c = CustomAnims.previewClip;
            float secs = (StyleClient.ticks() - StyleClient.previewStart + (age - (float) Math.floor(age))) / 20f;
            c.apply(m, c.loop ? secs : secs % (c.length + 0.6f), 1f);
            return true;
        }
        switch (StyleClient.previewAnim) {
            case 1 -> transform(m, t, age, s.transformAnim());
            case 2 -> homing(m, t, s.homingAnim());
            case 3 -> fly(m, age, 0.8f, s.flyAnim());
            case 4 -> run(m, age * 0.9f, 1f, 1f, s.runAnim());
            case 5 -> revert(m, t, s.revertAnim());
            case 6 -> victory(m, s.pose(), t, age);
            default -> { return false; }
        }
        return true;
    }

    /** Victory poses (a couple of seconds after transforming, or on /chaossuper pose). */
    private static void victory(BipedEntityModel<?> m, int pose, float t, float age) {
        if (custom(m, 5, pose, t)) return;
        float w = Math.min(1f, Math.min(t * 6f, (1f - t) * 6f)); // ease in and out
        switch (pose) {
            case 1 -> { // finger wag: one arm up and forward, wagging
                set(m.rightArm, -1.9f, -0.3f, 0.25f * MathHelper.sin(age * 1.6f), w);
                set(m.leftArm, 0.1f, 0f, 0.35f, w);
                set(m.head, -0.1f, 0.25f, 0f, w);
            }
            case 2 -> { // thumbs up
                set(m.rightArm, -1.4f, -0.5f, 0.1f, w);
                set(m.leftArm, 0.2f, 0f, 0.1f, w);
                set(m.head, -0.05f, -0.2f, 0f, w);
            }
            case 3 -> { // arms crossed, looking away
                set(m.rightArm, -0.95f, 0.75f, 0.05f, w);
                set(m.leftArm, -0.95f, -0.75f, -0.05f, w);
                set(m.head, -0.1f, 0.55f, 0f, w);
            }
            case 4 -> { // a quick spin with arms out
                float spin = t * 12.6f;
                set(m.rightArm, 0f, 0f, 1.45f, w);
                set(m.leftArm, 0f, 0f, -1.45f, w);
                set(m.head, 0f, MathHelper.sin(spin) * 0.6f, 0f, w);
            }
            case 5 -> { // flex
                set(m.rightArm, -0.4f, 0f, 2.3f, w);
                set(m.leftArm, -0.4f, 0f, -2.3f, w);
                set(m.head, -0.25f, 0f, 0f, w);
            }
            case 6 -> { // salute
                set(m.rightArm, -2.3f, -0.9f, 0f, w);
                set(m.leftArm, 0.05f, 0f, -0.05f, w);
                set(m.head, -0.1f, 0f, 0f, w);
            }
            case 7 -> { // peace sign held up by the face
                set(m.rightArm, -2.1f, -0.4f, 0.2f, w);
                set(m.leftArm, 0.3f, 0f, -0.3f, w);
                set(m.head, 0f, 0.15f, 0.12f, w);
            }
            case 8 -> { // point ahead: "that way!"
                set(m.rightArm, -1.6f, 0f, 0f, w);
                set(m.leftArm, 0.2f, 0f, -0.5f, w);
                set(m.rightLeg, -0.3f, 0f, 0.05f, w);
                set(m.head, -0.05f, 0f, 0f, w);
            }
            case 9 -> { // wave
                set(m.rightArm, -2.8f, 0f, 0.25f + MathHelper.sin(age * 0.6f) * 0.35f, w);
                set(m.head, 0f, -0.15f, 0f, w);
            }
            default -> {}
        }
    }

    private static void set(ModelPart part, float pitch, float yaw, float roll, float w) {
        if (w <= 0f) return;
        part.pitch = MathHelper.lerp(w, part.pitch, pitch);
        part.yaw = MathHelper.lerp(w, part.yaw, yaw);
        part.roll = MathHelper.lerp(w, part.roll, roll);
    }

    // ------------------------------------------------------------------ limbs (from the model's setAngles)

    /** The player being posed right now (custom animations are per player). */
    private static PlayerEntity current;
    private static float currentAge;

    public static void apply(BipedEntityModel<?> m, LivingEntity e, float limbAngle, float limbDistance, float age) {
        if (!ClientConfig.v.poses) return;
        current = e instanceof PlayerEntity pl ? pl : null;
        currentAge = age;
        if (HeroPoses.apply(m, e, age)) { m.hat.copyTransform(m.head); dev.chaossuper.client.ModelCompat.posed(e); return; }
        if (AnimPlayer.apply(m, e)) { m.hat.copyTransform(m.head); dev.chaossuper.client.ModelCompat.posed(e); return; }
        if (e instanceof net.minecraft.entity.player.PlayerEntity pl) {
            if (preview(m, pl, age)) { m.hat.copyTransform(m.head); dev.chaossuper.client.ModelCompat.posed(e); return; }
            float t = StyleClient.posing(pl, age - (float) Math.floor(age));
            if (t >= 0) { victory(m, StyleClient.of(pl).pose(), t, age); m.hat.copyTransform(m.head); dev.chaossuper.client.ModelCompat.posed(e); return; }
        }
        ClientState.FormInfo f = ClientState.form(e.getId());
        ClientState.Action a = ClientState.action(e.getId());
        float delta = age - (float) Math.floor(age);
        if (a != null && (a.action() == Net.ACTION_SPIN_CHARGE || a.action() == Net.ACTION_SPIN_DASH) && ClientState.peelOut(e)) {
            peelOut(m, age, a.action() == Net.ACTION_SPIN_CHARGE);
        } else if (a != null && a.action() != Net.ACTION_TRANSFORM) {
            if (a.action() == Net.ACTION_HOMING) homing(m, a.progress(delta), style(e).homingAnim());
            else if (a.action() == Net.ACTION_REVERT) revert(m, a.progress(delta), style(e).revertAnim());
            else action(m, a.action(), a.progress(delta), age);
        } else if (f != null && f.transforming()) {
            transform(m, f.progress(delta), age, style(e).transformAnim());
        } else if (GrindClient.mode(e) != 0 && GrindClient.mode(e) != dev.chaossuper.level.GrindNet.LOOP) {
            grind(m, e, age);
        } else if (ClientState.wallRun(e) != 0) {
            wallRun(m, age);
        } else if (ClientState.skydiving(e) && !e.isOnGround()) {
            skydive(m, e, age);
        } else if (ClientState.skidding(e) && e.isOnGround() && !e.hasVehicle()) {
            skid(m, age);
        } else if (f != null && f.active() || engineFlying(e)) {
            movement(m, e, limbAngle, limbDistance, age);
        } else if (e.getVehicle() instanceof dev.chaossuper.sonic.SnowboardEntity board) {
            snowboard(m, board, age);
        } else if (dev.chaossuper.sonic.Boarding.isBoarding(e)) {
            board(m, e, age);
        } else if (!speedy(m, e, limbAngle, limbDistance, age) && !personalityPose(m, e, limbAngle, limbDistance, age)) {
            return;
        }
        m.hat.copyTransform(m.head);
        dev.chaossuper.client.ModelCompat.posed(e);
    }

    // ------------------------------------------------------------------ skidding

    /**
     * The skid: leaning back on the heels, lead foot planted out front, back knee bent, arms flung out for balance
     * (and wobbling a little).
     */
    private static void skid(BipedEntityModel<?> m, float age) {
        float wob = MathHelper.sin(age * 1.9f) * 0.06f;
        set(m.rightLeg, -0.85f, 0.1f, 0.06f, 1f);
        set(m.leftLeg, 0.45f, -0.1f, -0.08f, 1f);
        set(m.rightArm, -0.35f, 0.2f, 1.25f + wob, 1f);
        set(m.leftArm, -0.75f, -0.3f, -0.95f - wob, 1f);
        set(m.body, 0f, 0f, 0f, 1f);
        // eyes stay on where you're going while the body leans back
        m.head.pitch -= 0.3f;
    }

    /** Running along a wall: quick strides, arms pumping. */
    private static void wallRun(BipedEntityModel<?> m, float age) {
        float w = age * 1.6f;
        set(m.rightLeg, MathHelper.sin(w) * 1.1f, 0f, 0f, 1f);
        set(m.leftLeg, -MathHelper.sin(w) * 1.1f, 0f, 0f, 1f);
        set(m.rightArm, -MathHelper.sin(w) * 0.9f, 0f, 0.1f, 1f);
        set(m.leftArm, MathHelper.sin(w) * 0.9f, 0f, -0.1f, 1f);
    }

    /**
     * The peel out (Sonic CD's Super Peel Out): leaning forward with arms swept back, legs whirling in a blurred
     * figure-8 that gets faster while revving.
     */
    private static void peelOut(BipedEntityModel<?> m, float age, boolean charging) {
        float w = age * (charging ? 2.6f : 2.0f);
        set(m.rightLeg, MathHelper.sin(w) * 1.35f, 0f, MathHelper.cos(w * 2) * 0.12f, 1f);
        set(m.leftLeg, MathHelper.sin(w + MathHelper.PI) * 1.35f, 0f, -MathHelper.cos(w * 2) * 0.12f, 1f);
        set(m.rightArm, 0.9f, 0f, 0.25f, 1f);
        set(m.leftArm, 0.9f, 0f, -0.25f, 1f);
        set(m.body, 0f, 0f, 0f, 1f);
        m.head.pitch -= 0.3f;
    }

    /** How hard a skydiver is diving (0 flat and spread, 1 a head-down tuck), from how fast they fall. */
    private static float dive(LivingEntity e) {
        double vy = e.getY() - e.prevY;
        return MathHelper.clamp((float) ((-vy - 1.6) / 1.2), 0f, 1f);
    }

    /** Skydiving: spread-eagle, sweeping back into a tuck as the dive steepens. */
    private static void skydive(BipedEntityModel<?> m, LivingEntity e, float age) {
        float d = dive(e), flap = MathHelper.sin(age * 1.3f) * 0.05f;
        set(m.rightArm, MathHelper.lerp(d, -0.2f, 0.25f), 0f, MathHelper.lerp(d, 1.55f, 0.45f) + flap, 1f);
        set(m.leftArm, MathHelper.lerp(d, -0.2f, 0.25f), 0f, MathHelper.lerp(d, -1.55f, -0.45f) - flap, 1f);
        set(m.rightLeg, MathHelper.lerp(d, 0.35f, 0.05f), 0f, MathHelper.lerp(d, 0.4f, 0.06f), 1f);
        set(m.leftLeg, MathHelper.lerp(d, 0.35f, 0.05f), 0f, MathHelper.lerp(d, -0.4f, -0.06f), 1f);
        set(m.body, 0f, 0f, 0f, 1f);
        // the head comes up to look where you're falling
        m.head.pitch = MathHelper.lerp(d, -1.1f, -0.5f);
    }

    private static final java.util.Map<Integer, float[]> SKYDIVE_TILT = new java.util.HashMap<>();

    /** Tips a skydiver face-down (steeper in a dive) and banks them into turns, eased over a few frames. */
    private static void skydiveBody(LivingEntity e, MatrixStack matrices) {
        boolean on = ClientState.skydiving(e) && !e.isOnGround();
        float[] t = SKYDIVE_TILT.computeIfAbsent(e.getId(), k -> new float[2]);
        float pitchT = on ? -(75f + 25f * dive(e)) : 0f;
        // bank from sideways drift relative to where the body faces
        float bankT = 0f;
        if (on) {
            double dx = e.getX() - e.prevX, dz = e.getZ() - e.prevZ;
            Vec3d right = Vec3d.fromPolar(0, e.bodyYaw + 90);
            bankT = (float) MathHelper.clamp((dx * right.x + dz * right.z) * 60, -35, 35);
        }
        t[0] += (pitchT - t[0]) * 0.2f;
        t[1] += (bankT - t[1]) * 0.2f;
        if (!on && Math.abs(t[0]) < 0.5f) {
            SKYDIVE_TILT.remove(e.getId());
            return;
        }
        // pivot at the middle of the body
        matrices.translate(0, 0.9, 0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(t[0]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t[1]));
        matrices.translate(0, -0.9, 0);
    }

    /** How far back to lean while skidding (degrees), eased in and out over a few ticks. */
    private static final java.util.Map<Integer, Float> SKID_LEAN = new java.util.HashMap<>();

    private static void skidBody(LivingEntity e, MatrixStack matrices, float tickDelta) {
        float target = ClientState.skidding(e) && e.isOnGround() ? 22f : 0f;
        float cur = SKID_LEAN.getOrDefault(e.getId(), 0f);
        cur += (target - cur) * 0.25f;
        if (cur < 0.1f && target == 0f) SKID_LEAN.remove(e.getId());
        else SKID_LEAN.put(e.getId(), cur);
        if (cur <= 0.1f) return;
        // pivot at the feet: the whole body tips back onto its heels
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(cur));
    }

    // ------------------------------------------------------------------ outside Super

    private static boolean isSpeedy(LivingEntity e) {
        return ClientState.personalityOf(e.getId()) == dev.chaossuper.personality.Personality.SPEEDY || MachineClient.boosted(e.getUuid());
    }

    /** A Speedy player in mid-air at speed: Sonic's spin jump. */
    private static boolean spinJumping(LivingEntity e) {
        if (!isSpeedy(e) || grounded(e) || e.hasVehicle() || e.isTouchingWater() || e.isFallFlying()) return false;
        if (e instanceof PlayerEntity p && p.getAbilities().flying) return false;
        Vec3d v = motion(e);
        return e.isSprinting() && Math.sqrt(v.x * v.x + v.z * v.z) > 0.18 && Math.abs(v.y) > 0.02;
    }

    /**
     * Speedy's own run, not Super's: past a sprint the arms whip back behind them and the chin comes up; flat out,
     * the legs turn into a figure-eight blur (the peel-out). In the air it curls into a spin jump.
     */
    private static boolean speedy(BipedEntityModel<?> m, LivingEntity e, float limbAngle, float limbDistance, float age) {
        if (!isSpeedy(e) || e.isSneaking() || e.isSwimming() || e.hasVehicle()) return false;
        if (spinJumping(e)) {
            set(m.rightArm, -1.0f, 0f, -0.35f, 1f);
            set(m.leftArm, -1.0f, 0f, 0.35f, 1f);
            set(m.rightLeg, -1.65f, 0f, 0.1f, 1f);
            set(m.leftLeg, -1.65f, 0f, -0.1f, 1f);
            set(m.head, 0.6f, 0f, 0f, 1f);
            return true;
        }
        if (!grounded(e)) return false;
        Vec3d v = motion(e);
        float speed = (float) Math.sqrt(v.x * v.x + v.z * v.z);
        float run = smooth(0.2f, 0.32f, speed);
        if (run <= 0f) return false;
        float peel = smooth(0.42f, 0.62f, speed);
        float stride = Math.min(1f, limbDistance * 1.4f);
        float swing = MathHelper.cos(limbAngle * 0.95f) * 1.45f * stride;
        float pump = MathHelper.cos(limbAngle * 0.95f) * 0.18f * stride;
        // arms whipped back behind, elbows out
        set(m.rightArm, 1.3f + pump, 0.15f, 0.42f, run);
        set(m.leftArm, 1.3f - pump, -0.15f, -0.42f, run);
        // long, springy strides...
        set(m.rightLeg, swing, 0f, 0.04f, run * (1f - peel));
        set(m.leftLeg, -swing, 0f, -0.04f, run * (1f - peel));
        // ...that become the figure-eight peel-out
        float ph = age * 1.9f;
        set(m.rightLeg, MathHelper.sin(ph) * 1.5f, 0f, 0.12f + MathHelper.cos(ph) * 0.22f, peel);
        set(m.leftLeg, MathHelper.sin(ph + PI) * 1.5f, 0f, -0.12f + MathHelper.cos(ph + PI) * 0.22f, peel);
        set(m.head, -0.35f * run, m.head.yaw, 0f, run);
        return true;
    }

    /** The body turn for riding the held board (the head turns back by the same amount to keep looking ahead). */
    private static final float BOARD_TURN = 80f;

    /**
     * Riding the held snowboard: crouched low and sideways, arms out for balance, sinking deeper with speed and on
     * landings; in the air the knees tuck and one hand grabs the board.
     */
    private static void board(BipedEntityModel<?> m, LivingEntity e, float age) {
        Vec3d v = motion(e);
        float speed = (float) Math.min(1.0, Math.sqrt(v.x * v.x + v.z * v.z));
        int air = BoardClient.airTicks(e.getId());
        float land = BoardClient.landing(e.getId());
        float turn = MathHelper.clamp(MathHelper.wrapDegrees(e.bodyYaw - e.prevBodyYaw) / 12f, -1f, 1f);
        float wob = 0.07f * MathHelper.sin(age * 0.3f);
        // look ahead over the shoulder
        m.head.yaw += (float) Math.toRadians(BOARD_TURN);
        if (air > 4) {
            // grab: knees tucked, the leading hand down to the board
            float g = Math.min(1f, (air - 4) / 4f);
            set(m.rightLeg, -0.9f, 0f, 0.25f, g);
            set(m.leftLeg, -0.9f, 0f, -0.25f, g);
            set(m.rightArm, -0.6f, 0f, 0.15f, g);
            set(m.leftArm, -0.2f, 0f, -1.2f, g);
            return;
        }
        float crouch = 0.15f + 0.35f * speed + 0.5f * land;
        set(m.rightLeg, -0.3f * crouch, 0f, 0.32f + 0.12f * crouch, 1f);
        set(m.leftLeg, 0.3f * crouch, 0f, -0.32f - 0.12f * crouch, 1f);
        set(m.rightArm, -0.25f + wob + 0.4f * turn, 0f, 1.05f + 0.25f * speed - 0.3f * turn, 1f);
        set(m.leftArm, 0.25f - wob + 0.4f * turn, 0f, -0.95f - 0.25f * speed - 0.3f * turn, 1f);
    }

    private static void boardBody(LivingEntity e, MatrixStack matrices, float tickDelta) {
        Vec3d v = motion(e);
        float speed = (float) Math.min(1.0, Math.sqrt(v.x * v.x + v.z * v.z));
        float land = BoardClient.landing(e.getId());
        int air = BoardClient.airTicks(e.getId());
        float turn = MathHelper.clamp(MathHelper.wrapDegrees(e.bodyYaw - e.prevBodyYaw) / 12f, -1f, 1f);
        // crouch: sink a little (more on landings)
        matrices.translate(0, -0.12 * (0.3 + speed) - 0.2 * land, 0);
        // stand sideways on the board
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(BOARD_TURN));
        // lean into turns
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-turn * 14f));
        if (air > 8) {
            // big air: a slow 360, board and all
            float h = e.getHeight() * 0.5f;
            matrices.translate(0, h, 0);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((air - 8 + tickDelta) * 22f));
            matrices.translate(0, -h, 0);
        }
    }

    /** Standing sideways on the snowboard: feet apart, arms out for balance, leaning with the turns. */
    private static void snowboard(BipedEntityModel<?> m, dev.chaossuper.sonic.SnowboardEntity board, float age) {
        float wob = 0.08f * MathHelper.sin(age * 0.25f);
        float carve = (float) MathHelper.clamp(board.speed() * 0.25, 0, 0.3);
        set(m.rightLeg, -0.15f, 0f, 0.38f, 1f);
        set(m.leftLeg, 0.15f, 0f, -0.38f, 1f);
        set(m.rightArm, -0.35f + wob, 0f, 1.15f + carve, 1f);
        set(m.leftArm, 0.25f - wob, 0f, -1.0f - carve, 1f);
    }

    private static void transform(BipedEntityModel<?> m, float t, float age, int style) {
        if (custom(m, 0, style, t)) return;
        switch (style) {
            case 1 -> { // power-up roar: fists clenched low, crouched and shaking, then arms thrown up
                float charge = 1f - smooth(0.62f, 0.8f, t), roar = smooth(0.68f, 0.85f, t);
                float shake = charge * 0.06f * MathHelper.sin(age * 4.3f);
                set(m.rightArm, 0.35f + shake, 0f, 0.55f, charge);
                set(m.leftArm, 0.35f - shake, 0f, -0.55f, charge);
                set(m.rightLeg, -0.35f, 0f, 0.25f, charge);
                set(m.leftLeg, -0.35f, 0f, -0.25f, charge);
                set(m.head, 0.25f, 0f, 0f, charge);
                set(m.rightArm, -2.8f, 0f, 0.35f, roar);
                set(m.leftArm, -2.8f, 0f, -0.35f, roar);
                set(m.head, -0.6f, 0f, 0f, roar);
                return;
            }
            case 2 -> { // calm rise: arms slowly open out at the sides, head lifting
                float open = smooth(0.1f, 0.8f, t);
                set(m.rightArm, -0.2f, 0f, 1.25f * open, 1f);
                set(m.leftArm, -0.2f, 0f, -1.25f * open, 1f);
                set(m.rightLeg, 0.15f, 0f, 0.08f, open);
                set(m.leftLeg, 0.15f, 0f, -0.08f, open);
                set(m.head, -0.35f * open, 0f, 0f, 1f);
                return;
            }
            case 3 -> { // spin up: arms out straight while the whole body spins faster (the spin itself is the renderer's)
                set(m.rightArm, 0f, 0f, 1.5f, 1f);
                set(m.leftArm, 0f, 0f, -1.5f, 1f);
                set(m.head, -0.2f, 0f, 0f, 1f);
                return;
            }
            case 4 -> { // point to the sky: one finger raised high, the other fist at the hip, looking up
                float up = smooth(0.15f, 0.6f, t);
                set(m.rightArm, -3.05f, 0f, 0.1f, up);
                set(m.leftArm, 0.2f, 0f, -0.45f, up);
                set(m.head, -0.75f, 0f, 0f, up);
                return;
            }
            case 5 -> { // meditate: legs folded, hands together, rising gently
                float w = smooth(0.05f, 0.4f, t);
                set(m.rightLeg, -1.45f, 0.45f, 0.15f, w);
                set(m.leftLeg, -1.45f, -0.45f, -0.15f, w);
                set(m.rightArm, -1.1f, -0.55f, 0f, w);
                set(m.leftArm, -1.1f, 0.55f, 0f, w);
                set(m.head, 0.2f, 0f, 0f, w);
                return;
            }
            default -> {}
        }
        float curl = 1f - smooth(0.62f, 0.82f, t);
        float burst = smooth(0.7f, 0.9f, t);
        float shake = curl * 0.04f * MathHelper.sin(age * 3.1f);
        // curled tight: arms crossed over the chest, knees up, head down
        set(m.rightArm, -1.35f + shake, -0.35f, -0.65f, curl);
        set(m.leftArm, -1.35f - shake, 0.35f, 0.65f, curl);
        set(m.rightLeg, -0.7f, 0.1f, 0.05f, curl);
        set(m.leftLeg, -0.45f, -0.1f, -0.05f, curl);
        set(m.head, 0.45f, 0f, 0f, curl);
        // then the burst: arms and legs flung wide, head back
        set(m.rightArm, -0.2f, 0f, 2.3f, burst);
        set(m.leftArm, -0.2f, 0f, -2.3f, burst);
        set(m.rightLeg, 0.05f, 0f, 0.3f, burst);
        set(m.leftLeg, 0.05f, 0f, -0.3f, burst);
        set(m.head, -0.45f, 0f, 0f, burst);
    }

    private static void movement(BipedEntityModel<?> m, LivingEntity e, float limbAngle, float limbDistance, float age) {
        Vec3d v = motion(e);
        float speed = (float) v.length();
        int flyStyle = style(e).flyAnim(), runStyle = style(e).runAnim();
        if (flying(e) && flyStyle != 0 && speed > 0.12f) {
            fly(m, age, speed, flyStyle);
        } else if (grounded(e) && runStyle != 0 && speed > 0.35f) {
            run(m, limbAngle, limbDistance, smooth(0.35f, 0.75f, speed), runStyle);
        } else if (flying(e)) {
            float hover = 1f - smooth(0.12f, 0.45f, speed);
            float cruise = smooth(0.12f, 0.45f, speed) * (1f - smooth(1.1f, 1.7f, speed));
            float boost = smooth(1.1f, 1.7f, speed);
            float bob = MathHelper.sin(age * 0.11f);
            // hover: loose arms, one knee bent, a gentle bob
            set(m.rightArm, 0.1f + bob * 0.06f, 0f, 0.38f, hover);
            set(m.leftArm, 0.1f - bob * 0.06f, 0f, -0.38f, hover);
            set(m.rightLeg, 0.4f + bob * 0.05f, 0f, 0.05f, hover);
            set(m.leftLeg, -0.12f, 0f, -0.05f, hover);
            // cruise: the classic one-arm-forward flight
            set(m.rightArm, -2.95f, 0f, 0.12f, cruise);
            set(m.leftArm, 0.3f, 0f, -0.12f, cruise);
            set(m.rightLeg, 0.18f + bob * 0.04f, 0f, 0.02f, cruise);
            set(m.leftLeg, 0.05f - bob * 0.04f, 0f, -0.02f, cruise);
            // boost: both arms swept back, legs together, head tucked into the wind
            float flutter = 0.05f * MathHelper.sin(age * 1.7f);
            set(m.rightArm, 0.65f + flutter, 0f, 0.22f, boost);
            set(m.leftArm, 0.65f - flutter, 0f, -0.22f, boost);
            set(m.rightLeg, 0.12f + flutter, 0f, 0.03f, boost);
            set(m.leftLeg, 0.12f - flutter, 0f, -0.03f, boost);
            set(m.head, -0.9f, m.head.yaw, 0f, boost * 0.6f);
        } else if (grounded(e)) {
            float run = smooth(0.35f, 0.75f, speed);
            if (run <= 0f) return;
            float swing = MathHelper.cos(limbAngle * 1.25f) * 1.5f * Math.min(1f, limbDistance * 1.3f);
            set(m.rightArm, 1.0f, 0f, 0.28f, run);
            set(m.leftArm, 1.0f, 0f, -0.28f, run);
            set(m.rightLeg, swing, 0f, 0f, run);
            set(m.leftLeg, -swing, 0f, 0f, run);
        }
    }

    /** Flight variants (the classic one-arm flight is in movement()). */
    private static void fly(BipedEntityModel<?> m, float age, float speed, int style) {
        if (custom(m, 2, style, 0)) return;
        float bob = MathHelper.sin(age * 0.11f) * 0.04f;
        switch (style) {
            case 0 -> { set(m.rightArm, -2.95f, 0f, 0.12f, 1f); set(m.leftArm, 0.3f, 0f, -0.12f, 1f); set(m.rightLeg, 0.18f, 0f, 0.02f, 1f); set(m.leftLeg, 0.05f, 0f, -0.02f, 1f); }
            case 1 -> { // both fists forward
                set(m.rightArm, -2.95f, -0.12f, 0f, 1f); set(m.leftArm, -2.95f, 0.12f, 0f, 1f);
                set(m.rightLeg, 0.1f + bob, 0f, 0.03f, 1f); set(m.leftLeg, 0.1f - bob, 0f, -0.03f, 1f);
            }
            case 2 -> { // arms swept back
                set(m.rightArm, 0.75f, 0f, 0.3f, 1f); set(m.leftArm, 0.75f, 0f, -0.3f, 1f);
                set(m.rightLeg, 0.15f + bob, 0f, 0.03f, 1f); set(m.leftLeg, 0.15f - bob, 0f, -0.03f, 1f);
                set(m.head, -0.5f, m.head.yaw, 0f, 0.6f);
            }
            case 4 -> { // dive bomb: arms pinned to the sides, legs together, head first
                set(m.rightArm, 0.05f, 0f, 0.05f, 1f); set(m.leftArm, 0.05f, 0f, -0.05f, 1f);
                set(m.rightLeg, 0.05f, 0f, -0.02f, 1f); set(m.leftLeg, 0.05f, 0f, 0.02f, 1f);
                set(m.head, -0.6f, m.head.yaw, 0f, 0.7f);
            }
            case 5 -> { // swimming through the air: breaststroke arms and frog kicks
                float st = MathHelper.sin(age * 0.18f);
                set(m.rightArm, -2.4f + st * 0.5f, 0f, 0.6f + st * 0.6f, 1f); set(m.leftArm, -2.4f + st * 0.5f, 0f, -0.6f - st * 0.6f, 1f);
                set(m.rightLeg, 0.3f - st * 0.3f, 0f, 0.2f + st * 0.2f, 1f); set(m.leftLeg, 0.3f - st * 0.3f, 0f, -0.2f - st * 0.2f, 1f);
            }
            default -> { // relaxed: like sitting on the air, hands behind the head
                set(m.rightArm, -2.6f, 0.6f, -0.4f, 1f); set(m.leftArm, -2.6f, -0.6f, 0.4f, 1f);
                set(m.rightLeg, -1.0f, 0.15f, 0.1f, 1f); set(m.leftLeg, -0.3f + bob, -0.1f, -0.05f, 1f);
            }
        }
    }

    /** Running variants (0, arms-out lean, is the default in movement()). */
    private static void run(BipedEntityModel<?> m, float limbAngle, float limbDistance, float w, int style) {
        if (custom(m, 3, style, 0)) return;
        float swing = MathHelper.cos(limbAngle * 1.25f) * 1.5f * Math.min(1f, limbDistance * 1.3f);
        set(m.rightLeg, swing, 0f, 0f, w);
        set(m.leftLeg, -swing, 0f, 0f, w);
        switch (style) {
            case 0 -> { set(m.rightArm, 1.0f, 0f, 0.28f, w); set(m.leftArm, 1.0f, 0f, -0.28f, w); }
            case 1 -> { set(m.rightArm, 1.35f, 0f, 0.12f, w); set(m.leftArm, 1.35f, 0f, -0.12f, w); set(m.head, 0.25f, m.head.yaw, 0f, w); }
            case 2 -> { set(m.rightArm, -swing * 0.9f, 0f, 0.1f, w); set(m.leftArm, swing * 0.9f, 0f, -0.1f, w); }
            case 4 -> { // skating: long side-to-side glides, arms swinging wide
                float g = MathHelper.cos(limbAngle * 0.6f);
                set(m.rightLeg, g * 0.5f, 0f, 0.25f + Math.max(0, g) * 0.3f, w);
                set(m.leftLeg, -g * 0.5f, 0f, -0.25f - Math.max(0, -g) * 0.3f, w);
                set(m.rightArm, -g * 0.8f, 0f, 0.5f, w); set(m.leftArm, g * 0.8f, 0f, -0.5f, w);
            }
            case 5 -> { // hands behind the head, cool as anything
                set(m.rightArm, -2.6f, 0.6f, -0.4f, w); set(m.leftArm, -2.6f, -0.6f, 0.4f, w);
            }
            default -> {}
        }
    }

    private static void homing(BipedEntityModel<?> m, float p, int style) {
        if (custom(m, 1, style, p)) return;
        float ww = Math.min(1f, p * 6f) * (1f - smooth(0.85f, 1f, p));
        switch (style) {
            case 1 -> { // flying kick: one leg out straight, arms back
                set(m.rightLeg, -1.55f, 0f, 0.05f, ww); set(m.leftLeg, 0.6f, 0f, -0.05f, ww);
                set(m.rightArm, 0.7f, 0f, 0.4f, ww); set(m.leftArm, 0.7f, 0f, -0.4f, ww);
            }
            case 2 -> { // dive punch: one fist forward, the other drawn back
                set(m.rightArm, -1.6f, -0.1f, 0f, ww); set(m.leftArm, 0.6f, 0f, -0.2f, ww);
                set(m.rightLeg, 0.3f, 0f, 0.05f, ww); set(m.leftLeg, 0.1f, 0f, -0.05f, ww);
                set(m.head, -0.3f, m.head.yaw, 0f, ww);
            }
            case 3 -> { // axe kick: one leg swung high overhead, arms out for balance
                set(m.rightLeg, -2.7f, 0f, 0.05f, ww); set(m.leftLeg, 0.3f, 0f, -0.05f, ww);
                set(m.rightArm, -0.2f, 0f, 1.1f, ww); set(m.leftArm, -0.2f, 0f, -1.1f, ww);
                set(m.head, 0.3f, m.head.yaw, 0f, ww);
            }
            case 4 -> { // drill: both arms forward together, legs straight and tight
                set(m.rightArm, -3.0f, 0.18f, 0f, ww); set(m.leftArm, -3.0f, -0.18f, 0f, ww);
                set(m.rightLeg, 0.1f, 0f, -0.04f, ww); set(m.leftLeg, 0.1f, 0f, 0.04f, ww);
                set(m.head, -0.2f, 0f, 0f, ww);
            }
            default -> {
                set(m.rightArm, -1.0f, 0f, -0.35f, ww); set(m.leftArm, -1.0f, 0f, 0.35f, ww);
                set(m.rightLeg, -1.65f, 0f, 0.1f, ww); set(m.leftLeg, -1.65f, 0f, -0.1f, ww);
                set(m.head, 0.6f, 0f, 0f, ww);
            }
        }
    }

    private static void revert(BipedEntityModel<?> m, float p, int style) {
        if (custom(m, 4, style, p)) return;
        switch (style) {
            case 1 -> { // shrug
                float w = pulse(p);
                set(m.rightArm, -0.3f, 0f, 0.9f, w); set(m.leftArm, -0.3f, 0f, -0.9f, w);
                set(m.head, 0f, m.head.yaw, 0.25f, w);
            }
            case 2 -> { // dusting off: brushing one shoulder, then the other
                float w = pulse(p), side = MathHelper.sin(p * 18f);
                set(m.rightArm, -1.3f, 0.9f, 0f, w * Math.max(0, side)); set(m.leftArm, -1.3f, -0.9f, 0f, w * Math.max(0, -side));
                set(m.head, 0.2f, m.head.yaw, 0f, w);
            }
            case 3 -> {}
            case 4 -> { // drop to one knee, catching your breath
                float w = pulse(p);
                set(m.rightLeg, -1.5f, 0f, 0.1f, w); set(m.leftLeg, 0.4f, 0f, -0.05f, w);
                set(m.rightArm, -0.9f, 0f, 0.2f, w); set(m.leftArm, 0.1f, 0f, -0.15f, w);
                set(m.head, 0.55f, m.head.yaw, 0f, w);
            }
            case 5 -> { // wave goodbye to the power
                float w = pulse(p);
                set(m.rightArm, -2.7f, 0f, 0.3f + MathHelper.sin(p * 30f) * 0.35f, w);
                set(m.head, -0.2f, m.head.yaw, 0f, w);
            }
            default -> {
                float fling = pulse(Math.min(1f, p * 2.2f));
                float slump = smooth(0.45f, 0.7f, p) * (1f - smooth(0.85f, 1f, p));
                set(m.rightArm, -2.6f, 0f, 0.5f, fling); set(m.leftArm, -2.6f, 0f, -0.5f, fling);
                set(m.head, -0.7f, m.head.yaw, 0f, fling);
                set(m.rightArm, 0.15f, 0f, 0.08f, slump); set(m.leftArm, 0.15f, 0f, -0.08f, slump);
                set(m.head, 0.6f, m.head.yaw, 0f, slump);
            }
        }
    }

    private static void action(BipedEntityModel<?> m, int action, float p, float age) {
        float w = pulse(p);
        switch (action) {
            case Net.ACTION_CHAOS_CONTROL -> {
                // an emerald held high
                set(m.rightArm, -2.95f, -0.1f, 0.1f, w);
                set(m.leftArm, -0.25f, 0f, -0.45f, w);
                set(m.head, -0.55f, m.head.yaw, 0f, w);
            }
            case Net.ACTION_BLAST -> {
                float curl = (1f - smooth(0.3f, 0.45f, p)) * smooth(0f, 0.12f, p);
                float out = smooth(0.3f, 0.45f, p) * (1f - smooth(0.8f, 1f, p));
                set(m.rightArm, -1.35f, -0.35f, -0.65f, curl);
                set(m.leftArm, -1.35f, 0.35f, 0.65f, curl);
                set(m.rightLeg, -0.7f, 0f, 0f, curl);
                set(m.leftLeg, -0.5f, 0f, 0f, curl);
                set(m.head, 0.45f, 0f, 0f, curl);
                set(m.rightArm, -0.1f, 0f, 2.45f, out);
                set(m.leftArm, -0.1f, 0f, -2.45f, out);
                set(m.rightLeg, 0f, 0f, 0.55f, out);
                set(m.leftLeg, 0f, 0f, -0.55f, out);
                set(m.head, -0.5f, 0f, 0f, out);
            }
            case Net.ACTION_SPIN_CHARGE, Net.ACTION_SPIN_DASH -> {
                // curled into a ball (it spins in the renderer)
                set(m.rightArm, -1.0f, 0f, -0.35f, 1f);
                set(m.leftArm, -1.0f, 0f, 0.35f, 1f);
                set(m.rightLeg, -1.65f, 0f, 0.1f, 1f);
                set(m.leftLeg, -1.65f, 0f, -0.1f, 1f);
                set(m.head, 0.6f, 0f, 0f, 1f);
            }
            case Net.ACTION_HOMING -> {
                // a tight spinning ball (the spin itself is in the renderer)
                float ww = Math.min(1f, p * 6f) * (1f - smooth(0.85f, 1f, p));
                set(m.rightArm, -1.0f, 0f, -0.35f, ww);
                set(m.leftArm, -1.0f, 0f, 0.35f, ww);
                set(m.rightLeg, -1.65f, 0f, 0.1f, ww);
                set(m.leftLeg, -1.65f, 0f, -0.1f, ww);
                set(m.head, 0.6f, 0f, 0f, ww);
            }
            case Net.ACTION_WARP, Net.ACTION_TIME_WARP, Net.ACTION_PHANTOM, Net.ACTION_SCAN -> {
                float sway = 0.08f * MathHelper.sin(age * 0.9f);
                set(m.rightArm, -1.45f + sway, -0.25f, 0f, w);
                set(m.leftArm, -1.45f - sway, 0.25f, 0f, w);
            }
            case Net.ACTION_REVERT -> {
                // the gems burst away: arms flung up and out, head back, then a tired slump
                float fling = pulse(Math.min(1f, p * 2.2f));
                float slump = smooth(0.45f, 0.7f, p) * (1f - smooth(0.85f, 1f, p));
                set(m.rightArm, -2.6f, 0f, 0.5f, fling);
                set(m.leftArm, -2.6f, 0f, -0.5f, fling);
                set(m.head, -0.7f, m.head.yaw, 0f, fling);
                set(m.rightArm, 0.15f, 0f, 0.08f, slump);
                set(m.leftArm, 0.15f, 0f, -0.08f, slump);
                set(m.head, 0.6f, m.head.yaw, 0f, slump);
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ personality moves (outside Super)

    private static dev.chaossuper.personality.Personality per(LivingEntity e) {
        return ClientState.personalityOf(e.getId());
    }

    /** In the air long enough, and not dropping like a stone: flying (Clever) or gliding (Tough). */
    private static boolean airborneSlow(LivingEntity e) {
        if (grounded(e) || e.isTouchingWater() || e.hasVehicle() || e.isFallFlying() || e.isClimbing()) return false;
        if (e instanceof PlayerEntity p && p.getAbilities().flying) return false;
        return PoseTracker.airTicks(e.getId()) >= 7 && motion(e).y > -0.14;
    }

    private static boolean personalityPose(BipedEntityModel<?> m, LivingEntity e, float limbAngle, float limbDistance, float age) {
        if (e.isSneaking() && per(e) != dev.chaossuper.personality.Personality.PSYCHIC || e.isSwimming()) return false;
        Vec3d v = motion(e);
        float h = (float) Math.sqrt(v.x * v.x + v.z * v.z);
        float bob = MathHelper.sin(age * 0.35f);
        switch (per(e)) {
            case CLEVER -> {
                if (!airborneSlow(e)) return false;
                // flying: arms out and up for balance, legs paddling, a bob as you climb
                float climb = smooth(-0.05f, 0.2f, (float) v.y);
                set(m.rightArm, -0.35f - 0.25f * climb + bob * 0.08f, 0f, 0.95f, 1f);
                set(m.leftArm, -0.35f - 0.25f * climb - bob * 0.08f, 0f, -0.95f, 1f);
                float kick = MathHelper.sin(age * 0.9f) * 0.35f;
                set(m.rightLeg, 0.2f + kick, 0f, 0.08f, 1f);
                set(m.leftLeg, 0.2f - kick, 0f, -0.08f, 1f);
                set(m.head, -0.2f, m.head.yaw, 0f, 0.6f);
                return true;
            }
            case TOUGH -> {
                if (!airborneSlow(e) || h < 0.1f) return false;
                // gliding: both arms straight out ahead, legs trailing
                set(m.rightArm, -2.9f, 0.12f, 0.15f, 1f);
                set(m.leftArm, -2.9f, -0.12f, -0.15f, 1f);
                set(m.rightLeg, 0.15f + bob * 0.05f, 0f, 0.06f, 1f);
                set(m.leftLeg, 0.15f - bob * 0.05f, 0f, -0.06f, 1f);
                set(m.head, -1.1f, m.head.yaw, 0f, 1f);
                return true;
            }
            case PSYCHIC -> {
                if (grounded(e) || !e.isSneaking() || v.y > -0.02 || v.y < -0.2) return false;
                // drifting down: arms spread, palms down, legs crossed
                set(m.rightArm, -0.2f, 0f, 1.05f + bob * 0.05f, 1f);
                set(m.leftArm, -0.2f, 0f, -1.05f - bob * 0.05f, 1f);
                set(m.rightLeg, -0.25f, 0.3f, 0.12f, 1f);
                set(m.leftLeg, -0.25f, -0.3f, -0.12f, 1f);
                set(m.head, -0.25f, m.head.yaw, 0f, 1f);
                return true;
            }
            case ACROBATIC -> {
                float f = PoseTracker.flip(e.getId(), age - (float) Math.floor(age));
                if (f < 0) return false;
                // tucked tight for the flip
                float tuck = pulse(f);
                set(m.rightArm, -0.6f, 0f, -0.2f, tuck);
                set(m.leftArm, -0.6f, 0f, 0.2f, tuck);
                set(m.rightLeg, -1.7f, 0f, 0.05f, tuck);
                set(m.leftLeg, -1.7f, 0f, -0.05f, tuck);
                set(m.head, 0.5f, m.head.yaw, 0f, tuck);
                return true;
            }
            case CHEERFUL -> {
                if (grounded(e) || e.isTouchingWater() || PoseTracker.airTicks(e.getId()) < 2 || v.y < -0.4) return false;
                // a happy jump: arms up, heels kicked back
                set(m.rightArm, -2.7f, 0f, 0.45f + bob * 0.1f, 1f);
                set(m.leftArm, -2.7f, 0f, -0.45f - bob * 0.1f, 1f);
                set(m.rightLeg, 0.55f, 0f, 0.1f, 1f);
                set(m.leftLeg, 0.55f, 0f, -0.1f, 1f);
                set(m.head, -0.3f, m.head.yaw, 0f, 1f);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** The body side of the personality moves: the glide leans flat, the flip spins, flight tips forward. */
    private static void personalityBody(LivingEntity e, MatrixStack matrices, float tickDelta) {
        float height = e.getHeight() * 0.5f;
        Vec3d v = motion(e);
        float h = (float) Math.sqrt(v.x * v.x + v.z * v.z);
        switch (per(e)) {
            case TOUGH -> {
                if (!airborneSlow(e) || h < 0.1f) return;
                matrices.translate(0, height, 0);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-75f * smooth(0.1f, 0.25f, h)));
                matrices.translate(0, -height, 0);
            }
            case CLEVER -> {
                if (!airborneSlow(e)) return;
                matrices.translate(0, height, 0);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-25f * smooth(0.05f, 0.3f, h)));
                matrices.translate(0, -height, 0);
            }
            case ACROBATIC -> {
                float f = PoseTracker.flip(e.getId(), tickDelta);
                if (f < 0) return;
                float ease = f * f * (3 - 2 * f);
                matrices.translate(0, height, 0);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360f * ease));
                matrices.translate(0, -height, 0);
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ whole body (from the renderer's setupTransforms)

    private static void speedyBody(LivingEntity e, MatrixStack matrices, float tickDelta) {
        if (dev.chaossuper.sonic.Boarding.isBoarding(e)) {
            boardBody(e, matrices, tickDelta);
            return;
        }
        if (e.hasVehicle() || e.isSwimming()) return;
        if (!isSpeedy(e)) {
            personalityBody(e, matrices, tickDelta);
            return;
        }
        if (e.isSneaking()) return;
        float height = e.getHeight() * 0.5f;
        if (spinJumping(e)) {
            matrices.translate(0, height, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-(e.age + tickDelta) * 42f));
            matrices.translate(0, -height, 0);
            return;
        }
        if (!grounded(e)) return;
        Vec3d v = motion(e);
        float speed = (float) Math.sqrt(v.x * v.x + v.z * v.z);
        float run = smooth(0.2f, 0.32f, speed);
        if (run <= 0f) return;
        float peel = smooth(0.42f, 0.62f, speed);
        float bob = MathHelper.abs(MathHelper.sin((e.age + tickDelta) * 0.9f)) * 0.06f * run * (1f - peel);
        matrices.translate(0, bob, 0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-(18f + 10f * peel) * run));
    }

    public static void body(LivingEntity e, MatrixStack matrices, float tickDelta) {
        boolean self = e == net.minecraft.client.MinecraftClient.getInstance().player;
        if (!ClientConfig.v.poses) return;
        HeroPoses.body(e, matrices);
        AnimPlayer.root(e, matrices);
        int rooted = superRoot(e, matrices);
        if (self && !Float.isNaN(SuperMovement.loopAngle) || !self && GrindClient.mode(e) == dev.chaossuper.level.GrindNet.LOOP) {
            // running a wall or a loop: lean back with the surface, upside down at the top (others see it too)
            float h = e.getHeight() * 0.5f;
            float deg = self ? (float) Math.toDegrees(SuperMovement.loopAngle) : GrindClient.roll(e) * 2f;
            matrices.translate(0, h, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg));
            matrices.translate(0, -h, 0);
            return;
        }
        if (GrindClient.mode(e) != 0 && GrindClient.mode(e) != dev.chaossuper.level.GrindNet.LOOP) {
            // side-on stance on the rail, leaning with its bank; a full spin during a rail hop
            float hop = GrindClient.hop(e, tickDelta);
            float h = e.getHeight() * 0.5f;
            if (hop > 0) {
                matrices.translate(0, h, 0);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(hop * 360f * (GrindClient.mode(e) == dev.chaossuper.level.GrindNet.HOP_LEFT ? 1 : -1)));
                matrices.translate(0, -h, 0);
            }
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-GrindClient.roll(e)));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(60f));
            return;
        }
        skidBody(e, matrices, tickDelta);
        skydiveBody(e, matrices);
        // a skydive is its own pose: no flips or spins on top of it
        if (ClientState.skydiving(e) && !e.isOnGround()) return;
        int wall = ClientState.wallRun(e);
        if (wall != 0) {
            // lean in toward the wall (pivot at the feet)
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wall * 28f));
        }
        ClientState.FormInfo f = ClientState.form(e.getId());
        ClientState.Action a = ClientState.action(e.getId());
        float height = e.getHeight() * 0.5f;
        if (a != null && (a.action() == Net.ACTION_SPIN_CHARGE || a.action() == Net.ACTION_SPIN_DASH) && ClientState.peelOut(e)) {
            // the peel out: leaning hard into the run, pivoting at the feet
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(a.action() == Net.ACTION_SPIN_CHARGE ? -24f : -16f));
            return;
        }
        if (a != null && (a.action() == Net.ACTION_SPIN_CHARGE || a.action() == Net.ACTION_SPIN_DASH)) {
            // a fast spin around the waist, lower to the ground while revving
            float t = (ClientState.ticks - a.start()) + tickDelta;
            matrices.translate(0, height * (a.action() == Net.ACTION_SPIN_CHARGE ? 0.6f : 0.75f), 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-t * (a.action() == Net.ACTION_SPIN_CHARGE ? 70f : 50f)));
            matrices.translate(0, -height, 0);
            return;
        }
        if (a != null && a.action() == Net.ACTION_HOMING && style(e).homingAnim() == 0) {
            float p = a.progress(tickDelta);
            matrices.translate(0, height, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-p * 900f));
            matrices.translate(0, -height, 0);
            return;
        }
        boolean engine = engineFlying(e);
        if ((f == null || !f.transforming() && !f.active()) && !engine) {
            speedyBody(e, matrices, tickDelta);
            return;
        }
        if (f != null && f.transforming()) {
            float t = f.progress(tickDelta);
            // spin up while charging, settle after the burst
            float spin = style(e).transformAnim() == 3 ? t * t * 2600f : style(e).transformAnim() == 2 ? 0f : t < 0.75f ? t * t * 900f : 0f;
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
            return;
        }
        // a custom flight animation that moves the whole body (its root bone) takes over from the built-in lean
        if ((f == null || !f.active()) && !engine || !ClientConfig.v.flightLean || rooted == 2) return;
        Vec3d v = motion(e);
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        if (flying(e)) {
            float blend = smooth(0.12f, 0.5f, (float) v.length());
            if (blend <= 0f) return;
            // angle of travel from straight up: 90 = level flight, 180 = diving
            float fromUp = (float) Math.toDegrees(Math.atan2(horiz, v.y));
            float lean = MathHelper.clamp(fromUp, 0f, 165f) * blend;
            // lean toward the direction we're actually moving, relative to where the body faces
            float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, e.prevBodyYaw, e.bodyYaw);
            float moveYaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            float rel = MathHelper.wrapDegrees(moveYaw - bodyYaw) * blend * smooth(0.05f, 0.3f, (float) horiz);
            matrices.translate(0, height, 0);
            matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(rel));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-lean)); // same direction vanilla's elytra pose leans
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rel));
            matrices.translate(0, -height, 0);
        } else if (grounded(e)) {
            float run = smooth(0.35f, 0.75f, (float) horiz);
            if (run > 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-14f * run));
        }
    }
}
