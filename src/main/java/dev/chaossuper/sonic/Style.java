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

    /** An animation choice meaning "my own custom animation for this slot" (sent separately, see AnimPayload). */
    public static final int CUSTOM = 99;
    public static final String[] SLOTS = {"transform", "homing", "fly", "run", "revert", "victory"};

    private static int pick(int v, int n) { return v == CUSTOM ? CUSTOM : Math.floorMod(v, n); }

    public static final String[] TRAILS = {"off", "classic streak", "rainbow", "sparkles", "flames", "lightning", "rings", "afterimages", "custom"};
    public static final String[] POSES = {"none", "finger wag", "thumbs up", "arms crossed", "spin", "flex", "salute", "peace sign", "point ahead", "wave"};
    public static final String[] TRANSFORM_ANIMS = {"curl and burst", "power-up roar", "calm rise", "spin up", "point to the sky", "meditate"};
    public static final String[] HOMING_ANIMS = {"spin ball", "flying kick", "dive punch", "axe kick", "drill"};
    public static final String[] FLY_ANIMS = {"one arm forward", "both arms forward", "arms back", "relaxed", "dive bomb", "swimming"};
    public static final String[] RUN_ANIMS = {"arms out lean", "arms back", "pumping arms", "normal", "skating", "hands behind head"};
    public static final String[] REVERT_ANIMS = {"tired slump", "shrug", "dust off", "none", "drop to a knee", "wave goodbye"};

    /** aura/trailColor/spinColor: 0xRRGGBB, or -1 = the form's own colour. */
    public record Data(int aura, int trail, int trailColor, String formName, int spinColor, int pose,
                       int transformAnim, int homingAnim, int flyAnim, int runAnim, int revertAnim, int extra, String trailSpec) {
        public static final int CUSTOM_TRAIL = 8;
        /** Little extras, 4 bits each: trail length, aura size, footsteps, idle sparkles, aura pulse. */
        public static final int TRAIL_LEN = 0, AURA_SIZE = 1, FOOTSTEPS = 2, SPARKLES = 3, PULSE = 4, BURST = 5, HOVER = 6, SPARKLE_COLOR = 7;
        public static final int EXTRA_DEFAULT = 1 | 2 << 4 | 0 << 8 | 0 << 12 | 1 << 16;
        public static final Data DEFAULT = new Data(-1, 1, -1, "", -1, 1, 0, 0, 0, 0, 0, EXTRA_DEFAULT, "");

        public int opt(int k) {
            return (extra >> (k * 4)) & 15;
        }

        public Data withOpt(int k, int v) {
            int e = (extra & ~(15 << (k * 4))) | ((v & 15) << (k * 4));
            return new Data(aura, trail, trailColor, formName, spinColor, pose, transformAnim, homingAnim, flyAnim, runAnim, revertAnim, e, trailSpec);
        }

        public Data with(int field, int v) {
            return new Data(field == 0 ? v : aura, field == 1 ? v : trail, field == 2 ? v : trailColor, formName, spinColor, field == 5 ? v : pose,
                field == 6 ? v : transformAnim, field == 7 ? v : homingAnim, field == 8 ? v : flyAnim, field == 9 ? v : runAnim, field == 10 ? v : revertAnim, extra, trailSpec);
        }

        public Data named(String n) {
            return new Data(aura, trail, trailColor, n, spinColor, pose, transformAnim, homingAnim, flyAnim, runAnim, revertAnim, extra, trailSpec);
        }

        public Data withTrailSpec(String spec) {
            return new Data(aura, trail, trailColor, formName, spinColor, pose, transformAnim, homingAnim, flyAnim, runAnim, revertAnim, extra, spec);
        }

        NbtCompound toNbt() {
            NbtCompound n = new NbtCompound();
            n.putInt("Aura", aura); n.putInt("Trail", trail); n.putInt("TrailColor", trailColor);
            n.putString("Name", formName); n.putInt("Spin", spinColor); n.putInt("Pose", pose);
            n.putInt("TransformAnim", transformAnim); n.putInt("HomingAnim", homingAnim); n.putInt("FlyAnim", flyAnim);
            n.putInt("RunAnim", runAnim); n.putInt("RevertAnim", revertAnim); n.putInt("Extra", extra); n.putString("TrailSpec", trailSpec == null ? "" : trailSpec);
            return n;
        }

        static Data fromNbt(NbtCompound n) {
            return new Data(n.getInt("Aura"), n.getInt("Trail"), n.getInt("TrailColor"), n.getString("Name"), n.getInt("Spin"), n.getInt("Pose"),
                n.getInt("TransformAnim"), n.getInt("HomingAnim"), n.getInt("FlyAnim"), n.getInt("RunAnim"), n.getInt("RevertAnim"),
                n.contains("Extra") ? n.getInt("Extra") : EXTRA_DEFAULT, n.getString("TrailSpec")).clean();
        }

        public Data clean() {
            String name = formName == null ? "" : formName.replaceAll("[\\p{Cntrl}§]", "").trim();
            if (name.length() > 32) name = name.substring(0, 32);
            return new Data(Math.max(-1, Math.min(0xFFFFFF, aura)), Math.floorMod(trail, TRAILS.length), Math.max(-1, Math.min(0xFFFFFF, trailColor)),
                name, Math.max(-1, Math.min(0xFFFFFF, spinColor)), pick(pose, POSES.length),
                pick(transformAnim, TRANSFORM_ANIMS.length), pick(homingAnim, HOMING_ANIMS.length), pick(flyAnim, FLY_ANIMS.length),
                pick(runAnim, RUN_ANIMS.length), pick(revertAnim, REVERT_ANIMS.length), extra,
                trailSpec == null || trailSpec.length() > 160 ? "" : TrailSpec.parse(trailSpec).toString());
        }

        static final PacketCodec<RegistryByteBuf, Data> CODEC = PacketCodec.of((d, b) -> {
            b.writeInt(d.aura); b.writeVarInt(d.trail); b.writeInt(d.trailColor); b.writeString(d.formName, 64); b.writeInt(d.spinColor); b.writeVarInt(d.pose);
            b.writeVarInt(d.transformAnim); b.writeVarInt(d.homingAnim); b.writeVarInt(d.flyAnim); b.writeVarInt(d.runAnim); b.writeVarInt(d.revertAnim); b.writeVarInt(d.extra); b.writeString(d.trailSpec == null ? "" : d.trailSpec, 200);
        }, b -> new Data(b.readInt(), b.readVarInt(), b.readInt(), b.readString(64), b.readInt(), b.readVarInt(),
            b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readString(200)));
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

    /** A custom animation for one slot (JSON, Bedrock-style, at most 24 KB). Client to server, and server to everyone. */
    public record AnimPayload(int entityId, String slot, String json) implements CustomPayload {
        public static final Id<AnimPayload> ID = new Id<>(ChaosSuper.id("style_anim"));
        public static final PacketCodec<RegistryByteBuf, AnimPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId); b.writeString(p.slot, 32); b.writeString(p.json, 24576); },
            b -> new AnimPayload(b.readVarInt(), b.readString(32), b.readString(24576)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Play (or stop) one of a player's custom animation slots now: client to server, and server to everyone near. */
    public record PlayAnimPayload(int entityId, String slot, boolean on, boolean hold) implements CustomPayload {
        public static final Id<PlayAnimPayload> ID = new Id<>(ChaosSuper.id("play_anim"));
        public static final PacketCodec<RegistryByteBuf, PlayAnimPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId); b.writeString(p.slot, 32); b.writeBoolean(p.on); b.writeBoolean(p.hold); },
            b -> new PlayAnimPayload(b.readVarInt(), b.readString(32), b.readBoolean(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static boolean validSlot(String s) {
        return s.matches("[a-z0-9_]{1,32}");
    }

    /** Each player's uploaded custom animations: slot -> JSON. */
    public static final AttachmentType<NbtCompound> ANIMS = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("style_anims"));

    private static void sendAnims(ServerPlayerEntity of, ServerPlayerEntity to) {
        NbtCompound n = of.getAttached(ANIMS);
        if (n == null || !ServerPlayNetworking.canSend(to, AnimPayload.ID)) return;
        for (String k : n.getKeys()) ServerPlayNetworking.send(to, new AnimPayload(of.getId(), k, n.getString(k)));
    }

    public static Data of(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(STYLE);
        return n == null ? Data.DEFAULT : Data.fromNbt(n);
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SetPayload.ID, SetPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PosePayload.ID, PosePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(AnimPayload.ID, AnimPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AnimPayload.ID, AnimPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PlayAnimPayload.ID, PlayAnimPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayAnimPayload.ID, PlayAnimPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PlayAnimPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (!validSlot(pl.slot())) return;
            PlayAnimPayload out = new PlayAnimPayload(p.getId(), pl.slot(), pl.on(), pl.hold());
            for (ServerPlayerEntity o : p.getServerWorld().getPlayers(o -> o != p && o.squaredDistanceTo(p) < 128 * 128))
                if (ServerPlayNetworking.canSend(o, PlayAnimPayload.ID)) ServerPlayNetworking.send(o, out);
        }));
        ServerPlayNetworking.registerGlobalReceiver(AnimPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (!validSlot(pl.slot()) || pl.json().length() > 24576) return;
            NbtCompound n = p.getAttached(ANIMS);
            n = n == null ? new NbtCompound() : n.copy();
            // at most 80 slots and 512 KB of animations per player
            if (!pl.json().isEmpty() && !n.contains(pl.slot()) && n.getKeys().size() >= 80) return;
            int total = 0;
            for (String k : n.getKeys()) if (!k.equals(pl.slot())) total += n.getString(k).length();
            if (total + pl.json().length() > 512 * 1024) return;
            if (pl.json().isEmpty()) n.remove(pl.slot()); else n.putString(pl.slot(), pl.json());
            p.setAttached(ANIMS, n);
            AnimPayload out = new AnimPayload(p.getId(), pl.slot(), pl.json());
            for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList())
                if (o != p && ServerPlayNetworking.canSend(o, AnimPayload.ID)) ServerPlayNetworking.send(o, out);
        }));
        ServerPlayNetworking.registerGlobalReceiver(SetPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            Data d = pl.data().clean();
            p.setAttached(STYLE, d.toNbt());
            broadcast(p);
        }));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            broadcast(h.player);
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o != h.player && ServerPlayNetworking.canSend(h.player, SyncPayload.ID)) ServerPlayNetworking.send(h.player, new SyncPayload(o.getId(), of(o)));
                if (o != h.player) { sendAnims(o, h.player); sendAnims(h.player, o); }
            }
            sendAnims(h.player, h.player); // your own custom animations, back after a restart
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
