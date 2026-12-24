package dev.chaossuper.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * More moves from the games: Drop Dash (Mania), Peel Out (CD), Light Dash (Adventure), Wall Jump (Colors).
 * Plus the festive season's snow, on the client.
 */
public final class SonicExtras {
    private SonicExtras() {}

    private static boolean dropArmed;
    private static int dropCharge;
    private static final List<Vec3d> LIGHT = new ArrayList<>();
    private static int lightAt;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SonicExtras::tick);
    }

    private static Vec3d flat(ClientPlayerEntity p) {
        Vec3d l = p.getRotationVec(1f);
        Vec3d f = new Vec3d(l.x, 0, l.z);
        return f.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 1) : f.normalize();
    }

    /** Drop Dash: armed in the air; you blast off the moment you land. */
    public static boolean armDropDash(ClientPlayerEntity p) {
        if (p.isOnGround()) return false;
        dropArmed = true;
        dropCharge = 0;
        HeroPoses.start(p.getId(), HeroPoses.TRICK);
        p.playSound(SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE.value(), 0.8f, 1.6f);
        return true;
    }

    /** Peel Out: feet a blur, straight to top speed. */
    public static void peelOut(ClientPlayerEntity p, boolean ground) {
        Vec3d f = flat(p).multiply(ground ? 2.3 : 1.5);
        p.setVelocity(f.x, ground ? 0.05 : p.getVelocity().y, f.z);
        var w = MinecraftClient.getInstance().world;
        for (int i = 0; i < 16; i++)
            w.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), -f.x * 0.1 + (Math.random() - 0.5) * 0.2, 0.05, -f.z * 0.1 + (Math.random() - 0.5) * 0.2);
        p.playSound(SoundEvents.ENTITY_BREEZE_JUMP, 1f, 1.4f);
        p.playSound(SoundEvents.ITEM_TRIDENT_RIPTIDE_2.value(), 0.6f, 1.8f);
    }

    /** Light Dash: find a trail of rings near you and zip along it. */
    public static boolean lightDash(ClientPlayerEntity p) {
        var w = MinecraftClient.getInstance().world;
        LIGHT.clear();
        Set<BlockPos> seen = new HashSet<>();
        Vec3d at = p.getPos().add(0, 1, 0);
        double reach = 7;
        for (int n = 0; n < 48; n++) {
            BlockPos best = null;
            double bd = reach * reach;
            BlockPos c = BlockPos.ofFloored(at);
            int r = (int) Math.ceil(reach);
            for (BlockPos b : BlockPos.iterate(c.add(-r, -r, -r), c.add(r, r, r))) {
                if (!w.getBlockState(b).isOf(dev.chaossuper.block.ModBlocks.RING_PICKUP) || seen.contains(b)) continue;
                double d = Vec3d.ofCenter(b).squaredDistanceTo(at);
                if (d < bd) { bd = d; best = b.toImmutable(); }
            }
            if (best == null) break;
            seen.add(best);
            at = Vec3d.ofCenter(best);
            LIGHT.add(at.add(0, -0.9, 0));
            reach = 5;
        }
        if (LIGHT.isEmpty()) {
            p.sendMessage(net.minecraft.text.Text.literal("No rings to light dash along."), true);
            return false;
        }
        lightAt = 0;
        p.playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.8f, 2f);
        return true;
    }

    /** Wall Jump: against a wall in the air, kick off it, up and away. */
    public static boolean wallJump(ClientPlayerEntity p) {
        if (p.isOnGround()) return false;
        var w = MinecraftClient.getInstance().world;
        Vec3d f = flat(p);
        Vec3d away = null;
        for (Vec3d d : new Vec3d[]{f, new Vec3d(1, 0, 0), new Vec3d(-1, 0, 0), new Vec3d(0, 0, 1), new Vec3d(0, 0, -1)}) {
            BlockPos b = BlockPos.ofFloored(p.getPos().add(d.multiply(0.7)).add(0, 0.8, 0));
            if (w.getBlockState(b).isSolidBlock(w, b)) { away = d.multiply(-1); break; }
        }
        if (away == null) return false;
        p.setVelocity(away.x * 0.85, 0.78, away.z * 0.85);
        p.setYaw((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
        p.fallDistance = 0;
        HeroPoses.start(p.getId(), HeroPoses.TRICK_KICK);
        p.playSound(SoundEvents.BLOCK_STONE_STEP, 1f, 1.4f);
        for (int i = 0; i < 8; i++) w.addParticle(ParticleTypes.CLOUD, p.getX() - away.x * 0.4, p.getY() + 0.8, p.getZ() - away.z * 0.4, 0, 0.02, 0);
        return true;
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { dropArmed = false; LIGHT.clear(); return; }
        if (dropArmed) {
            dropCharge++;
            if (dropCharge % 3 == 0) mc.world.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.5, p.getZ(), 0, 0, 0);
            if (p.isOnGround()) {
                dropArmed = false;
                Vec3d f = flat(p).multiply(1.6 + Math.min(0.8, dropCharge * 0.04));
                p.setVelocity(f.x, 0.1, f.z);
                for (int i = 0; i < 14; i++)
                    mc.world.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), (Math.random() - 0.5) * 0.4, 0.05, (Math.random() - 0.5) * 0.4);
                p.playSound(SoundEvents.ENTITY_BREEZE_JUMP, 1f, 1.2f);
            } else if (p.isTouchingWater() || p.getAbilities().flying) dropArmed = false;
        }
        if (!LIGHT.isEmpty()) {
            Vec3d to = LIGHT.get(lightAt), d = to.subtract(p.getPos());
            double len = d.length();
            if (len < 0.9) {
                lightAt++;
                if (lightAt >= LIGHT.size()) {
                    Vec3d v = p.getVelocity();
                    p.setVelocity(v.multiply(0.8));
                    LIGHT.clear();
                    return;
                }
            } else p.setVelocity(d.multiply(Math.min(1.6, len) / len));
            p.fallDistance = 0;
            mc.world.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.9, p.getZ(), 0, 0, 0);
        }
        // the festive season: snow drifting down around you, and a snowy trail when you run fast
        if (dev.chaossuper.festive.Festive.season() && ClientConfig.v.festiveSnow && mc.world.getDimension().hasSkyLight() && !mc.world.isRaining()) {
            var r = mc.world.getRandom();
            for (int i = 0; i < 6; i++)
                mc.world.addParticle(ParticleTypes.SNOWFLAKE, p.getX() + r.nextBetween(-14, 14), p.getY() + 6 + r.nextInt(10), p.getZ() + r.nextBetween(-14, 14),
                    (r.nextFloat() - 0.5f) * 0.02, -0.05, (r.nextFloat() - 0.5f) * 0.02);
            if (p.isOnGround() && p.getVelocity().horizontalLength() > 0.5)
                for (int i = 0; i < 3; i++) mc.world.addParticle(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.1, p.getZ(), (r.nextFloat() - 0.5f) * 0.1, 0.08, (r.nextFloat() - 0.5f) * 0.1);
        }
    }
}
