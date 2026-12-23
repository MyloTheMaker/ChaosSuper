package dev.chaossuper.client;

import dev.chaossuper.level.GrindNet;
import dev.chaossuper.level.Spline;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/**
 * Grinding on spline rails, run on the client for the local player: land on a rail to lock on, ride it through
 * bends and slopes (gravity speeds you up downhill), press left/right to hop to a neighbouring rail, jump to leave.
 */
public final class GrindClient {
    private GrindClient() {}

    private static final int HOP_TICKS = 8;

    private static Spline.Segment seg;

    public static boolean grinding() {
        return seg != null;
    }
    private static double t, speed;
    private static int dir = 1, cooldown;
    private static Spline.Segment hopTo;
    private static double hopT;
    private static int hopDir, hopTick, hopSide;
    private static Vec3d hopFrom;
    private static boolean prevJump, prevSide;
    private static byte sentMode, sentRoll;

    private record Remote(byte mode, byte roll, int since) {}

    private static final Map<Integer, Remote> REMOTE = new HashMap<>();
    private static int ticks;

    public static void init() {
        RailNet.init();
        ClientPlayNetworking.registerGlobalReceiver(GrindNet.StatePayload.ID, (p, ctx) -> {
            Remote old = REMOTE.get(p.id());
            REMOTE.put(p.id(), new Remote(p.mode(), p.roll(), old != null && old.mode == p.mode() ? old.since : ticks));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ticks++;
            if (mc.player == null || mc.isPaused()) return;
            try {
                tick(mc, mc.player);
            } catch (RuntimeException ex) {
                // a grinding bug must never crash the game: drop off the rail and carry on
                dev.chaossuper.ChaosSuper.LOGGER.warn("Grinding hit an error; letting go of the rail", ex);
                seg = null;
                hopTo = null;
                cooldown = 20;
                try { send((byte) 0, (byte) 0); } catch (RuntimeException ignored) {}
            }
        });
    }

    public static void clear() {
        seg = null;
        hopTo = null;
        REMOTE.clear();
        RailNet.clear();
    }

    // ---------------------------------------------------------------- for poses
    public static byte mode(LivingEntity e) {
        if (e == MinecraftClient.getInstance().player) return sentMode;
        Remote r = REMOTE.get(e.getId());
        return r == null ? 0 : r.mode;
    }

    public static float roll(LivingEntity e) {
        if (e == MinecraftClient.getInstance().player) return sentRoll;
        Remote r = REMOTE.get(e.getId());
        return r == null ? 0 : r.roll;
    }

    /** 0..1 through a rail hop. */
    public static float hop(LivingEntity e, float delta) {
        if (e == MinecraftClient.getInstance().player) return hopTo == null ? 0 : Math.min(1, (hopTick + delta) / HOP_TICKS);
        Remote r = REMOTE.get(e.getId());
        return r == null || r.mode < 2 ? 0 : Math.min(1, (ticks - r.since + delta) / HOP_TICKS);
    }

    // ---------------------------------------------------------------- physics
    private static void tick(MinecraftClient mc, ClientPlayerEntity p) {
        boolean jump = p.input.jumping;
        float side = p.input.movementSideways;
        boolean sideNow = Math.abs(side) > 0.5f;
        boolean jumpPressed = jump && !prevJump, sidePressed = sideNow && !prevSide;
        prevJump = jump;
        prevSide = sideNow;
        if (cooldown > 0) cooldown--;
        if (p.isSpectator() || p.getAbilities().flying || p.hasVehicle()) { detach(p, null); return; }

        if (hopTo != null) { hopTick(p); return; }
        if (seg == null) {
            if (cooldown == 0 && !p.isSneaking()) tryAttach(p);
            if (seg == null) {
                // running a wall or a loop: share the lean so everyone sees it (2 degrees a step)
                if (!Float.isNaN(SuperMovement.loopAngle)) send(GrindNet.LOOP, (byte) MathHelper.clamp(Math.round(Math.toDegrees(SuperMovement.loopAngle) / 2), -90, 90));
                else send((byte) 0, (byte) 0);
                return;
            }
        }
        // the segment may have been rebuilt (post changed): find it again
        Spline.Segment fresh = RailNet.get(seg.a, seg.b);
        if (fresh == null) { detach(p, seg.tangent(t).multiply(dir * speed)); return; }
        seg = fresh;

        Vec3d tan = seg.tangent(t).multiply(dir);
        speed += -tan.y * 0.07;                          // gravity along the rail
        if (p.input.movementForward > 0.1f) speed += 0.012;
        if (p.input.movementForward < -0.1f) speed -= 0.035;
        speed *= 0.996;
        if (speed < 0.08) { dir = -dir; speed = 0.1; }   // rolled back down a slope
        speed = Math.min(speed, 3.0);
        advance(seg.length > 0 ? speed : 0);
        if (seg == null) { detach(p, tan.multiply(speed)); return; }

        Vec3d tanNow = seg.tangent(t).multiply(dir);
        place(p, seg, t);
        p.setVelocity(tanNow.multiply(speed));
        p.fallDistance = 0;

        if (p.isSneaking()) { detach(p, tanNow.multiply(speed * 0.8)); cooldown = 12; return; }
        if (jumpPressed) {
            Vec3d up = seg.up(t);
            detach(p, tanNow.multiply(speed).add(up.multiply(0.55)).add(0, 0.25, 0));
            cooldown = 8;
            return;
        }
        if (sidePressed && tryHop(p, side > 0 ? 1 : -1, tanNow)) return; // now mid-hop: the hop takes over next tick

        // sparks, grinding sound
        Vec3d feet = p.getPos();
        for (int i = 0; i < 2; i++) {
            p.getWorld().addParticle(ParticleTypes.ELECTRIC_SPARK, feet.x, feet.y + 0.02, feet.z,
                -tanNow.x * 0.3 + (p.getRandom().nextDouble() - 0.5) * 0.2, 0.1 + p.getRandom().nextDouble() * 0.15, -tanNow.z * 0.3 + (p.getRandom().nextDouble() - 0.5) * 0.2);
        }
        if (speed > 1.2 && ticks % 2 == 0) p.getWorld().addParticle(ParticleTypes.SMALL_FLAME, feet.x, feet.y + 0.05, feet.z, 0, 0.02, 0);
        if (ticks % 5 == 0) p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS,
            0.35f, 0.9f + (float) speed * 0.25f);
        double bank = seg.bank(t) * dir;
        double wobble = Math.sin(ticks * 0.35) * 4;
        send(GrindNet.GRIND, (byte) MathHelper.clamp(bank + wobble, -80, 80));
    }

    /** Move along the network by `dist` blocks, crossing posts onto the best-aligned next segment. */
    private static void advance(double dist) {
        t += dir * dist / seg.length;
        int guard = 0;
        while ((t > 1 || t < 0) && guard++ < 8) {
            boolean atB = t > 1;
            double over = (atB ? t - 1 : -t) * seg.length;
            BlockPos node = atB ? seg.b : seg.a;
            Vec3d arrive = seg.tangent(atB ? 1 : 0).multiply(dir);
            Spline.Segment best = null;
            int bestDir = 1;
            double bd = 0.25;
            for (Spline.Segment s : RailNet.at(node)) {
                if (s == seg || s.a.equals(seg.a) && s.b.equals(seg.b)) continue;
                boolean fromA = s.a.equals(node);
                Vec3d out = s.tangent(fromA ? 0 : 1).multiply(fromA ? 1 : -1);
                double d = out.dotProduct(arrive);
                if (d > bd) { bd = d; best = s; bestDir = fromA ? 1 : -1; }
            }
            if (best == null) { seg = null; return; }
            seg = best;
            dir = bestDir;
            t = (dir > 0 ? 0 : 1) + dir * over / seg.length;
        }
    }

    private static void place(ClientPlayerEntity p, Spline.Segment s, double tt) {
        Vec3d pos = s.point(tt).add(s.up(tt).multiply(0.08));
        p.setPosition(pos.x, pos.y, pos.z);
    }

    private static void tryAttach(ClientPlayerEntity p) {
        Vec3d v = p.getVelocity();
        if (v.y > 0.15) return; // only when landing or running onto one
        Vec3d feet = p.getPos();
        Spline.Segment best = null;
        double bestT = 0, bd = 0.75 * 0.75;
        for (Spline.Segment s : RailNet.near(feet, 1.5)) {
            double tt = s.nearest(feet);
            Vec3d top = s.point(tt).add(s.up(tt).multiply(0.08));
            double dy = feet.y - top.y, dh = Math.pow(feet.x - top.x, 2) + Math.pow(feet.z - top.z, 2);
            if (dy < -0.45 || dy > 0.7) continue;
            if (dh < bd) { bd = dh; best = s; bestT = tt; }
        }
        if (best == null) return;
        seg = best;
        t = bestT;
        Vec3d tan = seg.tangent(t);
        Vec3d push = new Vec3d(v.x, 0, v.z).lengthSquared() > 0.01 ? v : dev.chaossuper.space.GravityLink.look(p, 1f);
        dir = push.dotProduct(tan) >= 0 ? 1 : -1;
        speed = Math.max(0.45, Math.abs(v.dotProduct(tan)) * 1.1);
        p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.25f, 1.9f);
    }

    /** Returns true if a hop started (the current rail is let go). */
    private static boolean tryHop(ClientPlayerEntity p, int sideSign, Vec3d tanNow) {
        Vec3d here = p.getPos();
        Vec3d left = new Vec3d(0, 1, 0).crossProduct(tanNow).normalize();
        Vec3d sideV = left.multiply(sideSign);
        Spline.Segment best = null;
        double bestT = 0, bestLat = 1e9;
        for (Spline.Segment s : RailNet.near(here, 7)) {
            if (s == seg || s.a.equals(seg.a) || s.a.equals(seg.b) || s.b.equals(seg.a) || s.b.equals(seg.b)) continue;
            for (int i = 0; i <= 16; i++) {
                Vec3d rel = s.samples[i].subtract(here);
                double lat = rel.dotProduct(sideV), along = rel.dotProduct(tanNow);
                if (lat < 0.8 || lat > 6.5 || Math.abs(rel.y) > 3.5 || along < -1.5 || along > 3 + speed * 6) continue;
                if (lat < bestLat) { bestLat = lat; best = s; bestT = i / 16.0; }
            }
        }
        if (best == null) return false;
        // land a little ahead, since we keep moving during the hop
        double tt = best.nearest(here.add(tanNow.multiply(speed * HOP_TICKS)).add(sideV.multiply(bestLat)));
        if (!Double.isFinite(tt)) return false;
        hopTo = best;
        hopT = tt;
        hopDir = best.tangent(tt).dotProduct(tanNow) >= 0 ? 1 : -1;
        hopFrom = here;
        hopTick = 0;
        hopSide = sideSign;
        seg = null;
        p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.6f, 1.5f);
        send(sideSign > 0 ? GrindNet.HOP_LEFT : GrindNet.HOP_RIGHT, (byte) (sideSign * 30));
        return true;
    }

    private static void hopTick(ClientPlayerEntity p) {
        hopTick++;
        if (hopFrom == null || RailNet.get(hopTo.a, hopTo.b) == null || hopTick > HOP_TICKS * 3) { detach(p, p.getVelocity()); hopTo = null; return; }
        hopT = MathHelper.clamp(hopT + hopDir * speed / hopTo.length, 0, 1);
        double f = Math.min(1, hopTick / (double) HOP_TICKS);
        Vec3d to = hopTo.point(hopT).add(hopTo.up(hopT).multiply(0.08));
        double e = f * f * (3 - 2 * f);
        Vec3d pos = hopFrom.lerp(to, e).add(0, Math.sin(Math.PI * f) * 1.1, 0);
        Vec3d prev = p.getPos();
        p.setPosition(pos.x, pos.y, pos.z);
        p.setVelocity(pos.subtract(prev));
        p.fallDistance = 0;
        p.getWorld().addParticle(ParticleTypes.END_ROD, prev.x, prev.y + 0.5, prev.z, 0, 0, 0);
        if (f >= 1) {
            seg = hopTo;
            t = hopT;
            dir = hopDir;
            hopTo = null;
            p.getWorld().playSound(p, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.25f, 2f);
        }
    }

    private static void detach(ClientPlayerEntity p, Vec3d vel) {
        boolean was = seg != null || hopTo != null;
        seg = null;
        hopTo = null;
        if (was && vel != null) {
            p.setVelocity(vel);
            p.fallDistance = 0;
        }
        if (was) cooldown = Math.max(cooldown, 6);
        send((byte) 0, (byte) 0);
    }

    private static void send(byte mode, byte roll) {
        if (mode == sentMode && Math.abs(roll - sentRoll) < 4 && !(mode == 0 && roll != sentRoll)) return;
        sentMode = mode;
        sentRoll = roll;
        if (ClientPlayNetworking.canSend(GrindNet.GrindPayload.ID)) ClientPlayNetworking.send(new GrindNet.GrindPayload(mode, roll));
    }
}
