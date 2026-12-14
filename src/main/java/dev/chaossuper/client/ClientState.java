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

    public record FormInfo(int form, int emeralds, float power, int transformLeft, long receivedAt, int transformTotal) {
        public boolean active() { return form == SuperForms.SUPER || form == SuperForms.HYPER; }
        public boolean transforming() { return form == SuperForms.TRANSFORM_SUPER || form == SuperForms.TRANSFORM_HYPER; }
        public boolean hyper() { return form == SuperForms.HYPER || form == SuperForms.TRANSFORM_HYPER; }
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
            boolean transforming = p.form() == SuperForms.TRANSFORM_SUPER || p.form() == SuperForms.TRANSFORM_HYPER;
            int total = transforming && old != null && old.transforming() ? old.transformTotal() : Math.max(1, p.transformLeft());
            FORMS.put(p.entityId(), new FormInfo(p.form(), p.emeralds(), p.power(), p.transformLeft(), ticks, total));
        }
        boolean nowActive = p.form() == SuperForms.SUPER || p.form() == SuperForms.HYPER;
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
        timeStopUntil = -1;
        flashUntil = -1;
        for (int i = 0; i < 4; i++) cooldownUntil[i] = 0;
        SuperMovement.reset();
    }
}
