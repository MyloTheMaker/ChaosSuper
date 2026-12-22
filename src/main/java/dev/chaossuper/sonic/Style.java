package dev.chaossuper.sonic;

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
 * A player's personal Sonic style, shown to everyone: their aura colour (instead of the form's own), a speed trail
 * (style and colour), a name for their Super form, a spin-ball colour and a victory pose.
 * Set from the Style screen in the Chaos menu.
 */
public final class Style {
    private Style() {}

    public static final String[] TRAILS = {"off", "classic streak", "rainbow", "sparkles", "flames", "lightning", "rings", "afterimages"};
    public static final String[] POSES = {"none", "finger wag", "thumbs up", "arms crossed", "spin", "flex"};

    /** aura/trailColor/spinColor: 0xRRGGBB, or -1 = the form's own colour. */
    public record Data(int aura, int trail, int trailColor, String formName, int spinColor, int pose) {
        public static final Data DEFAULT = new Data(-1, 1, -1, "", -1, 1);

        NbtCompound toNbt() {
            NbtCompound n = new NbtCompound();
            n.putInt("Aura", aura); n.putInt("Trail", trail); n.putInt("TrailColor", trailColor);
            n.putString("Name", formName); n.putInt("Spin", spinColor); n.putInt("Pose", pose);
            return n;
        }

        static Data fromNbt(NbtCompound n) {
            return new Data(n.getInt("Aura"), n.getInt("Trail"), n.getInt("TrailColor"), n.getString("Name"), n.getInt("Spin"), n.getInt("Pose")).clean();
        }

        public Data clean() {
            String name = formName == null ? "" : formName.replaceAll("[\\p{Cntrl}§]", "").trim();
            if (name.length() > 32) name = name.substring(0, 32);
            return new Data(Math.max(-1, Math.min(0xFFFFFF, aura)), Math.floorMod(trail, TRAILS.length), Math.max(-1, Math.min(0xFFFFFF, trailColor)),
                name, Math.max(-1, Math.min(0xFFFFFF, spinColor)), Math.floorMod(pose, POSES.length));
        }

        static final PacketCodec<RegistryByteBuf, Data> CODEC = PacketCodec.of((d, b) -> {
            b.writeInt(d.aura); b.writeVarInt(d.trail); b.writeInt(d.trailColor); b.writeString(d.formName, 64); b.writeInt(d.spinColor); b.writeVarInt(d.pose);
        }, b -> new Data(b.readInt(), b.readVarInt(), b.readInt(), b.readString(64), b.readInt(), b.readVarInt()));
    }

    public static final AttachmentType<NbtCompound> STYLE = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("style"));

    /** Client to server: "this is my style now". */
    public record SetPayload(Data data) implements CustomPayload {
        public static final Id<SetPayload> ID = new Id<>(ChaosSuper.id("style_set"));
        public static final PacketCodec<RegistryByteBuf, SetPayload> CODEC = Data.CODEC.xmap(SetPayload::new, SetPayload::data);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to everyone: a player's style. */
    public record SyncPayload(int entityId, Data data) implements CustomPayload {
        public static final Id<SyncPayload> ID = new Id<>(ChaosSuper.id("style_sync"));
        public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId); Data.CODEC.encode(b, p.data); }, b -> new SyncPayload(b.readVarInt(), Data.CODEC.decode(b)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to one player: do your victory pose now (or tell others to show it). */
    public record PosePayload(int entityId) implements CustomPayload {
        public static final Id<PosePayload> ID = new Id<>(ChaosSuper.id("style_pose"));
        public static final PacketCodec<RegistryByteBuf, PosePayload> CODEC = PacketCodec.of((p, b) -> b.writeVarInt(p.entityId), b -> new PosePayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static Data of(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(STYLE);
        return n == null ? Data.DEFAULT : Data.fromNbt(n);
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SetPayload.ID, SetPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PosePayload.ID, PosePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            Data d = pl.data().clean();
            p.setAttached(STYLE, d.toNbt());
            broadcast(p);
        }));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            broadcast(h.player);
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList())
                if (o != h.player && ServerPlayNetworking.canSend(h.player, SyncPayload.ID)) ServerPlayNetworking.send(h.player, new SyncPayload(o.getId(), of(o)));
        }));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> broadcast(n));
    }

    public static void broadcast(ServerPlayerEntity p) {
        SyncPayload pl = new SyncPayload(p.getId(), of(p));
        for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList())
            if (ServerPlayNetworking.canSend(o, SyncPayload.ID)) ServerPlayNetworking.send(o, pl);
    }

    /** Everyone nearby sees this player strike their victory pose. */
    public static void victory(ServerPlayerEntity p) {
        if (of(p).pose() == 0) return;
        PosePayload pl = new PosePayload(p.getId());
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers())
            if (o.squaredDistanceTo(p) < 96 * 96 && ServerPlayNetworking.canSend(o, PosePayload.ID)) ServerPlayNetworking.send(o, pl);
    }
}
