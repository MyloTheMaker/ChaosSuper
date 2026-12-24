package dev.chaossuper.client;

import dev.chaossuper.multiverse.WorldUpload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Sending a world from this computer to the server, as a universe (admins). */
public final class WorldUploadClient {
    private WorldUploadClient() {}

    private record Part(String sub, Path file, long size) {}
    private static final ArrayDeque<Part> FILES = new ArrayDeque<>();
    private static Part cur;
    private static long offset, sent, total;
    private static boolean waiting, running;
    public static String status = "";

    public static Path saves() {
        return FabricLoader.getInstance().getGameDir().resolve("saves");
    }

    public static List<String> worlds() {
        List<String> out = new ArrayList<>();
        try (var st = Files.list(saves())) {
            st.filter(p -> Files.isDirectory(p.resolve("region")) || Files.isDirectory(p.resolve("DIM-1/region"))).forEach(p -> out.add(p.getFileName().toString()));
        } catch (Exception ignored) {
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static boolean busy() {
        return waiting || running;
    }

    public static float progress() {
        return total <= 0 ? 0 : sent / (float) total;
    }

    /** Starts uploading `world`'s `dim` (overworld, nether or end) as `name`. Returns an error, or null. */
    public static String start(String world, String dim, String name) {
        if (busy()) return "An upload is already running.";
        Path root = saves().resolve(world);
        Path from = switch (dim) { case "nether" -> root.resolve("DIM-1"); case "end" -> root.resolve("DIM1"); default -> root; };
        FILES.clear();
        total = 0;
        for (String sub : List.of("region", "entities", "poi")) {
            try (var st = Files.list(from.resolve(sub))) {
                for (Path f : (Iterable<Path>) st::iterator) {
                    if (!f.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")) continue;
                    long size = Files.size(f);
                    if (size == 0) continue;
                    FILES.add(new Part(sub, f, size));
                    total += size;
                }
            } catch (Exception ignored) {
            }
        }
        if (FILES.isEmpty()) return "That world has no " + dim + " land to upload.";
        if (total > WorldUpload.MAX_TOTAL) return "That world is too big to upload (2 GB at most).";
        sent = 0;
        cur = null;
        waiting = true;
        status = "Asking the server...";
        ClientPlayNetworking.send(new WorldUpload.StartPayload(name.isBlank() ? world : name, world + " (" + dim + ")", total));
        return null;
    }

    public static void cancel() {
        if (!busy()) return;
        waiting = running = false;
        FILES.clear();
        ClientPlayNetworking.send(new WorldUpload.EndPayload(false));
        status = "Cancelled.";
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WorldUpload.ReplyPayload.ID, (p, ctx) -> ctx.client().execute(() -> {
            status = p.message();
            var pl = MinecraftClient.getInstance().player;
            if (pl != null) pl.sendMessage(Text.literal(p.message()).withColor(p.ok() ? 0x80E0FF : 0xFF6060), false);
            if (waiting) {
                waiting = false;
                running = p.ok();
                if (!p.ok()) FILES.clear();
            }
        }));
        // a steady stream: up to 24 pieces (about 700 KB) a tick
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!running) return;
            if (mc.getNetworkHandler() == null) { running = false; FILES.clear(); return; }
            try {
                for (int n = 0; n < 24 && running; n++) {
                    if (cur == null || offset >= cur.size()) {
                        cur = FILES.poll();
                        offset = 0;
                        if (cur == null) {
                            running = false;
                            ClientPlayNetworking.send(new WorldUpload.EndPayload(true));
                            status = "Sent everything: the server's setting it up...";
                            return;
                        }
                    }
                    int len = (int) Math.min(WorldUpload.PIECE, cur.size() - offset);
                    byte[] buf = new byte[len];
                    try (RandomAccessFile raf = new RandomAccessFile(cur.file().toFile(), "r")) {
                        raf.seek(offset);
                        raf.readFully(buf);
                    }
                    ClientPlayNetworking.send(new WorldUpload.PiecePayload(cur.sub(), cur.file().getFileName().toString(), offset, buf));
                    offset += len;
                    sent += len;
                }
                status = String.format("Uploading: %d%% (%.1f of %.1f MB)", Math.round(progress() * 100), sent / 1048576.0, total / 1048576.0);
                if (mc.player != null && mc.player.age % 20 == 0) mc.player.sendMessage(Text.literal(status).withColor(0x80E0FF), true);
            } catch (Exception e) {
                status = "Couldn't read the world files: " + e.getMessage();
                cancel();
            }
        });
    }
}
