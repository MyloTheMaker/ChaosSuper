package dev.chaossuper.client;

import dev.chaossuper.sonic.Themes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;

/**
 * Your own Super themes: .ogg files in config/chaossuper/themes (Ogg Vorbis, like Minecraft's music). A theme is
 * picked as "custom:<file name>". Themes from the online gallery land here too, and players who picked a gallery
 * theme are heard by everyone else with the mod (it's fetched from the gallery when needed).
 */
public final class CustomThemes {
    private CustomThemes() {}

    public static final String PREFIX = "custom:";
    private static final Set<String> FETCHING = new HashSet<>();
    private static SoundInstance preview;
    public static String previewing = "";

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("chaossuper").resolve("themes");
    }

    public static String clean(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_").replaceAll("_+", "_");
    }

    /** Your theme files, by name (no extension). */
    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try {
            Files.createDirectories(folder());
            try (Stream<Path> s = Files.list(folder())) {
                s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ogg")).forEach(p -> {
                    String n = p.getFileName().toString();
                    out.add(n.substring(0, n.length() - 4));
                });
            }
        } catch (Exception ignored) {}
        out.sort(String::compareTo);
        return out;
    }

    public static Path file(String name) {
        return folder().resolve(name + ".ogg");
    }

    public static boolean has(String name) {
        return !name.contains("/") && !name.contains("\\") && !name.contains("..") && Files.isRegularFile(file(name));
    }

    /** The sound the theme player swaps in: the mixin on SoundLoader streams it from your themes folder. */
    public static Sound sound(String name) {
        return new Sound(Identifier.of("chaossuper", "customtheme/" + encode(name)), ConstantFloatProvider.create(1f), ConstantFloatProvider.create(1f),
            1, Sound.RegistrationType.FILE, true, false, 16);
    }

    /** File names can have capitals, spaces and so on, which sound ids can't: hex-encode them (and back). */
    public static String encode(String name) {
        StringBuilder b = new StringBuilder("x");
        for (byte c : name.getBytes(java.nio.charset.StandardCharsets.UTF_8)) b.append(String.format("%02x", c & 255));
        return b.toString();
    }

    public static String decode(String id) {
        if (!id.startsWith("x") || (id.length() - 1) % 2 != 0) return id;
        try {
            byte[] out = new byte[(id.length() - 1) / 2];
            for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(id.substring(1 + i * 2, 3 + i * 2), 16);
            return new String(out, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return id;
        }
    }

    /** Fetches a theme someone else is playing from the gallery (once), then calls back on the game thread. */
    public static void fetch(String name, Runnable then) {
        if (!ClientConfig.v.downloadThemes || !FETCHING.add(name)) return;
        ThemeGallery.refreshIfEmpty().thenCompose(v -> {
            for (ThemeGallery.Entry e : ThemeGallery.entries()) if (e.stem().equals(name)) return ThemeGallery.download(e);
            return java.util.concurrent.CompletableFuture.completedFuture(false);
        }).thenAccept(ok -> { if (ok) MinecraftClient.getInstance().execute(then); });
    }

    /** Plays a theme (custom or built-in) just for you, from the menus. Playing the same one again stops it. */
    public static void togglePreview(String theme) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean same = theme.equals(previewing);
        stopPreview();
        if (same || theme.isEmpty()) return;
        if (theme.startsWith(PREFIX)) {
            String name = theme.substring(PREFIX.length());
            if (!has(name)) return;
            preview = new PositionedSoundInstance(Themes.CUSTOM_ID, SoundCategory.RECORDS, 1f, 1f, SoundInstance.createRandom(), true, 0,
                SoundInstance.AttenuationType.NONE, 0, 0, 0, true) {
                @Override
                public WeightedSoundSet getSoundSet(SoundManager m) {
                    WeightedSoundSet s = super.getSoundSet(m);
                    sound = sound(name);
                    return s;
                }
            };
        } else {
            var ev = Themes.event(theme);
            if (ev == null) return;
            preview = new PositionedSoundInstance(ev.getId(), SoundCategory.RECORDS, 1f, 1f, SoundInstance.createRandom(), true, 0,
                SoundInstance.AttenuationType.NONE, 0, 0, 0, true);
        }
        previewing = theme;
        mc.getMusicTracker().stop();
        mc.getSoundManager().play(preview);
    }

    public static void stopPreview() {
        if (preview != null) MinecraftClient.getInstance().getSoundManager().stop(preview);
        preview = null;
        previewing = "";
    }

    public static String shown(String theme) {
        return theme.startsWith(PREFIX) ? "\u266A " + theme.substring(PREFIX.length()) : theme;
    }
}
