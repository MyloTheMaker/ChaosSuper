package dev.chaossuper.exo;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Custom suit textures: a player-skin-format (64x64) picture drawn over your body while suited, instead of the
 * standard plating. Built-in designs ("builtin:spartan", "builtin:cyber_mech") or your own PNG, imported at the Suit
 * Station and shared with everyone.
 */
public final class SuitSkins {
    private SuitSkins() {}

    public static final int MAX_PNG = 32 * 1024;

    /** {id, png} (png empty for built-ins; id empty = the standard plating). */
    public static final AttachmentType<NbtCompound> SKIN = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("suit_skin"));

    public record SkinPayload(int entityId, String id, byte[] png) implements CustomPayload {
        public static final Id<SkinPayload> ID = new Id<>(ChaosSuper.id("suit_skin"));
        public static final PacketCodec<RegistryByteBuf, SkinPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.entityId); b.writeString(v.id, 80); b.writeByteArray(v.png); },
            b -> new SkinPayload(b.readVarInt(), b.readString(80), b.readByteArray(MAX_PNG)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** A 64x64 PNG? (Checks the header, without decoding it.) */
    static boolean valid(byte[] png) {
        if (png.length < 24 || png.length > MAX_PNG) return false;
        if ((png[0] & 255) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return false;
        int w = (png[16] & 255) << 24 | (png[17] & 255) << 16 | (png[18] & 255) << 8 | (png[19] & 255);
        int h = (png[20] & 255) << 24 | (png[21] & 255) << 16 | (png[22] & 255) << 8 | (png[23] & 255);
        return w == 64 && h == 64;
    }

    private static SkinPayload of(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(SKIN);
        return new SkinPayload(p.getId(), n == null ? "" : n.getString("id"), n == null ? new byte[0] : n.getByteArray("png"));
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SkinPayload.ID, SkinPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SkinPayload.ID, SkinPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkinPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            String id = pl.id();
            if (id.isEmpty() || id.startsWith("builtin:")) {
                if (id.isEmpty()) p.removeAttached(SKIN);
                else { NbtCompound n = new NbtCompound(); n.putString("id", id); p.setAttached(SKIN, n); }
            } else {
                if (!id.startsWith("custom:") || !valid(pl.png())) return;
                NbtCompound n = new NbtCompound();
                n.putString("id", id);
                n.putByteArray("png", pl.png());
                p.setAttached(SKIN, n);
            }
            SkinPayload out = of(p);
            for (ServerPlayerEntity o : ctx.server().getPlayerManager().getPlayerList())
                if (ServerPlayNetworking.canSend(o, SkinPayload.ID)) ServerPlayNetworking.send(o, out);
        }));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            ServerPlayerEntity me = h.player;
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o.getAttached(SKIN) != null && ServerPlayNetworking.canSend(me, SkinPayload.ID)) ServerPlayNetworking.send(me, of(o));
                if (o != me && me.getAttached(SKIN) != null && ServerPlayNetworking.canSend(o, SkinPayload.ID)) ServerPlayNetworking.send(o, of(me));
            }
        }));
    }
}
