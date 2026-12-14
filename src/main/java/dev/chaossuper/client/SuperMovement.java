package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Sonic-style movement for the local Super/Hyper player. Movement is the client's job in Minecraft, so this runs at the
 * start of each client tick and steers the player's velocity:
 * <ul>
 *   <li>Flight: you fly where you look, building up to cruising speed and gliding to a stop; hold sprint to boost.</li>
 *   <li>Running: speed builds up the longer you run, carries through jumps, and runs across water when fast enough.</li>
 * </ul>
 * The server's limits (ClientState.move) cap everything; each player can scale them down or turn it off in the menu.
 */
public final class SuperMovement {
    private SuperMovement() {}

    private static Vec3d flyVel = Vec3d.ZERO;
    private static double runSpeed;
    private static int lockTicks;
    /** Client-side "how fast am I going" for the HUD. */
    public static double speed;
    public static boolean boosting;

    public static void reset() {
        flyVel = Vec3d.ZERO;
        runSpeed = 0;
        lockTicks = 0;
        boosting = false;
    }

    /** Hand control to the server for a moment (homing attack, warp). */
    public static void lock(int ticks) {
        lockTicks = Math.max(lockTicks, ticks);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        speed = p.getVelocity().length();
        ClientState.FormInfo f = ClientState.local();
        if (f == null || !f.active() || p.hasVehicle() || p.isSpectator()) {
            reset();
            return;
        }
        if (lockTicks > 0) {
            lockTicks--;
            flyVel = p.getVelocity();
            runSpeed = 0;
            return;
        }
        var ms = ClientState.move;
        if (!ms.dynamicAllowed()) return;
        ClientConfig.Values cfg = ClientConfig.v;
        double k = (0.45 + 0.55 * Math.min(f.power(), 2.0f)) * MathHelper.clamp(cfg.speedScale, 0.2f, 1.0f);
        Input in = p.input;
        float fwd = in.movementForward, side = in.movementSideways;
        boosting = mc.options.sprintKey.isPressed() && fwd > 0;
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        Vec3d forward = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        Vec3d left = new Vec3d(MathHelper.cos(yaw), 0, MathHelper.sin(yaw));

        if (p.getAbilities().flying) {
            runSpeed = 0;
            if (!cfg.dynamicFlight) { flyVel = p.getVelocity(); return; }
            double max = Math.min(ms.cap(), (boosting ? ms.boostSpeed() : ms.flightSpeed()) * k);
            Vec3d look = p.getRotationVec(1f);
            Vec3d target = look.multiply(fwd * max).add(left.multiply(side * max * 0.7));
            if (in.jumping) target = target.add(0, max * 0.55, 0);
            if (in.sneaking) target = target.add(0, -max * 0.55, 0);
            boolean steering = fwd != 0 || side != 0 || in.jumping || in.sneaking;
            double a = steering ? MathHelper.clamp(cfg.flightResponsiveness, 0.04f, 0.4f) : 0.07;
            if (boosting) a *= 0.8;
            flyVel = flyVel.add(target.subtract(flyVel).multiply(a));
            if (p.horizontalCollision) flyVel = new Vec3d(flyVel.x * 0.4, flyVel.y, flyVel.z * 0.4);
            if (p.verticalCollision) flyVel = new Vec3d(flyVel.x, flyVel.y * 0.3, flyVel.z);
            if (flyVel.length() > ms.cap()) flyVel = flyVel.normalize().multiply(ms.cap());
            if (flyVel.lengthSquared() < 1e-5) flyVel = Vec3d.ZERO;
            p.setVelocity(flyVel);
            return;
        }

        Vec3d v = p.getVelocity();
        flyVel = v;
        if (!cfg.dynamicRunning) return;
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        double max = Math.min(ms.cap(), ms.runSpeed() * k * (mc.options.sprintKey.isPressed() ? 1.0 : 0.7));
        boolean running = fwd > 0.1 && !in.sneaking;
        if (running) runSpeed = Math.min(max, Math.max(runSpeed, horiz * 0.9) + ms.runAccel() * k);
        else runSpeed = Math.max(0, runSpeed - (p.isOnGround() ? 0.2 : 0.02));
        if (p.horizontalCollision) runSpeed *= 0.35;
        if (runSpeed > 0.22 && running) {
            Vec3d dir = forward.multiply(fwd).add(left.multiply(side * 0.6));
            if (dir.lengthSquared() > 1e-4) dir = dir.normalize();
            Vec3d want = dir.multiply(runSpeed);
            Vec3d cur = new Vec3d(v.x, 0, v.z);
            Vec3d hv = p.isOnGround() ? want : cur.add(want.subtract(cur).multiply(0.12));
            p.setVelocity(hv.x, v.y, hv.z);
        }
        // running on water
        if (ms.waterRun() && cfg.waterRunning && runSpeed >= ms.waterRunMin() * k && running) {
            BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.1, p.getZ());
            boolean waterBelow = p.getWorld().getFluidState(below).isIn(FluidTags.WATER);
            if (p.isTouchingWater()) {
                p.setVelocity(p.getVelocity().x, Math.max(p.getVelocity().y, 0.25), p.getVelocity().z);
            } else if (waterBelow && p.getVelocity().y <= 0) {
                p.setVelocity(p.getVelocity().x, 0, p.getVelocity().z);
                p.setOnGround(true);
                p.fallDistance = 0;
                if (p.age % 2 == 0) {
                    p.getWorld().addParticle(net.minecraft.particle.ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 0, 0.1, 0);
                }
            }
        }
    }
}
