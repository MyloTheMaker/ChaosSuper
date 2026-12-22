package dev.chaossuper.client;

import dev.chaossuper.power.SuperForms;
import dev.chaossuper.sonic.Themes;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/** Plays Super themes: yours (non-positional) and other players' (from where they are). Jukebox volume slider. */
public final class ThemeClient {
    private ThemeClient() {}

    private static final Map<Integer, Track> PLAYING = new HashMap<>();
    /** The forms players can pick a theme for. */
    public static final int[] FORMS = {SuperForms.SUPER, SuperForms.HYPER, SuperForms.MASTER, SuperForms.BURNING, SuperForms.DARK,
        SuperForms.OMEGA, SuperForms.NEO, SuperForms.TRUE_SUPER, SuperForms.MIRROR, SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL, SuperForms.FLEETWAY};

    private static final class Track extends MovingSoundInstance {
        private final Entity e;
        final String theme;
        private final String custom;

        @Override
        public net.minecraft.client.sound.WeightedSoundSet getSoundSet(net.minecraft.client.sound.SoundManager m) {
            var s = super.getSoundSet(m);
            if (custom != null) sound = CustomThemes.sound(custom);
            return s;
        }

        Track(Entity e, SoundEvent ev, String theme, boolean self) {
            super(ev, SoundCategory.RECORDS, SoundInstance.createRandom());
            this.e = e;
            this.theme = theme;
            this.custom = theme.startsWith(CustomThemes.PREFIX) ? theme.substring(CustomThemes.PREFIX.length()) : null;
            repeat = true;
            repeatDelay = 0;
            volume = 1f;
            relative = self;
            attenuationType = self ? SoundInstance.AttenuationType.NONE : SoundInstance.AttenuationType.LINEAR;
            x = self ? 0 : e.getX();
            y = self ? 0 : e.getY();
            z = self ? 0 : e.getZ();
        }

        @Override
        public void tick() {
            if (e.isRemoved()) {
                setDone();
                return;
            }
            if (!relative) {
                x = e.getX();
                y = e.getY();
                z = e.getZ();
            }
        }
    }

    public static void receive(Themes.ThemePayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Track cur = PLAYING.get(p.entityId());
        if (cur != null && cur.theme.equals(p.theme()) && mc.getSoundManager().isPlaying(cur)) return;
        stop(p.entityId());
        if (p.theme().isEmpty() || mc.world == null || !ClientConfig.v.superThemes) return;
        Entity e = mc.world.getEntityById(p.entityId());
        if (e == null) return;
        boolean self = e == mc.player;
        if (!self && !ClientConfig.v.othersThemes) return;
        SoundEvent ev = Themes.event(p.theme());
        if (p.theme().startsWith(CustomThemes.PREFIX)) {
            String name = p.theme().substring(CustomThemes.PREFIX.length());
            if (CustomThemes.has(name)) ev = Themes.CUSTOM;
            else {
                // someone's gallery theme you don't have yet: fetch it, then start it
                CustomThemes.fetch(name, () -> receive(p));
                return;
            }
        }
        if (ev == null) return;
        CustomThemes.stopPreview();
        if (self) mc.getMusicTracker().stop();
        Track t = new Track(e, ev, p.theme(), self);
        PLAYING.put(p.entityId(), t);
        mc.getSoundManager().play(t);
    }

    private static void stop(int id) {
        Track t = PLAYING.remove(id);
        if (t != null) MinecraftClient.getInstance().getSoundManager().stop(t);
    }

    public static void clear() {
        for (int id : new java.util.ArrayList<>(PLAYING.keySet())) stop(id);
    }

    /** Keeps the menu music from starting over your own theme. */
    public static void tick(MinecraftClient mc) {
        if (mc.player != null && PLAYING.containsKey(mc.player.getId()) && mc.player.age % 100 == 0) mc.getMusicTracker().stop();
    }

    /** Sends your theme choices to the server (on joining, and whenever you change them). */
    public static void sendPrefs() {
        if (!ClientPlayNetworking.canSend(Themes.ThemePrefsPayload.ID)) return;
        NbtCompound n = new NbtCompound();
        ClientConfig.v.formThemes.forEach(n::putString);
        ClientPlayNetworking.send(new Themes.ThemePrefsPayload(n));
    }
}
