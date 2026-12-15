package dev.chaossuper.client.fx;

import dev.chaossuper.ModParticles;
import dev.chaossuper.client.ClientConfig;
import dev.chaossuper.client.ClientState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * Speed effects, worked out on each client for every player it can see (so they cost no network traffic):
 * wind streaks and a whooshing wind sound when you're fast, a sonic boom when you break into top speed, landing
 * impacts (shockwave, flung dirt, camera shake) and water blasted aside when you race across or just above it.
 */
public final class SonicFx {
    private SonicFx() {}

    private static final class Track {
        boolean onGround = true;
        double maxFall;
        double lastSpeed;
        long boomAt = -1000, splashAt = -1000;
        int airTicks;
        Vec3d lastPos;
    }

    /** How fast the local player moved last tick (blocks per tick), measured by this class. */
    static double localSpeed;

    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    private static float shake;
    private static WindSound wind;

    // ------------------------------------------------------------------ per-tick

    public static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null || mc.isPaused()) {
            if (mc.world == null) TRACKS.clear();
            return;
        }
        ClientConfig.Values c = ClientConfig.v;
        long now = ClientState.ticks;
        ClientWorld w = mc.world;
        TRACKS.keySet().removeIf(id -> w.getEntityById(id) == null);
        for (AbstractClientPlayerEntity p : w.getPlayers()) {
            if (p.isSpectator() || p.squaredDistanceTo(mc.player) > 96 * 96) continue;
            Track t = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
            // our own last position (the game's prevX gets reset by teleports and position corrections)
            Vec3d pos = p.getPos();
            Vec3d v = t.lastPos == null ? Vec3d.ZERO : pos.subtract(t.lastPos);
            t.lastPos = pos;
            if (p == mc.player) localSpeed = v.lengthSquared() > 36 ? 0 : v.length();
            if (v.lengthSquared() > 36) { // teleported, not moving
                t.lastSpeed = 0;
                t.maxFall = 0;
                continue;
            }
            double speed = v.length();
            double h = Math.sqrt(v.x * v.x + v.z * v.z);
            boolean ground = p.isOnGround();
            boolean sup = isSuper(p);

            if (c.windFx && speed > 0.62 && !p.hasVehicle()) wind(w, p, v, speed);
            if (c.windFx && ground && h > 0.55 && !p.isTouchingWater()) dust(w, p, v, h);
            if (c.sonicBoom && speed > 1.85 && t.lastSpeed < 1.6 && now - t.boomAt > 40) {
                t.boomAt = now;
                boom(w, p, v);
            }
            if (c.waterFx && h > 0.45 && !p.isSubmergedInWater()) water(w, p, v, h, t, now);

            // landings: track the hardest fall since leaving the ground
            if (!ground) {
                t.airTicks++;
                if (-v.y > t.maxFall) t.maxFall = -v.y;
            } else if (!t.onGround) {
                if (c.impacts && t.airTicks > 3 && t.maxFall > 0.55) land(mc, w, p, t.maxFall, sup);
                t.maxFall = 0;
                t.airTicks = 0;
            }
            if (p.isTouchingWater() && !t.onGround && t.maxFall > 0.5 && c.impacts) {
                // hit the water hard: a splash column
                waterLanding(w, p, t.maxFall);
                t.maxFall = 0;
            }
            t.onGround = ground || p.isTouchingWater();
            t.lastSpeed = speed;
        }
        windSound(mc);
        shake *= 0.82f;
        if (shake < 0.01f) shake = 0;
    }

    private static boolean isSuper(AbstractClientPlayerEntity p) {
        ClientState.FormInfo f = ClientState.form(p.getId());
        return f != null && f.active();
    }

    private static Particle add(MinecraftClient mc, net.minecraft.particle.ParticleEffect e, double x, double y, double z, double vx, double vy, double vz) {
        return mc.particleManager.addParticle(e, x, y, z, vx, vy, vz);
    }

    // ------------------------------------------------------------------ wind

    private static void wind(ClientWorld w, AbstractClientPlayerEntity p, Vec3d v, double speed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Random r = w.random;
        boolean self = p == mc.player && mc.options.getPerspective().isFirstPerson();
        int n = (int) Math.min(6, 1 + (speed - 0.6) * 3);
        for (int i = 0; i < n; i++) {
            // streaks around (and, in first person, mostly beside and ahead of) the body, flowing back past it
            double ox = (r.nextDouble() - 0.5) * (self ? 4 : 2.2), oy = r.nextDouble() * (self ? 3 : 2.2) - (self ? 0.5 : 0.1),
                oz = (r.nextDouble() - 0.5) * (self ? 4 : 2.2);
            Vec3d ahead = v.normalize().multiply(self ? 2.5 + r.nextDouble() * 2 : r.nextDouble());
            Vec3d vel = v.multiply(-(0.35 + r.nextDouble() * 0.3));
            add(mc, ModParticles.WIND, p.getX() + ox + ahead.x, p.getY() + oy + ahead.y, p.getZ() + oz + ahead.z, vel.x, vel.y, vel.z);
        }
    }

    private static void dust(ClientWorld w, AbstractClientPlayerEntity p, Vec3d v, double h) {
        BlockPos below = p.getSteppingPos();
        BlockState s = w.getBlockState(below);
        if (s.isAir() || s.getRenderType() == net.minecraft.block.BlockRenderType.INVISIBLE) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        int n = (int) Math.min(5, (h - 0.5) * 6) + 1;
        Vec3d back = new Vec3d(-v.x, 0, -v.z).normalize();
        for (int i = 0; i < n; i++) {
            double sx = (w.random.nextDouble() - 0.5) * 0.8;
            add(mc, new BlockStateParticleEffect(ParticleTypes.BLOCK, s), p.getX() + back.x * 0.4 + sx, p.getY() + 0.1, p.getZ() + back.z * 0.4 + sx,
                back.x * h * 0.5, 0.15 + w.random.nextDouble() * 0.2, back.z * h * 0.5);
        }
        if (h > 1.0 && w.random.nextInt(2) == 0) add(mc, ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), back.x * 0.1, 0.02, back.z * 0.1);
    }

    private static void boom(ClientWorld w, AbstractClientPlayerEntity p, Vec3d v) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d n = v.normalize();
        Vec3d at = p.getPos().add(0, p.getHeight() * 0.5, 0).subtract(n.multiply(0.5));
        Particle ring = add(mc, ModParticles.SHOCKWAVE, at.x, at.y, at.z, n.x * 3.2, n.y * 3.2, n.z * 3.2);
        if (ring != null) ring.setColor(0.9f, 0.95f, 1f);
        Particle ring2 = add(mc, ModParticles.SHOCKWAVE, at.x - n.x, at.y - n.y, at.z - n.z, n.x * 2.0, n.y * 2.0, n.z * 2.0);
        if (ring2 != null) ring2.setColor(1f, 1f, 1f);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            Vec3d side = n.crossProduct(Math.abs(n.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
            Vec3d up = n.crossProduct(side);
            Vec3d d = side.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
            add(mc, ParticleTypes.CLOUD, at.x, at.y, at.z, d.x * 0.35 - n.x * 0.2, d.y * 0.35 - n.y * 0.2, d.z * 0.35 - n.z * 0.2);
        }
        if (ClientConfig.v.effectSounds) {
            sound(w, p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.6f, 0.55f);
            sound(w, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.4f, 1.6f);
        }
        if (p == mc.player) shake(0.6f);
    }

    // ------------------------------------------------------------------ landings

    private static void land(MinecraftClient mc, ClientWorld w, AbstractClientPlayerEntity p, double fall, boolean sup) {
        float k = (float) MathHelper.clamp((fall - 0.55) / 1.4, 0.1, 1.0);
        if (sup) k = Math.min(1f, k * 1.5f + 0.2f);
        BlockPos below = p.getSteppingPos();
        BlockState s = w.getBlockState(below);
        double y = p.getY() + 0.05;
        Particle ring = add(mc, ModParticles.SHOCKWAVE, p.getX(), y, p.getZ(), 0, 1.5 + k * 3.5, 0);
        if (ring != null) ring.setColor(0.95f, 0.92f, 0.85f);
        int n = (int) (10 + 40 * k);
        for (int i = 0; i < n; i++) {
            double a = w.random.nextDouble() * Math.PI * 2, sp = (0.15 + w.random.nextDouble() * 0.35) * (0.6 + k);
            double dx = Math.cos(a), dz = Math.sin(a);
            if (!s.isAir()) add(mc, new BlockStateParticleEffect(ParticleTypes.BLOCK, s), p.getX() + dx * 0.4, y, p.getZ() + dz * 0.4,
                dx * sp, 0.2 + w.random.nextDouble() * 0.4 * k, dz * sp);
            if (i % 3 == 0) add(mc, ParticleTypes.CLOUD, p.getX() + dx * 0.5, y, p.getZ() + dz * 0.5, dx * sp * 0.5, 0.03, dz * sp * 0.5);
        }
        if (ClientConfig.v.effectSounds) {
            sound(w, p, s.getSoundGroup().getBreakSound(), 0.8f + k * 0.4f, 0.6f);
            if (k > 0.5f) sound(w, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.25f + 0.35f * k, 1.4f - 0.4f * k);
        }
        // the camera shakes for you, and a bit for anyone close by
        double d = p.distanceTo(mc.player);
        if (p == mc.player) shake(0.35f + 0.9f * k);
        else if (d < 12) shake((float) ((0.6f * k) * (1 - d / 12)));
    }

    private static void waterLanding(ClientWorld w, AbstractClientPlayerEntity p, double fall) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float k = (float) MathHelper.clamp((fall - 0.5) / 1.2, 0.15, 1.0);
        double y = surfaceY(w, p.getBlockPos().up(), 3);
        if (Double.isNaN(y)) y = p.getY() + 0.5;
        Particle ring = add(mc, ModParticles.SHOCKWAVE, p.getX(), y + 0.02, p.getZ(), 0, 2 + k * 3, 0);
        if (ring != null) ring.setColor(0.75f, 0.9f, 1f);
        for (int i = 0; i < 30 + 50 * k; i++) {
            double a = w.random.nextDouble() * Math.PI * 2, sp = 0.05 + w.random.nextDouble() * 0.3 * k;
            add(mc, ModParticles.SPRAY, p.getX() + Math.cos(a) * 0.4, y, p.getZ() + Math.sin(a) * 0.4, Math.cos(a) * sp,
                0.4 + w.random.nextDouble() * 0.7 * k, Math.sin(a) * sp);
        }
        for (int i = 0; i < 6 + 8 * k; i++) add(mc, ModParticles.MIST, p.getX(), y + 0.3, p.getZ(), (w.random.nextDouble() - 0.5) * 0.2, 0.05, (w.random.nextDouble() - 0.5) * 0.2);
        if (ClientConfig.v.effectSounds) sound(w, p, SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
    }

    // ------------------------------------------------------------------ water blown aside

    /** The top of the water surface at or below {@code from} (searching {@code depth} blocks), or NaN. */
    private static double surfaceY(ClientWorld w, BlockPos from, int depth) {
        BlockPos.Mutable m = from.mutableCopy();
        for (int i = 0; i <= depth; i++) {
            FluidState f = w.getFluidState(m);
            if (f.isIn(FluidTags.WATER)) {
                if (!w.getFluidState(m.up()).isIn(FluidTags.WATER)) return m.getY() + f.getHeight(w, m);
                return Double.NaN; // deeper inside water
            }
            m.move(0, -1, 0);
        }
        return Double.NaN;
    }

    private static void water(ClientWorld w, AbstractClientPlayerEntity p, Vec3d v, double h, Track t, long now) {
        double sy = surfaceY(w, p.getBlockPos(), 3);
        if (Double.isNaN(sy)) return;
        double height = p.getY() - sy;
        if (height > 3.2 || height < -0.6) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        float k = (float) (MathHelper.clamp((h - 0.45) / 1.3, 0.05, 1.0) * MathHelper.clamp(1 - height / 3.4, 0.15, 1.0));
        Vec3d dir = new Vec3d(v.x, 0, v.z).normalize();
        Vec3d side = new Vec3d(-dir.z, 0, dir.x);
        Random r = w.random;
        double x = p.getX(), z = p.getZ();
        // two walls of spray thrown out to the sides (a V-shaped wake)...
        int n = (int) (10 + 45 * k);
        for (int i = 0; i < n; i++) {
            double s = r.nextBoolean() ? 1 : -1;
            double out = (0.3 + r.nextDouble() * 0.55) * (0.6 + k) * s;
            double back = -(0.05 + r.nextDouble() * 0.25) * h;
            Vec3d at = new Vec3d(x, sy, z).add(dir.multiply(-0.3 - r.nextDouble())).add(side.multiply(s * (0.2 + r.nextDouble() * 0.5)));
            add(mc, ModParticles.SPRAY, at.x, at.y + 0.05, at.z, side.x * out + dir.x * back, 0.25 + r.nextDouble() * 0.55 * (0.4 + k),
                side.z * out + dir.z * back);
        }
        // ...a rooster tail straight up behind...
        for (int i = 0; i < 4 + 18 * k; i++) {
            Vec3d at = new Vec3d(x, sy, z).add(dir.multiply(-0.8 - r.nextDouble() * 1.2));
            add(mc, ModParticles.SPRAY, at.x + (r.nextDouble() - 0.5) * 0.4, at.y, at.z + (r.nextDouble() - 0.5) * 0.4,
                dir.x * h * 0.25, 0.5 + r.nextDouble() * 0.6 * k, dir.z * h * 0.25);
        }
        // ...and mist hanging over the trench
        for (int i = 0; i < 1 + 3 * k; i++) {
            add(mc, ModParticles.MIST, x - dir.x * 1.2 + (r.nextDouble() - 0.5), sy + 0.2, z - dir.z * 1.2 + (r.nextDouble() - 0.5),
                side.x * (r.nextDouble() - 0.5) * 0.2, 0.03, side.z * (r.nextDouble() - 0.5) * 0.2);
        }
        // wake rings left on the surface
        if (now % 3 == 0) {
            Particle ring = add(mc, ModParticles.SHOCKWAVE, x - dir.x * 0.6, sy + 0.03, z - dir.z * 0.6, 0, 1.2 + 1.6 * k, 0);
            if (ring != null) ring.setColor(0.7f, 0.88f, 1f);
        }
        if (ClientConfig.v.effectSounds && now - t.splashAt >= 5) {
            t.splashAt = now;
            sound(w, p, SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.25f + 0.55f * k, 1.1f + r.nextFloat() * 0.4f);
            if (r.nextInt(3) == 0) sound(w, p, SoundEvents.ENTITY_GENERIC_SPLASH, 0.3f + 0.4f * k, 0.7f + r.nextFloat() * 0.3f);
        }
        if (p == MinecraftClient.getInstance().player) dev.chaossuper.client.fx.SonicFx.waterRush = Math.max(waterRush, k);
    }

    /** How hard the local player is tearing across water right now (drives the rushing-water layer of the wind sound). */
    static float waterRush;

    private static void sound(ClientWorld w, AbstractClientPlayerEntity p, SoundEvent s, float vol, float pitch) {
        w.playSound(p.getX(), p.getY(), p.getZ(), s, SoundCategory.PLAYERS, vol, pitch, false);
    }

    // ------------------------------------------------------------------ wind sound, shake, speed lines

    private static void windSound(MinecraftClient mc) {
        if (!ClientConfig.v.effectSounds || !ClientConfig.v.windFx) return;
        if ((wind == null || wind.isDone()) && mc.player != null && localSpeed > 0.5 && !mc.player.isFallFlying()) {
            wind = new WindSound(mc.player);
            mc.getSoundManager().play(wind);
        }
        waterRush *= 0.85f;
    }

    public static void shake(float amount) {
        if (ClientConfig.v.cameraShake) shake = Math.min(2f, Math.max(shake, amount));
    }

    /** From the camera: rattle the view while there's shake left. */
    public static void applyShake(MatrixStack matrices, float tickDelta) {
        if (shake <= 0) return;
        float time = ClientState.ticks + tickDelta;
        float s = shake * 1.6f;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(time * 2.9f) * s));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(time * 3.7f + 1f) * s * 0.7f));
    }

    /** Anime speed lines at the edges of the screen when you're really moving. */
    public static void speedLines(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!ClientConfig.v.speedLines || mc.player == null || mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()) return;
        float k = (float) MathHelper.clamp((localSpeed - 0.85) / 1.4, 0, 1);
        if (k <= 0) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float cx = w / 2f, cy = h / 2f;
        float inner = Math.min(w, h) * (0.42f - 0.08f * k), outer = (float) Math.hypot(w, h) * 0.55f;
        Random r = Random.create(ClientState.ticks * 31L + (long) (counter.getTickDelta(false) * 3));
        int n = (int) (14 + 30 * k);
        MatrixStack m = ctx.getMatrices();
        for (int i = 0; i < n; i++) {
            float a = r.nextFloat() * MathHelper.TAU;
            float start = inner + r.nextFloat() * (outer - inner) * 0.4f;
            float len = (outer - start) * (0.4f + r.nextFloat() * 0.6f);
            int alpha = (int) ((60 + r.nextInt(100)) * k);
            m.push();
            m.translate(cx, cy, 0);
            m.multiply(RotationAxis.POSITIVE_Z.rotation(a));
            ctx.fill((int) start, 0, (int) (start + len), 1 + (r.nextInt(3) == 0 ? 1 : 0), (alpha << 24) | 0xFFFFFF);
            m.pop();
        }
    }
}
