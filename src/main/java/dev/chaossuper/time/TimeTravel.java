package dev.chaossuper.time;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.GemInventory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

/**
 * Time travel with the seven Time Stones: the form wheel's Past / Present / Future buttons jump you to the same spot
 * in another time. The Past and the Future grow from the overworld's own seed, so the land is the land you know: the
 * Past before anything was built, the Future long after everyone's gone (see {@link FutureWorld}).
 */
public final class TimeTravel {
    private TimeTravel() {}

    public static final RegistryKey<World> PAST = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("past"));
    public static final RegistryKey<World> FUTURE = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("future"));
    public static final int PRESENT_ERA = 0, PAST_ERA = 1, FUTURE_ERA = 2;
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    /** C2S: jump to an era (0 present, 1 past, 2 future). */
    public record TimeJumpPayload(int era) implements CustomPayload {
        public static final Id<TimeJumpPayload> ID = new Id<>(ChaosSuper.id("time_jump"));
        public static final PacketCodec<RegistryByteBuf, TimeJumpPayload> CODEC = PacketCodec.of((p, b) -> b.writeVarInt(p.era()),
            b -> new TimeJumpPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static boolean isTimeWorld(RegistryKey<World> k) {
        return k == World.OVERWORLD || k == PAST || k == FUTURE;
    }

    public static void jump(ServerPlayerEntity p, int era) {
        RegistryKey<World> to = era == PAST_ERA ? PAST : era == FUTURE_ERA ? FUTURE : World.OVERWORLD;
        RegistryKey<World> from = p.getServerWorld().getRegistryKey();
        if (from == to) return;
        if (!isTimeWorld(from)) {
            p.sendMessage(Text.translatable("message.chaossuper.time.wrong_world").formatted(Formatting.RED), true);
            return;
        }
        if (GemInventory.of(p).time.isEmpty() && !p.isCreative()) {
            p.sendMessage(Text.translatable("message.chaossuper.time.need_stones").formatted(Formatting.RED), true);
            return;
        }
        int now = p.getServer().getTicks();
        Integer ready = COOLDOWN.get(p.getUuid());
        if (ready != null && now < ready) return;
        COOLDOWN.put(p.getUuid(), now + 100);
        ServerWorld dest = p.getServer().getWorld(to);
        if (dest == null) return;
        ServerWorld src = p.getServerWorld();
        Vec3d at = p.getPos();
        src.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 60, 0.4, 0.9, 0.4, 0.15);
        src.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.4f, 1.8f);
        // the same spot, on the ground of that time (loading the chunk there lets the Future age it first)
        int x = MathHelper.floor(at.x), z = MathHelper.floor(at.z);
        var landing = dest.getChunk(x >> 4, z >> 4);
        // age the landing spot now (it's fully loaded at this point), so you don't land in a tree that's about to go
        if (to == FUTURE) FutureWorld.process(dest, landing);
        int y = Math.max(dest.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), dest.getBottomY() + 1);
        Vec3d land = new Vec3d(x + 0.5, y, z + 0.5);
        p.teleportTo(new TeleportTarget(dest, land, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.removeAttached(SPENT);
        p.fallDistance = 0;
        dest.spawnParticles(ParticleTypes.END_ROD, land.x, land.y + 1, land.z, 60, 0.4, 0.9, 0.4, 0.15);
        dest.playSound(null, land.x, land.y, land.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.6f);
        p.sendMessage(Text.translatable("message.chaossuper.time.arrived." + (era == PAST_ERA ? "past" : era == FUTURE_ERA ? "future" : "present"))
            .formatted(Formatting.AQUA), true);
        if (to == FUTURE) FutureWorld.onEnter(dest, p);
    }

    /** Ticks spent in the Past or Future this trip. */
    public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Integer> SPENT = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry
        .<Integer>builder().persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("time_spent"));

    /**
     * How long you can stay in another time: 3 minutes per Time Stone you carry, with no limit at all once you have
     * all seven (or in creative). -1 = no limit.
     */
    public static int limitTicks(ServerPlayerEntity p) {
        int stones = GemInventory.of(p).time.size();
        if (stones >= 7 || p.isCreative()) return -1;
        return Math.max(1, stones) * 3 * 1200;
    }

    /** Away from the Present without all seven stones: the clock runs, and when it's out you're pulled home. */
    private static void tick(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            RegistryKey<World> k = p.getServerWorld().getRegistryKey();
            if (k != PAST && k != FUTURE) {
                if (p.hasAttached(SPENT)) p.removeAttached(SPENT);
                continue;
            }
            int limit = limitTicks(p);
            if (limit < 0) continue;
            int spent = p.getAttachedOrElse(SPENT, 0) + 20;
            p.setAttached(SPENT, spent);
            int left = Math.max(0, (limit - spent) / 20);
            p.sendMessage(Text.translatable("message.chaossuper.time.left", String.format("%d:%02d", left / 60, left % 60))
                .formatted(left <= 30 ? Formatting.RED : Formatting.GOLD), true);
            if (spent >= limit) {
                COOLDOWN.remove(p.getUuid());
                p.sendMessage(Text.translatable("message.chaossuper.time.pulled_back").formatted(Formatting.RED), false);
                pullBack(p);
            }
        }
    }

    /** Back to the Present at the same spot (no stones needed: the timeline won't let you stay). */
    private static void pullBack(ServerPlayerEntity p) {
        ServerWorld dest = p.getServer().getOverworld();
        int x = MathHelper.floor(p.getX()), z = MathHelper.floor(p.getZ());
        dest.getChunk(x >> 4, z >> 4);
        int y = Math.max(dest.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), dest.getBottomY() + 1);
        Vec3d land = new Vec3d(x + 0.5, y, z + 0.5);
        p.teleportTo(new TeleportTarget(dest, land, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.fallDistance = 0;
        p.removeAttached(SPENT);
        dest.spawnParticles(ParticleTypes.REVERSE_PORTAL, land.x, land.y + 1, land.z, 60, 0.4, 0.9, 0.4, 0.15);
        dest.playSound(null, land.x, land.y, land.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.5f);
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TimeTravel::tick);
        PayloadTypeRegistry.playC2S().register(TimeJumpPayload.ID, TimeJumpPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TimeJumpPayload.ID, (msg, ctx) -> jump(ctx.player(), msg.era()));
        FutureWorld.init();
    }
}
