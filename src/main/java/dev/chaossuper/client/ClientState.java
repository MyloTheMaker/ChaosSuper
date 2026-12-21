package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import dev.chaossuper.power.SuperForms;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** What the client knows: every visible player's form, the server's movement numbers, cooldowns and time-stop. */
public final class ClientState {
    private ClientState() {}

    public record FormInfo(int form, int form2, boolean transforming, int emeralds, float power, int transformLeft, long receivedAt, int transformTotal, int gemSets) {
        /** The emerald of this colour the player carries (its set), or null if they don't have one. */
        public net.minecraft.item.Item gem(dev.chaossuper.item.EmeraldColor c) {
            int idx = gemSets == -1 ? 0 : (gemSets >>> (c.ordinal() * 4)) & 15;
            var sets = dev.chaossuper.item.GemSet.values();
            return idx >= sets.length ? null : dev.chaossuper.item.ModItems.SETS.get(sets[idx]).get(c);
        }
        public boolean active() { return form != SuperForms.NONE && !transforming; }
        public boolean hyper() { return form == SuperForms.HYPER && form2 == SuperForms.NONE; }
        public boolean has(int f) { return form == f || (form2 == f && f != SuperForms.NONE) || (SuperForms.contains(f) && (form == SuperForms.TRUE_SUPER || form2 == SuperForms.TRUE_SUPER)); }
        public boolean merged() { return form2 != SuperForms.NONE; }
        /** 0..1 progress of the transformation (1 when done). */
        public float progress(float tickDelta) {
            if (!transforming) return 1f;
            float left = transformLeft - ((ticks - receivedAt) + tickDelta);
            return Math.max(0.02f, Math.min(1f, 1f - left / Math.max(1, transformTotal)));
        }
    }

    /** A player's current action animation. */
    public record Action(int action, long start, int ticks) {
        public float progress(float tickDelta) {
            return Math.min(1f, ((ClientState.ticks - start) + tickDelta) / Math.max(1, ticks));
        }
    }

    private static final Map<Integer, Action> ACTIONS = new HashMap<>();
    /** Other players who are skidding right now (the local player's own skid is in SuperMovement). */
    public static final java.util.Set<Integer> SKIDDING = new java.util.HashSet<>();
    public static final java.util.Set<Integer> SKYDIVING = new java.util.HashSet<>();
    public static final java.util.Set<Integer> PEEL_OUT = new java.util.HashSet<>();
    /** Players wall running: -1 wall on their left, 1 on their right. */
    public static final java.util.Map<Integer, Integer> WALL_RUN = new java.util.HashMap<>();

    public static int wallRun(net.minecraft.entity.Entity e) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return e == mc.player ? SuperMovement.wallSide() : WALL_RUN.getOrDefault(e.getId(), 0);
    }

    /** Whether this player's spin dash is shown as a peel out. */
    public static boolean peelOut(net.minecraft.entity.Entity e) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return e == mc.player ? ClientConfig.v.peelOut : PEEL_OUT.contains(e.getId());
    }

    public static boolean skydiving(net.minecraft.entity.Entity e) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return e == mc.player ? SuperMovement.skydiving() : SKYDIVING.contains(e.getId());
    }

    public static boolean skidding(net.minecraft.entity.Entity e) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return e == mc.player ? SuperMovement.skidding() : SKIDDING.contains(e.getId());
    }

    public static Action action(int entityId) {
        Action a = ACTIONS.get(entityId);
        if (a != null && ticks - a.start() > a.ticks()) {
            ACTIONS.remove(entityId);
            return null;
        }
        return a;
    }

    public static void onAction(Net.ActionPayload p) {
        ACTIONS.put(p.entityId(), new Action(p.action(), ticks, p.ticks()));
    }

    private static final Map<Integer, FormInfo> FORMS = new HashMap<>();
    public static Net.MovePayload move = new Net.MovePayload(true, true, 1.6f, 3.2f, 1.3f, 0.035f, true, 0.7f, 6f);
    public static long ticks;

    public static final long[] cooldownUntil = new long[4];
    public static final int[] cooldownTotal = new int[4];

    public static long timeStopUntil = -1, timeStopStart = -1;
    public static Vec3d timeStopCenter = Vec3d.ZERO;
    public static float timeStopRadius;

    public static long flashUntil = -1;

    public static dev.chaossuper.personality.Personality chosenPersonality = dev.chaossuper.personality.Personality.NONE;
    public static dev.chaossuper.personality.Personality personality = dev.chaossuper.personality.Personality.NONE;
    public static long copyUntil;
    public static double speedyStrength = 0.35;
    public static boolean anyoneCanPick;

    /** Everyone's current personality (for the Speedy run). */
    private static final java.util.Map<Integer, dev.chaossuper.personality.Personality> OTHERS = new java.util.HashMap<>();

    public static void onPersonalityOf(Net.PersonalityOfPayload p) {
        dev.chaossuper.personality.Personality per = dev.chaossuper.personality.Personality.byId(p.personality());
        if (per == dev.chaossuper.personality.Personality.NONE) OTHERS.remove(p.entityId());
        else OTHERS.put(p.entityId(), per);
    }

    public static dev.chaossuper.personality.Personality personalityOf(int entityId) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.player.getId() == entityId) return personality;
        return OTHERS.getOrDefault(entityId, dev.chaossuper.personality.Personality.NONE);
    }

    public static void onPersonality(Net.PersonalityPayload p) {
        chosenPersonality = dev.chaossuper.personality.Personality.byId(p.chosen());
        personality = dev.chaossuper.personality.Personality.byId(p.effective());
        copyUntil = p.copyTicks() > 0 ? ticks + p.copyTicks() : 0;
        speedyStrength = p.speedyStrength();
        anyoneCanPick = p.anyoneCanPick();
    }

    public static FormInfo form(int entityId) {
        return FORMS.get(entityId);
    }

    public static FormInfo local() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? null : FORMS.get(mc.player.getId());
    }

    public static void onForm(Net.FormPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        FormInfo old = FORMS.get(p.entityId());
        if (p.form() == SuperForms.NONE) FORMS.remove(p.entityId());
        else {
            int total = p.transforming() && old != null && old.transforming() ? old.transformTotal() : Math.max(1, p.transformLeft());
            FORMS.put(p.entityId(), new FormInfo(p.form(), p.form2(), p.transforming(), p.emeralds(), p.power(), p.transformLeft(), ticks, total, p.gemSets()));
        }
        boolean nowActive = p.form() != SuperForms.NONE && !p.transforming();
        if (mc.player != null && p.entityId() == mc.player.getId() && nowActive && (old == null || old.transforming())) {
            flashUntil = ticks + 14;
        }
        if (mc.player != null && p.entityId() == mc.player.getId() && p.form() == SuperForms.NONE) SuperMovement.reset();
    }

    public static void onTimeStop(Net.TimeStopPayload p) {
        timeStopStart = ticks;
        timeStopUntil = ticks + p.ticks();
        timeStopCenter = new Vec3d(p.x(), p.y(), p.z());
        timeStopRadius = p.radius();
    }

    public static void onCooldown(Net.CooldownPayload p) {
        if (p.which() < 0 || p.which() >= 4) return;
        cooldownUntil[p.which()] = ticks + p.ticks();
        cooldownTotal[p.which()] = Math.max(1, p.ticks());
    }

    public static void clear() {
        FORMS.clear();
        OTHERS.clear();
        ACTIONS.clear();
        chosenPersonality = dev.chaossuper.personality.Personality.NONE;
        personality = dev.chaossuper.personality.Personality.NONE;
        timeStopUntil = -1;
        flashUntil = -1;
        for (int i = 0; i < 4; i++) cooldownUntil[i] = 0;
        SuperMovement.reset();
    }
}
