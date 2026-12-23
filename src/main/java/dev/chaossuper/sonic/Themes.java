package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.power.SuperForms;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Super themes: music from the repo's bundled_themes/ folder (packed in at build time). Each player picks a theme per
 * form (or "off"); while they're transformed, the server tells them and everyone nearby which theme to play.
 */
public final class Themes {
    private Themes() {}

    /** The themes this build has ("default" first if there is one). */
    public static final List<String> ALL = new ArrayList<>();
    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
    /** Per player: form name -> theme name ("off" = silence; missing = the default). */
    private static final Map<UUID, NbtCompound> PREFS = new HashMap<>();
    private static final Map<UUID, String> PLAYING = new HashMap<>();

    public record ThemePrefsPayload(NbtCompound prefs) implements CustomPayload {
        public static final Id<ThemePrefsPayload> ID = new Id<>(ChaosSuper.id("theme_prefs"));
        public static final PacketCodec<RegistryByteBuf, ThemePrefsPayload> CODEC = PacketCodec.of((p, b) -> b.writeNbt(p.prefs()),
            b -> { NbtCompound n = b.readNbt(); return new ThemePrefsPayload(n == null ? new NbtCompound() : n); });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: this player's theme ("" = none). */
    public record ThemePayload(int entityId, String theme) implements CustomPayload {
        public static final Id<ThemePayload> ID = new Id<>(ChaosSuper.id("theme"));
        public static final PacketCodec<RegistryByteBuf, ThemePayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId()); b.writeString(p.theme()); }, b -> new ThemePayload(b.readVarInt(), b.readString(128)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The stand-in sound event custom themes (players' own .ogg files) play through. */
    public static final Identifier CUSTOM_ID = ChaosSuper.id("theme_custom");
    public static final SoundEvent CUSTOM = SoundEvent.of(CUSTOM_ID);

    public static SoundEvent event(String theme) {
        return EVENTS.get(theme);
    }

    public static void init() {
        try (InputStream in = Themes.class.getResourceAsStream("/assets/chaossuper/themes.txt")) {
            if (in != null) new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().map(String::trim)
                .filter(l -> !l.isEmpty()).forEach(ALL::add);
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("Couldn't read the theme list", e);
        }
        for (String t : ALL) {
            Identifier id = ChaosSuper.id("theme." + t);
            EVENTS.put(t, Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id)));
        }
        Registry.register(Registries.SOUND_EVENT, CUSTOM_ID, CUSTOM);
        PayloadTypeRegistry.playC2S().register(ThemePrefsPayload.ID, ThemePrefsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ThemePayload.ID, ThemePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThemePrefsPayload.ID, (msg, ctx) -> {
            PREFS.put(ctx.player().getUuid(), msg.prefs());
            PLAYING.remove(ctx.player().getUuid()); // re-pick with the new choices
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            PREFS.remove(h.player.getUuid());
            PLAYING.remove(h.player.getUuid());
        });
        ServerTickEvents.END_SERVER_TICK.register(Themes::tick);
    }

    public static NbtCompound prefsOf(java.util.UUID player) {
        return PREFS.get(player);
    }

    private static String pick(ServerPlayerEntity p) {
        if (!SuperForms.isActive(p)) return "";
        NbtCompound mimicked = dev.chaossuper.personality.Mimic.themePrefs(p);
        NbtCompound prefs = mimicked != null ? mimicked : PREFS.get(p.getUuid());
        String form = SuperForms.name(SuperForms.formOf(p));
        String t = prefs != null && prefs.contains(form) ? prefs.getString(form) : "";
        if (t.equals("off")) return "";
        if (t.startsWith("custom:") && t.length() <= 100 && t.substring(7).matches("[\\p{L}\\p{N} _().'!&,+-]{1,90}") && !t.contains("..")) return t;
        return EVENTS.containsKey(t) ? t : ALL.isEmpty() ? "" : ALL.get(0);
    }

    private static void tick(MinecraftServer server) {
        boolean resend = server.getTicks() % 60 == 0;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            String t = pick(p);
            String was = PLAYING.getOrDefault(p.getUuid(), "");
            if (!t.equals(was) || resend && !t.isEmpty()) {
                if (t.isEmpty()) PLAYING.remove(p.getUuid());
                else PLAYING.put(p.getUuid(), t);
                // resent now and then so players who come into range start hearing it
                ThemePayload msg = new ThemePayload(p.getId(), t);
                if (ServerPlayNetworking.canSend(p, ThemePayload.ID)) ServerPlayNetworking.send(p, msg);
                for (ServerPlayerEntity o : PlayerLookup.tracking(p)) {
                    if (o != p && ServerPlayNetworking.canSend(o, ThemePayload.ID)) ServerPlayNetworking.send(o, msg);
                }
            }
        }
    }
}
