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
    public static Vec3d motion(LivingEntity e) {
        return new Vec3d(e.getX() - e.prevX, e.getY() - e.prevY, e.getZ() - e.prevZ);
    }

    public static boolean flying(LivingEntity e) {
        if (e instanceof PlayerEntity p && p == MinecraftClient.getInstance().player) return p.getAbilities().flying;
        return !e.isOnGround() && !e.isTouchingWater() && !e.hasVehicle();
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Ease in and back out across an action's life. */
    private static float pulse(float p) {
        return MathHelper.sin(MathHelper.clamp(p, 0f, 1f) * PI);
    }

    private static void set(ModelPart part, float pitch, float yaw, float roll, float w) {
        if (w <= 0f) return;
        part.pitch = MathHelper.lerp(w, part.pitch, pitch);
        part.yaw = MathHelper.lerp(w, part.yaw, yaw);
        part.roll = MathHelper.lerp(w, part.roll, roll);
    }

    // ------------------------------------------------------------------ limbs (from the model's setAngles)

    public static void apply(BipedEntityModel<?> m, LivingEntity e, float limbAngle, float limbDistance, float age) {
        if (!ClientConfig.v.poses) return;
        ClientState.FormInfo f = ClientState.form(e.getId());
        ClientState.Action a = ClientState.action(e.getId());
        float delta = age - (float) Math.floor(age);
        if (a != null && a.action() != Net.ACTION_TRANSFORM) {
            action(m, a.action(), a.progress(delta), age);
        } else if (f != null && f.transforming()) {
            transform(m, f.progress(delta), age);
        } else if (f != null && f.active()) {
            movement(m, e, limbAngle, limbDistance, age);
        } else {
            return;
        }
        m.hat.copyTransform(m.head);
    }

    private static void transform(BipedEntityModel<?> m, float t, float age) {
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
        if (flying(e)) {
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
        } else if (e.isOnGround()) {
            float run = smooth(0.35f, 0.75f, speed);
            if (run <= 0f) return;
            float swing = MathHelper.cos(limbAngle * 1.25f) * 1.5f * Math.min(1f, limbDistance * 1.3f);
            set(m.rightArm, 1.0f, 0f, 0.28f, run);
            set(m.leftArm, 1.0f, 0f, -0.28f, run);
            set(m.rightLeg, swing, 0f, 0f, run);
            set(m.leftLeg, -swing, 0f, 0f, run);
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

    // ------------------------------------------------------------------ whole body (from the renderer's setupTransforms)

    public static void body(LivingEntity e, MatrixStack matrices, float tickDelta) {
        if (!ClientConfig.v.poses) return;
        ClientState.FormInfo f = ClientState.form(e.getId());
        ClientState.Action a = ClientState.action(e.getId());
        float height = e.getHeight() * 0.5f;
        if (a != null && a.action() == Net.ACTION_HOMING) {
            float p = a.progress(tickDelta);
            matrices.translate(0, height, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-p * 900f));
            matrices.translate(0, -height, 0);
            return;
        }
        if (f == null) return;
        if (f.transforming()) {
            float t = f.progress(tickDelta);
            // spin up while charging, settle after the burst
            float spin = t < 0.75f ? t * t * 900f : 0f;
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
            return;
        }
        if (!f.active() || !ClientConfig.v.flightLean) return;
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
        } else if (e.isOnGround()) {
            float run = smooth(0.35f, 0.75f, (float) horiz);
            if (run > 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-14f * run));
        }
    }
}
