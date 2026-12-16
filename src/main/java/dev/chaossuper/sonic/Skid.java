package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Skidding is worked out on the skidder's own client (where the movement happens); this passes "I'm skidding / I've
 * stopped" on to everyone who can see them, so they see the skid pose and the dust too.
 */
public final class Skid {
    private Skid() {}

    /** C2S: the sender started (true) or stopped (false) skidding. */
    public record SkidPayload(boolean skidding) implements CustomPayload {
        public static final Id<SkidPayload> ID = new Id<>(ChaosSuper.id("skid"));
        public static final PacketCodec<RegistryByteBuf, SkidPayload> CODEC = PacketCodec.of((p, b) -> b.writeBoolean(p.skidding()),
            b -> new SkidPayload(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: this player started or stopped skidding. */
    public record SkidStatePayload(int entityId, boolean skidding) implements CustomPayload {
        public static final Id<SkidStatePayload> ID = new Id<>(ChaosSuper.id("skid_state"));
        public static final PacketCodec<RegistryByteBuf, SkidStatePayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId()); b.writeBoolean(p.skidding()); },
            b -> new SkidStatePayload(b.readVarInt(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SkidPayload.ID, SkidPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SkidStatePayload.ID, SkidStatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkidPayload.ID, (msg, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            SkidStatePayload out = new SkidStatePayload(p.getId(), msg.skidding());
            for (ServerPlayerEntity o : PlayerLookup.tracking(p)) {
                if (o != p && ServerPlayNetworking.canSend(o, SkidStatePayload.ID)) ServerPlayNetworking.send(o, out);
            }
        });
    }
}
