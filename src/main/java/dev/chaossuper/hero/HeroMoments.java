package dev.chaossuper.hero;

import dev.chaossuper.ChaosSuper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Hero moments: a cinematic title card when you transform, superhero landings, and team-ups (players hitting the
 * same enemy build a combo; at six hits the team lands a Team Finisher).
 */
public final class HeroMoments {
    private HeroMoments() {}

    public static final int CARD = 0, LANDING = 1, TEAM_UP = 2, FINISHER = 3, DECREE = 4, MERGE = 5, PRUNED = 6, WARDENS = 7;

    /**
     * S2C: play a cinematic beat: {kind, title, subtitle, colour, the actor's entity id, the spot the shot is about}.
     * The actor's own client gets the camera shot and title card; everyone nearby sees the actor's pose.
     */
    public record CinePayload(int kind, String title, String sub, int color, int actor, double x, double y, double z) implements CustomPayload {
        public static final Id<CinePayload> ID = new Id<>(ChaosSuper.id("cinematic"));
        public static final PacketCodec<RegistryByteBuf, CinePayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.kind);
            b.writeString(p.title);
            b.writeString(p.sub);
            b.writeInt(p.color);
            b.writeVarInt(p.actor);
            b.writeDouble(p.x);
            b.writeDouble(p.y);
            b.writeDouble(p.z);
        }, b -> new CinePayload(b.readVarInt(), b.readString(), b.readString(), b.readInt(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void send(ServerPlayerEntity p, int kind, String title, String sub, int color) {
        send(p, kind, title, sub, color, p.getPos());
    }

    /** Just to this player, with the shot framed on {@code at}. */
    public static void send(ServerPlayerEntity p, int kind, String title, String sub, int color, Vec3d at) {
        if (ServerPlayNetworking.canSend(p, CinePayload.ID))
            ServerPlayNetworking.send(p, new CinePayload(kind, title, sub, color, p.getId(), at.x, at.y, at.z));
    }

    /** To the actor (shot and card) and everyone near (their pose). */
    public static void broadcast(ServerPlayerEntity actor, int kind, String title, String sub, int color, Vec3d at) {
        CinePayload pl = new CinePayload(kind, title, sub, color, actor.getId(), at.x, at.y, at.z);
        for (ServerPlayerEntity o : actor.getServerWorld().getPlayers(o -> o.squaredDistanceTo(actor) < 96 * 96))
            if (ServerPlayNetworking.canSend(o, CinePayload.ID)) ServerPlayNetworking.send(o, pl);
    }

    /** How far each player was falling last tick. */
    private static final Map<UUID, Float> FALL = new HashMap<>();
    /** Per target: who hit it and when, and the combo so far. */
    private static final Map<UUID, Combo> COMBOS = new HashMap<>();

    private static final class Combo {
        final Map<UUID, Integer> hitters = new HashMap<>();
        int count, last;
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(CinePayload.ID, CinePayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(HeroMoments::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target, src, base, taken, blocked) -> {
            if (target instanceof PlayerEntity) return;
            if (src.getAttacker() instanceof ServerPlayerEntity p) hit(p, target);
            // a Comet Bot's hit counts for its owner: you and your bots can team up
            else if (src.getAttacker() instanceof dev.chaossuper.robot.CometBotEntity bot && bot.ownerPlayer() instanceof ServerPlayerEntity o) botHit(o, target);
        });
        Sovereign.init();
        Wardens.init();
    }

    private static void tick(MinecraftServer s) {
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            float was = FALL.getOrDefault(p.getUuid(), 0f);
            FALL.put(p.getUuid(), p.fallDistance);
            if (was >= 12 && p.isOnGround() && !p.isSpectator() && (dev.chaossuper.power.SuperForms.isActive(p) || p.isSneaking())) landing(p, was);
        }
        if (s.getTicks() % 40 == 0) COMBOS.entrySet().removeIf(e -> s.getTicks() - e.getValue().last > 60);
    }

    /** Hit the ground hard (Super, or sneaking as you land): a shockwave and a cinematic thud. */
    private static void landing(ServerPlayerEntity p, float fell) {
        ServerWorld w = p.getServerWorld();
        double r = Math.min(8, 3 + fell / 6);
        for (int k = 0; k < 40; k++) {
            double a = k * Math.PI * 2 / 40;
            w.spawnParticles(ParticleTypes.CLOUD, p.getX() + Math.cos(a) * r * 0.5, p.getY() + 0.1, p.getZ() + Math.sin(a) * r * 0.5, 1,
                Math.cos(a) * 0.2, 0, Math.sin(a) * 0.2, 0.4);
        }
        w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.2, p.getZ(), 3, 0.6, 0.1, 0.6, 0);
        // a crater of the ground you hit, thrown up in a ring, and a shockwave rolling out
        var ground = w.getBlockState(p.getBlockPos().down());
        if (!ground.isAir()) for (int k = 0; k < 48; k++) {
            double a = k * Math.PI * 2 / 48;
            w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, ground), p.getX() + Math.cos(a) * 1.2,
                p.getY() + 0.1, p.getZ() + Math.sin(a) * 1.2, 2, 0.1, 0.3, 0.1, 0.4);
        }
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI * 2 / 24;
            w.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(a) * r * 0.8, p.getY() + 0.3, p.getZ() + Math.sin(a) * r * 0.8, 1, 0, 0, 0, 0);
        }
        w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.7f, 0.7f);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.6f, 0.5f);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(r), e -> e != p && e.isAlive())) {
            Vec3d d = e.getPos().subtract(p.getPos()).normalize();
            e.takeKnockback(1.2, -d.x, -d.z);
            if (e instanceof Monster) e.damage(w.getDamageSources().playerAttack(p), 4 + fell / 4);
        }
        p.fallDistance = 0;
        broadcast(p, LANDING, "", "", 0xFFFFFF, p.getPos());
    }

    private static boolean busy;

    /** A bot's hit: counts as a second hitter alongside its owner (keyed so it doesn't merge with the owner's own hits). */
    private static void botHit(ServerPlayerEntity owner, LivingEntity target) {
        if (busy) return;
        int now = owner.getServer().getTicks();
        Combo c = COMBOS.computeIfAbsent(target.getUuid(), k -> new Combo());
        c.hitters.put(new UUID(owner.getUuid().getMostSignificantBits(), ~owner.getUuid().getLeastSignificantBits()), now);
        c.last = now;
    }

    private static void hit(ServerPlayerEntity p, LivingEntity target) {
        if (busy) return;
        int now = p.getServer().getTicks();
        Combo c = COMBOS.computeIfAbsent(target.getUuid(), k -> new Combo());
        c.hitters.put(p.getUuid(), now);
        c.hitters.values().removeIf(t -> now - t > 60);
        c.last = now;
        if (c.hitters.size() < 2) { c.count = 0; return; }
        c.count++;
        var team = c.hitters.keySet().stream().map(p.getServer().getPlayerManager()::getPlayer).filter(x -> x != null).distinct().toList();
        if (team.isEmpty()) team = java.util.List.of(p);
        if (c.count >= 6) {
            c.count = 0;
            finisher(team, target);
            return;
        }
        for (ServerPlayerEntity m : team)
            m.sendMessage(net.minecraft.text.Text.literal("TEAM-UP x" + c.count).formatted(net.minecraft.util.Formatting.GOLD, net.minecraft.util.Formatting.BOLD), true);
    }

    /** Six team hits: every member's light converges on the target and it all goes off at once. */
    private static void finisher(java.util.List<ServerPlayerEntity> team, LivingEntity target) {
        ServerWorld w = (ServerWorld) target.getWorld();
        Vec3d at = target.getPos().add(0, target.getHeight() / 2, 0);
        for (ServerPlayerEntity m : team) {
            Vec3d from = m.getEyePos();
            for (int i = 0; i <= 20; i++) {
                Vec3d q = from.lerp(at, i / 20.0);
                w.spawnParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
        }
        w.spawnParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, 60, 0.3, 0.3, 0.3, 0.4);
        w.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, SoundCategory.PLAYERS, 1.5f, 0.8f);
        w.playSound(null, target.getBlockPos(), SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.PLAYERS, 0.8f, 1.4f);
        float dmg = 8 + team.size() * 6;
        var src = w.getDamageSources().playerAttack(team.get(0));
        busy = true;
        try {
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, target.getBoundingBox().expand(3), e -> !(e instanceof PlayerEntity) && e.isAlive())) {
                e.timeUntilRegen = 0;
                e.damage(src, e == target ? dmg : dmg / 2);
            }
        } finally {
            busy = false;
        }
        String names = String.join(" + ", team.stream().map(x -> x.getGameProfile().getName()).toList());
        for (ServerPlayerEntity m : team) broadcast(m, FINISHER, "TEAM FINISHER!", names, 0xFFC830, target.getPos());
        // shockwave rings rolling out from the target
        for (int ring = 1; ring <= 3; ring++) for (int k = 0; k < 32; k++) {
            double a = k * Math.PI * 2 / 32, rr = ring * 1.6;
            w.spawnParticles(ParticleTypes.SONIC_BOOM, at.x + Math.cos(a) * rr, at.y - 0.4, at.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
        }
    }
}
