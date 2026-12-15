package dev.chaossuper.client;

import dev.chaossuper.sonic.Boarding;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Riding the held snowboard: the physics for you, and the airtime/landing timers the animations use for everyone.
 */
public final class BoardClient {
    private BoardClient() {}

    private static boolean riding, lastSlick = true;
    private static double speed, lastY;
    private static float dirYaw;

    private static final Map<Integer, int[]> AIR = new HashMap<>(); // id -> {air ticks, landing ticks left, last air}

    public static int airTicks(int id) {
        int[] a = AIR.get(id);
        return a == null ? 0 : a[0];
    }

    /** 0..1 how much the rider is still absorbing a landing. */
    public static float landing(int id) {
        int[] a = AIR.get(id);
        return a == null ? 0 : a[1] / 8f;
    }

    private static boolean snowy(BlockState s) {
        return s.isIn(BlockTags.SNOW) || s.isIn(BlockTags.ICE) || s.getBlock().getSlipperiness() > 0.7f;
    }

    /** START of the client tick: steer and carry the speed. */
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (!Boarding.isBoarding(p)) {
            riding = false;
            return;
        }
        Vec3d v = p.getVelocity();
        if (!riding) {
            riding = true;
            dirYaw = p.getYaw();
            lastY = p.getY();
            speed = Math.sqrt(v.x * v.x + v.z * v.z);
        }
        boolean ground = p.isOnGround();
        BlockState under = p.getWorld().getBlockState(p.getSteppingPos());
        boolean slick = ground ? snowy(under) : lastSlick;
        if (ground) lastSlick = slick;
        // steer toward where you look: sharp when slow, wide carves when fast
        float turn = (float) MathHelper.clamp(11.0 - speed * 4.5, 3.0, 11.0);
        dirYaw += MathHelper.clamp(MathHelper.wrapDegrees(p.getYaw() - dirYaw), -turn, turn);
        // slopes: dropping turns into speed, climbing costs it
        double dy = p.getY() - lastY;
        lastY = p.getY();
        if (dy < 0 && dy > -2) speed += -dy * (slick ? 0.5 : 0.25);
        else if (ground && dy > 0) speed -= dy * 0.45;
        if (ground) {
            if (mc.options.forwardKey.isPressed() && speed < (slick ? 0.5 : 0.35)) speed += 0.025; // push off
            if (mc.options.backKey.isPressed() || p.isSneaking()) speed *= 0.86; // dig the edge in
            speed *= slick ? 0.994 : 0.94;
        } else {
            speed *= 0.998;
        }
        if (p.horizontalCollision) speed *= 0.4;
        speed = MathHelper.clamp(speed, 0, slick ? 1.7 : 0.9);
        Vec3d d = Vec3d.fromPolar(0, dirYaw);
        if (speed > 0.02) p.setVelocity(d.x * speed, v.y, d.z * speed);
        // carving spray
        if (ground && speed > 0.3 && !under.isAir()) {
            for (int i = 0; i < (speed > 0.9 ? 3 : 1); i++) {
                p.getWorld().addParticle(slick ? ParticleTypes.SNOWFLAKE : new BlockStateParticleEffect(ParticleTypes.BLOCK, under),
                    p.getX() - d.x * 0.5 + (p.getRandom().nextDouble() - 0.5) * 0.6, p.getY() + 0.1, p.getZ() - d.z * 0.5 + (p.getRandom().nextDouble() - 0.5) * 0.6,
                    -d.x * 0.15 + (p.getRandom().nextDouble() - 0.5) * 0.2, 0.15, -d.z * 0.15 + (p.getRandom().nextDouble() - 0.5) * 0.2);
            }
            if (p.age % 7 == 0) p.getWorld().playSound(p.getX(), p.getY(), p.getZ(), slick ? SoundEvents.BLOCK_SNOW_STEP : SoundEvents.BLOCK_GRAVEL_STEP,
                SoundCategory.PLAYERS, 0.25f + (float) speed * 0.3f, 0.8f + (float) speed * 0.3f, false);
        }
    }

    /** END of the client tick: airtime and landings for every rider (drives the tricks). */
    public static void track(MinecraftClient mc) {
        if (mc.world == null) {
            AIR.clear();
            return;
        }
        AIR.keySet().removeIf(id -> !(mc.world.getEntityById(id) instanceof AbstractClientPlayerEntity e) || !Boarding.isBoarding(e));
        for (AbstractClientPlayerEntity e : mc.world.getPlayers()) {
            if (!Boarding.isBoarding(e)) continue;
            int[] a = AIR.computeIfAbsent(e.getId(), k -> new int[3]);
            if (e.isOnGround()) {
                if (a[0] > 6) {
                    a[1] = 8; // big air: absorb the landing
                    e.getWorld().playSound(e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_SNOW_FALL, SoundCategory.PLAYERS, 1f, 0.8f, false);
                }
                a[0] = 0;
            } else {
                a[0]++;
            }
            if (a[1] > 0) a[1]--;
        }
    }
}
