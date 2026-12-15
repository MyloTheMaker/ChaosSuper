package dev.chaossuper.client;

import dev.chaossuper.personality.Personality;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Sonic-style movement for the local player. Movement is the client's job in Minecraft, so this runs at the start of
 * each client tick and steers the player's velocity:
 * <ul>
 *   <li>Super flight: you fly where you look, building up to cruising speed and gliding to a stop; hold sprint to boost.</li>
 *   <li>Running (Super, or a weaker version for Speedy): speed builds up the longer you run, carries through jumps,
 *   and runs across water when fast enough.</li>
 *   <li>Clever: Tails flight. Jump again in midair and hold it to fly up for a few seconds, then glide down.</li>
 *   <li>Tough: Knuckles' glide. Jump again in midair and hold it to glide.</li>
 * </ul>
 * The server's limits (ClientState.move) cap everything; each player can scale them down or turn it off in the menu.
 */
public final class SuperMovement {
    private SuperMovement() {}

    private static Vec3d flyVel = Vec3d.ZERO;
    private static double runSpeed;
    private static int lockTicks;
    private static int stamina;
    private static boolean jumpWasDown, airJump;
    public static final int TAILS_STAMINA = 60;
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

    public static int stamina() {
        return stamina;
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        speed = p.getVelocity().length();
        if (p.hasVehicle() || p.isSpectator()) {
            reset();
            return;
        }
        if (lockTicks > 0) {
            lockTicks--;
            flyVel = p.getVelocity();
            runSpeed = 0;
            return;
        }
        ClientState.FormInfo f = ClientState.local();
        Input in = p.input;
        boolean jumpPressed = in.jumping && !jumpWasDown;
        jumpWasDown = in.jumping;
        if (f == null || !f.active()) {
            boosting = false;
            personality(mc, p, in, jumpPressed);
            return;
        }
        var ms = ClientState.move;
        if (!ms.dynamicAllowed()) return;
        ClientConfig.Values cfg = ClientConfig.v;
        double k = (0.45 + 0.55 * Math.min(f.power(), 2.0f)) * MathHelper.clamp(cfg.speedScale, 0.2f, 1.0f);
        float fwd = in.movementForward, side = in.movementSideways;
        boosting = mc.options.sprintKey.isPressed() && fwd > 0;
        Vec3d left = left(p);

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
        flyVel = p.getVelocity();
        if (cfg.dynamicRunning) run(mc, p, in, k);
    }

    private static Vec3d left(ClientPlayerEntity p) {
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(yaw), 0, MathHelper.sin(yaw));
    }

    private static Vec3d forward(ClientPlayerEntity p) {
        float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
    }

    /** Sonic running at strength k (1 = full Super). */
    private static void run(MinecraftClient mc, ClientPlayerEntity p, Input in, double k) {
        var ms = ClientState.move;
        ClientConfig.Values cfg = ClientConfig.v;
        float fwd = in.movementForward, side = in.movementSideways;
        Vec3d v = p.getVelocity();
        double horiz = Math.sqrt(v.x * v.x + v.z * v.z);
        double max = Math.min(ms.cap(), ms.runSpeed() * k * (mc.options.sprintKey.isPressed() ? 1.0 : 0.7));
        boolean running = fwd > 0.1 && !in.sneaking;
        if (running) runSpeed = Math.min(max, Math.max(runSpeed, horiz * 0.9) + ms.runAccel() * k);
        else runSpeed = Math.max(0, runSpeed - (p.isOnGround() ? 0.2 : 0.02));
        if (p.horizontalCollision) runSpeed *= 0.35;
        if (runSpeed > 0.22 && running) {
            Vec3d dir = forward(p).multiply(fwd).add(left(p).multiply(side * 0.6));
            if (dir.lengthSquared() > 1e-4) dir = dir.normalize();
            Vec3d want = dir.multiply(runSpeed);
            Vec3d cur = new Vec3d(v.x, 0, v.z);
            Vec3d hv = p.isOnGround() ? want : cur.add(want.subtract(cur).multiply(0.12));
            p.setVelocity(hv.x, v.y, hv.z);
        }
        if (ms.waterRun() && cfg.waterRunning && runSpeed >= ms.waterRunMin() * k && running) {
            BlockPos below = BlockPos.ofFloored(p.getX(), p.getY() - 0.1, p.getZ());
            boolean waterBelow = p.getWorld().getFluidState(below).isIn(FluidTags.WATER);
            if (p.isTouchingWater()) {
                p.setVelocity(p.getVelocity().x, Math.max(p.getVelocity().y, 0.25), p.getVelocity().z);
            } else if (waterBelow && p.getVelocity().y <= 0) {
                p.setVelocity(p.getVelocity().x, 0, p.getVelocity().z);
                p.setOnGround(true);
                p.fallDistance = 0;
                if (p.age % 2 == 0) p.getWorld().addParticle(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 0, 0.1, 0);
            }
        }
    }

    /** Movement perks of your personality, outside Super. */
    private static boolean acroUsed;

    private static void personality(MinecraftClient mc, ClientPlayerEntity p, Input in, boolean jumpPressed) {
        Personality per = ClientState.personality;
        if (p.isOnGround() || p.isTouchingWater() || p.isClimbing()) {
            stamina = TAILS_STAMINA;
            airJump = false;
            acroUsed = false;
        } else if (jumpPressed && !ShieldClient.claimsJump(p)) {
            airJump = true; // a second jump in midair starts the Clever flight / Tough glide / Acrobatic flip
        }
        if (p.getAbilities().flying || p.isFallFlying()) {
            runSpeed = 0;
            return;
        }
        switch (per) {
            case SPEEDY -> {
                if (ClientConfig.v.dynamicRunning) run(mc, p, in, MathHelper.clamp(ClientState.speedyStrength, 0, 1));
            }
            case CLEVER -> {
                if (!airJump || !in.jumping) break;
                Vec3d v = p.getVelocity();
                if (stamina > 0) {
                    stamina--;
                    p.setVelocity(v.x, Math.min(v.y + 0.12, 0.32), v.z);
                    if (p.age % 2 == 0) p.getWorld().addParticle(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 0, -0.05, 0);
                } else {
                    p.setVelocity(v.x, Math.max(v.y, -0.12), v.z); // tired: glide down
                }
            }
            case ACROBATIC -> {
                // one extra jump in midair, with a flip
                if (airJump && !acroUsed) {
                    acroUsed = true;
                    Vec3d v = p.getVelocity();
                    Vec3d push = forward(p).multiply(in.movementForward > 0 ? 0.12 : 0);
                    p.setVelocity(v.x + push.x, 0.52, v.z + push.z);
                    p.fallDistance = 0;
                    PoseTracker.flip(p.getId());
                    p.getWorld().addParticle(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 0, -0.1, 0);
                }
            }
            case TOUGH -> {
                Vec3d v = p.getVelocity();
                if (airJump && in.jumping && v.y < 0) {
                    Vec3d push = forward(p).multiply(0.32);
                    Vec3d h = new Vec3d(v.x, 0, v.z);
                    h = h.add(push.subtract(h).multiply(0.15));
                    p.setVelocity(h.x, Math.max(v.y, -0.1), h.z);
                }
            }
            default -> runSpeed = 0;
        }
    }
}
