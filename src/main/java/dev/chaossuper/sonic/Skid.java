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

    /** Flags: skidding, skydiving, and (a setting, not a state) "my spin dash is a peel out". */
    public static final int SKIDDING = 1, SKYDIVING = 2, PEEL_OUT = 4, WALL_LEFT = 8, WALL_RIGHT = 16, WALL_JUMP = 32;

    /** C2S: what the sender's body is doing now (flags: 1 skidding, 2 skydiving). */
    public record SkidPayload(int flags) implements CustomPayload {
        public static final Id<SkidPayload> ID = new Id<>(ChaosSuper.id("skid"));
        public static final PacketCodec<RegistryByteBuf, SkidPayload> CODEC = PacketCodec.of((p, b) -> b.writeByte(p.flags()),
            b -> new SkidPayload(b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: this player's body flags changed. */
    public record SkidStatePayload(int entityId, int flags) implements CustomPayload {
        public static final Id<SkidStatePayload> ID = new Id<>(ChaosSuper.id("skid_state"));
        public static final PacketCodec<RegistryByteBuf, SkidStatePayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId()); b.writeByte(p.flags()); },
            b -> new SkidStatePayload(b.readVarInt(), b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final java.util.Map<java.util.UUID, Integer> FLAGS = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Double> LAST_Y = new java.util.HashMap<>();

    /**
     * A skydiver's fall counts by how fast they're falling, not how far: the fall distance (what fall damage is worked
     * out from) is capped by their current speed. Arched out flat (about 1.3 blocks a tick) you land with a few hearts
     * of damage at most; at a normal fall it's about half; a full-speed dive still hits hard.
     */
    private static void tick(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Double last = LAST_Y.put(p.getUuid(), p.getY());
            int flags = FLAGS.getOrDefault(p.getUuid(), 0);
            // running along a wall isn't falling
            if ((flags & (WALL_LEFT | WALL_RIGHT)) != 0) p.fallDistance = 0;
            if ((flags & SKYDIVING) == 0 || last == null) continue;
            double speed = Math.max(0, last - p.getY());
            float cap = (float) (3 + 25 * Math.pow(Math.min(speed, 3.2) / 3.0, 2));
            if (p.fallDistance > cap) p.fallDistance = cap;
        }
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Skid::tick);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, sv) -> {
            FLAGS.remove(h.player.getUuid());
            LAST_Y.remove(h.player.getUuid());
        });
        PayloadTypeRegistry.playC2S().register(SkidPayload.ID, SkidPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SkidStatePayload.ID, SkidStatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkidPayload.ID, (msg, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            FLAGS.put(p.getUuid(), msg.flags());
            // a wall jump starts the fall over (fall damage is worked out here, on the server)
            if ((msg.flags() & (WALL_JUMP | WALL_LEFT | WALL_RIGHT)) != 0) p.fallDistance = 0;
            SkidStatePayload out = new SkidStatePayload(p.getId(), msg.flags());
            for (ServerPlayerEntity o : PlayerLookup.tracking(p)) {
                if (o != p && ServerPlayNetworking.canSend(o, SkidStatePayload.ID)) ServerPlayNetworking.send(o, out);
            }
        });
    }
}
