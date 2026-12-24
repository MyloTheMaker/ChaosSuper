package dev.chaossuper.client;

import dev.chaossuper.sonic.Style;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Plays custom animations in every slot beyond the original six, for everyone who can see you:
 * <ul>
 *   <li><b>Moves</b> (loop while you're doing them): idle, walk, sprint, sneak, jump, fall, swim, climb, ride, sleep.</li>
 *   <li><b>Events</b> (play once): hurt, land, attack, use.</li>
 *   <li><b>Abilities</b>: one slot per ability ("ab_boost", "ab_grand_slam"...): plays when you use it, and loops while
 *   you hold a held ability.</li>
 *   <li><b>Emotes</b>: emote1 to emote8, played from the emote menu.</li>
 * </ul>
 * Name animations after their slot ("ab_boost.myboost", "emote1.wave", "idle.breathe") or leave them unprefixed to
 * offer them everywhere; pick them in Menu > Look > Animation slots. Abilities, emotes and events beat moves; the
 * Super animations (fly, run, transform...) keep their own slots.
 */
public final class AnimPlayer {
    private AnimPlayer() {}

    public static final String[] MOVES = {"idle", "walk", "sprint", "sneak", "jump", "fall", "swim", "climb", "ride", "sleep"};
    public static final String[] EVENTS = {"hurt", "land", "attack", "use"};

    public static String abilitySlot(Loadout.Ability a) {
        return "ab_" + a.name().toLowerCase();
    }

    private record Playing(String slot, long at, boolean hold, boolean stopped, long stopAt) {}

    private static final Map<Integer, Playing> PLAYING = new HashMap<>();
    private static final Map<Integer, Integer> AIR = new HashMap<>();
    private static final Map<Integer, Boolean> SWUNG = new HashMap<>();
    /** What the slot picker is previewing on your own model (slot name), or null. */
    public static String preview;
    /** A gallery animation being previewed (not downloaded). */
    public static CustomAnims.Clip galleryClip;
    public static long previewAt;

    public static net.minecraft.client.option.KeyBinding emoteKey;

    public static void register() {
        emoteKey = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.option.KeyBinding(
            "key.chaossuper.emote", net.minecraft.client.util.InputUtil.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_O, "key.categories.chaossuper"));
        ClientPlayNetworking.registerGlobalReceiver(Style.PlayAnimPayload.ID, (p, ctx) -> {
            if (MinecraftClient.getInstance().player != null && p.entityId() == MinecraftClient.getInstance().player.getId()) return;
            if (p.on()) start(p.entityId(), p.slot(), p.hold());
            else stop(p.entityId(), p.slot());
        });
        ClientTickEvents.END_CLIENT_TICK.register(AnimPlayer::tick);
    }

    private static final java.util.Set<String> ENSURED = new java.util.HashSet<>();

    /** If nothing's picked for this slot yet, picks its first built-in animation (once a session) and shares it. */
    public static void ensure(String slot) {
        var p = MinecraftClient.getInstance().player;
        if (p == null || !ENSURED.add(slot) || CustomAnims.forPlayer(p, slot) != null) return;
        var l = BuiltinAnims.all().get(slot);
        if (l == null || l.isEmpty()) return;
        CustomAnims.Clip c = l.get(0);
        CustomAnims.PICKED.put(slot, c.name);
        CustomAnims.REMOTE.computeIfAbsent(p.getId(), k -> new java.util.HashMap<>()).put(slot, c);
        ClientPlayNetworking.send(new Style.AnimPayload(0, slot, c.toJson()));
    }

    /** Plays a slot on your own player, and tells everyone else. Does nothing if nothing is picked for it. */
    public static void trigger(String slot, boolean hold) {
        var p = MinecraftClient.getInstance().player;
        if (p == null || CustomAnims.forPlayer(p, slot) == null) return;
        start(p.getId(), slot, hold);
        ClientPlayNetworking.send(new Style.PlayAnimPayload(0, slot, true, hold));
    }

    public static void release(String slot) {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        Playing pl = PLAYING.get(p.getId());
        if (pl == null || !pl.slot.equals(slot)) return;
        stop(p.getId(), slot);
        ClientPlayNetworking.send(new Style.PlayAnimPayload(0, slot, false, false));
    }

    static void start(int id, String slot, boolean hold) {
        PLAYING.put(id, new Playing(slot, System.currentTimeMillis(), hold, false, 0));
    }

    static void stop(int id, String slot) {
        Playing pl = PLAYING.get(id);
        if (pl != null && pl.slot.equals(slot) && !pl.stopped) PLAYING.put(id, new Playing(pl.slot, pl.at, pl.hold, true, System.currentTimeMillis()));
    }

    /** Events everyone can see happen (no network needed): hurt, land, attack, use. */
    private static void tick(MinecraftClient mc) {
        if (mc.world == null) { PLAYING.clear(); return; }
        while (emoteKey.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new EmoteScreen());
        for (PlayerEntity p : mc.world.getPlayers()) {
            int id = p.getId();
            if (p.hurtTime == p.maxHurtTime - 1 && p.maxHurtTime > 0) event(p, "hurt");
            int air = p.isOnGround() || p.isTouchingWater() || p.getAbilities().flying ? 0 : AIR.getOrDefault(id, 0) + 1;
            if (air == 0 && AIR.getOrDefault(id, 0) >= 8) event(p, "land");
            AIR.put(id, air);
            boolean swing = p.handSwinging;
            if (swing && !SWUNG.getOrDefault(id, false)) event(p, "attack");
            SWUNG.put(id, swing);
            if (p.isUsingItem() && p.getItemUseTime() == 1) event(p, "use");
            Playing pl = PLAYING.get(id);
            if (pl != null) effects(p, pl);
        }
        if (mc.world.getTime() % 200 == 0) PLAYING.keySet().removeIf(id -> mc.world.getEntityById(id) == null);
    }

    private static void event(PlayerEntity p, String slot) {
        if (CustomAnims.forPlayer(p, slot) == null) return;
        Playing cur = PLAYING.get(p.getId());
        if (cur != null && !cur.slot.equals(slot) && active(p, cur) != null && !isEvent(cur.slot)) return; // abilities and emotes win
        start(p.getId(), slot, false);
    }

    private static boolean isEvent(String slot) {
        for (String e : EVENTS) if (e.equals(slot)) return true;
        return false;
    }

    /** Sound and particle keyframes, fired as the clip passes them. */
    private static final Map<Integer, Float> LAST_T = new HashMap<>();

    private static void effects(PlayerEntity p, Playing pl) {
        CustomAnims.Clip c = CustomAnims.forPlayer(p, pl.slot);
        if (c == null || c.sounds.isEmpty() && c.particles.isEmpty()) return;
        float secs = (System.currentTimeMillis() - pl.at) / 1000f;
        float t = c.time(secs);
        float last = LAST_T.getOrDefault(p.getId(), -1f);
        if (t < last) last = -1f; // looped round
        for (var e : c.sounds.subMap(last, false, t, true).entrySet()) {
            SoundEvent s = Registries.SOUND_EVENT.get(Identifier.tryParse(e.getValue()));
            if (s != null) p.getWorld().playSound(p.getX(), p.getY(), p.getZ(), s, p.getSoundCategory(), 1f, 1f, false);
        }
        for (var e : c.particles.subMap(last, false, t, true).entrySet()) {
            var type = Registries.PARTICLE_TYPE.get(Identifier.tryParse(e.getValue()));
            if (type instanceof ParticleEffect fx)
                for (int i = 0; i < 12; i++) p.getWorld().addParticle(fx, p.getX() + (p.getRandom().nextDouble() - 0.5), p.getY() + 1 + (p.getRandom().nextDouble() - 0.5),
                    p.getZ() + (p.getRandom().nextDouble() - 0.5), 0, 0.05, 0);
        }
        LAST_T.put(p.getId(), t);
    }

    private record Active(CustomAnims.Clip clip, float secs, float weight) {}

    private static Active active(PlayerEntity p, Playing pl) {
        CustomAnims.Clip c = CustomAnims.forPlayer(p, pl.slot);
        if (c == null) return null;
        long now = System.currentTimeMillis();
        float secs = (now - pl.at) / 1000f;
        float w = c.blendIn <= 0 ? 1 : Math.min(1, secs / c.blendIn);
        if (pl.stopped) {
            float out = (now - pl.stopAt) / 1000f;
            if (out >= c.blendOut) return null;
            w *= c.blendOut <= 0 ? 0 : 1 - out / c.blendOut;
        } else if (!pl.hold && !c.loop) {
            float len = c.length / c.speed;
            if (secs >= len + c.blendOut) return null;
            if (secs > len) w *= 1 - (secs - len) / Math.max(0.01f, c.blendOut);
        }
        return new Active(c, secs, Math.max(0, Math.min(1, w)));
    }

    /** The move this player is doing, for the looping move slots. */
    private static String move(PlayerEntity p) {
        if (p.isSleeping()) return "sleep";
        if (p.hasVehicle()) return "ride";
        if (p.isSwimming() || p.isTouchingWater() && !p.isOnGround()) return "swim";
        if (p.isClimbing() && !p.isOnGround()) return "climb";
        if (!p.isOnGround() && !p.getAbilities().flying) return p.getVelocity().y > 0.05 ? "jump" : "fall";
        if (p.isInSneakingPose()) return "sneak";
        double sp = p.getVelocity().horizontalLengthSquared();
        if (sp < 0.0004 && p.limbAnimator.getSpeed() < 0.05f) return "idle";
        return p.isSprinting() ? "sprint" : "walk";
    }

    private static Active current(LivingEntity e) {
        if (!(e instanceof PlayerEntity p)) return null;
        if (galleryClip != null && p == MinecraftClient.getInstance().player && MinecraftClient.getInstance().currentScreen instanceof GalleryScreen)
            return new Active(galleryClip, (System.currentTimeMillis() - previewAt) / 1000f, 1f);
        if (preview != null && p == MinecraftClient.getInstance().player) {
            CustomAnims.Clip c = CustomAnims.forPlayer(p, preview);
            if (c == null) c = CustomAnims.local(preview, CustomAnims.PICKED.getOrDefault(preview, ""));
            if (c != null) return new Active(c, (System.currentTimeMillis() - previewAt) / 1000f, 1f);
        }
        Playing pl = PLAYING.get(p.getId());
        if (pl != null) {
            Active a = active(p, pl);
            if (a != null) return a;
            PLAYING.remove(p.getId());
        }
        var f = ClientState.form(p.getId());
        if (f != null && f.active()) return null; // Super has its own animations
        String m = move(p);
        CustomAnims.Clip c = CustomAnims.forPlayer(p, m);
        return c == null ? null : new Active(c, p.age / 20f, 1f);
    }

    /** Poses the model if a custom clip is playing for this entity. Returns true if it did. */
    public static boolean apply(BipedEntityModel<?> m, LivingEntity e) {
        // scale channels aren't reset by the game: put them back first
        for (var part : new net.minecraft.client.model.ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg})
            part.xScale = part.yScale = part.zScale = 1f;
        Active a = current(e);
        if (a == null || a.weight <= 0.001f) return false;
        a.clip.apply(m, a.secs, a.weight);
        return a.weight > 0.999f;
    }

    /** The whole-player ("root") part of a clip. */
    public static void root(LivingEntity e, MatrixStack ms) {
        Active a = current(e);
        if (a != null && a.clip.hasRoot()) a.clip.root(ms, a.secs, a.weight, e.getHeight());
    }
}
