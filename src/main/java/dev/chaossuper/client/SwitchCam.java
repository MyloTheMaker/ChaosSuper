package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * The body-switch camera: the view lifts straight up out of your body high into the sky looking down, holds, then
 * drops down into the new body (the hop happens at the top, out of sight).
 */
public final class SwitchCam {
    private SwitchCam() {}

    private static final float HEIGHT = 110;
    private static long start = -1;
    private static float half; // ms per half
    private static boolean hidHud;

    public static void start(int ticks) {
        start = System.currentTimeMillis();
        half = ticks * 50f;
        MinecraftClient mc = MinecraftClient.getInstance();
        hidHud = !mc.options.hudHidden;
        mc.options.hudHidden = true; // no hand or HUD floating in the sky
    }

    public static boolean active() {
        if (dev.chaossuper.compat.Vivecraft.localVR()) return false;
        if (start < 0) return false;
        if (System.currentTimeMillis() - start > half * 2 + 150) {
            start = -1;
            if (hidHud) MinecraftClient.getInstance().options.hudHidden = false;
            return false;
        }
        return true;
    }

    /** 0..1 through the whole move. */
    private static float t() {
        return MathHelper.clamp((System.currentTimeMillis() - start) / (half * 2), 0, 1);
    }

    /** How far above the player the camera sits right now. */
    public static double lift() {
        float t = t();
        // up in three snappy stages (like a satellite view zooming out), then a smooth drop
        if (t < 0.5f) {
            float u = t / 0.5f;
            float stage = (float) Math.floor(u * 3), within = u * 3 - stage;
            float eased = 1 - (float) Math.pow(1 - Math.min(1, within * 1.6f), 3);
            return HEIGHT * (stage + eased) / 3f;
        }
        float u = (t - 0.5f) / 0.5f;
        float eased = u * u * (3 - 2 * u);
        return HEIGHT * (1 - eased);
    }

    /** Looking down while high up, easing back to the player's own pitch at both ends. */
    public static float pitch(float own) {
        float t = t();
        float k = t < 0.15f ? t / 0.15f : t > 0.85f ? (1 - t) / 0.15f : 1;
        k = k * k * (3 - 2 * k);
        return MathHelper.lerp(k, own, 90f);
    }
}
