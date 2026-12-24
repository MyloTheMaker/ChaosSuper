package dev.chaossuper.exo;

import dev.chaossuper.sonic.MoreAbilities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Abilities 41-49 for the loadout. The Exo Suit's weapons (repulsor, unibeam, micro missiles, nano blade: they need a
 * suit on) and general powers (storm call, gravity well, ice prison, shadow step, force dome). All of them play into
 * the usual combos: launched, slowed and marked enemies take more.
 */
public final class ExtraPowers {
    private ExtraPowers() {}

    private static final Map<UUID, Map<Integer, Long>> COOL = new HashMap<>();

    private static boolean cool(ServerPlayerEntity p, int kind, int ticks) {
        long now = p.getServerWorld().getTime();
        Map<Integer, Long> m = COOL.computeIfAbsent(p.getUuid(), k -> new HashMap<>());
        if (m.getOrDefault(kind, 0L) > now) return false;
        m.put(kind, now + ticks);
        return true;
    }

    private record Missile(ServerPlayerEntity owner, LivingEntity target, Vec3d[] pv, int[] age) {}
    private record Well(ServerPlayerEntity owner, Vec3d at, int[] age) {}
    private static final List<Missile> MISSILES = new ArrayList<>();
    private static final List<Well> WELLS = new ArrayList<>();
    private static final Map<UUID, Long> DOMES = new HashMap<>();

    static DustParticleEffect dust(int rgb, float s) {
        return new DustParticleEffect(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), s);
    }

    private static void sound(ServerPlayerEntity p, Vec3d at, SoundEvent s, float vol, float pitch) {
        p.getServerWorld().playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, vol, pitch);
    }

    private static Vec3d look(ServerPlayerEntity p) {
        return dev.chaossuper.space.GravityLink.look(p, 1f);
    }

    /** Where a beam from `from` along `dir` stops (the first block), up to `range`. */
    private static Vec3d end(ServerPlayerEntity p, Vec3d from, Vec3d dir, double range) {
        HitResult h = p.getWorld().raycast(new RaycastContext(from, from.add(dir.multiply(range)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        return h.getType() == HitResult.Type.MISS ? from.add(dir.multiply(range)) : h.getPos();
    }

    /** Living things (not you, not your pets) within `w` of the segment a-b, nearest first. */
    private static List<LivingEntity> along(ServerPlayerEntity p, Vec3d a, Vec3d b, double w) {
        Vec3d ab = b.subtract(a);
        double len2 = Math.max(1e-6, ab.lengthSquared());
        List<LivingEntity> out = new ArrayList<>(p.getServerWorld().getEntitiesByClass(LivingEntity.class, new Box(a, b).expand(w + 1), e -> {
            if (e == p || !e.isAlive() || e.isSpectator()) return false;
            if (e instanceof net.minecraft.entity.passive.TameableEntity t && t.getOwner() == p) return false;
            if (e instanceof ServerPlayerEntity o && !p.shouldDamagePlayer(o)) return false;
            Vec3d c = e.getBoundingBox().getCenter();
            double t = Math.max(0, Math.min(1, c.subtract(a).dotProduct(ab) / len2));
            return c.distanceTo(a.add(ab.multiply(t))) < w + e.getWidth() / 2;
        }));
        out.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(a)));
        return out;
    }

    private static LivingEntity aimed(ServerPlayerEntity p, double range) {
        Vec3d eye = p.getEyePos(), dir = look(p);
        List<LivingEntity> l = along(p, eye, end(p, eye, dir, range), 1.0);
        return l.isEmpty() ? null : l.get(0);
    }

    private static void beam(ServerWorld w, Vec3d a, Vec3d b, ParticleEffect fx, double step, double spread) {
        double d = a.distanceTo(b);
        for (double t = 0; t < d; t += step) {
            Vec3d at = a.lerp(b, t / d);
            w.spawnParticles(fx, at.x, at.y, at.z, 1, spread, spread, spread, 0);
        }
    }

    private static boolean needsSuit(ServerPlayerEntity p) {
        if (ExoSuit.suited(p)) return false;
        p.sendMessage(Text.literal("That needs an Exo Suit on (craft a Suit Core, then press I)."), true);
        return true;
    }

    public static void move(ServerPlayerEntity p, int kind) {
        ServerWorld w = p.getServerWorld();
        Vec3d eye = p.getEyePos(), dir = look(p);
        Vec3d side = dir.crossProduct(new Vec3d(0, 1, 0)).normalize();
        switch (kind) {
            case 41 -> { // Repulsor
                if (needsSuit(p) || !cool(p, kind, 8)) return;
                int col = ExoSuit.MARKS[ExoSuit.markOf(p)].trim();
                Vec3d from = eye.add(side.multiply(0.35)).add(0, -0.25, 0), to = end(p, from, dir, 28);
                List<LivingEntity> hit = along(p, from, to, 0.6);
                if (!hit.isEmpty()) {
                    LivingEntity e = hit.get(0);
                    to = e.getBoundingBox().getCenter();
                    MoreAbilities.hit(p, e, 7, 1.5f);
                    e.takeKnockback(1.2, -dir.x, -dir.z);
                }
                beam(w, from, to, dust(0xBFF4FF, 0.9f), 0.5, 0.03);
                w.spawnParticles(ParticleTypes.FLASH, to.x, to.y, to.z, 1, 0, 0, 0, 0);
                w.spawnParticles(dust(col, 1.5f), to.x, to.y, to.z, 10, 0.2, 0.2, 0.2, 0);
                sound(p, from, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1.8f);
                sound(p, from, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.6f, 2f);
            }
            case 42 -> { // Unibeam
                if (needsSuit(p) || !cool(p, kind, 220)) return;
                Vec3d from = p.getPos().add(0, 1.25, 0).add(dir.multiply(0.4)), to = end(p, from, dir, 44);
                for (LivingEntity e : along(p, from, to, 1.6)) {
                    MoreAbilities.hit(p, e, 16, 1.3f);
                    e.addVelocity(dir.x * 1.4, 0.7, dir.z * 1.4);
                    e.velocityModified = true;
                    MoreAbilities.launch(e);
                }
                beam(w, from, to, dust(0xE8FAFF, 2.6f), 0.35, 0.2);
                beam(w, from, to, ParticleTypes.END_ROD, 0.8, 0.25);
                w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, to.x, to.y, to.z, 1, 0, 0, 0, 0);
                sound(p, from, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.4f, 1.5f);
                sound(p, from, SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 2f);
                p.addVelocity(-dir.x * 0.4, 0, -dir.z * 0.4);
                p.velocityModified = true;
            }
            case 43 -> { // Micro missiles
                if (needsSuit(p) || !cool(p, kind, 200)) return;
                List<LivingEntity> targets = w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(28), e -> e != p && e.isAlive() && e instanceof Monster
                    && e.getPos().subtract(p.getPos()).normalize().dotProduct(dir) > 0.1);
                targets.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(p)));
                int n = Math.max(4, Math.min(8, targets.size()));
                for (int i = 0; i < n; i++) {
                    LivingEntity t = targets.isEmpty() ? null : targets.get(i % targets.size());
                    Vec3d at = p.getPos().add(0, 1.7, 0).add(side.multiply(i % 2 == 0 ? 0.4 : -0.4));
                    Vec3d v = new Vec3d(side.x * (i % 2 == 0 ? 0.3 : -0.3) + dir.x * 0.3, 0.55 + i * 0.04, side.z * (i % 2 == 0 ? 0.3 : -0.3) + dir.z * 0.3);
                    MISSILES.add(new Missile(p, t, new Vec3d[]{at, v}, new int[]{-i * 2}));
                }
                sound(p, eye, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.2f);
            }
            case 44 -> { // Nano blade
                if (needsSuit(p) || !cool(p, kind, 20)) return;
                Vec3d mid = p.getPos().add(0, 1, 0);
                for (LivingEntity e : along(p, mid, mid.add(new Vec3d(dir.x, 0, dir.z).normalize().multiply(5)), 1.6)) {
                    MoreAbilities.hit(p, e, 10, 1.4f);
                    e.takeKnockback(0.6, -dir.x, -dir.z);
                    w.spawnParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getBodyY(0.5), e.getZ(), 1, 0, 0, 0, 0);
                }
                w.spawnParticles(dust(ExoSuit.MARKS[ExoSuit.markOf(p)].trim(), 1.2f), mid.x + dir.x * 2, mid.y, mid.z + dir.z * 2, 20, 1, 0.3, 1, 0);
                sound(p, mid, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.3f);
                sound(p, mid, SoundEvents.ITEM_TRIDENT_RETURN, 0.8f, 1.6f);
            }
            case 45 -> { // Storm call
                if (!cool(p, kind, 110)) return;
                List<LivingEntity> t = w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(24), e -> e != p && e.isAlive() && !e.isSpectator()
                    && e.getPos().subtract(p.getPos()).normalize().dotProduct(dir) > 0.45 && !(e instanceof ServerPlayerEntity o && !p.shouldDamagePlayer(o))
                    && !(e instanceof net.minecraft.entity.passive.TameableEntity tm && tm.getOwner() == p));
                t.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(p)));
                if (t.isEmpty()) { p.sendMessage(Text.literal("Nothing to strike."), true); return; }
                for (int i = 0; i < Math.min(4, t.size()); i++) {
                    LivingEntity e = t.get(i);
                    LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
                    if (bolt != null) { bolt.setCosmetic(true); bolt.refreshPositionAfterTeleport(e.getPos()); w.spawnEntity(bolt); }
                    MoreAbilities.hit(p, e, 9, 1.4f);
                    e.setOnFireFor(3);
                    w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getBodyY(0.5), e.getZ(), 30, 0.4, 0.8, 0.4, 0.3);
                }
            }
            case 46 -> { // Gravity well
                if (!cool(p, kind, 300)) return;
                Vec3d at = end(p, eye, dir, 16).subtract(dir.multiply(1)).add(0, 1, 0);
                WELLS.add(new Well(p, at, new int[]{0}));
                sound(p, at, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.8f, 1.6f);
            }
            case 47 -> { // Ice prison
                if (!cool(p, kind, 110)) return;
                LivingEntity e = aimed(p, 24);
                if (e == null) { p.sendMessage(Text.literal("Look at something to freeze."), true); return; }
                MoreAbilities.hit(p, e, 4, 1.2f);
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 9));
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 100, 4));
                e.setFrozenTicks(Math.max(e.getFrozenTicks(), 300));
                e.setVelocity(Vec3d.ZERO);
                MoreAbilities.slow(e, 100);
                beam(w, eye.add(dir), e.getBoundingBox().getCenter(), ParticleTypes.SNOWFLAKE, 0.6, 0.05);
                w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.PACKED_ICE.getDefaultState()),
                    e.getX(), e.getBodyY(0.5), e.getZ(), 40, e.getWidth() / 2, e.getHeight() / 2, e.getWidth() / 2, 0);
                sound(p, e.getPos(), SoundEvents.BLOCK_GLASS_BREAK, 1f, 0.6f);
                sound(p, e.getPos(), SoundEvents.BLOCK_POWDER_SNOW_PLACE, 1f, 0.8f);
            }
            case 48 -> { // Shadow step
                if (!cool(p, kind, 70)) return;
                LivingEntity e = aimed(p, 24);
                if (e == null) { p.sendMessage(Text.literal("Look at something to step behind."), true); return; }
                w.spawnParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.6, 0.3, 0.02);
                Vec3d back = new Vec3d(e.getRotationVector().x, 0, e.getRotationVector().z).normalize().multiply(-(e.getWidth() / 2 + 1.1));
                Vec3d to = e.getPos().add(back);
                if (!w.isSpaceEmpty(p, p.getBoundingBox().offset(to.subtract(p.getPos())))) to = e.getPos().add(0, e.getHeight(), 0);
                float yaw = (float) Math.toDegrees(Math.atan2(-(e.getX() - to.x), e.getZ() - to.z));
                p.teleport(w, to.x, to.y, to.z, yaw, 10);
                MoreAbilities.hit(p, e, 9, 1.3f);
                w.spawnParticles(ParticleTypes.LARGE_SMOKE, to.x, to.y + 1, to.z, 30, 0.3, 0.6, 0.3, 0.02);
                sound(p, to, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);
            }
            case 49 -> { // Force dome
                if (!cool(p, kind, 500)) return;
                DOMES.put(p.getUuid(), w.getTime() + 120);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 2, true, false, true));
                sound(p, p.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 1.6f);
            }
            default -> {}
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Iterator<Missile> it = MISSILES.iterator(); it.hasNext(); ) {
                Missile m = it.next();
                if (++m.age()[0] < 0) continue;
                ServerWorld w = m.owner().getServerWorld();
                if (m.owner().isRemoved() || m.age()[0] > 80) { it.remove(); continue; }
                Vec3d pos = m.pv()[0], v = m.pv()[1];
                if (m.age()[0] > 6) {
                    Vec3d goal = m.target() != null && m.target().isAlive() ? m.target().getBoundingBox().getCenter() : pos.add(v.multiply(5));
                    v = v.lerp(goal.subtract(pos).normalize().multiply(1.3), 0.25);
                }
                Vec3d next = pos.add(v);
                HitResult h = w.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, m.owner()));
                boolean boom = h.getType() != HitResult.Type.MISS || m.target() != null && m.target().isAlive() && m.target().getBoundingBox().expand(0.6).contains(next);
                w.spawnParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 2, 0.02, 0.02, 0.02, 0);
                w.spawnParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
                m.pv()[0] = next;
                m.pv()[1] = v;
                if (boom) {
                    Vec3d at = h.getType() != HitResult.Type.MISS ? h.getPos() : next;
                    for (LivingEntity e : along(m.owner(), at, at.add(0, 0.01, 0), 2.2)) MoreAbilities.hit(m.owner(), e, 6, 1.4f);
                    w.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                    w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.6f, 1.4f);
                    it.remove();
                }
            }
            for (Iterator<Well> it = WELLS.iterator(); it.hasNext(); ) {
                Well wl = it.next();
                ServerWorld w = wl.owner().getServerWorld();
                int a = ++wl.age()[0];
                Vec3d c = wl.at();
                for (int k = 0; k < 6; k++) {
                    double ang = a * 0.4 + k * Math.PI / 3, r = 3.5 - (a % 20) * 0.15;
                    w.spawnParticles(ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(ang) * r, c.y + Math.sin(a * 0.2 + k) * 0.5, c.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                }
                w.spawnParticles(dust(0x5A2A9A, 2f), c.x, c.y, c.z, 3, 0.2, 0.2, 0.2, 0);
                if (a < 60) {
                    for (LivingEntity e : along(wl.owner(), c, c.add(0, 0.01, 0), 9)) {
                        Vec3d pull = c.subtract(e.getPos().add(0, e.getHeight() / 2, 0)).normalize().multiply(0.22);
                        e.addVelocity(pull.x, pull.y + 0.03, pull.z);
                        e.velocityModified = true;
                    }
                } else {
                    for (LivingEntity e : along(wl.owner(), c, c.add(0, 0.01, 0), 4.5)) {
                        MoreAbilities.hit(wl.owner(), e, 11, 1.3f);
                        e.addVelocity(0, 0.9, 0);
                        e.velocityModified = true;
                        MoreAbilities.launch(e);
                    }
                    w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                    w.spawnParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 120, 0.5, 0.5, 0.5, 2);
                    w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1f, 0.6f);
                    it.remove();
                }
            }
            for (Iterator<Map.Entry<UUID, Long>> it = DOMES.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
                if (p == null || p.getServerWorld().getTime() > en.getValue()) { it.remove(); continue; }
                ServerWorld w = p.getServerWorld();
                Vec3d c = p.getPos().add(0, 1, 0);
                for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(3.5))) {
                    Vec3d out = e.getPos().subtract(p.getPos()).normalize();
                    if (e instanceof ProjectileEntity pr && pr.getOwner() != p) {
                        e.setVelocity(e.getVelocity().multiply(-0.8));
                        pr.setOwner(p);
                    } else if (e instanceof LivingEntity le && !(le instanceof net.minecraft.entity.passive.TameableEntity t && t.getOwner() == p)
                        && !(le instanceof ServerPlayerEntity o && !p.shouldDamagePlayer(o))) {
                        e.addVelocity(out.x * 0.5, 0.15, out.z * 0.5);
                    } else continue;
                    e.velocityModified = true;
                }
                if (p.age % 4 == 0) for (int k = 0; k < 30; k++) {
                    double u = p.getRandom().nextDouble() * 2 - 1, th = p.getRandom().nextDouble() * Math.PI * 2, s = Math.sqrt(1 - u * u);
                    w.spawnParticles(dust(0x7FD4FF, 1f), c.x + s * Math.cos(th) * 3, c.y + Math.abs(u) * 3 - 0.8, c.z + s * Math.sin(th) * 3, 1, 0, 0, 0, 0);
                }
            }
        });
    }
}
