package dev.chaossuper.sonic;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Aura farming: stand still, strike a pose, let the aura roar. You farm aura points every second, far faster while
 * other players are actually looking at you, and faster still as Super. Getting hit mid-farm costs you aura.
 */
public final class AuraFarm {
    private AuraFarm() {}

    public static final AttachmentType<Long> AURA = AttachmentRegistry.<Long>builder()
        .persistent(Codec.LONG).copyOnDeath().buildAndRegister(ChaosSuper.id("aura_points"));

    /** Client to server: start (style 0..) or stop farming. Server to clients: who's farming, in which style. */
    public record AuraPayload(int entityId, boolean on, int style) implements CustomPayload {
        public static final Id<AuraPayload> ID = new Id<>(ChaosSuper.id("aura"));
        public static final PacketCodec<RegistryByteBuf, AuraPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.entityId); b.writeBoolean(v.on); b.writeVarInt(v.style); },
            b -> new AuraPayload(b.readVarInt(), b.readBoolean(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to the farmer: your total, what you just gained (or lost), how many are watching, your streak in seconds, your charge (0-100). */
    public record ScorePayload(long total, int gain, int watchers, int streak, float charge) implements CustomPayload {
        public static final Id<ScorePayload> ID = new Id<>(ChaosSuper.id("aura_score"));
        public static final PacketCodec<RegistryByteBuf, ScorePayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarLong(v.total); b.writeVarInt(v.gain); b.writeVarInt(v.watchers); b.writeVarInt(v.streak); b.writeFloat(v.charge); },
            b -> new ScorePayload(b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client to server: unleash your aura charge. */
    public record ReleasePayload() implements CustomPayload {
        public static final Id<ReleasePayload> ID = new Id<>(ChaosSuper.id("aura_release"));
        public static final PacketCodec<RegistryByteBuf, ReleasePayload> CODEC = PacketCodec.unit(new ReleasePayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Aura charge, 0-100: filled by farming, spent by Aura Release, and slowly fading (about 3 minutes from full). */
    public static final AttachmentType<Float> CHARGE = AttachmentRegistry.<Float>builder()
        .persistent(Codec.FLOAT).buildAndRegister(ChaosSuper.id("aura_charge"));

    /** Ranks by lifetime aura points. Each rank makes your aura denser and your release hit 8% harder. */
    public static final long[] RANK_AT = {0, 1_000, 10_000, 50_000, 250_000, 1_000_000};
    public static final String[] RANKS = {"No Aura", "Aura", "Big Aura", "Main Character", "Final Boss", "Infinite Aura"};

    public static int rank(long pts) {
        int r = 0;
        for (int i = 0; i < RANK_AT.length; i++) if (pts >= RANK_AT[i]) r = i;
        return r;
    }

    public static float charge(ServerPlayerEntity p) {
        Float f = p.getAttached(CHARGE);
        return f == null ? 0 : f;
    }

    private static final Map<UUID, int[]> FARMING = new HashMap<>(); // style, ticks
    private static final Map<UUID, Vec3d> ANCHOR = new HashMap<>();

    public static long points(ServerPlayerEntity p) {
        Long l = p.getAttached(AURA);
        return l == null ? 0 : l;
    }

    private static void add(ServerPlayerEntity p, int gain, int watchers, int streak) {
        long before = points(p);
        long t = Math.max(0, before + gain);
        p.setAttached(AURA, t);
        if (rank(t) > rank(before))
            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, RANKS[rank(t)].toUpperCase(), "aura rank up", 0xFFD23C);
        if (ServerPlayNetworking.canSend(p, ScorePayload.ID)) ServerPlayNetworking.send(p, new ScorePayload(t, gain, watchers, streak, charge(p)));
    }

    private static void broadcast(ServerPlayerEntity p, boolean on, int style) {
        AuraPayload out = new AuraPayload(p.getId(), on, style);
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers(o -> o.squaredDistanceTo(p) < 160 * 160))
            if (ServerPlayNetworking.canSend(o, AuraPayload.ID)) ServerPlayNetworking.send(o, out);
    }

    private static void stop(ServerPlayerEntity p) {
        if (FARMING.remove(p.getUuid()) != null) broadcast(p, false, 0);
        ANCHOR.remove(p.getUuid());
    }

    /** Is `o` looking at `p`? (Within about 25 degrees, close enough, and with a clear line of sight.) */
    private static boolean watching(ServerPlayerEntity o, ServerPlayerEntity p) {
        if (o == p || o.isSpectator() || o.squaredDistanceTo(p) > 48 * 48) return false;
        Vec3d to = p.getPos().add(0, p.getHeight() * 0.6, 0).subtract(o.getEyePos()).normalize();
        return o.getRotationVec(1f).dotProduct(to) > 0.9 && o.canSee(p);
    }

    /**
     * Aura'd up (charge above zero, not farming): faster, stronger, tougher, and hostile mobs nearby are intimidated
     * (weakened and slowed). The charge fades about 0.55% a second.
     */
    private static void charged(ServerPlayerEntity p) {
        float c = charge(p);
        if (c <= 0) return;
        c = Math.max(0, c - 0.0275f);
        p.setAttached(CHARGE, c);
        long now = p.getServerWorld().getTime();
        if (now % 20 == 0 && ServerPlayNetworking.canSend(p, ScorePayload.ID))
            ServerPlayNetworking.send(p, new ScorePayload(points(p), 0, 0, 0, c));
        if (now % 40 != 0) return;
        int amp = c > 60 ? 1 : 0;
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 60, amp, true, false, true));
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 60, amp, true, false, true));
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.RESISTANCE, 60, 0, true, false, true));
        double r = 6 + c * 0.04;
        for (var e : p.getServerWorld().getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class, p.getBoundingBox().expand(r), m -> m.isAlive())) {
            e.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.WEAKNESS, 60, 0));
            e.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 60, 1));
            p.getServerWorld().spawnParticles(net.minecraft.particle.ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getEyeY() + 0.4, e.getZ(), 1, 0.1, 0.1, 0.1, 0);
        }
    }

    /** Aura Release: spends all your charge (at least 20%) in a shockwave that hurts, launches and flings everything around you. */
    public static void release(ServerPlayerEntity p) {
        float c = charge(p);
        if (c < 20 || !p.isAlive()) return;
        stop(p);
        p.setAttached(CHARGE, 0f);
        var w = p.getServerWorld();
        float mul = 1 + rank(points(p)) * 0.08f;
        double r = 4 + c * 0.06;
        float dmg = (4 + c * 0.12f) * mul;
        for (var e : w.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, p.getBoundingBox().expand(r), e -> e != p && e.isAlive()
                && !(e instanceof ServerPlayerEntity o && (o.isSpectator() || !p.shouldDamagePlayer(o))))) {
            double d = Math.max(0.5, e.distanceTo(p));
            float f = (float) (1 - d / (r + 1));
            if (f <= 0) continue;
            MoreAbilities.hit(p, e, dmg * (0.5f + f * 0.5f), 1.3f);
            Vec3d push = e.getPos().subtract(p.getPos()).normalize().multiply(1.2 * f + 0.4);
            e.addVelocity(push.x, 0.5 + 0.4 * f, push.z);
            e.velocityModified = true;
            MoreAbilities.launch(e);
        }
        int col = 0xFFD23C;
        var dust = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f((col >> 16 & 255) / 255f, (col >> 8 & 255) / 255f, (col & 255) / 255f), 2.5f);
        for (int i = 0; i < 64; i++) {
            double a = i * Math.PI * 2 / 64;
            w.spawnParticles(dust, p.getX() + Math.cos(a) * r * 0.5, p.getY() + 0.3, p.getZ() + Math.sin(a) * r * 0.5, 2, 0.3, 0.2, 0.3, 0);
        }
        w.spawnParticles(net.minecraft.particle.ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 80, 0.3, 0.6, 0.3, 0.5);
        w.playSound(null, p.getBlockPos(), net.minecraft.sound.SoundEvents.ENTITY_WARDEN_SONIC_BOOM, net.minecraft.sound.SoundCategory.PLAYERS, 1.6f, 0.8f);
        w.playSound(null, p.getBlockPos(), net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXPLODE.value(), net.minecraft.sound.SoundCategory.PLAYERS, 0.8f, 0.6f);
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.RESISTANCE, 40, 3, true, false, false));
        dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "AURA RELEASE", Math.round(c) + "% unleashed", col);
        if (ServerPlayNetworking.canSend(p, ScorePayload.ID)) ServerPlayNetworking.send(p, new ScorePayload(points(p), 0, 0, 0, 0f));
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(AuraPayload.ID, AuraPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AuraPayload.ID, AuraPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ScorePayload.ID, ScorePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AuraPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (pl.on() && p.isAlive() && !p.isSpectator()) {
                int style = Math.floorMod(pl.style(), 16);
                int[] st = FARMING.get(p.getUuid());
                if (st == null) {
                    FARMING.put(p.getUuid(), new int[]{style, 0});
                    ANCHOR.put(p.getUuid(), p.getPos());
                    add(p, 0, 0, 0);
                } else st[0] = style;
                broadcast(p, true, style);
            } else stop(p);
        }));
        // people joining late still see who's farming
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                int[] st = FARMING.get(o.getUuid());
                if (st != null && o != h.player && ServerPlayNetworking.canSend(h.player, AuraPayload.ID))
                    ServerPlayNetworking.send(h.player, new AuraPayload(o.getId(), true, st[0]));
            }
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> { FARMING.remove(h.player.getUuid()); ANCHOR.remove(h.player.getUuid()); });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (e instanceof ServerPlayerEntity p && FARMING.containsKey(p.getUuid()) && amt > 0) {
                int lose = (int) Math.min(points(p), 250 + amt * 50);
                p.setAttached(CHARGE, charge(p) * 0.5f);
                stop(p);
                if (lose > 0) add(p, -lose, 0, 0);
            }
            return true;
        });
        PayloadTypeRegistry.playC2S().register(ReleasePayload.ID, ReleasePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReleasePayload.ID, (pl, ctx) -> ctx.server().execute(() -> release(ctx.player())));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (!FARMING.containsKey(p.getUuid())) charged(p);
                int[] st = FARMING.get(p.getUuid());
                if (st == null) continue;
                Vec3d a = ANCHOR.get(p.getUuid());
                // walk away and the moment's over (a little drift is fine: floating poses, knockback, planets)
                if (!p.isAlive() || a == null || p.getPos().squaredDistanceTo(a) > 2.5 * 2.5) { stop(p); continue; }
                st[1]++;
                if (st[1] % 20 != 0) continue;
                int secs = st[1] / 20;
                int watchers = 0;
                for (ServerPlayerEntity o : p.getServerWorld().getPlayers()) if (watching(o, p)) watchers++;
                // base 5, +60 for every watcher, streak bonus that builds over a minute, x1.7 as Super
                float gain = (5 + 60 * watchers) * (1 + Math.min(secs, 60) / 30f);
                if (dev.chaossuper.power.SuperForms.isActive(p)) gain *= 1.7f;
                // charge: 1.5% a second, +3% per watcher
                p.setAttached(CHARGE, Math.min(100f, charge(p) + 1.5f + 3f * watchers));
                add(p, Math.round(gain), watchers, secs);
            }
        });
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(CommandManager.literal("aura").executes(c -> {
            ServerPlayerEntity me = c.getSource().getPlayer();
            var list = new java.util.ArrayList<>(c.getSource().getServer().getPlayerManager().getPlayerList());
            list.sort((x, y) -> Long.compare(points(y), points(x)));
            StringBuilder sb = new StringBuilder();
            if (me != null) sb.append("Your aura: ").append(String.format("%,d", points(me))).append(" (").append(RANKS[rank(points(me))]).append(")\n");
            sb.append("Top aura farmers online:");
            for (int i = 0; i < Math.min(5, list.size()); i++)
                sb.append("\n ").append(i + 1).append(". ").append(list.get(i).getName().getString()).append(" - ").append(String.format("%,d", points(list.get(i)))).append(" (").append(RANKS[rank(points(list.get(i)))]).append(")");
            c.getSource().sendFeedback(() -> Text.literal(sb.toString()).formatted(Formatting.GOLD), false);
            return 1;
        })));
    }
}
