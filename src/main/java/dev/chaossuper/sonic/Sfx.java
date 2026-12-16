package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * The mod's own sound slots. Each one plays the file the mod was built with from the repo's bundled_sounds/ folder,
 * or (if that slot was left empty) the vanilla sound it always used. See bundled_sounds/README.md.
 */
public final class Sfx {
    private Sfx() {}

    public static final String[] SLOTS = {"spin_dash_charge", "spin_dash_release", "ring_loss", "ring", "badnik_destroy", "spring",
        "dash_panel", "monitor_break", "transform", "revert", "skid"};
    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
    private static final Set<String> FILLED = new HashSet<>();

    public static void init() {
        for (String s : SLOTS) {
            Identifier id = ChaosSuper.id(s);
            EVENTS.put(s, Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id)));
        }
        try (InputStream in = Sfx.class.getResourceAsStream("/assets/chaossuper/bundled_sounds.txt")) {
            if (in != null) {
                new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().map(String::trim)
                    .filter(l -> !l.isEmpty()).forEach(FILLED::add);
            }
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("Couldn't read the bundled sound list", e);
        }
    }

    public static SoundEvent event(String slot) {
        return EVENTS.get(slot);
    }

    /** Your own sounds play at normal pitch; the vanilla fallbacks keep the pitch they always had. */
    public static float pitch(String slot, float vanillaPitch) {
        return FILLED.contains(slot) ? 1f : vanillaPitch;
    }

    public static void play(World w, PlayerEntity except, double x, double y, double z, String slot, SoundCategory cat, float vol, float vanillaPitch) {
        w.playSound(except, x, y, z, event(slot), cat, vol, pitch(slot, vanillaPitch));
    }
}
