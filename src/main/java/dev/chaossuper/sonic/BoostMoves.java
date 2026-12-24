package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * The server side of the boost-era moves:
 * <ul>
 *   <li><b>Boost</b> (Unleashed, Generations, Forces): while you boost you plough through enemies, and small hits
 *   bounce off you.</li>
 *   <li><b>Stomp</b> (Unleashed): slam into the ground with a shockwave.</li>
 *   <li><b>Cyloop</b> (Frontiers): run a loop round enemies and close it: everything inside is thrown up and hurt,
 *   and rings spill out.</li>
 *   <li><b>Parry</b> (Frontiers): a perfectly timed parry turns a hit away and staggers the attacker.</li>
 * </ul>
 * Defeating enemies, parrying and Cyloops refill the boost gauge.
 */
public final class BoostMoves {
    private BoostMoves() {}

    /** C2S: a move happened. kind: 0 boost off, 1 boost on, 2 stomp landing, 3 cyloop (x, y, z, r), 4 parry. */
    public record MovePayload(int kind, double x, double y, double z, float r) implements CustomPayload {
        public static final Id<MovePayload> ID = new Id<>(ChaosSuper.id("boost_move"));
        public static final PacketCodec<RegistryByteBuf, MovePayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.kind); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeFloat(p.r);
        }, b -> new MovePayload(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: refill the boost gauge by this much (and why: 0 a defeat, 1 a parry, 2 a cyloop). */
    public record GaugePayload(float amount, int why) implements CustomPayload {
        public static final Id<GaugePayload> ID = new Id<>(ChaosSuper.id("boost_gauge"));
        public static final PacketCodec<RegistryByteBuf, GaugePayload> CODEC = PacketCodec.of((p, b) -> { b.writeFloat(p.amount); b.writeVarInt(p.why); },
            b -> new GaugePayload(b.readFloat(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Set<UUID> BOOSTING = new HashSet<>();
    private static final Map<UUID, Long> PARRY = new HashMap<>(), PARRY_CD = new HashMap<>(), LOOP_CD = new HashMap<>(), STOMP_CD = new HashMap<>();

    public static void init() {
        PayloadTypeRegistry.playC2S().register(MovePayload.ID, MovePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GaugePayload.ID, GaugePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MovePayload.ID, (p, ctx) -> move(ctx.player(), p));
        ServerTickEvents.END_SERVER_TICK.register(BoostMoves::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (!(e instanceof ServerPlayerEntity p)) return true;
            long now = p.getServerWorld().getTime();
            Long until = PARRY.get(p.getUuid());
            if (until != null && now <= until && src.getAttacker() instanceof LivingEntity att) {
                PARRY.remove(p.getUuid());
                parried(p, att);
                return false;
            }
            // boosting: monsters' melee bounces off you
            return !(BOOSTING.contains(p.getUuid()) && src.getAttacker() instanceof Monster && src.getSource() == src.getAttacker());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (src.getAttacker() instanceof ServerPlayerEntity p && e instanceof Monster) gauge(p, 8, 0);
        });
    }

    private static void gauge(ServerPlayerEntity p, float amt, int why) {
        if (ServerPlayNetworking.canSend(p, GaugePayload.ID)) ServerPlayNetworking.send(p, new GaugePayload(amt, why));
    }

    private static void move(ServerPlayerEntity p, MovePayload m) {
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        switch (m.kind()) {
            case 0 -> BOOSTING.remove(p.getUuid());
            case 1 -> BOOSTING.add(p.getUuid());
            case 2 -> { // stomp landing
                if (now < STOMP_CD.getOrDefault(p.getUuid(), 0L)) return;
                STOMP_CD.put(p.getUuid(), now + 10);
                for (int k = 0; k < 24; k++) {
                    double a = k * Math.PI / 12;
                    w.spawnParticles(ParticleTypes.CLOUD, p.getX() + Math.cos(a) * 1.5, p.getY() + 0.1, p.getZ() + Math.sin(a) * 1.5, 1, Math.cos(a) * 0.2, 0, Math.sin(a) * 0.2, 0.2);
                }
                w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 1f, 0.7f);
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(3, 1, 3), e -> e != p && e.isAlive() && !(e instanceof PlayerEntity))) {
                    e.damage(w.getDamageSources().playerAttack(p), 6);
                    e.addVelocity(0, 0.5, 0);
                }
            }
            case 3 -> { // cyloop
                Vec3d c = new Vec3d(m.x(), m.y(), m.z());
                float r = Math.min(16f, Math.max(1.5f, m.r()));
                if (now < LOOP_CD.getOrDefault(p.getUuid(), 0L) || c.distanceTo(p.getPos()) > r + 6) return;
                LOOP_CD.put(p.getUuid(), now + 30);
                int hit = 0;
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(r, 4, r), e -> e != p && e.isAlive() && !(e instanceof PlayerEntity)
                    && e.getPos().subtract(c).horizontalLength() <= r)) {
                    e.damage(w.getDamageSources().playerAttack(p), 8);
                    e.setVelocity(0, 0.9, 0);
                    e.velocityModified = true;
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100, 1));
                    hit++;
                }
                for (int k = 0; k < 64; k++) {
                    double a = k * Math.PI / 32;
                    w.spawnParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r, c.y + 0.3, c.z + Math.sin(a) * r, 1, 0, 0.15, 0, 0.02);
                }
                w.spawnParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
                w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.5f, 1.6f);
                // rings spill out of the loop (more if it caught something)
                int rings = Math.min(12, 2 + (int) (r / 3) + hit * 2);
                for (int i = 0; i < rings; i++) {
                    var it = new net.minecraft.entity.ItemEntity(w, c.x, c.y + 0.6, c.z, new ItemStack(dev.chaossuper.item.ModItems.RING));
                    double a = w.random.nextDouble() * Math.PI * 2;
                    it.setVelocity(Math.cos(a) * 0.2, 0.4, Math.sin(a) * 0.2);
                    w.spawnEntity(it);
                }
                gauge(p, 10 + hit * 4, 2);
            }
            case 4 -> { // parry: a short window
                if (now < PARRY_CD.getOrDefault(p.getUuid(), 0L)) return;
                PARRY_CD.put(p.getUuid(), now + 20);
                PARRY.put(p.getUuid(), now + 8);
                w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.4f, 1.8f);
            }
            default -> {}
        }
    }

    private static void parried(ServerPlayerEntity p, LivingEntity att) {
        ServerWorld w = p.getServerWorld();
        Vec3d d = att.getPos().subtract(p.getPos()).normalize();
        att.takeKnockback(1.6, -d.x, -d.z);
        att.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 3));
        att.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, 2));
        w.spawnParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + d.x, p.getY() + 1.2, p.getZ() + d.z, 30, 0.3, 0.3, 0.3, 0.3);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.8f, 1.8f);
        w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_TRIDENT_HIT, SoundCategory.PLAYERS, 1f, 1.5f);
        dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "PERFECT PARRY", "", 0x7FDBFF);
        gauge(p, 20, 1);
    }

    private static void tick(MinecraftServer s) {
        if (BOOSTING.isEmpty()) return;
        for (var it = BOOSTING.iterator(); it.hasNext(); ) {
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(it.next());
            if (p == null || !p.isAlive()) { it.remove(); continue; }
            ServerWorld w = p.getServerWorld();
            Vec3d v = p.getVelocity(), dir = v.horizontalLengthSquared() > 1e-4 ? new Vec3d(v.x, 0, v.z).normalize() : p.getRotationVector();
            // the boost aura (everyone sees it), and you plough through what's in front of you
            Vec3d front = p.getPos().add(0, 1, 0).add(dir.multiply(1.2));
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y, front.z, 3, 0.4, 0.5, 0.4, 0.05);
            if (s.getTicks() % 2 == 0) w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 1, 0.2, 0.05, 0.2, 0.02);
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(front, front).expand(1.3), e -> e != p && e.isAlive() && !(e instanceof PlayerEntity))) {
                if (e.hurtTime > 0) continue;
                e.damage(w.getDamageSources().playerAttack(p), dev.chaossuper.power.SuperForms.isActive(p) ? 14 : 7);
                e.takeKnockback(1.4, -dir.x, -dir.z);
                e.addVelocity(0, 0.4, 0);
            }
        }
    }
}
