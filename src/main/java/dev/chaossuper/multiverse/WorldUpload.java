package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Importing a world from an admin's own computer: their game sends the world's land files (region, entities, poi)
 * to the server in small pieces; the server stages them, then copies them into a free universe slot like any import.
 * Admins only (permission level 2), one upload per player at a time, up to 2 GB.
 */
public final class WorldUpload {
    private WorldUpload() {}

    public static final int PIECE = 30_000;
    public static final long MAX_TOTAL = 2L << 30;
    private static final Pattern FILE = Pattern.compile("r\\.-?\\d+\\.-?\\d+\\.mca");
    private static final Set<String> SUBS = Set.of("region", "entities", "poi");
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ChaosSuper world upload");
        t.setDaemon(true);
        return t;
    });

    private record Upload(int slot, Path dir, String name, String label, long total, long[] got) {}
    private static final Map<UUID, Upload> ACTIVE = new HashMap<>();

    public record StartPayload(String name, String label, long total) implements CustomPayload {
        public static final Id<StartPayload> ID = new Id<>(ChaosSuper.id("upload_start"));
        public static final PacketCodec<RegistryByteBuf, StartPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeString(v.name, 64); b.writeString(v.label, 128); b.writeLong(v.total); },
            b -> new StartPayload(b.readString(64), b.readString(128), b.readLong()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record PiecePayload(String sub, String file, long offset, byte[] data) implements CustomPayload {
        public static final Id<PiecePayload> ID = new Id<>(ChaosSuper.id("upload_piece"));
        public static final PacketCodec<RegistryByteBuf, PiecePayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeString(v.sub, 16); b.writeString(v.file, 40); b.writeLong(v.offset); b.writeByteArray(v.data); },
            b -> new PiecePayload(b.readString(16), b.readString(40), b.readLong(), b.readByteArray(PIECE)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** done = false: cancel. */
    public record EndPayload(boolean done) implements CustomPayload {
        public static final Id<EndPayload> ID = new Id<>(ChaosSuper.id("upload_end"));
        public static final PacketCodec<RegistryByteBuf, EndPayload> CODEC = PacketCodec.of((v, b) -> b.writeBoolean(v.done), b -> new EndPayload(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to the uploader: go ahead (ok) or not, with a message. */
    public record ReplyPayload(boolean ok, String message) implements CustomPayload {
        public static final Id<ReplyPayload> ID = new Id<>(ChaosSuper.id("upload_reply"));
        public static final PacketCodec<RegistryByteBuf, ReplyPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeBoolean(v.ok); b.writeString(v.message); }, b -> new ReplyPayload(b.readBoolean(), b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static void reply(ServerPlayerEntity p, boolean ok, String msg) {
        if (ServerPlayNetworking.canSend(p, ReplyPayload.ID)) ServerPlayNetworking.send(p, new ReplyPayload(ok, msg));
        else p.sendMessage(Text.literal(msg));
    }

    private static void cancel(UUID who) {
        Upload u = ACTIVE.remove(who);
        if (u == null) return;
        Universes.unreserve(u.slot());
        IO.execute(() -> delete(u.dir()));
    }

    private static void delete(Path dir) {
        try (var st = Files.walk(dir)) {
            st.sorted(java.util.Comparator.reverseOrder()).forEach(f -> { try { Files.deleteIfExists(f); } catch (Exception ignored) {} });
        } catch (Exception ignored) {
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(StartPayload.ID, StartPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PiecePayload.ID, PiecePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(EndPayload.ID, EndPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ReplyPayload.ID, ReplyPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StartPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            MinecraftServer s = ctx.server();
            if (!p.hasPermissionLevel(2)) { reply(p, false, "Only admins can import worlds."); return; }
            cancel(p.getUuid());
            if (pl.total() <= 0 || pl.total() > MAX_TOTAL) { reply(p, false, "That world is too big to upload (2 GB at most)."); return; }
            int slot = Universes.reserve(s);
            if (slot < 0) { reply(p, false, "No unused universe slot is left (imports need a slot that's never been visited)."); return; }
            Path dir = s.getRunDirectory().resolve("chaossuper_imports").resolve(".upload-" + p.getUuidAsString());
            delete(dir);
            ACTIVE.put(p.getUuid(), new Upload(slot, dir, pl.name(), pl.label(), pl.total(), new long[1]));
            reply(p, true, "Uploading into universe slot " + (slot + 1) + "...");
        }));
        // pieces are written off the main thread, in order
        ServerPlayNetworking.registerGlobalReceiver(PiecePayload.ID, (pl, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            Upload u = ACTIVE.get(p.getUuid());
            if (u == null || !SUBS.contains(pl.sub()) || !FILE.matcher(pl.file()).matches() || pl.offset() < 0 || pl.offset() > MAX_TOTAL) return;
            u.got()[0] += pl.data().length;
            if (u.got()[0] > u.total() + PIECE) { ctx.server().execute(() -> { cancel(p.getUuid()); reply(p, false, "The upload sent more than it said it would; cancelled."); }); return; }
            IO.execute(() -> {
                try {
                    Path f = u.dir().resolve(pl.sub()).resolve(pl.file());
                    Files.createDirectories(f.getParent());
                    try (RandomAccessFile raf = new RandomAccessFile(f.toFile(), "rw")) {
                        raf.seek(pl.offset());
                        raf.write(pl.data());
                    }
                } catch (Exception e) {
                    ChaosSuper.LOGGER.warn("World upload write failed", e);
                }
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(EndPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (!pl.done()) { cancel(p.getUuid()); reply(p, false, "Upload cancelled."); return; }
            Upload u = ACTIVE.remove(p.getUuid());
            if (u == null) return;
            // let the last writes land, then copy it in like any import
            IO.execute(() -> ctx.server().execute(() -> {
                Universes.unreserve(u.slot());
                int slot = Universes.reserve(ctx.server());
                if (slot < 0) { reply(p, false, "No unused universe slot is left."); IO.execute(() -> delete(u.dir())); return; }
                Universes.copyIn(p, slot, u.dir(), u.name(), u.label() + " (uploaded)", () -> IO.execute(() -> delete(u.dir())));
                reply(p, true, "Upload finished: setting up the universe...");
            }));
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> s.execute(() -> cancel(h.player.getUuid())));
    }
}
