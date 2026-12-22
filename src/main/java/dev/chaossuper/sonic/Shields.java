package dev.chaossuper.sonic;

import dev.chaossuper.ModEffects;
import dev.chaossuper.block.MonitorBlock;
import dev.chaossuper.net.Net;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The elemental shields, from monitors. Each one takes a hit for you (then pops) and gives a move when you press
 * jump in mid-air: Flame dashes forward and shrugs off fire; Bubble slams down and bounces you high, and lets you
 * breathe underwater; Lightning double-jumps and pulls rings in from further away.
 */
public final class Shields {
    private Shields() {}

    public static final int FLAME = 1, BUBBLE = 2, LIGHTNING = 3;
    private static final int TICKS = 20 * 180;

    /** Client -> server: the air move of the shield you have. */
    public record ShieldMovePayload(int kind) implements CustomPayload {
        public static final Id<ShieldMovePayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("shield_move"));
        public static final PacketCodec<RegistryByteBuf, ShieldMovePayload> CODEC =
            PacketCodec.of((p, b) -> b.writeVarInt(p.kind()), b -> new ShieldMovePayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static RegistryEntry<StatusEffect> effect(int kind) {
        return switch (kind) {
            case FLAME -> ModEffects.FLAME_SHIELD;
            case BUBBLE -> ModEffects.BUBBLE_SHIELD;
            case LIGHTNING -> ModEffects.LIGHTNING_SHIELD;
            default -> null;
        };
    }

    /** Which shield a player has (0 = none). */
    public static int of(PlayerEntity p) {
        for (int k = FLAME; k <= LIGHTNING; k++) if (p.hasStatusEffect(effect(k))) return k;
        return 0;
    }

    public static void give(PlayerEntity p, MonitorBlock.Kind kind) {
        int k = switch (kind) {
            case FLAME -> FLAME;
            case BUBBLE -> BUBBLE;
            default -> LIGHTNING;
        };
        for (int i = FLAME; i <= LIGHTNING; i++) p.removeStatusEffect(effect(i)); // one shield at a time
        p.addStatusEffect(new StatusEffectInstance(effect(k), TICKS, 0, false, false, true));
        p.getWorld().playSound(null, p.getX(), p.getY(), p.getZ(), switch (k) {
            case FLAME -> SoundEvents.ITEM_FIRECHARGE_USE;
            case BUBBLE -> SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE;
            default -> SoundEvents.ITEM_TRIDENT_THUNDER.value();
        }, SoundCategory.PLAYERS, 0.8f, 1.5f);
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(ShieldMovePayload.ID, ShieldMovePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ShieldMovePayload.ID, (msg, ctx) -> move(ctx.player(), msg.kind()));
        // a shield takes one hit, then pops
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
            if (!(e instanceof ServerPlayerEntity p) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            if (instaShielded(p) && !source.isIn(DamageTypeTags.IS_FALL)) return false;
            int k = of(p);
            if (k == 0) return true;
            if (k == FLAME && source.isIn(DamageTypeTags.IS_FIRE)) return false;
            if (k == BUBBLE && source.isIn(DamageTypeTags.IS_DROWNING)) return false;
            if (source.isIn(DamageTypeTags.IS_FALL) || source.isIn(DamageTypeTags.IS_DROWNING) || source.isIn(DamageTypeTags.IS_FIRE)) return true;
            p.removeStatusEffect(effect(k));
            ServerWorld w = p.getServerWorld();
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1f, 1.6f);
            w.spawnParticles(new DustParticleEffect(color(k), 1.4f), p.getX(), p.getBodyY(0.5), p.getZ(), 30, 0.6, 0.8, 0.6, 0);
            return false;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                int k = of(p);
                if (k == 0) continue;
                if (k == FLAME && p.isOnFire()) p.extinguish();
                if (k == BUBBLE && p.isSubmergedInWater()) p.setAir(p.getMaxAir());
                if (k == BUBBLE && BOUNCING.contains(p.getUuid()) && p.isOnGround()) {
                    BOUNCING.remove(p.getUuid());
                    p.setVelocity(p.getVelocity().x, 1.05, p.getVelocity().z);
                    p.velocityModified = true;
                    p.fallDistance = 0;
                    p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_SLIME_JUMP, SoundCategory.PLAYERS, 1f, 1.3f);
                    p.getServerWorld().spawnParticles(ParticleTypes.BUBBLE_POP, p.getX(), p.getY(), p.getZ(), 20, 0.6, 0.1, 0.6, 0.1);
                }
                if (k == BUBBLE && BOUNCING.contains(p.getUuid())) p.fallDistance = 0;
                if (p.age % 3 == 0) {
                    // the shield's shimmer around you
                    double a = p.age * 0.5;
                    p.getServerWorld().spawnParticles(new DustParticleEffect(color(k), 0.7f), p.getX() + Math.cos(a) * 0.7, p.getBodyY(0.5) + Math.sin(a * 0.7) * 0.6,
                        p.getZ() + Math.sin(a) * 0.7, 1, 0, 0, 0, 0);
                }
            }
        });
    }

    private static final java.util.Set<java.util.UUID> BOUNCING = new java.util.HashSet<>();

    public static Vector3f color(int k) {
        return switch (k) {
            case FLAME -> new Vector3f(1f, 0.45f, 0.1f);
            case BUBBLE -> new Vector3f(0.35f, 0.75f, 1f);
            default -> new Vector3f(1f, 0.9f, 0.25f);
        };
    }

    /** Insta-Shield: a split-second flash of invincibility that hits whatever's touching you (no shield needed). */
    private static final java.util.Map<java.util.UUID, Long> INSTA = new java.util.HashMap<>();

    public static boolean instaShielded(PlayerEntity p) {
        Long t = INSTA.get(p.getUuid());
        return t != null && p.getServer() != null && p.getServer().getTicks() - t <= 6;
    }

    private static void insta(ServerPlayerEntity p) {
        long now = p.getServer().getTicks();
        Long t = INSTA.get(p.getUuid());
        if (of(p) != 0 || p.isOnGround() || (t != null && now - t < 14)) return;
        INSTA.put(p.getUuid(), now);
        ServerWorld w = p.getServerWorld();
        for (var e : w.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, p.getBoundingBox().expand(1.4), e -> e != p && e.isAlive()))
            e.damage(p.getDamageSources().playerAttack(p), 5);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.6f, 0.9f, 1f), 1f), p.getX() + Math.cos(a) * 1.2, p.getBodyY(0.5), p.getZ() + Math.sin(a) * 1.2, 1, 0, 0, 0, 0);
        }
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.8f);
    }

    private static void move(ServerPlayerEntity p, int k) {
        if (k == 0) { insta(p); return; }
        if (of(p) != k || p.isOnGround()) return;
        ServerWorld w = p.getServerWorld();
        switch (k) {
            case FLAME -> {
                Vec3d look = p.getRotationVector().multiply(1, 0, 1).normalize().multiply(1.25);
                p.setVelocity(look.x, 0.1, look.z);
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.PLAYERS, 1f, 1.1f);
                w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getBodyY(0.5), p.getZ(), 30, 0.3, 0.4, 0.3, 0.08);
                Net.sendAction(p, Net.ACTION_HOMING, 8);
            }
            case BUBBLE -> {
                p.setVelocity(p.getVelocity().x * 0.3, -1.4, p.getVelocity().z * 0.3);
                BOUNCING.add(p.getUuid());
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, SoundCategory.PLAYERS, 0.8f, 1.6f);
            }
            default -> {
                p.setVelocity(p.getVelocity().x, 0.72, p.getVelocity().z);
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.PLAYERS, 0.4f, 2f);
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2 + p.getYaw() * Math.PI / 180;
                    w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(), p.getZ(), 0, Math.cos(a), 0.2, Math.sin(a), 0.6);
                }
            }
        }
        p.velocityModified = true;
        p.fallDistance = 0;
    }
}
