package dev.chaossuper.power;

import dev.chaossuper.config.Config;
import dev.chaossuper.net.Net;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Chaos Control's time stop: everything in range (except the user and anyone Super) hangs frozen in place.
 *
 * <p>Mobs have their AI switched off and gravity turned off while frozen; both changes are tagged on the entity, so if a
 * chunk unloads or the server stops mid-freeze, the mob is put back to normal the next time it loads.
 */
public final class TimeStop {
    private TimeStop() {}

    private static final String TAG_AI = "chaossuper_frozen_ai";
    private static final String TAG_GRAVITY = "chaossuper_frozen_gravity";

    private static final class Frozen {
        final Entity e;
        final Vec3d pos;
        final Vec3d vel;
        long until;

        Frozen(Entity e, long until) {
            this.e = e;
            this.pos = e.getPos();
            this.vel = e.getVelocity();
            this.until = until;
        }
    }

    private static final Map<Entity, Frozen> FROZEN = new HashMap<>();
    private static long now;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TimeStop::tick);
        ServerEntityEvents.ENTITY_LOAD.register((e, world) -> {
            if (!FROZEN.containsKey(e)) restoreTags(e);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, world) -> {
            Frozen f = FROZEN.remove(e);
            if (f != null) release(f);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Frozen f : FROZEN.values()) release(f);
            FROZEN.clear();
        });
    }

    public static boolean isFrozen(Entity e) {
        return FROZEN.containsKey(e);
    }

    public static void start(ServerPlayerEntity user, int ticks, double radius) {
        Config.ChaosControl c = Config.chaosControl();
        ServerWorld w = user.getServerWorld();
        Vec3d center = user.getPos();
        dev.chaossuper.ChaosSuper.grant(user, "chaos_control");
        // a real time stop: the whole world freezes, you move (falls back to the bubble below if time is already held)
        if (c.useTimeControl && TimeControlLink.stop(user, ticks)) {
            w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 2f, 0.5f);
            w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 1.5f, 0.6f);
            return;
        }
        long until = now + ticks;
        for (Entity e : w.getOtherEntities(user, new Box(center, center).expand(radius), e -> e.isAlive() && !e.isSpectator())) {
            if (e.squaredDistanceTo(center) > radius * radius) continue;
            if (SuperForms.isTransformingOrActive(e)) continue;
            if (e instanceof ServerPlayerEntity pl && (!c.timeStopAffectsPlayers || pl.isCreative())) continue;
            if (e instanceof ProjectileEntity && !c.timeStopFreezesProjectiles) continue;
            if (e instanceof AbstractDecorationEntity) continue;
            Frozen f = FROZEN.get(e);
            if (f != null) {
                f.until = Math.max(f.until, until);
                continue;
            }
            f = new Frozen(e, until);
            FROZEN.put(e, f);
            if (e instanceof MobEntity mob && !mob.isAiDisabled()) {
                mob.setAiDisabled(true);
                mob.addCommandTag(TAG_AI);
            }
            if (!(e instanceof ServerPlayerEntity) && !e.hasNoGravity()) {
                e.setNoGravity(true);
                e.addCommandTag(TAG_GRAVITY);
            }
            e.setVelocity(Vec3d.ZERO);
            e.velocityModified = true;
        }
        w.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 2f, 0.5f);
        w.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 1.5f, 0.6f);
        w.spawnParticles(ParticleTypes.FLASH, center.x, center.y + 1, center.z, 1, 0, 0, 0, 0);
        Net.TimeStopPayload payload = new Net.TimeStopPayload(ticks, center.x, center.y, center.z, (float) radius);
        for (ServerPlayerEntity pl : w.getPlayers()) {
            if (pl.squaredDistanceTo(center) <= (radius * 2) * (radius * 2) && ServerPlayNetworking.canSend(pl, Net.TimeStopPayload.ID)) {
                ServerPlayNetworking.send(pl, payload);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        now = server.getTicks();
        if (FROZEN.isEmpty()) return;
        Iterator<Frozen> it = FROZEN.values().iterator();
        while (it.hasNext()) {
            Frozen f = it.next();
            Entity e = f.e;
            if (e.isRemoved() || now >= f.until || (e instanceof LivingEntity le && !le.isAlive())) {
                it.remove();
                release(f);
                continue;
            }
            e.setVelocity(Vec3d.ZERO);
            if (e instanceof ServerPlayerEntity pl) {
                if (pl.squaredDistanceTo(f.pos) > 0.04) pl.requestTeleport(f.pos.x, f.pos.y, f.pos.z);
            } else if (e.squaredDistanceTo(f.pos) > 0.0004) {
                e.setPosition(f.pos);
            }
            e.velocityModified = true;
            if (now % 10 == 0 && e.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.ENCHANT, e.getX(), e.getBodyY(0.5), e.getZ(), 2, 0.3, 0.4, 0.3, 0);
            }
        }
    }

    private static void release(Frozen f) {
        Entity e = f.e;
        restoreTags(e);
        if (!e.isRemoved()) {
            e.setVelocity(f.vel);
            e.velocityModified = true;
        }
    }

    private static void restoreTags(Entity e) {
        if (e.getCommandTags().contains(TAG_AI)) {
            e.removeCommandTag(TAG_AI);
            if (e instanceof MobEntity mob) mob.setAiDisabled(false);
        }
        if (e.getCommandTags().contains(TAG_GRAVITY)) {
            e.removeCommandTag(TAG_GRAVITY);
            e.setNoGravity(false);
        }
    }
}
