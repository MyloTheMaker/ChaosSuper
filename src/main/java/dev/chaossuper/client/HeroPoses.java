package dev.chaossuper.client;

import dev.chaossuper.hero.HeroMoments;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * The poses that go with the big moments, for everyone who can see them: the superhero landing (drop to one knee,
 * fist to the ground, then rise), the power-up after transforming (arms flung wide, chest up), the finisher strike,
 * the Sovereign Decree (both arms raised), and being pruned (thrown off balance).
 */
public final class HeroPoses {
    private HeroPoses() {}

    public static final int POWER_UP = 100, TRICK = 101, PARRY = 102, TRICK_KICK = 103, SLIDE = 104;
    private record Run(int kind, long at, float len) {}
    private static final Map<Integer, Run> RUNS = new HashMap<>();

    public static void start(int entity, int kind) {
        float len = switch (kind) {
            case HeroMoments.LANDING -> 1.3f;
            case POWER_UP -> 1.6f;
            case HeroMoments.FINISHER -> 1.0f;
            case HeroMoments.DECREE -> 1.6f;
            case HeroMoments.PRUNED -> 1.0f;
            case TRICK -> 0.45f;
            case PARRY -> 0.35f;
            case TRICK_KICK -> 0.4f;
            case SLIDE -> 0.2f;
            default -> 0;
        };
        if (len <= 0) return;
        Run old = RUNS.get(entity);
        long now = System.currentTimeMillis();
        // a held pose (the slide) is kept going rather than restarted every tick
        if (kind == SLIDE && old != null && old.kind == SLIDE) RUNS.put(entity, new Run(kind, old.at, (now - old.at) / 1000f + len));
        else RUNS.put(entity, new Run(kind, now, len));
    }

    static void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        RUNS.values().removeIf(r -> now - r.at > r.len * 1000);
    }

    private static float t(Run r) {
        return (System.currentTimeMillis() - r.at) / 1000f;
    }

    private static float ease(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** How strongly the pose holds: in quickly, out at the end. */
    private static float weight(Run r) {
        float t = t(r);
        return ease(t / 0.08f) * ease((r.len - t) / 0.4f);
    }

    private static void set(ModelPart p, float pitch, float yaw, float roll, float w) {
        p.pitch = MathHelper.lerp(w, p.pitch, pitch);
        p.yaw = MathHelper.lerp(w, p.yaw, yaw);
        p.roll = MathHelper.lerp(w, p.roll, roll);
    }

    /** Poses the model if this entity is in a moment. Returns true if it did. */
    public static boolean apply(BipedEntityModel<?> m, LivingEntity e, float age) {
        Run r = RUNS.get(e.getId());
        if (r == null) return false;
        float w = weight(r), t = t(r);
        switch (r.kind) {
            case HeroMoments.LANDING -> { // one knee down, fist to the ground, head bowed; looks up at the end
                float lift = ease((t - 0.7f) / 0.4f);
                set(m.rightLeg, 0.15f, 0, 0.05f, w);
                set(m.leftLeg, -1.45f, -0.15f, -0.1f, w);
                set(m.rightArm, -0.35f, 0.1f, 0.25f, w);
                set(m.leftArm, 0.55f, 0, -0.9f, w);
                set(m.head, MathHelper.lerp(lift, 0.55f, -0.25f), 0, 0, w);
                set(m.body, 0.45f, 0, 0, w);
            }
            case POWER_UP -> { // arms flung wide, fists clenched, chest up, a slow float
                float k = ease(t / 0.25f);
                set(m.rightArm, -0.25f, 0, MathHelper.lerp(k, 0.3f, 1.25f), w);
                set(m.leftArm, -0.25f, 0, MathHelper.lerp(k, -0.3f, -1.25f), w);
                set(m.head, -0.35f, 0, 0, w);
                set(m.body, -0.12f, 0, 0, w);
                set(m.rightLeg, 0.1f, 0, 0.18f, w);
                set(m.leftLeg, -0.05f, 0, -0.18f, w);
            }
            case HeroMoments.FINISHER -> { // a straight punch, everything behind it
                float k = ease(t / 0.12f);
                set(m.rightArm, MathHelper.lerp(k, -0.2f, -1.6f), 0.1f, 0, w);
                set(m.leftArm, 0.7f, 0, -0.3f, w);
                set(m.body, 0, -0.35f * k, 0, w);
                set(m.rightLeg, 0.45f, 0, 0, w);
                set(m.leftLeg, -0.55f, 0, 0, w);
            }
            case HeroMoments.DECREE -> { // both arms raised, then brought down with the lightning
                float down = ease((t - 0.9f) / 0.2f);
                set(m.rightArm, MathHelper.lerp(down, -2.9f, -1.2f), 0, MathHelper.lerp(down, 0.25f, 0.6f), w);
                set(m.leftArm, MathHelper.lerp(down, -2.9f, -1.2f), 0, MathHelper.lerp(down, -0.25f, -0.6f), w);
                set(m.head, MathHelper.lerp(down, -0.5f, 0.1f), 0, 0, w);
            }
            case TRICK -> { // a tucked flip, arms in
                set(m.rightArm, -0.6f, 0, 0.9f, w);
                set(m.leftArm, -0.6f, 0, -0.9f, w);
                set(m.rightLeg, -1.2f, 0, 0.1f, w);
                set(m.leftLeg, -1.2f, 0, -0.1f, w);
            }
            case TRICK_KICK -> { // a sweeping kick that throws the crescent
                float k = ease(t / 0.15f);
                set(m.rightLeg, MathHelper.lerp(k, 0, -1.5f), 0.5f * k, 0, w);
                set(m.rightArm, 0.6f, 0, 0.5f, w);
                set(m.leftArm, -0.4f, 0, -0.7f, w);
                set(m.body, 0, 0.5f * k, 0, w);
            }
            case SLIDE -> { // feet first, leaning back, one arm out
                set(m.rightLeg, -1.4f, 0, 0.1f, w);
                set(m.leftLeg, -1.2f, 0, -0.1f, w);
                set(m.rightArm, 0.4f, 0, 0.9f, w);
                set(m.leftArm, -0.3f, 0, -0.5f, w);
                set(m.head, 0.3f, 0, 0, w);
            }
            case PARRY -> { // forearm up, braced
                set(m.rightArm, -1.7f, -0.6f, 0, w);
                set(m.leftArm, -0.9f, 0.4f, 0, w);
                set(m.body, 0, 0.3f, 0, w);
            }
            case HeroMoments.PRUNED -> { // flailing, off balance
                float s = MathHelper.sin(age * 1.4f);
                set(m.rightArm, -2.2f + s * 0.5f, 0, 0.8f, w);
                set(m.leftArm, -2.2f - s * 0.5f, 0, -0.8f, w);
                set(m.rightLeg, s * 0.6f, 0, 0.2f, w);
                set(m.leftLeg, -s * 0.6f, 0, -0.2f, w);
            }
            default -> { return false; }
        }
        return true;
    }

    /** Whole-body motion: the drop to a knee, the power-up float. */
    public static void body(LivingEntity e, MatrixStack matrices) {
        Run r = RUNS.get(e.getId());
        if (r == null) return;
        float w = weight(r), t = t(r);
        if (r.kind == HeroMoments.LANDING) {
            float rise = ease((t - 0.75f) / 0.45f);
            matrices.translate(0, -0.55 * w * (1 - rise), 0);
        } else if (r.kind == POWER_UP) {
            matrices.translate(0, 0.25 * w * MathHelper.sin(Math.min(1, t / 0.4f) * (float) Math.PI / 2), 0);
        } else if (r.kind == SLIDE) {
            float k = Math.min(1, t / 0.05f) * w;
            matrices.translate(0, -0.55 * k, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-55 * k));
        } else if (r.kind == TRICK) {
            matrices.translate(0, e.getHeight() / 2, 0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360 * ease(t / r.len)));
            matrices.translate(0, -e.getHeight() / 2, 0);
        } else if (r.kind == HeroMoments.PRUNED) {
            matrices.translate(0, e.getHeight() / 2, 0);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 720 * w));
            matrices.translate(0, -e.getHeight() / 2, 0);
        }
    }
}
