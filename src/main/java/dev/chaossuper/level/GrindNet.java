package dev.chaossuper.level;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Who is grinding (and how they're leaning), so everyone sees the pose and nobody takes fall damage on a rail. */
public final class GrindNet {
    private GrindNet() {}

    public static final byte NONE = 0, GRIND = 1, HOP_LEFT = 2, HOP_RIGHT = 3, LOOP = 4;

    public record GrindPayload(byte mode, byte roll) implements CustomPayload {
        public static final Id<GrindPayload> ID = new Id<>(ChaosSuper.id("grind"));
        public static final PacketCodec<RegistryByteBuf, GrindPayload> CODEC = PacketCodec.of((g, b) -> { b.writeByte(g.mode); b.writeByte(g.roll); },
            b -> new GrindPayload(b.readByte(), b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record StatePayload(int id, byte mode, byte roll) implements CustomPayload {
        public static final Id<StatePayload> ID = new Id<>(ChaosSuper.id("grind_state"));
        public static final PacketCodec<RegistryByteBuf, StatePayload> CODEC = PacketCodec.of((g, b) -> { b.writeVarInt(g.id); b.writeByte(g.mode); b.writeByte(g.roll); },
            b -> new StatePayload(b.readVarInt(), b.readByte(), b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Map<UUID, Byte> GRINDING = new HashMap<>();

    public static void init() {
        PayloadTypeRegistry.playC2S().register(GrindPayload.ID, GrindPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StatePayload.ID, StatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GrindPayload.ID, (p, ctx) -> {
            ServerPlayerEntity sp = ctx.player();
            if (p.mode() == NONE) GRINDING.remove(sp.getUuid()); else GRINDING.put(sp.getUuid(), p.mode());
            sp.fallDistance = 0;
            StatePayload out = new StatePayload(sp.getId(), p.mode(), p.roll());
            for (ServerPlayerEntity o : PlayerLookup.tracking(sp)) if (o != sp) ServerPlayNetworking.send(o, out);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (GRINDING.isEmpty()) return;
            for (UUID id : GRINDING.keySet()) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                if (p != null) p.fallDistance = 0;
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> GRINDING.remove(h.player.getUuid()));
    }
}
