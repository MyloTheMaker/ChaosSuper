package dev.chaossuper.skin;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.net.Net;
import dev.chaossuper.power.SuperForms;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;

/**
 * Custom skins per form: each player can give every form (Super, Hyper, Master, Burning, Omega, Dark, Neo) its own
 * skin. The client uploads a 64x64 PNG; the server keeps it with the world (in {@code chaossuper_skins/}) and hands it
 * to everyone, so all players see it without any skin website involved.
 */
public final class FormSkins {
    private FormSkins() {}

    public record Skin(boolean slim, byte[] png) {}

    /** Forms that can have a skin (form ids). */
    public static final int[] FORMS = {SuperForms.SUPER, SuperForms.HYPER, SuperForms.MASTER, SuperForms.BURNING, SuperForms.OMEGA,
        SuperForms.DARK, SuperForms.NEO, SuperForms.TRUE_SUPER, SuperForms.MIRROR, SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL, SuperForms.FLEETWAY};

    private static final Map<UUID, Map<Integer, Skin>> ONLINE = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            Map<Integer, Skin> mine = load(server, p.getUuid());
            ONLINE.put(p.getUuid(), mine);
            // the newcomer gets everyone's skins; everyone gets theirs
            for (Map.Entry<UUID, Map<Integer, Skin>> en : ONLINE.entrySet()) {
                for (Map.Entry<Integer, Skin> s : en.getValue().entrySet()) send(p, en.getKey(), s.getKey(), s.getValue());
            }
            for (Map.Entry<Integer, Skin> s : mine.entrySet()) {
                for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) if (o != p) send(o, p.getUuid(), s.getKey(), s.getValue());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ONLINE.remove(handler.getPlayer().getUuid()));
    }

    private static Path dir(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("chaossuper_skins");
    }

    private static Path file(MinecraftServer server, UUID id, int form, boolean slim) {
        return dir(server).resolve(id + "_" + form + (slim ? "_slim" : "") + ".png");
    }

    private static Map<Integer, Skin> load(MinecraftServer server, UUID id) {
        Map<Integer, Skin> out = new HashMap<>();
        for (int f : FORMS) {
            for (boolean slim : new boolean[] {false, true}) {
                Path path = file(server, id, f, slim);
                if (!Files.isRegularFile(path)) continue;
                try {
                    out.put(f, new Skin(slim, Files.readAllBytes(path)));
                } catch (IOException e) {
                    ChaosSuper.LOGGER.warn("[ChaosSuper] couldn't read form skin {}", path, e);
                }
            }
        }
        return out;
    }

    private static void send(ServerPlayerEntity to, UUID owner, int form, Skin s) {
        if (ServerPlayNetworking.canSend(to, Net.FormSkinPayload.ID)) {
            ServerPlayNetworking.send(to, new Net.FormSkinPayload(owner, form, s.slim(), s.png()));
        }
    }

    /** Width and height from a PNG's header, or null if it isn't a PNG. */
    static int[] pngSize(byte[] b) {
        if (b.length < 24 || (b[0] & 0xFF) != 0x89 || b[1] != 'P' || b[2] != 'N' || b[3] != 'G') return null;
        int w = ((b[16] & 0xFF) << 24) | ((b[17] & 0xFF) << 16) | ((b[18] & 0xFF) << 8) | (b[19] & 0xFF);
        int h = ((b[20] & 0xFF) << 24) | ((b[21] & 0xFF) << 16) | ((b[22] & 0xFF) << 8) | (b[23] & 0xFF);
        return new int[] {w, h};
    }

    private static boolean known(int form) {
        for (int f : FORMS) if (f == form) return true;
        return false;
    }

    /** From the client: set (or, with an empty PNG, clear) the skin for one of your forms. */
    public static void set(ServerPlayerEntity p, int form, boolean slim, byte[] png) {
        if (!known(form)) return;
        Config.Skins c = Config.get().skins;
        if (!c.enabled) {
            p.sendMessage(Text.translatable("message.chaossuper.skin.disabled").formatted(Formatting.RED), false);
            return;
        }
        if (png.length == 1) {
            // only the arm shape changes
            Skin old = ONLINE.getOrDefault(p.getUuid(), Map.of()).get(form);
            if (old != null) store(p.getServer(), p.getUuid(), form, new Skin(slim, old.png()));
            return;
        }
        if (png.length > 0) {
            int[] size = pngSize(png);
            if (size == null || size[0] != 64 || size[1] != 64) {
                p.sendMessage(Text.translatable("message.chaossuper.skin.bad").formatted(Formatting.RED), false);
                return;
            }
            if (png.length > c.maxKilobytes * 1024) {
                p.sendMessage(Text.translatable("message.chaossuper.skin.big", c.maxKilobytes).formatted(Formatting.RED), false);
                return;
            }
        }
        store(p.getServer(), p.getUuid(), form, png.length == 0 ? null : new Skin(slim, png));
        p.sendMessage(Text.translatable(png.length == 0 ? "message.chaossuper.skin.cleared" : "message.chaossuper.skin.set",
            Text.translatable("form.chaossuper." + SuperForms.name(form))).formatted(Formatting.GOLD), true);
    }

    /** Saves (or deletes, with null) a skin and tells everyone. */
    public static void store(MinecraftServer server, UUID id, int form, Skin skin) {
        try {
            Files.createDirectories(dir(server));
            Files.deleteIfExists(file(server, id, form, false));
            Files.deleteIfExists(file(server, id, form, true));
            if (skin != null) Files.write(file(server, id, form, skin.slim()), skin.png());
        } catch (IOException e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] couldn't save form skin", e);
        }
        Map<Integer, Skin> mine = ONLINE.computeIfAbsent(id, k -> new HashMap<>());
        if (skin == null) mine.remove(form);
        else mine.put(form, skin);
        Skin out = skin != null ? skin : new Skin(false, new byte[0]);
        for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) send(o, id, form, out);
    }
}
