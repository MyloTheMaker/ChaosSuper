package dev.chaossuper.power;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every Super form's own ability, on the Form Ability key (` by default). A fused form uses its first form's ability.
 * Each has its own cooldown; the action bar says when it's ready again.
 */
public final class FormAbilities {
    private FormAbilities() {}

    public record UsePayload() implements CustomPayload {
        public static final Id<UsePayload> ID = new Id<>(ChaosSuper.id("form_ability"));
        public static final PacketCodec<RegistryByteBuf, UsePayload> CODEC = PacketCodec.unit(new UsePayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Map<UUID, Long> READY = new HashMap<>();

    public static void init() {
        PayloadTypeRegistry.playC2S().register(UsePayload.ID, UsePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UsePayload.ID, (msg, ctx) -> {
            try {
                use(ctx.player());
            } catch (RuntimeException ex) {
                ChaosSuper.LOGGER.warn("Form ability failed", ex);
            }
        });
    }

    /** Seconds of cooldown, the ability's name. */
    private record Info(int cooldown, String name) {}

    private static Info info(int form) {
        return switch (form) {
            case SuperForms.SUPER -> new Info(4, "Super Boost");
            case SuperForms.HYPER -> new Info(12, "Hyper Flash");
            case SuperForms.MASTER -> new Info(20, "Emerald Barrier");
            case SuperForms.BURNING -> new Info(8, "Flame Burst");
            case SuperForms.OMEGA -> new Info(30, "Omega Nova");
            case SuperForms.DARK -> new Info(6, "Dark Lance");
            case SuperForms.NEO -> new Info(10, "Data Pulse");
            case SuperForms.TRUE_SUPER -> new Info(45, "True Chaos");
            case SuperForms.MIRROR -> new Info(8, "Mirror Swap");
            case SuperForms.CYBER -> new Info(5, "Glitch Jump");
            case SuperForms.SHARD -> new Info(10, "Shard Storm");
            case SuperForms.PARADOX -> new Info(8, "Shatter Rift");
            case SuperForms.VOID -> new Info(15, "Black Hole");
            case SuperForms.DARKSPINE -> new Info(20, "Time Break");
            case SuperForms.WISP -> new Info(8, "Color Laser");
            case SuperForms.CRYSTAL -> new Info(15, "Crystal Prison");
            case SuperForms.FLEETWAY -> new Info(25, "Fleetway Fury");
            default -> null;
        };
    }

    public static void use(ServerPlayerEntity p) {
        SuperForms.State s = SuperForms.get(p);
        if (s == null || s.form == SuperForms.NONE || s.transforming) {
            p.sendMessage(Text.translatable("message.chaossuper.ability.not_super").formatted(Formatting.GRAY), true);
            return;
        }
        int form = s.form;
        Info in = info(form);
        if (in == null) return;
        long now = p.getServerWorld().getTime();
        Long ready = READY.get(p.getUuid());
        if (ready != null && ready > now && !p.isCreative()) {
            p.sendMessage(Text.translatable("message.chaossuper.ability.cooldown", in.name, (ready - now + 19) / 20).formatted(Formatting.GRAY), true);
            return;
        }
        READY.put(p.getUuid(), now + in.cooldown * 20L);
        float power = Math.max(1f, Math.min(SuperForms.power(p), 20f));
        ServerWorld w = p.getServerWorld();
        switch (form) {
            case SuperForms.SUPER -> {
                // a burst of speed that bowls over whatever's in the way
                Vec3d d = dev.chaossuper.compat.Vivecraft.aim(p).multiply(2.8);
                p.setVelocity(d.x, Math.max(0.1, d.y), d.z);
                p.velocityModified = true;
                for (LivingEntity e : targets(p, p.getBoundingBox().stretch(d.multiply(4)).expand(1))) hit(p, e, 6 * power, d.normalize().multiply(1.2));
                fx(w, p.getPos(), ParticleTypes.FLASH, 1, 0);
                sound(w, p, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 1.4f);
            }
            case SuperForms.HYPER -> {
                // the screen-clearing flash
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(12))) hit(p, e, 8 * power, null);
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.FLASH, 3, 4);
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.END_ROD, 80, 6);
                sound(w, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.6f);
            }
            case SuperForms.MASTER -> {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 3, false, true));
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(6))) hit(p, e, 2, e.getPos().subtract(p.getPos()).normalize().multiply(1.6));
                fx(w, p.getPos().add(0, 1, 0), dust(0.1f, 1f, 0.3f), 120, 2);
                sound(w, p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2f);
            }
            case SuperForms.BURNING -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(6))) {
                    hit(p, e, 6 * power, null);
                    e.setOnFireFor(6);
                }
                fx(w, p.getPos().add(0, 0.5, 0), ParticleTypes.FLAME, 150, 4);
                sound(w, p, SoundEvents.ITEM_FIRECHARGE_USE, 0.8f);
            }
            case SuperForms.OMEGA -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(10))) hit(p, e, 20, e.getPos().subtract(p.getPos()).normalize().multiply(2));
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.EXPLOSION_EMITTER, 3, 3);
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 200, 6);
                sound(w, p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.6f);
            }
            case SuperForms.DARK -> {
                beam(p, w, 32, 16 * power / 2, ParticleTypes.SQUID_INK, e -> e.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 80, 1)));
                sound(w, p, SoundEvents.ENTITY_WITHER_SHOOT, 1.4f);
            }
            case SuperForms.NEO -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(16))) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 200, 1));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 200, 0));
                }
                fx(w, p.getPos().add(0, 1, 0), dust(0.4f, 1f, 0.9f), 150, 8);
                sound(w, p, SoundEvents.BLOCK_SCULK_SENSOR_CLICKING, 0.6f);
            }
            case SuperForms.TRUE_SUPER -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(24))) {
                    hit(p, e, 40, new Vec3d(0, 1, 0));
                    fx(w, e.getPos().add(0, 1, 0), ParticleTypes.FLASH, 1, 0);
                }
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.END_ROD, 300, 10);
                sound(w, p, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f);
            }
            case SuperForms.MIRROR -> {
                // trade places with whatever you're looking at
                LivingEntity t = look(p, 24);
                if (t == null) { refund(p); p.sendMessage(Text.translatable("message.chaossuper.ability.no_target").formatted(Formatting.GRAY), true); return; }
                Vec3d a = p.getPos(), b = t.getPos();
                t.requestTeleport(a.x, a.y, a.z);
                p.requestTeleport(b.x, b.y, b.z);
                fx(w, a.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40, 0.6);
                fx(w, b.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40, 0.6);
                sound(w, p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f);
            }
            case SuperForms.CYBER -> {
                // glitch straight to where you're looking
                Vec3d to = lookPoint(p, 32);
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 40, 0.5);
                p.requestTeleport(to.x, to.y, to.z);
                p.fallDistance = 0;
                fx(w, to.add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 40, 0.5);
                sound(w, p, SoundEvents.BLOCK_SCULK_SENSOR_CLICKING, 2f);
            }
            case SuperForms.SHARD -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(8))) {
                    hit(p, e, 8 * power / 2, e.getPos().subtract(p.getPos()).normalize().multiply(0.6));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1));
                }
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.CRIT, 200, 5);
                sound(w, p, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 0.8f);
            }
            case SuperForms.PARADOX -> {
                // Shatter Rift: tear through space along your look; anything in the rift is frozen in time
                Vec3d from = p.getPos(), to = lookPoint(p, 14);
                for (LivingEntity e : targets(p, new Box(from, to).expand(1.5))) {
                    hit(p, e, 10, null);
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 255, false, true));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 60, 255, false, false));
                }
                for (int i = 0; i <= 24; i++) {
                    Vec3d at = from.lerp(to, i / 24.0).add(0, 1, 0);
                    float h = (i % 6) / 6f;
                    int rgb = java.awt.Color.HSBtoRGB(h, 0.7f, 1f);
                    w.spawnParticles(new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), 1.5f),
                        at.x, at.y, at.z, 3, 0.3, 0.5, 0.3, 0);
                }
                p.requestTeleport(to.x, to.y, to.z);
                p.fallDistance = 0;
                fx(w, to.add(0, 1, 0), ParticleTypes.END_ROD, 40, 0.8);
                sound(w, p, SoundEvents.BLOCK_GLASS_BREAK, 0.6f);
                sound(w, p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.6f);
            }
            case SuperForms.VOID -> {
                Vec3d c = lookPoint(p, 8);
                for (LivingEntity e : targets(p, new Box(c, c).expand(16))) {
                    Vec3d pull = c.subtract(e.getPos());
                    e.setVelocity(pull.normalize().multiply(Math.min(2.5, pull.length() * 0.35)));
                    e.velocityModified = true;
                    hit(p, e, 8, null);
                }
                fx(w, c.add(0, 1, 0), ParticleTypes.SQUID_INK, 200, 3);
                fx(w, c.add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 150, 4);
                sound(w, p, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.5f);
            }
            case SuperForms.DARKSPINE -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(20))) e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 120, 4));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 120, 3, false, true));
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.SOUL_FIRE_FLAME, 150, 6);
                sound(w, p, SoundEvents.BLOCK_BELL_RESONATE, 0.6f);
            }
            case SuperForms.WISP -> {
                beam(p, w, 40, 12 * power / 2, ParticleTypes.GLOW, e -> {});
                sound(w, p, SoundEvents.BLOCK_BEACON_ACTIVATE, 2f);
            }
            case SuperForms.CRYSTAL -> {
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(8))) {
                    hit(p, e, 4, null);
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 255, false, true));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 100, 250, false, false)); // no jumping out
                    fx(w, e.getPos().add(0, 1, 0), ParticleTypes.END_ROD, 20, 0.4);
                }
                sound(w, p, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f);
            }
            case SuperForms.FLEETWAY -> {
                // a storm of blows on everything within 10 blocks, on purpose this time
                for (LivingEntity e : targets(p, p.getBoundingBox().expand(10))) hit(p, e, 25, e.getPos().subtract(p.getPos()).normalize().multiply(1.8));
                fx(w, p.getPos().add(0, 1, 0), ParticleTypes.SWEEP_ATTACK, 60, 5);
                fx(w, p.getPos().add(0, 1, 0), dust(1f, 0.2f, 0.1f), 150, 5);
                sound(w, p, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 1.2f);
            }
            default -> {}
        }
        p.sendMessage(Text.literal(in.name + "!").formatted(SuperForms.color(form), Formatting.BOLD), true);
    }

    // ------------------------------------------------------------------ helpers

    private static void refund(ServerPlayerEntity p) {
        READY.remove(p.getUuid());
    }

    /** Living things near you that you'd want to hit: not you, not your pets, players only if PvP allows. */
    private static List<LivingEntity> targets(ServerPlayerEntity p, Box box) {
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class, box, e -> e != p && e.isAlive() && !e.isSpectator()
            && !(e instanceof TameableEntity t && t.isOwner(p))
            && (!(e instanceof ServerPlayerEntity o) || p.shouldDamagePlayer(o))
            && (e instanceof Monster || e instanceof ServerPlayerEntity || e instanceof net.minecraft.entity.mob.MobEntity));
    }

    private static void hit(ServerPlayerEntity p, LivingEntity e, float dmg, Vec3d push) {
        e.damage(p.getDamageSources().playerAttack(p), dmg);
        if (push != null) {
            e.addVelocity(push.x, Math.max(0.2, push.y), push.z);
            e.velocityModified = true;
        }
    }

    private static Vec3d lookPoint(ServerPlayerEntity p, double range) {
        Vec3d eye = p.getEyePos(), end = eye.add(dev.chaossuper.compat.Vivecraft.aim(p).multiply(range));
        var hit = p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        Vec3d at = hit.getType() == HitResult.Type.MISS ? end : hit.getPos().subtract(dev.chaossuper.space.GravityLink.look(p, 1f).multiply(0.8));
        return at.subtract(0, p.getStandingEyeHeight() * 0.5, 0);
    }

    private static LivingEntity look(ServerPlayerEntity p, double range) {
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.compat.Vivecraft.aim(p), end = eye.add(look.multiply(range));
        var bh = p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        double max = bh.getPos().squaredDistanceTo(eye);
        var hit = net.minecraft.entity.projectile.ProjectileUtil.raycast(p, eye, eye.add(look.multiply(Math.sqrt(max))), new Box(eye, end).expand(1),
            e -> e instanceof LivingEntity && e != p && !e.isSpectator(), max);
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }

    /** A straight beam: everything along it (until a wall) takes the damage. */
    private static void beam(ServerPlayerEntity p, ServerWorld w, double range, float dmg, ParticleEffect particle, java.util.function.Consumer<LivingEntity> extra) {
        Vec3d eye = p.getEyePos(), end = eye.add(dev.chaossuper.compat.Vivecraft.aim(p).multiply(range));
        var bh = p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        Vec3d stop = bh.getPos();
        int steps = (int) (stop.distanceTo(eye) * 2);
        for (int i = 0; i <= steps; i++) {
            Vec3d at = eye.lerp(stop, i / (double) Math.max(1, steps));
            w.spawnParticles(particle, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
        for (LivingEntity e : targets(p, new Box(eye, stop).expand(1))) {
            Vec3d c = e.getBoundingBox().getCenter();
            Vec3d d = stop.subtract(eye);
            double t = Math.max(0, Math.min(1, c.subtract(eye).dotProduct(d) / Math.max(1e-6, d.lengthSquared())));
            if (eye.add(d.multiply(t)).distanceTo(c) > 1.4) continue;
            hit(p, e, dmg, null);
            extra.accept(e);
        }
    }

    private static DustParticleEffect dust(float r, float g, float b) {
        return new DustParticleEffect(new Vector3f(r, g, b), 1.5f);
    }

    private static void fx(ServerWorld w, Vec3d at, ParticleEffect type, int n, double spread) {
        w.spawnParticles(type, at.x, at.y, at.z, n, spread, spread * 0.6, spread, 0.05);
    }

    private static void sound(ServerWorld w, Entity e, SoundEvent ev, float pitch) {
        w.playSound(null, e.getX(), e.getY(), e.getZ(), ev, SoundCategory.PLAYERS, 1.2f, pitch);
    }
}
